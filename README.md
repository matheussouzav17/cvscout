# CVScout

Plataforma de **triagem de currículos com IA** para recrutadores, pensada para várias empresas.

O recrutador cria uma vaga com requisitos e partilha um link público. Os candidatos enviam o CV em PDF. Uma LLM extrai os dados do currículo e, para cada vaga, o sistema mostra um ranking com nota e justificação. **A IA sugere; quem decide é sempre o recrutador.**

Desenhado de raiz para o contexto europeu: **RGPD** (consentimento, prazo de retenção, direito ao apagamento) e **AI Act** (supervisão humana, explicação de cada nota, sem dados sensíveis na avaliação, registo das avaliações).

![Arquitetura do CVScout](docs/img/arquitetura.png)

## Estado

| Parte | Estado |
|---|---|
| [Back-end](backend/README.md): Java 25, Spring Boot 4, PostgreSQL, Spring AI | ✅ v1 concluída, com testes |
| Front-end: React + Vite + Tailwind | 🔜 próximo passo |
| Deploy e conta de demonstração | 🔜 |

## Destaques técnicos

- API REST multiempresa com JWT e papéis (`ADMIN`, `RECRUTADOR`).
- Processamento assíncrono de currículos (PDFBox → LLM → validação → PostgreSQL), com `FOR UPDATE SKIP LOCKED`.
- LLM atrás de uma interface própria: fornecedor trocável e **testes sem chamadas pagas**.
- Pré-filtro determinístico em SQL antes da IA, com normalização ("Inglês" = "ingles", "Node.js" = "nodejs").
- Testes de integração com PostgreSQL real (Testcontainers), incluindo uma bateria que garante que **nenhuma empresa acede a dados de outra** em nenhuma rota.
- Documentação OpenAPI/Swagger e CI no GitHub Actions.

## Documentação

- [Design do sistema](docs/superpowers/specs/2026-12-08-triagem-curriculos-design.md)
- [Plano de implementação do back-end](docs/superpowers/plans/2026-12-08-cvscout-backend.md)
- [Como correr o back-end](backend/README.md)

## Licença

Distribuído sob a licença [MIT](LICENSE): pode usar, modificar e distribuir o código, mantendo o aviso de copyright.
