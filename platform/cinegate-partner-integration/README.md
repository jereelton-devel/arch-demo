# CINEGATE-PARTNER-INTEGRATION

> Integração com os sistemas dos parceiros (cinemas): cadastro, conectores e eventos. Único serviço que fala com os parceiros.

## Objetivo
Isolar a plataforma das diferenças entre os sistemas dos cinemas (camada anticorrupção). Os serviços de vendas falam
só com este serviço, que traduz para o sistema de cada parceiro pelo `PartnerConnector`.

## Funcionalidades
- **Cadastro de parceiros** (`/partners`, `/partners/{id}`): URL e credenciais nunca são expostas. Cada parceiro (um
  cinema, até a 008/029) tem o **endereço** (spec 036: CEP, logradouro, número, bairro, cidade e UF; dado público do
  cinema, não pessoal) no bloco `address`; `GET /partners?city=&state=` filtra pela cidade/UF ignorando acentos e
  caixa (UF inválida → `8000`). Os cinemas de demonstração `CINE-DEMO` (São Paulo – SP) e `CINE-CENTRO` (Rio de
  Janeiro – RJ), ambos servidos pelo PARTNER-SIMULATOR, são criados ou completados na subida (`DemoPartnerLoader`,
  `partner.demo.cinemas[n].*`).
- **Saída (plataforma → parceiro)**, via conector (`connectorType`, hoje `SIMULATOR`, header `X-Api-Key`):
  - `GET /partners/{id}/showtimes` e `/showtimes/{showtimeId}`: sessões (com o fim, `endsAt`, quando o parceiro o
    informa; spec 033), tipos de ingresso, mapa de assentos e a mídia enviada pelo parceiro (`posterUrl` 2:3 e
    `bannerUrl` 16:9, spec 036: só URL absoluta `http(s)` de até 500 caracteres; outra vira `null`, sem baixar nada) e
    a ficha do filme (`movie`, spec 036 R14: campos opcionais saneados um a um; campo fora do contrato vira `null`,
    a sessão nunca é recusada por causa da ficha; ficha sem nenhum campo válido → `movie: null`);
  - `POST /partners/{id}/reservations` (com `Idempotency-Key`), `.../{code}/confirm`, `.../{code}/release`: usados
    pelo ORDER (o `confirm` deixou de ser usado pelo ORDER na spec 026: o parceiro vende os assentos ao cobrar);
  - cobrança (spec 026): `POST /partners/{id}/reservations/{code}/charge` (`{amount, method: PIX | CREDIT_CARD | DEBIT_CARD, expiresAt}`: só valor,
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
- **Bancos anteriores à spec 036:** as colunas de endereço nascem pelo Hibernate (`ddl-auto=update`) e o
  `DemoPartnerLoader` completa os endereços. O 2º cinema também precisa dos seeds do AUTHORIZATOR e do ROUTER, que só
  rodam num volume novo; num banco existente:
  ```sql
  INSERT IGNORE INTO cinegate_authorizator.client_authorizator VALUES (6,'cinegate_partner_cine_centro','MTExMTExMTEtMjIyMi0zMzMzLTQ0NDQtYWFhYWFhYWFhYWFh','partner',3600,0);
  INSERT IGNORE INTO cinegate_router.access_control_router VALUES (6,'PTN-CINE-CENTRO','Y2luZWdhdGVfcGFydG5lcl9jaW5lX2NlbnRybzoxMTExMTExMS0yMjIyLTMzMzMtNDQ0NC1hYWFhYWFhYWFhYWE=','client_credentials','http://localhost:33001/huntercodexs/api/v1/cinegate/oauth/check_token',1,null,null,null,'/huntercodexs/api/v1/cinegate/partners','CINE-CENTRO',0,0,null);
  ```
- O status da sessão do parceiro (`CANCELED`) não é repassado: a sessão cancelada continua na lista (BACKLOG).
- O job roda numa réplica por vez (`JobLock`, tabela `scheduled_locks` com o relógio do banco; `partner.job-lock.*`,
  spec 018).
