# 033 — Venda com a sessão em andamento e cancelamento pelo cliente

- **Status:** concluída (aprovada em 2026-12-06 com D1–D6; implementada e verificada em 2026-12-06)
- **Data:** 2026-12-06
- **Origem:** RF001 (compra online) / IMPL009; regras de negócio do usuário de 2026-12-06 (venda até 40 min antes do
  fim da sessão com aceite e sala ≥ 60% livre; cancelamento em até 15 min após o pagamento, com justificativa); lacuna
  achada na revisão da 018 (nenhum serviço conferia o horário da sessão)
- **Serviços afetados:** CINEGATE-ORDER, CINEGATE-PARTNER-INTEGRATION, CINEGATE-PARTNER-SIMULATOR, CINEGATE-USERS
  (termo 1.3)
- **Depende de:** 026 e 018 (concluídas)

## Contexto

Hoje nem o ORDER nem o simulador olham o horário da sessão: dá para reservar e pagar uma sessão que já começou ou
terminou, desde que ela apareça no parceiro. E o cliente não consegue desistir de uma compra paga: o `cancel` só vale
para `RESERVED`/`CONFIRMED`, e o único estorno de pedido pago é o da sessão cancelada pelo parceiro.

Regras decididas pelo usuário (2026-12-06):

1. **Venda até 40 min antes do fim da sessão.** A reserva dura 10 min, então o pagamento termina no máximo 30 min
   antes do fim.
2. **Venda com o filme já começado** (reserva a partir do início da sessão) só com:
   - o cliente ciente e de acordo (aceite explícito);
   - lugares livres; e
   - a sala com pelo menos **60% dos assentos livres** no momento da reserva (opção (a): a regra dos 60% vale só para
     a venda depois do início; antes do início a venda segue normal).
3. **Cancelamento pelo cliente** de uma compra paga em até **15 min** depois da confirmação do pagamento, com
   justificativa. O estorno é pedido ao parceiro.

## Escopo

- Dentro:
  - Horário de fim da sessão informado pelo parceiro (`endsAt`).
  - Janela de venda, aceite da entrada com o filme começado e regra dos 60% no ORDER.
  - Prazo da cobrança limitado a 30 min antes do fim da sessão.
  - Cancelamento do pedido `PAID` pelo cliente com motivo, janela de 15 min, estorno e nota cancelada pelo parceiro
    (fluxo das specs 026 e 018).
  - Termo de uso 1.3 (venda com a sessão em andamento e cancelamento em 15 min).
- Fora (BACKLOG):
  - Validar a janela de venda também no simulador/parceiro (a regra é da plataforma; o parceiro real pode ter a dele).
  - Reembolso parcial, taxa de cancelamento, crédito em vez de estorno.
  - Cancelamento depois de 15 min por exceção (atendimento/operador).
  - Ingresso cancelado no check-in (spec 028: o ingresso de um pedido `REFUNDED` não entra).

## Requisitos

- [x] R1 — **Fim da sessão.** O simulador guarda a duração da sessão (`durationMinutes`, padrão 120; controle de
  demonstração `POST /demo/showtimes` aceita `startsAt` e `durationMinutes`) e informa `endsAt` na sessão. O
  PARTNER-INTEGRATION repassa `endsAt` (domínio `Showtime`, DTOs, conector). Parceiro que não informa `endsAt` → a
  plataforma só vende até o início da sessão (sem venda com o filme começado).
- [x] R2 — **Janela de venda** (ORDER, no `POST /orders`, antes de reservar no parceiro): `now >= endsAt − 40 min`
  (ou `now >= startsAt` sem `endsAt`) → 409 `5025` "sales closed for this showtime". Limite configurável
  (`order.sales.close-before-end-minutes=40`).
- [x] R3 — **Venda com o filme começado** (`now >= startsAt`, ainda dentro da janela):
  - o `POST /orders` exige `lateEntryAccepted: true` → sem ele, 409 `5026` "the showtime has already started:
    accept the late entry"; o pedido grava `lateEntryAcceptedAt`;
  - a sala precisa ter pelo menos `order.late-sale.min-free-ratio` (0.60) dos assentos livres: livres = `AVAILABLE`
    na consulta da sessão; total = todos os assentos da sessão (vendidos, reservados e bloqueados contam como
    ocupados). Abaixo do limite → 409 `5027` "late sale not allowed: room too full" (antes de reservar).
  - Reserva feita antes do início e paga depois dele: o `pay` com a sessão já começada exige o aceite
    (`lateEntryAccepted: true` no corpo do `pay`, senão 409 `5026`); a regra dos 60% não é refeita (os assentos já
    estão reservados).
- [x] R4 — **Prazo da cobrança.** O `pay` pede ao parceiro o prazo = o menor entre o fim da reserva e `endsAt − 30 min`
  (`order.sales.pay-before-end-minutes=30`). Pagamento depois disso é tardio e estornado (spec 026, sem mudança).
- [x] R5 — **Cancelamento pelo cliente de um pedido pago.** `POST /orders/{id}/cancel` com corpo
  `{reason, comment}`:
  - `reason` obrigatório para pedido `PAID`, de uma lista: `CHANGE_OF_PLANS`, `WRONG_SHOWTIME`, `WRONG_SEATS`,
    `LATE_FOR_THE_SHOWTIME`, `OTHER`; `comment` opcional (até 300 caracteres; obrigatório com `OTHER`). Sem motivo
    válido → 400 `5000`.
  - Só dentro de `order.customer-cancel-window-minutes` (15) contados de `paidConfirmedAt` (momento em que o pedido
    virou `PAID` na plataforma, coluna nova). Fora da janela → 409 `5028` "cancellation window is over".
  - Vale também com o filme já começado (decisão 1 abaixo).
  - Efeito: `PAID → REFUNDED` com `cancelReason = CUSTOMER`, `customerCancelReason` + `customerCancelComment`
    gravados, estorno pedido ao parceiro (`refundCharge`; falha ou recusa → estorno pendente reenviado pela
    reconciliação, como na sessão cancelada), nota cancelada pelo parceiro (`INVOICE_CANCELED`, spec 018) e e-mail de
    cancelamento ao cliente (pt-BR, como os demais até a spec 027).
  - O motivo e o comentário **não** vão ao parceiro (ele recebe só o pedido de estorno).
  - `RESERVED`/`CONFIRMED` continuam cancelando sem corpo (comportamento atual); `PAYMENT_PENDING` continua não
    cancelável.
- [x] R6 — **Termo de uso 1.3** (USERS, `terms-1.3.md`, pt-BR): venda com a sessão em andamento (aceite, entrada
  atrasada por conta do cliente) e cancelamento em até 15 min após o pagamento, com motivo, e estorno pelo parceiro.

## Contratos

- **ORDER** (`/huntercodexs/api/v1/cinegate/orders`, rotas existentes):
  - `POST /orders`: campo novo opcional `lateEntryAccepted` (boolean).
  - `POST /orders/{id}/pay`: campo novo opcional `lateEntryAccepted`.
  - `POST /orders/{id}/cancel`: corpo opcional `{reason, comment}` (obrigatório para `PAID`).
  - Resposta do pedido: `endsAt`, `lateEntryAcceptedAt`, `paidConfirmedAt`, `customerCancelReason`,
    `customerCancelComment`.
  - Erros novos: `5025` vendas encerradas para a sessão, `5026` aceite da entrada atrasada exigido, `5027` sala cheia
    demais para a venda com o filme começado, `5028` janela de cancelamento encerrada.
- **PARTNER-INTEGRATION:** `endsAt` nas respostas de sessão (`/partners/{id}/showtimes[/{id}]`) e no contrato com o
  conector.
- **Simulador:** `endsAt` nas sessões; `POST /demo/showtimes` aceita `startsAt` e `durationMinutes`.
- **Sem rota Zuul nova.**
- **Banco** (`ddl-auto=update`, sem `down -v` obrigatório):
  - `cinegate_order.orders`: `endsAt datetime null`, `lateEntryAcceptedAt datetime null`,
    `paidConfirmedAt datetime null`, `customerCancelReason varchar(30) null`, `customerCancelComment varchar(300)
    null`.
  - `cinegate_partner_simulator.showtimes`: `durationMinutes int not null default 120`.
- **Propriedades (ORDER):** `order.sales.close-before-end-minutes=40`, `order.sales.pay-before-end-minutes=30`,
  `order.late-sale.min-free-ratio=0.60`, `order.customer-cancel-window-minutes=15` (com variáveis de ambiente).
- **USERS:** `users.terms.version=1.3`.

## Plano

1. Simulador: duração, `endsAt`, controle de demonstração; testes.
2. PARTNER-INTEGRATION: `endsAt` no domínio, DTOs e conector; testes.
3. ORDER: `endsAt` no `Showtime`/pedido, janela de venda (R2), aceite e 60% (R3), prazo da cobrança (R4); testes de
   unidade e de fluxo.
4. ORDER: cancelamento do pedido pago (R5), `paidConfirmedAt`, motivos, e-mail; testes.
5. USERS: termo 1.3 (R6).
6. Bruno: cenário novo em `18 Journeys` (venda com o filme começado: sem aceite → `5026`; com aceite → reserva;
   sala cheia → `5027`; sessão perto do fim → `5025`) e cenário de cancelamento (pedido pago cancelado com motivo →
   `REFUNDED`, estorno e nota cancelada; sem motivo → `5000`); termo 1.3 nas pastas 16/17; Postman regenerada.
7. Verificação (`./mvnw clean package`, collection sem e com `down -v`) e docs (READMEs, `ESTADO-ATUAL.md`, ROADMAP,
   matriz, baseline, `ATUALIZACOES-PENDENTES.md`, `AGENTS.md` no item "Compra em tempo real").

## Critérios de aceite

- [x] Testes unitários das regras (janela, aceite, 60%, prazo da cobrança, janela de cancelamento, motivos).
- [x] Testes de fluxo cobrindo `5025`–`5028`, o aceite no `pay`, o cancelamento pago → `REFUNDED` e o estorno
  pendente quando o parceiro falha.
- [x] Teste que falha no código anterior: reserva de sessão já encerrada aceita (lacuna atual).
- [x] `./mvnw clean package` verde.
- [x] Collection Bruno completa sem falhas, sem e com `down -v`; Postman regenerada.

## Riscos e decisões

| Data | Decisão / risco | Motivo |
|---|---|---|
| 2026-12-06 | Venda até 40 min antes do fim (reserva de 10 min → pagamento até 30 min antes); 60% só para a venda depois do início (opção (a)); 60% sobre todos os assentos, vendidos/reservados/bloqueados contam como ocupados, limite configurável | Decisões do usuário (2026-12-06) |
| 2026-12-06 | **D1 — Cancelamento em 15 min vale mesmo com o filme começado** (aprovada) | Proposta feita ao usuário e não contestada; regra simples e previsível para o cliente |
| 2026-12-06 | **D2 — Motivo por lista + comentário opcional (obrigatório em `OTHER`)** (aprovada) | Texto livre obrigatório tende a receber dado pessoal; a lista também serve aos relatórios (011) |
| 2026-12-06 | **D3 — Estorno recusado ou parceiro fora do ar: pedido `REFUNDED` com estorno pendente, reenviado pela reconciliação** (aprovada) | Mesmo tratamento da sessão cancelada (spec 003/026); o cliente exerceu o direito dentro da janela |
| 2026-12-06 | **D4 — Janela contada da confirmação na plataforma (`paidConfirmedAt`)** (aprovada) | O `paidAt` do parceiro pode ser anterior (evento atrasado); contar da confirmação garante ao cliente os 15 min inteiros depois de ver a compra paga |
| 2026-12-06 | **D5 — Aceite também no `pay`** quando a reserva foi antes do início e o pagamento depois (aprovada) | Sem isso, quem reserva 5 min antes do início pagaria com o filme começado sem ter aceitado |
| 2026-12-06 | **D6 — Parceiro sem `endsAt`: venda só até o início** (aprovada) | Sem o fim da sessão não há como aplicar os 40 min; o caminho conservador evita vender sessão encerrada |
| 2026-12-06 | Contagem dos 60%: o ORDER conta os assentos `AVAILABLE` na consulta da sessão sobre todos os assentos dela; sala sem assentos informados = não livre o bastante (`5027`) | Conservador: sem a sala não há como garantir os 60% |
| 2026-12-06 | O aceite fica gravado uma vez (`lateEntryAcceptedAt`): reserva com aceite não pede de novo no `pay` | Evita perguntar duas vezes ao cliente |
| 2026-12-06 | `pay` sem janela de pagamento (`now >= endsAt − 30 min`) → `5025`, antes de pedir a cobrança | Com a reserva de 10 min não acontece no fluxo normal; protege reserva de parceiro com prazo maior |
| 2026-12-06 | Pedidos pagos antes da 033 contam a janela do `paidAt` do parceiro (`paidConfirmedAt` nulo) | Compatibilidade sem migração |
| 2026-12-06 | Observado na verificação: a 1ª rodada da collection falhou uma vez em `20/04 Pay After Expiration` com `409 5020` (o `pay` e o evento `RESERVATION_EXPIRED` do parceiro cancelaram o mesmo pedido ao mesmo tempo; `@Version`). Corrida anterior à 033 (o `pay` não mudou nesse caminho); as rodadas seguintes passaram. Registrado no BACKLOG | Fora do escopo; o cliente que repete recebe `5010` |
| 2026-12-06 | Risco: cliente cancela e o parceiro já validou a entrada | Sem check-in hoje (spec 028); quando existir, ingresso usado não pode ser cancelado (anotar na 028) |

## Registro de execução

| Data | O que foi feito | Verificação |
|---|---|---|
| 2026-12-06 | Rascunho escrito a partir das regras do usuário | — |
| 2026-12-06 | Aprovada com D1–D6. Simulador: `durationMinutes` (padrão 120), `endsAt` na sessão, `POST /demo/showtimes` com `durationMinutes` | `ShowtimeServiceTest`, `DemoFlowTest`; 118 testes |
| 2026-12-06 | PARTNER-INTEGRATION: `endsAt` no domínio `Showtime` (deve ser depois do início; senão falha do parceiro `8007`), DTOs e conector | `SimulatorConnectorTest` (+1); 83 testes |
| 2026-12-06 | ORDER: `SalesRules` (janela `5025`, aceite `5026`, 60% `5027`, prazo da cobrança, janela de cancelamento `5028`), `Showtime` com `endsAt` e contagem de assentos, pedido com `endsAt`, `lateEntryAcceptedAt`, `paidConfirmedAt`, `customerCancelReason`, `customerCancelComment`; `POST /orders/{id}/cancel` com `{reason, comment}` para `PAID` → `REFUNDED` + estorno + e-mail; propriedades `order.sales.*`, `order.late-sale.min-free-ratio`, `order.customer-cancel-window-minutes`; DDL | `SalesRulesTest` (5), `OrderEntityTest` (+3), `OrderFlowTest` (+8, entre eles `showtimeAboutToEndOrOverIsNotSold`, que falha no código anterior); 152 testes |
| 2026-12-06 | USERS: termo 1.3 (`terms-1.3.md`, itens 12 e 13), `users.terms.version=1.3` | `TermsFlowTest` (+1) |
| 2026-12-06 | Bruno: cenário `18 Journeys/08 Late Sale And Customer Cancel` (16 requisições: sem aceite `5026`, bilheteria vende 4 de 10, reserva com aceite, sala cheia `5027`, compra paga cancelada sem motivo `5000` e com motivo → `REFUNDED`, estorno e nota cancelada pelo parceiro, sessão perto do fim `5025`); termo 1.3 nas pastas 16/17 (`Terms 1.2` → `Terms 1.3`); Postman regenerada (292 requisições) | — |
| 2026-12-06 | Verificação | `./mvnw clean package`: BUILD SUCCESS, 715 testes. Collection completa: 1ª rodada 292/622 com 1 falha (corrida `5020` em 20/04, ver decisões), 2ª rodada sem `down -v` 292/622/0, 3ª após `down -v` 292/622/0. Banco: pedido `REFUNDED`/`CUSTOMER`/`LATE_FOR_THE_SHOWTIME` com `paidConfirmedAt`, `lateEntryAcceptedAt`, `endsAt`, estorno e nota cancelada; `showtimes.durationMinutes` criado. Logs: só as falhas injetadas da pasta 19 |
