# 003 — Compra de ingressos em tempo real e integração bidirecional com parceiros

- **Status:** concluida (aprovada em 2026-12-03; entregue fase por fase, fases 1–7 em 2026-12-03)
- **Data:** 2026-12-03
- **Origem:** RF001 (compra, formas de pagamento), RF002 (disponibilidade), RF005 / IMPL009 (integração com
  terceiros), RF010 (tipos PcD), IMPL015 (segurança das integrações). Diagrama do fluxo de compra enviado pelo
  usuário em 2026-12-03 (bloco "Fluxo Compra de Ingresso").
- **Serviços afetados:** SERVICE-ORDER, SERVICE-PAYMENT, SERVICE-PARTNER-INTEGRATION, SERVICE-PARTNER-SIMULATOR,
  SERVICE-ROUTER (seed + filtro), SERVICE-AUTHORIZATOR (seed). MAILER e INVOICE apenas consumidos.
- **Depende de:** nenhuma. Os testes de fluxo dos serviços tocados entram aqui; a spec 002 cobre os demais.

## Contexto

O diagrama define a compra assim:

> escolher assentos (**reserva imediata**) → escolher o **tipo** de cada assento (criança, idoso, PcD...) →
> informar a **quantidade** → **confirmar** as escolhas → escolher a **forma de pagamento** (gateway) → **finalizar**.

Hoje o backend faz `POST /orders` (reserva) e `POST /orders/{id}/pay`. Faltam:

1. **Tipos de ingresso e preço por tipo.** Cada sessão tem um preço único.
2. **Etapas de seleção, confirmação e finalização** com estados próprios.
3. **Expiração da reserva.** Uma reserva abandonada prende os assentos no parceiro para sempre.
4. **PIX assíncrono.** Hoje o PIX é aprovado na hora.
5. **Consistência com o parceiro em tempo real.** Hoje:
   - não há eventos do parceiro para a plataforma (venda na bilheteria, sessão cancelada, reserva expirada);
   - não há compensação quando o pagamento é aprovado mas a confirmação no parceiro falha;
   - não há idempotência nas chamadas ao parceiro;
   - não há proteção contra venda dupla em reservas concorrentes no simulador.
6. **Credencial de sistema.** Jobs e callbacks não têm token de usuário, e as chamadas entre serviços exigem
   `Bearer` + `Access-Code`.

Decisões do usuário (2026-12-03):
- Contas, termo de uso, validação de e-mail e login do cliente final ficam numa **spec separada, logo em seguida**
  (015 no roadmap). Aqui o comprador continua identificado por `userId`.
- **O parceiro define** os tipos de ingresso e os preços.
- A reserva dura **10 minutos** (configurável).
- O **PIX é assíncrono** (cobrança pendente + confirmação por webhook da adquirente simulada); o cartão continua
  síncrono.
- O **PARTNER-INTEGRATION não é exposto**: toda entrada do parceiro passa pelo **ROUTER**. Os eventos do parceiro
  são autenticados por **assinatura HMAC** do corpo, e não por `X-Api-Key` (decisão de 2026-12-03). O usuário
  atualizou o Platform-Architecture e moveu as visões Components/Design para `old/`.

## Escopo

- Dentro:
  - checkout em etapas no ORDER;
  - tipos de ingresso vindos do parceiro;
  - expiração da reserva (parceiro e plataforma);
  - PIX assíncrono e estorno no PAYMENT;
  - eventos parceiro → plataforma (webhook);
  - credencial interna para jobs e callbacks;
  - idempotência e controle de concorrência;
  - testes unitários e de fluxo;
  - collection Bruno.
- Fora (vai para o BACKLOG):
  - trocar assentos de um pedido em andamento (o cliente cancela e cria outro);
  - cancelar a nota fiscal no estorno;
  - comprovação de meia-entrada;
  - tempo real para o navegador (SSE/WebSocket) — sem frontend ainda, o mapa de assentos é lido ao vivo do parceiro
    a cada consulta;
  - mensageria (continua síncrono + webhooks + reconciliação).

## Fluxo-alvo

```
Cliente (via ROUTER)                ORDER                  PARTNER-INTEGRATION → parceiro      PAYMENT
1 POST /orders {seats}        ──►  reserva imediata ──►   reserve (Idempotency-Key, TTL 10 min)
                                   RESERVED, expiresAt, ticketTypes
2-3 PUT /orders/{id}/tickets  ──►  tipo por assento + quantidade → total (preços do parceiro)
4 POST /orders/{id}/confirm   ──►  revalida a reserva no parceiro → CONFIRMED (total travado)
5-6 POST /orders/{id}/pay     ──►  CREDIT_CARD ─────────────────────────────────────────────►  charge (síncrono)
                                     aprovado → confirm no parceiro → PAID → nota → e-mail
                                     recusado → release → CANCELED(PAYMENT_REFUSED)
                                   PIX ─────────────────────────────────────────────────────►  PENDING + QR
                                     PAYMENT_PENDING   ◄── webhook da adquirente ── PAYMENT ── (callback interno)
                                     aprovado → confirm no parceiro → PAID → nota → e-mail

Parceiro → plataforma (webhook via ROUTER):
  RESERVATION_EXPIRED | RESERVATION_RELEASED | SHOWTIME_CANCELED | SEATS_CHANGED
  → PARTNER-INTEGRATION (grava o evento, idempotente) → ORDER (callback interno) → cancela/estorna/avisa
Reconciliação (ORDER, a cada 60 s): pedidos vencidos → release idempotente → CANCELED(EXPIRED)
```

### Estados do pedido (`OrderStatus`)

| De | Para | Gatilho |
|---|---|---|
| — | `RESERVED` | `POST /orders` (assentos presos no parceiro, `expiresAt`) |
| `RESERVED` | `RESERVED` | `PUT /orders/{id}/tickets` (pode repetir até confirmar) |
| `RESERVED` | `CONFIRMED` | `POST /orders/{id}/confirm` (todos os assentos com tipo; reserva viva no parceiro) |
| `CONFIRMED` | `PAID` | cartão aprovado + confirmação no parceiro |
| `CONFIRMED` | `PAYMENT_PENDING` | PIX criado |
| `PAYMENT_PENDING` | `PAID` | webhook PIX aprovado + confirmação no parceiro |
| `RESERVED`, `CONFIRMED`, `PAYMENT_PENDING` | `CANCELED` | cliente (`CUSTOMER`), recusa (`PAYMENT_REFUSED`), vencimento (`EXPIRED`), evento do parceiro (`PARTNER_RELEASED`, `SHOWTIME_CANCELED`), confirmação no parceiro falhou após o pagamento (`RESERVATION_LOST`, com estorno) |
| `PAID` | `REFUNDED` | `SHOWTIME_CANCELED` (estorno + e-mail) |

`PAYMENT_PENDING` não pode ser cancelado pelo cliente; o cancelamento vem do vencimento do PIX. Um PIX pago após o
vencimento é estornado automaticamente.

## Requisitos

### Parceiro (SERVICE-PARTNER-SIMULATOR) — sistema externo

- [x] R1 — A sessão expõe `ticketTypes` (`code`, `label`, `price`): `INTEIRA`, `MEIA_ESTUDANTE`, `MEIA_IDOSO`,
  `CRIANCA`, `PCD`. Cada assento ganha `kind` (`STANDARD`, `WHEELCHAIR`, `COMPANION`), apenas informativo.
  *(Tabela padrão do simulador: inteira = preço da sessão, demais = metade; acessíveis na última fila, assentos 1 e 2.)*
- [x] R2 — A reserva recebe `expiresAt` (`partner.hold-minutes=10`). Um job (`@Scheduled`, 30 s) expira reservas
  vencidas (`RESERVED → EXPIRED`), libera os assentos e emite `RESERVATION_EXPIRED`.
- [x] R3 — Idempotência: `POST /reservations` com header `Idempotency-Key` devolve a mesma reserva numa repetição.
  `confirm` em `CONFIRMED` e `release` em `RELEASED`/`EXPIRED` respondem 200 sem mudar nada. `confirm` em `EXPIRED`
  responde 409 `9007` (também quando já venceu e o job ainda não passou). A mesma chave com outra sessão/assentos
  responde 409 `9008`.
- [x] R4 — Concorrência: lock otimista (`@Version`) em `SeatEntity` (ver "Riscos e decisões"). Um conflito vira 409
  `9003`, e nunca venda dupla.
- [x] R5 — Eventos para a plataforma (`PlatformNotifier`). Faz POST do evento no webhook da plataforma **via ROUTER**
  com:
  - token `client_credentials` do parceiro + `Access-Code: PTN-CINE-DEMO`;
  - `X-Timestamp` (epoch em segundos) e `X-Signature: sha256=<hex>`, onde
    `hex = HMAC-SHA256(webhookSecret, X-Timestamp + "." + corpo bruto)`;
  - `eventId` UUID no corpo;
  - 3 tentativas com backoff. Cada tentativa gera um novo timestamp e uma nova assinatura, mantendo o mesmo
    `eventId`.
- [x] R6 — Endpoints de demonstração da "bilheteria" (`X-Api-Key`): `POST /showtimes/{id}/box-office-sales {seats}`
  (vende direto e emite `SEATS_CHANGED`) e `POST /showtimes/{id}/cancel` (libera as reservas abertas e emite
  `SHOWTIME_CANCELED`; sessão cancelada recusa reserva e venda com 409 `9009`). Também
  `POST /reservations/{code}/box-office-release` (emite `RESERVATION_RELEASED`).

### SERVICE-PARTNER-INTEGRATION

- [x] R7 — Os contratos `Showtime`/`Reservation` do `PartnerConnector` ganham `ticketTypes`, `seat.kind` e `expiresAt`.
  `reserve` recebe a idempotency key. O `SimulatorConnector` é adaptado. *(`POST /partners/{id}/reservations` aceita o
  header `Idempotency-Key` e o repassa ao parceiro; `ReservationStatus` ganhou `EXPIRED`.)*
- [x] R8 — Webhook de entrada `POST {prefix}/partners/events`, alcançável **somente pelo ROUTER** (o Access-Code do
  parceiro já restringe a rota à integração):
  - exige o `X-Partner-Code` injetado pelo ROUTER (sem ele → 403 `8008`);
  - valida a assinatura (`WebhookSignatureVerifier`):
    - usa o segredo do parceiro do `X-Partner-Code` (`partner.webhook-secrets[CODE]`), e não um segredo indicado
      pela requisição;
    - calcula o HMAC sobre o **corpo bruto** (lido antes do parse do JSON);
    - compara em tempo constante (`MessageDigest.isEqual`);
  - grava em `partner_events` (`eventId` único → repetição devolve 200 sem reprocessar);
  - repassa ao ORDER pelo callback interno (em background; um job reenvia os pendentes, até 5 tentativas);
  - responde 202 (repetição: 200 `DUPLICATE`).
- [x] R9 — Rejeições:
  - assinatura ausente ou inválida → 401 `8010`;
  - `X-Timestamp` fora da janela de ±300 s (`partner.webhook-tolerance-seconds`) → 401 `8011` (anti-replay;
    dentro da janela, o `eventId` único impede o reprocessamento);
  - tipo desconhecido ou corpo inválido → 400 `8009`;
  - `partnerId`/`showtimeId` de outro parceiro → 403 `8008`.
  O segredo e a assinatura nunca aparecem nos logs.

### SERVICE-ORDER

- [x] R10 — `POST /orders` reserva com `Idempotency-Key` = uuid do pedido e guarda `expiresAt`, `ticketTypes` e os
  assentos. A resposta traz `expiresAt` e os tipos disponíveis.
- [x] R11 — `PUT /orders/{id}/tickets {quantity, items:[{seat, ticketType}]}`:
  - `quantity` deve ser igual ao número de assentos (422 `5016`);
  - cada assento do pedido deve receber exatamente um tipo existente na sessão (422 `5015`);
  - recalcula `total` = soma dos preços por tipo.
- [x] R12 — `POST /orders/{id}/confirm`: exige todos os tipos (422 `5014`) e reserva viva (`expiresAt` futuro e
  consulta ao parceiro). Senão, 409 `5013` e o pedido vai para `CANCELED(EXPIRED)`. O pedido passa a `CONFIRMED`.
- [x] R13 — `POST /orders/{id}/pay` só a partir de `CONFIRMED` (409 `5010`).
  - Cartão: mantém o fluxo atual.
  - PIX: grava o `paymentId` e devolve `PAYMENT_PENDING` com `pix.qrCode`/`pix.expiresAt` (limitado ao `expiresAt`
    da reserva).
- [x] R14 — Callbacks internos (só via Access-Code interno):
  - `POST {prefix}/internal/orders/{id}/payment-events {paymentId, status}`: aprovado → confirma no parceiro →
    `PAID` → nota → e-mail; recusado/expirado → release → `CANCELED`; pedido já cancelado/vencido → estorno.
  - `POST {prefix}/internal/partner-events {type, reservationCode | showtimeId}`: aplica a tabela de estados.
    `SEATS_CHANGED` só gera log.
- [x] R15 — Compensação: se `confirm` no parceiro falhar depois de um pagamento aprovado → estorno no PAYMENT +
  `CANCELED(RESERVATION_LOST)` + e-mail ao cliente.
- [x] R16 — Reconciliação (`@Scheduled`, 60 s, credencial interna): pedidos `RESERVED`/`CONFIRMED`/`PAYMENT_PENDING`
  com `expiresAt` vencido (+ tolerância de 30 s para o PIX) → release idempotente → `CANCELED(EXPIRED)`.
- [x] R17 — `SHOWTIME_CANCELED` em pedido `PAID` → estorno → `REFUNDED` + e-mail.

### SERVICE-PAYMENT

- [x] R18 — `PaymentStatus` ganha `PENDING`, `EXPIRED` e `REFUNDED`. O `PaymentGateway` ganha `createPix(Charge)` e
  `refund(PaymentId)`. A adquirente simulada liquida o PIX depois de `payment.simulator.pix-settle-seconds=5`
  (job) ou na hora, por `POST {prefix}/payments/{id}/simulate-pix {approve: true|false}` (demonstração).
  *(O pedido de PIX aceita `expiresAt` — o ORDER envia o fim da reserva; padrão `payment.pix.default-expiration-minutes=10`.
  Um job (30 s) expira o PIX vencido (`EXPIRED`). `pix-settle-seconds=0` desliga a liquidação automática.
  `refund` recebe o `transactionId`. Um PIX `PENDING` também bloqueia novo pagamento do pedido (409 `6002`).)*
- [x] R19 — Na liquidação, o PAYMENT notifica o ORDER pelo callback interno, com retentativa (3x).
- [x] R20 — `POST {prefix}/internal/payments/{id}/refund`: `APPROVED → REFUNDED` (409 `6004` em outros estados).
  Idempotente.

### Credencial interna e ROUTER

- [x] R21 — Client OAuth2 `arch_demo_internal` (`client_credentials`, scope `internal`) no seed do AUTHORIZATOR.
  Access-Code `SYS-INTERNAL` no seed do ROUTER, com a nova coluna `internalAccess=1`.
- [x] R22 — ROUTER: paths com o segmento `/internal/` só passam com Access-Code `internalAccess=1`; senão, 403
  `50011`. Access-Codes internos não recebem `X-Partner-Code`.
- [x] R23 — `InternalTokenProvider` nos serviços que chamam outros sem um usuário (ORDER, PAYMENT,
  PARTNER-INTEGRATION) obtém e guarda em cache o token `client_credentials` até expirar. O `RouterClient` usa o
  token do usuário quando houver requisição; senão, a credencial interna.

## Contratos

Prefixos: `/huntercodexs/arch-demo/service-order/api`, `.../service-payment/api`,
`.../service-partner-integration/api`; simulador: `http://localhost:33010/partner-simulator/api`. Todas as rotas da
plataforma passam pelo ROUTER com `Authorization: Bearer` + `Access-Code`.

| Método e path | Quem chama | Corpo → resposta |
|---|---|---|
| `POST /orders` | cliente | `{userId, partnerId, showtimeId, seats[]}` → 201 `{id, status: RESERVED, expiresAt, seats[], ticketTypes[{code,label,price}], total: null}` |
| `PUT /orders/{id}/tickets` | cliente | `{quantity, items[{seat, ticketType}]}` → 200 pedido com `items[{seat, ticketType, price}]`, `total` |
| `POST /orders/{id}/confirm` | cliente | → 200 `CONFIRMED` |
| `POST /orders/{id}/pay` | cliente | `{method: PIX\|CREDIT_CARD, cardToken?}` → 200 `PAID`/`CANCELED` ou `PAYMENT_PENDING` + `pix{qrCode, expiresAt}` |
| `POST /orders/{id}/cancel` | cliente | → 200 `CANCELED(CUSTOMER)` (estados `RESERVED`/`CONFIRMED`) |
| `POST /internal/orders/{id}/payment-events` | PAYMENT | `{paymentId, status}` → 200 |
| `POST /internal/partner-events` | PARTNER-INTEGRATION | `{eventId, partnerId, type, showtimeId, reservationCode?}` → 200 |
| `POST /payments/{id}/simulate-pix` | demonstração | `{approve}` → 200 |
| `POST /internal/payments/{id}/refund` | ORDER | → 200 `REFUNDED` |
| `POST /partners/events` | parceiro, via ROUTER (`PTN-CINE-DEMO` + Bearer + `X-Timestamp` + `X-Signature`) | `{eventId, type, occurredAt, showtimeId, reservationCode?, seats?}` → 202 |
| simulador `GET /showtimes/{id}` | PARTNER-INTEGRATION | + `ticketTypes[]`, `seats[].kind` |
| simulador `POST /reservations` | PARTNER-INTEGRATION | header `Idempotency-Key`; resposta + `expiresAt` |
| simulador `POST /showtimes/{id}/box-office-sales`, `/cancel`, `POST /reservations/{code}/box-office-release` | demonstração | `X-Api-Key` |

Novos códigos de erro:

| Serviço | Códigos |
|---|---|
| ORDER | `5013` reserva vencida (409), `5014` tipos incompletos (422), `5015` tipo inválido (422), `5016` quantidade divergente (422), `5017` callback inválido (400), `5018` reserva perdida após o pagamento (409) |
| PAYMENT | `6004` não estornável (409), `6005` pagamento não pendente (409); `6002` passa a valer também para PIX pendente |
| PARTNER-INTEGRATION | `8009` evento inválido (400), `8010` assinatura ausente ou inválida (401), `8011` timestamp fora da janela (401) |
| SIMULATOR | `9007` reserva vencida (409), `9008` `Idempotency-Key` já usada em outra reserva (409), `9009` sessão cancelada (409) |
| ROUTER | `50011` rota interna para Access-Code não interno (403) |

Banco (com `ddl-auto=update`; DDL de referência no `database.sql`):
- `arch_demo_order.orders`: + `orderKey` (uuid), `expiresAt`, `confirmedAt`; status/cancelReason com `length=20`.
  Nova tabela `order_items` (`orderId`, `seat`, `ticketType`, `price`) e cópia de `ticketTypes` da sessão
  (`order_ticket_types`).
- `arch_demo_payment.payments`: + `pixQrCode`, `expiresAt`, `settledAt`, `refundedAt`.
- `arch_demo_partner_integration.partner_events` (`eventId` único, `partnerId`, `type`, `payload`, `receivedAt`,
  `forwardedAt`).
- `arch_demo_partner_simulator`: `reservations.expiresAt`, `reservations.idempotencyKey` (único), `showtimes.version`,
  `seats.kind`, `ticket_types` (`showtimeId`, `code`, `label`, `price`).
- `arch_demo_router.access_control_router`: + `internalAccess tinyint default 0`. Seed `SYS-INTERNAL`.
- `arch_demo_authorizator`: seed do client `arch_demo_internal`.

Propriedades (todas `${VAR:default}`):

| Serviço | Propriedades |
|---|---|
| ORDER | `order.reconcile-interval-ms=60000`, `order.pix-grace-seconds=30` |
| Simulador | `partner.hold-minutes=10`, `partner.platform.webhook-url` (URL do ROUTER), `partner.platform.client-id/secret`, `partner.platform.access-code`, `partner.platform.webhook-secret=${PARTNER_WEBHOOK_SECRET:...}` |
| PARTNER-INTEGRATION | `partner.webhook-secrets[CINE-DEMO]=${PARTNER_CINE_DEMO_WEBHOOK_SECRET:...}` (mesmo valor do simulador), `partner.webhook-tolerance-seconds=300` |
| PAYMENT | `payment.simulator.pix-settle-seconds=5` |
| ORDER, PAYMENT, PARTNER-INTEGRATION | `internal.client-id/secret/access-code` |

## Plano

Cada fase compila e passa nos testes sozinha.

1. **Credencial interna:**
   - seeds do AUTHORIZATOR e do ROUTER;
   - coluna `internalAccess` e regra `/internal/` + `50011` no `AccessControlRouterFilter`, com testes;
   - `InternalTokenProvider` + `RouterClient` com fallback (ORDER, PAYMENT, PARTNER-INTEGRATION).
2. **Simulador:** tipos de ingresso, `kind`, `expiresAt` + job de expiração, idempotência, `@Version`, endpoints de
   bilheteria, `PlatformNotifier` com retentativa. Testes de domínio e MockMvc.
3. **PARTNER-INTEGRATION:**
   - contratos novos no conector;
   - webhook `/partners/events` com verificação HMAC (corpo bruto, janela de tempo) e `partner_events`;
   - repasse ao ORDER.
   - Testes (conector mockado, MockMvc).
4. **PAYMENT:** estados novos, `createPix`/`refund` na adquirente simulada, liquidação + callback, `simulate-pix` e
   estorno interno. Testes.
5. **ORDER, checkout:** `RESERVED → tickets → CONFIRMED`, value objects `TicketType`/`OrderItem`, endpoints `tickets`
   e `confirm`, `pay` a partir de `CONFIRMED`. Testes de domínio e MockMvc.
6. **ORDER, tempo real:** PIX pendente, callbacks internos, compensação (`RESERVATION_LOST`), reconciliação,
   `SHOWTIME_CANCELED` → `REFUNDED`. Testes.
7. **Collections e documentação:**
   - Bruno: pastas `09 Purchase` e `10 Refused Payment` ajustadas; nova `13 PIX`; nova `14 Partner Events`
     (bilheteria, sessão cancelada, expiração via simulador);
   - `generate-collections.py`;
   - README, baseline 000, AGENTS (faixas/códigos), `ESTADO-ATUAL`, `ROADMAP`.

## Critérios de aceite

- [x] Domínio (JUnit + Mockito): transições de `OrderStatus` (inclusive as inválidas), cálculo do total por tipo,
  regras de quantidade/tipo, expiração e idempotência da reserva no simulador, `PaymentStatus` com PIX e estorno.
  *(ORDER na fase 5: `OrderEntityTest`; simulador e PAYMENT nas fases 2 e 4.)*
- [x] Fluxo (MockMvc + clients mockados), no ORDER:
  1. compra com cartão: reserva → tipos → confirmação → pagamento → `PAID` + nota + e-mail;
  2. PIX: `PAYMENT_PENDING` → callback aprovado → `PAID`;
  3. PIX vencido → `CANCELED(EXPIRED)` + release;
  4. PIX pago depois do vencimento → estorno;
  5. confirmação no parceiro falha após o pagamento → estorno + `RESERVATION_LOST`;
  6. evento `RESERVATION_EXPIRED` → `CANCELED(EXPIRED)`;
  7. `SHOWTIME_CANCELED` com pedido pago → `REFUNDED`;
  8. erros `5013`–`5018`.
  *(Fase 5, `OrderFlowTest`: item 1, PIX até `PAYMENT_PENDING`, retentativa com a mesma `Idempotency-Key`, reserva
  vencida → `CANCELED(EXPIRED)` + release, e os erros `5010`, `5013`–`5016` e `5019`. Fase 6,
  `InternalOrderFlowTest` (+ `OrderEventServiceTest`, `OrderReconciliationJobTest`): itens 2–7, `5017`, `5018`
  (cartão, no `OrderServiceTest`) e `5020`.)*
- [x] Fluxo no PARTNER-INTEGRATION (`PartnerEventFlowTest` + `PartnerEventServiceTest`):
  - assinatura válida → 202;
  - repetição do `eventId` → 200, sem reprocessar;
  - assinatura inválida, ausente ou com corpo alterado depois de assinado → 401 `8010`;
  - timestamp fora da janela → 401 `8011`;
  - sem `X-Partner-Code` ou evento de outro parceiro → 403 `8008`.
- [x] Unitário: o `WebhookSignatureVerifier` confere vetores conhecidos de HMAC-SHA256 e compara em tempo constante.
  O `PlatformNotifier` do simulador gera a mesma assinatura que o verificador aceita. *(Lado do simulador feito na
  fase 2: `WebhookSignerTest` com vetores calculados fora do Java; o verificador da fase 3 usa os mesmos vetores
  em `WebhookSignatureVerifierTest`.)*
- [x] Fluxo no simulador: reserva concorrente do mesmo assento → uma vence e a outra recebe 409; `Idempotency-Key`
  repetida → mesma reserva; job de expiração libera os assentos e notifica. *(Sem banco nos testes: a segunda reserva
  do mesmo assento → `9003` no domínio; o conflito do lock otimista → 409 `9003` no `SimulatorFlowTest`; a disputa
  real no MySQL fica para a verificação manual da fase 7.)*
- [x] ROUTER: `/internal/` com `XYZ-123` → 403 `50011`; com `SYS-INTERNAL` → repassa (regra testada em `InternalRouteRulesTest`; chamada real via ROUTER na fase 7).
- [x] `./mvnw clean package` verde. *(fase 6: 58 classes / 330 testes)*
- [x] Collection Bruno atualizada e Postman regenerada; execução manual de ponta a ponta com a plataforma no ar
  (compra com cartão, PIX, bilheteria, sessão cancelada). *(fase 7: 80/80 requisições com asserts verdes)*

## Riscos e decisões

| Data | Decisão / risco | Motivo |
|---|---|---|
| 2026-12-03 | **Aprovado pelo usuário:** o PARTNER-INTEGRATION **não** é exposto; o parceiro entra sempre pelo ROUTER (token `client_credentials` + `PTN-CINE-DEMO`) | ponto único de entrada (filtro de path, status, Access-Code, token); a identidade do parceiro vem da credencial (`X-Partner-Code`); o serviço tem porta aleatória via Eureka. Diagrama atualizado pelo usuário (Components/Design → `old/`) |
| 2026-12-03 | **Aprovado pelo usuário:** eventos do parceiro são autenticados por HMAC-SHA256 (`X-Timestamp` + `X-Signature`) em vez de `X-Api-Key` | garante integridade do corpo e impede replay; os eventos cancelam pedidos e disparam estornos. Uma API key fixa só identificaria o emissor |
| 2026-12-03 | Se a demanda exigir isolamento do tráfego B2B, a evolução é um gateway dedicado a parceiros (Spring Cloud Gateway, spec 004) na frente do PARTNER-INTEGRATION, e não expor o serviço | separa borda (controle de acesso) de tradução (anti-corruption layer) |
| — | Risco: o ROUTER (Zuul) alterar o corpo antes da verificação | o Zuul repassa o corpo sem alterar; teste de fluxo com o corpo bruto e verificação manual via ROUTER na fase 7 |
| 2026-12-03 | "Tempo real" = leitura ao vivo do parceiro + reserva imediata + webhooks com retentativa + reconciliação periódica | sem mensageria na stack atual; a reconciliação cobre webhooks perdidos |
| 2026-12-03 | Callbacks e jobs usam a credencial interna `SYS-INTERNAL`; rotas `/internal/` bloqueadas no ROUTER para outros Access-Codes | jobs não têm token de usuário; impede o cliente final de chamar callbacks |
| 2026-12-03 | `RESERVED` mantém o nome (não vira `HELD`) | compatibilidade com dados e collections existentes |
| 2026-12-03 | O estorno não cancela a nota fiscal | fora de escopo → BACKLOG |
| — | Risco: corrida entre o webhook PIX e a expiração | resolvido pela tabela de estados (pago depois do vencimento → estorno) e por transições idempotentes |
| 2026-12-03 | A regra `/internal/` é avaliada **antes** das `allowedRoutes`: nem um Access-Code de parceiro chega a `/internal/` dentro do próprio prefixo | evita que uma rota interna do PARTNER-INTEGRATION fique alcançável pelo `PTN-CINE-DEMO` |
| 2026-12-03 | Bancos já existentes não recebem os seeds novos (`SYS-INTERNAL`, `arch_demo_internal`); a coluna `internalAccess` é criada pelo `ddl-auto=update` com default 0 | recriar o volume (`down -v`) ou rodar os `INSERT` de id 4 dos `database.sql` do ROUTER e do AUTHORIZATOR (documentado no README) |
| 2026-12-03 | Fase 2: o `@Version` ficou em `SeatEntity`, e não em `ShowtimeEntity` | reservar não altera a linha da sessão, então um `@Version` nela não detectaria a disputa; no assento, só reservas do **mesmo** assento conflitam (as de assentos diferentes seguem em paralelo) |
| 2026-12-03 | Fase 2: eventos publicados só **depois do commit** (`PartnerEvents`) e enviados em background (`PlatformNotifier`, thread única); 4xx não é repetido, exceto 401 (renova o token), 408 e 429 | um rollback nunca é anunciado; a requisição da plataforma não espera o webhook; evento perdido é recuperado pela reconciliação (fase 6) |
| 2026-12-03 | Fase 2: retentativa com `Idempotency-Key` compara sessão e assentos **sem ordem** | a plataforma pode reenviar a lista em outra ordem; achado pelo `ReservationServiceTest` |
| — | Risco (fase 2): cancelar a sessão em paralelo com uma reserva em andamento pode deixar essa reserva aberta numa sessão cancelada | janela pequena; a plataforma recebe `SHOWTIME_CANCELED` e cancela/estorna os pedidos da sessão (fase 6), e o job expira a reserva |
| 2026-12-03 | Fase 2: segredo do webhook de demonstração `cine-demo-webhook-secret-0001` (`PARTNER_WEBHOOK_SECRET`); a fase 3 usa o mesmo default em `partner.webhook-secrets[CINE-DEMO]` | valor de demonstração, como as demais credenciais |
| 2026-12-03 | Fase 3: ordem das verificações do webhook = parceiro (`X-Partner-Code`) → assinatura → janela de tempo → conteúdo | autentica antes de interpretar o corpo; a janela só é avaliada para um timestamp assinado |
| 2026-12-03 | Fase 3: "evento de outro parceiro" = `partnerId` no corpo diferente do parceiro da credencial (403 `8008`). O `showtimeId` não é consultado no parceiro a cada evento | o evento já é escopado pelo parceiro autenticado; o ORDER casa pedidos por `partnerId` + `showtimeId`, então um id estranho não alcança pedidos de outro parceiro, e evita uma chamada externa por evento |
| 2026-12-03 | Fase 3: o webhook só grava e responde; o repasse ao ORDER é em background (`PartnerEventForwarder`) e o `PartnerEventForwardJob` (60 s) reenvia os `PENDING` com mais de 30 s, até 5 tentativas (`FAILED`) | o parceiro não espera o ORDER; nenhum evento aceito se perde por indisponibilidade momentânea. Pode haver entrega repetida: **o ORDER deve deduplicar por `eventId` (fase 6)** |
| — | ~~Risco (fase 3): até a fase 6 o ORDER não tem `/internal/partner-events`~~ — resolvido na fase 6 | — |
| 2026-12-03 | Fase 4: o aviso de liquidação do PIX ao ORDER (`APPROVED`, `REFUSED` e também `EXPIRED`) é em background, 3 tentativas com backoff, e grava `notifiedAt` quando aceito; o cartão continua síncrono, sem aviso | o pedido não espera; um aviso perdido é recuperado pela reconciliação do ORDER (fase 6), que consulta o pagamento. O ORDER precisa aceitar aviso repetido |
| 2026-12-03 | Fase 4: `@Version` em `PaymentEntity`; liquidação × expiração em paralelo → uma vence, a outra recebe 409 `6005` (ou é ignorada no job) | um PIX nunca fica `APPROVED` e `EXPIRED` ao mesmo tempo; um pagamento que chega depois do vencimento, mas antes do job, fica `APPROVED` e o ORDER estorna (fase 6) |
| — | ~~Risco (fase 4, transitório): até a fase 6 o ORDER trata o PIX `PENDING` como recusado~~ — resolvido na fase 5 (`PAYMENT_PENDING`) | — |
| — | Risco (fase 4): se o estorno for aceito pela adquirente e a gravação falhar (conflito), uma nova chamada estornaria de novo | adquirente simulada; com adquirente real, usar a idempotency key do estorno (BACKLOG) |
| 2026-12-03 | Fase 5: a chave do pedido (`orderKey`, coluna única) é o header `Idempotency-Key` do cliente ou um UUID gerado, e é a mesma `Idempotency-Key` da reserva no parceiro. Repetir a chave com outro conteúdo → 400 `5000`; corrida com a mesma chave → a violação da unique devolve o pedido gravado pela outra requisição | uma retentativa do cliente nunca segura assentos em dobro (o parceiro devolve a mesma reserva) |
| 2026-12-03 | Fase 5: "reserva viva" = `expiresAt` futuro **e** todos os assentos do pedido `RESERVED` no detalhe da sessão do parceiro (`GET .../showtimes/{id}`), consultado no `confirm`; `tickets` e `pay` checam só o `expiresAt` | não foi criado um `GET` de reserva no PARTNER-INTEGRATION; o `pay` logo após o `confirm` não repete a chamada externa |
| 2026-12-03 | Fase 5: reserva vencida encontrada em `tickets`/`confirm`/`pay` → release (falha tolerada, o parceiro expira sozinho) → `CANCELED(EXPIRED)` gravado → 409 `5013` | o pedido nunca fica aberto por falha do parceiro |
| 2026-12-03 | Fase 5: os tipos de ingresso e preços são copiados no pedido na criação (`order_ticket_types`); `total` é nulo até o `PUT /tickets`; `unitPrice` continua = INTEIRA; erro novo `5019` (tipos/confirmação fora de `RESERVED`); cancelamento pelo cliente só em `RESERVED`/`CONFIRMED` | o cliente paga o preço que viu; um PIX pendente termina por liquidação ou expiração |
| 2026-12-03 | Fase 5: banco existente — o `ddl-auto=update` cria as tabelas/colunas novas mas não altera `status varchar(10)` nem `total NOT NULL`; ALTERs documentados no fim do `database.sql` (ou `docker compose ... down -v`) | sem ferramenta de migração no projeto |
| — | Risco (fase 5, transitório): ~~sem `/internal/orders/{id}/payment-events` (resolvido na fase 6)~~; as pastas Bruno `09`/`10` quebram (o `pay` agora exige `tickets` + `confirm`) | collections na fase 7 |
| 2026-12-03 | Fase 6: passos comuns em `OrderSettlement` (expirar, aprovar = confirmar no parceiro → `PAID` → nota → e-mail, compensar, estornar), usado pelo `pay`, pelos callbacks e pela reconciliação | uma única regra para cartão, PIX e reconciliação |
| 2026-12-03 | Fase 6: falha de comunicação com o parceiro (`5009`) ao confirmar um PIX aprovado → erro 502 (o PAYMENT/reconciliação reentrega) até `expiresAt` + `order.pix-grace-seconds`; depois disso, ou se o parceiro recusar (reserva vencida/inexistente: `8004`/`8005` agora mapeados para `5013`), compensação `RESERVATION_LOST`. No **cartão** a compensação é imediata para qualquer falha (409 `5018`) | o cartão é síncrono: o cliente não pode ficar cobrado com o pedido `CONFIRMED`; no PIX dá para esperar e não estornar por uma falha momentânea |
| 2026-12-03 | Fase 6: estorno em duas etapas — `refundRequestedAt` gravado junto com a transição (`RESERVATION_LOST`, `REFUNDED`, PIX pago após o pedido terminar) e `refundedAt` quando o PAYMENT aceita; falha do PAYMENT não desfaz a transição, a reconciliação reenvia os pendentes | nenhum estorno se perde por indisponibilidade do PAYMENT; o estorno é idempotente no PAYMENT |
| 2026-12-03 | Fase 6: callbacks idempotentes — pagamento repetido encontra o pedido já mudado (`PAID` só completa nota/e-mail que faltaram); evento de parceiro deduplicado por `partnerId`+`eventId` (tabela `order_partner_events`, gravada depois de aplicar). Erro → o chamador reentrega; `@Version` no pedido (corrida callback × job × cliente → 409 `5020`, reentregue) | os chamadores reenviam em qualquer não-2xx (PAYMENT 3x, PARTNER-INTEGRATION até 5x) |
| 2026-12-03 | Fase 6: eventos `RESERVATION_EXPIRED`/`RELEASED` cancelam os pedidos abertos da reserva **sem** chamar release (o parceiro já liberou); `SHOWTIME_CANCELED` cancela os abertos (e-mail) e estorna os pagos (`REFUNDED` + e-mail); um PIX pago depois disso é estornado. Pedidos pagos ignoram eventos de reserva | a tabela de estados da spec |
| 2026-12-03 | Fase 6: reconciliação (`OrderReconciliationJob`, `order.reconcile-interval-ms`, `order.reconcile.enabled`): `RESERVED`/`CONFIRMED` vencidos → release + `EXPIRED`; `PAYMENT_PENDING` sem mudança há mais que a tolerância → consulta `GET /payments/{id}` (recupera aviso perdido) e, ainda pendente após `expiresAt` + tolerância, `EXPIRED`; estornos pendentes → reenviados. Uma falha não interrompe os demais | também recupera um PIX pago cujo aviso se perdeu antes do vencimento |
| 2026-12-03 | Fase 6: banco existente — `version bigint NOT NULL` é adicionado pelo `ddl-auto=update` com valor 0 nas linhas antigas (versão primitiva, então o Spring Data continua decidindo "novo" pelo id) | sem ALTER manual além dos da fase 5 |
| — | Risco (fase 6): se a nota falhar no callback e o PAYMENT desistir (3 tentativas), o pedido fica `PAID` sem nota até um novo aviso; a reconciliação não reemite notas | raro (emissor simulado); item no BACKLOG |
| 2026-12-03 | Fase 7: pastas Bruno — `08` com `Idempotency-Key` (e a repetição), `09`/`10` com tipos e confirmação, novas `13 PIX` e `14 Partner Events`; `12 Cleanup` virou `15 Cleanup` (a limpeza precisa rodar por último). Novas variáveis `partnerSimulatorUrl`/`partnerApiKey` | as pastas novas criam pedidos com o usuário da `04` |
| 2026-12-03 | Fase 7: o gerador da Postman passou a traduzir `bru.getVar`, asserts genéricos (`expect(...).to.equal/.to.not.equal`) e `await bru.sleep(ms)` (→ `setTimeout` no pre-request do Postman); padrões desconhecidos continuam interrompendo a geração | esperas para os eventos assíncronos (PIX, webhooks) sem perder a garantia de tradução fiel |
| 2026-12-03 | Fase 7: `OrderResponseDto` expõe `refundRequestedAt`/`refundedAt` | o cliente (e a collection) precisa ver se o estorno já foi feito |
| 2026-12-03 | Fase 7: verificação ponta a ponta com um executor Python dos próprios `.bru` (método, URL, headers, corpo, variáveis e asserts; os scripts JS espelhados), pois a máquina não tem `node`/`bru` CLI | os asserts executados são os da collection; os scripts de escolha de assentos foram reescritos em Python. Executor no CI → BACKLOG |
| 2026-12-03 | Fase 7: banco local antigo migrado sem `down -v` — ALTERs do ORDER, `INSERT` do client `arch_demo_internal` (antes da subida) e do Access-Code `SYS-INTERNAL` (depois que o ROUTER criou `internalAccess`) | preserva os dados locais; o procedimento está no README |
| — | Risco (fase 7): a pasta `14` cancela uma sessão do simulador (há duas no seed); uma segunda execução falha nessa parte até recriar os dados | documentado no README e na skill `run-local`; endpoint de demonstração para criar sessões no BACKLOG |
| — | Risco: relógio do parceiro × plataforma | a plataforma usa o `expiresAt` do parceiro (fonte da verdade) e a tolerância só para o PIX |

## Registro de execução

| Data | O que foi feito | Verificação |
|---|---|---|
| 2026-12-03 | **Fase 1 — credencial interna.** AUTHORIZATOR: scope `internal` (só `client_credentials`) em `CustomClientDetailsService` + seed `arch_demo_internal`. ROUTER: coluna `internalAccess`, seed `SYS-INTERNAL`, regras `routeError` (`50011` antes de `50009`) e `partnerCodeFor` (Access-Code interno nunca recebe `X-Partner-Code`). ORDER, PAYMENT e PARTNER-INTEGRATION: `InternalTokenProvider` (token em cache até 30 s antes de expirar, `invalidate`) e `RouterClient` com `exchange` (usuário → fallback interno) e `exchangeInternal` (sempre interno, 1 retentativa após 401); propriedades `internal.*` (e `router.*` no PAYMENT e no PARTNER-INTEGRATION) | `./mvnw clean package`: BUILD SUCCESS, 37 classes / 166 testes, 0 falhas (novos: `InternalRouteRulesTest`, `InternalTokenProviderTest` ×3, `RouterClientTest` ×3, caso interno no `CustomClientDetailsServiceTest`). Sem execução ponta a ponta nesta fase |
| 2026-12-03 | **Fase 2 — simulador do parceiro (R1–R6).** Domínio: `TicketType` (embutido, tabela `ticket_types`), `SeatKind`, `ShowtimeStatus`, `ReservationStatus.EXPIRED`, `expiresAt`/`idempotencyKey` na reserva, `@Version` no assento, erros `9007`–`9009`. `ReservationService` (hold de `partner.hold-minutes`, idempotência, `expire`, `releaseAtBoxOffice`), `ShowtimeService` (bilheteria e cancelamento), `ReservationExpirationJob` (30 s, uma transação por reserva). Pacote `event`: `PartnerEvent`, `WebhookSigner` (HMAC-SHA256), `PlatformTokenProvider` (client_credentials do parceiro via ROUTER), `PlatformNotifier` (3 tentativas, nova assinatura por tentativa, mesmo `eventId`), `PartnerEvents` (publica após o commit). `DemoDataLoader` completa os tipos de sessões antigas; `database.sql` e `application.properties` (`partner.hold-minutes`, `partner.expiration-job.*`, `partner.platform.*`) | `./mvnw clean package`: BUILD SUCCESS, 45 classes / 214 testes, 0 falhas. Simulador: 16 → 64 testes (`ReservationEntityTest` ×15, `ReservationServiceTest` ×7, `ShowtimeServiceTest` ×5, `SimulatorFlowTest` ×11 com MockMvc, `PlatformNotifierTest` ×7, `PlatformTokenProviderTest`, `PartnerEventsTest` ×3, `WebhookSignerTest` ×3, `ReservationExpirationJobTest`). Webhook ainda sem receptor (fase 3): com a plataforma no ar o simulador loga a falha e desiste após 3 tentativas; `PARTNER_NOTIFICATIONS_ENABLED=false` desliga. Sem execução ponta a ponta nesta fase |
| 2026-12-03 | **Fase 3 — PARTNER-INTEGRATION (R7–R9).** Contrato do conector: `TicketType`/`TicketTypeCode`, `SeatKind`, `Reservation.expiresAt`, `ReservationStatus.EXPIRED`, `IdempotencyKey` (header repassado ao parceiro); `SimulatorConnector`, DTOs e mapper adaptados. Webhook `POST {prefix}/partners/events` (`PartnerEventController`, corpo bruto `byte[]`) → `PartnerEventService` (`X-Partner-Code` → HMAC com `partner.webhook-secrets[CODE]` → janela ±300 s → validação por tipo) → tabela `partner_events` (único por `partnerId`+`eventId`) → `PartnerEventForwarder` (rota interna do ORDER via `RouterClient.exchangeInternal`) + `PartnerEventForwardJob`. Erros `8009`–`8011`; `ClockConfig`, `@EnableScheduling`, propriedades e `database.sql` | `./mvnw clean package`: BUILD SUCCESS, 50 classes / 242 testes, 0 falhas. PARTNER-INTEGRATION: 29 → 57 testes (`PartnerEventFlowTest` ×7 com MockMvc, `PartnerEventServiceTest` ×9, `WebhookSignatureVerifierTest` ×5 com os vetores do simulador, `PartnerEventForwarderTest` ×3, `PartnerEventForwardJobTest`, +3 no `SimulatorConnectorTest`). Sem execução ponta a ponta nesta fase |
| 2026-12-03 | **Fase 4 — PAYMENT (R18–R20).** `PaymentStatus` com `PENDING`/`EXPIRED`/`REFUNDED` e `canChangeTo`; `GatewayResult.pending`; `PaymentGateway.createPix`/`refund`; `SimulatedPaymentGateway` (QR fictício, expiração pedida ou padrão, estorno `SIM-RF-`) e `SimulatedPixSettler` (paga o PIX após `pix-settle-seconds`); `PaymentEntity` com `pixQrCode`, `expiresAt`, `settledAt`, `refundId`, `refundedAt`, `notifiedAt`, `@Version` e transições `settle`/`expire`/`refund`; `PaymentService` (`settlePix`, `expirePix`, `refund` idempotente); `PixExpirationJob`; `OrderNotifier` (rota interna do ORDER, `exchangeInternal`, 3 tentativas). Endpoints `POST /payments/{id}/simulate-pix` e `POST /internal/payments/{id}/refund`; erros `6004`, `6005`; `ClockConfig`, `@EnableScheduling`, propriedades e `database.sql` | `./mvnw clean package`: BUILD SUCCESS, 54 classes / 267 testes, 0 falhas. PAYMENT: 24 → 49 testes (`PaymentServiceTest` ×11, `PaymentEntityTest` ×6, `PaymentFlowTest` ×5 com MockMvc, `SimulatedPaymentGatewayTest` ×5, `OrderNotifierTest` ×3, `PixJobsTest` ×2). Sem execução ponta a ponta nesta fase |
| 2026-12-03 | **Fase 5 — ORDER checkout (R10–R13).** `RouterClient.exchangeWithHeaders` (headers extras com credencial do usuário ou interna, mantendo a retentativa após 401). Domínio: `OrderStatus` (`CONFIRMED`, `PAYMENT_PENDING`, `REFUNDED`, `canChangeTo`, `customerCanCancel`, `isOpen`), `CancelReason` (+`EXPIRED`, `PARTNER_RELEASED`, `SHOWTIME_CANCELED`, `RESERVATION_LOST`), `TicketTypeCode`, `TicketType`, `OrderKey`, `ItemChoice`, `Showtime` com tipos e assentos reservados, `Reservation.expiresAt`, `PaymentResult` com `PENDING`/QR, `Money.plus`. `OrderEntity`: `orderKey`, `expiresAt`, `confirmedAt`, `pixQrCode`/`pixExpiresAt`, coleções `order_ticket_types` e `order_items`, transições `chooseTickets`/`confirm`/`awaitPixPayment`/`cancelFor`/`isExpired`. `OrderService` (Clock; `create` idempotente, `chooseTickets`, `confirm`, `pay` cartão/PIX, expiração), endpoints `PUT /orders/{id}/tickets` e `POST /orders/{id}/confirm`, header `Idempotency-Key` no `POST /orders`, resposta com `expiresAt`, `ticketTypes`, `items`, `confirmedAt`, `pix`; e-mail com o tipo por assento; erros `5013`–`5019`; `database.sql` | `./mvnw clean package`: BUILD SUCCESS, 55 classes / 298 testes, 0 falhas. ORDER: 38 → 69 testes (`OrderServiceTest` ×25, `OrderEntityTest` ×12, `OrderFlowTest` ×7 com MockMvc e `OrderService` real, `RouterClientTest` ×8, `PaymentClientTest` ×6, `PartnerIntegrationClientTest` ×3). Contrato conferido com `ShowtimeDetailDto`/`ReservationDto` do PARTNER-INTEGRATION e `PaymentResponseDto` do PAYMENT. Sem execução ponta a ponta nesta fase |
| 2026-12-03 | **Fase 6 — ORDER tempo real (R14–R17).** `OrderSettlement` (expire, approve com compensação, completePaid, refundForCanceledShowtime, refund); `OrderService.pay` no cartão compensa a reserva perdida (409 `5018`). `OrderEventService` + `InternalOrderController`: `POST {prefix}/internal/orders/{id}/payment-events` e `POST {prefix}/internal/partner-events` (`PartnerEventType`, `order_partner_events`/`ProcessedPartnerEventEntity`). `OrderReconciliationJob` (`@EnableScheduling`). `OrderEntity`: `refundRequestedAt`, `refundedAt`, `@Version`, `loseReservation`, `refundForCanceledShowtime`, `requestRefund`, `refunded`. `PaymentClient.find`/`refund`; `PartnerIntegrationClient` mapeia `8004`/`8005` → `5013`; erro `5020` (lock otimista); propriedades `order.reconcile.*`, `order.pix-grace-seconds`; `database.sql` | `./mvnw clean package`: BUILD SUCCESS, 58 classes / 330 testes, 0 falhas. ORDER: 69 → 101 testes (`OrderEventServiceTest` ×13, `InternalOrderFlowTest` ×10 com MockMvc e serviços reais, `OrderReconciliationJobTest` ×5, +2 no `OrderServiceTest`, +1 no `OrderEntityTest`, +1 no `PaymentClientTest`, +2 casos no `PartnerIntegrationClientTest`). Rotas conferidas com o `PartnerEventForwarder` (PARTNER-INTEGRATION) e o `OrderNotifier` (PAYMENT). Sem execução ponta a ponta nesta fase |
| 2026-12-03 | **Fase 7 — collections e documentação.** Bruno: `08 Orders` (Idempotency-Key + repetição), `09 Purchase` (tipos, confirmação, erros `5014`/`5016`/`5010`), `10 Refused Payment` (tipos + confirmação), novas `13 PIX` (liquidação automática e `simulate-pix` recusado) e `14 Partner Events` (liberação na bilheteria, sessão cancelada com estorno, venda na bilheteria, webhook sem assinatura, rota interna com `XYZ-123`), `15 Cleanup`; ambiente com `partnerSimulatorUrl`/`partnerApiKey`; `generate-collections.py` estendido e Postman regenerada (14 pastas / 80 requisições). ORDER: `refundRequestedAt`/`refundedAt` na resposta. Docs: README (fluxo, endpoints, erros, variáveis, collections, migração do banco), AGENTS, baseline 000, `ESTADO-ATUAL`, `ROADMAP`, skill `run-local`, índice das specs, BACKLOG | `./mvnw clean package`: BUILD SUCCESS, 58 classes / 330 testes. Plataforma local (`build-all.sh` + `start-all.sh`, 11 apps UP + simulador; banco antigo migrado com ALTERs/seeds): collection executada de `01` a `15`, **80/80 requisições com asserts verdes**. Evidências: `partner_events` com os 3 eventos `FORWARDED` na 1ª tentativa e 3 linhas em `order_partner_events`; PIX `APPROVED` com `notifiedAt`; cartão da sessão cancelada `REFUNDED` (`refundId`); pedidos `PAID`, `CANCELED` (`CUSTOMER`, `PAYMENT_REFUSED`, `PARTNER_RELEASED`) e `REFUNDED`; e-mails de ingressos e de sessão cancelada no Mailpit; nenhum erro novo nos logs. Não exercitado ponta a ponta: expiração por tempo (10 min) e reconciliação (cobertas por testes). Plataforma encerrada com `stop-all.sh` |
