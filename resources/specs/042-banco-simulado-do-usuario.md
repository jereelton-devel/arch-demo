# 042 — Banco simulado do usuário (BANK-SIMULATOR e app Banco Demo)

- **Status:** concluida (aprovada e implementada em 2026-12-09)
- **Data:** 2026-12-09
- **Origem:** RF001 (formas de pagamento) e RF005 (integração com terceiros); continuação das specs 026 e 034
  (pedido do usuário, 2026-12-09)
- **Serviços afetados:** BANK-SIMULATOR (novo, externo), CINEGATE-PARTNER-SIMULATOR, Cine Demo (Angular),
  Banco Demo (novo frontend, Angular), scripts, collection Bruno
- **Depende de:** 026, 034 (concluídas)

## Contexto

Na compra com PIX, o app CineGate mostra o QR e o "Pix Copia e Cola" da cobrança do cinema. Quem recebe é sempre o
cinema (vendedor), seja PIX, cartão ou outro meio; a plataforma só pede a cobrança e acompanha o status (spec 026).

Para pagar na demonstração, o usuário usa hoje uma página `/pix` **dentro do site do Cine Demo** (spec 034), que chama
direto a API de checkout do simulador do cinema. O mesmo ator aparece como vendedor e como banco do comprador, e isso
confundiu o próprio usuário ao revisar a compra. Na vida real a cadeia é outra:

```
usuário compra no app → plataforma pede a cobrança ao cinema (recebedor)
usuário paga no BANCO DELE → o banco liquida e avisa o cinema → o cinema avisa a plataforma
→ a plataforma avisa o usuário (tela do pedido + e-mail com os ingressos)
```

O passo "o banco avisa o cinema" não existe hoje. Esta spec cria o **banco do usuário** como um ator externo próprio,
igual ao simulador do cinema: um serviço com contas de demonstração e um app de banco separado, e tira a página
`/pix` do Cine Demo. Da notificação do cinema em diante (evento `CHARGE_PAID` → ORDER → app e e-mail), nada muda.

O ingresso em PDF/código de barras para a entrada (último passo da cadeia descrita pelo usuário) é a spec 028, já no
ROADMAP.

## Escopo

- Dentro:
  - Serviço novo **BANK-SIMULATOR** (`simulators/bank-simulator`, porta 33020, banco
    `bank_simulator`), **fora do Eureka e do ROUTER** (é um sistema externo, como o PARTNER-SIMULATOR): contas
    de demonstração do comprador, login, saldo, extrato, consulta e pagamento do Pix, aviso assinado ao recebedor,
    devolução quando o recebedor recusa.
  - PARTNER-SIMULATOR: rota nova para receber a liquidação do Pix vinda do banco (assinada), que paga a cobrança e
    dispara o `CHARGE_PAID` de sempre; sai a rota de pagamento do Pix usada pela página `/pix` do Cine Demo.
  - App **Banco Demo** (`frontend/bank-demo`, **Angular**, porta 4400, container nginx): entrar, saldo, "Pagar com
    Pix" (colar o código → conferir recebedor e valor → confirmar com a senha → comprovante), extrato, sair.
  - Cine Demo: sai a página `/pix` (e o link para ela); fica só o que é do cinema (site, checkout do cartão,
    back-office).
  - Scripts (`env.sh`, `start-all.sh`/`status.sh`, `start-app.sh`, init do MySQL), POM raiz, CI, collection Bruno,
    documentação (AGENTS/CLAUDE, READMEs, casos de uso, ESTADO-ATUAL, ROADMAP, requisitos de hardware, diagramas
    pendentes).
- Fora (BACKLOG):
  - BR Code real (EMV com CRC) no código do Pix; o formato `PIX-PARTNER-SIM|<chargeId>|<valor>` continua.
  - Cartão passando pelo banco emissor (hoje o checkout do cartão do cinema decide pelo número do cartão de teste).
  - Boleto e outros meios.
  - Ingresso em PDF/código de barras (spec 028).
  - Dados do pagador enviados ao recebedor (nome/CPF no Pix real): ver D4.

## Requisitos

- [x] **R1 — Serviço externo, apartado da plataforma.** Nome **BANK-SIMULATOR**, sem o prefixo `cinegate` em nada
  (pasta `simulators/bank-simulator`, artefato `bank-simulator`, pacote `com.huntercodexs.banksimulator`, banco e
  usuário MySQL `bank_simulator`, propriedades `bank.*`, nome da aplicação `BANK-SIMULATOR`). Entra no POM raiz só para
  o build e o CI, com `config/error` (faixa **14000–14099**),
  `config/correlation`, CORS próprio (`bank.cors.allowed-origins`, padrão `http://localhost:4400`), `Clock`, escuta só
  em `127.0.0.1` pelos scripts (spec 039), sem Eureka, sem ROUTER, sem status check da plataforma.
- [x] **R2 — Contas de demonstração.** Duas contas criadas na subida se não existirem (agência, conta, titular,
  senha BCrypt, saldo inicial R$ 1.000,00). Credenciais de demonstração no README e no `application.properties`.
- [x] **R3 — Sessão.** Login com agência, conta e senha → token aleatório (guardado só o SHA-256), validade de
  30 min, `Authorization: Bearer`; sair apaga a sessão. Três senhas erradas seguidas bloqueiam a conta por 15 min.
- [x] **R4 — Saldo e extrato.** Conta logada: titular, agência/conta, saldo; extrato paginado (Pix enviados, devoluções
  e depósitos de demonstração), mais recente primeiro.
- [x] **R5 — Consulta do Pix.** Colar o "Copia e Cola" → o banco descobre o recebedor pelo prefixo do código
  (diretório configurado, papel do DICT/URL do payload no Pix real) e consulta a cobrança no recebedor
  (`GET /partner-simulator/checkout/pix?code=`, que já existe): mostra recebedor (nome do cinema), valor, vencimento e
  descrição ("Ingressos – <filme>"). Código desconhecido, vencido ou já pago → erro claro, sem pagar.
- [x] **R6 — Pagamento.** Confirmar com a senha da conta → debita o saldo, cria a transferência com um
  `endToEndId` e **avisa o recebedor** (R8) na hora. `Idempotency-Key` obrigatória: repetir a confirmação devolve a
  mesma transferência, sem debitar de novo. Saldo insuficiente → recusa sem avisar ninguém.
- [x] **R7 — Devolução.** O recebedor recusou a liquidação (cobrança vencida, já paga, valor diferente) → a
  transferência fica `RETURNED`, o saldo volta e o app mostra o motivo. Recebedor fora do ar → a transferência fica
  `PENDING_NOTICE` e um job (30 s, com `JobLock`) reenvia o aviso até 10 vezes; depois disso, devolve.
- [x] **R8 — Aviso ao recebedor (PARTNER-SIMULATOR).** Rota nova `POST /partner-simulator/pix/settlements`
  (fora do prefixo da API do parceiro, sem `X-Api-Key`, sem falhas injetadas), assinada pelo banco com HMAC-SHA256
  (`X-Timestamp` + `X-Signature` sobre o corpo bruto, janela de 5 min, mesmo esquema da spec 003, segredo
  compartilhado de demonstração). Confere o código, o valor e se a cobrança está pendente e no prazo; paga a cobrança
  como aprovada (o `CHARGE_PAID` à plataforma é o de hoje). Idempotente pelo `endToEndId`.
- [x] **R9 — Sai o banco de dentro do Cine Demo.** O PARTNER-SIMULATOR perde `POST /checkout/charges/{id}/pix-payments`;
  o Cine Demo perde a página `/pix`, o link e as funções de Pix do `checkout-api`. A recusa de um Pix para os cenários
  de teste continua pelos controles de demonstração do simulador (`POST /demo/charges/{id}/pay`).
- [x] **R10 — App Banco Demo (Angular).** Telas: Entrar; Início (titular, saldo, "Pagar com Pix", "Extrato",
  "Adicionar saldo de demonstração"); Pix (colar código → conferir → senha → comprovante com `endToEndId`, recebedor,
  valor, data); Extrato; Sair (e saída automática ao vencer a sessão). Identidade visual própria de banco (diferente
  do CineGate e do Cine Demo), aviso "banco simulado, sem dinheiro real". Textos em `src/app/i18n/pt-BR.json`.
- [x] **R11 — Plataforma sem mudança.** ROUTER, ORDER, PARTNER-INTEGRATION e app CineGate não mudam: o app continua
  mostrando o QR e o código, e a tela do pedido muda sozinha quando o `CHARGE_PAID` chega.

## Contratos

### BANK-SIMULATOR (`http://localhost:33020`, prefixo `/bank-simulator/api`)

Todas as rotas, menos `POST /sessions`, exigem `Authorization: Bearer <token da sessão>`. Erro: `{"errorCode", "message"}`.

| Método e path | Corpo / resposta | Erros |
|---|---|---|
| `POST /sessions` | `{branch, account, password}` → `201 {token, expiresAt, holderName}` | `14001` agência, conta ou senha inválidas (401); `14002` conta bloqueada por tentativas (423) |
| `DELETE /sessions` | → `204` | `14003` sessão inválida ou vencida (401), em todas as rotas autenticadas |
| `GET /accounts/me` | → `{holderName, branch, account, balance}` | |
| `GET /accounts/me/statement?page&size` | → lista `{id, kind: PIX_OUT\|PIX_RETURN\|DEPOSIT, amount, counterparty, description, status, createdAt}`, total em `X-Total-Count` | |
| `POST /accounts/me/deposits` | `{amount}` (até R$ 1.000,00 por vez) → `201` lançamento | `14004` valor inválido (400) |
| `POST /pix/preview` | `{pixCode}` → `{receiverName, amount, expiresAt, description}` | `14010` código de Pix desconhecido (422); `14011` cobrança vencida ou já paga (409); `14012` recebedor indisponível (502) |
| `POST /pix/payments` | header `Idempotency-Key`; `{pixCode, password}` → `201 {endToEndId, status: SETTLED\|PENDING_NOTICE\|RETURNED, receiverName, amount, createdAt, returnReason?}` | `14010`, `14011`, `14012`; `14013` saldo insuficiente (422); `14014` senha errada (401, conta para o bloqueio); `14015` `Idempotency-Key` ausente (400) |

Também: `14016` alteração simultânea da conta (409, `@Version`), `14000` dados inválidos (400), `14099` erro inesperado.
O extrato traz também `returnReason` e `endToEndId`; o comprovante, `description`.

Diretório de recebedores (prefixo do código → base do recebedor), numa propriedade só:
`bank.pix.receivers=${BANK_PIX_RECEIVERS:PIX-PARTNER-SIM=http://localhost:33010/partner-simulator}` (vários separados
por vírgula).

### PARTNER-SIMULATOR

- **Novo** `POST /partner-simulator/pix/settlements` — headers `X-Timestamp` (epoch s) e `X-Signature`
  (`"sha256=" + hex(HMAC-SHA256(segredo, timestamp + "." + corpo bruto))`, o formato dos eventos da spec 003); corpo
  `{endToEndId, pixCode, amount, paidAt, payerBank}` → `200 {chargeId, status}`.
  Erros (faixa 9000): `9021` código não é de uma cobrança Pix (422), `9016` vencida (409), `9017` não pendente (409,
  salvo o mesmo `endToEndId` já aplicado → `200`), **`9024`** valor diferente do da cobrança (422), **`9025`**
  assinatura inválida ou fora da janela (401).
- **Sai** `POST /partner-simulator/checkout/charges/{chargeId}/pix-payments`.
- **Fica** `GET /partner-simulator/checkout/pix?code=` (consulta do payload pelo banco).
- Propriedade: `partner.pix.bank-secret=${PARTNER_PIX_BANK_SECRET:bank-demo-pix-secret-0001}` (igual a
  `bank.pix.receiver-secret` do banco).
- Sem coluna nova: o `endToEndId` do banco vira o `transactionId` da cobrança (o que o `CHARGE_PAID` já leva à
  plataforma), e é por ele que o aviso repetido é reconhecido.

### Banco `bank_simulator` (DDL em `database.sql`, com FK)

- `bank_accounts`: `id`, `publicId char(36)`, `branch`, `number`, `holderName`, `passwordHash`, `balance decimal(12,2)`,
  `failedAttempts`, `lockedUntil`, `version`, `createdAt`; único (`branch`, `number`).
- `bank_sessions`: `id`, `accountId` (FK), `tokenHash char(64)` único, `expiresAt`, `createdAt`.
- `bank_entries` (extrato): `id`, `publicId`, `accountId` (FK), `kind`, `amount`, `counterparty`, `description`,
  `pixCode`, `endToEndId` único nulo, `idempotencyKey`, `status`, `returnReason`, `noticeAttempts`, `nextNoticeAt`,
  `version`, `createdAt`; único (`accountId`, `idempotencyKey`).
- `scheduled_locks` (cópia do `JobLock` do ORDER).

### Frontends e scripts

- POM raiz: `<module>simulators/bank-simulator</module>` (só agregador, como os demais).
- `frontend/bank-demo` (Angular, mesma versão e estrutura do Cine Demo), porta **4400**,
  `start-app.sh [bank-demo]`; `bank.cors.allowed-origins=http://localhost:4400`.
- `env.sh`: `bank-simulator` em `EXTERNAL_SERVICES` (porta fixa 33020, `127.0.0.1`), com o jar procurado também em
  `simulators/`; init do MySQL cria o banco `bank_simulator` e o usuário `bank_simulator` (senha de demonstração
  `bank_simulator_pwd`, `GRANT` só no próprio banco), à parte do laço dos bancos `cinegate_*`.
- CI: o módulo entra no reactor; job novo `frontend-bank-demo` (`npm test` + `ng build`).

## Plano

1. **Serviço base:** módulo novo (POM, `application.properties`, erros, correlation, CORS, Clock, `JobLock`), entidades
   e repositórios, contas de demonstração na subida; testes de domínio (saldo, bloqueio, sessão).
2. **Sessão, saldo, extrato e depósito:** controllers e serviços com testes de fluxo (MockMvc, repositórios em
   memória).
3. **Pix no banco:** diretório de recebedores, cliente HTTP do recebedor (consulta e aviso assinado), `preview` e
   `payments` (idempotência, saldo, senha), devolução e job de reenvio; testes com o cliente do recebedor mockado.
4. **PARTNER-SIMULATOR:** `pix/settlements` (assinatura, validações, idempotência por `endToEndId`, `CHARGE_PAID`),
   coluna nova, saída do `pix-payments`; testes de fluxo e de assinatura. `./mvnw clean package`.
5. **Scripts e infraestrutura:** POM raiz, `env.sh`, init do MySQL, `start-app.sh`, CI; subir a plataforma e conferir.
6. **App Banco Demo:** projeto Angular, telas, i18n, testes (Vitest), `ng build`; container nginx.
7. **Cine Demo:** remover a página `/pix` e o resto do Pix; testes e build.
8. **Bruno:** reescrever `21 Partner Checkout/04` para pagar pelo banco; pasta nova `27 Bank Simulator` (login e
   bloqueio, saldo, extrato, depósito, consulta, pagamento, idempotência, saldo insuficiente, devolução com a cobrança
   vencida, assinatura inválida no cinema); Postman.
9. **Verificação ponta a ponta no navegador:** compra no app CineGate com PIX → copiar o código → pagar no Banco Demo
   → a tela do pedido muda para pago → e-mail dos ingressos no Mailpit; capturas em `evidencias/042/`.
10. **Documentação:** AGENTS/CLAUDE (serviço, porta, faixa 14000, exceção do Angular), READMEs, casos de uso (UC-0021
    e o de pagamento recusado), ESTADO-ATUAL, ROADMAP, requisitos de hardware (JVM nova, medir), diagramas pendentes.

## Critérios de aceite

- [x] Testes unitários do banco: saldo (débito, crédito, sem saldo), bloqueio por senha, sessão vencida, assinatura
  HMAC, devolução e reenvio do aviso (com o `Clock` fixo).
- [x] Testes de fluxo do banco (MockMvc, cliente do recebedor mockado): cada rota no caminho feliz e cada `errorCode`
  `14001`–`14015`; o mesmo `Idempotency-Key` não debita duas vezes.
- [x] Testes de fluxo do PARTNER-SIMULATOR: `pix/settlements` paga e dispara o `CHARGE_PAID`, repete sem duplicar,
  recusa assinatura inválida (`9025`), valor diferente (`9024`), vencida (`9016`) e já paga (`9017`); a rota
  `pix-payments` não existe mais.
- [x] `./mvnw clean package` verde (15 módulos).
- [x] Banco Demo: `npm test` e `ng build` sem avisos; Cine Demo: `npm test` e `ng build` sem a página `/pix`.
- [x] Collection Bruno completa sem falhas (com as pastas 21 e 27 novas) e Postman regenerada.
- [x] Jornada real no navegador com capturas (app CineGate → Banco Demo → pedido pago → e-mail).
- [x] Consumo medido de novo com a JVM nova (`requisitos-de-hardware.md`).

## Riscos e decisões

| Data | Decisão / risco | Motivo |
|---|---|---|
| 2026-12-09 | **D1 (do usuário)** Serviço próprio + app próprio, imitando a cadeia real (banco do usuário → cinema → plataforma), em vez de só separar a página | Pedido do usuário ao perceber que o banco simulado dentro do Cine Demo confundia os papéis |
| 2026-12-09 | **D2 (do usuário)** App do banco em **Angular**: exceção à regra de 2026-12-07 ("Angular exclusivo do Cine Demo"). A regra passa a ser: Angular nos simuladores de terceiros (Cine Demo e Banco Demo); Flutter nos frontends da plataforma | Escolha do usuário; reaproveita a estrutura, as ferramentas e a página de Pix do Cine Demo |
| 2026-12-09 | **D7 (do usuário)** Nome **BANK-SIMULATOR**, sem `cinegate`, numa pasta própria (`simulators/`) fora de `platform/`, com banco e usuário MySQL sem o prefixo `cinegate_` | Deixar claro que é algo totalmente apartado da plataforma (o banco do usuário, não um serviço do CineGate). O PARTNER-SIMULATOR continua como está (renomear e mover fica no BACKLOG, se o usuário quiser o mesmo tratamento) |
| 2026-12-09 | **D3** Banco fora do Eureka e do ROUTER, com faixa de erros própria (14000) e porta fixa 33020 | É um sistema externo à plataforma, como o simulador do cinema; a plataforma não fala com ele |
| 2026-12-09 | **D4** O aviso ao cinema leva só `payerBank`, sem nome nem CPF do pagador | No Pix real o recebedor recebe esses dados, mas não há uso para eles na demonstração; evita criar mais um caminho de dado pessoal. Se um dia o cinema precisar, entra pela ressalva da spec 026 (dado que o cliente informa direto ao parceiro) |
| 2026-12-09 | **D5** O banco descobre o recebedor por um diretório configurado pelo prefixo do código, e consulta a cobrança no recebedor antes de pagar | Faz o papel do DICT e da URL do payload do Pix dinâmico real, sem implementar o BR Code |
| 2026-12-09 | **D6** Pix recusado nos cenários de teste (`CHARGE_REFUSED`) só pelos controles de demonstração do simulador | No Pix real, o banco do pagador não "recusa" uma cobrança: ou paga, ou nada acontece e a cobrança vence |
| 2026-12-09 | Risco: mais uma JVM (15 no total) | Medir e atualizar `requisitos-de-hardware.md`; heap limitada como as demais (`JAVA_OPTS`) |
| 2026-12-09 | **D8** O `endToEndId` do banco é o `transactionId` da cobrança no simulador do cinema (sem coluna `pixEndToEndId`) | O campo já existe e já chega à plataforma no `CHARGE_PAID`; a idempotência do aviso compara o mesmo valor |
| 2026-12-09 | **D9** Os bancos de dados do banco ficam fora do laço `cinegate_*` do init do MySQL: script próprio `02-bank-simulator.sh`; as tabelas são criadas pelo serviço (`ddl-auto=update`), o `database.sql` é a referência com as FKs | Mantém o banco apartado também no MySQL compartilhado da demonstração; em volume existente roda com `docker exec -i cinegate-mysql bash < .../02-bank-simulator.sh` |
| 2026-12-09 | **D10** O valor da cobrança lido no recebedor é normalizado para 2 casas (`25.0` → `25.00`); valor inválido = código não reconhecido (`14010`) | Bug achado na jornada real: o simulador do cinema serializa `25.0`, e o débito e o log saíam com 1 casa |
| 2026-12-09 | **D11** O `service_jar` do `env.sh` procura o jar em `platform/` e em `simulators/` com `\|\| true` | Com `pipefail`, o `ls` do diretório inexistente derrubava o `start-all.sh` em silêncio (achado ao subir o banco) |

## Registro de execução

| Data | O que foi feito | Verificação |
|---|---|---|
| 2026-12-09 | PARTNER-SIMULATOR: `POST /partner-simulator/pix/settlements` (assinatura `9025`, valor `9024`, prazo `9016`, pendente `9017`, idempotente pelo `endToEndId` = `transactionId`), `ChargeService.settlePix`, `WebhookSigner.isValid`/`isWithinWindow`; sai `POST /checkout/charges/{id}/pix-payments` e o `PixPaymentRequestDto` | `CheckoutFlowTest` reescrito para o PIX (liquidação pelo banco, assinatura, valor/código/dados, vencida, cartão não liquida e rota antiga `404`); 183 testes do módulo verdes |
| 2026-12-09 | BANK-SIMULATOR (`simulators/bank-simulator`): erros 14000–14016, contas de demonstração, sessão (token só como SHA-256, 30 min, bloqueio de 3 senhas por 15 min), saldo, extrato, depósito, `ReceiverClient` (diretório pelo prefixo, consulta, aviso assinado, recusas mapeadas), `Ledger` transacional, `PixService` (idempotência, devolução, reenvio até 10 vezes), `PixNoticeJob` com `JobLock`, CORS, correlation, `database.sql` com FKs | 20 testes: `BankDomainTest`, `ReceiverClientTest` (`MockRestServiceServer`), `BankFlowTest` (MockMvc, repositórios em memória, recebedor mockado), `DemoAccountsTest`, `CorsFilterTest` |
| 2026-12-09 | Scripts e infra: POM raiz com `simulators/bank-simulator`; `env.sh` (`SIMULATORS_DIR`, `bank-simulator` em `EXTERNAL_SERVICES`, `service_jar` nas duas pastas, D11); `02-bank-simulator.sh` (banco e usuário `bank_simulator`, D9); compose `bank-demo` (:4400); `start-app.sh`/`status.sh` com o `bank-demo`; CI com o job `frontend-bank-demo` | `start-all.sh` sobe o banco em `127.0.0.1:33020`, contas criadas na subida; `start-app.sh bank-demo` responde no `/healthz` |
| 2026-12-09 | App Banco Demo (`frontend/bank-demo`, Angular 22): entrar, início com saldo e depósito, Pix (código → conferir → senha → comprovante), extrato, sair; sessão no `sessionStorage` e volta ao login com `14003`; textos no `pt-BR.json`. Cine Demo sem a página `/pix`, o link e as funções de PIX do `checkout-api` | Banco Demo: 15 testes (Vitest) e `ng build` sem avisos; Cine Demo: 41 testes e `ng build` sem avisos; containers reconstruídos |
| 2026-12-09 | Bruno: `21 Partner Checkout/04 PIX In The Bank Of The Customer` paga pelo banco (e confere `9025` e a rota antiga `404`); pasta nova `27 Bank Simulator` (sessão, conta, PIX, CORS, logout; `bankToken` no mapa `providers`); variáveis `bankSimulatorUrl`, `partnerPixUrl`, `bankAppOrigin`, `bank*` no ambiente; Postman regenerada (26 pastas, 418 requisições). Saldo insuficiente, devolução e reenvio do aviso ficam nos testes de fluxo (não há como provocá-los pela API sem controles de demonstração no banco) | Collection completa: **419 requisições / 878 asserts, 0 falhas**, sem `down -v`, com os três frontends no ar |
| 2026-12-09 | Jornada real no navegador (`evidencias/042/`): cliente novo no app CineGate → pedido com PIX (01) → Banco Demo: login (02), início (03), conferir o PIX do Cine Demo (04), Pix enviado com E2E (05), extrato (06) → pedido **PAID** no app com o ingresso e a nota (07) e e-mail "Pagamento aprovado" com o ingresso no Mailpit. Achados corrigidos: valor `25.0` do cinema normalizado para 2 casas (D10) e o `start-all.sh` que parava em silêncio (D11) | ORDER: "paid in the partner (transaction E9999999920261209…)", o E2E do banco chega à plataforma como `transactionId` |
| 2026-12-09 | `./mvnw clean package` com os 15 módulos; medição da JVM nova; documentação (AGENTS/CLAUDE, READMEs do banco, do Banco Demo, do simulador do cinema, do Cine Demo e da raiz, CASOS-DE-USO UC-0021/UC-0023, ESTADO-ATUAL, ROADMAP, requisitos de hardware, ATUALIZACOES-PENDENTES BK1–BK3) | BUILD SUCCESS, **1140 testes**, 0 falhas; BANK-SIMULATOR 333 MB de RSS, 15 JVMs 6,07 GB |
| 2026-12-10 | Correção pedida pelo usuário: o OpenAPI do BANK-SIMULATOR sai de `/bank-simulator/api-docs` para `/api-docs/bank-simulator` (`springdoc.api-docs.path`), no padrão dos demais serviços e do simulador do cinema; o Swagger UI continua em `/bank-simulator/swagger-ui` | `./mvnw -pl simulators/bank/bank-simulator clean package`: 27 testes, 0 falhas; com o banco reiniciado, `/api-docs/bank-simulator` `200`, `/bank-simulator/api-docs` `404`, o `swagger-config` aponta para a URI nova e o Swagger UI abre (`200`) |
