# 020 — Serviços `cinegate-<nome>` e prefixo único das APIs

- **Status:** concluída (2026-12-04; aprovada pelo pedido do usuário + decisões D1–D4)
- **Data:** 2026-12-04
- **Origem:** melhoria técnica / marca (pedido do usuário em 2026-12-04, após a spec 016)
- **Serviços afetados:** todos os 13 (nome, módulo, configuração); ROUTER (rotas Zuul por recurso, filtro); seeds dos
  bancos (Access-Codes, regras); scripts, collections e documentação
- **Depende de:** 019 (nome CineGate), 016 (contratos atuais)

## Contexto

Os serviços se chamam `service-<nome>` / `SERVICE-<NOME>` e cada API fica sob um prefixo com o nome do serviço
(`/huntercodexs/cinegate/service-users/api/...`). O usuário pediu (2026-12-04):

1. renomear todos os serviços para `cinegate-<nome>` / `CINEGATE-<NOME>`, em código, comentários, citações,
   configurações e documentação;
2. um **prefixo único** para todos os endpoints: `/huntercodexs/api/v1/cinegate`, seguido do recurso
   (`/accounts/me`, `/orders` etc.), sem o nome do serviço no path.

Com o prefixo único, o ROUTER deixa de rotear pelo nome do serviço e passa a rotear **pelo recurso** (cada recurso
pertence a um único serviço). O comportamento da plataforma não muda além dos paths e dos nomes.

## Decisões do usuário

| Id | Decisão |
|---|---|
| D1 | Prefixo único `/huntercodexs/api/v1/cinegate` para todos os endpoints, seguido do recurso |
| D2 | **Renomear tudo**, inclusive registros históricos (specs concluídas, checkpoints). Mensagens de commit já publicadas ficam como estão (reescrever o histórico do git exigiria force push) |
| D3 | `down -v` autorizado para a verificação desta spec |
| D4 | Executar direto: o pedido e as respostas valem como aprovação; a execução fica registrada aqui |

## Escopo

- Dentro:
  - pastas `platform/service-<nome>` → `platform/cinegate-<nome>` (git mv), módulos do POM raiz, `artifactId`/`name`
    `SERVICE-<NOME>` → `CINEGATE-<NOME>`, `spring.application.name` (ids do Eureka/Ribbon/Zuul, pasta de log), classes
    `Service<Nome>Application` → `Cinegate<Nome>Application`;
  - prefixo único em `api.prefix`, `oauth.server.custom.endpoint`, mapeamentos fixos, clients (`RouterClient` e
    constantes de path), seeds (`allowedRoutes`, `anonymousRoutes`, URL do `check_token`), regras (`serviceId`);
  - rotas Zuul por recurso; regex dos paths de documentação no filtro do ROUTER; springdoc por serviço;
  - scripts (`env.sh`, `start-all.sh`, init do MySQL), CI, Bruno (pastas e requisições) → Postman, skills, AGENTS,
    CLAUDE, README, specs, planning, checkpoints, `ATUALIZACOES-PENDENTES.md` (os diagramas são do usuário).
- Fora:
  - pacotes Java (`com.huntercodexs.cinegate.<servico>`) e bancos (`cinegate_<servico>`): já não têm `service`;
  - tabela legada `address_service_demo` do POSTAL-CODE (nome de tabela, não de serviço);
  - API do PARTNER-SIMULATOR (`/partner-simulator/api`): simula o sistema **externo** do parceiro, fora do ROUTER; só o
    módulo/nome do serviço muda;
  - mensagens de commit já publicadas (D2);
  - diagramas e imagens (`resources/diagrams`, `resources/midias`): anotados em `ATUALIZACOES-PENDENTES.md`.

## Requisitos

- [x] R1 — Nomes: `service-<nome>` → `cinegate-<nome>`, `SERVICE-<NOME>` → `CINEGATE-<NOME>`,
  `Service<Nome>` → `Cinegate<Nome>` (classes de aplicação), em todo o repositório (exceto o que está "Fora").
- [x] R2 — Prefixo único `P = /huntercodexs/api/v1/cinegate` em todos os serviços atrás do ROUTER:
  `api.prefix=P`; OAuth2 em `P/oauth/token` e `P/oauth/check_token`; endpoint de teste do AUTHORIZATOR em `P/test`.
- [x] R3 — Rotas Zuul por recurso (tabela em "Contratos"); `/admin/**` (DISCOVERY) sem mudança.
- [x] R4 — Documentação: `springdoc.swagger-ui.path=P/docs/cinegate-<nome>/swagger-ui` e
  `springdoc.api-docs.path=/api-docs/cinegate-<nome>`; o filtro do ROUTER libera só esses paths (regex atualizado).
- [x] R5 — Status check: continua `{path}/cinegate-status`, agora roteado pelo recurso (o ROUTER chama o mesmo
  serviço do recurso pedido).
- [x] R6 — Seeds: `allowedRoutes`/`anonymousRoutes` dos Access-Codes com os paths novos (parceiro: `P/partners`; app:
  `P/accounts/`, `P/partners$`, `P/partners/*/showtimes`, `P/orders`), URL do `check_token`, `serviceId` das regras.
- [x] R7 — Testes (`./mvnw clean package`) e collection Bruno completa (pastas 01–17) com os paths novos, sem falhas;
  Swagger de cada serviço acessível pelo ROUTER.
- [x] R8 — Finais de linha preservados (CRLF nos arquivos legados).

## Contratos

Prefixo `P = /huntercodexs/api/v1/cinegate`. Os recursos não mudam; só o prefixo.

| Rota Zuul (`P/...`) | Serviço |
|---|---|
| `oauth/**`, `test/**`, `internal/customers/**` | CINEGATE-AUTHORIZATOR |
| `check-rules/**` | CINEGATE-RULES |
| `address/**` | CINEGATE-POSTAL-CODE |
| `accounts/**`, `users/**`, `internal/users/**` | CINEGATE-USERS |
| `addresses/**` | CINEGATE-USER-ADDRESSES |
| `messages/**` | CINEGATE-MAILER |
| `partners/**` | CINEGATE-PARTNER-INTEGRATION |
| `orders/**`, `internal/orders/**`, `internal/partner-events/**` | CINEGATE-ORDER |
| `payments/**`, `internal/payments/**` | CINEGATE-PAYMENT |
| `invoices/**`, `internal/invoices/**` | CINEGATE-INVOICE |
| `docs/cinegate-<nome>/**`, `/api-docs/cinegate-<nome>/**` | o serviço do nome |

Exemplos: `POST P/oauth/token`, `GET P/accounts/me`, `POST P/orders/{id}/confirm`, `GET P/partners/me/invoices`,
`POST P/address` (CEP). Códigos de erro sem mudança. Path fora das rotas → 404 do Zuul, como hoje.

## Plano

1. Prefixo único: substituição dos prefixos antigos (código, testes, propriedades, seeds, Bruno, docs).
2. ROUTER: rotas Zuul por recurso, regex de documentação, testes.
3. Nomes: git mv das pastas, `artifactId`, `spring.application.name`, classes de aplicação, scripts, docs.
4. `./mvnw clean package`; ajustes.
5. `down -v`, subida, Bruno completa, Swagger pelo ROUTER, `stop-all.sh`.
6. Docs (ESTADO-ATUAL, ROADMAP, índice, README, AGENTS/CLAUDE, skills, `ATUALIZACOES-PENDENTES.md`, CONTEXT).

## Critérios de aceite

- [x] Nenhuma ocorrência de `service-<nome>`/`SERVICE-<NOME>` dos 13 serviços nem de `/huntercodexs/cinegate/` fora do
  que está em "Fora".
- [x] `./mvnw clean package` verde, com o mesmo número de testes (631).
- [x] Bruno completa (01–17) sem falhas com os bancos recriados; Swagger de cada serviço pelo ROUTER.
- [x] CRLF preservado (`git diff --stat` coerente).

## Riscos e decisões

| Data | Decisão / risco | Motivo |
|---|---|---|
| 2026-12-04 | D1–D4 do usuário (tabela acima) | pedido do usuário |
| 2026-12-04 | Roteamento por recurso no ROUTER | consequência do prefixo único: o path não diz mais o serviço; cada recurso tem um dono |
| 2026-12-04 | `P/test` para o endpoint de exemplo do AUTHORIZATOR | mantém o recurso existente sem o nome do serviço |
| 2026-12-04 | Swagger em `P/docs/cinegate-<nome>/swagger-ui` | com o prefixo único, o nome do serviço só aparece na documentação, que é por serviço |
| 2026-12-04 | Mantidos: menções históricas ao mapeamento da spec 019 (`/huntercodexs/arch-demo/<service>/api` → `/huntercodexs/cinegate/<service>/api`), cabeçalhos "SERVICE DISCOVERY" das propriedades (conceito do Eureka, não nome de serviço), constantes Java `SERVICE_*` do ROUTER (códigos de erro) e o `serviceId` de exemplo `SERVICE-PLUS` das regras (não é um serviço da plataforma) | não são nomes `service-<nome>` dos 13 serviços |
| — | Risco: recurso novo de um serviço precisa de rota Zuul própria (antes bastava o prefixo do serviço) | registrado na skill `new-service` e no AGENTS |
| — | Risco: bancos antigos guardam os paths antigos nos Access-Codes | recriar com `down -v` (D3) ou atualizar `access_control_router` e `rules` |

## Registro de execução

| Data | O que foi feito | Verificação |
|---|---|---|
| 2026-12-04 | Spec escrita com as decisões D1–D4 do usuário | — |
| 2026-12-04 | **Execução:** prefixo único (`api.prefix`, `oauth.server.custom.endpoint`, mapeamento fixo do `/test` do AUTHORIZATOR, clients, seeds, testes, Bruno e docs; 392 trocas em 188 arquivos, em bytes para preservar o CRLF); ROUTER com 22 rotas Zuul por recurso + documentação por serviço e regex de documentação `P/docs/cinegate-<nome>/swagger-ui`; testes do ROUTER ajustados para a rota do parceiro `P/partners` (limites de segmento `partnersx`/`partners-x`); `git mv` das 13 pastas, das 3 classes `Service*Application` → `Cinegate*Application` e das pastas Bruno 02/03; nomes `service-<nome>`/`SERVICE-<NOME>` → `cinegate-<nome>`/`CINEGATE-<NOME>` (859 trocas em 231 arquivos, inclusive histórico, D2); formas abreviadas `.../service-<x>/api/...` dos docs → `.../<recurso>`; futuro gateway de parceiros `cinegate-partner-edge`; AGENTS, skills `new-service`/`spec`, `_template`, baseline, README, ESTADO-ATUAL, ROADMAP, índice, CONTEXT e `ATUALIZACOES-PENDENTES.md` (S1, S2, N4). `requisitos-de-hardware.md` sem mudança (nenhum processo ou configuração de JVM novo) | `./mvnw clean package`: **631 testes, 0 falhas** (igual antes). Bancos recriados (`down -v`, D3): seeds com `P/partners`, `P/accounts/...` e `CINEGATE-POSTAL-CODE`; 11 apps `CINEGATE-*` UP no Eureka, sem `Access denied`. **Bruno 01–17: 135 requisições, 247 asserts, 0 falhas.** Swagger dos 8 serviços pelo ROUTER (`P/docs/cinegate-<nome>/swagger-ui/index.html` 200, `swagger-config` 200, `/api-docs/cinegate-<nome>` com os paths `P/...`); path antigo `/huntercodexs/cinegate/service-users/api/users` → 404. Postman regenerada (135 requisições). Busca final: nenhum `service-<nome>`/`SERVICE-<NOME>` dos 13 serviços nem `/huntercodexs/cinegate/` fora das menções históricas listadas |
