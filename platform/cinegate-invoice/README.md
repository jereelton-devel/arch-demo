# CINEGATE-INVOICE

> Notas fiscais dos pedidos, emitidas em nome do parceiro, com emissor simulado.

## Objetivo
Emitir a nota do pedido pago atrás de uma interface trocável (`InvoiceIssuer` / `SimulatedInvoiceIssuer`) e guardar
o comprador com proteção de dados (spec 016).

## Funcionalidades
- `POST /invoices` (era chamado pelo ORDER até a spec 026): emite a nota (número `SIM-ano-xxxx` + código de verificação); com comprador
  opcional `{name, document}` quando o cliente pediu "CPF na nota". Nota repetida do mesmo pedido → `409 7002`.
- `GET /invoices[?orderId=]`, `GET /invoices/{id}`: respostas com CPF mascarado.
- Interno (spec 016): `GET /internal/invoices?partnerId=[&orderId=]` (lista mascarada) e
  `GET /internal/invoices/{id}/full?partnerId=` (CPF completo, só do parceiro emissor, com registro de acesso);
  usados pelo PARTNER-INTEGRATION em `/partners/me/invoices`.
- CPF do comprador cifrado em repouso (AES-256-GCM, `v1:` + base64; chave `INVOICE_DATA_KEY`).

## Dados e dependências
- Banco `cinegate_invoice`: `invoices`, `personal_data_access_log` (sem o CPF).
- Não chama outros serviços. Chamado por: PARTNER-INTEGRATION (`/partners/me/invoices`). O ORDER não o chama mais
  (spec 026).
- Ids públicos (spec 025): `{id}` e `id` são o `publicId` (UUID) da nota; `orderId`/`partnerId` (e `requesterPartnerId` do log de acesso) são ids públicos; a descrição padrão cita o id público do pedido.

## Erros
Faixa `7000`–`7099` (ex.: `7001` nota de outro parceiro, `7002` nota repetida).

## Testes
40 testes (cifra, máscara, domínio, fluxo e rotas internas).

## Pontos de atenção
- Não há cancelamento de nota no estorno. Desde a spec 026 a nota do ingresso é do parceiro, que a cancela no estorno
  (`INVOICE_CANCELED`, spec 018).
- **Fora do fluxo de compra desde a spec 026 (D1):** a nota do ingresso é emitida pelo parceiro, que vende e cobra;
  o pedido guarda só o número (`INVOICE_ISSUED`). Este serviço fica (D9) como base da nota da **fatura da plataforma
  ao parceiro** (faturamento, specs 030/031) e do modo `PLATFORM`. As notas já emitidas continuam consultáveis.
- A chave de cifra tem default de demonstração; gestão e rotação ficam na spec 013.
- A descrição padrão da nota está fixa em pt-BR (item "Idioma do cliente").
