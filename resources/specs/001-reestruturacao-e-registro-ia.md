# 001 — Reestruturação do repositório e registro de trabalho de IA

- **Status:** concluida
- **Data:** 2026-12-03
- **Origem:** IMPL001 (iniciar o projeto conforme já está definido e estruturado)
- **Serviços afetados:** nenhum (sem alteração em código Java)
- **Depende de:** nenhuma

## Contexto

O repositório foi reorganizado: `microservices/` → `platform/`, `midias/`/`diagram/` → `resources/`, novos diagramas
em `resources/diagrams/` e o planejamento do produto em `resources/planning/planning-0001.md`. Nessa mudança,
`specs/` e `support/scripts/` (nunca versionados) se perderam, e `AGENTS.md`/`CLAUDE.md` ficaram vazios. Skills,
README e `docker-compose.yml` ainda apontavam para os caminhos antigos.

## Decisões do usuário

- Recriar a estrutura em `resources/` **sem smoke tests**: os testes de fluxo ficam dentro das aplicações
  (JUnit 4 + Mockito).
- As divergências do planning (JWT, API-first, Java 11, observabilidade, K8s, frontend) viram specs futuras no
  `ROADMAP.md`, sem mudança de código agora.
- Integração com parceiros **nos dois sentidos** como alvo (spec 003).

## Requisitos

- [x] R1 — Corrigir caminhos: seed do `docker-compose.yml` (`../../../platform`) e `.gitignore`
  (`resources/support/.run/`).
- [x] R2 — Recriar `resources/support/scripts/` (`env.sh`, `build-all.sh`, `start-all.sh`, `stop-all.sh`,
  `status.sh`, `generate-collections.py`) sem smoke test.
- [x] R3 — Recriar `resources/specs/` (índice, template, baseline 000, ROADMAP, ESTADO-ATUAL, BACKLOG, esta spec).
- [x] R4 — Recriar `AGENTS.md` e `CLAUDE.md` e atualizar as skills (`spec`, `run-local`, `new-service`) com os
  caminhos novos e a política de testes.
- [x] R5 — Atualizar o README (caminhos, imagens, estrutura, comandos, sem smoke test).

## Riscos e decisões

| Data | Decisão / risco | Motivo |
|---|---|---|
| 2026-12-03 | A collection **Bruno** passa a ser a fonte da verdade; `generate-collections.py` converte Bruno → Postman (antes, as duas eram geradas de uma definição em Python, que se perdeu) | evita manter as requisições em dois lugares; o conversor falha explicitamente se encontrar um script Bruno não suportado |
| 2026-12-03 | A antiga spec 003 (vendas) foi absorvida pela baseline 000; a numeração recomeça em 001 | o histórico não existe mais |
| 2026-12-03 | `start-all.sh` aguarda o ROUTER e os 10 serviços de aplicação no Eureka; o simulador não registra | igual ao comportamento anterior |

## Registro de execução

| Data | O que foi feito | Verificação |
|---|---|---|
| 2026-12-03 | Análise dos diagramas (`resources/diagrams`, exceto `old/`) e do planning-0001; recriação de scripts, specs, AGENTS/CLAUDE, skills e README | `bash -n` em todos os scripts; `status.sh` executado; `docker compose config` OK; Postman regenerada equivalente à anterior (mesmas 45 requisições; mudam só a descrição e a ordem das variáveis); `./mvnw clean package` BUILD SUCCESS (31 classes, 128 testes, 0 falhas) |
