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
- `POST /internal/payments/{id}/refund`: estorno (chamado pelo ORDER).
- Status: `PENDING`, `APPROVED`, `REFUSED`, `EXPIRED`, `REFUNDED`. O token do cartão nunca é gravado.

## Dados e dependências
- Banco `cinegate_payment`: `payments`.
- Chama: ORDER (`/internal/orders/{id}/payment-events`, conta interna). Chamado por: ORDER.
- Ids públicos (spec 025): `{id}` e `id` são o `publicId` (UUID) do pagamento; `orderId` é o id público do pedido. Os jobs do PIX usam o id interno, que não sai do serviço.

## Jobs
`PixExpirationJob` (expira PIX vencido) e `SimulatedPixSettler` (adquirente simulada: liquida o PIX após alguns segundos).

## Erros
Faixa `6000`–`6099` (ex.: `6003` cartão sem token).

## Testes
51 testes.

## Pontos de atenção
- **Decisão de negócio de 2026-12-06:** a plataforma **não** cobra o ingresso no fluxo padrão (o parceiro cobra e
  informa o status). Este serviço sai do fluxo padrão, mas **não deve ser removido**: é a base da futura opção de
  pagamento pela plataforma, para parceiros sem sistema próprio (BACKLOG; análise de negócio, L6).
- O estorno não tem idempotency key junto à adquirente (spec 018, que deve ser revista à luz da decisão acima).
- Jobs sem bloqueio entre réplicas (spec 018).
