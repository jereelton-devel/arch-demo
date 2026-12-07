# CINEGATE-PARTNER-SIMULATOR

> Simulação do sistema **externo** de um cinema parceiro (sessões, assentos, reservas, bilheteria).

## Objetivo
Permitir testar a integração com parceiros sem um cinema real. Representa um sistema de terceiros: porta fixa
(`:33010`), fora do Eureka e do ROUTER, com API própria (`/partner-simulator/api`) e header `X-Api-Key`.

## Funcionalidades
- Sessões: `GET /showtimes`, `GET /showtimes/{id}` (tipos de ingresso `INTEIRA`, `MEIA_ESTUDANTE`, `MEIA_IDOSO`,
  `PCD`; mapa de assentos `AVAILABLE`/`RESERVED`/`SOLD`, incluindo `WHEELCHAIR`/`COMPANION`).
- Reservas: `POST /reservations` (com `Idempotency-Key`), `.../{code}/confirm`, `.../{code}/release`.
- Cobrança (spec 026): `POST /reservations/{code}/charge` (`{amount, method: PIX | CREDIT_CARD, expiresAt}`; uma por
  reserva, repetir devolve a mesma; prazo = menor entre o pedido e o fim da reserva), `GET .../charge` e
  `POST .../charge/refund`. O cartão é pago no checkout simulado (`checkoutUrl`) e o PIX pelo payload
  `PIX-PARTNER-SIM|chargeId|valor`. Pagar **vende os assentos** junto (atômico); recusar libera a reserva; a cobrança
  expira com a reserva (`CHARGE_EXPIRED` no lugar do `RESERVATION_EXPIRED`); nota emitida pelo parceiro (`NFP-...`),
  cancelada no estorno (`invoiceCanceledAt`, evento `INVOICE_CANCELED`, spec 018).
- Ações de bilheteria (demonstração): `POST /showtimes/{id}/box-office-sales`, `POST /showtimes/{id}/cancel`,
  `POST /reservations/{code}/box-office-release`.
- Eventos para a plataforma: webhook pelo ROUTER, com a credencial do parceiro (`client_credentials` +
  `PTN-CINE-DEMO`) e assinatura HMAC (`RESERVATION_EXPIRED`, `RESERVATION_RELEASED`, `SHOWTIME_CANCELED`,
  `SEATS_CHANGED` e, na spec 026, `CHARGE_PAID`, `CHARGE_REFUSED`, `CHARGE_EXPIRED`, `CHARGE_REFUNDED`,
  `INVOICE_ISSUED`, com o bloco `charge`: id, meio, valor, transação, pagamento e nota; nenhum dado pessoal; na spec
  018, `INVOICE_CANCELED`).
- Dados de demonstração criados na subida (`DemoDataLoader`) quando não há sessões.
- **Controles de demonstração** (spec 022), em `/partner-simulator/api/demo` (mesmo `X-Api-Key`; desligáveis com
  `partner.demo.controls-enabled=false` → 403 `9010`; estado em memória, só nesta instância):
  - `POST /demo/showtimes`: cria uma sessão (padrão: amanhã 20:00, 120 min, 30,00, 5 × 8 assentos; `startsAt` e
    `durationMinutes` aceitos; a sessão informa o fim, `endsAt`, spec 033);
  - `PUT|GET|DELETE /demo/faults` e `DELETE /demo/faults/{operation}`: injeta uma falha por operação chamada pela
    plataforma (`SHOWTIMES`, `SHOWTIME`, `RESERVE`, `CONFIRM`, `RELEASE`, `CHARGE`, `CHARGE_STATUS`,
    `CHARGE_REFUND`) no modo `DELAY` (`delayMs`), `ERROR` (`status`, `errorCode` `9012`) ou `REJECT` (recusa de
    negócio: 9001/9003/9007/9006/9014/9013/9015), com `times` opcional;
  - `POST /demo/charges/{chargeId}/pay` (`{outcome: APPROVED | REFUSED, issueInvoice, late}`): o cliente paga (ou é
    recusado) no checkout/PIX do parceiro; `issueInvoice=false` deixa a nota para depois; `late=true` aprova depois
    do prazo, inclusive uma cobrança já expirada, **sem vender os assentos** (a plataforma pede o estorno);
  - `POST /demo/charges/{chargeId}/invoice`: o parceiro emite a nota de uma cobrança paga (`INVOICE_ISSUED`); numa
    cobrança já estornada, a nota nasce cancelada (`INVOICE_ISSUED` + `INVOICE_CANCELED`, spec 018);
  - `PUT|GET /demo/settings`: `holdSeconds` = tempo de reserva em segundos (`null` = `partner.hold-minutes`);
  - `POST /demo/expirations`: roda a expiração agora (mesmo efeito do job);
  - `GET /demo/events`, `POST /demo/events/{eventId}/replay` e `POST /demo/events`: eventos recentes, reenvio com o
    mesmo `eventId` e evento avulso (com `occurredAt` antigo, assinatura errada ou `X-Timestamp` deslocado), enviados
    uma vez e de forma síncrona; a resposta traz o status devolvido pela plataforma.

## Dados e dependências
- Banco `cinegate_partner_simulator`: `showtimes`, `ticket_types`, `seats`, `reservations`, `charges`.
- Chama: ROUTER (token + webhook de eventos). Chamado por: PARTNER-INTEGRATION (conector `SIMULATOR`).

## Jobs
`ReservationExpirationJob` (30 s): expira reservas vencidas (e a cobrança pendente delas) e avisa a plataforma.
`POST /demo/expirations` faz o mesmo na hora.

## Erros
Faixa `9000`–`9099` (cobrança: `9013` não encontrada, `9014` reserva não cobrável, `9015` não estornável, `9016`
cobrança expirada, `9017` não pendente, `9018` não paga).

## Testes
Testes unitários e de fluxo (inclui `DemoFlowTest`, `FaultTest`, `ChargeServiceTest` e `ChargeFlowTest`).

## Pontos de atenção
- Os controles de demonstração existem só porque este serviço é um simulador: um parceiro real não tem nada parecido.
  Usados pelas pastas 18–20 da Bruno e para criar as sessões das pastas 07 e 14.
- O cliente HTTP do JDK descarta o corpo de uma resposta 401: no envio avulso de evento recusado, `platformBody` vem
  vazio (o `platformStatus` 401 basta; o `errorCode` aparece no log da plataforma).
- Os códigos de tipo de ingresso em português são do "sistema do parceiro" e fazem parte do contrato (BACKLOG).
