# 015 — Contas do cliente final

- **Status:** concluida (aprovada e concluída em 2026-12-03; entregue em 6 fases)
- **Data:** 2026-12-03
- **Origem:** RF001 (compra online pelo cliente), RF011 / IMPL015 (autenticação de usuários e segurança); fluxos
  "sem conta → criar conta" e "não logado → login" do diagrama de compra (spec 003)
- **Serviços afetados:** SERVICE-AUTHORIZATOR, SERVICE-ROUTER, SERVICE-USERS, SERVICE-ORDER (SERVICE-USER-ADDRESSES e
  SERVICE-MAILER só como chamados, sem mudança)
- **Depende de:** 003 (concluída). Não depende da 006 (JWT): continua o OAuth2 legado com `JdbcTokenStore`.

## Contexto

Hoje quem compra é identificado por um `userId` enviado no corpo do pedido. O token vem de um **operador**
(`OAUTH2DEMO_USER`, grant `password`, Access-Code `XYZ-123`), que age em nome de qualquer usuário. Não existe o
cliente final como identidade:

1. **Sem conta própria.** O cadastro (`POST /users`) é um CRUD de operador: não tem senha, termo de uso nem
   validação de e-mail.
2. **Sem login do cliente.** O AUTHORIZATOR só autentica operadores (`operator_authorizator`).
3. **Sem identidade propagada.** O ROUTER valida o token (`check_token`), mas não informa ao serviço *quem* é o
   usuário. Também não confere se o token pertence ao client do Access-Code: um token de qualquer client passa com
   qualquer Access-Code.
4. **Sem posse do pedido.** Qualquer token lê, paga ou cancela o pedido de qualquer usuário.

O diagrama de compra pede:
- criar conta com dados básicos, CEP, dados pessoais, aceite do termo de uso e validação por e-mail;
- login do cliente final;
- quem não tem conta é levado a criá-la, e quem não está logado é levado ao login antes de comprar.

## Escopo

- Dentro:
  - Cadastro do cliente: dados básicos, CPF, CEP + número (endereço completado pelo POSTAL-CODE), senha e aceite do
    termo de uso vigente.
  - Validação de e-mail por token enviado pelo MAILER, com reenvio.
  - Login do cliente (`password` + `refresh_token`) num client OAuth2 próprio do app, com bloqueio temporário por
    tentativas erradas.
  - Token anônimo do app (`client_credentials`), limitado às rotas públicas: termo, cadastro, validação e consulta de
    sessões.
  - ROUTER:
    - confere que o token pertence ao client do Access-Code;
    - injeta `X-Customer-Id` (e rejeita esse header vindo do cliente);
    - exige login fora das rotas públicas.
  - `GET/PUT /accounts/me` (dados do próprio cliente).
  - ORDER:
    - pedido do cliente logado usa o `userId` do token;
    - só o dono vê e altera o pedido;
    - as chamadas internas usam a conta de serviço.
  - Testes unitários e de fluxo, collection Bruno (nova pasta), documentação.
- Fora (vai para o `BACKLOG.md`):
  - recuperação e troca de senha;
  - exclusão da conta (LGPD) e exportação de dados;
  - gestão de endereços e histórico de pagamentos/notas pelo próprio cliente;
  - login social;
  - MFA;
  - captcha no cadastro;
  - JWT (spec 006);
  - frontend (spec 014).

## Fluxo-alvo

```text
App (sem login)                       ROUTER (APP-WEB)                 Serviços
 1. token anônimo (client_credentials) ─────────────────────────────▶ AUTHORIZATOR
 2. GET  /accounts/terms                rota pública ───────────────▶ USERS
 3. POST /accounts/sign-up              rota pública ───────────────▶ USERS ─▶ USER-ADDRESSES (CEP via POSTAL-CODE)
                                                                           ├▶ AUTHORIZATOR /internal/customers (PENDING)
                                                                           └▶ MAILER (e-mail com o token de validação)
 4. POST /accounts/verification {token} rota pública ───────────────▶ USERS ─▶ AUTHORIZATOR /internal/customers/{id}/activate
 5. login: grant password (e-mail + senha) ─────────────────────────▶ AUTHORIZATOR (customer:{userId})
 6. POST /orders (Bearer do cliente)    injeta X-Customer-Id ────────▶ ORDER (userId = cliente; chamadas internas com SYS-INTERNAL)
```

Fluxos do diagrama, do lado do backend:
- **Não logado → login:** token anônimo numa rota de cliente (ex.: `POST /orders`) → ROUTER 401 `50013`. O app leva
  o cliente ao login.
- **Sem conta → criar conta:** login com e-mail desconhecido → `invalid_grant`. O app oferece o cadastro.
- **Conta não validada:** login → `invalid_grant` com a mensagem "account not verified". O app oferece o reenvio.

## Requisitos

### AUTHORIZATOR — credenciais e login do cliente
- [x] R1 — Tabela `customer_credentials` (`userId` único, `email` único, `password` BCrypt, `status`
  `PENDING_VERIFICATION|ACTIVE|LOCKED`, `failedAttempts`, `lockedUntil`, `createdAt`, `updatedAt`). Senha nunca é
  devolvida nem registrada em log.
- [x] R2 — Rotas internas (só `SYS-INTERNAL`, via ROUTER):
  - `POST /internal/customers` cria a credencial `PENDING_VERIFICATION`; e-mail ou `userId` já existente → 409;
  - `POST /internal/customers/{userId}/activate` ativa a credencial e é idempotente;
  - `DELETE /internal/customers/{userId}` serve para a compensação do cadastro.
- [x] R3 — Client `arch_demo_customer_app` com scope `customer` e grants `password`, `refresh_token` e
  `client_credentials`. No grant `password` desse client, a autenticação usa `customer_credentials` (login = e-mail);
  nos demais clients continua `operator_authorizator`.
- [x] R4 — Principal do cliente = `customer:{userId}` (vira o `user_name` do `check_token`), com a autoridade
  `ROLE_CUSTOMER`. O `refresh_token` recarrega o cliente pelo `userId`; credencial bloqueada ou removida invalida o
  refresh.
- [x] R5 — Conta `PENDING_VERIFICATION` não loga: `invalid_grant` "account not verified".
- [x] R6 — Bloqueio por tentativas: 5 senhas erradas (`auth.customer.max-failed-attempts`) bloqueiam por 15 min
  (`auth.customer.lock-minutes`). Sucesso zera o contador.

### ROUTER — identidade do cliente
- [x] R7 — O ROUTER lê `client_id` e `user_name` da resposta do `check_token`. Se o `client_id` não for o client do
  Access-Code (extraído do `basicAuth`), responde 401 `50014`.
- [x] R8 — Novas colunas em `access_control_router`:
  - `customerAccess` (bool): só com ela o ROUTER injeta `X-Customer-Id` (vindo de `user_name = customer:{id}`);
  - `anonymousRoutes` (prefixos): as únicas rotas aceitas com token sem cliente nesse Access-Code; nas outras, 401
    `50013`.
- [x] R9 — `X-Customer-Id` enviado pelo cliente → 400 `50012` (mesma regra do `X-Partner-Code`).
- [x] R10 — Seed do Access-Code `APP-WEB`:
  - client `arch_demo_customer_app`, `customerAccess=1`;
  - `allowedRoutes` = `/service-users/api/accounts/`, `/service-partner-integration/api/partners$`,
    `/service-partner-integration/api/partners/*/showtimes`, `/service-order/api/orders`;
  - `anonymousRoutes` = `/service-users/api/accounts/terms`, `/accounts/sign-up`, `/accounts/verification`,
    `/service-partner-integration/api/partners$`, `/service-partner-integration/api/partners/*/showtimes`.

  Em todos os casos, prefixo completo `/huntercodexs/arch-demo/...`. Nos padrões de rota, `*` vale por um segmento e
  `$` no fim exige o path exato (fase 2: o prefixo `/partners` liberaria a confirmação e a liberação de reservas).
  Rota Zuul nova para `/service-authorizator/api/internal/**`.

### USERS — conta do cliente
- [x] R11 — `users` ganha:
  - `status` (`PENDING_VERIFICATION|ACTIVE`; padrão `ACTIVE` para os criados pelo CRUD de operador);
  - `document` (CPF, único, value object `Cpf` com dígitos verificadores);
  - `termsVersion`, `termsAcceptedAt`, `emailVerifiedAt`.

  O CRUD de operador continua igual.
- [x] R12 — `GET /accounts/terms` devolve a versão vigente e o texto. Versão em `users.terms.version`; texto em
  `src/main/resources/terms/terms-<versao>.md`.
- [x] R13 — `POST /accounts/sign-up`:
  - valida os dados;
  - exige `acceptedTermsVersion` igual à vigente (422 `2003`);
  - exige e-mail e CPF livres (409 `2002`/`2004`);
  - senha com no mínimo 8 caracteres, letras e dígitos (400 `2000`).

  Em seguida orquestra, com a conta de serviço:
  1. cria o usuário `PENDING_VERIFICATION`;
  2. cria o endereço no USER-ADDRESSES;
  3. cria a credencial no AUTHORIZATOR;
  4. gera o token de validação e o envia pelo MAILER.

  Responde 201 `{userId, email, status}`.
- [x] R14 — Compensação do cadastro:
  - falha no endereço ou na credencial → remove o que já foi criado (usuário, endereço) e responde com o erro
    (CEP inválido → 422 `2007`; serviço fora → 502 `2008`);
  - falha só no e-mail → a conta fica criada e o reenvio resolve.
- [x] R15 — Token de validação:
  - 32 bytes aleatórios (url-safe), guardado só como SHA-256 em `user_email_verifications`;
  - validade de 24 h (`users.verification.ttl-hours`);
  - uso único; um reenvio invalida os tokens anteriores.
- [x] R16 — `POST /accounts/verification {token}`:
  - marca `emailVerifiedAt` e `ACTIVE`, e ativa a credencial;
  - token inválido, vencido ou usado → 400 `2005`;
  - conta já ativa → 409 `2006`.

  `POST /accounts/verification/resend {email}` sempre responde 202 (não revela se o e-mail existe) e só envia para
  conta pendente, com no máximo 1 envio por minuto por conta.
- [x] R17 — `GET /accounts/me` e `PUT /accounts/me` (nome, telefone, data de nascimento) usam o `X-Customer-Id`.
  Sem o header → 401 `2009`. O e-mail e o CPF não mudam aqui.

### ORDER — compra pelo cliente logado
- [x] R18 — Com `X-Customer-Id`, o `POST /orders` usa esse id como `userId`:
  - `userId` no corpo passa a ser opcional;
  - `userId` diferente do token → 403 `5021`;
  - sem `X-Customer-Id`, o `userId` continua obrigatório (fluxo de operador inalterado).
- [x] R19 — Com `X-Customer-Id`, `GET /orders` lista só os pedidos do cliente. As rotas `GET /orders/{id}`,
  `/tickets`, `/confirm`, `/pay` e `/cancel` em pedido de outro cliente → 404 `5001` (não revela a existência).
- [x] R20 — Em requisição de cliente, as chamadas do ORDER a USERS, PARTNER-INTEGRATION, PAYMENT e INVOICE usam a
  conta de serviço (`exchangeInternal`): o Access-Code `APP-WEB` só alcança as rotas de entrada.

## Contratos

### AUTHORIZATOR (`/huntercodexs/arch-demo/service-authorizator/api`)
| Método e path | Corpo / resposta | Erros |
|---|---|---|
| `POST /internal/customers` | `{userId, email, password}` → 201 `{userId, email, status}` | `10000` dados inválidos (400), `10001` credencial já existe (409) |
| `POST /internal/customers/{userId}/activate` | — → 200 `{userId, email, status: ACTIVE}` | `10002` não encontrada (404) |
| `DELETE /internal/customers/{userId}` | — → 204 (também se não existir) | — |
| `POST .../rest/oauth/v1/oauth/token` | `grant_type=password&username=<email>&password=...` com basic do `arch_demo_customer_app` | `invalid_grant` (OAuth2 padrão) |

Faixa nova: **AUTHORIZATOR 10000–10099**, só nas rotas internas (formato `{"errorCode","message"}`; o endpoint OAuth2
mantém o formato padrão). Próximo serviço: 11000–11099.

### ROUTER
- Códigos novos:
  - `50012` `X-Customer-Id` enviado pelo cliente (400);
  - `50013` rota exige login do cliente (401);
  - `50014` token não pertence ao client do Access-Code (401).
- `access_control_router`: `customerAccess tinyint(1) default 0`, `anonymousRoutes varchar(1000) null`.
- Padrões de rota (`allowedRoutes` e `anonymousRoutes`): prefixo por segmentos inteiros, `*` = um segmento qualquer,
  `$` no fim = path exato (ex.: `.../partners$`, `.../partners/*/showtimes`).
- Header injetado: `X-Customer-Id: <userId>`, só em Access-Code com `customerAccess=1` e token de cliente.
- Rota Zuul `service-authorizator-internal`: `/huntercodexs/arch-demo/service-authorizator/api/internal/**`.

### USERS (`/huntercodexs/arch-demo/service-users/api`)
| Método e path | Corpo / resposta |
|---|---|
| `GET /accounts/terms` | → `{version, content}` |
| `POST /accounts/sign-up` | `{name, email, password, document, phone?, birthDate?, postalCode, number, complement?, acceptedTermsVersion}` → 201 `{userId, email, status: PENDING_VERIFICATION}` |
| `POST /accounts/verification` | `{token}` → 200 `{userId, email, status: ACTIVE}` |
| `POST /accounts/verification/resend` | `{email}` → 202 |
| `GET /accounts/me` / `PUT /accounts/me` | `{name, phone?, birthDate?}` → dados do cliente (sem senha) |

Erros novos:
- `2003` termo não aceito ou versão diferente (422);
- `2004` CPF já cadastrado (409);
- `2005` token de validação inválido (400);
- `2006` conta já validada (409);
- `2007` endereço recusado (422);
- `2008` falha num serviço do cadastro (502);
- `2009` requisição sem cliente logado (401).

Tabela nova `user_email_verifications` (`id`, `userId`, `tokenHash` char(64) único, `expiresAt`, `usedAt`,
`createdAt`). Propriedades novas: `users.terms.version`, `users.verification.ttl-hours`,
`users.verification.resend-interval-seconds`, além das `INTERNAL_*` da conta de serviço (como no ORDER).

### ORDER
- `OrderRequestDto.userId` opcional; erro novo `5021` cliente diferente do pedido (403).
- Header lido: `X-Customer-Id`.

### Seeds
- AUTHORIZATOR: client 5 `arch_demo_customer_app`, secret de demonstração no padrão existente, scope `customer`.
- ROUTER: Access-Code 5 `APP-WEB`.
- Ambiente Bruno: `appAccessCode`, `appClientId`, `appClientSecret`.

## Plano

1. **AUTHORIZATOR:**
   - entidade, repositório e serviço de `customer_credentials` (BCrypt, bloqueio);
   - rotas internas com `config/error` (faixa 10000);
   - scope `customer` no `CustomClientDetailsService`;
   - autenticação por scope no `CustomAuthenticationService`;
   - `customer:{id}` no `CustomOperatorDetailsService` (refresh);
   - seed do client;
   - testes.

   Arquivos CRLF: preservar.
2. **ROUTER:**
   - leitura de `client_id`/`user_name` do `check_token` (`50014`);
   - colunas `customerAccess`/`anonymousRoutes`;
   - injeção de `X-Customer-Id`, `50012` e `50013`;
   - rota Zuul interna do AUTHORIZATOR;
   - seed `APP-WEB`;
   - testes do filtro.
3. **USERS, modelo:**
   - colunas novas, `Cpf`, `AccountStatus`;
   - `user_email_verifications`;
   - termo de uso (`GET /accounts/terms`);
   - testes.
4. **USERS, cadastro:**
   - `RouterClient` + `InternalTokenProvider` (como no ORDER);
   - clients de USER-ADDRESSES, AUTHORIZATOR e MAILER;
   - `POST /accounts/sign-up` com compensação;
   - validação e reenvio;
   - `GET/PUT /accounts/me`;
   - testes unitários e de fluxo.
5. **ORDER:** `X-Customer-Id` no controller e no service (dono, `5021`, listagem filtrada, `exchangeInternal` em
   requisição de cliente), testes.
6. **Collections e documentação:**
   - nova pasta Bruno `16 Customer Account`:
     - token anônimo;
     - termo;
     - cadastro;
     - leitura do token no Mailpit (API `:8025`);
     - validação;
     - login;
     - compra com cartão;
     - pedidos próprios;
     - pedido alheio 404;
     - pedido anônimo `50013`;
     - `X-Customer-Id` forjado `50012`;
     - token de outro client `50014`;
     - limpeza;
   - Postman regenerada;
   - README, AGENTS, baseline 000, `ESTADO-ATUAL`, `ROADMAP`, BACKLOG;
   - execução ponta a ponta com a plataforma no ar.

## Critérios de aceite

- [x] Testes unitários:
  - credencial (hash, bloqueio, ativação);
  - autenticação por scope;
  - refresh do cliente;
  - `Cpf`;
  - política de senha;
  - token de validação (hash, validade, uso único, reenvio);
  - orquestração do cadastro com compensação em cada passo;
  - regras do filtro do ROUTER (`50012`/`50013`/`50014`, injeção do header).
- [x] Testes de fluxo (MockMvc):
  - rotas internas do AUTHORIZATOR;
  - `/accounts/*` (caminho feliz e os `errorCode` novos; o `2007` é coberto nos testes do serviço e dos clients);
  - ORDER com e sem `X-Customer-Id` (dono, `5021`, 404 de pedido alheio, lista filtrada).
- [x] O fluxo de operador continua igual: collection 01–15 sem mudanças nos asserts existentes (01–13 e 15 verdes; a
  14 depende de `down -v`, não refeito).
- [x] `./mvnw clean package` verde.
- [x] Collection Bruno atualizada (pasta 16) e Postman regenerada; execução manual ponta a ponta: cadastro → e-mail →
  validação → login → compra → bloqueios (o bloqueio por senhas erradas foi conferido no AUTHORIZATOR real na fase 1;
  não entrou na collection para não travar a conta do run).

## Riscos e decisões

| Data | Decisão / risco | Motivo |
|---|---|---|
| 2026-12-03 | Proposta: **sem serviço novo**. O USERS é dono da conta (dados, termo, validação) e o AUTHORIZATOR é dono da credencial e do login | o AUTHORIZATOR já autentica e emite tokens; o USERS já tem os dados pessoais. Um SERVICE-ACCOUNTS seria a 14ª JVM (memória limitada) só para orquestrar |
| 2026-12-03 | Proposta: identidade no token = `customer:{userId}` e o ROUTER injeta `X-Customer-Id` | segue o padrão do `X-Partner-Code`; os serviços não consultam o AUTHORIZATOR nem dependem do e-mail |
| 2026-12-03 | Proposta: login bloqueado até validar o e-mail | assim o ORDER não precisa checar a validação; todo token de cliente é de conta ativa |
| 2026-12-03 | Proposta: o ROUTER passa a exigir que o token seja do client do Access-Code (`50014`) | hoje um token do app com `XYZ-123` ganharia poderes de operador |
| 2026-12-03 | Proposta: CPF obrigatório no cadastro | é dado pessoal pedido no diagrama e base para meia-entrada e nota em nome do cliente (comprovação no BACKLOG) |
| 2026-12-03 | Fase 2: **resolvido em parte**. O prefixo `.../api/partners` previsto no R10 liberava ao app (até anônimo) `POST /partners/{id}/reservations/{code}/confirm` e `/release`. Os padrões de rota ganharam `*` (um segmento) e `$` (path exato), e o `APP-WEB` alcança só `.../partners$` e `.../partners/*/showtimes`. Restrição por método HTTP → BACKLOG | sem isso, qualquer app liberaria assentos de pedidos alheios. Os padrões antigos (prefixos) continuam valendo igual |
| 2026-12-03 | Fase 2: token de cliente (`customer:`) só é aceito em Access-Code com `customerAccess=1`, mesmo que o client coincida (`50014`); Access-Code interno nunca recebe `X-Customer-Id` | um Access-Code mal configurado com o client do app não dá ao cliente poderes de operador |
| 2026-12-03 | Fase 2: o `RulesService` do POSTAL-CODE repassa o `Access-Code` recebido (o configurado, `XYZ-123`, vira fallback) | com o `50014`, a conta interna (`SYS-INTERNAL`) chamando USER-ADDRESSES → POSTAL-CODE → RULES seria barrada, e o cadastro da fase 4 depende desse caminho |
| 2026-12-03 | Fase 2: efeito colateral do `50014`: um token de `arch_demo_client_1` com `XYZ-456` (client 2), que antes passava, agora é recusado | é exatamente a regra do R7; a collection Bruno usa sempre o par `XYZ-123` + client 1 |
| — | Risco (original): `allowedRoutes`/`anonymousRoutes` são por prefixo, sem método HTTP. Rotas públicas ficam em paths próprios (`/accounts/sign-up`, `/accounts/verification`, `/accounts/terms`), que não são prefixo de `/accounts/me` | evitar liberar rota de cliente ao anônimo |
| 2026-12-03 | Fase 1: **plano A confirmado**. O client do grant `password` vem do `SecurityContext` (`CustomerClientResolver`), conferido no AUTHORIZATOR real: login do cliente, refresh, `check_token` com `user_name = customer:{id}`, e as negações cruzadas (cliente no client de operador e operador no client do app) | o plano B (prefixo no username) não foi necessário |
| 2026-12-03 | Fase 1: o bloqueio temporário fica em `lockedUntil`, e o `status` só tem `PENDING_VERIFICATION`/`ACTIVE` (o `LOCKED` do R1 saiu) | um status de bloqueio precisaria de job para destravar; com a data, o desbloqueio é automático. O refresh de conta bloqueada falha ("User account is locked") |
| 2026-12-03 | Fase 1: o `invalid_grant` diferencia "Not Found Customer", "Invalid Credentials", "account not verified" e "account locked" | é o que permite ao app seguir o fluxo "sem conta → criar conta" do diagrama; em troca revela se o e-mail tem conta (o cadastro já revela, com o `2002`). Mensagem única + limite por IP → BACKLOG |
| 2026-12-03 | Fase 1: o handler de erros do AUTHORIZATOR vale só para o `InternalCustomerController` (`assignableTypes`) | os endpoints OAuth2 mantêm o formato padrão (`error`/`error_description`) |
| — | Risco: bancos criados antes da spec precisam dos seeds novos (client 5 e Access-Code 5, com as colunas `customerAccess`/`anonymousRoutes`) | mesmo procedimento da 003, documentado no README |
| 2026-12-03 | Fase 3: o ALTER em `users` **não** é necessário: o Hibernate (`ddl-auto=update`) criou as colunas novas, o índice único de `document` e a tabela `user_email_verifications` no banco local, e os usuários existentes ficaram `ACTIVE` pelo default da coluna | conferido subindo o USERS avulso contra o MySQL local |
| 2026-12-03 | Fase 3: `status` e os campos da conta sem setter (`UserEntity.pendingCustomer`, `verifyEmail`); `UserResponseDto` ganha `status` (aditivo; o CRUD de operador continua igual). O CPF não aparece na resposta do CRUD e o `toString` do `Cpf` é mascarado | entidades sem setter de status (convenção) e menos dado pessoal exposto |
| 2026-12-03 | Fase 3: token de validação como value object `VerificationToken` (43 caracteres url-safe; só o SHA-256 vai ao banco; `toString` oculto) e `TermsService` que falha na subida se o arquivo do termo vigente não existir | sem termo não há cadastro; o token nunca vai para log |
| — | Risco: usuário removido pelo CRUD de operador fica com a credencial no AUTHORIZATOR | o `DELETE /users/{id}` passa a chamar o `DELETE /internal/customers/{id}` (best effort, com log) |
| 2026-12-03 | Fase 4: o `DELETE /users/{id}` só chama o AUTHORIZATOR para quem tem CPF (cadastro pelo app) | os usuários do CRUD de operador nunca têm credencial; evita uma chamada remota a cada remoção |
| 2026-12-03 | Fase 4: o cadastro é uma saga sem transação distribuída. Cada passo é gravado na hora, porque USER-ADDRESSES e MAILER leem o usuário de volta no USERS (`GET /users/{id}`). Falha no endereço → remove o usuário; falha na credencial → remove endereço e usuário; falha só no e-mail → a conta fica e o reenvio resolve. Credencial já existente no AUTHORIZATOR (`10001`) vira `2002` | mesmo modelo de compensação da spec 003, sem mensageria |
| 2026-12-03 | Fase 4: na validação, a credencial é ativada **antes** de gravar a conta como `ACTIVE`. Se o AUTHORIZATOR falhar, nada muda no USERS e o mesmo token pode ser usado de novo (a ativação é idempotente) | evita conta `ACTIVE` que não consegue logar |
| 2026-12-03 | Fase 4: o e-mail de validação traz o link (`users.verification.link` + token) e a linha `Token: <valor>` | o app pode abrir pelo link ou o cliente digita o código; a collection (fase 6) lê a linha pela API do Mailpit |
| 2026-12-03 | Fase 4: conta pendente sem e-mail de validação válido não tem outro caminho além do reenvio, e o reenvio dentro do intervalo é ignorado em silêncio (202) | não revela se o e-mail existe e limita o envio por conta |
| 2026-12-03 | Fase 5: o R20 fica no `RouterClient` do ORDER: com `X-Customer-Id` na requisição atual, o `exchange` usa a conta interna em vez de repassar o token do app | uma regra só para todas as chamadas (USERS, PARTNER-INTEGRATION, PAYMENT, INVOICE, MAILER), sem mexer nos clients; um client novo já nasce seguro |
| 2026-12-03 | Fase 5: com `X-Customer-Id`, o filtro `?userId=` do `GET /orders` é ignorado (o cliente vê só os dele); `X-Customer-Id` malformado → 400 `5000` | o header só vem do ROUTER, que já valida o formato; a regra evita listar pedidos alheios |
| 2026-12-03 | Fase 5: os métodos antigos do `OrderService` (sem cliente) continuam e delegam com `customer = null` | os callbacks internos, a reconciliação e os testes existentes não mudam |
| 2026-12-03 | Fase 6: a pasta 16 é autossuficiente, exceto pelo token de operador da pasta 01 (listar um pedido alheio e remover o cliente no fim). Assentos nas fileiras A/B e a primeira sessão do parceiro, que as outras pastas não usam/cancelam. O token de validação é lido pela API do Mailpit (`mailpitUrl`) | a collection roda inteira em sequência e a pasta pode ser repetida |

## Registro de execução

| Data | O que foi feito | Verificação |
|---|---|---|
| 2026-12-03 | Spec escrita (rascunho) a partir do código do AUTHORIZATOR (OAuth2 legado, `operator_authorizator`), do ROUTER (`AccessControlRouterFilter`, `check_token`), do USERS (CRUD) e do ORDER (`userId` no corpo) | aguardando aprovação |
| 2026-12-03 | **Fase 1 — AUTHORIZATOR.** Pacote `customer/`: `CustomerCredentialEntity` (`customer_credentials`, BCrypt, `pending`/`activate`/`registerFailure`/`registerSuccess`, principal `customer:{userId}`), `CustomerCredentialRepository`, `CustomerCredentialService` (criar, ativar idempotente, remover, autenticar com bloqueio, recarregar no refresh), `CustomerClientResolver` (scope `customer` do client autenticado) e `InternalCustomerController` (`POST /internal/customers`, `POST /internal/customers/{userId}/activate`, `DELETE /internal/customers/{userId}`, status `/internal/**/arch-demo-status`). `config/error` (faixa 10000–10099) e `ClockConfig`. Editados com CRLF preservado: `CustomAuthenticationService` (desvio para o cliente), `CustomOperatorDetailsService` (`customer:` no refresh), `CustomClientDetailsService` (scope `customer`: `password`, `refresh_token`, `client_credentials`), `application.properties` (`auth.customer.*`). `database.sql`: client 5 `arch_demo_customer_app` e DDL de `customer_credentials` | `./mvnw clean package`: BUILD SUCCESS, 63 classes / 362 testes (AUTHORIZATOR: 44, dos quais 32 novos). AUTHORIZATOR real (jar avulso na porta 33998 + MySQL local; client 5 inserido no banco): criar → 201 `PENDING_VERIFICATION`; repetido → `10001`; login pendente → `account not verified`; ativar → `ACTIVE`; login → token com scope `customer`; `check_token` → `user_name: customer:990001`, `ROLE_CUSTOMER`, `client_id: arch_demo_customer_app`; refresh OK; token anônimo sem `user_name`; cliente no client de operador e operador no client do app → `invalid_grant`; operador continua logando; 5 senhas erradas → `account locked` (também com a senha certa) e o refresh falha; status `alive`; remover → 204 |
| 2026-12-03 | **Fase 2 — ROUTER.** `CheckTokenResult` (resultado do `check_token`: código, `client_id`, `user_name`, `customerId()` só para `customer:{1-19 dígitos}`). `AccessControlRouterFilter`: `X-Customer-Id` do cliente → `50012`; depois do token válido, `accessError` (client do token ≠ client do `basicAuth`, ou token de cliente em Access-Code sem `customerAccess` → `50014`; regras de rota `50011`/`50009`; anônimo fora das `anonymousRoutes` → `50013`) e injeção de `X-Customer-Id`. `AccessControlRouterEntity`: `customerAccess`, `anonymousRoutes`, `clientId()` e padrões de rota com `*`/`$` (`matchesAny`). `RouterMessagesSetup`: `50012`–`50014`. `application.properties` (CRLF preservado): rota Zuul `service-authorizator-internal`. `database.sql`: colunas novas e Access-Code 5 `APP-WEB`. POSTAL-CODE: `RulesService.accessCodeOf` (repassa o Access-Code recebido) | `./mvnw clean package`: BUILD SUCCESS, 386 testes (ROUTER: 35, dos quais 22 novos, inclusive o fluxo do `run()` com `check_token`/status/repositório mockados; POSTAL-CODE: +2). Plataforma real (banco local migrado com o ALTER das colunas + `APP-WEB`): collection Bruno 01–13 e 15 sem falhas (a 14 depende de `down -v`, que não foi feito); `APP-WEB` anônimo: `GET /partners` e `/partners/1/showtimes` → 200, `release` de reserva e `/partners/me` → `50009`, `POST /orders` e `/accounts/me` → `50013`, `/accounts/terms` repassado ao USERS (404 até a fase 4), `/users` → `50009`, rota interna → `50011`, `X-Customer-Id` forjado → `50012`; token de operador com `APP-WEB`, token anônimo do app com `XYZ-123` e token do client 1 com `XYZ-456` → `50014`; rota interna do AUTHORIZATOR pelo ROUTER com `SYS-INTERNAL` (criar 201, ativar 200, remover 204) e com `XYZ-123` → `50011`; cliente logado: `GET /orders` com `APP-WEB` → 200, com `XYZ-123` ou `PTN-CINE-DEMO` → `50014` |
| 2026-12-03 | **Fase 3 — USERS, modelo.** `domain/`: `Cpf` (dígitos verificadores, aceita formatado, mascarado no `toString`), `AccountStatus`, `VerificationToken`; `CpfConverter`; `UserEntity` com `status` (default `ACTIVE`), `document` (único), `termsVersion`, `termsAcceptedAt`, `emailVerifiedAt`, fábrica `pendingCustomer` e `verifyEmail`; `EmailVerificationEntity` (`issue`, `isUsable`, `use`) + `EmailVerificationRepository`; `UserRepository.existsByDocument`; `ApiError` `2003`–`2009`; handler de `IllegalArgumentException` → `2000`; `ClockConfig`; `account/`: `TermsService` + `AccountController` (`GET /accounts/terms`); `terms/terms-1.0.md`; propriedades `users.terms.version`, `users.verification.ttl-hours`, `users.verification.resend-interval-seconds`; `database.sql` (colunas e `user_email_verifications`). R15 (modelo do token) pronto; o fluxo de emissão/uso fica na fase 4 | `./mvnw clean package`: BUILD SUCCESS, 405 testes (USERS: 24, dos quais 19 novos). USERS avulso (porta 33996, sem Eureka) contra o MySQL local: `GET /accounts/terms` → `{version: "1.0", content}`; `GET /users` → usuário existente com `status: ACTIVE`; colunas, `uk_users_document` e `user_email_verifications` criados pelo Hibernate |
| 2026-12-03 | **Fase 4 — USERS, cadastro.** `config/router/RouterClient` e `InternalTokenProvider` (copiados do ORDER). `account/client/`: `AddressClient` (`3000`/`3003` → `2007`; outras falhas → `2008`; remoção best effort), `CredentialClient` (criar com `10001` → `2002`, ativar, remover best effort), `MailerClient` (falha vira `false`), todos via `exchangeInternal`. `AccountService`: cadastro com compensação, emissão do token (invalida os abertos), validação (credencial primeiro), reenvio silencioso com intervalo, `me`/`updateMe` pelo `X-Customer-Id`. `AccountController`: `POST /accounts/sign-up`, `/verification`, `/verification/resend`, `GET`/`PUT /accounts/me`. DTOs sem `toString` para senha/token; CPF mascarado na resposta. `UserService.delete` remove a credencial de quem tem CPF. Propriedades `users.verification.link`, `router.*`, `internal.*` | `./mvnw clean package`: BUILD SUCCESS, 433 testes (USERS: 52, dos quais 28 novos: serviço, clients e fluxo HTTP). Plataforma real, pelo ROUTER com `APP-WEB` anônimo: termo 200; cadastro 201 `PENDING_VERIFICATION` (endereço criado no USER-ADDRESSES via CEP, credencial no AUTHORIZATOR, e-mail no Mailpit com o token de 43 caracteres; no banco só o hash); repetido → `2002`; termo `0.9` → `2003`; CEP inexistente → `2007` sem deixar usuário nem credencial; senha fraca e CPF inválido → `2000`; CPF repetido → `2004`; login pendente → `account not verified`; reenvio dentro do intervalo → 202 sem novo envio; validação → `ACTIVE`, de novo → `2006`, token inválido → `2005`; login → `GET /accounts/me` (CPF mascarado) e `PUT /accounts/me` 200; `/me` anônimo → `50013`; `DELETE /users/{id}` do operador removeu também a credencial |
| 2026-12-03 | **Fase 5 — ORDER.** `OrderController` lê `X-Customer-Id` (todas as rotas de `/orders`) e passa ao `OrderService`: `POST /orders` usa o cliente como comprador (`userId` opcional; diferente → 403 `5021`; operador sem `userId` → `5000`); `GET /orders` só os pedidos do cliente; `GET /orders/{id}`, `/tickets`, `/confirm`, `/pay`, `/cancel` em pedido de outro cliente → 404 `5001`. `OrderRequestDto.userId` sem `@NotNull`. `ApiError.CUSTOMER_MISMATCH` (`5021`). `RouterClient`: requisição de cliente usa a conta interna | `./mvnw clean package`: BUILD SUCCESS, 440 testes (ORDER: 108, dos quais 7 novos: 6 de fluxo do cliente e 1 do `RouterClient`). Plataforma real, dois clientes criados pelo app (cadastro → token do Mailpit → validação → login): anônimo em `POST /orders` → `50013`; `userId` de outro cliente → `5021`; pedido do cliente 201 com `userId` do token, tickets e confirmação 200; o outro cliente: `GET`, `pay` e `cancel` → 404 `5001`, lista vazia; pagamento por cartão pelo dono → `PAID` com nota, ingresso e e-mail (PAYMENT, PARTNER-INTEGRATION, INVOICE e MAILER chamados pela conta interna, já que o `APP-WEB` não alcança essas rotas); lista do dono só com o pedido dele; operador vê o pedido e a lista inteira. Collection Bruno 01–13 e 15: 66 requisições, 0 falhas |
| 2026-12-03 | **Fase 6 — collections e docs.** Bruno: pasta `16 Customer Account` (28 requisições) e variáveis `appAccessCode`, `appClientId`, `appClientSecret`, `mailpitUrl` no ambiente `local`; Postman regenerada (15 pastas / 108 requisições). Docs: README (visão geral, fluxo do cliente, endpoints, erros, variáveis, notas de migração com os `INSERT` de `id` 5, tabela de pastas), AGENTS (serviços, cliente final, faixas, `RouterClient`, padrões de rota), baseline 000 (filtro do ROUTER, `APP-WEB`, seção da conta do cliente, faixas), ESTADO-ATUAL, ROADMAP (RF001/RF011, 015 concluída), índice das specs e skill `run-local`. Spec concluída | `./mvnw clean package`: BUILD SUCCESS, 440 testes. Plataforma real: pastas 01 + 16 → 32/32; collection 01–13, 15 e 16 em sequência → 94/94 sem falhas (a 14 depende de `down -v`) |
