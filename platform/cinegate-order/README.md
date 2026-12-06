# CINEGATE-ORDER

> Pedidos de ingresso: orquestra a compra do início ao fim (reserva → tipos → confirmação → pagamento → ingressos).

## Objetivo
Ser o dono do pedido e coordenar os outros serviços na compra em tempo real (spec 003), mantendo o pedido consistente
mesmo com falhas, repetições e eventos do parceiro.

## Funcionalidades
- `POST /orders` (com `Idempotency-Key`): valida o usuário (USERS), busca a sessão e reserva os assentos no parceiro
  por 10 min (`RESERVED`).
- `PUT /orders/{id}/tickets`: um tipo de ingresso por assento (preços do parceiro); `POST /orders/{id}/confirm`
  (opcional `{"documentOnInvoice": true}`, spec 016): trava tipos e total (`CONFIRMED`).
- `POST /orders/{id}/pay` com `{method, cardToken}`: cartão (síncrono) ou PIX (`PAYMENT_PENDING`, aviso posterior).
  Pago: confirma os assentos no parceiro, emite a nota (INVOICE), gera um ingresso `TKT-...` por assento e envia por
  e-mail (MAILER) (`PAID`). Se o parceiro não confirma os assentos após a aprovação (recusa ou falha de comunicação),
  o pedido é compensado: libera a reserva (tolerando falha), `CANCELED(RESERVATION_LOST)`, estorno e e-mail (409
  `5018`). A liberação impede que uma confirmação atrasada deixe o assento vendido sem pedido (spec 022).
- `POST /orders/{id}/cancel`, `GET /orders[?userId=]`, `GET /orders/{id}`. Cliente final só vê os próprios pedidos
  (`X-Customer-Id`; pedido alheio → 404).
- Rotas internas: `/internal/orders/{id}/payment-events` (PAYMENT) e `/internal/partner-events` (PARTNER-INTEGRATION):
  expiração, liberação na bilheteria e sessão cancelada (estorno → `REFUNDED`).
- Estados: `RESERVED → CONFIRMED → PAID | PAYMENT_PENDING → PAID`, `CANCELED`, `PAID → REFUNDED`
  (`OrderStatus.canChangeTo`); passos comuns em `OrderSettlement`.

## Dados e dependências
- Banco `cinegate_order`: `orders`, `order_ticket_types`, `order_items`, `order_tickets`, `order_partner_events`.
  `@Version` nas entidades alteradas por callbacks/jobs.
- Chama (via ROUTER; `RouterClient` repassa o token ou usa a conta interna): USERS, PARTNER-INTEGRATION, PAYMENT,
  INVOICE, MAILER.
- Ids públicos (spec 025): `{id}` e `id` são o `publicId` (UUID) do pedido; `userId`, `partnerId` e `paymentId` guardam ids públicos (`char(36)`); e-mails e logs citam o id público.

## Jobs
`OrderReconciliationJob` (60 s): expira pedidos vencidos, consulta PIX sem aviso e reenvia estornos pendentes.

## Erros
Faixa `5000`–`5099` (ex.: `5007` não cancelável, `5010` não pode pagar, `5014`–`5016` tipos, `5018` assentos perdidos
após aprovação, `5019`/`5022` CPF na nota).

## Testes
133 testes (value objects, transições, settlement, clients e fluxo completo).

## Pontos de atenção
- **Decisão de negócio de 2026-12-06:** a plataforma não cobra o ingresso; o ORDER passará a pedir a cobrança ao
  parceiro e a seguir o status por eventos (análise de negócio, L6). Muda o `pay`, o `PaymentClient` e parte do
  `OrderSettlement`.
- É o serviço mais acoplado (5 dependências síncronas). Mensageria está no BACKLOG.
- Resíduo do timeout na confirmação (spec 022): se o parceiro real já tiver aplicado a confirmação quando a liberação
  chega, ela falha e o assento fica vendido sem pedido. Corrigir exige consultar o estado da reserva no parceiro
  (BACKLOG).
- Textos dos e-mails (ingressos, cancelamento) e a descrição da nota estão fixos no Java em pt-BR (item "Idioma do cliente").
- Pós-venda incompleto: estorno não cancela a nota, pedido `PAID` sem nota não é reemitido (spec 018). O job não tem
  bloqueio entre réplicas (spec 018).
