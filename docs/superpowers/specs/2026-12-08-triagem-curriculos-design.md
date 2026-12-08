# Sistema de Triagem de Currículos com IA — Design

> Nome do projeto: **CVScout**.
> Data: 2026-12-08

## 1. Intenção e porquê

Projeto de portfólio para o GitHub do autor, estudante do 2.º ano de Programação de Sistemas de Informação em Portugal, que procura um **estágio a começar em fevereiro de 2027**.

O portfólio já tem o Bordaveiro, um projeto só de front-end (HTML/CSS/JS puro, PWA). Este projeto existe para mostrar o que falta:

- back-end com API própria e regras de negócio
- base de dados relacional (SQL)
- autenticação e permissões
- testes automatizados
- sistema publicado com link e README cuidado

O domínio escolhido é **recrutamento**, porque qualquer recrutador entende o produto na hora.

A monetização é um objetivo secundário. O desenho multiempresa deixa a porta aberta para cobrar uma assinatura no futuro, mas nada de pagamento entra neste âmbito.

## 2. O que o sistema faz

Uma plataforma web para **várias empresas**. Cada empresa tem recrutadores que:

1. Criam **vagas** com requisitos **obrigatórios** e **desejáveis**.
2. Recebem currículos (PDF) por:
   - **link público da vaga**, onde o candidato envia o próprio CV (v1)
   - **upload manual** pelo recrutador (v1)
   - **reencaminhamento de e-mail** para um endereço do sistema (v2)
3. O sistema extrai o texto do PDF, uma **LLM** transforma-o em dados estruturados (contactos, experiências, formação, competências, línguas) e grava tudo na base de dados.
4. Para cada vaga, o sistema mostra um **ranking dos candidatos da base da empresa**, com uma nota de 0 a 100 e uma **justificação curta**.

O sistema **sugere**, e **quem decide é o recrutador**.

## 3. Objetivos, não-objetivos e anti-objetivos

**Objetivos**
- Projeto completo, publicado e demonstrável antes de fevereiro.
- Código limpo, com testes, que o autor consiga explicar numa entrevista.
- README forte: o problema, screenshots/GIF, arquitetura, como correr localmente, decisões de RGPD e AI Act.

**Não-objetivos (fora do âmbito)**
- Treinar ou criar um modelo de IA próprio. Usa-se uma LLM existente via API.
- Botão dentro do Gmail/Outlook (OAuth, aprovação de add-ons).
- Pagamentos e planos de assinatura.
- App móvel.

**Anti-objetivos (seria um fracasso mesmo que funcionasse)**
- A IA **eliminar candidatos automaticamente**, sem decisão humana.
- A nota depender de idade, género, foto, estado civil, nacionalidade ou morada.
- Uma empresa conseguir ver dados de outra.
- Usar CVs de pessoas reais na demo pública.
- O projeto ficar meio feito: é preferível menos funcionalidades, mas terminadas e publicadas.

## 4. Restrições

- **Prazo:** cerca de 2 meses, em paralelo com o curso. O MVP deve estar publicado antes de fevereiro.
- **Custo:** perto de zero. Planos gratuitos de alojamento e uma LLM barata ou gratuita.
- **RGPD:**
  - consentimento explícito no link público
  - prazo de retenção configurável por empresa (por omissão 12 meses), depois os dados são apagados
  - o candidato pode pedir a remoção dos seus dados (link no e-mail de confirmação)
  - os dados sensíveis acima não são enviados para a avaliação
- **AI Act:** a triagem de CVs é IA de alto risco. O desenho responde a isso com supervisão humana, explicação de cada nota, registo (log) das avaliações e transparência para o candidato ("este processo usa IA para apoiar o recrutador").

## 5. Abordagens consideradas

| Opção | Prós | Contras |
|---|---|---|
| TypeScript (Node) em tudo | Mais rápido, aproveita o JS do Bordaveiro | Menos pedido nas consultoras e bancos em Portugal |
| **Java (Spring Boot) + front-end em JavaScript** ✅ | Java é muito pedido em estágios em Portugal; o front-end aproveita o JS que o autor já sabe | Curva de aprendizagem maior no Spring |
| Python (FastAPI) | Combina com IA e dados | Menos vagas de estágio de back-end |
| C# (.NET) | Muito pedido em Portugal | Sem vantagem clara sobre Java para o autor |

**Escolhida:** back-end em **Java**, front-end em **JavaScript**. Foi decisão do autor, pelo mercado português e para ter uma interface visualmente cuidada.

## 6. Stack (decisões do Claude, a confirmar)

| Parte | Escolha | Porquê |
|---|---|---|
| Linguagem back-end | Java 25 (LTS, já instalado) + Spring Boot (última versão estável), Maven Wrapper | Versões atuais com suporte longo; o wrapper dispensa instalar o Maven |
| API | REST, documentada com OpenAPI/Swagger | O recrutador técnico pode explorar a API no link |
| Base de dados | PostgreSQL + Flyway (migrações) | SQL a sério e migrações versionadas |
| Autenticação | Spring Security + JWT | Padrão de mercado |
| PDF → texto | Apache PDFBox | Biblioteca Java madura |
| LLM | Spring AI com provedor trocável (por omissão um modelo barato com saída JSON estruturada) | Evita dependência de um fornecedor; custo baixo |
| Front-end | React + Vite + Tailwind CSS | Ainda é JavaScript, mas React é muito pedido nas vagas e Tailwind ajuda a fazer uma interface bonita depressa. Alternativa: JS puro, como no Bordaveiro |
| Testes | JUnit 5, Mockito, Testcontainers (Postgres real nos testes), Vitest no front-end | Aproveita a cadeira de TQS |
| Execução local | Docker Compose (API + Postgres + front-end) | `docker compose up` e funciona |
| CI | GitHub Actions: build e testes em cada push | Badge verde no README |
| Deploy | API em Render/Railway/Fly, Postgres em Neon/Supabase, front-end em Vercel/Netlify (planos gratuitos) | Link público sem custo |

## 7. Modelo de dados (resumo)

Todas as tabelas de negócio têm `empresa_id`. **Toda** consulta filtra pela empresa do utilizador autenticado.

- **empresa**: nome, slug (usado no link público), prazo de retenção
- **utilizador**: empresa, nome, e-mail, hash da palavra-passe, papel (`ADMIN` da empresa ou `RECRUTADOR`)
- **vaga**: empresa, título, descrição, estado (aberta/fechada), token do link público
- **requisito**: vaga, texto (ex.: "Java"), tipo (`OBRIGATORIO`/`DESEJAVEL`), peso
- **candidato**: empresa, nome, e-mail, telefone, consentimento (data, texto aceite), data de expiração dos dados
- **curriculo**: candidato, ficheiro (armazenamento), texto extraído, dados estruturados (JSONB), estado do processamento (`PENDENTE`/`PROCESSADO`/`ERRO`), origem (`LINK`/`UPLOAD`/`EMAIL`)
- **experiencia**, **formacao**, **competencia**, **idioma**: tabelas normalizadas a partir do JSON, para pesquisa e filtros por SQL
- **avaliacao**: vaga, candidato, nota, justificação, requisitos cumpridos/em falta, modelo usado, data (serve também de registo para o AI Act)
- **decisao**: vaga, candidato, recrutador, estado (`EM_ANALISE`/`AVANCA`/`REJEITADO`), data

## 8. Fluxos principais

**Registo de empresa:** página de registo, que cria a empresa e o primeiro utilizador `ADMIN`. O admin convida recrutadores.

**Candidatura pelo link público** (`/vagas/{token}`):
1. O candidato vê a vaga e preenche nome, e-mail e PDF (máx. 5 MB).
2. Aceita o consentimento RGPD (obrigatório).
3. Envia e recebe a confirmação: "recebemos a sua candidatura".
4. O processamento é **assíncrono**: o CV fica `PENDENTE`, um worker extrai o texto, chama a LLM e grava os dados.

**Processamento de CV:**
1. PDFBox extrai o texto. Se vier vazio (PDF digitalizado), o estado passa a `ERRO`, com uma mensagem clara para o recrutador.
2. A LLM recebe o texto e um esquema JSON fixo e devolve os dados estruturados.
3. O back-end **valida** o JSON. Se for inválido, tenta mais uma vez e depois marca `ERRO`.
4. Grava os dados nas tabelas normalizadas.

**Ranking de uma vaga:**
1. **Pré-filtro determinístico** por SQL: candidatos da empresa com competências que batem com os requisitos obrigatórios. Isto é barato e explicável. O pré-filtro **não elimina ninguém**: decide só quem é avaliado pela LLM. Os restantes aparecem numa secção à parte do ranking ("não cumprem os obrigatórios", com os requisitos em falta), e o recrutador pode pedir a avaliação de qualquer um deles.
2. **Avaliação pela LLM** só para os que passam. Recebe os requisitos da vaga e o perfil **sem dados sensíveis** e devolve nota, justificação e requisitos cumpridos/em falta.
3. As avaliações ficam em cache na tabela `avaliacao`. Só são recalculadas se a vaga ou o CV mudarem, ou se o recrutador pedir.
4. O recrutador vê o ranking, abre o perfil, vê o PDF original e marca a decisão.

**Retenção:** uma tarefa agendada diária apaga os candidatos com a data de expiração ultrapassada.

## 9. Ecrãs (front-end)

1. Login / registo de empresa
2. Painel: vagas abertas, nº de candidatos, CVs com erro
3. Vaga: editar requisitos, copiar link público, **ranking**
4. Perfil do candidato: dados extraídos, PDF, avaliações por vaga, decisão
5. Base de candidatos: pesquisa e filtros (competência, anos de experiência, idioma)
6. Página pública da vaga (formulário de candidatura)
7. Definições da empresa: utilizadores, prazo de retenção

```
Vaga: Programador Júnior Java            [Editar] [Copiar link]
Obrigatório: Java, SQL | Desejável: Spring, inglês

#  Candidato      Nota  Porquê                                 Decisão
1  Ana Sousa      92    Java 2 anos, Spring, inglês C1          [Avança]
2  Bruno Lima     78    Java e SQL ok, sem Spring              [Em análise]
3  Carla Dias     61    SQL forte, Java só académico           [Em análise]
⚠ A nota é uma sugestão da IA. A decisão é sua.
```

## 10. Fases

**v1 (MVP, publicar antes de fevereiro)**
- Multiempresa, login, papéis
- Vagas com requisitos
- Link público e upload manual
- Extração com LLM e processamento assíncrono
- Ranking com justificação e decisão do recrutador
- RGPD: consentimento, retenção, pedido de remoção
- Testes, CI, Docker Compose, deploy, README com GIF
- **Dados de demonstração:** empresa fictícia com cerca de 30 CVs fictícios (gerados para o efeito) e uma conta de demo pública

**v2 (depois, se houver tempo)**
- Reencaminhamento de e-mail para `{empresa}@dominio`, via serviço de e-mail de entrada (webhook)
- Pesquisa semântica ("quem trabalhou com pagamentos?"), por exemplo com pgvector
- Exportação para Excel/CSV
- Interface em inglês (ajuda em candidaturas a empresas internacionais)

## 11. Testes (o que tem de estar coberto)

- **Isolamento entre empresas:** testes de integração que garantem que a empresa A nunca lê, altera ou lista dados da empresa B, em todos os endpoints. É o teste mais importante do projeto.
- Validação do JSON da LLM (casos válidos, campos em falta, lixo).
- Cliente da LLM com **mock** nos testes, para que a CI não chame APIs pagas.
- Extração de PDF com ficheiros de exemplo (normal, vazio, digitalizado).
- Pré-filtro e cálculo do ranking.
- Retenção: dados expirados são apagados.
- Front-end: testes dos componentes principais (formulário público, ranking).

## 12. Deixado para quem constrói

- Estrutura de pacotes do Spring e nomes das classes
- Prompt exato e esquema JSON da extração (respeitando os campos da secção 7)
- Escolha final do provedor da LLM e dos serviços de alojamento (critério: gratuito ou quase)
- Armazenamento dos PDFs: na base de dados ou num serviço de ficheiros, o que for mais simples no alojamento escolhido (plano v1: `bytea` no Postgres, máx. 5 MB)
- Envio de e-mails (confirmação com link de remoção): interface própria; na v1 o back-end regista o e-mail em log e o plano de deploy escolhe o fornecedor
- Detalhes visuais da interface, seguindo um estilo limpo e profissional
