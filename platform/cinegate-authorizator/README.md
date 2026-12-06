# CINEGATE-AUTHORIZATOR

> Servidor de autorização OAuth2 e dono das credenciais (operadores, clients, clientes finais).

## Objetivo
Emitir e validar os tokens usados em toda a plataforma e guardar as credenciais de login. Os dados pessoais do
cliente final ficam no USERS; aqui fica só a credencial.

## Funcionalidades
- OAuth2 (Spring Security OAuth2 legado, `JdbcTokenStore`) em `/huntercodexs/api/v1/cinegate/oauth/*`:
  `token`, `check_token` (chamado pelo ROUTER) e refresh.
- Grants por client:
  - operador: `password` + `refresh_token` (`cinegate_client_1`/`cinegate_client_2`; usuários em `operator_authorizator`);
  - parceiro: `client_credentials` com scope `partner` (`cinegate_partner_cine_demo`);
  - conta interna: `client_credentials` com scope `internal` (`cinegate_internal`), para jobs e callbacks;
  - app do cliente final: `client_credentials` (token anônimo) e `password` + `refresh_token` (cliente logado,
    `user_name = customer:{userId}`), client `cinegate_customer_app`.
- Credenciais do cliente final (spec 015), rotas internas chamadas pelo USERS:
  `POST /internal/customers`, `POST /internal/customers/{userId}/activate`, `DELETE /internal/customers/{userId}`.
  Senha BCrypt, bloqueio temporário após tentativas erradas.
- `GET /huntercodexs/api/v1/cinegate/test`: endpoint de exemplo.

## Dados e dependências
- Banco `cinegate_authorizator`: `client_authorizator`, `operator_authorizator`, `customer_credentials` (+ tabelas do token store).
- Não chama outros serviços.
- Ids públicos (spec 025): `customer_credentials.userId` guarda o id público (UUID) do usuário; o principal do token é `customer:{publicId}`.

## Erros
Faixa `10000`–`10099` (só rotas internas); os endpoints OAuth2 respondem no formato do Spring OAuth2 (`invalid_grant` etc.).

## Testes
47 testes (rotas internas e autenticação). Os endpoints OAuth2 ficam fora dos testes de fluxo, justificado na spec 002 (spec 006 troca o OAuth2).

## Credenciais de demonstração
| Client | Secret | Basic |
|---|---|---|
| `cinegate_client_1` | `11111111-2222-3333-4444-555555555555` | `Y2luZWdhdGVfY2xpZW50XzE6MTExMTExMTEtMjIyMi0zMzMzLTQ0NDQtNTU1NTU1NTU1NTU1` |
| `cinegate_client_2` | `11111111-2222-3333-4444-666666666666` | `Y2luZWdhdGVfY2xpZW50XzI6MTExMTExMTEtMjIyMi0zMzMzLTQ0NDQtNjY2NjY2NjY2NjY2` |

Operador de demonstração: `OAUTH2DEMO_USER` / `1234567890`. Valores só para o ambiente local.

## Pontos de atenção
- Token opaco + `check_token` a cada requisição; a spec 006 prevê JWT com validação local no ROUTER.
- Secrets dos clients em base64 com `NoOpPasswordEncoder` e operador sem bloqueio por tentativas, com caminho de
  senha em texto puro legado (BACKLOG; specs 006/013).
