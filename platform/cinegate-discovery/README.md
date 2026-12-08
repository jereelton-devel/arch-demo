# CINEGATE-DISCOVERY

> Registro de serviços (Eureka Server) e painel de monitoramento (Spring Boot Admin) da plataforma.

## Objetivo
Permitir que os serviços se encontrem sem endereço fixo: cada serviço sobe em porta aleatória, registra-se aqui, e o
ROUTER (Zuul/Ribbon) descobre as instâncias pelo nome (`CINEGATE-<NOME>`).

## Funcionalidades
- Eureka Server em `:33000`, protegido por basic auth (`eureka.security.login`, por env `EUREKA_USERNAME`/`EUREKA_PASSWORD`).
- **Spring Boot Admin** 2.0.6 embutido (spec 038, desenho do `spring-boot-admin-demo` do usuário) em `/admin`, com o
  mesmo basic auth do Eureka: `http://localhost:33000/admin` (direto) ou `http://localhost:33001/admin` (pelo ROUTER,
  rota `zuul.routes.admin`, sem Access-Code). Descobre as aplicações pelo próprio registro
  (`eureka.client.fetchRegistry=true`) e mostra status, health com detalhes, info e métricas de cada uma (o actuator
  dos serviços segue limitado a `health,info,metrics,prometheus`; as abas de env, loggers, threads etc. ficam
  vazias). O discovery aparece no painel lendo o próprio actuator com o login dos metadados `user.name`/`user.password`.
  A UI usa base relativa (`/admin/`); a `spring.boot.admin.ui.public-url` só existe a partir do Admin 2.1.
- A mesma credencial é usada pelo ROUTER para o status check dos serviços (`{path}/cinegate-status`).

## Dados e dependências
Sem banco. Não chama nenhum serviço; todos os outros (menos o PARTNER-SIMULATOR) dependem dele.

## Testes
9 testes: contexto real do Eureka em porta aleatória, com e sem basic auth (`SecurityConfigTest`), e o Spring Boot
Admin (`AdminServerTest`: UI e API em `/admin` só com o login, base relativa, Eureka inalterado).

## Pontos de atenção
- Instância única, sem modo cluster. O `fetchRegistry=true` existe para o Spring Boot Admin enxergar os serviços.
- O Admin guarda os eventos em memória: o histórico do painel começa a cada subida do discovery.
- As atualizações ao vivo do painel são Server-Sent Events; pelo ROUTER, passam pelo `EventStreamResponseFilter`
  (spec 038), que faz o `flush` a cada evento.
- O CINEGATE-PARTNER-SIMULATOR não aparece no painel: é o sistema externo do parceiro, fora do Eureka (spec 038, D3).
- Futuro (spec 012): em Kubernetes, avaliar se o Eureka continua ou se o DNS do cluster substitui (fora da 004, que mantém o Eureka).
