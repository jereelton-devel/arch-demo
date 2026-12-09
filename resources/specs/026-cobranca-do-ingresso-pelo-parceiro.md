# 026 — Cobrança do ingresso pelo parceiro

- **Status:** concluída
- **Data:** 2026-12-06
- **Origem:** RF001 / RF005, IMPL009; decisão do usuário de 2026-12-06 (questão aberta 6 do ROADMAP; análises
  [`0001`](../business/analise-0001.md) L6 e [`0002`](../business/analise-0002.md) §3, passo 1)
- **Serviços afetados:** CINEGATE-ORDER, CINEGATE-PARTNER-INTEGRATION, CINEGATE-PARTNER-SIMULATOR; CINEGATE-PAYMENT e
  CINEGATE-INVOICE saem do fluxo padrão (código mantido, sem mudança)
- **Depende de:** 003, 016, 022, 025

## Contexto

Hoje a plataforma **cobra o ingresso**: o ORDER pede ao CINEGATE-PAYMENT (adquirente simulada da plataforma) o cartão
ou o PIX, e o CINEGATE-INVOICE emite a nota em nome do parceiro. A decisão do usuário (2026-12-06) é outra: a
plataforma **não cobra o ingresso**, nem em nome do parceiro. Ela **pede a cobrança ao parceiro** por integração e
**acompanha o status** (pago, recusado, expirado, estornado). Dinheiro, meio de pagamento, adquirente e nota fiscal do
ingresso são do parceiro. A plataforma cobra o parceiro depois (plano + taxa por ingresso + premium; specs 030/031).

Resultado esperado: o cliente paga no ambiente do parceiro (checkout ou PIX dele), a plataforma não recebe dinheiro nem
dado de cartão (fora do escopo PCI), e só há ingresso para pedido com pagamento informado pelo parceiro, que é também o
fato de venda que a medição da taxa vai usar.

## Decisões aprovadas (usuário, 2026-12-06)

| Nº | Decisão |
|---|---|
| D1 | **A nota fiscal do ingresso é emitida pelo parceiro** (quem recebe o dinheiro emite a nota). A plataforma guarda só o número/status informado por ele. O CPF na nota (spec 016) passa a ser informado pelo cliente **direto no checkout do parceiro**; a plataforma não envia mais o CPF. O CINEGATE-INVOICE fica para a nota da taxa da plataforma ao parceiro (spec 030). |
| D2 | **A cobrança vence junto com a reserva** (`expiresAt` do pedido, 10 min). O parceiro controla as duas. |
| D3 | **Pagamento aprovado depois de a reserva expirar ou de o pedido ser cancelado:** a plataforma pede o estorno ao parceiro e o pedido **não** vira `PAID`. O contrato com o parceiro prevê o estorno. |
| D4 | **Regra de LGPD** (`AGENTS.md`): o dado que o cliente digita no checkout do parceiro (titular do cartão, CPF do PIX ou da nota) não é dado que a plataforma envia; a regra "nenhum dado pessoal sai da plataforma" ganha essa ressalva, e o termo de uso ganha o aviso. |
| D5 | **Parceiro sem sistema de pagamento:** sem venda online paga até existir a opção de pagamento pela plataforma (BACKLOG). |
| D6 | O portão do bloco técnico continua como está (004 só depois do bloco 1). |

## Escopo

- Dentro:
  - `PartnerConnector` com pedido, consulta e estorno da cobrança; rotas no PARTNER-INTEGRATION;
  - simulador com cobrança (cartão por checkout simulado e PIX do parceiro), eventos `CHARGE_*` e controles de demonstração;
  - ORDER: `POST /orders/{id}/pay` pede a cobrança ao parceiro; o status vem pelos eventos e pela reconciliação;
    estorno pedido ao parceiro; o ORDER deixa de chamar o PAYMENT e o INVOICE;
  - dados de comprovação do pagamento no pedido (meio, transação do parceiro, data), base do comprovante simbólico
    (spec 028);
  - ajuste da regra de LGPD (D4), do termo de uso (nova versão, aviso sem bloqueio, como o 1.1), Bruno, matriz,
    READMEs e docs.
- Fora (BACKLOG ou outras specs):
  - opção de pagamento pela plataforma (modo `PLATFORM`; o CINEGATE-PAYMENT é a base);
  - nota da taxa da plataforma ao parceiro (030) e medição da taxa (030);
  - comprovante e ingresso em PDF/QR (028);
  - remover o CINEGATE-PAYMENT, o CINEGATE-INVOICE ou as rotas `/partners/me/invoices` (spec 016): ficam como estão,
    fora do fluxo padrão; a limpeza é decidida na 030;
  - boleto (formas de pagamento são do parceiro; o problema do boleto com a reserva de 10 min continua no BACKLOG).

## Requisitos

- [x] R1 — `PartnerConnector` ganha `requestCharge` (com `Idempotency-Key`), `charge` (consulta) e `refundCharge`
  (idempotente); `SimulatorConnector` implementa. Uma cobrança por reserva.
- [x] R2 — O pedido de cobrança leva só **código da reserva, valor, meio (`PIX`/`CREDIT_CARD`) e prazo**: nenhum dado
  pessoal nem id interno da plataforma. A resposta traz o id da cobrança no parceiro e os dados para o cliente pagar no
  ambiente do parceiro: `checkoutUrl` (cartão) ou `pixQrCode` (PIX), e `expiresAt` (= fim da reserva, D2).
- [x] R3 — ORDER: `POST /orders/{id}/pay` pede a cobrança e deixa o pedido `PAYMENT_PENDING` para os **dois** meios
  (o cartão deixa de ser síncrono); a resposta traz `charge`. Repetir o `pay` de um pedido `PAYMENT_PENDING` devolve a
  mesma cobrança (idempotente). `cardToken` sai do contrato (a plataforma não toca no cartão).
- [x] R4 — Eventos do parceiro (canal da spec 003: webhook via ROUTER, `client_credentials` + HMAC, deduplicação por
  `partnerId`+`eventId`): `CHARGE_PAID`, `CHARGE_REFUSED`, `CHARGE_EXPIRED`, `CHARGE_REFUNDED` e `INVOICE_ISSUED`.
- [x] R5 — `CHARGE_PAID` num pedido `PAYMENT_PENDING`: o parceiro já confirmou os assentos do lado dele (D7); o pedido
  vira `PAID`, guarda os dados de comprovação (meio, `transactionId` do parceiro, `paidAt`, valor), gera os ingressos e
  manda o e-mail (sem a linha da nota se ela ainda não chegou).
- [x] R6 — `CHARGE_REFUSED` / `CHARGE_EXPIRED`: `CANCELED` (`PAYMENT_REFUSED` / `EXPIRED`), reserva liberada (o
  parceiro já liberou; a liberação é tolerada) e e-mail como hoje.
- [x] R7 — `CHARGE_PAID` num pedido `CANCELED` (pagamento tardio, D3): o ORDER pede `refundCharge` e registra o caso
  (`lateChargeAt`), sem mudar o status; reenviado pela reconciliação até o `CHARGE_REFUNDED`.
- [x] R8 — Estorno (sessão cancelada, D3, assento perdido): o ORDER **pede** o estorno ao parceiro
  (`refundRequestedAt`) e marca `REFUNDED` só no `CHARGE_REFUNDED` (ou quando a consulta mostrar `REFUNDED`).
- [x] R9 — Reconciliação do ORDER: pedido `PAYMENT_PENDING` sem evento depois do prazo + tolerância consulta a
  cobrança no parceiro (`charge`) e aplica o status; estorno pendente é pedido de novo (idempotente).
- [x] R10 — `INVOICE_ISSUED` (ou o campo `invoiceNumber` no `CHARGE_PAID`) grava o número da nota do parceiro no pedido
  (D1); o ORDER não chama mais o CINEGATE-INVOICE nem a identidade fiscal do USERS. `documentOnInvoice` sai do
  `confirm` (o cliente informa o CPF no checkout do parceiro); o erro `5022` deixa de ser usado.
- [x] R11 — O ORDER não chama mais o CINEGATE-PAYMENT; o callback `/internal/orders/{id}/payment-events` é removido
  (o PAYMENT continua funcionando sozinho, sem avisar o ORDER).
- [x] R12 — Simulador: cobrança por reserva, checkout e PIX simulados, expiração da cobrança com a reserva, confirmação
  dos assentos ao pagar, estorno, eventos `CHARGE_*`/`INVOICE_ISSUED` assinados; controles de demonstração para pagar,
  recusar, atrasar o evento e emitir a nota.
- [x] R13 — `AGENTS.md` (regra de LGPD, D4), termo de uso (nova versão com o aviso), READMEs, baseline, matriz de casos de
  uso, `ESTADO-ATUAL.md` e `ATUALIZACOES-PENDENTES.md` (ORDER deixa de chamar PAYMENT/INVOICE).

## Contratos

### PARTNER-INTEGRATION (chamado pelo ORDER via ROUTER, mesma rota Zuul `/partners`)

| Método e path (sob `/huntercodexs/api/v1/cinegate`) | Corpo / resposta |
|---|---|
| `POST /partners/{partnerId}/reservations/{code}/charge` + `Idempotency-Key` | req `{"amount": 50.00, "method": "PIX", "expiresAt": "..."}` → 201 `Charge` |
| `GET /partners/{partnerId}/reservations/{code}/charge` | 200 `Charge` (consulta da reconciliação) |
| `POST /partners/{partnerId}/reservations/{code}/charge/refund` | 200 `Charge` (idempotente: já estornada → mesma resposta) |

`Charge` = `{"chargeId", "reservationCode", "method", "amount", "status": "PENDING|PAID|REFUSED|EXPIRED|REFUNDED",
"checkoutUrl", "pixQrCode", "expiresAt", "transactionId", "paidAt", "refundedAt", "invoiceNumber"}`.
Erros novos (faixa 8000–8099): `8014` cobrança não encontrada, `8015` reserva não pode ser cobrada (não `HELD` ou
vencida), `8016` cobrança não pode ser estornada (não paga). Falha do parceiro: o `8xxx` de comunicação que já existe.

### ORDER

- `POST /orders/{id}/pay`: req `{"method": "PIX|CREDIT_CARD"}` → 200, `status: PAYMENT_PENDING`, novo objeto
  `charge` `{"method", "checkoutUrl", "pixQrCode", "expiresAt"}`. O objeto `pix` atual é substituído por `charge`.
- `GET /orders/{id}` (pedido pago): `payment` `{"method", "transactionId", "paidAt", "amount"}`, `invoiceNumber` (pode
  chegar depois), `paymentId` sai.
- `POST /orders/{id}/confirm`: sem `documentOnInvoice`.
- `/internal/partner-events`: aceita os tipos novos; `data` do `CHARGE_*` = `{"reservationCode", "chargeId", "status",
  "method", "amount", "transactionId", "paidAt", "invoiceNumber"}`; `INVOICE_ISSUED` = `{"reservationCode",
  "invoiceNumber"}`.
- Removido: `POST /internal/orders/{id}/payment-events`.
- Erros: `5023` cobrança recusada pelo parceiro ao pedir (`8015`), se for preciso distinguir de `5013`; os demais
  continuam.

### PARTNER-SIMULATOR (externo, `X-Api-Key`)

- `POST /reservations/{code}/charge`, `GET /reservations/{code}/charge`, `POST /reservations/{code}/charge/refund`.
- Checkout simulado (o "ambiente do parceiro" onde o cliente paga): `POST /partner-simulator/api/demo/charges/{chargeId}/pay`
  `{"outcome": "APPROVED|REFUSED"}`. O `checkoutUrl`/`pixQrCode` devolvidos apontam para ele.
- Controles: `.../demo/charges/{chargeId}/invoice` (emite a nota e manda `INVOICE_ISSUED`); falhas injetáveis nas
  operações novas (`CHARGE`, `CHARGE_REFUND`), como as da spec 022.
- Erros novos na faixa 9000–9099.

### Banco (ORDER, `database.sql`)

- `orders`: `chargeId varchar(64)`, `chargeMethod varchar(16)`, `checkoutUrl varchar(512)`, `chargeExpiresAt datetime`,
  `transactionId varchar(64)`, `paidAt datetime`, `lateChargeAt datetime`; `paymentId`, `pixQrCode`, `pixExpiresAt` e
  `documentOnInvoice` deixam de ser usados (removidos do DDL; bancos locais recriados com `down -v`, sujeito a
  autorização).
- Simulador: tabela `charges` (reserva, status, meio, valor, prazo, transação, nota).

### Máquina de estados do pedido

```
RESERVED --confirm--> CONFIRMED --pay (cobrança pedida)--> PAYMENT_PENDING --CHARGE_PAID--> PAID --estorno--> REFUNDED
RESERVED | CONFIRMED | PAYMENT_PENDING --> CANCELED (cliente antes de pagar, CHARGE_REFUSED, CHARGE_EXPIRED, expiração)
```

`CONFIRMED → PAID` direto deixa de existir (não há mais cartão síncrono).

## Plano

1. **PARTNER-SIMULATOR:** entidade `charges`, rotas de cobrança, checkout simulado, expiração com a reserva, confirmação
   dos assentos ao pagar, estorno, eventos `CHARGE_*`/`INVOICE_ISSUED`, controles; testes de fluxo.
2. **PARTNER-INTEGRATION:** `Charge` no domínio, métodos do `PartnerConnector`, `SimulatorConnector`, rotas e erros
   novos, repasse dos eventos novos; testes.
3. **ORDER, cobrança:** `PartnerIntegrationClient` com as chamadas novas, `pay` pedindo a cobrança, entidade e DDL,
   resposta com `charge`/`payment`; testes.
4. **ORDER, eventos e reconciliação:** `CHARGE_*` e `INVOICE_ISSUED` no `OrderEventService`, pagamento tardio (D3),
   estorno pedido ao parceiro, reconciliação pela consulta; remoção das chamadas ao PAYMENT/INVOICE/identidade fiscal e
   do callback de pagamento; testes.
5. **Contrato do cliente:** `documentOnInvoice` fora do `confirm`, termo de uso nova versão (aviso), regra de LGPD no
   `AGENTS.md`.
6. **Bruno:** pastas 09 (compra), 10 (pagamento recusado), 13 (PIX → cobrança PIX do parceiro), 14 (eventos), 17 (CPF na
   nota → nota do parceiro), 18–20 (jornadas, falhas e tempo com a cobrança, pagamento tardio); Postman regenerada.
7. **Docs:** READMEs, baseline, `ESTADO-ATUAL.md`, matriz, `ATUALIZACOES-PENDENTES.md`, ROADMAP (RF001/RF005, questão 6).

## Critérios de aceite

- [x] Unitários: transições do pedido, `Charge` e value objects, pagamento tardio, estorno pedido/confirmado.
- [x] Fluxo (MockMvc): `pay` com cada meio, `pay` repetido, cobrança recusada pelo parceiro ao pedir, cada evento
  `CHARGE_*`/`INVOICE_ISSUED`, evento duplicado, pagamento tardio, reconciliação por consulta, estorno de sessão
  cancelada; rotas novas do PARTNER-INTEGRATION e do simulador com os erros.
- [x] Nenhuma chamada do ORDER ao PAYMENT, ao INVOICE ou à identidade fiscal do USERS (verificado nos testes).
- [x] Nenhum dado pessoal no pedido de cobrança (verificado no teste do conector).
- [x] `./mvnw clean package` verde.
- [x] Bruno completa sem falhas, após `down -v` e de novo sem `down -v`; Postman regenerada.

## Riscos e decisões

| Data | Decisão / risco | Motivo |
|---|---|---|
| 2026-12-06 | D1–D6 aprovadas pelo usuário (tabela acima) | Fecham os pontos em aberto da L6 (análise 0001) |
| 2026-12-06 | **D7 (aprovada com a spec):** o parceiro confirma os assentos **do lado dele** ao aprovar o pagamento; o ORDER não chama mais `confirm` | Quem cobra e quem segura os assentos é o mesmo sistema: a confirmação fica atômica, e some o caso "pago mas o assento se perdeu na confirmação" (`RESERVATION_LOST` só sobra se o parceiro informar) |
| 2026-12-06 | **D8 (aprovada com a spec):** uma cobrança por reserva, e o `pay` repetido devolve a mesma cobrança | Simplicidade; trocar o meio depois de pedir a cobrança fica no BACKLOG |
| 2026-12-06 | **D9 (aprovada com a spec):** PAYMENT e INVOICE ficam como estão, fora do fluxo, com as pastas Bruno próprias, se houver | São a base do modo `PLATFORM` e da nota da taxa (030); remover agora seria desfeito depois |
| 2026-12-06 | Risco: spec grande (reescreve o pagamento do ORDER e várias pastas Bruno) | Mitigação: fases 1→4 independentes e verdes; estados do pedido mantidos |
| 2026-12-06 | Risco: o e-mail de ingressos sai antes da nota do parceiro | A nota chega depois (`INVOICE_ISSUED`) e aparece no pedido; o comprovante (028) mostra a nota quando houver |
| 2026-12-06 | **Bug encontrado na implementação:** um `CHARGE_PAID` tardio (pago depois do prazo, assentos **não** vendidos pelo parceiro) que chegasse com o pedido ainda `PAYMENT_PENDING` (antes de o ORDER expirá-lo) virava `PAID` com ingressos sem assento | Corrigido: `OrderEntity.isPaidLate` compara o `paidAt` com o prazo da cobrança (ou da reserva); pago no prazo ou depois → o pedido expira (`EXPIRED`), a reserva é liberada (tolerado) e o estorno é pedido (R7). Teste `chargePaidAfterTheDeadlineExpiresTheOrderAndIsRefunded`, que falhava antes da correção |
| 2026-12-06 | **D10:** no simulador, o pagamento tardio (`late`) também vale para uma cobrança já `EXPIRED` (`EXPIRED → PAID`, só nesse caso; os assentos não são vendidos) | É o caso real do PIX pago depois do prazo (o dinheiro chega mesmo assim), e deixa o cenário Bruno determinístico (o job de expiração do parceiro, a cada 30 s, podia expirar a cobrança antes do pagamento tardio). Sem `late`, pagar uma cobrança expirada continua 9016 |
| 2026-12-06 | O ORDER valida também que o `CHARGE_PAID` traga `transactionId` (o PARTNER-INTEGRATION já validava) | Defesa em profundidade no dono do pedido (5017) |
| 2026-12-06 | Cenários Bruno 19/06 e 19/07 (que testavam o `confirm` do parceiro, removido pela D7) viraram "cobrança recusada pelo parceiro" e "timeout na cobrança" (o `pay` repetido devolve a cobrança criada durante o timeout, D8); cenário novo 20/06 "Late Payment Refunded" | Os casos antigos deixaram de existir; os novos cobrem as falhas equivalentes da cobrança |
| 2026-12-06 | O PAYMENT continua tentando avisar o ORDER (rota removida, 404) se for usado diretamente; o aviso tem no máximo 3 tentativas | D9: PAYMENT sem mudança; fora do fluxo padrão, o caso só acontece por chamada direta |

## Registro de execução

| Data | O que foi feito | Verificação |
|---|---|---|
| 2026-12-09 | Texto do passo de pagamento no app (`paymentHint`) reescrito para o cliente, a pedido do usuário (o anterior, "no ambiente do cinema parceiro, que vende e cobra o ingresso", era técnico): "Você paga direto ao cinema, com toda a segurança. Assim que o pagamento for aprovado, seus ingressos chegam por e-mail." O termo de uso não muda (texto jurídico versionado) | `flutter analyze` sem avisos, `flutter test` 74; container `cinegate-app` reconstruído com o texto novo |
| 2026-12-06 | Spec escrita (rascunho) | — |
| 2026-12-06 | Aprovada com D7–D9; `down -v` autorizado para a verificação | — |
| 2026-12-06 | Passo 1 — PARTNER-SIMULATOR: `charges` (uma por reserva), rotas `POST/GET .../charge` e `POST .../charge/refund`, checkout e PIX simulados, expiração com a reserva (`CHARGE_EXPIRED` no lugar do `RESERVATION_EXPIRED` quando há cobrança pendente), venda dos assentos ao pagar, estorno, nota (`NFP-...`), eventos `CHARGE_*`/`INVOICE_ISSUED`, controles `/demo/charges/{id}/pay` e `/invoice`, falhas `CHARGE`, `CHARGE_STATUS`, `CHARGE_REFUND`; erros 9013–9018 | `ChargeServiceTest`, `ChargeFlowTest`; 116 testes verdes |
| 2026-12-06 | Passo 2 — PARTNER-INTEGRATION: `Charge`/`ChargeRequest` no domínio, `PartnerConnector.requestCharge/charge/refundCharge`, rotas `/partners/{partnerId}/reservations/{code}/charge[/refund]`, erros 8014–8016, eventos novos validados e repassados com o bloco `charge` (colunas novas em `partner_events`) | `SimulatorConnectorTest` (só código da reserva, valor, meio e prazo no pedido), `PartnerEventFlowTest`, `PartnerEventForwarderTest` verdes |
| 2026-12-06 | Passos 3 e 4 — ORDER: `pay` pede a cobrança (`PAYMENT_PENDING` + `charge`; repetido devolve a mesma), `CHARGE_*`/`INVOICE_ISSUED` em `OrderEventService.applyCharge`, pagamento tardio (`lateChargeAt` + `refundCharge`), estorno pedido ao parceiro, reconciliação pela consulta da cobrança; removidos `PaymentClient`, `InvoiceClient`, identidade fiscal, callback `payment-events` e os erros 5011/5012/5018/5022; novos 5023/5024; DDL (`chargeId`, `chargeMethod`, `checkoutUrl`, `pixQrCode`, `chargeExpiresAt`, `transactionId`, `paidAt`, `lateChargeAt`) | Testes reescritos (`OrderEventServiceTest`, `OrderReconciliationJobTest`, `OrderServiceTest`, `OrderEntityTest`, `OrderFlowTest` com o fluxo `pay` → evento → `PAID`, `InternalOrderFlowTest`, `PartnerIntegrationClientTest`, `DomainValuesTest`); 115 testes verdes |
| 2026-12-06 | Passo 5 — `documentOnInvoice` ignorado no `confirm`; termo de uso 1.2 (`terms-1.2.md`: pagamento no ambiente do parceiro, nota do parceiro, pagamento fora do prazo), `users.terms.version=1.2` (contas em versões antigas só recebem o aviso); ressalva da regra de LGPD no `AGENTS.md` (D4) | Testes do USERS verdes |
| 2026-12-06 | Passo 6 — Bruno: pastas 09, 10, 13, 14, 16, 17, 18 (02 e 03), 19 (06, 07, 10) e 20 (04 e cenário novo 06) com a cobrança + controle de pagamento do simulador; pasta 17 verifica que a cobrança no parceiro não tem nome, e-mail nem CPF; removidas as consultas a `/payments` e `/invoices` do fluxo; Postman regenerada (276 requests) | `./mvnw clean package` verde (13 módulos). `down -v` + `start-all.sh` + collection completa: **276 requests, 580 asserts, 0 falhas**; de novo sem `down -v`: **276/580/0**. Logs: nenhuma chamada do ORDER ao PAYMENT/INVOICE; só os erros das falhas injetadas pelos cenários |
| 2026-12-06 | Passo 7 — READMEs (ORDER, PARTNER-INTEGRATION, SIMULATOR, PAYMENT, INVOICE, USERS), baseline, `ESTADO-ATUAL.md`, `ROADMAP.md`, matriz e `ATUALIZACOES-PENDENTES.md` | — |
