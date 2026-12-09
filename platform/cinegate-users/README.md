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
  - `GET/PUT /accounts/me`: perfil (com `termsUpdateAvailable`); `POST /accounts/me/terms`: aceita o termo vigente.
- **Interno** (`/internal/users/{id}/invoice-identity?orderId=`, spec 016; sem chamador desde a spec 026): nome + CPF completo para a nota, com
  registro em `personal_data_access_log`.

## Dados e dependências
- Banco `cinegate_users`: `users`, `user_email_verifications`, `personal_data_access_log`.
- Chama (via ROUTER, conta interna): USER-ADDRESSES, AUTHORIZATOR (`/internal/customers`), MAILER e SHORTENER
  (`/internal/short-links`, spec 041).
- Chamado por: app/operador, USER-ADDRESSES e MAILER (validar usuário), ORDER (usuário e titular dos ingressos; a
  identidade fiscal deixou de ser lida na spec 026, pois o CPF da nota é informado no checkout do parceiro).
- Ids públicos (spec 025): `users.publicId` (UUID) é o único id do usuário fora do banco (`{id}` das rotas, `X-Customer-Id`, token `customer:{publicId}`, referências nos demais serviços).

## Erros
Faixa `2000`–`2099` (ex.: `2002` e-mail duplicado, `2003` termo não vigente, `2006` conta já validada, `2011` sem CPF).

## Testes
78 testes (domínio, serviços e fluxo de `/users`, `/accounts` e interno).

## Pontos de atenção
- Textos do cliente (e-mail de validação, termo) em pt-BR e o e-mail montado no Java: item "Idioma do cliente" (BACKLOG).
- CPF guardado sem cifra (a cifra fica para a spec 013).
- Falta autoatendimento: recuperação/troca de senha, troca de e-mail, exportação/exclusão da conta (spec 017), e a
  remoção do usuário deixa endereços e verificações órfãos (BACKLOG/017).
