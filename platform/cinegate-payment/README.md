# CINEGATE-PAYMENT

> Pagamentos dos pedidos com uma adquirente simulada (cartão, PIX, estorno).

## Objetivo
Processar o pagamento do pedido atrás de uma interface trocável (`PaymentGateway`), sem que o ORDER conheça a
adquirente. Hoje a adquirente é simulada (`SimulatedPaymentGateway`).

## Funcionalidades
- `POST /payments` com `{orderId, amount, method, cardToken?, expiresAt?}`:
  - `CREDIT_CARD`: aprovação síncrona (`tok_declined` e `tok_insufficient_funds` são recusados na simulação);
  - `PIX`: cria o QR code (`PENDING`), válido até o fim da reserva; a liquidação é avisada depois ao ORDER.
- `GET /payments[?orderId=]`, `GET /payments/{id}`.
- `POST /payments/{id}/simulate-pix` (demonstração): aprova ou recusa um PIX na hora.
- `POST /internal/payments/{id}/refund`: estorno (era chamado pelo ORDER até a spec 026).
- Status: `PENDING`, `APPROVED`, `REFUSED`, `EXPIRED`, `REFUNDED`. O token do cartão nunca é gravado.

## Dados e dependências
- Banco `cinegate_payment`: `payments`.
- Chama: ORDER (`/internal/orders/{id}/payment-events`, conta interna; rota removida na spec 026, ver pontos de
  atenção). Desde a spec 026 nenhum serviço chama o PAYMENT no fluxo de compra.
- Ids públicos (spec 025): `{id}` e `id` são o `publicId` (UUID) do pagamento; `orderId` é o id público do pedido. Os jobs do PIX usam o id interno, que não sai do serviço.

## Jobs
`PixExpirationJob` (expira PIX vencido) e `SimulatedPixSettler` (adquirente simulada: liquida o PIX após alguns segundos).

## Erros
Faixa `6000`–`6099` (ex.: `6003` cartão sem token).

## Testes
51 testes.

## Pontos de atenção
- **Fora do fluxo de compra desde a spec 026:** o parceiro cobra o ingresso e informa o status por eventos; o ORDER
  não chama mais este serviço. Ele **não deve ser removido** (D9): é a base da futura opção de pagamento pela
  plataforma, para parceiros sem sistema próprio (modo `PLATFORM`, BACKLOG; análise de negócio, L6), e da cobrança
  das faturas ao parceiro (specs 030/031).
- Usado diretamente, o aviso de liquidação do PIX ao ORDER recebe 404 (rota `payment-events` removida) e é
  descartado após `payment.order-callback.max-attempts` (3) tentativas. Religar exige o modo `PLATFORM`.
- O estorno não tem idempotency key junto à adquirente; ficou fora da spec 018 (vale para o modo `PLATFORM`, BACKLOG).
- Jobs sem bloqueio entre réplicas: ficaram fora da spec 018 (D5) por o PAYMENT estar fora do fluxo (BACKLOG).
