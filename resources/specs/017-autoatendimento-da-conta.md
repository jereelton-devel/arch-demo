# 017 — Autoatendimento da conta e direitos do titular

- **Status:** em-andamento (etapa 1 concluída em 2026-12-09; etapa 2 depende da 024)
- **Data:** 2026-12-09
- **Origem:** IMPL005/015 (planning-0001); UC-0011, UC-0012, UC-0013; decisão do usuário de 2026-12-09: a troca de
  e-mail tem que ser aceita desde que não mude o dono da conta
- **Serviços afetados (etapa 1):** CINEGATE-USERS, CINEGATE-AUTHORIZATOR, CINEGATE-MAILER, CINEGATE-ROUTER (seed do
  `APP-WEB`), `cinegate-app`
- **Depende de:** 015, 016 e 041 (concluídas); etapa 2 também da 024 (CINEGATE-AUDIT)

## Contexto

O usuário não consegue recuperar a senha esquecida, trocar a senha nem trocar o e-mail. No perfil (`/profile`) só
mudam nome, celular e nascimento; o backend recusa a troca do e-mail (`2010`) porque o e-mail está em dois lugares, o
USERS (`users.email`) e o AUTHORIZATOR (`customer_credentials.email`, que é o login), e mudar só um deles
dessincronizaria o login.

**O e-mail não é o dono da conta.** O dono é o `userId` (id público): é o principal do token (`customer:{userId}`), o
`X-Customer-Id` que o ROUTER injeta, a chave da credencial no AUTHORIZATOR e a referência nos pedidos, endereços e
mensagens. O e-mail é só o identificador do login e o endereço de contato. Por isso a troca pode ser aceita sem mudar
nada do que pertence à conta, desde que os dois lugares mudem juntos e o endereço novo seja comprovado.

A spec é dividida em duas etapas:
- **Etapa 1 (esta, prioridade 0, logo depois da 041):** recuperação de senha, troca de senha e troca de e-mail, com os
  links curtos da 041 e as telas do app.
- **Etapa 2 (depois da 024):** exportação e exclusão dos dados (LGPD, art. 18), limpeza de dados órfãos e o registro
  na auditoria. Só delineada no fim deste documento; será detalhada antes de implementar.

## Escopo (etapa 1)

- Dentro:
  - Recuperação de senha sem login: pedido pelo e-mail, link curto com validade, nova senha.
  - Troca de senha com login, informando a senha atual.
  - Troca de e-mail com login, informando a senha atual; o endereço novo recebe o link de confirmação e o antigo
    continua valendo até a confirmação; o antigo recebe um aviso quando a troca acontece.
  - AUTHORIZATOR: rotas internas para trocar a senha, conferir a senha e trocar o e-mail da credencial, revogando as
    sessões quando a senha muda.
  - MAILER: envio para o e-mail pendente de confirmação (resolvido pelo USERS, nunca um endereço vindo de fora).
  - Textos dos e-mails da conta em arquivo de recursos pt-BR (`messages`), inclusive o da confirmação do cadastro,
    que hoje está fixo em Java.
  - App: "Esqueci minha senha" no login, telas de nova senha e de confirmação do e-mail, e as seções "E-mail" e
    "Senha" no perfil.
- Fora:
  - Etapa 2 (exportação, exclusão, órfãos, auditoria).
  - Troca do e-mail pelo operador (CRUD `/users`, continua `2010`): o operador não troca o login do usuário; o próprio
    usuário troca pelo app. Se necessário, BACKLOG.
  - Mensagem única no login (BACKLOG, spec 015) e limitação de taxa por IP (013).
  - Idioma do cliente (027): os textos ficam no recurso pt-BR, prontos para outros idiomas.

## Requisitos (etapa 1)

**Recuperação de senha**
- [x] R1 — `POST /accounts/password/forgot {email}` (rota anônima do `APP-WEB`) responde sempre `202`, exista ou não
  a conta, para não revelar quais e-mails têm conta. Se a conta estiver `ACTIVE`, gera um token (32 bytes, só o hash
  SHA-256 no banco), invalida os anteriores e envia o e-mail com o link curto (spec 041) para
  `/account/reset-password?token=` do app e o código para digitar. Validade `users.password-reset.ttl-minutes` (60).
  Um novo pedido antes de `users.password-reset.resend-interval-seconds` (60) é ignorado em silêncio. Conta pendente
  ou inexistente: nada é enviado (o reenvio da confirmação continua no login).
- [x] R2 — `POST /accounts/password/reset {token, newPassword}` (anônima): token válido, não usado e no prazo; senha
  pela regra do cadastro (8+ caracteres, letras e números). O AUTHORIZATOR troca a senha (BCrypt), zera as tentativas
  e o bloqueio e **revoga todas as sessões** do usuário (tokens de acesso e de refresh). O token fica usado e o
  usuário recebe o aviso "sua senha foi alterada". Token inválido, vencido ou usado → `400 2012`.

**Troca de senha (logado)**
- [x] R3 — `PUT /accounts/me/password {currentPassword, newPassword}` (cliente logado): o AUTHORIZATOR confere a
  senha atual (erro conta para o bloqueio por tentativas, como no login → `422 2013`; conta bloqueada → `423 2015`),
  troca a senha e revoga todas as sessões. O app entra de novo sozinho com a senha nova (ele acabou de recebê-la), então
  o usuário continua logado neste aparelho e sai dos demais. Aviso por e-mail. Nova igual à atual → `422 2016`.

**Troca de e-mail (logado)**
- [x] R4 — `POST /accounts/me/email {newEmail, currentPassword}` (cliente logado): confere a senha atual (como no R3),
  o formato do e-mail, que é diferente do atual (`422 2014`) e que não está em uso por outra conta (`409 2002`). Guarda
  o e-mail pendente (`users.pendingEmail`, substitui um pedido anterior), gera o token (validade
  `users.email-change.ttl-hours`, 24) e envia o link curto para `/account/confirm-email?token=` do app **para o
  endereço novo**. Responde `202` com o perfil (`pendingEmail`). O e-mail atual continua sendo o login e o contato.
- [x] R5 — `POST /accounts/email/confirmation {token}` (anônima: o link pode ser aberto em outro aparelho): token
  válido → confere de novo que o endereço continua livre (`409 2002`, a troca não acontece) e troca **primeiro no
  AUTHORIZATOR** (idempotente; o login passa a ser o e-mail novo) e depois no USERS (`email`, `emailVerifiedAt`, limpa
  `pendingEmail`). O antigo recebe o aviso da troca com o novo mascarado (`m***@example.com`) e a orientação "se não foi
  você, fale com a plataforma". Token inválido, vencido, usado ou de um pedido substituído → `400 2012`.
- [x] R6 — **O dono não muda:** `userId`, pedidos, endereços, histórico de mensagens, termos aceitos e as sessões
  abertas continuam os mesmos (a troca de e-mail não revoga sessões: o principal é o `userId`). Nenhum dado de outro
  serviço é reatribuído por e-mail.
- [x] R7 — `DELETE /accounts/me/email` cancela o pedido pendente (limpa `pendingEmail`, invalida o token).
- [x] R8 — `GET /accounts/me` passa a trazer `pendingEmail` (ou `null`).

**AUTHORIZATOR (rotas internas, só `SYS-INTERNAL`)**
- [x] R9 — `PUT /internal/customers/{userId}/password {password}`: troca a senha, zera tentativas e bloqueio, revoga as
  sessões do `customer:{userId}` no `JdbcTokenStore` (client `cinegate_customer_app`). Idempotente.
- [x] R10 — `POST /internal/customers/{userId}/password/check {password}`: `204` se confere; senão registra a
  tentativa falha (mesma regra do login) e responde `422 10003`; bloqueada → `423 10004`.
- [x] R11 — `PUT /internal/customers/{userId}/email {email}`: troca o login; e-mail de outra credencial → `409 10001`;
  igual ao atual → `200` (idempotente).

**MAILER**
- [x] R12 — `POST /messages` aceita `recipient` opcional: `ACCOUNT_EMAIL` (padrão, como hoje) ou `PENDING_EMAIL`. Com
  `PENDING_EMAIL`, o MAILER usa o `pendingEmail` do usuário no USERS (`GET /users/{id}`); sem pendente → `422 4005`.
  O histórico guarda o endereço usado, como hoje. O MAILER nunca recebe um endereço livre de quem chama.

**Textos e telas**
- [x] R13 — Os e-mails da conta (confirmação do cadastro, recuperação de senha, aviso de senha alterada, confirmação do
  e-mail novo, aviso ao e-mail antigo) saem de `src/main/resources/messages/account_pt_BR.properties` do USERS, não de
  strings em Java.
- [x] R14 — App: link "Esqueci minha senha" no login → `/account/forgot-password` (mensagem neutra "se houver conta,
  enviamos um link"); `/account/reset-password?token=` (nova senha + confirmação → login); `/account/confirm-email?token=`
  (confirma e mostra o e-mail novo); no perfil, seção "E-mail" (atual, pendente com "cancelar", formulário com a senha
  atual) e seção "Senha" (atual, nova, confirmação). Textos no ARB; telas verificadas no navegador.
- [x] R15 — ROUTER: `anonymousRoutes` do `APP-WEB` ganha `/accounts/password/forgot`, `/accounts/password/reset` e
  `/accounts/email/confirmation` (seed + `UPDATE` documentado para bancos existentes). `X-Customer-Id` continua
  obrigatório nas rotas `/accounts/me/...`.
- [x] R16 — Documentação: READMEs (USERS, AUTHORIZATOR, MAILER, app, raiz), `CASOS-DE-USO` (UC-0011 ✅ e "Como
  testar"), `ESTADO-ATUAL`, `ROADMAP`, Bruno (pasta nova `26 Account Self-Service`) e Postman, `BACKLOG`
  (o item "Troca do e-mail do cliente final" sai).

## Contratos (etapa 1)

USERS (`/huntercodexs/api/v1/cinegate/accounts`, Access-Code `APP-WEB`):

| Método e path | Login | Corpo | Resposta | Erros |
|---|---|---|---|---|
| `POST /password/forgot` | não | `{email}` | `202` sem corpo | `2000` |
| `POST /password/reset` | não | `{token, newPassword}` | `204` | `2000`, `2012` |
| `PUT /me/password` | sim | `{currentPassword, newPassword}` | `204` | `2000`, `2013`, `2015`, `2016` |
| `POST /me/email` | sim | `{newEmail, currentPassword}` | `202` + conta (`pendingEmail`) | `2000`, `2002`, `2013`, `2014`, `2015` |
| `DELETE /me/email` | sim | — | `200` + conta | — |
| `POST /email/confirmation` | não | `{token}` | `200 {email}` | `2000`, `2002`, `2012` |

Códigos novos do USERS: `2012` token de conta inválido, vencido ou usado (400); `2013` senha atual incorreta (422);
`2014` e-mail novo igual ao atual (422); `2015` conta bloqueada por tentativas (423); `2016` senha nova igual à atual
(422). Falha do AUTHORIZATOR → `502 2008` (já existe).

AUTHORIZATOR (`/huntercodexs/api/v1/cinegate/internal/customers/{userId}`, `SYS-INTERNAL`): `PUT /password`,
`POST /password/check`, `PUT /email`. Códigos novos: `10003` senha não confere (422), `10004` credencial bloqueada
(423).

MAILER: `POST /messages {userId, subject, body, recipient?}`; `4005` usuário sem e-mail pendente (422).

Banco do USERS:

```sql
ALTER TABLE users ADD COLUMN `pendingEmail` varchar(160) DEFAULT NULL;   -- ddl-auto=update creates it
CREATE TABLE IF NOT EXISTS `user_account_tokens` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `userId` bigint NOT NULL,                 -- FK users.id (same database)
  `purpose` varchar(20) NOT NULL,           -- PASSWORD_RESET | EMAIL_CHANGE
  `tokenHash` char(64) NOT NULL,
  `newEmail` varchar(160) DEFAULT NULL,     -- EMAIL_CHANGE only
  `expiresAt` datetime NOT NULL,
  `usedAt` datetime DEFAULT NULL,
  `createdAt` datetime NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_account_tokens_token` (`tokenHash`),
  KEY `ix_user_account_tokens_user` (`userId`, `purpose`),
  CONSTRAINT `fk_user_account_tokens_user` FOREIGN KEY (`userId`) REFERENCES `users` (`id`)
);
```

A confirmação do cadastro continua na `user_email_verifications` (sem mudança de comportamento).

Banco existente (volume criado antes desta spec), uma vez:

```sql
ALTER TABLE cinegate_users.users ADD COLUMN `pendingEmail` varchar(160) DEFAULT NULL;  -- ou deixe o ddl-auto criar
-- CREATE TABLE user_account_tokens: DDL de platform/cinegate-users/src/main/resources/database.sql (com a FK)
UPDATE cinegate_router.access_control_router
   SET anonymousRoutes = REPLACE(anonymousRoutes, '/huntercodexs/api/v1/cinegate/accounts/verification,',
       '/huntercodexs/api/v1/cinegate/accounts/verification,/huntercodexs/api/v1/cinegate/accounts/password/forgot,/huntercodexs/api/v1/cinegate/accounts/password/reset,/huntercodexs/api/v1/cinegate/accounts/email/confirmation,')
 WHERE accessCode = 'APP-WEB' AND anonymousRoutes NOT LIKE '%/accounts/password/forgot%';
```

Propriedades do USERS: `users.password-reset.ttl-minutes=60`, `users.password-reset.resend-interval-seconds=60`,
`users.password-reset.link=${USERS_PASSWORD_RESET_LINK:http://localhost:4200/account/reset-password?token=}`,
`users.email-change.ttl-hours=24`,
`users.email-change.link=${USERS_EMAIL_CHANGE_LINK:http://localhost:4200/account/confirm-email?token=}`.

## Plano (etapa 1)

1. AUTHORIZATOR: R9–R11 (serviço, rotas internas, revogação no `JdbcTokenStore`), testes unitários e de fluxo.
2. MAILER: R12, testes.
3. USERS: textos em `messages/account_pt_BR.properties` (R13, o e-mail de confirmação migra sem mudar o texto);
   `user_account_tokens`, `pendingEmail`; R1–R8 com os clients (AUTHORIZATOR, MAILER, SHORTENER); testes.
4. ROUTER: seed do `APP-WEB` (R15) e o `UPDATE` para bancos existentes.
5. App: R14, testes de widget, `flutter analyze`/`flutter test`.
6. Bruno `26 Account Self-Service` (recuperação lendo o código no Mailpit, troca de senha com sessão revogada, troca de
   e-mail com confirmação e login pelo novo, erros) e Postman.
7. Plataforma no ar: jornadas no navegador (esqueci a senha; troca de senha; troca de e-mail com o link do e-mail
   novo), capturas em `resources/specs/evidencias/017/`, docs (R16).

## Critérios de aceite (etapa 1)

- [x] Testes unitários e de fluxo nos três serviços cobrindo o caminho feliz e cada erro da tabela de contratos.
- [x] Teste que prova que a troca de e-mail mantém o `userId` e as sessões, e que a falha do AUTHORIZATOR não muda o
  USERS (a mesma confirmação pode ser repetida).
- [x] `forgot` com e-mail inexistente, pendente e ativo responde igual (`202`, mesmo corpo).
- [x] Senha trocada ou redefinida: refresh token antigo recusado.
- [x] `./mvnw clean package` verde; `flutter analyze` e `flutter test` verdes.
- [x] Collection Bruno completa sem falhas e Postman regenerada.

## Riscos e decisões

| Data | Decisão / risco | Motivo |
|---|---|---|
| 2026-12-09 | **D1 (aprovada)** Etapa 1 antes da 024 e com prioridade 0, logo depois da 041 | Pedido do usuário; nada da etapa 1 depende da auditoria |
| 2026-12-09 | **D2 (aprovada)** Troca de e-mail exige a senha atual e a confirmação no endereço novo; o antigo vale até lá e recebe aviso depois | Uma sessão roubada não toma a conta; o endereço novo é comprovado; o dono é avisado |
| 2026-12-09 | **D3 (aprovada)** Senha trocada ou redefinida revoga todas as sessões; o app entra de novo sozinho no aparelho em que a troca foi feita | Quem estava com a sessão de outro aparelho perde o acesso; o usuário não precisa digitar de novo |
| 2026-12-09 | **D4 (aprovada)** Troca de e-mail não revoga sessões | O dono (`userId`) não muda; só o login |
| 2026-12-09 | **D5 (aprovada)** `forgot` sempre `202`, sem dizer se o e-mail tem conta | Evita descobrir quem é cliente; o login ainda revela (BACKLOG da 015) |
| 2026-12-09 | **D6 (aprovada)** MAILER envia ao e-mail pendente só pelo `recipient=PENDING_EMAIL`, buscando o endereço no USERS | Mantém a regra de que o MAILER resolve o destinatário pelo `userId`; ninguém manda e-mail para um endereço arbitrário pela plataforma |
| 2026-12-09 | **D7 (aprovada)** Tokens de senha e de e-mail numa tabela nova (`user_account_tokens`, com `purpose`); a da confirmação do cadastro fica como está | Não mexe no fluxo do cadastro; uma tabela para os tokens de conta seguintes |
| 2026-12-09 | **D8 (aprovada)** O operador continua sem trocar o e-mail do usuário (`2010`) | A troca precisa da prova do endereço novo, que só o usuário dá |
| 2026-12-09 | **D9** O aviso ao e-mail antigo sai **antes** de o USERS gravar o e-mail novo (depois da troca no AUTHORIZATOR) | O MAILER resolve o endereço pelo `userId` no USERS (D6): depois da gravação, o aviso iria para o endereço novo. Se a gravação falhar, a confirmação pode ser repetida e o aviso sai de novo (aceitável) |
| 2026-12-09 | **D10** Rotas novas num controller e num serviço próprios (`AccountSecurityController`/`AccountSecurityService`), reaproveitando `AccountService.customer`/`toAccount` | Não incha o `AccountService` (cadastro) e mantém os testes de fluxo existentes intactos |
| 2026-12-09 | **D11** Bug encontrado ao subir o AUTHORIZATOR: dependência circular (a configuração OAuth2 cria o `TokenStore` e precisa do login do cliente, que agora usa o `CustomerSessionRevoker`). Corrigido com `@Lazy` no `TokenStore` do revoker, com teste (`tokenStoreIsInjectedLazily`) | Os testes unitários não sobem o contexto Spring; o teste fixa a correção |
| 2026-12-09 | **D12** `user_account_tokens` com FK para `users.id` (regra do `AGENTS.md`); o `DELETE /users/{id}` do operador apaga os tokens antes do usuário. O `ddl-auto=update` cria a tabela sem a FK: banco existente recebe o DDL do `database.sql` (feito no banco local) | Integridade dentro do banco do serviço sem quebrar a remoção do usuário |
| 2026-12-09 | **D13** O texto do e-mail de confirmação do cadastro foi para `messages/account_pt_BR.properties` sem mudar uma letra (teste compara com o texto anterior); a mensagem do `2008` passou de "sign-up" para "account" | R13; o `2008` agora também cobre senha e e-mail |
| 2026-12-09 | **D14** `forgot` só envia para conta `ACTIVE` com CPF (cliente do autoatendimento); usuários do CRUD do operador não têm credencial de login | Sem credencial no AUTHORIZATOR, a redefinição falharia com `2008` |
| 2026-12-09 | **D15** No app, a troca de senha faz o login de novo com a senha nova (o app acabou de recebê-la); se esse login falhar, encerra a sessão e leva ao login. O perfil guarda a conta devolvida pela seção de e-mail em vez de recarregar a página | D3 sem pedir a senha de novo; sem o "pisca" do carregamento que apagava os formulários |

## Etapa 2 (delineada; detalhar antes de implementar)

- Exportação dos dados pessoais (UC-0012): cada serviço que guarda dado do usuário entrega o seu pedaço por API; o
  usuário recebe o arquivo.
- Exclusão da conta (UC-0013, decisão de 2026-12-06): todos os serviços afetados (excluir, anonimizar ou reter por
  obrigação legal), por API ou evento; registro no CINEGATE-AUDIT (024) sem o dado excluído.
- Limpeza dos órfãos: verificações de e-mail e tokens de conta ao remover o usuário (BACKLOG).

## Registro de execução

| Data | O que foi feito | Verificação |
|---|---|---|
| 2026-12-09 | AUTHORIZATOR: rotas internas `PUT .../password` (revoga sessões no `JdbcTokenStore`), `POST .../password/check` (`10003`/`10004`, conta para o bloqueio), `PUT .../email` (idempotente, `10001`); `auth.customer.client-ids`. MAILER: `recipient` (`ACCOUNT_EMAIL`/`PENDING_EMAIL`, `4005`). USERS: `pendingEmail`, `user_account_tokens`, `AccountSecurityService` + controller (R1–R8), clients, textos em `messages/account_pt_BR.properties`, `2012`–`2016`, `GET /users/{id}` com `pendingEmail`, remoção dos tokens com o usuário. ROUTER: 3 rotas anônimas no seed do `APP-WEB`. App: "Esqueci minha senha", telas de senha nova e de confirmação do e-mail, seções "E-mail" e "Senha" no perfil, textos no ARB. Bruno `26 Account Self-Service` (30 requisições) e Postman | `./mvnw clean package`: BUILD SUCCESS, 14 módulos, **1117 testes** (AUTHORIZATOR 73, MAILER 31, USERS 120); `flutter analyze` sem avisos e `flutter test` **71**; Bruno completa **393 requisições / 831 asserts, 0 falhas** (sem `down -v`); jornada real no navegador (cadastro, esqueci a senha pelo link curto, e-mail pendente no perfil, confirmação pelo link curto do e-mail novo, aviso mascarado ao antigo, login pelo novo com o mesmo `userId`), capturas em `evidencias/017/` |
