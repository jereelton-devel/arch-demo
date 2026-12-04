# 016 — Dados do comprador na nota e comprovação com o parceiro (LGPD)

- **Status:** rascunho
- **Data:** 2026-12-04
- **Origem:** RF001/RF011 (compra e conta do cliente), IMPL015/IMPL033 (segurança e conformidade) do planning-0001;
  pedido do usuário em 2026-12-04
- **Serviços afetados:** SERVICE-USERS, SERVICE-ORDER, SERVICE-INVOICE, SERVICE-PARTNER-INTEGRATION
  (SERVICE-ROUTER só por configuração, se preciso)
- **Depende de:** 015 (conta do cliente, CPF e termo de uso), 003 (pedido, nota em nome do parceiro). Não depende da
  004; se a 004 vier antes, esta spec roda sobre o Java 11 sem mudança de desenho.

## Contexto

**Regra vigente (decisão do usuário, 2026-12-04):** o cliente final é **da plataforma**, não do cinema parceiro. A
conta fica no USERS e a credencial no AUTHORIZATOR, sem `partnerId`. Uma conta compra em qualquer parceiro. Hoje o
parceiro recebe só sessão, assentos e código da reserva; **nenhum dado pessoal** sai da plataforma.

Falta uma forma de **identificar o comprador quando há base legal para isso**, como numa nota fiscal real:

1. **Nota fiscal com o comprador ("CPF na nota").** A nota é emitida **em nome do parceiro**. Como numa NFC-e real, o
   consumidor pode pedir que o CPF conste nela. Hoje a nota não tem comprador.
2. **Comprovação com o parceiro.** O parceiro precisa, às vezes, comprovar quem comprou: conferência na entrada (ex.:
   meia-entrada, ingresso nominal), contestação de pagamento (*chargeback*) ou a nota que ele mesmo emitiu.

A LGPD (Lei 13.709/2018) exige para cada uso uma **base legal** (art. 7º), uma **finalidade** declarada, o
**mínimo necessário**, **transparência** ao titular, **segurança** e **registro** das operações (art. 37). O desenho
abaixo segue o princípio **"verificar em vez de compartilhar"**: o parceiro só recebe dado pessoal quando é parte da
operação (a nota que ele emite). Nos demais casos, a plataforma responde só sim ou não.

> Esta spec é um desenho técnico de demonstração. Não substitui avaliação jurídica; os textos (termo, avisos) são de
> demonstração, como o termo da spec 015.

## Escopo

- Dentro:
  - escolha do cliente por **CPF na nota** no checkout e nota com o comprador (nome + CPF);
  - CPF do comprador **cifrado em repouso** no INVOICE e **mascarado** em toda resposta que não precise dele inteiro;
  - acesso do **parceiro** às **próprias** notas, com o comprador, pelo PARTNER-INTEGRATION (único serviço exposto a
    ele), com **registro de acesso** (quem, quando, finalidade);
  - **verificação do titular** sem revelar dados: o parceiro envia o código do ingresso e o CPF apresentado na
    entrada; a plataforma responde só se confere;
  - titular do ingresso mascarado no e-mail (`Fulano S.`, `***.982.247-**`);
  - nova versão do termo de uso (1.1) descrevendo esses compartilhamentos;
  - regra de logs: nenhum CPF completo em log de nenhum serviço.
- Fora (vai para `BACKLOG.md`):
  - exclusão e exportação dos dados pelo titular (direitos do art. 18) → spec 017; a nota fica fora da exclusão
    (obrigação fiscal, retenção de 5 anos), regra que esta spec deixa definida para a 017;
  - cifrar o CPF da tabela `users` do USERS (hoje em texto) e gestão/rotação de chaves → spec 013;
  - HTTPS entre os serviços e para fora → spec 013;
  - divulgação a autoridades (requisição judicial) e encarregado (DPO): processo, não código;
  - nota fiscal real (emissor da prefeitura/SEFAZ): o emissor continua simulado.

## Requisitos

- [ ] R1 — **Regra registrada:** cliente da plataforma; o parceiro não recebe dado pessoal fora dos casos desta spec
  (AGENTS.md, ROADMAP).
- [ ] R2 — **CPF na nota (escolha do cliente):** `POST /orders/{id}/confirm` aceita corpo opcional
  `{"documentOnInvoice": true}`. Padrão `false` (sem corpo = comportamento atual). Cliente sem CPF na conta + `true`
  → 422 (novo código ORDER). Escolha gravada no pedido (`documentOnInvoice`).
- [ ] R3 — **Identidade fiscal no USERS (rota interna):** `GET /internal/users/{id}/invoice-identity` →
  `{name, document}` com o CPF completo. Só Access-Code interno (o ROUTER já barra `/internal/` com `50011`). Sem
  CPF → 404/422 próprio.
- [ ] R4 — **Nota com comprador:** ao emitir a nota de um pedido com `documentOnInvoice`, o ORDER busca a identidade
  (R3, conta interna) e envia `buyer {name, document}` ao INVOICE. Sem a escolha, nenhum dado pessoal é enviado (como
  hoje). O INVOICE valida o CPF (dígitos verificadores, `7000`) e repassa o comprador ao emissor (`InvoiceDraft`).
- [ ] R5 — **Proteção no INVOICE:** `buyerDocument` gravado **cifrado** (AES-256-GCM, chave
  `${INVOICE_DATA_KEY:<demo>}`, IV por registro) por um `AttributeConverter`; `buyerName` em texto. As respostas
  atuais (`GET /invoices`, `/invoices/{id}`) mostram o comprador **mascarado** (`***.982.247-**`).
- [ ] R6 — **Nota para o parceiro:** `GET /partners/me/invoices?orderId=` e `GET /partners/me/invoices/{id}` no
  PARTNER-INTEGRATION (o `partnerId` vem do `X-Partner-Code` injetado pelo ROUTER). Ele chama o INVOICE pela rota
  interna `GET /internal/invoices/{id}/full`. O parceiro só vê **as notas emitidas em nome dele** (de outro parceiro
  → 404, sem revelar que existe), com o CPF completo, porque é o emissor.
- [ ] R7 — **Registro de acesso:** toda resposta com CPF completo (R3, R6) grava `personal_data_access_log`
  (serviço que revelou, quem pediu: Access-Code/partnerId/client, titular `userId` ou `invoiceId`, finalidade, data)
  no serviço que revelou. Sem o CPF no registro.
- [ ] R8 — **Verificação do titular sem revelar dados:**
  `POST /partners/me/tickets/{ticketCode}/holder-check` com `{"document": "..."}` → `{"match": true|false}`. Só
  ingressos de pedidos do parceiro; ingresso de outro parceiro ou inexistente → `match: false` (sem diferenciar).
  Compara no USERS pelo hash, sem devolver o CPF. Limite de tentativas por ingresso (ex.: 5) e registro (R7, sem o
  CPF tentado).
- [ ] R9 — **Ingresso:** o e-mail de ingressos mostra o titular mascarado (`Fulano S.`, CPF `***.982.247-**` quando
  houver).
- [ ] R10 — **Transparência:** termo `terms-1.1.md` (versão `users.terms.version=1.1`) com a lista dos
  compartilhamentos (nota em nome do parceiro com CPF opcional; verificação sim/não na entrada; retenção fiscal).
  Contas que aceitaram a 1.0 continuam válidas; ver decisão D3.
- [ ] R11 — **Logs:** nenhum serviço registra CPF completo nem nome completo junto com CPF em log (teste que
  procura o padrão de CPF nos logs dos testes de fluxo, ou revisão + utilitário de máscara compartilhado por serviço).
- [ ] R12 — Testes, collection Bruno (nova pasta), README, ESTADO-ATUAL, ROADMAP e
  `ATUALIZACOES-PENDENTES.md` (rotas internas novas e acesso do parceiro às notas).

## Contratos

Prefixos: `/huntercodexs/arch-demo/<service>/api`. Todos atrás do ROUTER com `Access-Code` + `Authorization: Bearer`.

| Serviço | Método e path | Quem chama | Resposta / erros |
|---|---|---|---|
| ORDER | `POST /orders/{id}/confirm` corpo opcional `{"documentOnInvoice": bool}` | cliente (APP-WEB) ou operador | 200 como hoje; `5022` (422) conta sem CPF |
| USERS | `GET /internal/users/{id}/invoice-identity` | ORDER (conta interna) | `{name, document}`; `2001` não encontrado; `2009` (422) sem CPF |
| USERS | `POST /internal/users/{id}/document-check` `{"document"}` | PARTNER-INTEGRATION (conta interna) | `{match}` |
| ORDER | `GET /internal/tickets/{code}/holder?partnerId=` | PARTNER-INTEGRATION (conta interna) | `{userId}` ou 404 `5001` |
| INVOICE | `POST /invoices` + `buyer {name, document}` opcional | ORDER | 201 com `buyer.document` mascarado; `7000` CPF inválido |
| INVOICE | `GET /internal/invoices/{id}/full?partnerId=` | PARTNER-INTEGRATION (conta interna) | nota com CPF completo; outro parceiro → `7001` |
| PARTNER-INTEGRATION | `GET /partners/me/invoices[?orderId=]`, `GET /partners/me/invoices/{id}` | parceiro (`PTN-*`) | notas do parceiro, comprador completo; `8xxx` |
| PARTNER-INTEGRATION | `POST /partners/me/tickets/{code}/holder-check` `{"document"}` | parceiro | `{"match": bool}`; `8xxx` (429) limite de tentativas |

Códigos novos exatos (`2009`, `5022`, `80xx`) são definidos na implementação, na faixa de cada serviço.

- **ROUTER:** sem rota nova (as rotas Zuul já cobrem os prefixos; `/internal/` já exige `SYS-INTERNAL`). O
  `PTN-CINE-DEMO` já alcança `/service-partner-integration/`. O `APP-WEB` não ganha rota nova (o `confirm` já é dele).
- **Banco:**
  - ORDER `orders.documentOnInvoice` (bit, default 0);
  - INVOICE `invoices.buyerName` (varchar 120, null), `invoices.buyerDocument` (varchar 120, null, cifrado);
  - `personal_data_access_log` no USERS, no INVOICE e no ORDER (o que revela, registra);
  - PARTNER-INTEGRATION `holder_check_attempts` (ingresso, parceiro, tentativas, janela).
- **Propriedades:** `INVOICE_DATA_KEY` (chave AES de demonstração, base64), `PARTNER_HOLDER_CHECK_MAX_ATTEMPTS`
  (5), `USERS_TERMS_VERSION` (1.1).

## Plano

1. Registro da regra (R1) e esta spec (feito no rascunho).
2. INVOICE: `Buyer` (value object com CPF validado), `AttributeConverter` cifrado, colunas, máscara nas respostas,
   rota interna `/full` com registro (R4 parte INVOICE, R5, R7). Testes unitários do conversor e de fluxo.
3. USERS: `invoice-identity` e `document-check` internos, registro de acesso (R3, R7, R8 parte USERS), termo 1.1
   (R10).
4. ORDER: `documentOnInvoice` no confirm, identidade no `OrderSettlement` ao emitir a nota, titular mascarado no
   e-mail, rota interna do titular do ingresso (R2, R4, R9, R8 parte ORDER).
5. PARTNER-INTEGRATION: notas do parceiro e `holder-check` com limite (R6, R8).
6. Logs (R11), Bruno, documentação, `./mvnw clean package`, regressão Bruno completa (R12).

Cada passo é compilável e testável sozinho; os campos novos são opcionais, então nada quebra entre um passo e outro.

## Critérios de aceite

- [ ] Sem `documentOnInvoice`, nenhum dado pessoal novo trafega (o fluxo da compra fica igual ao de hoje; testes de
  fluxo atuais seguem verdes).
- [ ] Com `documentOnInvoice`, a nota tem o comprador; no banco o CPF está cifrado (teste do conversor: texto salvo ≠
  CPF; decifra igual); nas respostas comuns aparece mascarado.
- [ ] O parceiro A não vê nota nem confere titular de ingresso do parceiro B (404 / `match: false`), testado no fluxo.
- [ ] Toda revelação de CPF completo gera registro de acesso; nenhum registro contém o CPF.
- [ ] `holder-check` bloqueia após o limite de tentativas.
- [ ] Testes unitários e de fluxo nos 4 serviços; `./mvnw clean package` verde.
- [ ] Collection Bruno (nova pasta) e Postman regenerada; regressão Bruno completa sem falhas.

## Riscos e decisões

| Data | Decisão / risco | Motivo |
|---|---|---|
| 2026-12-04 | **Decidido (usuário):** cliente é da plataforma; parceiro não recebe dados pessoais fora desta spec | modelo "venda de ingressos como serviço": a plataforma é dona da experiência e da base de clientes |
| 2026-12-04 | Proposta: "verificar em vez de compartilhar" (sim/não) para comprovação na entrada; dado completo só na nota que o parceiro emite | minimização (LGPD art. 6º, III); o parceiro é o emissor da nota, então o comprador da nota é dado da operação dele |
| 2026-12-04 | Proposta: CPF na nota **opcional** e escolhido pelo cliente no checkout (como "CPF na nota?") | numa NFC-e de consumidor o CPF é opcional; consentimento claro e por compra |
| pendente | **D1:** a verificação na entrada (R8) entra nesta spec ou fica no BACKLOG? | aumenta o escopo (ORDER + USERS + PARTNER-INTEGRATION); útil para meia-entrada/ingresso nominal |
| pendente | **D2:** a chave de cifra fica só no INVOICE (por env var) agora, e o USERS cifra o CPF na spec 013? | cifrar o USERS agora muda a busca por CPF (`uk_users_document`) e exige hash para unicidade |
| pendente | **D4:** usuário MySQL por serviço (`GRANT` só no próprio schema) entra nesta spec ou na 013? Proposta: nesta, por ser barato (script de init, `DB_USERNAME`/`DB_PASSWORD` por serviço) e por proteger o CPF no INVOICE e no USERS | hoje todos usam `root`; ver `resources/planning/arquitetura-de-dados.md` |
| pendente | **D3:** contas que aceitaram o termo 1.0 precisam aceitar o 1.1 para continuar comprando? | transparência ao titular × atrito; a alternativa é avisar no próximo login (sem bloquear) |
| — | Risco: chave de demonstração no `application.properties` | mesma regra das demais credenciais: só demonstração, por env var; rotação → spec 013 |

## Registro de execução

| Data | O que foi feito | Verificação |
|---|---|---|
| 2026-12-04 | Rascunho da spec; regra "cliente da plataforma" registrada no AGENTS.md e no ROADMAP | — |
