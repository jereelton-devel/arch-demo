# CINEGATE-ORDER

> Pedidos de ingresso: orquestra a compra do início ao fim (reserva → tipos → confirmação → cobrança no parceiro →
> ingressos).

## Objetivo
Ser o dono do pedido e coordenar os outros serviços na compra em tempo real (specs 003 e 026), mantendo o pedido
consistente mesmo com falhas, repetições e eventos do parceiro. **O parceiro vende e cobra o ingresso** (spec 026): o
ORDER pede a cobrança e acompanha o status; não toca em cartão nem emite nota.

## Funcionalidades
- `POST /orders` (com `Idempotency-Key`): valida o usuário (USERS), busca a sessão e reserva os assentos no parceiro
  por 10 min (`RESERVED`).
- `PUT /orders/{id}/tickets`: um tipo de ingresso por assento (preços do parceiro); `POST /orders/{id}/confirm`: trava
  tipos e total (`CONFIRMED`). O antigo `documentOnInvoice` (spec 016) é ignorado: o CPF da nota é informado pelo
  cliente no checkout do parceiro.
- `POST /orders/{id}/pay` com `{method: PIX | CREDIT_CARD}`: pede a cobrança ao parceiro via PARTNER-INTEGRATION
  (código da reserva, valor, meio e prazo = fim da reserva; nenhum dado pessoal) e deixa o pedido `PAYMENT_PENDING` com
  `charge{method, checkoutUrl | pixQrCode, expiresAt}`. Uma cobrança por reserva: repetir o `pay` devolve a mesma.
  Parceiro que não aceita mais cobrar → 409 `5013` e o pedido expira; parceiro fora do ar → 502 `5009`, o pedido
  continua `CONFIRMED`.
- Eventos do parceiro (`/internal/partner-events`, repassados pelo PARTNER-INTEGRATION):
  - `CHARGE_PAID`: o parceiro vendeu os assentos junto com o pagamento; `PAID` com o comprovante
    (`payment{method, transactionId, paidAt, amount}`), um ingresso `TKT-...` por assento e e-mail (MAILER).
  - `CHARGE_REFUSED` / `CHARGE_EXPIRED`: `CANCELED` (`PAYMENT_REFUSED` / `EXPIRED`).
  - `CHARGE_PAID` depois do prazo ou num pedido já `CANCELED` (pagamento tardio): o pedido fica/passa a `CANCELED`
    (`EXPIRED`), registra `lateChargeAt` e pede o estorno ao parceiro (`refundCharge`).
  - `CHARGE_REFUNDED`: confirma o estorno pedido (`refundedAt`) ou marca `REFUNDED` se o parceiro estornou sozinho.
  - `INVOICE_ISSUED` (ou `invoiceNumber` no `CHARGE_PAID`): número da nota emitida pelo parceiro (`NFP-...`).
  - Reserva expirada/liberada e sessão cancelada (estorno pedido ao parceiro → `REFUNDED`), como na spec 003.
- `POST /orders/{id}/cancel`, `GET /orders[?userId=]`, `GET /orders/{id}`. Cliente final só vê os próprios pedidos
  (`X-Customer-Id`; pedido alheio → 404).
- Estados: `RESERVED → CONFIRMED → PAYMENT_PENDING → PAID`, `CANCELED`, `PAID → REFUNDED`
  (`OrderStatus.canChangeTo`); a regra de cada status da cobrança fica em `OrderEventService.applyCharge` (evento,
  resposta do `pay` e reconciliação); passos comuns em `OrderSettlement`.

## Dados e dependências
- Banco `cinegate_order`: `orders` (com `chargeId`, `chargeMethod`, `checkoutUrl`, `pixQrCode`, `chargeExpiresAt`,
  `transactionId`, `paidAt`, `lateChargeAt`), `order_ticket_types`, `order_items`, `order_tickets`,
  `order_partner_events`. `@Version` nas entidades alteradas por callbacks/jobs.
- Chama (via ROUTER; `RouterClient` repassa o token ou usa a conta interna): USERS, PARTNER-INTEGRATION, MAILER.
  Não chama mais PAYMENT nem INVOICE (spec 026).
- Ids públicos (spec 025): `{id}` e `id` são o `publicId` (UUID) do pedido; `userId` e `partnerId` guardam ids públicos
  (`char(36)`); e-mails e logs citam o id público. O `chargeId` é o id da cobrança no parceiro.

## Jobs
`OrderReconciliationJob` (60 s): expira pedidos vencidos, consulta no parceiro a cobrança de pedidos
`PAYMENT_PENDING` sem evento (passado o prazo + `order.charge-grace-seconds`, 30 s, sem cobrança ou ainda pendente →
expira) e pede de novo os estornos pendentes.

## Erros
Faixa `5000`–`5099` (ex.: `5007` não cancelável, `5009` parceiro fora do ar, `5010` não pode pagar, `5013` reserva
expirada, `5014`–`5016` tipos, `5017` evento inválido, `5023` cobrança não encontrada, `5024` cobrança não
estornável). Deixaram de ser usados: `5011`, `5012`, `5018`, `5022`.

## Testes
Testes unitários (value objects, transições, settlement, eventos, reconciliação, clients) e de fluxo (checkout
completo `pay` → evento → `PAID`, callbacks internos).

## Pontos de atenção
- É o serviço mais acoplado (3 dependências síncronas). Mensageria está no BACKLOG.
- Pagamento tardio decidido pelo relógio do ORDER (`paidAt` do parceiro ≥ prazo da cobrança): com relógios muito
  diferentes, um pagamento aceito no limite pelo parceiro pode ser estornado.
- O e-mail de ingressos pode sair antes da nota do parceiro (`INVOICE_ISSUED` depois); o comprovante virá na spec 028.
- Textos dos e-mails (ingressos, cancelamento) estão fixos no Java em pt-BR (item "Idioma do cliente").
- O job não tem bloqueio entre réplicas (spec 018).
