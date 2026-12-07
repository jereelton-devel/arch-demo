# 000 — Baseline da arquitetura

- **Status:** concluida (documento de referência; atualize quando a arquitetura mudar)
- **Data:** 2026-12-03 (reconstruída a partir do código em `platform/` e dos diagramas em `resources/diagrams/`)
- **Origem:** IMPL001 ("iniciar o projeto conforme já está definido e estruturado")

> O histórico anterior das specs (antigas 000–004, incluindo a "003 — plataforma de vendas de ingressos") não foi
> versionado e se perdeu na reorganização do repositório. Esta baseline consolida o que o código implementa hoje e
> substitui aquelas referências.

## Visão do produto

Plataforma de serviços para cinema (ver `resources/planning/planning-0001.md`): parceiros (operadores de cinema)
integram seus sistemas à plataforma, e o cliente final compra ingressos por ela. O parceiro é responsável por adequar
o próprio sistema à integração.

## Diagramas

| Arquivo | Papel |
|---|---|
| `resources/diagrams/Platform-Architecture.png` (e `.drawio.png`, editável no draw.io) | **Estado implementado**, com serviços, bancos, portas, namespaces e fluxos |
| `resources/diagrams/old/` | Histórico, fora de uso (inclui as visões Components/Design, descontinuadas em 2026-12-03) |

**Divergência resolvida (2026-12-03):** as antigas visões Components/Design mostravam o parceiro (CUSTOMERS) chamando o PARTNER-INTEGRATION com
`X-Api-Key`, antes do gateway. Platform-Architecture mostra o PARTNER-INTEGRATION chamando o sistema do parceiro
(`X-Api-Key`) e o parceiro entrando pelo ROUTER (`client_credentials` + Access-Code). **Decisões (2026-12-03):** a integração
é **nos dois sentidos** (hoje existem a saída plataforma → parceiro e o acesso do parceiro via ROUTER; os eventos do
parceiro vêm na spec 003), e o PARTNER-INTEGRATION **não** é exposto; todo tráfego do parceiro para a plataforma
passa pelo ROUTER, e os eventos (webhooks) do parceiro são assinados com HMAC (`X-Timestamp` + `X-Signature`), conforme
a spec 003. A `X-Api-Key` vale só para a saída (plataforma → sistema do parceiro). As visões
Components/Design foram movidas para `old/`; o Platform-Architecture passou a mostrar o parceiro entrando pelo ROUTER.

## Serviços

| Serviço | Namespace | Porta | Banco (MySQL :3708) | Papel |
|---|---|---|---|---|
| CINEGATE-DISCOVERY | infra | 33000 | — | Eureka Server (basic auth) |
| CINEGATE-ROUTER | infra | 33001 | `cinegate_router` | Zuul + `AccessControlRouterFilter` |
| CINEGATE-AUTHORIZATOR | core | aleatória | `cinegate_authorizator` | OAuth2 (token, refresh, check_token), `JdbcTokenStore`; credenciais do cliente final (`customer_credentials`, BCrypt, bloqueio) e rotas `/internal/customers` (spec 015) |
| CINEGATE-RULES | core | aleatória | `cinegate_rules` | Regras de uso (`POST /check-rules`) |
| CINEGATE-POSTAL-CODE | core | aleatória | `cinegate_postal_code` | CEP via ViaCEP + cache local, somente síncrona (spec 023) |
| CINEGATE-USERS | users | aleatória | `cinegate_users` | Dados pessoais (`/users`) e conta do cliente final (`/accounts`: termo, cadastro com compensação, validação do e-mail, perfil; spec 015) |
| CINEGATE-USER-ADDRESSES | users | aleatória | `cinegate_user_addresses` | Endereços (`/addresses`); valida USERS e completa pelo POSTAL-CODE |
| CINEGATE-MAILER | users | aleatória | `cinegate_mailer` | E-mail via SMTP (Mailpit) + histórico (`/messages`) |
| CINEGATE-PARTNER-INTEGRATION | integration | aleatória | `cinegate_partner_integration` | Parceiros + `PartnerConnector` por `connectorType`; único que fala com os sistemas dos parceiros; recebe os eventos assinados (HMAC) do parceiro e repassa ao ORDER (spec 003) |
| CINEGATE-ORDER | sales | aleatória | `cinegate_order` | Pedidos (`/orders`): reserva, tipos de ingresso, confirmação, cobrança pedida ao parceiro (cartão no checkout dele ou PIX dele), ingressos e e-mail; eventos do parceiro, reconciliação e estorno pedido ao parceiro (specs 003 e 026) |
| CINEGATE-PAYMENT | sales | aleatória | `cinegate_payment` | Pagamentos (`/payments`): cartão síncrono, PIX assíncrono, estorno interno; adquirente simulada (`PaymentGateway` / `SimulatedPaymentGateway`). Fora do fluxo de compra desde a spec 026 (base do modo `PLATFORM`) |
| CINEGATE-INVOICE | sales | aleatória | `cinegate_invoice` | Notas em nome do parceiro (`/invoices`); emissor simulado (`InvoiceIssuer` / `SimulatedInvoiceIssuer`). Fora do fluxo de compra desde a spec 026 (a nota do ingresso é do parceiro) |
| CINEGATE-PARTNER-SIMULATOR | externo | 33010 | `cinegate_partner_simulator` | Sistema **externo** simulado do parceiro (`/partner-simulator/api`: showtimes com tipos de ingresso, reservations com expiração e idempotência, bilheteria), fora do Eureka, chamado com `X-Api-Key`; avisa a plataforma por webhook via ROUTER, assinado com HMAC (spec 003) |

Externos: ViaCEP (`viacep.com.br`, HTTPS) e Mailpit local (SMTP :1025, UI :8025).

## Comunicação e segurança

- Cliente → `CINEGATE-ROUTER :33001` → serviço (rotas Zuul por service-id → Eureka/Ribbon).
- Chamadas **entre serviços** também passam pelo ROUTER, repassando `Authorization: Bearer` e `Access-Code`
  (`RouterClient` nos serviços novos; `rules/RulesService` no POSTAL-CODE). Sem usuário (callbacks, jobs), a conta de
  serviço interna (`cinegate_internal` + `SYS-INTERNAL`). Não há mensageria: os eventos são callbacks HTTP internos
  idempotentes, com retentativa e reconciliação.
- CORS (spec 014): antes do Zuul, o `CorsFilter` responde o preflight (`OPTIONS` com `Origin` e
  `Access-Control-Request-Method`) das origens de `router.cors.allowed-origins` (padrão `http://localhost:4200`, o app
  do cliente) sem Access-Code; origem fora da lista → 403 no preflight e nenhum header CORS. Nas demais requisições,
  o ROUTER põe os headers CORS e descarta os `Access-Control-*` que os serviços mandam (um só `Allow-Origin`).
- O `AccessControlRouterFilter` executa, nesta ordem:
  1. Path suspeito (`;`, `%2F`, `..`) → 400 (`50008`); `X-Partner-Code` (`50010`) ou `X-Customer-Id` (`50012`)
     enviados pelo cliente → 400.
  2. Status do serviço: `GET {path}/cinegate-status` com basic auth = `eureka.security.login`.
  3. Access-Code (tabela `access_control_router`: `basicAuth`, `grantType`, `urlCheckToken`, `allowedRoutes`,
     `partnerCode`, `internalAccess`, `customerAccess`, `anonymousRoutes`). Uma rota `/internal/` com Access-Code não
     interno gera `50011` e uma rota fora das `allowedRoutes` gera `50009` (padrões por segmento; `*` = um segmento,
     `$` = path exato).
  4. Token: `check_token` no AUTHORIZATOR. O `client_id` do token tem de ser o client do Access-Code e token de
     cliente só vale em Access-Code de cliente (`50014`). Em Access-Code de cliente, o ROUTER injeta `X-Customer-Id`
     (`user_name = customer:{id}`) e, sem cliente logado, só aceita as `anonymousRoutes` (`50013`) (spec 015).
- Access-Codes de demonstração: `XYZ-123`, `XYZ-456` (grant `password`), `PTN-CINE-DEMO` (parceiro CINE-DEMO,
  `client_credentials`, restrito a `/huntercodexs/api/v1/cinegate/partners`; o ROUTER injeta
  `X-Partner-Code: CINE-DEMO`) e `SYS-INTERNAL` (conta de serviço `cinegate_internal`, `client_credentials`,
  `internalAccess=1`: único aceito em rotas `/internal/`; spec 003) e `APP-WEB` (app do cliente final,
  `cinegate_customer_app`, `customerAccess=1`: contas, catálogo do parceiro e pedidos; spec 015; com a consulta de CEP
  `/address$` + `/check-rules$` anônima desde a spec 014).

## Conta do cliente final (spec 015)

O app que usa esse fluxo é o `frontend/cinegate-app` (Flutter web, porta 4200, spec 014); a collection Bruno (pastas
16 e 18) continua cobrindo o mesmo contrato sem o navegador.

1. Sem login, o app usa token `client_credentials` do `cinegate_customer_app` com `APP-WEB`: termo
   (`GET /accounts/terms`), cadastro, validação e catálogo.
2. `POST /accounts/sign-up` (USERS, saga com compensação, conta de serviço interna): usuário `PENDING_VERIFICATION`
   (CPF único, termo vigente) → endereço (USER-ADDRESSES + CEP) → credencial (AUTHORIZATOR,
   `POST /internal/customers`) → token de validação (só o SHA-256 em `user_email_verifications`, 24 h, uso único) por
   e-mail (MAILER). Falha no endereço/credencial desfaz o que foi criado; falha só no e-mail mantém a conta (reenvio).
3. `POST /accounts/verification`: ativa a credencial e depois a conta (`ACTIVE`). Login bloqueado antes disso; 5
   senhas erradas bloqueiam por 15 min.
4. Login `password` no client do app → token `customer:{userId}` (id público, spec 025); o ROUTER injeta `X-Customer-Id`. `GET/PUT
   /accounts/me`; no ORDER o pedido é do cliente (`userId` diferente → `5021`), a lista traz só os dele e pedido alheio
   → 404 `5001`. Em requisição de cliente, o `RouterClient` do ORDER chama os demais serviços com a conta interna.

## Fluxo de vendas (specs 003 e 026)

1. `POST /orders` (header `Idempotency-Key` opcional): o ORDER valida o usuário (USERS), busca a sessão (tipos de
   ingresso e preços do parceiro) e reserva os assentos no parceiro com a mesma chave (PARTNER-INTEGRATION → conector →
   sistema do parceiro), por 10 min. O pedido nasce `RESERVED` com `expiresAt`.
2. `PUT /orders/{id}/tickets`: tipo de ingresso por assento → `total`. `POST /orders/{id}/confirm`: confere a reserva
   no parceiro → `CONFIRMED`.
3. `POST /orders/{id}/pay` (só `CONFIRMED`; spec 026): o ORDER **pede a cobrança ao parceiro**
   (PARTNER-INTEGRATION → `PartnerConnector.requestCharge`: valor, meio `PIX`/`CREDIT_CARD` e prazo = fim da reserva,
   sem dado pessoal) → `PAYMENT_PENDING` com `charge` (`checkoutUrl` do cartão ou `pixQrCode` do PIX do parceiro).
   Uma cobrança por reserva (o `pay` repetido devolve a mesma). O cliente paga no ambiente do parceiro, que vende os
   assentos junto com o pagamento e avisa por evento:
   - `CHARGE_PAID` → `PAID` com o comprovante (`transactionId`, `paidAt`) → MAILER envia os ingressos; a nota é emitida
     pelo parceiro (`invoiceNumber` no evento ou depois em `INVOICE_ISSUED`);
   - `CHARGE_REFUSED` / `CHARGE_EXPIRED` → `CANCELED(PAYMENT_REFUSED | EXPIRED)`;
   - pago depois do prazo ou com o pedido já cancelado → `CANCELED(EXPIRED)` + `lateChargeAt` + estorno pedido ao
     parceiro (`refundCharge`), confirmado pela resposta ou por `CHARGE_REFUNDED`.
4. `POST /orders/{id}/cancel`: só `RESERVED`/`CONFIRMED`; libera os assentos → `CANCELED(CUSTOMER)`.
5. Parceiro → plataforma: o simulador envia eventos (`RESERVATION_EXPIRED`, `RESERVATION_RELEASED`,
   `SHOWTIME_CANCELED`, `SEATS_CHANGED` e os da cobrança, `CHARGE_*`, `INVOICE_ISSUED` e `INVOICE_CANCELED`) ao ROUTER com `client_credentials` + `PTN-CINE-DEMO` e assinatura HMAC; o
   PARTNER-INTEGRATION verifica, grava (`partner_events`) e repassa ao ORDER (`POST /internal/partner-events`), que
   aplica a cobrança, cancela os pedidos abertos e pede ao parceiro o estorno dos pagos de sessão cancelada
   (`REFUNDED`).
6. Reconciliação do ORDER (60 s): reservas vencidas → `CANCELED(EXPIRED)`; cobrança sem evento → consulta a cobrança
   no parceiro; estornos pendentes → pede de novo; e-mail de ingressos que falhou → reenvia (até 10 vezes); nota do
   parceiro (ou o cancelamento dela após um estorno) que não chegou → consulta a cobrança, `invoiceOverdue` depois de
   1 dia (spec 018). Os jobs do ORDER e do PARTNER-INTEGRATION rodam numa réplica por vez (`JobLock`, tabela
   `scheduled_locks` no próprio banco, relógio do banco). O parceiro também consulta seus dados pela plataforma (`GET /partners/me`, sessões e
   reservas) com `PTN-CINE-DEMO`.

Horário da sessão (spec 033, `SalesRules`): o parceiro informa o fim da sessão (`endsAt`); a reserva fecha 40 min antes
do fim (sem `endsAt`, no início; `5025`); depois do início exige o aceite do cliente (`lateEntryAccepted`, `5026`) e a
sala com ≥ 60% dos assentos `AVAILABLE` (`5027`); o prazo da cobrança é o menor entre o fim da reserva e 30 min antes do
fim. O cliente cancela um pedido `PAID` em até 15 min após `paidConfirmedAt`, com motivo (`PAID → REFUNDED`,
`CUSTOMER`; estorno pedido ao parceiro; `5028` fora da janela).

Transições (`OrderStatus.canChangeTo`): `RESERVED → CONFIRMED | CANCELED`; `CONFIRMED → PAYMENT_PENDING | CANCELED`
(spec 026: sem `CONFIRMED → PAID` direto); `PAYMENT_PENDING → PAID | CANCELED`; `PAID → REFUNDED`.

## Convenções

- Pacote `com.huntercodexs.cinegate.<servico>`; endpoints sob `${api.prefix}` = `/huntercodexs/api/v1/cinegate` (prefixo único, spec 020), seguido do recurso (`/accounts/me`, `/orders`); o ROUTER roteia por recurso (uma rota Zuul por recurso).
- Status check obrigatório: `@GetMapping("/**/cinegate-status")`; ids nos paths restritos ao UUID público (`{id:" + PublicId.PATTERN + "}`, spec 025): o id `AUTO_INCREMENT` não sai do banco do serviço; JSON `id` e referências entre serviços usam o `publicId` (`char(36)`).
- Serviços novos seguem `cinegate-users`: `config/error` (`ApiError` com faixa própria, `ApiException`,
  `ApiExceptionHandler`), erro `{"errorCode", "message"}`, DTOs com Bean Validation, mapper estático, timestamps UTC
  truncados em segundos.
- Faixas de erro: USERS 2000–2099, USER-ADDRESSES 3000–3099, MAILER 4000–4099, ORDER 5000–5099, PAYMENT 6000–6099,
  INVOICE 7000–7099, PARTNER-INTEGRATION 8000–8099, PARTNER-SIMULATOR 9000–9099, AUTHORIZATOR 10000–10099 (rotas
  internas); reservadas: AUDIT 11000–11099 (024), ROOM-EDITOR 12000–12099 (009); próximo serviço: 13000–13099. ROUTER: 50001–50014.
- OOP (domínio de vendas): value objects imutáveis em `domain/` (`Money`, `SeatCode`, `SeatSelection`, ids tipados),
  validados no construtor e persistidos por `AttributeConverter`; entidades sem setters de status, com fábrica e
  transições.
- Provedores externos atrás de interface no serviço dono; a implementação simulada é um `@Component` trocável.
- CINEGATE-POSTAL-CODE mantém o formato legado (`CodexsResponserException` / `CodexsResponserSettings`).
- Um banco por serviço, sem FK entre serviços; DDL em `src/main/resources/database.sql`; criação em
  `resources/support/docker/mysql/init/00-cinegate.sh`.
- Configuração sensível por variável de ambiente com default de demonstração (`${DB_PASSWORD:root123}`).
- Actuator: apenas `health,info,metrics,prometheus`.

## Stack

Java 1.8, Spring Boot 2.0.1.RELEASE, Spring Cloud Finchley.RC1 (ROUTER: Finchley.M9), Eureka, Zuul, Ribbon, Hystrix,
Sleuth, Spring Security OAuth2 (legado), JPA/Hibernate 5.2 + MySQL 8 (driver 5.1.46), Lombok, springdoc-openapi 1.6.4,
JUnit 4 + Mockito. Frontend (spec 014): Flutter 3.24.5 / Dart 3.5.4, só web por enquanto (`frontend/cinegate-app`;
pacotes `http`, `go_router`, `provider`, `shared_preferences`, `qr_flutter`, `intl`, `flutter_markdown`, `url_launcher`).
Divergências com o planning (Java 11, JWT, API-first, observabilidade, K8s, frontend mobile) estão no
[`ROADMAP.md`](ROADMAP.md).
