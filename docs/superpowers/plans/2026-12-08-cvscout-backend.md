# CVScout — Back-end (v1) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** API REST multiempresa em Java que recebe currículos em PDF, extrai os dados com uma LLM e ordena candidatos por vaga com nota e justificação, respeitando RGPD e AI Act.

**Architecture:** Monólito Spring Boot organizado por funcionalidade (`empresa`, `auth`, `vaga`, `candidato`, `cv`, `ranking`, `rgpd`). Cada pedido autenticado traz um JWT com `empresaId`; todos os repositórios filtram por esse id. O processamento de CVs é assíncrono: o upload grava o PDF como `PENDENTE` e um job agendado extrai o texto e chama a LLM por uma interface própria (`LlmClient`), substituída por um fake nos testes.

**Tech Stack:** Java 25, Spring Boot (última estável, gerado em start.spring.io), Maven Wrapper, PostgreSQL 17, Flyway, Spring Security + JWT (`spring-boot-starter-oauth2-resource-server` com chave HMAC), Spring AI (ChatClient), Apache PDFBox 3, JUnit 5, AssertJ, MockMvc, Testcontainers, springdoc-openapi, Docker Compose, GitHub Actions.

**Spec:** `docs/superpowers/specs/2026-12-08-triagem-curriculos-design.md`

**Âmbito deste plano:** só o back-end. O front-end (React + Vite + Tailwind) e o deploy/dados de demonstração terão planos próprios, escritos depois deste estar concluído, porque dependem da API final.

## Global Constraints

- Repositório: pasta `cvscout/` com `backend/` (este plano) e, mais tarde, `frontend/`. Pacote raiz Java: `pt.cvscout`.
- Java 25; executar sempre com `.\mvnw.cmd` (Windows) / `./mvnw` (CI). Não depender de Maven instalado.
- Ids: `UUID` em todas as tabelas. Datas: `Instant` (UTC); meses de experiência: `YearMonth`.
- Toda tabela de negócio tem `empresa_id`; um recurso de outra empresa responde **404** (nunca 403, para não revelar que existe).
- Papéis: `ADMIN`, `RECRUTADOR`.
- PDF: só `application/pdf` com assinatura `%PDF-`, máximo **5 MB**, guardado como `bytea`.
- Retenção por omissão: **12 meses** (`empresa.retencao_meses`).
- Nota de avaliação: inteiro **0–100**.
- Dados nunca enviados à LLM na avaliação: nome, e-mail, telefone, morada, idade/data de nascimento, género, estado civil, nacionalidade, foto. O prompt de extração também não pede estes campos (exceto nome, e-mail e telefone, que ficam só na tabela `candidato`).
- A IA nunca elimina: nenhum endpoint muda `decisao` sem ação de um utilizador.
- Os testes nunca chamam uma LLM real: perfil `test` usa `FakeLlmClient`.
- Mensagens de erro da API em português de Portugal, formato `{"erro": "<código>", "mensagem": "<texto>"}`.
- Commits pequenos, em inglês convencional (`feat:`, `test:`, `chore:`), terminando com a linha `Co-Authored-By` indicada pela sessão.

## Review Focus

1. **PDF que não serve** (digitalizado sem texto, corrompido, `.exe` renomeado para `.pdf`): o upload de um ficheiro sem assinatura PDF é recusado com 400; um PDF sem texto fica `ERRO` com a mensagem "PDF sem texto (possivelmente digitalizado)" e não bloqueia os outros. → testes na Task 5 e Task 7.
2. **O mesmo candidato candidata-se duas vezes** (mesmo e-mail, mesma empresa, outra vaga ou mesma vaga): reutiliza o `candidato`, cria um novo `curriculo` e o mais recente passa a ser o usado no ranking; não aparecem duplicados. → teste na Task 7.
3. **A LLM falha** (JSON inválido, campo em falta, nota 140, exceção/timeout): repete uma vez e depois marca `ERRO` (extração) ou deixa a avaliação sem nota com `estado = ERRO` (ranking); o resto do ranking continua. → testes na Task 6 e Task 8.
4. **Link público de uma vaga fechada ou token inventado**: `GET`/`POST` respondem 404 com `{"erro":"vaga_indisponivel"}`; nada é gravado. → teste na Task 7.
5. **Competências escritas de formas diferentes** ("Java" vs "java ", "Inglês" vs "ingles", "Node.js" vs "nodejs"): comparação por nome normalizado (minúsculas, sem acentos, sem espaços nas pontas, sem pontos). → teste na Task 8.

---

### Task 1: Esqueleto do projeto, base de dados e CI

**Files:**
- Create: `cvscout/backend/` (gerado em start.spring.io: Maven, Java 25, group `pt.cvscout`, artifact `cvscout`, dependências: Web, Security, OAuth2 Resource Server, Data JPA, PostgreSQL, Flyway, Validation, Actuator, Testcontainers, Docker Compose Support)
- Create: `cvscout/backend/compose.yaml` (Postgres 17, db `cvscout`, user/pass `cvscout`/`cvscout`, porta 5432)
- Create: `cvscout/backend/src/main/resources/application.yaml`, `application-test.yaml`
- Create: `cvscout/backend/src/test/java/pt/cvscout/IntegrationTest.java`
- Create: `cvscout/backend/src/test/java/pt/cvscout/HealthTest.java`
- Create: `cvscout/.github/workflows/backend.yml`
- Create: `cvscout/.gitignore`, `cvscout/README.md` (só título e "em construção")

**Interfaces:**
- Produces: classe abstrata `IntegrationTest` com `@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test") @Testcontainers`, um `@ServiceConnection PostgreSQLContainer<?>` estático partilhado, e campo `protected MockMvc mvc`. Todas as tasks seguintes estendem esta classe.

- [ ] **Step 1:** `git init` em `cvscout/`, gerar o projeto em `cvscout/backend` e fazer o primeiro commit do código gerado.
- [ ] **Step 2: Escrever o teste que falha**

```java
class HealthTest extends IntegrationTest {
  @Test void healthEstaUp() throws Exception {
    mvc.perform(get("/actuator/health")).andExpect(status().isOk())
       .andExpect(jsonPath("$.status").value("UP"));
  }
}
```

- [ ] **Step 3:** `.\mvnw.cmd test -Dtest=HealthTest` → FAIL (`IntegrationTest` não existe).
- [ ] **Step 4:** Criar `IntegrationTest`; em `SecurityConfig` provisório permitir `/actuator/health`.
- [ ] **Step 5:** `.\mvnw.cmd test` → PASS (requer Docker a correr).
- [ ] **Step 6:** Workflow `backend.yml`: em push/PR, `actions/setup-java` (temurin 25, cache maven), `cd backend && ./mvnw -B verify`.
- [ ] **Step 7:** Commit `chore: scaffold spring boot backend with postgres and ci`.

---

### Task 2: Empresas, utilizadores, registo e login (JWT)

**Files:**
- Create: `src/main/resources/db/migration/V1__empresa_utilizador.sql`
- Create: `pt/cvscout/empresa/Empresa.java`, `EmpresaRepository.java`
- Create: `pt/cvscout/auth/Utilizador.java`, `UtilizadorRepository.java`, `Papel.java`, `AuthController.java`, `AuthService.java`, `JwtService.java`, `SecurityConfig.java`, `TenantContext.java`
- Create: `pt/cvscout/comum/ApiErro.java`, `GlobalExceptionHandler.java`, `NaoEncontradoException.java`
- Test: `src/test/java/pt/cvscout/auth/AuthTest.java`, `src/test/java/pt/cvscout/TestAuth.java`

**Interfaces:**
- Produces:
  - Tabela `empresa(id, nome, slug unique, retencao_meses int default 12, criada_em)`; `utilizador(id, empresa_id fk, nome, email unique, password_hash, papel, criado_em)`.
  - `POST /api/auth/registo` body `{nomeEmpresa, nome, email, password}` → 201 `{token}`; cria empresa e utilizador `ADMIN`. Password ≥ 8 caracteres; e-mail repetido → 409 `email_em_uso`.
  - `POST /api/auth/login` `{email, password}` → 200 `{token}`; credenciais erradas → 401 `credenciais_invalidas`.
  - `POST /api/utilizadores` (só `ADMIN`) `{nome, email, password, papel}` → 201 `{id}`; cria na empresa do admin.
  - JWT HS256, validade 8 h, claims `sub` (utilizadorId), `empresaId`, `papel`. Segredo em `cvscout.jwt.secret`.
  - `TenantContext.empresaId(): UUID` e `TenantContext.utilizadorId(): UUID` (lidos do JWT autenticado).
  - `NaoEncontradoException(String codigo)` → 404 no handler global.
  - Teste: `TestAuth.registar(MockMvc mvc, String nomeEmpresa): String token` (e-mail aleatório).

- [ ] **Step 1: Testes que falham** em `AuthTest`:
  - `registoDevolveTokenComEmpresaId`: registo → 201; decodificar o token → claim `empresaId` não nulo, `papel` = `ADMIN`.
  - `loginComPasswordErradaDa401`.
  - `emailRepetidoDa409`.
  - `rotaProtegidaSemTokenDa401`: `GET /api/vagas` sem token → 401.
  - `recrutadorNaoPodeCriarUtilizadores`: admin cria recrutador, recrutador faz login e chama `POST /api/utilizadores` → 403.
- [ ] **Step 2:** `.\mvnw.cmd test -Dtest=AuthTest` → FAIL.
- [ ] **Step 3:** Implementar migração, entidades, `AuthService` (BCrypt), `JwtService`, `SecurityConfig` (stateless; públicos: `/api/auth/**`, `/api/publico/**`, `/actuator/health`, `/v3/api-docs/**`, `/swagger-ui/**`).
- [ ] **Step 4:** `.\mvnw.cmd test` → PASS.
- [ ] **Step 5:** Commit `feat: multi-tenant registration and jwt login`.

---

### Task 3: Vagas e requisitos

**Files:**
- Create: `V2__vaga_requisito.sql`
- Create: `pt/cvscout/vaga/Vaga.java`, `Requisito.java`, `TipoRequisito.java`, `EstadoVaga.java`, `VagaRepository.java`, `VagaService.java`, `VagaController.java`, `VagaDtos.java`
- Create: `pt/cvscout/comum/Normalizador.java`
- Test: `pt/cvscout/vaga/VagaTest.java`, `pt/cvscout/comum/NormalizadorTest.java`

**Interfaces:**
- Produces:
  - `vaga(id, empresa_id, titulo, descricao, estado ABERTA|FECHADA, token_publico unique, criada_em)`; `requisito(id, vaga_id, texto, texto_normalizado, tipo OBRIGATORIO|DESEJAVEL, peso int 1–5 default 1)`.
  - `POST /api/vagas` `{titulo, descricao, requisitos:[{texto, tipo, peso}]}` → 201 `VagaResposta{id, titulo, descricao, estado, linkPublico, requisitos}`. `token_publico` = 22 caracteres aleatórios URL-safe.
  - `GET /api/vagas` (da empresa), `GET /api/vagas/{id}`, `PUT /api/vagas/{id}` (substitui requisitos), `POST /api/vagas/{id}/fechar`.
  - `VagaService.obterDaEmpresa(UUID vagaId): Vaga` → lança `NaoEncontradoException("vaga_nao_encontrada")` se não for da empresa atual. Reutilizado nas Tasks 7–9.
  - `VagaRepository.findByTokenPublicoAndEstado(String token, EstadoVaga estado): Optional<Vaga>`.
  - `Normalizador.normalizar(String s): String` — minúsculas, remove acentos (NFD), remove `.`, colapsa espaços, trim.

- [ ] **Step 1: Testes que falham:**
  - `NormalizadorTest`: `"  Inglês "`→`"ingles"`, `"Node.js"`→`"nodejs"`, `"JAVA"`→`"java"`, `"Spring  Boot"`→`"spring boot"`.
  - `VagaTest.criaEListaVaga`: cria com 2 requisitos → 201, `linkPublico` termina com o token; `GET /api/vagas` devolve 1.
  - `VagaTest.outraEmpresaRecebe404`: empresa B faz `GET`/`PUT`/`fechar` na vaga de A → 404 nos três; `GET /api/vagas` de B → lista vazia.
  - `VagaTest.tituloVazioDa400`.
- [ ] **Step 2:** Correr → FAIL.
- [ ] **Step 3:** Implementar. `linkPublico` = `${cvscout.frontend-url}/vagas/{token}`.
- [ ] **Step 4:** Correr → PASS.
- [ ] **Step 5:** Commit `feat: job openings with requirements`.

---

### Task 4: Cliente LLM trocável

**Files:**
- Create: `pt/cvscout/ia/LlmClient.java`, `SpringAiLlmClient.java`, `LlmIndisponivelException.java`
- Create (test): `src/test/java/pt/cvscout/ia/FakeLlmClient.java`, `TestLlmConfig.java`
- Modify: `pom.xml` (Spring AI BOM + starter do provedor escolhido; o modelo e a chave vêm de variáveis de ambiente `CVSCOUT_LLM_*`)

**Interfaces:**
- Produces:
  - `interface LlmClient { String completarJson(String instrucoes, String conteudo); }` — devolve o texto da resposta (esperado JSON). Falhas de rede/timeout (30 s) → `LlmIndisponivelException`.
  - `SpringAiLlmClient` (perfil `!test`) usa `ChatClient` com temperatura 0.
  - `FakeLlmClient` (bean `@Primary` em `TestLlmConfig`, perfil `test`): fila de respostas programáveis `responder(String json)`, `falhar()`; regista as chamadas em `List<Chamada(instrucoes, conteudo)> chamadas()`; `limpar()`.

- [ ] **Step 1:** Teste `FakeLlmClientTest`: duas respostas programadas são devolvidas por ordem; `falhar()` faz lançar `LlmIndisponivelException`; `chamadas()` regista o conteúdo enviado.
- [ ] **Step 2:** Correr → FAIL. **Step 3:** Implementar. **Step 4:** Correr → PASS.
- [ ] **Step 5:** Commit `feat: pluggable llm client with test fake`.

---

### Task 5: Leitura de PDF e extração de dados do CV

**Files:**
- Create: `pt/cvscout/cv/PdfTexto.java`, `PdfInvalidoException.java`, `CvDados.java`, `CvExtractor.java`, `ExtracaoInvalidaException.java`
- Create: `src/main/resources/prompts/extracao-cv.txt`
- Test: `pt/cvscout/cv/PdfTextoTest.java`, `CvExtractorTest.java`; fixtures em `src/test/resources/cv/`: `normal.pdf` (CV fictício com texto), `sem-texto.pdf` (só imagem), `falso.pdf` (texto simples renomeado)

**Interfaces:**
- Produces:
  - `PdfTexto.validar(byte[] bytes)` → lança `PdfInvalidoException("ficheiro_invalido")` se > 5 MB ou sem assinatura `%PDF-`.
  - `PdfTexto.extrair(byte[] bytes): String` (PDFBox) → lança `PdfInvalidoException("pdf_sem_texto")` se o texto sem espaços tiver < 50 caracteres; `PdfInvalidoException("pdf_corrompido")` se o PDFBox falhar.
  - `record CvDados(String nome, String email, String telefone, List<Experiencia> experiencias, List<Formacao> formacoes, List<String> competencias, List<Idioma> idiomas)` com `record Experiencia(String empresa, String cargo, YearMonth inicio, YearMonth fim /*null = atual*/, String descricao)`, `record Formacao(String instituicao, String curso, String grau, Integer anoFim)`, `record Idioma(String nome, String nivel /*A1..C2 ou NATIVO*/)`.
  - `CvExtractor.extrair(String texto): CvDados` — chama `LlmClient` com o prompt; faz parse com Jackson e valida (`competencias` não nula, datas `YYYY-MM`, `nivel` no conjunto); se inválido, repete **uma** vez; à segunda falha lança `ExtracaoInvalidaException`. `LlmIndisponivelException` também conta como tentativa.
  - O prompt pede só os campos de `CvDados`, em JSON sem texto à volta, e diz explicitamente para **não** incluir idade, data de nascimento, género, estado civil, nacionalidade, morada nem descrição de foto.

- [ ] **Step 1: Testes que falham:**
  - `PdfTextoTest`: `normal.pdf` → texto contém o nome do candidato fictício; `sem-texto.pdf` → `pdf_sem_texto`; `falso.pdf` → `validar` lança `ficheiro_invalido`; array de 5 MB + 1 byte começando por `%PDF-` → `ficheiro_invalido`.
  - `CvExtractorTest.jsonValidoViraCvDados`: fake devolve JSON com 2 experiências → `experiencias().size()==2`, `inicio` = `YearMonth.of(2023, 3)`.
  - `CvExtractorTest.jsonInvalidoRepeteUmaVez`: fake devolve `"lixo"` e depois JSON válido → sucesso, `chamadas().size()==2`.
  - `CvExtractorTest.duasFalhasLancamExcecao`: `"lixo"`, `"{}"` → `ExtracaoInvalidaException`.
  - `CvExtractorTest.llmIndisponivelContaComoTentativa`: `falhar()`, depois JSON válido → sucesso.
- [ ] **Step 2:** Correr → FAIL. **Step 3:** Implementar. **Step 4:** Correr → PASS.
- [ ] **Step 5:** Commit `feat: pdf text extraction and llm cv parsing`.

---

### Task 6: Candidatos, currículos e processamento assíncrono

**Files:**
- Create: `V3__candidato_curriculo.sql`
- Create: `pt/cvscout/candidato/Candidato.java`, `CandidatoRepository.java`, `Curriculo.java`, `EstadoCurriculo.java`, `OrigemCurriculo.java`, `CurriculoRepository.java`, `Experiencia.java`, `Formacao.java`, `Competencia.java`, `Idioma.java` (entidades)
- Create: `pt/cvscout/cv/ProcessadorCurriculos.java`, `RececaoCurriculos.java`
- Test: `pt/cvscout/cv/ProcessadorCurriculosTest.java`

**Interfaces:**
- Consumes: `PdfTexto`, `CvExtractor`, `CvDados` (Task 5); `Normalizador` (Task 3).
- Produces:
  - Tabelas: `candidato(id, empresa_id, nome, email, telefone, consentimento_em, consentimento_texto, expira_em, token_remocao unique, criado_em, unique(empresa_id, email))`; `curriculo(id, candidato_id, empresa_id, vaga_id null, ficheiro bytea, texto, dados jsonb, estado PENDENTE|PROCESSADO|ERRO, erro_mensagem, origem LINK|UPLOAD|EMAIL, criado_em)`; `experiencia`, `formacao`, `competencia(id, candidato_id, nome, nome_normalizado)`, `idioma(id, candidato_id, nome, nome_normalizado, nivel)`.
  - `RececaoCurriculos.receber(UUID empresaId, String nome, String email, byte[] pdf, OrigemCurriculo origem, UUID vagaId /*nullable*/, String consentimentoTexto /*nullable para UPLOAD*/): Candidato` — valida o PDF, faz upsert do candidato por `(empresa_id, email)` (define `expira_em = agora + retencao_meses` e `token_remocao` na criação; renova `expira_em` se já existir), cria `curriculo` `PENDENTE`.
  - `ProcessadorCurriculos.processarPendentes(): int` — `@Scheduled(fixedDelay = 5000)`; seleciona até 5 `PENDENTE` com `FOR UPDATE SKIP LOCKED`, cada um numa transação própria: extrai texto → `CvExtractor` → grava `dados` e **substitui** experiências/formações/competências/idiomas do candidato pelas do CV mais recente → `PROCESSADO`. Em `PdfInvalidoException`/`ExtracaoInvalidaException` → `ERRO` com `erro_mensagem` legível: `pdf_sem_texto` → "PDF sem texto (possivelmente digitalizado)"; `pdf_corrompido` → "PDF corrompido"; extração → "Não foi possível ler o currículo automaticamente". Devolve quantos processou. No perfil `test` o agendamento está desligado e os testes chamam o método diretamente.

- [ ] **Step 1: Testes que falham:**
  - `pendenteViraProcessadoComCompetenciasNormalizadas`: receber `normal.pdf`, fake devolve competências `["Java", "Node.js"]` → após `processarPendentes()`, estado `PROCESSADO`, `competencia.nome_normalizado` = `{"java","nodejs"}`.
  - `pdfSemTextoFicaEmErroSemBloquearOutros`: um `sem-texto.pdf` e um `normal.pdf` pendentes → devolve 2; o primeiro `ERRO` com "PDF sem texto (possivelmente digitalizado)", o segundo `PROCESSADO`.
  - `mesmoEmailReutilizaCandidato`: receber duas vezes com o mesmo e-mail (maiúsculas diferentes) na mesma empresa → 1 candidato, 2 currículos; após processar com competências diferentes, ficam só as do segundo.
  - `mesmoEmailEmEmpresasDiferentesSaoCandidatosDiferentes`.
  - `ficheiroFalsoERecusadoNaRececao`: `falso.pdf` → `PdfInvalidoException`, nada gravado.
- [ ] **Step 2:** Correr → FAIL. **Step 3:** Implementar (e-mail guardado em minúsculas). **Step 4:** Correr → PASS.
- [ ] **Step 5:** Commit `feat: candidate intake and async cv processing`.

---

### Task 7: Candidatura pública e upload pelo recrutador

**Files:**
- Create: `pt/cvscout/publico/PublicoController.java`, `PublicoDtos.java`
- Create: `pt/cvscout/candidato/CandidatoController.java`, `CandidatoDtos.java`
- Create: `pt/cvscout/rgpd/EmailSender.java`, `LogEmailSender.java`, `TextosLegais.java`
- Test: `pt/cvscout/publico/CandidaturaPublicaTest.java`, `pt/cvscout/candidato/UploadTest.java`

**Interfaces:**
- Consumes: `VagaRepository.findByTokenPublicoAndEstado`, `VagaService.obterDaEmpresa` (Task 3); `RececaoCurriculos.receber` (Task 6).
- Produces:
  - `GET /api/publico/vagas/{token}` → `{titulo, descricao, nomeEmpresa, requisitos, avisoIa, textoConsentimento}`; vaga fechada ou inexistente → 404 `vaga_indisponivel`.
  - `POST /api/publico/vagas/{token}/candidaturas` multipart `nome`, `email`, `consentimento=true`, `ficheiro` → 202 `{mensagem: "Recebemos a sua candidatura."}`. Sem `consentimento=true` → 400 `consentimento_obrigatorio`. Ficheiro inválido → 400 `ficheiro_invalido`.
  - `TextosLegais.CONSENTIMENTO` e `TextosLegais.AVISO_IA` = "Este processo usa inteligência artificial para apoiar o recrutador. A decisão final é sempre tomada por uma pessoa."
  - `interface EmailSender { void enviar(String para, String assunto, String corpo); }`; `LogEmailSender` regista em log. Após candidatura pública envia confirmação com o link `${cvscout.frontend-url}/remocao/{tokenRemocao}`.
  - `POST /api/candidatos/upload` (autenticado) multipart `nome`, `email`, `ficheiro`, `vagaId` opcional → 202 `{candidatoId}`.
  - Limite multipart do Spring = 6 MB (a validação de 5 MB é do `PdfTexto`).

- [ ] **Step 1: Testes que falham:**
  - `candidaturaValidaFicaPendente`: POST → 202; existe 1 `curriculo` `PENDENTE` com `origem=LINK` e `vaga_id` certo; `EmailSender` (mock) recebeu 1 e-mail com `/remocao/`.
  - `semConsentimentoDa400ENaoGrava`.
  - `vagaFechadaDa404ENaoGrava`: fechar a vaga → GET e POST com o token → 404 `vaga_indisponivel`; 0 currículos.
  - `tokenInventadoDa404`.
  - `UploadTest.recrutadorFazUpload`: → 202, `origem=UPLOAD`, `consentimento_em` nulo.
  - `UploadTest.vagaDeOutraEmpresaDa404`.
- [ ] **Step 2:** Correr → FAIL. **Step 3:** Implementar. **Step 4:** Correr → PASS.
- [ ] **Step 5:** Commit `feat: public application link and recruiter upload`.

---

### Task 8: Ranking com pré-filtro e avaliação pela IA

**Files:**
- Create: `V4__avaliacao.sql`
- Create: `pt/cvscout/ranking/PerfilAnonimo.java`, `PerfilAnonimoFactory.java`, `Avaliador.java`, `AvaliacaoInvalidaException.java`, `Avaliacao.java`, `AvaliacaoRepository.java`, `RankingService.java`, `RankingController.java`, `RankingDtos.java`
- Create: `src/main/resources/prompts/avaliacao.txt`
- Test: `pt/cvscout/ranking/AvaliadorTest.java`, `RankingTest.java`

**Interfaces:**
- Consumes: `VagaService.obterDaEmpresa` (Task 3); tabelas `competencia`, `idioma`, `experiencia`, `formacao` (Task 6); `LlmClient` (Task 4).
- Produces:
  - `avaliacao(id, empresa_id, vaga_id, candidato_id, curriculo_id, nota int null, justificacao, cumpridos jsonb, em_falta jsonb, estado OK|ERRO, modelo, criada_em, unique(vaga_id, candidato_id))`.
  - `record PerfilAnonimo(List<ExperienciaAnonima> experiencias, List<FormacaoAnonima> formacoes, List<String> competencias, List<IdiomaNivel> idiomas)` — construído por `PerfilAnonimoFactory.criar(UUID candidatoId): PerfilAnonimo` (bean Spring) a partir das tabelas; **sem** nome, e-mail, telefone, nem texto livre do CV (descrições de experiência passam, mas com o nome e e-mail do candidato substituídos por `[candidato]`).
  - `Avaliador.avaliar(PerfilAnonimo perfil, Vaga vaga): ResultadoAvaliacao(int nota, String justificacao, List<String> cumpridos, List<String> emFalta)` — valida `0 ≤ nota ≤ 100` e justificação não vazia (máx. 300 caracteres); repete uma vez; à segunda falha lança `AvaliacaoInvalidaException`.
  - Pré-filtro (SQL nativo): candidatos da empresa com currículo `PROCESSADO` que têm **todos** os requisitos `OBRIGATORIO` presentes em `competencia.nome_normalizado` ou `idioma.nome_normalizado` (comparando com `requisito.texto_normalizado`).
  - `GET /api/vagas/{id}/ranking?recalcular=false` → `RankingResposta{avaliados: [{candidatoId, nome, nota, justificacao, cumpridos, emFalta, estado, decisao}], naoCumpremObrigatorios: [{candidatoId, nome, emFalta}], pendentes: int, comErro: int, avisoIa}`. `avaliados` ordenado por nota desc (`ERRO` no fim). Reutiliza `avaliacao` existente se `curriculo_id` igual ao mais recente e a vaga não mudou depois de `criada_em`; senão (ou `recalcular=true`) avalia de novo.
  - `POST /api/vagas/{id}/candidatos/{candidatoId}/avaliar` → avalia um candidato de `naoCumpremObrigatorios` a pedido do recrutador.
  - Avaliações síncronas no pedido (v1); limite de 50 avaliações novas por pedido, as restantes contam em `pendentes`.

- [ ] **Step 1: Testes que falham:**
  - `AvaliadorTest.notaForaDoIntervaloRepete`: fake devolve nota 140, depois 80 → 80.
  - `AvaliadorTest.duasRespostasInvalidasLancam`.
  - `AvaliadorTest.perfilEnviadoNaoTemDadosPessoais`: candidato "Ana Sousa", `ana@exemplo.pt`, `912345678` → o conteúdo de `FakeLlmClient.chamadas()` não contém nenhum dos três.
  - `RankingTest.ordenaPorNotaESeparaQuemNaoCumpre`: vaga com obrigatório "Java"; candidatos com `["java","sql"]` (fake nota 90), `["Java"]` (fake nota 70), `["python"]` → `avaliados` = [90, 70]; `naoCumpremObrigatorios` contém o de python com `emFalta=["Java"]`; o fake foi chamado 2 vezes.
  - `RankingTest.competenciaComAcentoEPontoCoincide`: requisito "Inglês" e "Node.js", candidato com idioma "ingles" e competência "nodejs" → passa o pré-filtro.
  - `RankingTest.segundoPedidoUsaCache`: segundo `GET` → fake não é chamado de novo.
  - `RankingTest.falhaDaIaNaoParteORanking`: um candidato com respostas inválidas duas vezes → aparece com `estado=ERRO` no fim; os outros têm nota.
  - `RankingTest.outraEmpresaDa404`.
- [ ] **Step 2:** Correr → FAIL. **Step 3:** Implementar. **Step 4:** Correr → PASS.
- [ ] **Step 5:** Commit `feat: candidate ranking with prefilter and ai evaluation`.

---

### Task 9: Perfil do candidato, pesquisa e decisão do recrutador

**Files:**
- Create: `V5__decisao.sql`
- Create: `pt/cvscout/candidato/Decisao.java`, `EstadoDecisao.java`, `DecisaoRepository.java`, `CandidatoService.java`
- Modify: `pt/cvscout/candidato/CandidatoController.java`
- Test: `pt/cvscout/candidato/CandidatoTest.java`

**Interfaces:**
- Consumes: entidades da Task 6; `Avaliacao` (Task 8).
- Produces:
  - `decisao(id, empresa_id, vaga_id, candidato_id, estado EM_ANALISE|AVANCA|REJEITADO, utilizador_id, atualizada_em, unique(vaga_id, candidato_id))`. Ausência de linha = `EM_ANALISE`.
  - `PUT /api/vagas/{vagaId}/candidatos/{candidatoId}/decisao` `{estado}` → 200; grava `utilizador_id` = `TenantContext.utilizadorId()`.
  - `GET /api/candidatos?competencia=&idioma=&minAnosExperiencia=&pagina=0` → página de `{id, nome, email, competencias, anosExperiencia, ultimoCurriculoEstado}` (20 por página). `anosExperiencia` = soma dos meses das experiências (fim nulo = mês atual) / 12, arredondado para baixo.
  - `GET /api/candidatos/{id}` → dados extraídos + avaliações por vaga + decisões + `erroMensagem` do último currículo.
  - `GET /api/candidatos/{id}/curriculo.pdf` → bytes do currículo mais recente, `Content-Type: application/pdf`.
  - `GET /api/painel` → `{vagasAbertas, candidatos, curriculosPendentes, curriculosComErro}` da empresa atual (ecrã 2 do design).

- [ ] **Step 1: Testes que falham:**
  - `decisaoGravaQuemDecidiu`.
  - `painelContaSoDaEmpresa`: A com 1 vaga aberta e 1 CV em erro, B com 2 vagas → painel de A = `{1, 1, 0, 1}`.
  - `pesquisaPorCompetenciaNormalizada`: pesquisa `"JAVA"` encontra o candidato com `"java"`.
  - `anosExperienciaContaEmpregoAtual`: experiência de 2024-01 até nula, com relógio fixo em 2026-12 → 2.
  - `pdfDescarregaComTipoCerto`.
  - `outraEmpresaDa404EmTodos`: perfil, PDF e decisão → 404.
- [ ] **Step 2:** Correr → FAIL. **Step 3:** Implementar (injetar `Clock` para os testes). **Step 4:** Correr → PASS.
- [ ] **Step 5:** Commit `feat: candidate profile, search and recruiter decisions`.

---

### Task 10: RGPD — retenção e pedido de remoção

**Files:**
- Create: `pt/cvscout/rgpd/RetencaoJob.java`, `RemocaoController.java`, `RemocaoService.java`
- Create: `pt/cvscout/empresa/EmpresaController.java` (definições)
- Test: `pt/cvscout/rgpd/RgpdTest.java`

**Interfaces:**
- Consumes: `Candidato.expira_em`, `token_remocao` (Task 6).
- Produces:
  - `RemocaoService.apagarCandidato(UUID candidatoId)` — apaga o candidato e, em cascata, currículos, experiências, formações, competências, idiomas, avaliações e decisões.
  - `RetencaoJob.apagarExpirados(Instant agora): int` — `@Scheduled(cron = "0 0 3 * * *")`; apaga candidatos com `expira_em < agora`.
  - `POST /api/publico/remocao/{token}` → 200 `{mensagem: "Os seus dados foram apagados."}`; token desconhecido → 404 `pedido_invalido`.
  - `GET/PUT /api/empresa` (`PUT` só `ADMIN`) `{nome, retencaoMeses}`; `retencaoMeses` entre 1 e 36. Alterar não muda candidatos já existentes.

- [ ] **Step 1: Testes que falham:**
  - `expiradosSaoApagadosComTudo`: candidato com currículo, avaliação e decisão, `expira_em` no passado → `apagarExpirados` devolve 1; todas as tabelas relacionadas ficam sem linhas desse candidato; outro candidato não expirado continua.
  - `pedidoDeRemocaoApaga`; `tokenDesconhecidoDa404`.
  - `retencaoForaDoIntervaloDa400`; `recrutadorNaoAlteraRetencao` → 403.
- [ ] **Step 2:** Correr → FAIL. **Step 3:** Implementar (`ON DELETE CASCADE` numa migração `V6__cascata.sql` se as FKs anteriores não o tiverem). **Step 4:** Correr → PASS.
- [ ] **Step 5:** Commit `feat: gdpr retention and data removal`.

---

### Task 11: Bateria de isolamento entre empresas, OpenAPI e README do back-end

**Files:**
- Create: `src/test/java/pt/cvscout/IsolamentoEmpresasTest.java`
- Modify: `pom.xml` (springdoc-openapi)
- Create: `cvscout/backend/README.md`

**Interfaces:**
- Consumes: todos os endpoints autenticados das Tasks 2–10.

- [ ] **Step 1: Teste que falha (ou passa e prova o isolamento):** `IsolamentoEmpresasTest` cria a empresa A com vaga, candidato processado, avaliação e decisão; regista a empresa B; um `@ParameterizedTest` percorre **todos** os endpoints autenticados com ids de A e o token de B:
  - `GET/PUT /api/vagas/{id}`, `POST /api/vagas/{id}/fechar`, `GET /api/vagas/{id}/ranking`, `POST /api/vagas/{id}/candidatos/{cid}/avaliar`, `PUT .../decisao`, `GET /api/candidatos/{id}`, `GET /api/candidatos/{id}/curriculo.pdf`, `POST /api/candidatos/upload` com `vagaId` de A → todos 404.
  - `GET /api/vagas` e `GET /api/candidatos` com o token de B → listas vazias; `GET /api/painel` de B → tudo a 0.
  - Um teste `todosOsEndpointsEstaoCobertos` lê os mapeamentos (`RequestMappingHandlerMapping`) e falha se aparecer uma rota `/api/**` não pública que não esteja na lista do teste. Assim, uma rota nova sem teste de isolamento parte a CI.
- [ ] **Step 2:** `.\mvnw.cmd test -Dtest=IsolamentoEmpresasTest` → PASS. Se algum falhar, corrigir o serviço respetivo antes de continuar.
- [ ] **Step 3:** Adicionar springdoc; `GET /v3/api-docs` → 200 (teste em `HealthTest`).
- [ ] **Step 4:** README do back-end: o que faz, como correr (`docker compose up`, `.\mvnw.cmd spring-boot:run`, variáveis `CVSCOUT_JWT_SECRET`, `CVSCOUT_LLM_*`, `CVSCOUT_FRONTEND_URL`), link para o Swagger, secção **RGPD e AI Act** (supervisão humana, nota explicada, dados sensíveis excluídos, retenção, remoção, registo das avaliações), e o diagrama do fluxo do CV.
- [ ] **Step 5:** `.\mvnw.cmd verify` → BUILD SUCCESS; push e CI verde.
- [ ] **Step 6:** Commit `test: tenant isolation suite; docs: backend readme and openapi`.

---

## Depois deste plano

1. **Plano do front-end** (React + Vite + Tailwind): os 7 ecrãs da secção 9 do design, contra a API desta fase.
2. **Plano de deploy e demonstração:** alojamento gratuito, fornecedor de e-mail real, empresa fictícia com ~30 CVs fictícios, conta demo, GIF e README principal.
