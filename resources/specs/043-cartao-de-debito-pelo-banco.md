# 043 — Cartão de débito autorizado pelo banco do usuário

- **Status:** concluida (aprovada e concluída em 2026-12-09)
- **Data:** 2026-12-09
- **Origem:** RF001 (formas de pagamento) e RF005 (integração com terceiros); continuação da spec 042 (pedido do
  usuário, 2026-12-09: "em seguida fazemos a função de débito")
- **Serviços afetados:** BANK-SIMULATOR (emissor do cartão), CINEGATE-PARTNER-SIMULATOR (checkout do débito),
  CINEGATE-ORDER e CINEGATE-PARTNER-INTEGRATION (meio novo `DEBIT_CARD`), app CineGate (Flutter), Cine Demo e Banco
  Demo (Angular), collection Bruno
- **Depende de:** 026, 034, 042 (concluídas)

## Contexto

Hoje o cartão é só de crédito e o resultado vem dos **cartões de teste** do checkout do cinema (`4111…` aprovado,
`4000…0002` recusado): ninguém debita nada de ninguém. Com o banco do usuário (spec 042) dá para imitar a cadeia real
do **débito**:

```
app CineGate (escolhe "Débito") → plataforma pede a cobrança ao cinema → checkout do cinema (o usuário digita o cartão)
→ o cinema pede a AUTORIZAÇÃO ao banco emissor do cartão → o banco confere o cartão e o saldo e debita na hora
→ o cinema paga a cobrança e avisa a plataforma (CHARGE_PAID) → a plataforma avisa o usuário
```

No mundo real há adquirente e bandeira entre o cinema e o banco; aqui o cinema fala direto com o emissor (D2). Da
notificação do cinema em diante, nada muda na plataforma: só o meio `DEBIT_CARD` passa a existir.

## Escopo

- Dentro:
  - **Cartão virtual de débito no Banco Demo:** o usuário gera o cartão da conta (número, validade e CVV mostrados uma
    vez, como nos bancos digitais); pode gerar outro (o anterior é cancelado) ou bloquear.
  - **Autorização no BANK-SIMULATOR:** rota máquina a máquina para o cinema (lojista credenciado, assinatura HMAC):
    confere cartão, validade, CVV, bloqueio, saldo → debita e devolve o código de autorização; estorno da autorização.
  - **Checkout do cinema:** a cobrança `DEBIT_CARD` abre o mesmo `/checkout/<chargeId>` do Cine Demo, com o formulário
    do cartão rotulado "débito"; o simulador acha o emissor pelo BIN do cartão e pede a autorização.
  - **Estorno:** o estorno de uma cobrança de débito (cancelamento do pedido pago, pagamento tardio, sessão cancelada)
    devolve o valor na conta pelo banco.
  - **Plataforma:** `DEBIT_CARD` no ORDER e no PARTNER-INTEGRATION (validação, contrato, eventos) e a opção "Cartão de
    débito" no app CineGate.
  - Extrato do Banco Demo com as compras e estornos no débito; Bruno, casos de uso e documentação.
- Fora (BACKLOG):
  - **Crédito pelo banco** (limite, fatura, parcelamento): o mesmo caminho de autorização, numa spec própria. Os cartões
    de teste do crédito continuam como estão.
  - Adquirente e bandeira simulados (D2), 3-D Secure / autenticação no app do banco, tokenização e carteiras.
  - Débito no balcão (POS) do cinema.

## Requisitos

- [x] **R1 — Cartão virtual (BANK-SIMULATOR + Banco Demo).** Uma conta tem no máximo um cartão de débito ativo.
  Gerar (com a senha da conta) devolve `number`, `expiry` (MM/AA, 5 anos), `cvv` e `holderName` **uma única vez**; o
  banco guarda só o hash do número (HMAC-SHA256 com segredo do banco), os 4 últimos dígitos, a validade e o hash do CVV.
  Gerar de novo cancela o anterior. Bloquear/desbloquear com a senha. Número com BIN próprio do banco (`506799`) e
  dígito de Luhn válido.
- [x] **R2 — Lojistas credenciados.** O banco conhece os lojistas por configuração (`bank.card.merchants`: id, nome,
  segredo). Cada cinema do simulador é um lojista (`CINE-DEMO`, `CINE-CENTRO`); a chamada vem assinada como o aviso do
  PIX (`X-Merchant-Id`, `X-Timestamp`, `X-Signature` sobre o corpo bruto, janela de 5 min).
- [x] **R3 — Autorização.** `POST /bank-simulator/card/authorizations` com número, validade, CVV, valor, descrição e
  `merchantReference` (o `chargeId`, chave de idempotência por lojista). Aprovada → débito imediato, lançamento
  `CARD_DEBIT` no extrato (contraparte = nome do lojista), `201 {authorizationCode, status: APPROVED, amount}`.
  Recusada → `422` com o motivo (`14021` cartão inválido/desconhecido, `14022` cartão bloqueado ou cancelado, `14023`
  vencido, `14024` CVV errado, `14013` saldo insuficiente, `14002` conta bloqueada), sem débito. A mesma referência
  repetida devolve a mesma autorização sem debitar de novo.
- [x] **R4 — Estorno.** `POST /bank-simulator/card/authorizations/{authorizationCode}/refunds` (mesmo lojista,
  assinado) → crédito na conta, lançamento `CARD_REFUND`; repetir devolve o mesmo estorno (`200`); autorização de
  outro lojista ou inexistente → `404` (`14025`).
- [x] **R5 — Checkout do débito (PARTNER-SIMULATOR).** Cobrança `DEBIT_CARD`: `checkoutUrl` como a do crédito; rota
  `POST /checkout/charges/{chargeId}/debit-payments` (`{holder, number, expiry, cvv}`, validação local `9019`). O
  emissor é achado pelo BIN (`partner.card.issuers=506799=http://localhost:33020/bank-simulator`); BIN desconhecido →
  recusa "cartão não aceito para débito". Aprovado → paga a cobrança com o `authorizationCode` como `transactionId`
  (`CHARGE_PAID` de sempre, nota emitida). **Recusado → a cobrança continua pendente** e o checkout mostra o motivo
  (pode tentar outro cartão até o prazo), diferente do cartão de teste do crédito (D4). Banco fora do ar → `502`
  (`9026`), cobrança pendente. Os dados do cartão não são gravados nem logados (como hoje).
- [x] **R6 — Estorno no cinema.** `ChargeService.refund` de uma cobrança `DEBIT_CARD` paga pede o estorno ao banco
  antes de marcar `REFUNDED`; banco fora do ar → erro, e o ORDER reenvia pela reconciliação (comportamento atual do
  `refundRequestedAt`).
- [x] **R7 — Plataforma.** `DEBIT_CARD` aceito no `POST /orders/{id}/pay` (ORDER) e repassado pelo
  PARTNER-INTEGRATION; o pedido devolve `charge.checkoutUrl` como no crédito; eventos e reconciliação sem mudança. Sem
  dado de cartão na plataforma.
- [x] **R8 — App CineGate.** Terceira opção "Cartão de débito" na etapa de pagamento (abre o checkout do cinema, como
  o crédito), textos no ARB.
- [x] **R9 — Cine Demo.** O checkout mostra "Cartão de débito" para essas cobranças, sem os cartões de teste do crédito,
  com a dica "use o cartão virtual do seu banco (Banco Demo)"; mostra o motivo da recusa e deixa tentar de novo. O
  back-office mostra o meio `Débito`.
- [x] **R10 — Banco Demo.** Tela "Cartão": gerar (mostra os dados uma vez, com botão copiar), bloquear/desbloquear,
  cartão mascarado (`•••• 1234`, validade). Extrato com "Compra no débito" e "Estorno no débito".

## Contratos

### BANK-SIMULATOR

Do usuário (sessão Bearer, Banco Demo):

| Método e path | Corpo / resposta | Erros |
|---|---|---|
| `GET /bank-simulator/api/cards/me` | → `{last4, expiry, status: ACTIVE\|BLOCKED, holderName}` ou `404` sem cartão | `14026` sem cartão (404) |
| `POST /bank-simulator/api/cards/me` | `{password}` → `201 {number, expiry, cvv, holderName, last4, status}` (única vez) | `14014` senha errada |
| `POST /bank-simulator/api/cards/me/block` e `/unblock` | `{password}` → `200` cartão mascarado | `14014`, `14026` |

Do lojista (cinema), assinado, fora do prefixo do app (`/bank-simulator/card`):

| Método e path | Corpo / resposta | Erros |
|---|---|---|
| `POST /bank-simulator/card/authorizations` | `{merchantReference, number, expiry, cvv, holder, amount, description}` → `201 {authorizationCode, status: APPROVED, amount, authorizedAt}` | `422`: `14021`–`14024`, `14013`, `14002`; `401` `14027` assinatura ou lojista inválidos |
| `POST /bank-simulator/card/authorizations/{code}/refunds` | → `200 {authorizationCode, status: REFUNDED, refundedAt}` | `14025` (404), `14027` |

Extrato: `kind` ganha `CARD_DEBIT` e `CARD_REFUND`. Propriedades: `bank.card.bin=506799`,
`bank.card.number-secret`, `bank.card.merchants=CINE-DEMO:Cine Demo:<segredo>,CINE-CENTRO:Cine Demo Centro:<segredo>`.

Banco `bank_simulator`: `bank_cards` (`id`, `publicId`, `accountId` FK, `numberHash` único, `last4`, `expiry`,
`cvvHash`, `status ACTIVE|BLOCKED|CANCELED`, `createdAt`); `bank_card_authorizations` (`id`, `authorizationCode`
único, `cardId` FK, `entryId` FK, `merchantId`, `merchantReference`, `amount`, `status APPROVED|REFUNDED`,
`refundEntryId`, `createdAt`, `refundedAt`; único (`merchantId`, `merchantReference`)).

### PARTNER-SIMULATOR

- `ChargeMethod.DEBIT_CARD`; `POST /reservations/{code}/charge` aceita `method: DEBIT_CARD`.
- Novo `POST /partner-simulator/checkout/charges/{chargeId}/debit-payments` → `200` cobrança paga, ou `422` recusada
  com `{errorCode: 9027, message, reason}` (cobrança continua `PENDING`), `502` `9026` emissor indisponível; `9020` se a
  cobrança não for de débito.
- Propriedades: `partner.card.issuers`, `partner.card.merchant-id` por inquilino (`CINE-DEMO`, `CINE-CENTRO`) e o
  segredo do lojista (igual ao do banco).

### Plataforma

- ORDER e PARTNER-INTEGRATION: `ChargeMethod` com `DEBIT_CARD`; `OrderPaymentRequestDto.method` aceita
  `PIX | CREDIT_CARD | DEBIT_CARD`; `checkoutUrl` também para o débito. Sem rota, tabela ou Access-Code novos (coluna
  `method` já é texto).

## Plano

1. **Banco — cartão:** entidade, repositório, geração (Luhn, hash, CVV), bloqueio; rotas do usuário; testes de domínio
   e de fluxo.
2. **Banco — autorização e estorno:** lojistas e assinatura, autorização (validações, saldo, idempotência, lançamento),
   estorno; testes de fluxo (MockMvc) com o `Clock` fixo.
3. **Cinema:** `DEBIT_CARD`, cliente do emissor (BIN, assinatura, mapeamento das recusas), `debit-payments`, estorno
   pelo banco; testes com `MockRestServiceServer` e de fluxo.
4. **Plataforma:** `DEBIT_CARD` no ORDER e no PARTNER-INTEGRATION; testes de fluxo do `pay` e do repasse.
   `./mvnw clean package`.
5. **Frontends:** opção no app CineGate (ARB, teste de widget); checkout do débito no Cine Demo; tela "Cartão" e
   extrato no Banco Demo; testes e builds.
6. **Bruno:** pasta `28 Debit Card` (gerar cartão, autorizar pelo checkout, recusas, saldo insuficiente, idempotência,
   estorno pelo cancelamento do pedido, assinatura inválida); Postman.
7. **Navegador:** compra no app com débito → checkout do Cine Demo com o cartão virtual do Banco Demo → pedido pago →
   extrato do banco com a compra; cancelamento em 15 min → estorno no extrato. Capturas em `evidencias/043/`.
8. **Documentação:** casos de uso (UC-0004/UC-0021/UC-0023/UC-0027 e um caso novo do débito), READMEs, ESTADO-ATUAL,
   ROADMAP, BACKLOG (crédito pelo banco), diagramas pendentes.

## Critérios de aceite

- [x] Testes unitários: Luhn e BIN do cartão gerado, hash sem o número, validade, bloqueio, assinatura do lojista.
- [x] Testes de fluxo do banco: cada rota e cada `errorCode` 14021–14027; a mesma `merchantReference` não debita duas
  vezes; o estorno repetido não credita duas vezes.
- [x] Testes de fluxo do PARTNER-SIMULATOR: débito aprovado paga e publica o `CHARGE_PAID` com o código de
  autorização; recusado mantém a cobrança pendente; emissor fora do ar `9026`; estorno pede o crédito ao banco.
- [x] ORDER/PARTNER-INTEGRATION: `pay` com `DEBIT_CARD` devolve a `checkoutUrl`.
- [x] `./mvnw clean package` verde; app CineGate (`flutter analyze` + `flutter test`), Cine Demo e Banco Demo
  (`npm test` + `ng build`) sem avisos.
- [x] Collection Bruno completa sem falhas e Postman regenerada.
- [x] Jornada real no navegador com capturas (compra e estorno no débito).

## Riscos e decisões

| Data | Decisão / risco | Motivo |
|---|---|---|
| 2026-12-09 | **D1** Cartão **virtual**, gerado no Banco Demo e mostrado uma vez; o banco guarda só hash e 4 últimos dígitos | Como os bancos digitais; evita guardar o número em claro até num simulador, e o usuário tem o número para digitar no checkout |
| 2026-12-09 | **D2** O cinema fala direto com o banco emissor, achado pelo BIN; sem adquirente nem bandeira simulados | Mantém a cadeia compreensível (usuário → cinema → banco → cinema → plataforma) com um ator a menos; adquirente/bandeira podem vir com o crédito |
| 2026-12-09 | **D3** Lojista autenticado por segredo compartilhado e HMAC sobre o corpo, como o aviso do PIX (042) e os eventos da 003 | Mesmo esquema já usado e testado no projeto |
| 2026-12-09 | **D4** Débito recusado **não** encerra a cobrança: o usuário tenta de novo até o prazo | É o que um checkout real faz (saldo insuficiente, CVV errado); o cartão de teste "recusado" do crédito continua encerrando, para os cenários atuais (`CHARGE_REFUSED`) |
| 2026-12-09 | **D5** Os dados do cartão vão do navegador ao cinema e do cinema ao banco; nada passa pela plataforma | Ressalva da spec 026 (dado digitado pelo cliente direto no ambiente do parceiro); o termo de uso 1.2 já cobre |
| 2026-12-09 | Risco: o débito depende do banco no ar no momento do checkout | `9026` claro no checkout e cobrança mantida pendente; o estorno usa a reconciliação que já existe |
| 2026-12-09 | **D6** O banco carrega a conta do cartão pelo repositório e a fábrica do estorno usa só getters | Bug achado na verificação ao vivo (`open-in-view=false`, rotas de lojista fora de transação): `LazyInitializationException` na autorização e `accountId` nulo no estorno (campo lido direto de um proxy). Os testes de fluxo usam repositórios em memória, sem proxies, e não pegam esse caso; ficou registrado no README do BANK-SIMULATOR |
| 2026-12-09 | **D7** Recusa do débito no checkout com `reason` no corpo de erro (`ApiErrorDto.reason`, só quando há) e texto por motivo no Cine Demo | O usuário precisa saber por que o banco recusou para tentar de novo; o código `9027` sozinho não diz o motivo |

## Registro de execução

| Data | O que foi feito | Verificação |
|---|---|---|
| 2026-12-09 | Passos 1–2: BANK-SIMULATOR com cartão virtual (`CardNumbers`, `CardEntity`, `CardService`, rotas `/api/cards/me`), lojistas (`MerchantDirectory`), autorização e estorno (`CardAuthorizationService`, `Ledger.cardDebit`/`cardRefund`, `MerchantCardController` em `/bank-simulator/card`), erros 14021–14027, tabelas `bank_cards` e `bank_card_authorizations`, lançamentos `CARD_DEBIT`/`CARD_REFUND` | `CardNumbersTest` (3) e `CardFlowTest` (4): cartão mostrado uma vez e só hashes, novo cartão cancela o anterior, débito único por referência, estorno único, recusas sem débito, validade, bloqueio, assinatura/lojista/janela, dados inválidos. BANK-SIMULATOR 27 testes |
| 2026-12-09 | Passo 3: PARTNER-SIMULATOR com `DEBIT_CARD`, `CardIssuerClient` (BIN → banco, assinatura de lojista por inquilino, mapeamento das recusas), `debit-payments`, `ChargeService.settleDebit` e estorno no banco antes do `REFUNDED`, coluna `cardIssuer`, erros `9026`/`9027` com `reason`; débito aprovado com cobrança que não pode mais ser paga → estorno imediato no banco | `DebitCheckoutFlowTest` (4, `MockRestServiceServer`): aprovado paga com o código de autorização e publica `CHARGE_PAID`, estorno pede o crédito ao banco, recusa mantém `PENDING` com o motivo, BIN desconhecido, `9019`, banco fora `9026`, crédito em cobrança de débito `9020`, motivos 14021–14024/14002. PARTNER-SIMULATOR 187 testes |
| 2026-12-09 | Passo 4: `DEBIT_CARD` no ORDER e no PARTNER-INTEGRATION (enum, validação e documentação) | `OrderFlowTest.debitCardCheckoutInThePartner` e `SimulatorConnectorTest.debitCardChargeCarriesTheCheckoutUrl`. ORDER 170, PARTNER-INTEGRATION 111. `./mvnw clean package`: **BUILD SUCCESS, 1153 testes** |
| 2026-12-09 | Passo 5: app CineGate com a opção "Cartão de débito" e a etapa "Pague no débito" (ARB); Cine Demo com o checkout em modo débito, motivo da recusa e nova tentativa; Banco Demo com a tela "Cartão" e o extrato do débito | App: `flutter analyze` sem avisos, 75 testes. Cine Demo: 43 testes, `ng build` sem avisos. Banco Demo: 18 testes, `ng build` sem avisos |
| 2026-12-09 | Passo 6: Bruno `28 Debit Card` (00 Setup com sessão própria no banco, 01 aprovado e estornado, 02 recusas, 03 cartão do cliente, 04 rotas de lojista), providers no `collection.bru`, `bankCardUrl` no ambiente; Postman regenerada (447 requests) | Com a plataforma no ar: **collection completa 448 requests, 930 asserts, 0 falhas**. Antes, a pasta 28 achou os dois bugs da D6 (corrigidos e reverificados) |
| 2026-12-09 | Passo 7: jornada no navegador: cadastro, pedido, escolha do débito no app, cartão virtual gerado no Banco Demo, recusa por CVV no checkout do Cine Demo, débito aprovado, pedido pago com o código de autorização (`4JLKCMT2G6`) e e-mail dos ingressos, extrato com a compra; cancelamento em 15 min → `REFUNDED` e "Estorno no débito" no extrato | Capturas `evidencias/043/01`–`12` |
| 2026-12-09 | Passo 8: CASOS-DE-USO (UC-0071 novo; UC-0023 e UC-0027), READMEs (BANK-SIMULATOR, PARTNER-SIMULATOR, ORDER, PARTNER-INTEGRATION, app, Cine Demo, Banco Demo, raiz), AGENTS, ESTADO-ATUAL, ROADMAP, BACKLOG (crédito pelo banco), ATUALIZACOES-PENDENTES (DB1–DB2). Consumo de recursos sem mudança (nenhum processo novo) | — |
