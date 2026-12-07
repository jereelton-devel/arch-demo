# CINEGATE-PARTNER-INTEGRATION

> Integração com os sistemas dos parceiros (cinemas): cadastro, conectores e eventos. Único serviço que fala com os parceiros.

## Objetivo
Isolar a plataforma das diferenças entre os sistemas dos cinemas (camada anticorrupção). Os serviços de vendas falam
só com este serviço, que traduz para o sistema de cada parceiro pelo `PartnerConnector`.

## Funcionalidades
- **Cadastro de parceiros** (`/partners`, `/partners/{id}`): URL e credenciais nunca são expostas; o parceiro de
  demonstração `CINE-DEMO` (→ PARTNER-SIMULATOR) é criado na subida (`DemoPartnerLoader`).
- **Saída (plataforma → parceiro)**, via conector (`connectorType`, hoje `SIMULATOR`, header `X-Api-Key`):
  - `GET /partners/{id}/showtimes` e `/showtimes/{showtimeId}`: sessões (com o fim, `endsAt`, quando o parceiro o
    informa; spec 033), tipos de ingresso e mapa de assentos;
  - `POST /partners/{id}/reservations` (com `Idempotency-Key`), `.../{code}/confirm`, `.../{code}/release`: usados
    pelo ORDER (o `confirm` deixou de ser usado pelo ORDER na spec 026: o parceiro vende os assentos ao cobrar);
  - cobrança (spec 026): `POST /partners/{id}/reservations/{code}/charge` (`{amount, method, expiresAt}`: só valor,
    meio e prazo, nenhum dado pessoal; uma cobrança por reserva), `GET .../charge` (consulta) e
    `POST .../charge/refund` (estorno, idempotente); resposta com `chargeId`, `status`, `checkoutUrl`/`pixQrCode`,
    `expiresAt`, `transactionId`, `paidAt`, `invoiceNumber`.
- **Entrada (parceiro → plataforma)**, sempre pelo ROUTER com `client_credentials` + Access-Code de parceiro:
  - `GET /partners/me` (parceiro identificado pelo `X-Partner-Code` que o ROUTER injeta);
  - `POST /partners/events`: webhook assinado (HMAC-SHA256, `X-Timestamp` + `X-Signature`, janela anti-replay),
    deduplicado por `partnerId` + `eventId` e repassado ao ORDER pela rota interna (com retentativa por job). Tipos:
    `RESERVATION_EXPIRED`, `RESERVATION_RELEASED`, `SHOWTIME_CANCELED`, `SEATS_CHANGED` e, na spec 026,
    `CHARGE_PAID`, `CHARGE_REFUSED`, `CHARGE_EXPIRED`, `CHARGE_REFUNDED`, `INVOICE_ISSUED` (bloco `charge`
    obrigatório; `CHARGE_PAID` exige meio, valor, `transactionId` e `paidAt`; `INVOICE_ISSUED`, o número da nota) e,
    na spec 018, `INVOICE_CANCELED` (nota cancelada pelo parceiro no estorno; também exige o número da nota);
  - `GET /partners/me/invoices[/{id}]` (spec 016): notas emitidas em nome do parceiro (lista mascarada, detalhe
    completo, via INVOICE). Desde a spec 026 a nota do ingresso é emitida pelo próprio parceiro, e o INVOICE não
    recebe notas novas do fluxo de compra.

## Dados e dependências
- Banco `cinegate_partner_integration`: `partners`, `partner_events` (com os dados da cobrança dos eventos
  `CHARGE_*`). API keys e segredos HMAC vêm da configuração
  (`partner.api-keys[CODIGO]`, `partner.webhook-secrets[CODIGO]`).
- Chama: sistemas dos parceiros (externo), ORDER (`/internal/partner-events`) e INVOICE (`/internal/invoices`), via
  ROUTER. Chamado por: ORDER, app/operador e parceiros.
- Ids públicos (spec 025): `{id}` e `id` do parceiro são o `publicId` (UUID); o evento repassado ao ORDER leva o id público do parceiro.

## Jobs
`PartnerEventForwardJob`: reenvia ao ORDER os eventos ainda não entregues, numa réplica por vez (`JobLock`, spec 018).

## Erros
Faixa `8000`–`8099` (ex.: `8008` sem credencial de parceiro, `8010`/`8011` assinatura/janela, `8012` nota não
encontrada, `8014` cobrança não encontrada, `8015` reserva que não pode mais ser cobrada, `8016` cobrança não
estornável).

## Testes
Testes do conector (inclusive que o pedido de cobrança não leva dado pessoal), da assinatura, dos eventos e do fluxo
das rotas de parceiro, de cobrança e de notas.

## Pontos de atenção
- Só existe o conector `SIMULATOR`. A análise de negócio (L3) prevê um conector `PLATFORM` (parceiro sem sistema
  próprio, que usaria a cobrança da plataforma; BACKLOG).
- Os segredos dos parceiros ficam em propriedades; o autocadastro do parceiro (L5) exigirá emissão e rotação de credenciais.
- O job roda numa réplica por vez (`JobLock`, tabela `scheduled_locks` com o relógio do banco; `partner.job-lock.*`,
  spec 018).
