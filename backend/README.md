# CVScout — Back-end

API REST multiempresa em **Java 25 + Spring Boot 4** que recebe currículos em PDF, extrai os dados com uma LLM e ordena os candidatos de cada vaga com uma nota e uma justificação.

> A IA **sugere**; quem decide é sempre o recrutador.

## O que faz

- **Várias empresas**, cada uma com os seus recrutadores (papéis `ADMIN` e `RECRUTADOR`). Uma empresa nunca vê dados de outra.
- **Vagas** com requisitos obrigatórios e desejáveis (com peso de 1 a 5).
- **Entrada de currículos** por link público da vaga (o candidato envia o PDF) ou por upload do recrutador.
- **Leitura automática**: o PDF passa a texto (Apache PDFBox), uma LLM devolve os dados em JSON (experiências, formação, competências, idiomas) e o sistema valida-os antes de os guardar.
- **Ranking por vaga**:
  1. um pré-filtro determinístico (SQL) separa quem tem os requisitos obrigatórios;
  2. a LLM dá uma nota de 0 a 100 e uma justificação a quem passa;
  3. quem não passa **não é eliminado**: aparece numa lista à parte e o recrutador pode pedir a avaliação.
- **Decisão humana** por candidato e vaga (`EM_ANALISE`, `AVANCA`, `REJEITADO`).

## Fluxo de um currículo

```
Candidato ──PDF──▶ POST /api/publico/vagas/{token}/candidaturas
                      │  valida PDF (≤ 5 MB, assinatura %PDF-), consentimento RGPD
                      ▼
                 curriculo = PENDENTE ──▶ e-mail de confirmação com link de remoção
                      │
        (a cada 5 s)  ▼  ProcessadorCurriculos
                 PDFBox → texto ──▶ LLM → JSON ──▶ validação ──▶ tabelas do perfil
                      │                                   │
                      ▼                                   ▼
               ERRO (mensagem legível)              PROCESSADO
                                                          │
Recrutador ── GET /api/vagas/{id}/ranking ◀───────────────┘
                 pré-filtro SQL → LLM avalia perfil ANÓNIMO → nota + justificação (cache)
```

## RGPD e AI Act

A triagem de currículos com IA é **alto risco** no AI Act europeu. O desenho responde a isso:

| Princípio | Como está implementado |
|---|---|
| Supervisão humana | Nenhum endpoint decide sozinho; a decisão é sempre uma ação do recrutador. O pré-filtro não elimina ninguém. |
| Transparência | O candidato vê o aviso "este processo usa IA" antes de se candidatar e no e-mail de confirmação. |
| Explicabilidade | Cada nota traz a justificação e os requisitos cumpridos e em falta. |
| Sem dados sensíveis | O prompt de extração não pede idade, género, estado civil, nacionalidade, morada nem foto. Na avaliação, a LLM recebe um perfil anónimo: nome, e-mail e telefone são retirados (também do texto livre). |
| Registo | Cada avaliação guarda o modelo usado, a data e o currículo avaliado. |
| Consentimento | Obrigatório no link público; o texto aceite fica guardado com a data. |
| Retenção | Cada empresa define o prazo (1 a 36 meses, 12 por omissão); uma tarefa diária apaga os candidatos expirados. |
| Direito ao apagamento | O candidato apaga tudo com o link recebido por e-mail (`POST /api/publico/remocao/{token}`). |

## Como correr localmente

Requisitos: **Java 25** e **Docker Desktop** a correr. Não é preciso instalar o Maven (o projeto traz o `mvnw`).

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

O Spring Boot arranca o PostgreSQL do `compose.yaml` automaticamente. A API fica em `http://localhost:8080` e a documentação interativa em **http://localhost:8080/swagger-ui.html**.

Para usar no Swagger: `POST /api/auth/registo` → copiar o `token` → botão **Authorize**.

### Testes

```powershell
.\mvnw.cmd test
```

Os testes usam PostgreSQL real (Testcontainers) e uma **LLM falsa**: nunca chamam uma API paga.

## Configuração

| Variável | Para quê | Por omissão |
|---|---|---|
| `CVSCOUT_JWT_SECRET` | Segredo dos tokens (≥ 32 caracteres). **Obrigatório fora do perfil `dev`**: sem ele a aplicação recusa arrancar. | valor só para desenvolvimento (`spring-boot:run` já usa o perfil `dev`) |
| `CVSCOUT_FRONTEND_URL` | Base dos links públicos e dos e-mails; única origem aceite pelo CORS | `http://localhost:5173` |
| `CVSCOUT_LLM_API_KEY` | Chave do fornecedor da LLM | `sem-chave` (os CVs ficam em erro) |
| `CVSCOUT_LLM_BASE_URL` | URL da API compatível com OpenAI | `https://api.openai.com` |
| `CVSCOUT_LLM_COMPLETIONS_PATH` | Caminho do endpoint de chat | `/v1/chat/completions` |
| `CVSCOUT_LLM_MODEL` | Nome do modelo | (tem de ser definido) |

A LLM é acedida por uma API **compatível com OpenAI**, por isso o mesmo código funciona com vários fornecedores (OpenAI, Google Gemini, Groq, OpenRouter, Ollama local...). Basta mudar o URL, o caminho, a chave e o modelo segundo a documentação do fornecedor escolhido.

Sem chave configurada a aplicação arranca normalmente; os currículos ficam com estado `ERRO` e a mensagem "Não foi possível ler o currículo automaticamente".

## Endpoints principais

| Método e caminho | Quem | O quê |
|---|---|---|
| `POST /api/auth/registo` | público | Cria empresa + admin, devolve token |
| `POST /api/auth/login` | público | Devolve token |
| `POST /api/utilizadores` | admin | Cria recrutador |
| `GET/PUT /api/empresa` | todos / admin | Definições (nome, retenção) |
| `GET/POST /api/vagas`, `GET/PUT /api/vagas/{id}`, `POST /api/vagas/{id}/fechar` | recrutador | Vagas e requisitos |
| `GET /api/publico/vagas/{token}` | público | Página da vaga, aviso de IA e texto de consentimento |
| `POST /api/publico/vagas/{token}/candidaturas` | público | Candidatura com PDF |
| `POST /api/candidatos/upload` | recrutador | Upload de CV |
| `GET /api/candidatos` | recrutador | Pesquisa por competência, idioma, anos de experiência |
| `GET /api/candidatos/{id}`, `GET /api/candidatos/{id}/curriculo.pdf` | recrutador | Perfil e PDF original |
| `GET /api/vagas/{id}/ranking?recalcular=false` | recrutador | Ranking com notas |
| `POST /api/vagas/{id}/candidatos/{cid}/avaliar` | recrutador | Avaliação a pedido |
| `PUT /api/vagas/{id}/candidatos/{cid}/decisao` | recrutador | Decisão humana |
| `GET /api/painel` | recrutador | Contadores do painel |
| `POST /api/publico/remocao/{token}` | candidato | Apaga os seus dados |

## Testes que valem a pena ler

- `IsolamentoEmpresasTest`: a empresa B tenta ler e alterar dados da empresa A em **todas** as rotas e recebe sempre 404. Se alguém criar uma rota nova sem a acrescentar ao teste, ele falha.
- `RankingTest`: ordenação, pré-filtro com acentos ("Inglês" = "ingles"), cache, falhas da IA e garantia de que a LLM nunca recebe nome, e-mail ou telefone.
- `ProcessadorCurriculosTest`: PDFs digitalizados, candidaturas repetidas, extração falhada.

## Estrutura

```
src/main/java/pt/cvscout/
├── auth/        registo, login, JWT, TenantContext (empresa do pedido)
├── empresa/     empresa e definições
├── vaga/        vagas e requisitos
├── candidato/   candidatos, currículos, perfil, pesquisa, decisões, painel
├── cv/          PDF → texto, extração pela LLM, processamento assíncrono
├── ranking/     perfil anónimo, avaliação pela LLM, ranking
├── ia/          LlmClient (interface) e implementação Spring AI
├── publico/     endpoints do candidato (sem login)
├── rgpd/        retenção, remoção, e-mail, textos legais
└── comum/       erros, normalização, configuração
```
