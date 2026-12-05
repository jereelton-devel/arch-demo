# 016 — Dados do comprador na nota e comprovação com o parceiro (LGPD)

- **Status:** concluída (2026-12-04; aprovada com as decisões D1–D4 do usuário)
- **Data:** 2026-12-04
- **Origem:** RF001/RF011 (compra e conta do cliente), IMPL015/IMPL033 (segurança e conformidade) do planning-0001;
  pedido do usuário em 2026-12-04
- **Serviços afetados:** CINEGATE-USERS, CINEGATE-ORDER, CINEGATE-INVOICE, CINEGATE-PARTNER-INTEGRATION (código);
  os 12 serviços com banco só no usuário MySQL (R13: `application.properties` + script de init)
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
  - titular do ingresso mascarado no e-mail (`Fulano S.`, `***.982.247-**`);
  - nova versão do termo de uso (1.1) descrevendo esses compartilhamentos, com aviso (sem bloqueio) às contas da 1.0;
  - regra de logs: nenhum CPF completo em log de nenhum serviço;
  - usuário MySQL por serviço, com `GRANT` só no próprio schema (D4).
- Fora (vai para `BACKLOG.md`):
  - **verificação do titular na entrada** (o parceiro envia código do ingresso + CPF apresentado e recebe só
    sim/não; antigo R8) → BACKLOG (D1), retomada com meia-entrada ou ingresso nominal;
  - exclusão e exportação dos dados pelo titular (direitos do art. 18) → spec 017; a nota fica fora da exclusão
    (obrigação fiscal, retenção de 5 anos), regra que esta spec deixa definida para a 017;
  - cifrar o CPF da tabela `users` do USERS (hoje em texto) e gestão/rotação de chaves → spec 013;
  - HTTPS entre os serviços e para fora → spec 013;
  - divulgação a autoridades (requisição judicial) e encarregado (DPO): processo, não código;
  - nota fiscal real (emissor da prefeitura/SEFAZ): o emissor continua simulado.

## Requisitos

- [x] R1 — **Regra registrada:** cliente da plataforma; o parceiro não recebe dado pessoal fora dos casos desta spec
  (AGENTS.md, ROADMAP).
- [x] R2 — **CPF na nota (escolha do cliente):** `POST /orders/{id}/confirm` aceita corpo opcional
  `{"documentOnInvoice": true}`. Padrão `false` (sem corpo = comportamento atual). Cliente sem CPF na conta + `true`
  → 422 (novo código ORDER). Escolha gravada no pedido (`documentOnInvoice`).
- [x] R3 — **Identidade fiscal no USERS (rota interna):** `GET /internal/users/{id}/invoice-identity?orderId=` →
  `{name, document}` com o CPF completo. Só Access-Code interno (o ROUTER já barra `/internal/` com `50011`). Sem
  CPF → `2011` (422).
- [x] R4 — **Nota com comprador:** ao emitir a nota de um pedido com `documentOnInvoice`, o ORDER busca a identidade
  (R3, conta interna) e envia `buyer {name, document}` ao INVOICE. Sem a escolha, nenhum dado pessoal é enviado (como
  hoje). O INVOICE valida o CPF (dígitos verificadores, `7000`) e repassa o comprador ao emissor (`InvoiceDraft`).
- [x] R5 — **Proteção no INVOICE:** `buyerDocument` gravado **cifrado** (AES-256-GCM, chave
  `${INVOICE_DATA_KEY:<demo>}`, IV por registro) por um `AttributeConverter`; `buyerName` em texto. As respostas
  atuais (`GET /invoices`, `/invoices/{id}`) mostram o comprador **mascarado** (`***.982.247-**`).
- [x] R6 — **Nota para o parceiro:** `GET /partners/me/invoices?orderId=` e `GET /partners/me/invoices/{id}` no
  PARTNER-INTEGRATION (o `partnerId` vem do `X-Partner-Code` injetado pelo ROUTER). Ele chama o INVOICE pela rota
  interna `GET /internal/invoices/{id}/full`. O parceiro só vê **as notas emitidas em nome dele** (de outro parceiro
  → 404, sem revelar que existe), com o CPF completo, porque é o emissor. **Ajuste na execução (mínimo
  necessário):** a **lista** traz o CPF mascarado (rota interna `GET /internal/invoices?partnerId=[&orderId=]`, sem
  registro); só o **detalhe** de uma nota traz o CPF completo, com registro.
- [x] R7 — **Registro de acesso:** toda resposta com CPF completo (R3, R6) grava `personal_data_access_log`
  (serviço que revelou, quem pediu: Access-Code/partnerId/client, titular `userId` ou `invoiceId`, finalidade, data)
  no serviço que revelou. Sem o CPF no registro.
- ~~R8 — Verificação do titular sem revelar dados~~ → **fora desta spec** (D1, BACKLOG). Número mantido para não
  renumerar os demais.
- [x] R9 — **Ingresso:** o e-mail de ingressos mostra o titular mascarado (`Fulano S.`, CPF `***.982.247-**` quando
  houver).
- [x] R10 — **Transparência:** termo `terms-1.1.md` (versão `users.terms.version=1.1`) com a lista dos
  compartilhamentos (nota em nome do parceiro com CPF opcional; retenção fiscal). Contas que aceitaram a 1.0
  continuam comprando (D3: **só aviso**): o perfil da conta passa a informar `termsUpdateAvailable` (versão aceita ≠
  vigente) e o cliente aceita a nova versão por `POST /accounts/me/terms` `{"acceptedTermsVersion"}` (versão
  diferente da vigente → `2003`, como no cadastro), que grava `termsVersion`/`termsAcceptedAt`.
- [x] R11 — **Logs:** nenhum serviço registra CPF completo nem nome completo junto com CPF em log (teste que
  procura o padrão de CPF nos logs dos testes de fluxo, ou revisão + utilitário de máscara compartilhado por serviço).
- [x] R12 — Testes, collection Bruno (nova pasta), README, ESTADO-ATUAL, ROADMAP e
  `ATUALIZACOES-PENDENTES.md` (rotas internas novas e acesso do parceiro às notas).
- [x] R13 — **Usuário MySQL por serviço (D4):** o script `resources/support/docker/mysql/init/00-cinegate.sh` cria um
  usuário por banco (`cinegate_<servico>`, `GRANT ALL` só em `cinegate_<servico>.*`, senha de demonstração); cada
  `application.properties` passa a usar `${DB_USERNAME:cinegate_<servico>}` / `${DB_PASSWORD:<demo>}` (CRLF
  preservado). O `root` fica só para administração. Como o init só roda em volume vazio, a troca exige recriar os
  bancos (`down -v`, com autorização do usuário na hora) ou rodar o mesmo SQL (idempotente, `CREATE USER IF NOT
  EXISTS`) no volume existente. Atualizar `arquitetura-de-dados.md`, `run-local` e README.

## Contratos

Prefixos: `/huntercodexs/cinegate/<service>/api` (desde a spec 020: `/huntercodexs/api/v1/cinegate` + recurso). Todos atrás do ROUTER com `Access-Code` + `Authorization: Bearer`.

| Serviço | Método e path | Quem chama | Resposta / erros |
|---|---|---|---|
| ORDER | `POST /orders/{id}/confirm` corpo opcional `{"documentOnInvoice": bool}` | cliente (APP-WEB) ou operador | 200 como hoje (+ `documentOnInvoice` na resposta); `5022` (422) conta sem CPF; troca permitida até o pagamento (`5019` depois) |
| USERS | `GET /users/{id}` | ORDER | passa a trazer `document` **mascarado** (null sem CPF) |
| USERS | `GET /internal/users/{id}/invoice-identity?orderId=` | ORDER (conta interna) | `{name, document}`; `2001` não encontrado; `2011` (422) sem CPF (o `2009` já era "cliente não logado") |
| USERS | `POST /accounts/me/terms` `{"acceptedTermsVersion"}` | cliente logado (APP-WEB) | 200 com a conta; `2003` versão diferente da vigente |
| INVOICE | `POST /invoices` + `buyer {name, document}` opcional | ORDER | 201 com `buyer.document` mascarado; `7000` CPF inválido |
| INVOICE | `GET /internal/invoices?partnerId=[&orderId=]` | PARTNER-INTEGRATION (conta interna) | notas do parceiro, CPF mascarado; pedido de outro parceiro → lista vazia |
| INVOICE | `GET /internal/invoices/{id}/full?partnerId=` | PARTNER-INTEGRATION (conta interna) | nota com CPF completo; outro parceiro → `7001` |
| PARTNER-INTEGRATION | `GET /partners/me/invoices[?orderId=]` | parceiro (`PTN-*`) | notas do parceiro, comprador **mascarado**; `8008` sem credencial de parceiro; `8013` falha do INVOICE |
| PARTNER-INTEGRATION | `GET /partners/me/invoices/{id}` | parceiro (`PTN-*`) | nota com comprador completo; `8012` (404) nota de outro parceiro ou inexistente; `8008`; `8013` |

Códigos novos exatos (`2011`, `5022`, `80xx`) são definidos na implementação, na faixa de cada serviço.

- **ROUTER:** sem rota nova (as rotas Zuul já cobrem os prefixos; `/internal/` já exige `SYS-INTERNAL`). O
  `PTN-CINE-DEMO` já alcança `/cinegate-partner-integration/`. O `APP-WEB` não ganha rota nova (o `confirm` já é dele;
  conferir na implementação se `POST /accounts/me/terms` já está coberto pelas rotas do cliente logado).
- **Banco:**
  - ORDER `orders.documentOnInvoice` (bit, default 0);
  - INVOICE `invoices.buyerName` (varchar 120, null), `invoices.buyerDocument` (varchar 120, null, cifrado);
  - `personal_data_access_log` no USERS e no INVOICE (quem revela, registra);
  - um usuário MySQL por banco (R13).
- **Propriedades:** `INVOICE_DATA_KEY` (chave AES de demonstração, base64), `USERS_TERMS_VERSION` (1.1),
  `DB_USERNAME`/`DB_PASSWORD` com default por serviço.

## Plano

1. Registro da regra (R1) e esta spec (feito no rascunho).
2. INVOICE: `Buyer` (value object com CPF validado), `AttributeConverter` cifrado, colunas, máscara nas respostas,
   rota interna `/full` com registro (R4 parte INVOICE, R5, R7). Testes unitários do conversor e de fluxo.
3. USERS: `invoice-identity` interno, registro de acesso (R3, R7), termo 1.1 com aviso e aceite (R10).
4. ORDER: `documentOnInvoice` no confirm, identidade no `OrderSettlement` ao emitir a nota, titular mascarado no
   e-mail (R2, R4, R9).
5. PARTNER-INTEGRATION: notas do parceiro (R6).
6. Usuário MySQL por serviço (R13): script de init, `application.properties` dos 12 serviços, docs.
7. Logs (R11), Bruno, documentação, `./mvnw clean package`, regressão Bruno completa com bancos recriados (R12).

Cada passo é compilável e testável sozinho; os campos novos são opcionais, então nada quebra entre um passo e outro.

## Critérios de aceite

- [x] Sem `documentOnInvoice`, nenhum dado pessoal novo trafega (o fluxo da compra fica igual ao de hoje; testes de
  fluxo atuais seguem verdes).
- [x] Com `documentOnInvoice`, a nota tem o comprador; no banco o CPF está cifrado (teste do conversor: texto salvo ≠
  CPF; decifra igual); nas respostas comuns aparece mascarado.
- [x] O parceiro A não vê nota do parceiro B (404), testado no fluxo.
- [x] Toda revelação de CPF completo gera registro de acesso; nenhum registro contém o CPF.
- [x] Conta com termo 1.0 continua comprando, vê `termsUpdateAvailable: true` e aceita o 1.1.
- [x] Cada serviço conecta com o próprio usuário MySQL e não acessa outro schema (conferido no MySQL local).
- [x] Testes unitários e de fluxo nos 4 serviços; `./mvnw clean package` verde.
- [x] Collection Bruno (nova pasta) e Postman regenerada; regressão Bruno completa sem falhas.

## Riscos e decisões

| Data | Decisão / risco | Motivo |
|---|---|---|
| 2026-12-04 | **Decidido (usuário):** cliente é da plataforma; parceiro não recebe dados pessoais fora desta spec | modelo "venda de ingressos como serviço": a plataforma é dona da experiência e da base de clientes |
| 2026-12-04 | Proposta: "verificar em vez de compartilhar" (sim/não) para comprovação na entrada; dado completo só na nota que o parceiro emite | minimização (LGPD art. 6º, III); o parceiro é o emissor da nota, então o comprador da nota é dado da operação dele |
| 2026-12-04 | Proposta: CPF na nota **opcional** e escolhido pelo cliente no checkout (como "CPF na nota?") | numa NFC-e de consumidor o CPF é opcional; consentimento claro e por compra |
| 2026-12-04 | **D1 (usuário):** verificação do titular na entrada (antigo R8) vai para o BACKLOG | mantém a spec menor; volta com meia-entrada/ingresso nominal |
| 2026-12-04 | **D2 (usuário):** cifra só no INVOICE (chave por env var) agora; o CPF do USERS é cifrado na spec 013 | cifrar o USERS muda a busca por CPF (`uk_users_document`) e exige hash para unicidade |
| 2026-12-04 | **D3 (usuário):** contas do termo 1.0 só recebem aviso (`termsUpdateAvailable`) e podem aceitar o 1.1; a compra não é bloqueada | menos atrito; transparência pelo aviso e pelo aceite explícito |
| 2026-12-04 | Execução do R6: lista de notas do parceiro com CPF mascarado; CPF completo só no detalhe de uma nota (com registro) | minimização (art. 6º, III): a lista não precisa do CPF; o detalhe é a consulta da nota emitida pelo parceiro |
| 2026-12-04 | O registro de acesso do INVOICE guarda `accessCode` = `SYS-INTERNAL` (o PARTNER-INTEGRATION chama pela conta interna) e o parceiro em `requesterPartnerId` | a credencial do parceiro fica no PARTNER-INTEGRATION; o parceiro solicitante é identificado pelo id |
| 2026-12-04 | **D4 (usuário):** usuário MySQL por serviço (`GRANT` só no próprio schema) entra nesta spec (R13) | barato (script de init + `DB_USERNAME`/`DB_PASSWORD` por serviço) e protege o CPF no INVOICE e no USERS |
| 2026-12-04 | R11 por revisão + varredura dos logs, sem utilitário de máscara novo: os `toString` dos DTOs/valores com CPF já mascaram e nenhum `log.*` usa o CPF | menor mudança; a varredura com a plataforma no ar (dígitos verificadores válidos) não achou CPF em nenhum log |
| — | Risco: chave de demonstração no `application.properties` | mesma regra das demais credenciais: só demonstração, por env var; rotação → spec 013 |

## Registro de execução

| Data | O que foi feito | Verificação |
|---|---|---|
| 2026-12-04 | Rascunho da spec; regra "cliente da plataforma" registrada no AGENTS.md e no ROADMAP | — |
| 2026-12-04 | Decisões D1–D4 do usuário aplicadas (R8 → BACKLOG, R10 com aviso/aceite, R13 novo); spec aprovada pelo usuário | — |
| 2026-12-04 | **Passo 2 (INVOICE):** `Cpf` (mesmas regras do USERS) e `Buyer` em `domain/`; `buyer` opcional no `POST /invoices` (CPF inválido → `7000`); `FieldCipher` AES-256-GCM (`v1:` + base64(IV+cifra+tag), IV aleatório) e `EncryptedCpfConverter` (cifra instalada por `FieldCipherInstaller` a partir de `invoice.data-key` = `${INVOICE_DATA_KEY:<demo>}`; chave inválida impede a subida); colunas `buyerName`/`buyerDocument`; CPF mascarado em `GET /invoices` e `/invoices/{id}`; `GET /internal/invoices/{id}/full?partnerId=` (outro parceiro → `7001`) com `personal_data_access_log` (Access-Code, parceiro, nota, finalidade `PARTNER_OWN_INVOICE`, data; sem o CPF) quando a nota tem comprador; `toString` do `BuyerDto`/`Buyer` sem CPF; parâmetro obrigatório ausente → `7000` (antes caía em `7099`); DDL em `database.sql` | `./mvnw -pl platform/cinegate-invoice clean package`: 39 testes, 0 falhas (eram 16): `FieldCipherTest` (7), `EncryptedCpfConverterTest` (5), `BuyerTest` (4), `InvoiceFlowTest` (16, +7) |
| 2026-12-04 | **Passo 3 (USERS):** `GET /internal/users/{id}/invoice-identity?orderId=` (`InternalUserController` + `InvoiceIdentityService`): nome + CPF completo, conta sem CPF → `2011` (422, código novo; o `2009` previsto já existia), usuário inexistente → `2001`, `orderId` ausente/inválido → `2000`; cada resposta grava `personal_data_access_log` (Access-Code, `USER`/userId, finalidade `INVOICE_BUYER`, `reference` = `order:{id}`, data; sem o CPF); `toString` do DTO sem CPF. Termo 1.1 (`terms-1.1.md`, default `users.terms.version=1.1`): `termsUpdateAvailable` no `GET /accounts/me` e `POST /accounts/me/terms` (só a versão vigente, senão `2003`; aceitar de novo não muda a data; `UserEntity.acceptTerms`). Sem mudança no ROUTER (o `APP-WEB` já libera `/accounts/` para o cliente logado). Parâmetro obrigatório ausente → `2000` (antes `2099`). Bruno: os cadastros da pasta 16 usam `{{termsVersion}}` (lida do `GET /accounts/terms`) em vez de `"1.0"` fixo. DDL em `database.sql` | `./mvnw -pl platform/cinegate-users clean package`: 77 testes, 0 falhas (+9): `InvoiceIdentityFlowTest` (4), `TermsAcceptanceFlowTest` (5); status check do `UserFlowTest` agora com todos os controllers (`UserController`, `AccountController`, `InternalUserController`) e os paths novos |
| 2026-12-04 | **Passo 4 (ORDER + ajuste no USERS):** USERS: `GET /users/{id}` (e lista) com `document` mascarado, para o ORDER conferir o CPF sem revelá-lo. ORDER: `POST /orders/{id}/confirm` com corpo opcional `OrderConfirmRequestDto {documentOnInvoice}` (sem corpo/campo = mantém a escolha; `true` exige CPF na conta via `UsersClient.summary` → `5022`, novo; a escolha pode mudar enquanto `RESERVED`/`CONFIRMED`, depois `5019`; no `RESERVED` a checagem vem depois da verificação de reserva viva, então pedido expirado continua `5013`); coluna `orders.documentOnInvoice` e campo na resposta. `OrderSettlement.completePaid`: com a escolha, `UsersClient.invoiceIdentity` (sempre conta interna, rota `/internal/`) e `buyer` no `POST /invoices`; sem a escolha, `buyer` nulo (nenhum dado pessoal ao INVOICE). Usuário sumido ou sem CPF na hora da nota (`2001`/`2011`) → nota sem comprador + aviso no log (a nota fiscal não fica bloqueada); outra falha do USERS → `5008`, a nota não sai agora (mesmo comportamento de hoje quando o INVOICE falha; reemissão pela reconciliação é da spec 018). E-mail de ingressos com `Titular: Maria S. (CPF ***.982.247-**)` (`TicketHolder`, a partir do nome e do CPF já mascarado pelo USERS; falha do USERS só omite a linha). DTOs com CPF têm `toString` sem o valor. Sem mudança no ROUTER (`SYS-INTERNAL` sem restrição de rota) | ORDER: `./mvnw -pl platform/cinegate-order clean package` 130 testes, 0 falhas (eram 116): `OrderFlowTest` +6 (escolha e envio do comprador, sem escolha sem dado pessoal, conta sem CPF, troca até o pagamento, falha do USERS, titular indisponível), `UsersClientTest` (5, novo), `InvoiceClientTest` +1, `OrderEntityTest` +1, `DomainValuesTest` +1; stubs do `issue` atualizados para o comprador nulo (`isNull()`). USERS: 78 testes (+1, CPF mascarado no `GET /users`) |
| 2026-12-04 | **Passo 5 (PARTNER-INTEGRATION + INVOICE):** INVOICE: `GET /internal/invoices?partnerId=[&orderId=]` (notas do parceiro, CPF mascarado; pedido de outro parceiro → lista vazia), repositório por parceiro. PARTNER-INTEGRATION: `PartnerInvoiceController` (`GET /partners/me/invoices[?orderId=]` e `/partners/me/invoices/{id}`), `PartnerInvoiceService` (parceiro sempre o da credencial `X-Partner-Code`; sem credencial de parceiro ou parceiro desconhecido → `8008`; `orderId` < 1 → `8000`) e `InvoiceClient` (conta interna; `7001` → `8012`, demais falhas → `8013`, sem repassar o corpo do erro); códigos novos `8012`/`8013`; DTOs sem CPF no `toString`. Sem mudança no ROUTER (o `PTN-CINE-DEMO` já alcança `/cinegate-partner-integration/`) | INVOICE 40 testes (+1: lista do parceiro); PARTNER-INTEGRATION 65 testes, 0 falhas (+6: `PartnerInvoiceFlowTest`); status check do PARTNER-INTEGRATION com o controller novo e os paths `/partners/me/invoices[/1]`, e do INVOICE com `/internal/invoices` |
| 2026-12-04 | **Passo 6 (R13, usuário MySQL por serviço):** `resources/support/docker/mysql/init/01-cinegate-users.sh` (novo, idempotente): para cada banco `cinegate_*`, usuário homônimo com senha de demonstração `<usuário>_pwd`, `mysql_native_password` (driver 5.1.46) e `GRANT ALL` só no próprio banco; num volume existente roda com `docker exec cinegate-mysql bash /docker-entrypoint-initdb.d/01-cinegate-users.sh` sem recarregar os seeds (o `00` duplicaria os INSERTs). Os 12 `application.properties` com banco: `${DB_USERNAME:cinegate_<serviço>}` / `${DB_PASSWORD:cinegate_<serviço>_pwd}` (editados em binário; CRLF conferido igual antes/depois: authorizator 98, postal-code 119, router 216, rules 89, demais 0). Compose: senha do `root` em `DB_ROOT_PASSWORD` (antes `DB_PASSWORD`, que agora é só dos serviços). Docs: `arquitetura-de-dados.md` (estado atual = opção 2, conexão, histórico), README (variáveis), AGENTS (convenção), skills `run-local` e `new-service` | Script executado no MySQL local (volume atual, só adiciona usuários): 12 usuários criados, reexecução sem erro; `cinegate_users` vê só `cinegate_users` (`SHOW DATABASES`), `SELECT` em `cinegate_order.orders` → `ERROR 1142 SELECT command denied`; `CREATE DATABASE IF NOT EXISTS` do próprio banco (URL com `createDatabaseIfNotExist`) aceito. `./mvnw clean package` (raiz): **631 testes, 0 falhas** (eram 577 antes da 016). Conexão dos serviços com os usuários novos: verificar no passo 7 (plataforma no ar) |
| 2026-12-04 | **Passo 7 (fechamento):** R11 revisado (DTOs e valores com CPF têm `toString` mascarado ou não têm `toString`; nenhum `log.*` usa o CPF; mensagens de validação não trazem o valor). Collection Bruno: pasta nova `17 Buyer Data (LGPD)` (27 requisições: termo 1.1, aceite de versão antiga `2003`, `termsUpdateAvailable`, confirm com `documentOnInvoice`, escolha após o pagamento `5019`, nota do operador mascarada, lista do parceiro mascarada, detalhe com CPF completo, nota inexistente `8012`, parceiro nas rotas internas do INVOICE/USERS `50011`, titular mascarado no e-mail de ingressos, remoção); pasta 16 com a versão vigente `1.1`; Postman regenerada (16 pastas, 135 requisições). Docs: ESTADO-ATUAL, ROADMAP, README das specs, README (pasta 17, rotas e variáveis) e `ATUALIZACOES-PENDENTES.md` (rotas internas novas e notas do parceiro); `requisitos-de-hardware.md` sem mudança (nenhum processo, `JAVA_OPTS` ou infraestrutura nova) | Bancos recriados (`down -v` autorizado pelo usuário): 12 usuários MySQL criados pelo init; `start-all.sh` com os 11 apps UP no Eureka e nenhum `Access denied` nos logs (todos conectando com o próprio usuário). **Regressão Bruno completa (pastas 01–17): 135 requisições, 247 asserts, 0 falhas** (antes 108/189). No banco: `invoices.buyerDocument` = `v1:...` (cifrado), 4 notas sem comprador (compras sem a escolha); um registro em `cinegate_invoice.personal_data_access_log` (`SYS-INTERNAL`, parceiro 1, `PARTNER_OWN_INVOICE`) e um em `cinegate_users.personal_data_access_log` (`INVOICE_BUYER`, `order:9`), ambos sem CPF. Varredura dos logs (saídas dos processos e `~/logs/SERVICE-*`) por CPF com dígitos verificadores válidos: 0 ocorrências. `./mvnw clean package`: 631 testes, 0 falhas (passo 6; código sem mudança no passo 7) |
