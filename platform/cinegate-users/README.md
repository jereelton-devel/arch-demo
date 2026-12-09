# CINEGATE-USERS

> Dados pessoais e conta do cliente final (cadastro, termo de uso, validação de e-mail, perfil).

## Objetivo
Ser o dono dos dados pessoais dos usuários da plataforma (nome, e-mail, CPF, telefone, nascimento). O cliente final é
**da plataforma**, não do cinema: nenhum dado pessoal vai ao parceiro fora dos casos da spec 016.

## Funcionalidades
- **Operador** (`/users`): CRUD de usuários; respostas com CPF mascarado (`***.982.247-**`); o `DELETE` remove
  também a credencial do cliente no AUTHORIZATOR.
- **Conta do cliente final** (`/accounts`, spec 015; usa o `X-Customer-Id` injetado pelo ROUTER):
  - `GET /accounts/terms` (anônimo): termo vigente (`terms-1.3.md`, spec 033: venda com a sessão em andamento e
    cancelamento da compra paga em 15 min; spec 026: pagamento no ambiente do parceiro e nota do parceiro; contas em versões anteriores só recebem o aviso `termsUpdateAvailable`);
  - `POST /accounts/sign-up` (anônimo): cria a conta pendente + endereço (USER-ADDRESSES) + credencial
    (AUTHORIZATOR) + e-mail com o token de validação (MAILER), com compensação se um passo falhar;
  - `POST /accounts/verification` e `/verification/resend`: valida o e-mail (token SHA-256, uso único) e ativa a
    credencial. O e-mail de confirmação leva um link curto do CINEGATE-SHORTENER (spec 041, válido pelo mesmo prazo do
    token; `users.short-link.enabled`); se o encurtador falhar, vai o link longo (`users.verification.link`);
  - `GET/PUT /accounts/me`: perfil (com `termsUpdateAvailable` e `pendingEmail`); `POST /accounts/me/terms`: aceita o termo vigente.
- **Autoatendimento da conta** (spec 017, etapa 1; o dono da conta é o `userId`, o e-mail é só login e contato):
  - `POST /accounts/password/forgot` (anônimo, sempre `202`): conta ativa com CPF recebe o link curto (60 min) e o
    código; no máximo um a cada 60 s. `POST /accounts/password/reset` (anônimo): senha nova; o AUTHORIZATOR encerra todas
    as sessões e o usuário recebe um aviso;
  - `PUT /accounts/me/password`: troca com a senha atual (conferida no AUTHORIZATOR, conta para o bloqueio), encerra as
    sessões;
  - `POST /accounts/me/email` (com a senha atual): guarda o `pendingEmail` e manda o link curto (24 h) **para o
    endereço novo** (MAILER com `recipient=PENDING_EMAIL`); `DELETE /accounts/me/email` cancela;
    `POST /accounts/email/confirmation` (anônimo): troca o login no AUTHORIZATOR e depois o e-mail aqui, avisando o
    antigo (novo mascarado). Pedidos, endereços e sessões não mudam;
  - tokens só com o SHA-256, uso único (`user_account_tokens`); links em `users.password-reset.*` e `users.email-change.*`.
- Textos dos e-mails da conta (confirmação do cadastro, senha, e-mail) em `src/main/resources/messages/account_pt_BR.properties`.
- **Interno** (`/internal/users/{id}/invoice-identity?orderId=`, spec 016; sem chamador desde a spec 026): nome + CPF completo para a nota, com
  registro em `personal_data_access_log`.

## Dados e dependências
- Banco `cinegate_users`: `users` (com `pendingEmail`), `user_email_verifications`, `user_account_tokens` (spec 017, FK
  para `users`; o `DELETE /users/{id}` apaga os tokens antes), `personal_data_access_log`.
- Chama (via ROUTER, conta interna): USER-ADDRESSES, AUTHORIZATOR (`/internal/customers`, inclusive senha e login da
  spec 017), MAILER e SHORTENER
  (`/internal/short-links`, spec 041).
- Chamado por: app/operador, USER-ADDRESSES e MAILER (validar usuário), ORDER (usuário e titular dos ingressos; a
  identidade fiscal deixou de ser lida na spec 026, pois o CPF da nota é informado no checkout do parceiro).
- Ids públicos (spec 025): `users.publicId` (UUID) é o único id do usuário fora do banco (`{id}` das rotas, `X-Customer-Id`, token `customer:{publicId}`, referências nos demais serviços).

## Erros
Faixa `2000`–`2099` (ex.: `2002` e-mail duplicado, `2003` termo não vigente, `2006` conta já validada, `2011` sem CPF; spec 017:
`2012` link da conta inválido/vencido/usado, `2013` senha atual errada, `2014` e-mail igual ao atual, `2015` conta
bloqueada por tentativas, `2016` senha nova igual à atual).

## Testes
120 testes (domínio, serviços e fluxo de `/users`, `/accounts`, autoatendimento da conta e interno).

## Pontos de atenção
- Textos do cliente em pt-BR (e-mails da conta no arquivo de mensagens, termo em `terms/`): item "Idioma do cliente" (BACKLOG, spec 027).
- CPF guardado sem cifra (a cifra fica para a spec 013).
- Falta a etapa 2 da spec 017: exportação/exclusão da conta, e a remoção do usuário ainda deixa endereços e
  verificações do cadastro órfãos (BACKLOG/017).
- Banco existente (antes da spec 017): crie `user_account_tokens` com o DDL do `database.sql` (o `ddl-auto` cria a
  tabela sem a FK); o SQL completo está na spec 017.
