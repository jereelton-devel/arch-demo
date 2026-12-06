# CINEGATE-ROUTER

> API Gateway da plataforma (Zuul): porta de entrada única, autenticação e controle de acesso.

## Objetivo
Todo tráfego passa por aqui: cliente → ROUTER → serviço, e também as chamadas **entre** serviços. O ROUTER garante
que só requisições com Access-Code e token válidos, nas rotas permitidas, cheguem aos serviços.

## Funcionalidades
- Zuul em `:33001`, uma rota por recurso sob `/huntercodexs/api/v1/cinegate/<recurso>` (spec 020), `strip-prefix=false`.
- `AccessControlRouterFilter`, em ordem:
  1. valida o path (`;`, `%2F`, `..` → `50008`); atalhos para Swagger/`api-docs`;
  2. busca o Access-Code na tabela `access_control_router` e confere o status do serviço de destino
     (`{path}/cinegate-status` com o basic do Eureka);
  3. valida o token no AUTHORIZATOR (`check_token`);
  4. regras: token do client do Access-Code (`50014`), rotas `/internal/` só com `SYS-INTERNAL` (`50011`),
     `allowedRoutes` (`50009`), cliente final sem login só nas `anonymousRoutes` (`50013`);
  5. injeta `X-Partner-Code` (parceiro) e `X-Customer-Id` (cliente logado) e rejeita esses headers vindos do cliente
     (`50010`, `50012`).
- `/admin/**` → painel do Eureka.

## Access-Codes (seed)
`XYZ-123`/`XYZ-456` (operador, todas as rotas), `PTN-CINE-DEMO` (parceiro, só `/partners`), `SYS-INTERNAL` (conta
interna, único em `/internal/`), `APP-WEB` (app do cliente final).

## Dados e dependências
- Banco `cinegate_router` (`access_control_router`).
- Chama: DISCOVERY (registro), AUTHORIZATOR (`check_token`), o serviço de destino (status + repasse).
- Ids públicos (spec 025): o `X-Customer-Id` injetado é o id público (UUID) extraído de `customer:{publicId}`; principal fora desse formato não vira cliente.

## Erros
Corpo `{"code", "message"}` (formato legado): `50001`–`50007` (status do serviço, token, Access-Code) e
`50008`–`50014` (regras acima).

## Testes
70 testes: o `run()` completo do filtro com `RestTemplate` e a tabela de Access-Code mockados.

## Pontos de atenção
- Zuul e Spring Cloud Finchley.M9 estão fora de suporte; a spec 004 (caminho A) mantém o Zuul (Hoxton).
- Cada requisição faz duas chamadas extras (status check + `check_token`): custo de latência; a spec 006 (JWT) troca
  o `check_token` por validação local.
- Papéis do operador (`ROLE_ADMIN` etc.) não são conferidos nas rotas (BACKLOG).
- Um gateway dedicado a parceiros (`cinegate-partner-edge`) está previsto para isolar o tráfego B2B.
