# CINEGATE-PARTNER-INTEGRATION

> Integração com os sistemas dos parceiros (cinemas): cadastro, conectores e eventos. Único serviço que fala com os parceiros.

## Objetivo
Isolar a plataforma das diferenças entre os sistemas dos cinemas (camada anticorrupção). Os serviços de vendas falam
só com este serviço, que traduz para o sistema de cada parceiro pelo `PartnerConnector`.

## Funcionalidades
- **Cadastro de parceiros** (`/partners`, `/partners/{id}`): URL e credenciais nunca são expostas; o parceiro de
  demonstração `CINE-DEMO` (→ PARTNER-SIMULATOR) é criado na subida (`DemoPartnerLoader`).
- **Saída (plataforma → parceiro)**, via conector (`connectorType`, hoje `SIMULATOR`, header `X-Api-Key`):
  - `GET /partners/{id}/showtimes` e `/showtimes/{showtimeId}`: sessões, tipos de ingresso e mapa de assentos;
  - `POST /partners/{id}/reservations` (com `Idempotency-Key`), `.../{code}/confirm`, `.../{code}/release`: usados
    pelo ORDER.
- **Entrada (parceiro → plataforma)**, sempre pelo ROUTER com `client_credentials` + Access-Code de parceiro:
  - `GET /partners/me` (parceiro identificado pelo `X-Partner-Code` que o ROUTER injeta);
  - `POST /partners/events`: webhook assinado (HMAC-SHA256, `X-Timestamp` + `X-Signature`, janela anti-replay),
    deduplicado por `partnerId` + `eventId` e repassado ao ORDER pela rota interna (com retentativa por job);
  - `GET /partners/me/invoices[/{id}]` (spec 016): notas emitidas em nome do parceiro (lista mascarada, detalhe
    completo, via INVOICE).

## Dados e dependências
- Banco `cinegate_partner_integration`: `partners`, `partner_events`. API keys e segredos HMAC vêm da configuração
  (`partner.api-keys[CODIGO]`, `partner.webhook-secrets[CODIGO]`).
- Chama: sistemas dos parceiros (externo), ORDER (`/internal/partner-events`) e INVOICE (`/internal/invoices`), via
  ROUTER. Chamado por: ORDER, app/operador e parceiros.
- Ids públicos (spec 025): `{id}` e `id` do parceiro são o `publicId` (UUID); o evento repassado ao ORDER leva o id público do parceiro.

## Jobs
`PartnerEventForwardJob`: reenvia ao ORDER os eventos ainda não entregues.

## Erros
Faixa `8000`–`8099` (ex.: `8008` sem credencial de parceiro, `8010`/`8011` assinatura/janela, `8012` nota não encontrada).

## Testes
65 testes (conector, assinatura, eventos, fluxo das rotas de parceiro e de notas).

## Pontos de atenção
- Só existe o conector `SIMULATOR`. A análise de negócio (L3/L6) prevê um conector `PLATFORM` (parceiro sem sistema
  próprio) e o pedido de cobrança ao parceiro (`requestCharge` + eventos de status da cobrança).
- Os segredos dos parceiros ficam em propriedades; o autocadastro do parceiro (L5) exigirá emissão e rotação de credenciais.
- O job não tem bloqueio entre réplicas (spec 018).
