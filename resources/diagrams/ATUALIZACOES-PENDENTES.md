# Atualizações pendentes do diagrama

Diagrama oficial: `Platform-Architecture.png`, editável em `Platform-Architecture.drawio.png`. Os diagramas são
editados pelo usuário; este arquivo **só anota** o que mudou na plataforma e ainda não está desenhado, para a próxima
revisão.

- **Revisão base:** diagrama do commit `92432e8` (sem mudanças desde o início das implementações).
- **Comparado com:** o código e as specs 000, 001, 003, 015, 002 (fases 0 e 1), 016 e 020, em 2026-12-04.
- **Como usar:** ao concluir uma mudança que afete a arquitetura, acrescente um item aqui, com a spec de origem.
  Depois que o diagrama for atualizado, marque o item `[x]` e registre a data na seção "Histórico".

## Conclusão da verificação (2026-12-04)

A estrutura geral **continua correta**:
- os 13 serviços estão no diagrama, com os bancos, os namespaces (core, users, sales, integration, externo) e o
  registro no Eureka;
- o ROUTER continua como porta única;
- o PARTNER-INTEGRATION continua como único serviço que fala com o parceiro, e o simulador fica fora do Eureka e do
  ROUTER;
- ViaCEP e Mailpit estão representados.

O que ficou para trás é sobretudo o que veio com as specs **015** (cliente final) e **003** (callbacks internos,
conta de serviço, PIX, eventos do parceiro), além do detalhe do filtro do ROUTER. Nada no diagrama está
**errado** a ponto de induzir a um desenho de integração incorreto. Faltam atores, setas e passos.

## Itens

### Atores e entrada

- [ ] **A1 — Os "clientes" do ROUTER são quatro, não um** (specs 003 e 015). Hoje há um único nó, "Cliente
  Bruno / Postman / curl". Sugestão: um nó por tipo de acesso, cada um com o seu Access-Code e client OAuth2.

  | Tipo de acesso | Client OAuth2 | Access-Code | Grant |
  |---|---|---|---|
  | Operador | `arch_demo_client_1` | `XYZ-123` | `password` |
  | Cliente final (app) | `arch_demo_customer_app` | `APP-WEB` | `client_credentials` (anônimo) ou `password` + `refresh_token` (logado) |
  | Parceiro | `arch_demo_partner_cine_demo` | `PTN-CINE-DEMO` | — |
  | Conta interna (jobs e callbacks entre serviços) | `arch_demo_internal` | `SYS-INTERNAL` | `client_credentials` |

  - Essa conta interna não é um ator externo: pode ser uma nota junto às setas "*".
- [ ] **A2 — Cliente final (app)** (spec 015): ator novo. Faz o cadastro, aceita o termo, valida o e-mail, faz login
  e compra pela plataforma (planning: RF001/RF011).

### CINEGATE-ROUTER

- [ ] **R1 — Passos do `AccessControlRouterFilter`** (specs 003, 015 e 002/B1). O diagrama lista 4 passos; hoje são,
  em ordem:
  1. path suspeito → `50008`;
  2. `X-Partner-Code` enviado pelo cliente → `50010`; `X-Customer-Id` enviado pelo cliente → `50012`;
  3. atalhos sem autenticação: documentação, `.../arch-demo-status` e `POST .../oauth/token`;
  4. status do serviço (`50001`–`50006`), chamado em `router.status-check.base-url`, e **não** no host da requisição
     (spec 002, B1);
  5. Access-Code (tabela do router);
  6. token (`check_token`);
  7. regras:
     - token de outro client → `50014`;
     - rota `/internal/` só para Access-Code interno → `50011`;
     - `allowedRoutes` → `50009`;
     - rota de cliente sem login → `50013`;
  8. injeta `X-Partner-Code` / `X-Customer-Id`.

  Se ficar extenso, resumir em "path → headers de identidade → atalhos → status → Access-Code → token → regras de
  rota → identidade injetada" e manter o detalhe na baseline 000.
- [ ] **R2 — Banco `arch_demo_router`** (specs 003 e 015): o Access-Code agora também guarda `allowedRoutes`,
  `anonymousRoutes`, `partnerCode`, `internalAccess` e `customerAccess`. Opcional: uma nota no cilindro.

### Núcleo

- [ ] **N1 — CINEGATE-AUTHORIZATOR** (spec 015):
  - também guarda as **credenciais do cliente final** e expõe `/internal/customers` (criar, ativar, remover),
    chamado pelo USERS;
  - grant `password` do cliente com `user_name = customer:{id}`;
  - os clients `arch_demo_customer_app` e `arch_demo_internal`.

  Texto sugerido: "OAuth2: token, refresh, check_token (tokens no banco) · credenciais do cliente final
  (`/internal/customers`)".
- [ ] **N2 — CINEGATE-POSTAL-CODE**: o "→ RULES*" está certo (vai pelo ROUTER, `service.rules.url`). Nenhuma mudança
  estrutural; validação do CEP (spec 002, B6) não precisa aparecer.

### Plataforma de usuários

- [ ] **U1 — CINEGATE-USERS** (spec 015):
  - o nó mostra só "dados pessoais /users". Agora também é **dono da conta do cliente final**: `/accounts` (cadastro,
    termo de uso, validação do e-mail, reenvio, perfil `/accounts/me`);
  - **faltam as chamadas de saída** (todas via ROUTER, com a conta interna): **→ USER-ADDRESSES\*** (endereço no
    cadastro), **→ AUTHORIZATOR\*** (`/internal/customers`) e **→ MAILER\*** (e-mail de validação);
  - texto sugerido: "dados pessoais /users · conta do cliente /accounts → USER-ADDRESSES\*, AUTHORIZATOR\*,
    MAILER\*".
- [ ] **U2 — CINEGATE-MAILER**: hoje também envia o e-mail de validação de conta e os ingressos (chamado pelo USERS e
  pelo ORDER). O "→ USERS\*" continua certo.

### Vendas, Pagamentos e Notas

- [ ] **V1 — CINEGATE-ORDER** (specs 003 e 015). O "→ USERS\*, PARTNER-INTEGRATION\*, PAYMENT\*, INVOICE\*, MAILER\*"
  está certo, mas faltam:
  - **callbacks internos recebidos** (`/internal/orders/{id}/payment-events` do PAYMENT e `/internal/partner-events`
    do PARTNER-INTEGRATION);
  - o **job de reconciliação** (`OrderReconciliationJob`: expira reservas, reenvia estorno);
  - o fluxo `RESERVED → CONFIRMED → PAID | PAYMENT_PENDING → PAID`, `CANCELED`, `PAID → REFUNDED`;
  - o pedido amarrado ao `X-Customer-Id` (spec 015).
- [ ] **V2 — CINEGATE-PAYMENT** (spec 003): **cartão e PIX**. Faltam:
  - a **seta de callback → ORDER\*** (`payment-events`, conta interna);
  - o job `PixExpirationJob` e o liquidante simulado do PIX (`SimulatedPixSettler`);
  - a rota interna de estorno chamada pelo ORDER (`/internal/payments/{id}/refund`).
- [ ] **V3 — CINEGATE-INVOICE**: "notas em nome do parceiro"; uma nota por pedido (repetição → `7002`, reaproveitada
  pelo ORDER, spec 002/B3/B4). O texto atual basta; a nota sobre a repetição é opcional.
- [ ] **V4 — Setas dentro do grupo de vendas**: hoje as dependências entre os serviços aparecem só como texto
  ("→ ..."). Para o fluxo de compra, convém ao menos ORDER ↔ PAYMENT (chamada + callback) e ORDER → INVOICE,
  tracejadas, para indicar que passam pelo ROUTER.

### Integração com parceiros

- [ ] **P1 — CINEGATE-PARTNER-INTEGRATION** (spec 003). Faltam:
  - a entrada **`/partners/events`** (webhook do parceiro, HMAC);
  - o job `PartnerEventForwardJob`, que repassa os eventos ao **ORDER\*** (`/internal/partner-events`), com
    deduplicação por `partnerId` + `eventId`;
  - a seta **→ ORDER\***.
- [ ] **P2 — PARTNER-SIMULATOR**: além de sessões, assentos e reservas, tem venda e liberação na bilheteria,
  cancelamento de sessão e o job `ReservationExpirationJob`, e **emite eventos** por webhook. A seta para o ROUTER já
  tem o rótulo certo (Bearer `client_credentials` + `PTN-CINE-DEMO` + HMAC). Detalhe: localmente é HTTP, não HTTPS;
  "HTTPS" vale como intenção de produção, e pode virar "HTTP(S)".
- [ ] **P3 — Seta PARTNER-INTEGRATION → simulador**: sem rótulo. Sugestão: "X-Api-Key (saída: sessões, assentos,
  reservas)".

### Legenda e notas

- [ ] **L1 — Legenda "\*"** (spec 003). Hoje diz "repassando Authorization: Bearer e Access-Code recebidos". Agora o
  `RouterClient` repassa o token do usuário **ou** usa a **conta interna** (`arch_demo_internal` + `SYS-INTERNAL`)
  em jobs, callbacks e requisições de cliente final; as rotas `/internal/` só aceitam o Access-Code interno.
- [ ] **L2 — Legenda do fluxo**: acrescentar o fluxo do cliente final (token anônimo do app → cadastro → validação do
  e-mail → login → compra) e "o ROUTER injeta `X-Customer-Id`".
- [ ] **L3 — "sem eventos/mensageria por enquanto"**: continua verdadeiro (os eventos do parceiro são webhooks HTTP
  com retentativa por job). Pode ficar.

### Dados do comprador e LGPD (spec 016)

- [ ] **D1 — Rotas internas novas** (seta "*", conta interna `SYS-INTERNAL`):
  - ORDER → USERS `GET /internal/users/{id}/invoice-identity?orderId=` (nome + CPF da nota, só quando o cliente
    escolhe "CPF na nota");
  - PARTNER-INTEGRATION → INVOICE `GET /internal/invoices?partnerId=` (lista, CPF mascarado) e
    `GET /internal/invoices/{id}/full?partnerId=` (detalhe com o CPF completo).
- [ ] **D2 — Parceiro consulta as próprias notas pelo ROUTER:** `PTN-CINE-DEMO` → `/partners/me/invoices[/{id}]` no
  PARTNER-INTEGRATION (seta de entrada do parceiro; o PARTNER-INTEGRATION continua sem exposição direta).
- [ ] **D3 — Bancos:** `cinegate_users` e `cinegate_invoice` ganham `personal_data_access_log`; o CPF da nota fica
  cifrado no INVOICE (nota opcional junto ao banco). Cada serviço conecta com o próprio usuário MySQL
  (`cinegate_<serviço>`, `GRANT` só no próprio banco); pode virar uma nota na legenda dos bancos.

### Serviços `cinegate-<nome>` e prefixo único (spec 020)

- [ ] **S1 — Nomes dos serviços:** `SERVICE-<NOME>` → `CINEGATE-<NOME>` em todos os nós (ex.: `CINEGATE-ROUTER`,
  `CINEGATE-USERS`, `PARTNER-SIMULATOR`).
- [ ] **S2 — Prefixo único e roteamento por recurso:** todas as APIs sob `/huntercodexs/api/v1/cinegate/<recurso>`; o ROUTER
  encaminha pelo recurso (`/accounts`, `/users`, `/internal/users` → USERS; `/orders`, `/internal/orders`,
  `/internal/partner-events` → ORDER; `/partners` → PARTNER-INTEGRATION; `/payments` → PAYMENT; `/invoices` → INVOICE;
  `/addresses` → USER-ADDRESSES; `/messages` → MAILER; `/address` → POSTAL-CODE; `/check-rules` → RULES; `/oauth`,
  `/test`, `/internal/customers` → AUTHORIZATOR). Swagger em `/huntercodexs/api/v1/cinegate/docs/cinegate-<nome>/swagger-ui`.

### Nome da plataforma (spec 019)

- [ ] **N3 — Nome: ARCH DEMO → CineGate** em todo o diagrama (título, rótulos "ambiente ARCH-DEMO" etc.).
- [ ] **N4 — Identificadores:** prefixo `/huntercodexs/arch-demo/...` → `/huntercodexs/api/v1/cinegate/...` (prefixo único da spec 020); status
  `arch-demo-status` → `cinegate-status`; bancos `arch_demo_*` → `cinegate_*`; clients `arch_demo_*` → `cinegate_*`
  (inclusive o `arch_demo_internal` citado no L1); containers `cinegate-mysql`/`cinegate-mailpit`.
- [ ] **N5 — Imagens em `resources/diagrams/old/midias`** (antes `resources/midias`, movidas em 2026-12-06) com o nome antigo no conteúdo (não editadas): `cinegate-databases.png`
  (arquivo renomeado de `arch-demo-databases.png`; a imagem ainda mostra os bancos `arch_demo_*`) e as imagens da
  documentação original do README.
- Regra ao redesenhar: nenhum componente se chama "gate"; o CINEGATE-ROUTER continua "ROUTER" (API Gateway).

### CEP somente síncrono (spec 023)

- [ ] **C1 — CINEGATE-POSTAL-CODE:** a caixa diz "sync / async (webhook)"; o modo assíncrono foi removido. Sugestão:
  "ViaCEP + cache local · síncrono → RULES\*". Os webhooks (eventos) do parceiro continuam e não mudam.

### Ids públicos (spec 025)

- [ ] Onde o diagrama mostrar ids de registro (`customer:{id}`, `X-Customer-Id`, `/orders/{id}`, referências entre
  serviços), eles são o **id público UUID** (`publicId`); o id `AUTO_INCREMENT` não sai do banco de cada serviço.
  Texto sugerido na legenda: "ids expostos = UUID público (spec 025)".

### Cobrança do ingresso pelo parceiro (spec 026)

- [ ] **V5 — ORDER deixa de chamar PAYMENT e INVOICE.** O "→ USERS\*, PARTNER-INTEGRATION\*, PAYMENT\*, INVOICE\*,
  MAILER\*" passa a "→ USERS\*, PARTNER-INTEGRATION\*, MAILER\*". Somem a seta de callback PAYMENT → ORDER
  (`payment-events`, rota removida) e a rota de estorno ORDER → PAYMENT; os itens V2 (seta de callback) e V4
  (ORDER ↔ PAYMENT, ORDER → INVOICE) ficam obsoletos. PAYMENT e INVOICE continuam no diagrama, marcados "fora do
  fluxo de compra (modo `PLATFORM` / faturamento)".
- [ ] **V6 — Cobrança no parceiro.** Seta PARTNER-INTEGRATION → simulador com o rótulo de P3 acrescido de "cobrança
  (`/reservations/{code}/charge`, consulta, estorno)"; no simulador, "checkout e PIX do parceiro" e o ator
  **usuário → checkout do parceiro** (o pagamento acontece fora da plataforma; o que o usuário digita lá vai direto ao
  parceiro).
- [ ] **V7 — Eventos da cobrança.** Na seta de eventos do parceiro (ROUTER → PARTNER-INTEGRATION → ORDER), acrescentar
  `CHARGE_PAID`, `CHARGE_REFUSED`, `CHARGE_EXPIRED`, `CHARGE_REFUNDED` e `INVOICE_ISSUED`. Fluxo do pedido:
  `RESERVED → CONFIRMED → PAYMENT_PENDING → PAID`, `CANCELED`, `PAID → REFUNDED` (sem `CONFIRMED → PAID`).
- [ ] **V8 — Nota do ingresso.** A nota fiscal do ingresso é emitida pelo parceiro; a caixa do INVOICE deixa de
  aparecer como passo da compra.

### Consistência do pós-venda (spec 018)

- [ ] **V9 — Evento `INVOICE_CANCELED`.** Na seta de eventos do parceiro (V7), acrescentar `INVOICE_CANCELED` (nota
  cancelada pelo parceiro no estorno).
- [ ] **V10 — Reconciliação do ORDER.** Na nota do job (V1), além de expirar e reenviar estorno: reenvia o e-mail de
  ingressos que falhou e busca no parceiro a nota (ou o cancelamento dela) que não chegou.
- [ ] **V11 — Bloqueio dos jobs.** ORDER e PARTNER-INTEGRATION: "job numa réplica por vez (tabela `scheduled_locks`
  no próprio banco)". Opcional, como legenda geral dos jobs.
- [ ] **V12 — Horário da sessão e cancelamento pelo cliente (spec 033).** Na seta ORDER → PARTNER-INTEGRATION →
  parceiro (consulta da sessão), anotar "fim da sessão (`endsAt`)"; no ORDER, legenda "venda até 40 min antes do fim;
  depois do início, com aceite e sala ≥ 60% livre; cancelamento pago em 15 min → estorno pedido ao parceiro". Opcional.

### App do cliente final (spec 014)

- [ ] **F1 — Ator "App web do cliente (Flutter)"** no lugar do ator abstrato "cliente final" de A2: navegador em
  `localhost:4200` (`frontend/cinegate-app`) → ROUTER, com `APP-WEB`. Rótulo da seta: "HTTPS + CORS (origens de
  `router.cors.allowed-origins`)". O pagamento sai do app para o ambiente do parceiro (nova aba: checkout do cartão ou
  PIX), seta pontilhada app → simulador "checkout/PIX do parceiro" (a tela do parceiro vem na spec 034).
- [ ] **F2 — Passo 0 do ROUTER: CORS** (antes dos passos de R1). Um filtro de servlet responde o preflight (`OPTIONS` com
  `Origin`) sem Access-Code e descarta os headers CORS vindos dos serviços. Sugestão: nota "0. CORS/preflight" na caixa
  do ROUTER.
- [ ] **F3 — Rota anônima de CEP do `APP-WEB`:** o app consulta `/address` (e o POSTAL-CODE, `/check-rules`) sem login,
  para mostrar o endereço no cadastro. Opcional (nota na caixa do POSTAL-CODE ou na tabela de A1).

### Cine Demo, parceiro simulado (spec 034)

- [ ] **S1 — Ator "Cine Demo (Angular)"** junto do PARTNER-SIMULATOR (sistema externo): navegador em `localhost:4300`
  (`simulators/cinema/cine-demo`) → simulador direto (porta 33010, **fora do ROUTER**), rótulo "HTTPS + CORS
  (`partner.cors.allowed-origins`)". A seta pontilhada de F1 passa a terminar nele: app CineGate → Cine Demo
  "checkout do cartão (`checkoutUrl`)". (Desde a spec 042 o PIX não é mais pago no Cine Demo: ver BK1–BK3.)
- [ ] **S2 — Duas áreas no Cine Demo:** "checkout público (link = `chargeId`)" e "back-office do cinema (`X-Api-Key`)".
  Opcional, como nota no ator.
- [ ] **S3 — O pagamento continua chegando à plataforma só pelos eventos** (`CHARGE_PAID`/`CHARGE_REFUSED`/
  `INVOICE_ISSUED`, assinados): nenhuma seta nova entre o Cine Demo e o ROUTER, e nenhum dado do cartão entra na
  plataforma. Sugestão: reforçar na legenda de A2.

### Vitrine do app do cliente (spec 036)

- [ ] **VT1 — Segundo cinema no mesmo simulador:** o PARTNER-SIMULATOR passa a representar dois sistemas de parceiro
  (`CINE-DEMO` e `CINE-CENTRO`), escolhidos pela `X-Api-Key`. Sugestão: rótulo "1..N cinemas (inquilino pela
  `X-Api-Key`)" no ator, e a seta de eventos com "credenciais do cinema da sessão (`PTN-CINE-DEMO` /
  `PTN-CINE-CENTRO`)".
- [ ] **VT2 — Mídia dos filmes:** o navegador do app CineGate carrega o cartaz e o banner **direto do site do cinema**
  (Cine Demo, `localhost:4300/media`, com CORS), fora do ROUTER; a plataforma só repassa a URL
  (simulador → PARTNER-INTEGRATION → app). Seta pontilhada app → Cine Demo "mídia (`posterUrl`/`bannerUrl`)".
- [ ] **VT4 — Ficha do filme (R14):** o bloco `movie` da sessão vai do sistema do parceiro ao app pelo mesmo caminho
  da mídia (simulador → PARTNER-INTEGRATION → ROUTER → app); o trailer, como o banner, é carregado do site do cinema.
  Sem seta nova; opcional como nota na legenda.
- [ ] **VT3 — Endereço do cinema no PARTNER-INTEGRATION** (`GET /partners?city=&state=`) e paginação de
  `GET /orders` com `X-Total-Count`/`X-Page` expostos pelo CORS do ROUTER. Opcional, como nota.

### Spring Boot Admin (spec 038)

- [ ] **SB1 — Spring Boot Admin dentro do CINEGATE-DISCOVERY** (`/admin`, mesmo basic auth do Eureka), como no
  `spring-boot-admin-demo` do usuário: o Admin lê o registro do Eureka e consulta o actuator de cada serviço
  (`/actuator/health`, `info`, `metrics`) direto na porta da instância. Seta "Admin → actuator dos serviços" (pode ser
  uma nota no nó do discovery).
- [ ] **SB2 — Ator "Operador (navegador)" → ROUTER `/admin/**` → DISCOVERY**, sem Access-Code nem token (atalho do
  filtro, como o Swagger); também direto em `:33000/admin`. O PARTNER-SIMULATOR fica fora do painel.

### Segurança do Admin e rede local (spec 039)

- [ ] **SG1 — Operador com usuário próprio:** o ator "Operador (navegador)" do SB2 entra com o usuário do operador
  (não com a credencial do Eureka dos serviços); o `/admin` do ROUTER só de redes permitidas (`50015`). Nota no ator
  ou na seta.
- [ ] **SG2 — Serviços só na máquina local:** só o ROUTER fica exposto na rede; discovery, serviços e simulador
  escutam em `127.0.0.1` (em cluster: `NetworkPolicy`, spec 012). Nota de legenda ("só o ROUTER é alcançável de fora").

### Correlation-id (spec 040)

- [ ] **CI1 — `X-Correlation-Id` na borda:** primeiro passo do ROUTER (aceita ou gera o id, devolve em toda resposta,
  linha de acesso) e o id seguindo em todas as setas entre serviços e até o simulador. Nota de legenda.

### Encurtador de links (spec 041)

- [ ] **EL1 — Serviço CINEGATE-SHORTENER:** novo serviço no Eureka, com banco próprio (`cinegate_shortener`), na
  camada dos serviços de apoio (junto do MAILER).
- [ ] **EL2 — Setas:** USERS → ROUTER → SHORTENER (`/internal/short-links`, conta interna) para criar o link do e-mail;
  navegador do usuário → ROUTER `/s/{code}` → SHORTENER (atalho público, sem Access-Code), com o `302` de volta para o
  app. Nota de legenda: "links curtos só para o app (origens permitidas), com validade".

### Autoatendimento da conta (spec 017, etapa 1)

- [ ] **AC1 — Setas USERS → ROUTER → AUTHORIZATOR** (rotas internas, conta interna): além de criar e ativar a
  credencial, agora trocar a senha (o AUTHORIZATOR encerra as sessões no `JdbcTokenStore`), conferir a senha e trocar o
  login. Nota de legenda: "o dono da conta é o `userId`; o e-mail é só login e contato".
- [ ] **AC2 — MAILER → USERS** com o destinatário escolhido pelo tipo (`ACCOUNT_EMAIL` ou `PENDING_EMAIL`), sempre
  resolvido pelo `userId` (nenhum serviço manda e-mail para um endereço livre).

### Banco simulado do usuário (spec 042)

- [ ] **BK1 — Ator externo novo "Banco do usuário": BANK-SIMULATOR** (`simulators/bank/bank-simulator`, porta 33020, banco
  `bank_simulator`) e o app **Banco Demo** (Angular, navegador em `localhost:4400`), fora da plataforma (sem Eureka,
  sem ROUTER, sem `cinegate` no nome), no namespace dos externos, ao lado do simulador do cinema. Seta navegador →
  BANK-SIMULATOR "HTTPS + CORS (`bank.cors.allowed-origins`), sessão Bearer".
- [ ] **BK2 — Setas BANK-SIMULATOR → PARTNER-SIMULATOR:** "consulta do PIX (`GET /checkout/pix?code=`)" e "aviso de
  liquidação assinado (`POST /pix/settlements`, HMAC `X-Timestamp`/`X-Signature`)". Nenhuma seta entre o banco e a
  plataforma: o pagamento chega à plataforma só pelo `CHARGE_PAID` do cinema (cadeia real: usuário → banco → cinema →
  plataforma → usuário).
- [ ] **BK3 — Seta pontilhada do usuário:** app CineGate (copia o código PIX) → Banco Demo (paga). Sai a seta "PIX no
  banco simulado" do Cine Demo (S1).

### Cartão de débito pelo banco do usuário (spec 043)

- [ ] **DB1 — Seta PARTNER-SIMULATOR → BANK-SIMULATOR:** "autorização e estorno do débito
  (`POST /bank-simulator/card/authorizations` e `.../{code}/refunds`, lojista assinado com HMAC `X-Merchant-Id`/
  `X-Timestamp`/`X-Signature`; banco achado pelo BIN)". Continua sem seta entre o banco e a plataforma.
- [ ] **DB2 — Seta pontilhada do usuário:** Banco Demo (gera o cartão virtual) → checkout do Cine Demo (digita o cartão
  de débito). A legenda do checkout passa a "cartão de crédito ou débito".

### Simuladores apartados da plataforma (spec 044)

- [ ] **SR1 — Rótulo do simulador do cinema:** `CINEGATE-PARTNER-SIMULATOR` → **PARTNER-SIMULATOR** (sem `cinegate`;
  banco `partner_simulator`), desenhado como os demais terceiros, fora do contorno da plataforma, agrupado com o Cine
  Demo ("Cinema (terceiro simulado)"), do mesmo modo que o BANK-SIMULATOR e o Banco Demo ("Banco do usuário"). Setas,
  portas e rotas não mudam.

## Histórico

| Data | O que foi anotado / atualizado |
|---|---|
| 2026-12-09 | Spec 044: item SR1 (PARTNER-SIMULATOR sem `cinegate`, agrupado com o Cine Demo como terceiro); diagrama não alterado |
| 2026-12-09 | Spec 043: itens DB1–DB2 (autorização e estorno do débito do cinema no banco do usuário; cartão virtual no Banco Demo); diagrama não alterado |
| 2026-12-09 | Spec 042: itens BK1–BK3 (banco do usuário BANK-SIMULATOR e app Banco Demo, fora da plataforma; aviso assinado ao cinema) e ajuste em S1; diagrama não alterado |
| 2026-12-09 | Spec 017 (etapa 1): itens AC1–AC2 (rotas internas de senha e login no AUTHORIZATOR; destinatário do MAILER); diagrama não alterado |
| 2026-12-09 | Spec 041: itens EL1–EL2 (serviço CINEGATE-SHORTENER e as setas do link curto); diagrama não alterado |
| 2026-12-08 | Spec 040: item CI1 (correlation-id na borda e nas chamadas); diagrama não alterado |
| 2026-12-08 | Spec 039: itens SG1–SG2 (usuário do operador e rede do `/admin`; serviços só na máquina local); diagrama não alterado |
| 2026-12-08 | Spec 038: itens SB1–SB2 (Spring Boot Admin no discovery, acesso pelo ROUTER em `/admin`); diagrama não alterado |
| 2026-12-07 | Spec 036: itens VT1–VT3 (2º cinema no simulador, mídia carregada do site do cinema, endereço do cinema e pedidos paginados); diagrama não alterado |
| 2026-12-07 | Spec 034: itens S1–S3 (Cine Demo em Angular, checkout público e back-office, fora do ROUTER); diagrama não alterado |
| 2026-12-07 | Spec 014: itens F1–F3 (app web do cliente, CORS no ROUTER, CEP anônimo do app); diagrama não alterado |
| 2026-12-06 | Spec 033: item V12 (fim da sessão, venda com o filme começado, cancelamento pelo cliente); diagrama não alterado |
| 2026-12-06 | Spec 018: itens V9–V11 (evento `INVOICE_CANCELED`, reconciliação do pós-venda, bloqueio dos jobs); diagrama não alterado |
| 2026-12-06 | Spec 026: itens V5–V8 (cobrança pelo parceiro; ORDER sem PAYMENT/INVOICE); diagrama não alterado |
| 2026-12-06 | Spec 023: item C1 (CEP somente síncrono); diagrama não alterado |
| 2026-12-04 | Spec 019: itens N3–N5 (renomeação para CineGate); diagrama e imagens não alterados |
| 2026-12-04 | Verificação do diagrama do commit `92432e8` contra as specs 003, 015 e 002 (fases 0 e 1): itens A1–L3 anotados; diagrama não alterado (pedido do usuário) |
