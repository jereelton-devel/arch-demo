# 002 — Testes de fluxo nas aplicações

- **Status:** concluida (2026-12-03: o usuário pediu para corrigir os bugs primeiro, fase 0; 2026-12-04: fases 1–4
  aprovadas e concluídas)
- **Data:** 2026-12-03
- **Origem:** IMPL025 (planning-0001: testes unitários e de integração) — melhoria técnica
- **Serviços afetados:** SERVICE-DISCOVERY, SERVICE-ROUTER, SERVICE-AUTHORIZATOR, SERVICE-RULES, SERVICE-POSTAL-CODE,
  SERVICE-USERS, SERVICE-USER-ADDRESSES, SERVICE-MAILER, SERVICE-INVOICE, SERVICE-ORDER (fase 0: correções de bugs
  em ROUTER, ORDER, INVOICE, USERS, POSTAL-CODE e RULES; fases 1–4: só testes e, no DISCOVERY, a dependência de
  teste no POM)
- **Depende de:** nenhuma (003 e 015 concluídas)

## Contexto

A política do projeto (AGENTS.md) é que toda verificação automatizada viva **dentro das aplicações**: testes unitários
e de fluxo do contrato HTTP (MockMvc com clients, gateways e repositórios mockados), sem banco e sem rede, rodando no
CI com `./mvnw clean package`. As specs 003 e 015 seguiram esse padrão nos serviços que tocaram, mas os serviços do
núcleo e de usuários ficaram para trás. Inventário em 2026-12-03 (440 testes no total):

| Serviço | Testes | Testes de fluxo (MockMvc) | Falta |
|---|---|---|---|
| DISCOVERY | 0 | — | nenhum teste; o POM nem tem `spring-boot-starter-test` |
| ROUTER | 35 | `run()` do filtro só nos caminhos da 015 | status do serviço (`50001`–`50006`), Access-Code inválido, erros do `check_token`, atalhos (docs, status, token), `50008`/`50010`/`50011`/`50009` pelo `run()` |
| AUTHORIZATOR | 44 | rotas internas (015) | `GET /api/test`, status check; endpoints OAuth2 (ver Riscos) |
| RULES | 3 | — | `POST /check-rules` |
| POSTAL-CODE | 15 | — | `POST /address` (sync, async/webhook, erros no formato legado) |
| USERS | 52 | `/accounts` (015) | CRUD de operador `/users` |
| USER-ADDRESSES | 5 | — | `/addresses` e os clients (USERS, CEP) |
| MAILER | 2 | — | `/messages`, client do USERS, falha de SMTP |
| INVOICE | 6 | — | `/invoices` |
| ORDER, PAYMENT, PARTNER-INTEGRATION, PARTNER-SIMULATOR | 278 | sim | só o status check (R1), onde faltar |

Resultado esperado: todo serviço com o contrato HTTP coberto por testes de fluxo (caminho feliz e cada `errorCode`
do serviço), base de segurança para o upgrade de stack (spec 004), que vai trocar Zuul e OAuth2.

## Escopo

- Dentro:
  - testes de fluxo (MockMvc standalone) e unitários dos clients que faltam, nos serviços da tabela;
  - status check (`.../arch-demo-status` com e sem basic auth) em todos os serviços com controller;
  - DISCOVERY: dependência de teste e teste da segurança (basic auth) do Eureka;
  - documentação do padrão de teste (AGENTS.md, seção "Testes").
- Fora (BACKLOG, se relevante):
  - mudança de contrato além das correções da fase 0. Bug encontrado durante as fases 1–4 é corrigido com um teste
    que o reproduz e registrado na fase 0 (decisão do usuário, ver "Riscos e decisões");
  - endpoints OAuth2 do AUTHORIZATOR (`/oauth/token`, `/oauth/check_token`) em teste de fluxo (ver Riscos);
  - testes de carga, Selenium, cobertura mínima no CI (JaCoCo) e testes com banco real (Testcontainers).

## Requisitos

### Fase 0 — correção de bugs (antes dos testes)

Varredura dos serviços do escopo (2026-12-03). Cada correção tem um teste que falha no código anterior.

- [x] B1 — **ROUTER (segurança):** a checagem de status montava a URL com `getRequestURL()`, que usa o header `Host`
  do cliente; com `Host: atacante` o ROUTER enviava `GET http://atacante/.../arch-demo-status` com o basic auth do
  Eureka (vazamento da credencial e SSRF). Agora usa `router.status-check.base-url`
  (`${ROUTER_SELF_URL:http://localhost:${server.port}}`) + o path normalizado.
- [x] B2 — **ROUTER (segurança):** o atalho da documentação aceitava qualquer path que contivesse `/swagger-ui/` ou
  terminasse em `/swagger-ui` (ex.: `.../service-order/api/orders/swagger-ui/x`), repassando sem Access-Code nem
  token. Agora só `/api-docs[/...]` e `/huntercodexs/arch-demo/<serviço>/swagger-ui[/...]` (raiz do serviço).
- [x] B3 — **ORDER:** se a nota já tinha sido emitida e o pedido não foi atualizado (falha depois da chamada), o
  callback repetido recebia `409 7002` e falhava para sempre (`5012`). O `InvoiceClient` agora reaproveita a nota
  existente (`GET /invoices?orderId=`).
- [x] B4 — **INVOICE:** duas emissões simultâneas do mesmo pedido passavam pela checagem e a segunda batia na chave
  única → 500 `7099`. Agora `409 7002`.
- [x] B5 — **USERS:** o `PUT /users/{id}` do operador trocava o e-mail de um cliente (conta com CPF, spec 015), mas
  a credencial no AUTHORIZATOR continuava com o e-mail antigo (login pelo antigo, e-mail novo sem validação). Agora
  `422 2010` (o e-mail do cliente é o login e não muda pelo CRUD do operador).
- [x] B6 — **POSTAL-CODE:** o CEP não tinha validação de formato e ia cru para a URL do ViaCEP (`../`, letras), que
  respondia 400 e virava 500 `10` com a mensagem da exceção. Agora `@Pattern` (8 dígitos, `-` opcional) → 400 `409`.
  A mensagem de validação legada passou a usar os nomes dos campos (o parse da mensagem da exceção quebrava com os
  argumentos do `@Pattern`).
- [x] B7 — **RULES:** regra inexistente/inativa gerava `NullPointerException`, respondida como "Rules Exception: null";
  erros inesperados expunham a mensagem interna. Agora "Rules NOK" para regra/configuração ausente e "Rules
  Exception" genérico (detalhe só no log). O contrato (`status` false) não muda.
- [x] B8 — **POSTAL-CODE** (achado na fase 2): falha na chamada ao ViaCEP respondia 500 `10` com a mensagem da
  exceção (URL do ViaCEP, detalhes de rede/proxy). Agora a mensagem é genérica ("... AddressClient: address search
  unavailable") e o detalhe fica no log. Código e status HTTP não mudam.

### Padrão comum
- [x] R1 — Cada serviço com controller ganha um teste do status check: `GET {api.prefix}/<path>/arch-demo-status` com
  o basic auth de `eureka.security.login` → 200 `alive`; sem ou com basic errado → o comportamento atual do
  `AliveService` (documentado no teste). Onde já existe `AliveServiceTest`, o teste novo é de fluxo (MockMvc).
- [x] R2 — Padrão dos testes de fluxo (o mesmo do ORDER e do USERS): `MockMvcBuilders.standaloneSetup(controller)`,
  `addPlaceholderValue("api.prefix", ...)`, o `ApiExceptionHandler` do serviço (ou o `CodexsResponserRequestHandler`
  no POSTAL-CODE), Jackson sem timestamps numéricos, service real com repositórios e clients mockados. Um arquivo
  `<Recurso>FlowTest` por controller.

### Núcleo
- [x] R3 — ROUTER, `run()` do filtro com `RestTemplate` e repositório mockados:
  - path suspeito → 400 `50008`; `X-Partner-Code` do cliente → 400 `50010` (antes de qualquer chamada);
  - atalhos sem Access-Code nem token: documentação (`/api-docs`, `swagger-ui`), status (`.../arch-demo-status`) e
    `POST .../oauth/token`;
  - status do serviço: resposta diferente de `alive` → `50001`; HTTP 400/404/500/502/outro e exceção de rede →
    `50002`–`50006` com o status HTTP de `ServiceStatusMessagesSetup`;
  - Access-Code inexistente → 401 `50001`;
  - `check_token` 400/404/500/502/outro/exceção → `50002`/`50004`/`50005`/`50006`/`50007` (status de
    `RouterMessagesSetup`);
  - rota `/internal/` com Access-Code não interno → 403 `50011`; fora das `allowedRoutes` → 403 `50009`; parceiro →
    `X-Partner-Code` injetado; a própria chamada do `check_token` passa sem nova validação.
- [x] R4 — AUTHORIZATOR: `GET .../service-authorizator/api/test` (`SampleController`) e status check. Os endpoints
  OAuth2 continuam cobertos pelos testes unitários dos `Custom*Service` (ver Riscos).
- [x] R5 — DISCOVERY: `spring-boot-starter-test` (escopo `test`) no POM (CRLF preservado) e teste da `SecurityConfig`:
  `GET /eureka/apps` sem credencial → 401, com o basic de demonstração → 200, com senha errada → 401. Contexto do
  Eureka Server sem registro/busca no próprio Eureka (`eureka.client.register-with-eureka=false`,
  `fetch-registry=false`), Zipkin/Logstash desligados no teste.
- [x] R6 — RULES: `POST .../service-rules/api/check-rules` → `{status: true, "Rules OK"}` (regra e configuração
  ativas), `false` "Rules NOK" (inativa), `false` "Rules Exception: ..." (regra inexistente) e corpo ilegível
  (comportamento atual documentado).
- [x] R7 — POSTAL-CODE, `POST .../service-postal-code/api/address` no formato legado (`CodexsResponserDto`):
  - síncrono: CEP no cache (sem chamar o ViaCEP), CEP fora do cache (ViaCEP mockado via `AddressClient`, gravado no
    cache), CEP inexistente, CEP inválido (Bean Validation), regra recusada pelo RULES (`RulesService` mockado);
  - assíncrono (`webhook` preenchido): resposta imediata e `AsyncService` acionado; webhook de rede privada recusado
    quando `WEBHOOK_BLOCK_PRIVATE_NETWORK=true`.

### Usuários e vendas
- [x] R8 — USERS, CRUD de operador `/users`: criar 201 (e-mail normalizado, `status: ACTIVE`), validação `2000`,
  e-mail repetido `2002`, listar (todos e `?email=`), detalhe e 404 `2001`, atualizar (inclusive `2002` com e-mail de
  outro usuário), remover 204 (com remoção da credencial só para quem tem CPF, spec 015).
- [x] R9 — USER-ADDRESSES, `/addresses`: criar 201 com o endereço completado pelo CEP, `3000` (validação), `3002`
  usuário inexistente, `3003` CEP inexistente, `3004`/`3005` falhas do USERS/POSTAL-CODE, listar por `userId`, detalhe
  e 404 `3001`, remover 204. Testes unitários do `UsersClient` e do `CepClient` (respostas e erros do ROUTER/serviço
  → `ApiError`).
- [x] R10 — MAILER, `/messages`: enviar 201 (`JavaMailSender` mockado, mensagem gravada como enviada), `4000`, `4002`
  usuário inexistente, `4003` falha do USERS, `4004` falha de SMTP (e o que fica gravado), listar por `userId`,
  detalhe e 404 `4001`. Teste unitário do `UsersClient`.
- [x] R11 — INVOICE, `/invoices`: emitir 201 (emissor simulado real ou mockado), uma nota por pedido (repetição →
  comportamento atual), validação `7000`, listar por `orderId`, detalhe e 404.

### Documentação
- [x] R12 — AGENTS.md ("Testes (política)"): padrão do R2, lista do que cada serviço cobre e a regra "comportamento
  atual é o contrato"; ESTADO-ATUAL (número de testes, limitação "faltam testes de fluxo" removida) e ROADMAP (IMPL025).

## Contratos

Nenhum contrato HTTP muda. Únicas mudanças fora de `src/test`:
- `platform/service-discovery/pom.xml`: dependência `org.springframework.boot:spring-boot-starter-test` (`test`).
- Se um teste exigir um ponto de injeção (ex.: `Clock`, construtor no lugar de campo `@Autowired`), a mudança é
  mínima, sem alterar comportamento, e registrada em "Riscos e decisões".

## Plano

Uma fase por grupo; ao fim de cada uma: `./mvnw clean package`, spec atualizada, relatório e validação.

1. **Núcleo de infraestrutura:** ROUTER (R3), AUTHORIZATOR (R4), DISCOVERY (R5).
2. **Núcleo de domínio:** RULES (R6), POSTAL-CODE (R7).
3. **Usuários:** USERS (R8), USER-ADDRESSES (R9), MAILER (R10).
4. **Vendas e fechamento:** INVOICE (R11), status check onde ainda faltar (R1 nos serviços de vendas/integração),
   documentação (R12). Como nenhum contrato muda, a collection Bruno roda só como regressão se algum código de
   produção tiver sido tocado (ex.: ponto de injeção).

## Critérios de aceite

- [x] Todo controller da plataforma (exceto os endpoints OAuth2 do AUTHORIZATOR) tem teste de fluxo cobrindo o caminho
  feliz e cada `errorCode` que ele pode devolver.
- [x] Todo serviço tem o status check testado (R1); o DISCOVERY tem a segurança testada (R5).
- [x] Os testes rodam sem banco, sem rede externa e sem a plataforma no ar (o teste do DISCOVERY sobe só o contexto,
  em porta aleatória ou mock).
- [x] `./mvnw clean package` verde, com o número de testes registrado.
- [x] Bugs da fase 0 corrigidos, cada um com teste de regressão; fases 1–4 sem mudança de comportamento além de
  novos bugs registrados na fase 0.

## Riscos e decisões

| Data | Decisão / risco | Motivo |
|---|---|---|
| 2026-12-03 | ~~Proposta: bug encontrado vira item do BACKLOG~~ **Decisão do usuário: corrigir os bugs primeiro** (fase 0), cada um com teste que o reproduz; bugs achados nas fases seguintes também são corrigidos e registrados na fase 0 | a cobertura não deve congelar comportamento errado antes da spec 004 |
| 2026-12-03 | B3: o ORDER reaproveita a nota existente em vez de o INVOICE passar a responder 200 idempotente ao repetir | não muda o contrato do INVOICE (`7002` continua valendo para quem chama sem saber) e o ORDER já é o dono da repetição |
| 2026-12-03 | B5: bloquear a troca (`2010`) em vez de propagar o novo e-mail para a credencial | propagar exigiria rota interna nova no AUTHORIZATOR e uma nova validação de e-mail; troca de e-mail do cliente fica para uma spec própria (BACKLOG) |
| 2026-12-03 | Vistos e não tratados como bug: `AliveService` responde 200 com corpo vazio sem basic auth (o ROUTER só aceita `alive`); `MessageService` não grava falha que não seja `MailException`; verificações de e-mail de usuário removido ficam no banco (o token responde `2005`) | sem efeito errado para o cliente; os dois últimos foram para o BACKLOG |
| 2026-12-03 | ~~Proposta~~ **Aprovada em 2026-12-04** (junto com as fases 1–4): endpoints OAuth2 do AUTHORIZATOR fora dos testes de fluxo | exigem o contexto do Spring Security OAuth2 com `JdbcTokenStore` (banco) ou uma configuração paralela só de teste; estão cobertos pelos testes unitários dos `Custom*Service`, pela pasta 01 da collection e pela verificação manual da 015. A spec 004 (troca do OAuth2 legado) deve trazer esses testes junto com a nova implementação |
| — | Risco: o teste do DISCOVERY sobe o contexto do Eureka Server (mais lento, e os appenders de Logstash/Zipkin tentam conectar) | desligar Zipkin/registro no teste; se o appender Logstash atrapalhar, usar um `logback-test.xml` só com console |
| 2026-12-04 | Fase 1: o `check_token` nunca devolve `50003` (400 do AUTHORIZATOR vira `50002`, token inválido) e as mensagens de `50001`/`50002` ecoam o Access-Code e o token recebidos; o status check sem credencial responde 200 vazio no AUTHORIZATOR | comportamento atual documentado nos testes, sem efeito errado para o cliente (o eco é do próprio valor enviado por ele) |
| 2026-12-04 | Fase 1: regressão Bruno da fase 0 feita com um executor Python dos `.bru` (scratchpad da sessão), pois a máquina não tem `node`/`bru` CLI; os bancos locais foram recriados (`down -v`, autorizado pelo usuário) porque a sessão 1 do simulador estava sem assentos livres | a primeira rodada falhou só no cenário "PIX recusado" por falta de assentos; com os dados recriados, 108/108 |
| 2026-12-04 | Fase 2: comportamento atual documentado nos testes, sem mudança: RULES responde 200 com `status` false para corpo vazio (`{}`) e 400 sem corpo para JSON ilegível; `rules_settings.expiredAt` existe no banco mas não é avaliado; POSTAL-CODE responde 202 com todos os campos `null` no modo assíncrono, trata 403 do ROUTER na chamada ao RULES como `150` (e não `111`) e um corpo nulo do RULES como `999` | sem efeito errado para o cliente; a avaliação do `expiredAt` seria regra nova (BACKLOG se o produto pedir) |
| 2026-12-04 | Fase 2: o bloqueio de webhook para rede privada é `false` por padrão (`WEBHOOK_BLOCK_PRIVATE_NETWORK`), como documentado no README para o ambiente local; ao vivo, `http://169.254.169.254/...` foi aceito (202). Os testes cobrem o modo `true` (R7) | decisão de demonstração já existente; fora do ambiente local a variável deve ser `true` |
| 2026-12-04 | Fase 2: o `AddressFlowTest` usa o `RulesService` real com o `RestTemplate` trocado por `ReflectionTestUtils` e um proxy de `HttpServletRequest` que lê a requisição do MockMvc (`RequestContextHolder`) | testa de ponta a ponta o repasse de `Authorization`/`Access-Code` ao RULES sem mudar código de produção |
| 2026-12-04 | Fase 3: comportamento atual documentado nos testes, sem mudança: USERS recusa e-mail com espaços nas pontas (`@Email` roda antes da normalização, `2000`) e não altera o `status` pelo CRUD; USER-ADDRESSES e MAILER só tratam como "usuário/CEP inexistente" o 404 com `errorCode` do serviço (o 404 do ROUTER, `{"code":50003}`, vira `3004`/`3005`/`4003`); o MAILER guarda a mensagem da falha de SMTP (até 500 caracteres) no histórico, visível em `GET /messages/{id}` | o histórico é a ferramenta de diagnóstico do operador; a resposta do `POST` (`4004`) só traz o id da mensagem |
| 2026-12-04 | Fase 3: os testes unitários dos clients do R9/R10 (`UsersClient`, `CepClient`) ficaram nos testes de fluxo, com os clients reais sobre o `RouterClient` mockado (cada resposta/erro do ROUTER ou do serviço → `ApiError`) | evita duplicar os mesmos casos em dois arquivos |
| 2026-12-04 | Fase 4: o R1 dos serviços de vendas e integração virou um `StatusCheckFlowTest` por serviço (ORDER, PAYMENT, PARTNER-INTEGRATION) com **todos** os controllers carregados, chamando o status de cada rota real | o risco real do status genérico (`/**/arch-demo-status`) é uma rota do serviço capturar o path (o PARTNER-INTEGRATION já evita isso com um lookahead no `showtimeId`); a checagem por mutação (remover o lookahead e ver o teste falhar) foi bloqueada pelo classificador de permissões e não foi feita |
| 2026-12-04 | Fase 4: PARTNER-SIMULATOR fora do R1 (sistema externo, fora do Eureka e do ROUTER, sem status check); INVOICE: `GET /invoices?orderId=0` responde `7000` pelo value object (`invalid orderId: 0`) — comportamento atual documentado | sem efeito errado para o cliente |
| — | Risco: serviços legados com injeção por campo (`@Autowired`) dificultam o MockMvc standalone | preferir `ReflectionTestUtils.setField` (como no `OrderFlowTest`) a mudar código de produção |

## Registro de execução

| Data | O que foi feito | Verificação |
|---|---|---|
| 2026-12-03 | Spec escrita (rascunho) a partir do inventário de testes por serviço (440 testes; DISCOVERY sem testes; RULES, POSTAL-CODE, USER-ADDRESSES, MAILER e INVOICE sem testes de fluxo) | aguardando aprovação |
| 2026-12-03 | **Fase 0 — correção de bugs** (B1–B7): ROUTER (`AccessControlRouterFilter`: URL da checagem de status pela propriedade `router.status-check.base-url`; atalho de documentação por regex), ORDER (`InvoiceClient` reaproveita a nota em `409 7002`), INVOICE (`DataIntegrityViolationException` → `7002`), USERS (`2010`), POSTAL-CODE (`@Pattern` no CEP e mensagem de validação pelos campos), RULES (regra ausente → "Rules NOK"). README: `2010`, validação do CEP e `ROUTER_SELF_URL` | `./mvnw clean package`: BUILD SUCCESS, 456 testes (+16 de regressão: ROUTER 3+4 asserts, ORDER 6, INVOICE 1, USERS 1, POSTAL-CODE 3, RULES 2). Plataforma não subida (Bruno pendente) |
| 2026-12-04 | **Fase 0 — regressão manual.** Plataforma real, com os bancos recriados do zero: collection Bruno 01–16 completa, inclusive a 14. Conferido também direto no ROUTER: `swagger-ui` dentro da rota → 401 `50001`, Swagger da raiz → 200, header `Host` forjado → repassado (checagem de status no `localhost` configurado), CEP `../abc` → 400 `409`, regra inexistente → `Rules NOK` | 108 requisições, 189 asserts, 0 falhas |
| 2026-12-04 | **Fase 1 — núcleo de infraestrutura.** ROUTER (R3): `AccessControlRouterFilterChecksFlowTest` (32 testes do `run()`: `50008`/`50010` antes de qualquer chamada, atalhos de documentação/status/token, status do serviço `50001`–`50006` com o basic do Eureka, Access-Code inexistente/ausente, `check_token` `50002`/`50004`–`50007` com o basic do Access-Code, a própria chamada do `check_token`, `50011`, `50009`, `50014`, `X-Partner-Code` injetado e conta interna sem identidade de parceiro). AUTHORIZATOR (R4 e R1): `controller/SampleFlowTest` (`/api/test` e os status checks de `test`, `token` e `check_token`, com e sem credencial). DISCOVERY (R5): `spring-boot-starter-test` no POM (CRLF preservado) e `SecurityConfigTest` (contexto real em porta aleatória: `/eureka/apps` e `/actuator/health` sem credencial/senha errada → 401, com o basic → 200) | `./mvnw clean package`: BUILD SUCCESS, 495 testes (ROUTER 70, AUTHORIZATOR 47, DISCOVERY 4). Nenhum código de produção alterado |
| 2026-12-04 | **Fase 2 — núcleo de domínio.** RULES (R6 e R1): `controller/RulesFlowTest` (7: regra e configuração ativas, regra ausente/inativa, configuração ausente/inativa, erro de banco genérico, corpo vazio, JSON ilegível, status check). POSTAL-CODE (R7 e R1): `controller/AddressFlowTest` (16: cache sem ViaCEP, repasse das credenciais ao RULES e fallback do Access-Code, ViaCEP com gravação no cache, falha ao gravar, CEP inexistente `120`, falha do ViaCEP `10`, erro inesperado `999`, RULES `140`/`111`/`150`, webhook `202` + `AsyncService`, webhook privado/esquema inválido `130`, `405`, status check), `service/AsyncServiceTest` (3) e `client/AddressClientTest` (3). **B8** corrigido (`AddressClient`), com teste que falha no código anterior | `./mvnw clean package`: BUILD SUCCESS, 524 testes (RULES 12, POSTAL-CODE 40). Plataforma real: Bruno 01–05, 15 e 16 → 45 requisições, 65 asserts, 0 falhas; pelo ROUTER: regra inexistente → 400 `140`, CEP `99999999` → 404 `120`, `GET /address` → 405 |
| 2026-12-04 | **Fase 3 — usuários.** USERS (R8 e R1): `controller/UserFlowTest` (15: criar com normalização, validação `2000`, e-mail repetido `2002` inclusive concorrente, listar/filtrar, detalhe/`2001`, id não numérico, atualizar, erros de atualização, `2010` do cliente, remover com e sem credencial, `2099`, `405`, status check de `/users` e `/accounts`). USER-ADDRESSES (R9 e R1): `controller/UserAddressFlowTest` (12: criar completando pelo CEP com o corpo enviado ao POSTAL-CODE, `3000`, `3002`, `3003`, `3004`/`3005` inclusive 404 do ROUTER, listar/filtrar, detalhe/`3001`, remover, `3099`, `405`, status check). MAILER (R10 e R1): `controller/MessageFlowTest` (11: envio `SENT` com o e-mail montado, `4000`, `4002`, `4003`, `4004` com histórico `FAILED`, mensagem truncada, falha não-SMTP `4099` sem histórico, listar/detalhe/`4001`, `405`, `4099`, status check). Nenhum bug novo; nenhum código de produção alterado | `./mvnw clean package`: BUILD SUCCESS, 562 testes (USERS 68, USER-ADDRESSES 17, MAILER 13). Bruno não executada (nenhum código de produção tocado) |
| 2026-12-04 | **Fase 4 — vendas e fechamento.** INVOICE (R11 e R1): `controller/InvoiceFlowTest` (9: emissão em nome do parceiro com o emissor simulado real, descrição padrão, uma nota por pedido `7002` inclusive concorrente, validação `7000`, listar/filtrar, detalhe/`7001`, `405`, `7099`, status check). R1: `controller/StatusCheckFlowTest` no ORDER, PAYMENT e PARTNER-INTEGRATION (2 cada). R12: AGENTS.md ("Testes (política)": padrão do teste de fluxo, status check, "comportamento atual é o contrato"), ESTADO-ATUAL (testes, cobertura, limitação removida, Bruno 108/108), ROADMAP (IMPL025, 002 concluída), índice das specs. Nenhum bug novo; nenhum código de produção alterado. **Spec concluída** | `./mvnw clean package`: BUILD SUCCESS, 577 testes (INVOICE 16, ORDER 116, PAYMENT 59, PARTNER-INTEGRATION 51). Bruno não executada nesta fase (nenhum código de produção tocado; a última regressão completa foi a da fase 0, 108/108) |
