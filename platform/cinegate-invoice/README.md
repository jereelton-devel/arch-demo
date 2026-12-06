# CINEGATE-INVOICE

> Notas fiscais dos pedidos, emitidas em nome do parceiro, com emissor simulado.

## Objetivo
Emitir a nota do pedido pago atrás de uma interface trocável (`InvoiceIssuer` / `SimulatedInvoiceIssuer`) e guardar
o comprador com proteção de dados (spec 016).

## Funcionalidades
- `POST /invoices` (chamado pelo ORDER): emite a nota (número `SIM-ano-xxxx` + código de verificação); com comprador
  opcional `{name, document}` quando o cliente pediu "CPF na nota". Nota repetida do mesmo pedido → `409 7002`.
- `GET /invoices[?orderId=]`, `GET /invoices/{id}`: respostas com CPF mascarado.
- Interno (spec 016): `GET /internal/invoices?partnerId=[&orderId=]` (lista mascarada) e
  `GET /internal/invoices/{id}/full?partnerId=` (CPF completo, só do parceiro emissor, com registro de acesso);
  usados pelo PARTNER-INTEGRATION em `/partners/me/invoices`.
- CPF do comprador cifrado em repouso (AES-256-GCM, `v1:` + base64; chave `INVOICE_DATA_KEY`).

## Dados e dependências
- Banco `cinegate_invoice`: `invoices`, `personal_data_access_log` (sem o CPF).
- Não chama outros serviços. Chamado por: ORDER e PARTNER-INTEGRATION.
- Ids públicos (spec 025): `{id}` e `id` são o `publicId` (UUID) da nota; `orderId`/`partnerId` (e `requesterPartnerId` do log de acesso) são ids públicos; a descrição padrão cita o id público do pedido.

## Erros
Faixa `7000`–`7099` (ex.: `7001` nota de outro parceiro, `7002` nota repetida).

## Testes
40 testes (cifra, máscara, domínio, fluxo e rotas internas).

## Pontos de atenção
- Não há cancelamento de nota no estorno (spec 018).
- Com a decisão de 2026-12-06 (o parceiro cobra o ingresso), fica em aberto se a nota do ingresso continua emitida
  pela plataforma ou passa ao parceiro (análise de negócio, L6). A nota da **fatura da plataforma ao parceiro**
  (faturamento, L7) é outro documento, ainda inexistente.
- A chave de cifra tem default de demonstração; gestão e rotação ficam na spec 013.
- A descrição padrão da nota está fixa em pt-BR (item "Idioma do cliente").
