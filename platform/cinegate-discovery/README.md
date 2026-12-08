# CINEGATE-DISCOVERY

> Registro de serviços (Eureka Server) e painel de monitoramento (Spring Boot Admin) da plataforma.

## Objetivo
Permitir que os serviços se encontrem sem endereço fixo: cada serviço sobe em porta aleatória, registra-se aqui, e o
ROUTER (Zuul/Ribbon) descobre as instâncias pelo nome (`CINEGATE-<NOME>`).

## Funcionalidades
- Eureka Server em `:33000`, protegido pela credencial `eureka.security.login` (env `EUREKA_USERNAME`/`EUREKA_PASSWORD`):
  - **basic auth** para as máquinas (clientes Eureka, status check do ROUTER, actuator, scripts): 401 com
    `WWW-Authenticate` sem a credencial, como antes;
  - **login por formulário com sessão** para o navegador (spec 038): página pedindo HTML vai para `/admin/login`, a
    tela do Admin; o "Logout" do menu (`POST /admin/logout`) encerra a sessão e volta para `/admin/login?logout`. A mesma
    sessão abre o painel do Eureka (`/`). XHR da UI sem sessão recebe 401 sem o diálogo de basic do navegador;
  - `ForwardedHeaderFilter`: pelo ROUTER, os redirecionamentos (login, logout, página pedida) usam o `X-Forwarded-Host`
    do Zuul e ficam em `:33001`.
- **Spring Boot Admin** 2.0.6 embutido (spec 038, desenho do `spring-boot-admin-demo` do usuário) em `/admin`, com o
  mesmo usuário e senha do Eureka (tela de login do Admin): `http://localhost:33000/admin` (direto) ou `http://localhost:33001/admin` (pelo ROUTER,
  rota `zuul.routes.admin`, sem Access-Code). Descobre as aplicações pelo próprio registro
  (`eureka.client.fetchRegistry=true`) e mostra status, health com detalhes, info e métricas de cada uma (o actuator
  dos serviços segue limitado a `health,info,metrics,prometheus`; as abas de env, loggers, threads etc. ficam
  vazias). O discovery aparece no painel lendo o próprio actuator com o login dos metadados `user.name`/`user.password`.
  A UI usa base relativa (`/admin/`); a `spring.boot.admin.ui.public-url` só existe a partir do Admin 2.1.
  O link de cada aplicação na lista abre o **Swagger UI do serviço pelo ROUTER** (`admin/DocumentationLinkServiceInstanceConverter`,
  propriedades `cinegate.admin.documentation-url` e `cinegate.admin.documented-services`); sem ele, o link ia para a
  raiz da instância (`http://ip:porta/`), que não tem mapeamento (404). Serviço sem Swagger (AUTHORIZATOR, RULES, ROUTER,
  DISCOVERY) mostra o link do health. Serviço novo com Swagger entra em `cinegate.admin.documented-services`.
- A mesma credencial é usada pelo ROUTER para o status check dos serviços (`{path}/cinegate-status`).

## Dados e dependências
Sem banco. Não chama nenhum serviço; todos os outros (menos o PARTNER-SIMULATOR) dependem dele.

## Testes
20 testes: contexto real do Eureka em porta aleatória, com e sem basic auth (`SecurityConfigTest`), o Spring Boot
Admin (`AdminServerTest`: UI e API em `/admin` só com o login, base relativa, Eureka inalterado) e o login do navegador
(`AdminLoginTest`: redirecionamento para o login, senha errada, login, logout que encerra a sessão, redirecionamento
pelo ROUTER, máquinas com basic e XHR com 401 sem diálogo) e o link das aplicações
(`DocumentationLinkServiceInstanceConverterTest`: Swagger pelo ROUTER, health e actuator inalterados).

## Pontos de atenção
- Instância única, sem modo cluster. O `fetchRegistry=true` existe para o Spring Boot Admin enxergar os serviços.
- O Admin guarda os eventos em memória: o histórico do painel começa a cada subida do discovery.
- As atualizações ao vivo do painel são Server-Sent Events; pelo ROUTER, passam pelo `EventStreamResponseFilter`
  (spec 038), que faz o `flush` a cada evento.
- O CINEGATE-PARTNER-SIMULATOR não aparece no painel: é o sistema externo do parceiro, fora do Eureka (spec 038, D3).
- Futuro (spec 012): em Kubernetes, avaliar se o Eureka continua ou se o DNS do cluster substitui (fora da 004, que mantém o Eureka).
