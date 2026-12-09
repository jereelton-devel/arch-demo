# CINEGATE-ROUTER

> API Gateway da plataforma (Zuul): porta de entrada única, autenticação e controle de acesso.

## Objetivo
Todo tráfego passa por aqui: cliente → ROUTER → serviço, e também as chamadas **entre** serviços. O ROUTER garante
que só requisições com Access-Code e token válidos, nas rotas permitidas, cheguem aos serviços.

## Funcionalidades
- Zuul em `:33001`, uma rota por recurso sob `/huntercodexs/api/v1/cinegate/<recurso>` (spec 020), `strip-prefix=false`.
- `CorsFilter` (spec 014), antes do Zuul: responde o preflight CORS (`OPTIONS` com `Origin` e
  `Access-Control-Request-Method`) das origens de `router.cors.allowed-origins` (env `ROUTER_CORS_ALLOWED_ORIGINS`,
  padrão `http://localhost:4200`, o app do cliente) sem Access-Code; outra origem → 403 e nenhum header CORS. Nas
  demais requisições põe `Access-Control-Allow-Origin` + `Vary: Origin`, expõe `X-Total-Count` e `X-Page` (paginação
  dos pedidos, spec 036) e descarta os `Access-Control-*` dos serviços.
- `CorrelationIdEdgeFilter` (spec 040), o primeiro filtro de servlet: aceita o `X-Correlation-Id` do cliente se válido
  (32 hexadecimais ou UUID, normalizado), senão gera um; repassa o id normalizado ao serviço, escreve
  `X-Correlation-Id` em **toda** resposta (repasse, recusa `500xx`, erro, preflight, `/admin`) e grava uma linha de
  acesso por requisição (método, path sem query string, status, duração, Access-Code; nunca token nem corpo;
  `router.access-log.enabled`). O `RestTemplate` do status check e do `check_token` leva o id
  (`CorrelationIdInterceptor`). O CORS permite e expõe o header.
- `AccessControlRouterFilter`, em ordem:
  1. valida o path (`;`, `%2F`, `..` → `50008`); atalhos para Swagger/`api-docs`, para o Spring Boot Admin (`/admin/**`, spec 038) e para o link curto (`/s/**`, spec 041);
  2. busca o Access-Code na tabela `access_control_router` e confere o status do serviço de destino
     (`{path}/cinegate-status` com o basic do Eureka);
  3. valida o token no AUTHORIZATOR (`check_token`);
  4. regras: token do client do Access-Code (`50014`), rotas `/internal/` só com `SYS-INTERNAL` (`50011`),
     `allowedRoutes` (`50009`), cliente final sem login só nas `anonymousRoutes` (`50013`);
  5. injeta `X-Partner-Code` (parceiro) e `X-Customer-Id` (cliente logado) e rejeita esses headers vindos do cliente
     (`50010`, `50012`).
- `/admin/**` → Spring Boot Admin do CINEGATE-DISCOVERY (spec 038): atalho no filtro, sem Access-Code, token nem status
  check; a proteção é o login do discovery (usuário do operador, spec 039). Só das redes de
  `router.admin.allowed-networks` (CIDR, IP da conexão; `X-Forwarded-For` do cliente é ignorado; padrão: loopback e
  redes privadas, env `ROUTER_ADMIN_ALLOWED_NETWORKS`); de fora, 403 `50015` (spec 039). Só `/admin` e `/admin/...` (ex.:
  `/administrator` segue o fluxo normal) e com as mesmas proteções de path (`50008`).
- `/s/**` → link curto do CINEGATE-SHORTENER (spec 041): atalho público no filtro, sem Access-Code, token nem status check
  e de qualquer rede (é aberto do e-mail do usuário); mantém as proteções de path (`50008`) e a recusa de `X-Customer-Id`/
  `X-Partner-Code`. A rota Zuul `short-links` não repassa cookies nem `Authorization`. O serviço só responde `GET`/`HEAD`
  com `302`. A criação (`/internal/short-links`) segue as regras de rota interna (`50011` sem Access-Code interno).
- `EventStreamResponseFilter` (spec 038), filtro `post` logo antes do `SendResponseFilter` do Zuul: em respostas
  `text/event-stream` (Server-Sent Events, como as atualizações ao vivo do Spring Boot Admin) envia os headers na hora
  e faz o `flush` a cada leitura. O `SendResponseFilter` copia sem `flush`, e os eventos ficavam presos no buffer do
  Tomcat. As demais respostas não mudam.

## Access-Codes (seed)
`XYZ-123`/`XYZ-456` (operador, todas as rotas), `PTN-CINE-DEMO` e `PTN-CINE-CENTRO` (parceiros, só `/partners`;
o segundo, do 2º cinema de demonstração, spec 036), `SYS-INTERNAL` (conta
interna, único em `/internal/`), `APP-WEB` (app do cliente final; anônimo também na consulta de CEP `/address` e no
`/check-rules` que ela chama, spec 014).

## Dados e dependências
- Banco `cinegate_router` (`access_control_router`).
- Chama: DISCOVERY (registro), AUTHORIZATOR (`check_token`), o serviço de destino (status + repasse).
- Ids públicos (spec 025): o `X-Customer-Id` injetado é o id público (UUID) extraído de `customer:{publicId}`; principal fora desse formato não vira cliente.

## Erros
Corpo `{"code", "message"}` (formato legado): `50001`–`50007` (status do serviço, token, Access-Code) e
`50008`–`50015` (regras acima).

## Testes
119 testes: o `run()` completo do filtro com `RestTemplate` e a tabela de Access-Code mockados (inclusive os atalhos
`/admin`, spec 038, com a rede permitida, spec 039, e `/s/`, spec 041); `CorrelationIdEdgeFilterTest` e `CorrelationIdTest` (spec 040); `AllowedNetworksTest` (CIDR IPv4/IPv6, só IP literal, entrada
inválida falha na subida); o `CorsFilter` (`CorsFilterTest`: preflight permitido e negado, headers CORS dos serviços
descartados); o `EventStreamResponseFilter` (`EventStreamResponseFilterTest`: headers enviados antes do primeiro
evento e `flush` a cada leitura, numa resposta que só entrega ao cliente no `flush`, como o Tomcat).

## Pontos de atenção
- Pelos scripts locais, o ROUTER é o único processo que escuta em todas as interfaces (spec 039); os serviços escutam
  em `127.0.0.1` e se registram no Eureka com esse endereço.
- Zuul e Spring Cloud Finchley.M9 estão fora de suporte; a spec 004 (caminho A) mantém o Zuul (Hoxton).
- Cada requisição faz duas chamadas extras (status check + `check_token`): custo de latência; a spec 006 (JWT) troca
  o `check_token` por validação local.
- Papéis do operador (`ROLE_ADMIN` etc.) não são conferidos nas rotas (BACKLOG).
- Frontend novo: a origem dele entra em `router.cors.allowed-origins`; header novo do navegador, nos
  `Access-Control-Allow-Headers` do `CorsFilter`.
- Um gateway dedicado a parceiros (`cinegate-partner-edge`) está previsto para isolar o tráfego B2B.
