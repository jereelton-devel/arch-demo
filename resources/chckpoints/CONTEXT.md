# CONTEXT — checkpoint do trabalho (2026-12-03)

Documento para retomar o trabalho em outra sessão sem o histórico da conversa. Regras gerais do repositório:
`AGENTS.md` (canônico) e `CLAUDE.md`. Estado do projeto: `resources/specs/ESTADO-ATUAL.md`, `ROADMAP.md`,
`BACKLOG.md`.

- **Branch:** `refactor/cinema-case` (principal: `main`). Último commit: `92432e8 wip: refatoracao de projeto`, feito pelo
  usuário, com tudo até a spec 015 inclusive.
- **Não commitado:** spec 002 (rascunho e fase 0) e as correções de bugs B1–B7. Ver a seção 6.

---

## 1. Objetivo do projeto ou atividade

- **Projeto:** ARCH DEMO, uma plataforma demonstrativa de microsserviços Java/Spring para venda de ingressos de cinema
  como serviço.
  - Parceiros (operadores de cinema) integram o sistema deles à plataforma, e o cliente final compra por ela.
  - Requisitos de produto: `resources/planning/planning-0001.md` (RF001–RF020, IMPL001–IMPL043).
- **Forma de trabalho:** spec-driven.
  - Cada mudança não trivial ganha uma spec em `resources/specs/`, aprovada antes da implementação.
  - A implementação é feita fase por fase, e o usuário valida cada fase.
- **Atividade atual:** spec 002 — *Testes de fluxo nas aplicações*
  (`resources/specs/002-testes-de-fluxo-nas-aplicacoes.md`).
  - A fase 0 (correção de bugs) foi pedida pelo usuário ("primeiro corrige os bugs") e está **concluída**.
  - As fases 1–4 (testes) **ainda não foram aprovadas**.

## 2. Contexto técnico e arquitetural

- **Stack (não atualizar sem spec):**
  - Java 1.8, Spring Boot 2.0.1.RELEASE, Spring Cloud Finchley.RC1 (ROUTER: Finchley.M9).
  - Eureka, Zuul, Ribbon, Hystrix, Sleuth.
  - Spring Security OAuth2 legado com `JdbcTokenStore`.
  - JPA/Hibernate + MySQL 8 (porta 3708; um banco por serviço, sem FK entre serviços).
  - Lombok, springdoc 1.6.4, JUnit 4 + Mockito.
- **Ambiente da máquina:** JDK `~/.jdk/jdk1.8.0_212`; build com `./mvnw`.
- **Módulos:** cada serviço é um projeto Maven independente em `platform/`; o `pom.xml` da raiz só agrega.
- **Serviços:** 13 — DISCOVERY :33000, ROUTER :33001, AUTHORIZATOR, RULES, POSTAL-CODE, USERS, USER-ADDRESSES, MAILER,
  PARTNER-INTEGRATION, ORDER, PAYMENT, INVOICE, PARTNER-SIMULATOR :33010 (externo, fora do Eureka e do ROUTER).
- **Comunicação:** cliente → ROUTER → serviço. As chamadas entre serviços também passam pelo ROUTER (`RouterClient`),
  repassando `Authorization: Bearer` e `Access-Code`.
- **Filtro do ROUTER** (`AccessControlRouterFilter.run()`), na ordem:
  1. Path suspeito → 400 `50008`.
  2. `X-Partner-Code` enviado pelo cliente → 400 `50010`; `X-Customer-Id` enviado pelo cliente → 400 `50012`.
  3. Atalhos sem autenticação: documentação, status (`.../arch-demo-status`) e `POST .../oauth/token`.
  4. Checagem de status do serviço → `50001`–`50006`.
  5. Access-Code inexistente → 401 `50001`.
  6. `check_token` no AUTHORIZATOR.
  7. Regras sobre o token e a rota:
     - token de outro client → `50014`;
     - rota `/internal/` com Access-Code não interno → `50011`;
     - rota fora das `allowedRoutes` → `50009`;
     - Access-Code de cliente sem cliente logado → `50013`.
  8. Injeta `X-Partner-Code` / `X-Customer-Id`.
- **Accounts and Access-Codes:**
  - Internal account: `arch_demo_internal` + `SYS-INTERNAL`.
  - Customer app: `arch_demo_customer_app` + `APP-WEB`, from spec 015.
  - Partner: `arch_demo_partner_cine_demo` + `PTN-CINE-DEMO`.
- **Erros:**
  - Serviços novos respondem `{"errorCode","message"}`.
  - POSTAL-CODE mantém o formato legado (`CodexsResponserDto`: `errorCode`, `message`; validação = HTTP 400 com
    `errorCode` 409).
  - O ROUTER responde `{"code","message"}`.
- **Faixas de erro:**

  | Serviço | Faixa |
  |---|---|
  | USERS | 2000–2099 |
  | USER-ADDRESSES | 3000–3099 |
  | MAILER | 4000–4099 |
  | ORDER | 5000–5099 |
  | PAYMENT | 6000–6099 |
  | INVOICE | 7000–7099 |
  | PARTNER-INTEGRATION | 8000–8099 |
  | PARTNER-SIMULATOR | 9000–9099 |
  | AUTHORIZATOR | 10000–10099 |
  | próximo serviço | 11000–11099 |
  | ROUTER | 50001–50014 |

## 3. Requisitos funcionais e não funcionais

- **Specs concluídas:**
  - 000 Baseline.
  - 001 Reestruturação.
  - 003 Compra em tempo real e integração bidirecional com parceiros.
  - 015 Contas do cliente final.
- **Spec 002 (em andamento):**
  - Todo controller com teste de fluxo (MockMvc standalone), cobrindo o caminho feliz e cada `errorCode`.
  - Status check testado em todos os serviços.
  - Teste do basic auth do DISCOVERY.
  - Sem banco, sem rede, sem a plataforma no ar.
- **Política de testes (AGENTS.md):** não há smoke tests externos. A collection Bruno
  (`resources/support/bruno/arch-demo`) serve de verificação **manual** ponta a ponta.
- **Requisitos não funcionais do repositório:**
  - Respostas e documentação em pt-br; identificadores de código em inglês.
  - Preservar CRLF/LF: `application.properties` e os POMs dos serviços são CRLF. Conferir com `grep -c $'\r'` antes e
    `git diff --stat` depois.
  - Credenciais só de demonstração, via `${VAR:default}`.
  - Não commitar nem pushar sem pedido explícito. Não alterar `LICENSE`.
  - Não usar `trash/`, `resources/diagrams/old/` nem `tasks.ods`. Os diagramas são editados pelo usuário.

## 4. Decisões técnicas tomadas e suas justificativas

**Spec 002**

| Decisão | Justificativa |
|---|---|
| **Corrigir os bugs primeiro** (fase 0), cada um com teste que falha no código anterior. Bugs achados nas fases 1–4 também são corrigidos e registrados na fase 0. | Decisão do usuário. **Descartada:** a proposta inicial de mandar bugs para o BACKLOG e só documentar o comportamento atual. |
| Endpoints OAuth2 do AUTHORIZATOR (`/oauth/token`, `check_token`) **fora** dos testes de fluxo. | Exigiriam `JdbcTokenStore`/banco. Continuam cobertos por testes unitários dos `Custom*Service`, pela pasta Bruno 01 e pela spec 004. É uma proposta ainda **não aprovada** explicitamente. |
| Serviços legados com `@Autowired` em campo: preferir `ReflectionTestUtils.setField` ou atribuir o campo package-private no teste. | Evita mudar código de produção. |
| B3: o ORDER reaproveita a nota existente. | O INVOICE continua respondendo `409 7002`, sem mudar o contrato dele. |
| B5: bloquear a troca de e-mail do cliente pelo CRUD do operador (`2010`). | Propagar para a credencial exigiria rota interna nova e nova validação do e-mail. A troca de e-mail do cliente foi para o BACKLOG. |
| Não tratados como bug: `AliveService` responde 200 com corpo vazio sem basic auth. | O ROUTER só aceita `alive`. |
| MAILER não grava falha que não seja `MailException`; verificações de e-mail de usuário removido ficam no banco. | Sem efeito errado para o cliente; os dois foram para o BACKLOG. |

**Specs anteriores** (vigentes; detalhes nas specs)

- Partner integration goes both ways and always through the ROUTER, with HMAC on partner events (spec 003).
- The customer principal is `customer:{userId}`, and the ROUTER injects `X-Customer-Id` (spec 015).
- Route patterns: prefix by segment, `*` = one segment, `$` = exact path.

## 5. Implementações realizadas

### Implementado e commitado (até `92432e8`)

- Specs 000, 001, 003 e 015 completas.
  - Spec 015: contas do cliente final.
  - Fase 6 da 015:
    - pasta Bruno `16 Customer Account` com 28 requisições;
    - Postman regenerada: 15 pastas / 108 requisições;
    - docs atualizados.
- Verificação naquela época: 440 testes; Bruno 94/94 nas pastas 01–13, 15 e 16.

### Implementado e NÃO commitado (spec 002, fase 0)

1. **B1 — ROUTER (segurança):** a checagem de status montava a URL com `getRequestURL()`, ou seja, a partir do header
   `Host`. Isso vazava o basic auth do Eureka e permitia SSRF.
   - Novo campo `statusCheckBaseUrl` (`@Value("${router.status-check.base-url}")`) e método estático
     `statusCheckUrl(baseUrl, path)`.
   - `run()` passou a chamar `checkServiceStatus(statusCheckUrl(statusCheckBaseUrl, path))`.
   - Propriedade nova:
     `router.status-check.base-url=${ROUTER_SELF_URL:http://localhost:${server.port}}`.
2. **B2 — ROUTER (segurança):** `isDocumentationPath` passou a usar a regex
   `^(/api-docs(/.*)?|/huntercodexs/arch-demo/[a-z0-9-]+/swagger-ui(/.*)?)$`. Antes, qualquer path com `/swagger-ui/`
   passava sem autenticação.
3. **B3 — ORDER:** `InvoiceClient`.
   - Em `409` com `"errorCode":7002`, `isAlreadyIssued()` → `existingInvoice(orderId)`, que faz
     `GET /huntercodexs/arch-demo/service-invoice/api/invoices?orderId={orderId}` (`InvoiceCallResponseDto[]`) e
     reaproveita a nota.
   - Constante `ALREADY_ISSUED = 7002`.
4. **B4 — INVOICE:** `InvoiceService.issue` captura `DataIntegrityViolationException` no `save` →
   `ApiError.INVOICE_ALREADY_ISSUED` (409 `7002`).
5. **B5 — USERS:**
   - Novo `ApiError.CUSTOMER_EMAIL_LOCKED` (422 `2010`).
   - `UserService.update` chama `ensureCustomerEmailIsKept(entity, email)`: se o usuário tem `document` (CPF) e o
     e-mail normalizado muda, recusa.
6. **B6 — POSTAL-CODE:**
   - `AddressRequestDto.postalCode` ganhou `@Pattern(regexp = "\\d{5}-?\\d{3}")`.
   - `CodexsResponserRequestHandler.getCauseArgumentError` agora usa os nomes de campo do `BindingResult` (ordenados,
     separados por vírgula), no lugar do parse da mensagem da exceção.
   - Resposta: 400 `errorCode` 409 `"Missing Data [postalCode], please check the request"`.
7. **B7 — RULES:** `RulesService.checkRules` reescrito.
   - Regra ou configuração ausente/inativa → `status=false`, "Rules NOK", sem NPE.
   - Exceção inesperada → "Rules Exception", com o detalhe só no log.

**Verificação:** `./mvnw clean package` → BUILD SUCCESS, **456 testes**, 0 falhas. Os testes novos/alterados:

| Serviço | Classe de teste | O que foi adicionado |
|---|---|---|
| ROUTER | `AccessControlRouterFilterFlowTest` | `statusCheckIgnoresTheHostHeaderOfTheRequest`, `swaggerUiInsideAnApiRouteIsNotADocumentationShortcut`, `documentationOfAServiceIsForwardedWithoutAccessCode`; o `setUp` agora define `statusCheckBaseUrl` |
| ROUTER | `AccessControlRouterFilterTest` | 4 asserts novos em `isDocumentationPath` |
| ORDER | `InvoiceClientTest` (novo) | 6 testes |
| INVOICE | `InvoiceServiceTest` | `concurrentInvoiceOfTheSameOrderIsRejectedAsAlreadyIssued` |
| USERS | `UserServiceTest` | `updateCannotChangeTheEmailOfACustomerAccount` |
| POSTAL-CODE | `controller/AddressValidationFlowTest` (novo) | 3 testes |
| RULES | `RulesServiceTest` | `unknownRules` ajustado, mais `missingSettingsIsRulesNok` e `unexpectedErrorDoesNotExposeItsMessage` |

**Docs atualizados:**
- README: código `2010`, validação do CEP, variável `ROUTER_SELF_URL`.
- Spec 002: status em-andamento, seção "Fase 0" com B1–B7 marcados, decisões e registro de execução.
- BACKLOG: 3 itens novos — troca de e-mail do cliente, falhas não-SMTP no MAILER, verificações órfãs.
- ESTADO-ATUAL e ROADMAP: 456 testes; 002 em andamento.
- Índice das specs (`resources/specs/README.md`): 002 em-andamento.

### Planejado (spec 002, fases 1–4, NÃO iniciado)

1. **Fase 1:**
   - ROUTER R3: `run()` completo, com códigos `50001`–`50011`, atalhos e erros do `check_token`/status;
   - AUTHORIZATOR R4: `GET .../service-authorizator/api/test` e status;
   - DISCOVERY R5: `spring-boot-starter-test` no POM (CRLF) e teste do basic auth em `/eureka/apps`.
2. **Fase 2:** RULES R6 (`POST /check-rules`) e POSTAL-CODE R7 (`POST /address`: sync, async/webhook, erros legados).
3. **Fase 3:** USERS R8 (CRUD `/users`), USER-ADDRESSES R9 (`/addresses` + `UsersClient`/`CepClient`) e MAILER R10
   (`/messages` + `UsersClient`).
4. **Fase 4:** INVOICE R11 (`/invoices`), R1 (status check nos serviços de vendas) e R12 (AGENTS.md "Testes",
   ESTADO-ATUAL, ROADMAP IMPL025).

## 6. Arquivos e componentes envolvidos

**Modificados, não commitados**

- `README.md`
- ROUTER:
  - `platform/service-router/src/main/java/com/huntercodexs/archdemo/router/config/filter/AccessControlRouterFilter.java`
  - `platform/service-router/src/main/resources/application.properties` (CRLF preservado; 216 linhas)
  - `platform/service-router/src/test/java/com/huntercodexs/archdemo/router/config/filter/AccessControlRouterFilterFlowTest.java`
  - `platform/service-router/src/test/java/com/huntercodexs/archdemo/router/config/filter/AccessControlRouterFilterTest.java`
- ORDER: `platform/service-order/src/main/java/com/huntercodexs/archdemo/order/client/InvoiceClient.java`
- INVOICE:
  - `platform/service-invoice/src/main/java/com/huntercodexs/archdemo/invoice/service/InvoiceService.java`
  - `platform/service-invoice/src/test/java/com/huntercodexs/archdemo/invoice/service/InvoiceServiceTest.java`
- USERS:
  - `platform/service-users/src/main/java/com/huntercodexs/archdemo/users/config/error/ApiError.java`
  - `platform/service-users/src/main/java/com/huntercodexs/archdemo/users/service/UserService.java`
  - `platform/service-users/src/test/java/com/huntercodexs/archdemo/users/service/UserServiceTest.java`
- POSTAL-CODE:
  - `platform/service-postal-code/src/main/java/com/huntercodexs/archdemo/postalcode/dto/AddressRequestDto.java`
  - `platform/service-postal-code/src/main/java/com/huntercodexs/archdemo/postalcode/config/codexsresponser/handler/CodexsResponserRequestHandler.java`
- RULES:
  - `platform/service-rules/src/main/java/com/huntercodexs/archdemo/rules/service/RulesService.java`
  - `platform/service-rules/src/test/java/com/huntercodexs/archdemo/rules/service/RulesServiceTest.java`
- Specs: `resources/specs/BACKLOG.md`, `ESTADO-ATUAL.md`, `README.md`, `ROADMAP.md`

**Novos, não versionados**

- `resources/specs/002-testes-de-fluxo-nas-aplicacoes.md`
- `platform/service-order/src/test/java/com/huntercodexs/archdemo/order/client/InvoiceClientTest.java`
- `platform/service-postal-code/src/test/java/com/huntercodexs/archdemo/postalcode/controller/AddressValidationFlowTest.java`
- `resources/chckpoints/CONTEXT.md` (este arquivo)

**Inventário de testes antes da 002** (base do escopo)

| Serviço | Testes | Teste de fluxo |
|---|---|---|
| DISCOVERY | 0 | — (o POM não tem `spring-boot-starter-test`) |
| RULES | 3 | não |
| POSTAL-CODE | 15 | não |
| USER-ADDRESSES | 5 | não |
| MAILER | 2 | não |
| INVOICE | 6 | não |
| ROUTER | 35 | parcial |
| AUTHORIZATOR | 44 | só as rotas internas |
| USERS | 52 | só `/accounts` |
| ORDER, PAYMENT, PARTNER-INTEGRATION, PARTNER-SIMULATOR | — | já cobertos |

**Padrão de referência para testes de fluxo:** `OrderFlowTest`, `AccountFlowTest` (USERS) e
`AccessControlRouterFilterFlowTest` (`RequestContext` do Zuul com `MockHttpServletRequest`, `RestTemplate` e
repositório mockados).

## 7. Problemas encontrados e respectivas soluções

- **Compilação do `RulesServiceTest`:** faltavam os imports estáticos `assertEquals` e `verifyZeroInteractions`
  (o arquivo usa imports estáticos individuais). Foram adicionados.
- **Validação legada do POSTAL-CODE:** com `@Pattern`, a mensagem antiga (parse de `"; default message"`) sairia com o
  regex e as flags embutidos. A solução foi o handler passar a usar o `BindingResult`.
- **`docker compose ... down -v` negado pelo classificador de permissões** (sessões anteriores). Não rodar sem
  autorização explícita do usuário. Sugestão: o próprio usuário executa
  `! docker compose -f resources/support/docker/docker-compose.yml down -v && docker compose -f resources/support/docker/docker-compose.yml up -d`.
- **Pasta Bruno 14:** cancela uma sessão do simulador; repeti-la exige `down -v`. Item no BACKLOG.

## 8. Pendências e atividades não concluídas

1. **Regressão pela collection Bruno após a fase 0 não executada.** O filtro do ROUTER mudou (B1/B2), assim como
   POSTAL-CODE, USERS, ORDER e INVOICE.
   - Subir: `resources/support/scripts/start-all.sh`, conferir com `status.sh`, rodar Bruno 01–16 (a 14 depende de
     `down -v`) e depois `stop-all.sh`.
   - Quando a plataforma for subida, registrar o resultado na spec 002 (fase 0).
2. **Spec 002 aguardando aprovação das fases 1–4**, inclusive a decisão de deixar os endpoints OAuth2 fora dos testes
   de fluxo. A pergunta feita ao usuário foi: "Aprova seguir com a fase 1 (ROUTER, AUTHORIZATOR e DISCOVERY)?".
3. **Commit da fase 0:** pendente, só quando o usuário pedir. Padrão de mensagem: `tipo: [estado] [contexto] descrição`.
4. A collection Bruno não precisou mudar: nenhum contrato de sucesso mudou. Só surgiram o erro `2010` e a validação do
   CEP.

## 9. Próximos passos

**Primeira atividade ao retomar:** perguntar ao usuário se aprova as fases 1–4 da spec 002 e se quer a regressão Bruno
da fase 0 antes. Se a regressão for aprovada, subir a plataforma e rodar a collection (pastas 01–13, 15 e 16).

Depois:
1. Fase 1 da spec 002: ROUTER R3, AUTHORIZATOR R4, DISCOVERY R5.
   - DISCOVERY: subir o contexto do Eureka Server no teste com `register-with-eureka=false`, `fetch-registry=false` e
     Zipkin desligado.
2. Ao fim de cada fase:
   - `./mvnw clean package`;
   - atualizar a spec (checkboxes, Riscos e decisões, Registro de execução);
   - relatório com os serviços afetados e o que foi verificado;
   - pedir validação.
3. Fases 2, 3 e 4, e então fechar a spec 002: AGENTS.md "Testes", ESTADO-ATUAL, ROADMAP (IMPL025), status concluida.
4. Próximas specs do ROADMAP (recomendação dada ao usuário): 004 Upgrade de stack, depois 005/006/007/012.
   - Questão aberta das 008/009: quem é dono de salas e sessões, a plataforma ou o parceiro.

## 10. Observações importantes para evitar decisões equivocadas ou retrabalho

- **Fase 0 da 002 encerrada:** não refazer a varredura. O que foi visto e deliberadamente **não** tratado está em
  "Riscos e decisões" da spec 002 e no BACKLOG.
- **ROUTER:**
  - Nunca voltar a usar `getRequestURL()` (header `Host`) para a checagem de status.
  - A documentação só passa em `/api-docs/...` e `/huntercodexs/arch-demo/<serviço>/swagger-ui...`. Os links de Swagger
    do README (`.../swagger-ui/index.html`) continuam válidos.
  - Testes do filtro precisam definir `statusCheckBaseUrl` via `ReflectionTestUtils`, senão dá NPE.
- **INVOICE:** continua respondendo `409 7002` para nota repetida. A idempotência fica no ORDER (`InvoiceClient`).
  Não mudar o INVOICE para 200.
- **USERS:**
  - `2010` vale só para usuários com CPF (contas do cliente da spec 015). O CRUD do operador segue livre para os demais.
  - O perfil `/accounts/me` não altera e-mail (`ProfileRequestDto`: `name`, `phone`, `birthDate`).
- **POSTAL-CODE:** formato legado mantido. Validação = HTTP 400 com `errorCode` 409; a mensagem lista os campos sem
  espaço, por exemplo `[postalCode,rulesCode]`.
- **RULES:** o POSTAL-CODE só lê `status`. As mensagens "Rules OK", "Rules NOK" e "Rules Exception" são informativas.
- **Finais de linha:** todos os `application.properties` e POMs dos serviços são CRLF. Os `.java` editados nesta sessão
  e os `.md` são LF.
- **Plataforma:** 13 JVMs com heap limitado (`JAVA_OPTS` em `resources/support/scripts/env.sh`); não subir sem o limite.
  A plataforma está **parada**.
- **Commits:** o usuário commita por conta própria ("já commitei"). Nunca commitar ou pushar sem pedido explícito.

---

## Atualização 2026-12-04

- Fases 1–4 da spec 002 **aprovadas** pelo usuário, inclusive os endpoints OAuth2 fora dos testes de fluxo.
- Regressão Bruno da fase 0 feita depois de recriar os bancos (`down -v`, autorizado pelo usuário, porque o
  simulador estava sem assentos livres): pastas 01–16 → 108 requisições, 189 asserts, 0 falhas.
  - Executor: um script Python dos `.bru`, já que não há `node` nem `bru` CLI. Ele ficou no scratchpad da sessão,
    fora do repositório; o item "executor no CI" continua no BACKLOG.
- **Fase 1 concluída** (nenhum código de produção alterado):
  - ROUTER: `AccessControlRouterFilterChecksFlowTest` (32 testes);
  - AUTHORIZATOR: `controller/SampleFlowTest` (3 testes);
  - DISCOVERY: `spring-boot-starter-test` no POM (CRLF) e `config/security/SecurityConfigTest` (4 testes).
- `./mvnw clean package`: BUILD SUCCESS, **495 testes**. A plataforma está **parada**; o MySQL e o Mailpit continuam
  no ar.
- Diagrama verificado (pedido do usuário): não editar; pendências anotadas em
  `resources/diagrams/ATUALIZACOES-PENDENTES.md` (regra também no AGENTS.md, "Fluxo de trabalho").
- **Fase 2 concluída:** RULES `controller/RulesFlowTest` (7); POSTAL-CODE `controller/AddressFlowTest` (16),
  `service/AsyncServiceTest` (3), `client/AddressClientTest` (3). Bug **B8** corrigido (`AddressClient` não expõe mais a
  mensagem da exceção do ViaCEP; código `10`/500 mantidos). `./mvnw clean package`: **524 testes**. Bruno 01–05, 15
  e 16: 45/45.
- **Fase 3 concluída** (sem bug novo, sem código de produção): USERS `controller/UserFlowTest` (15), USER-ADDRESSES
  `controller/UserAddressFlowTest` (12), MAILER `controller/MessageFlowTest` (11). `./mvnw clean package`: **562 testes**.
- **Fase 4 concluída e spec 002 fechada:** INVOICE `controller/InvoiceFlowTest` (9); `controller/StatusCheckFlowTest`
  no ORDER, PAYMENT e PARTNER-INTEGRATION; AGENTS.md "Testes (política)", ESTADO-ATUAL, ROADMAP e índice atualizados.
  `./mvnw clean package`: **577 testes**. Nada commitado.
- **Decisão (2026-12-04): spec 004 = caminho A** — Java 11 + Spring Boot 2.3.x + Spring Cloud Hoxton, mantendo
  Eureka, Zuul e o OAuth2 legado, sem mudar o comportamento da plataforma (aceite: 577 testes + Bruno 108/108 iguais
  antes e depois). Caminho B (Boot 3 + Gateway) no BACKLOG. Registrado no ROADMAP, AGENTS, ESTADO-ATUAL e BACKLOG.
- **Requisitos de hardware (2026-12-04):** `resources/planning/requisitos-de-hardware.md`, documento vivo com
  medição real (13 JVMs 4,8 GB, pico 5,0 GB; MySQL 0,45 GB; heap usado ≤ 87 MB de 256; subida 183 s; build 76 s e
  ~1,6 GB), perfis local (8 mínimo / 16 recomendado / 24–32 confortável) e previsão Compose/Kubernetes. Gatilhos de
  atualização no AGENTS.md (passo 3), na skill `new-service` e nas specs 007/012 do ROADMAP.
- **Versão dos artefatos (2026-12-04):** `22.01.1-SNAPSHOT` → `1.0.0-SNAPSHOT` no POM da raiz e nos 13 serviços (pedido do
  usuário); `clean package` 577 testes verdes; jars `SERVICE-<NOME>-1.0.0-SNAPSHOT.jar`.
- **Cliente é da plataforma (decisão 2026-12-04):** registrado no AGENTS.md ("Dados do cliente e LGPD") e no ROADMAP
  (questões 4 e 5). Spec **016** (dados do comprador na nota e comprovação com o parceiro, LGPD) em **rascunho**,
  aguardando aprovação e as decisões D1–D4.
- **Ordem das specs revista (decisão 2026-12-04):** negócio primeiro, técnica por último. ROADMAP: 016 → 018 (pós-venda,
  nova) → 017 (autoatendimento da conta e direitos LGPD, nova) → 008 → 009 → 010 → 011 → 014; depois 004 → 006 → 013
  → 005 → 007 → 012. Itens do BACKLOG movidos para 016/017/018 marcados como reservados.
- **Portão (decisão 2026-12-04):** nada de upgrade de versão nem ferramenta nova até o bloco 1 (negócio) estar 100%:
  specs concluídas + build verde + Bruno completa sem falhas. Registrado no ROADMAP e no AGENTS.md (Limites).
- **Arquitetura de dados (2026-12-04):** `resources/planning/arquitetura-de-dados.md` (12 bancos lógicos em 1 MySQL,
  usuário `root`, pool 3, 5 jobs sem bloqueio entre réplicas; conexão local; opções; recomendação para cluster: 4
  grupos de instâncias gerenciadas com réplica). Ligado no ROADMAP (012, 013, 018), na 016 (D4: usuário por serviço),
  no documento de hardware, no README e no AGENTS.md.
- **Nome novo (decisão 2026-12-04): CineGate.** Spec **019** (renomeação completa) em rascunho, primeira da fila
  (antes da 016). Pendentes: D1 (pasta/repositório GitHub, ação do usuário; copiar a memória do Claude Code antes) e
  D2 (manter registros históricos com "ARCH DEMO" + nota). A execução exige `down -v` com autorização.
- **Próximo passo (substitui o anterior):** o usuário decide D1–D4 e aprova a 016. A 004 (caminho A) só depois do
  bloco de negócio. Anotação antiga, mantida como histórico: commit e escrever a spec 004 (skill `spec`) para aprovação. A 004 muda
  o perfil de memória (Java 11): remedir e atualizar o documento de hardware.

## Atualização 2026-12-04 (tarde) — plataforma renomeada para CineGate (spec 019 concluída)

- Nome **CineGate** (identificador `cinegate`) em pacotes, prefixos `/huntercodexs/cinegate/...`, status
  `cinegate-status`, bancos e clients `cinegate_*`, Eureka `cinegate`, `CINEGATE_LOG_DIR`, docker `cinegate-mysql`/
  `cinegate-mailpit`, collection `bruno/cinegate` e Postman `cinegate.postman_collection.json`.
- Verificado: 577 testes; Bruno completa 108/189/0 com bancos novos (igual à linha de base). Volume antigo removido.
- Histórico acima deste ponto mantém "ARCH DEMO" (decisão D2). A pasta local e o repositório GitHub continuam
  `arch-demo` (D1, ação do usuário: copiar `~/.claude/projects/<caminho>/memory` antes de renomear a pasta).
- Renomeações de pasta estão *staged* (`git mv`); nada commitado.
- **Próximo passo:** decisões D1–D4 da spec 016 e aprovação dela (primeira do bloco de negócio).
