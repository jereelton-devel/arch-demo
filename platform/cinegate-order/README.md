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
- `POST /orders/{id}/pay` com `{method: PIX | CREDIT_CARD | DEBIT_CARD}` (débito pelo banco do cliente no checkout do parceiro, spec 043): pede a cobrança ao parceiro via PARTNER-INTEGRATION
  (código da reserva, valor, meio e prazo = fim da reserva; nenhum dado pessoal) e deixa o pedido `PAYMENT_PENDING` com
  `charge{method, checkoutUrl | pixQrCode, expiresAt}` (`checkoutUrl` no crédito e no débito). Uma cobrança por reserva: repetir o `pay` devolve a mesma.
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
  - `INVOICE_CANCELED` (spec 018): o parceiro cancelou a nota do pedido estornado → `invoiceCanceledAt` (só a nota que
    o pedido tem; outro número é aceito e ignorado).
  - Reserva expirada/liberada e sessão cancelada (estorno pedido ao parceiro → `REFUNDED`), como na spec 003.
- `POST /orders/{id}/cancel`, `GET /orders[?userId=]`, `GET /orders/{id}`. Com `page` (0..) e `size` (1–100; 20 com
  só o `page`), `GET /orders` devolve uma página, do mais recente ao mais antigo, com os headers `X-Total-Count` e
  `X-Page` (spec 036; inválidos → `5000`); sem eles, a lista inteira como antes. Cliente final só vê os próprios pedidos
  (`X-Customer-Id`; pedido alheio → 404).
- Horário da sessão (spec 033, `SalesRules`): a reserva fecha 40 min antes do fim da sessão (`endsAt` do parceiro;
  sem ele, no início) → `5025`; depois do início exige `lateEntryAccepted: true` no `POST /orders` (ou no `pay`, se a
  reserva foi antes do início) → `5026`, e a sala com ≥ 60% dos assentos `AVAILABLE` → `5027`. O prazo da cobrança é
  o menor entre o fim da reserva e 30 min antes do fim da sessão. Um pedido `PAID` é cancelado pelo cliente em até
  15 min após `paidConfirmedAt` com `{reason, comment}` (`CHANGE_OF_PLANS`, `WRONG_SHOWTIME`, `WRONG_SEATS`,
  `LATE_FOR_THE_SHOWTIME`, `OTHER` + comentário): `REFUNDED` (`CUSTOMER`), estorno pedido ao parceiro (pendente se
  ele falhar, reenviado pela reconciliação), e-mail; fora da janela `5028`. O motivo não vai ao parceiro.
  Propriedades `order.sales.close-before-end-minutes` (40), `order.sales.pay-before-end-minutes` (30),
  `order.late-sale.min-free-ratio` (0.60), `order.customer-cancel-window-minutes` (15).
- Estados: `RESERVED → CONFIRMED → PAYMENT_PENDING → PAID`, `CANCELED`, `PAID → REFUNDED`
  (`OrderStatus.canChangeTo`); a regra de cada status da cobrança fica em `OrderEventService.applyCharge` (evento,
  resposta do `pay` e reconciliação); passos comuns em `OrderSettlement`.

## Dados e dependências
- Banco `cinegate_order`: `orders` (com `chargeId`, `chargeMethod`, `checkoutUrl`, `pixQrCode`, `chargeExpiresAt`,
  `transactionId`, `paidAt`, `lateChargeAt`; spec 018: `ticketsMailAttempts`, `invoiceCheckedAt`, `invoiceOverdueAt`,
  `invoiceCanceledAt`), `order_ticket_types`, `order_items`, `order_tickets`, `order_partner_events` e
  `scheduled_locks` (bloqueio do job). `@Version` nas entidades alteradas por callbacks/jobs.
- Chama (via ROUTER; `RouterClient` repassa o token ou usa a conta interna): USERS, PARTNER-INTEGRATION, MAILER.
  Não chama mais PAYMENT nem INVOICE (spec 026).
- Ids públicos (spec 025): `{id}` e `id` são o `publicId` (UUID) do pedido; `userId` e `partnerId` guardam ids públicos
  (`char(36)`); e-mails e logs citam o id público. O `chargeId` é o id da cobrança no parceiro.

## Jobs
`OrderReconciliationJob` (60 s), numa réplica por vez (`JobLock`, tabela `scheduled_locks` com o relógio do banco;
`order.job-lock.*`, spec 018):
- expira pedidos vencidos;
- consulta no parceiro a cobrança de pedidos `PAYMENT_PENDING` sem evento (passado o prazo +
  `order.charge-grace-seconds`, 30 s, sem cobrança ou ainda pendente → expira);
- pede de novo os estornos pendentes;
- reenvia o e-mail de ingressos que falhou (`PAID` com `ticketsSent=false`, a cada `order.tickets-mail.retry-after-seconds`,
  até `order.tickets-mail.max-attempts` = 10; no limite, `log.error`);
- busca no parceiro a nota que não chegou (pago há 5 min, consulta a cada 10 min) e o cancelamento da nota de um pedido
  estornado; passado `order.invoice.max-wait-seconds` (1 dia), marca `invoiceOverdue` e para de consultar.

## Erros
Faixa `5000`–`5099` (ex.: `5007` não cancelável, `5009` parceiro fora do ar, `5010` não pode pagar, `5013` reserva
expirada, `5014`–`5016` tipos, `5017` evento inválido, `5023` cobrança não encontrada, `5024` cobrança não
estornável, `5025` vendas encerradas para a sessão, `5026` aceite da entrada atrasada exigido, `5027` sala cheia
demais para a venda com o filme começado, `5028` janela de cancelamento encerrada). Deixaram de ser usados: `5011`, `5012`, `5018`, `5022`.

## Testes
Testes unitários (value objects, transições, settlement, eventos, reconciliação, clients) e de fluxo (checkout
completo `pay` → evento → `PAID`, callbacks internos).

## Pontos de atenção
- É o serviço mais acoplado (3 dependências síncronas). Mensageria está no BACKLOG.
- Pagamento tardio decidido pelo relógio do ORDER (`paidAt` do parceiro ≥ prazo da cobrança): com relógios muito
  diferentes, um pagamento aceito no limite pelo parceiro pode ser estornado.
- O e-mail de ingressos pode sair antes da nota do parceiro (`INVOICE_ISSUED` depois); o comprovante virá na spec 028.
- Se o MAILER enviar mas a resposta se perder, o reenvio da reconciliação manda o e-mail de novo (BACKLOG).
- Nota atrasada só fica marcada no pedido (`invoiceOverdue`), sem aviso ao parceiro (BACKLOG).
- Textos dos e-mails (ingressos, cancelamento) estão fixos no Java em pt-BR (item "Idioma do cliente").
- O bloqueio do job usa a tabela `scheduled_locks` do próprio banco (sem ShedLock, spec 018 D1).
