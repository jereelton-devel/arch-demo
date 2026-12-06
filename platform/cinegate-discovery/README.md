# CINEGATE-DISCOVERY

> Registro de serviços (Eureka Server) da plataforma.

## Objetivo
Permitir que os serviços se encontrem sem endereço fixo: cada serviço sobe em porta aleatória, registra-se aqui, e o
ROUTER (Zuul/Ribbon) descobre as instâncias pelo nome (`CINEGATE-<NOME>`).

## Funcionalidades
- Eureka Server em `:33000`, protegido por basic auth (`eureka.security.login`, por env `EUREKA_USERNAME`/`EUREKA_PASSWORD`).
- Painel do Eureka também acessível pelo ROUTER em `/admin/**`.
- A mesma credencial é usada pelo ROUTER para o status check dos serviços (`{path}/cinegate-status`).

## Dados e dependências
Sem banco. Não chama nenhum serviço; todos os outros (menos o PARTNER-SIMULATOR) dependem dele.

## Testes
4 testes: contexto real do Eureka em porta aleatória, com e sem basic auth.

## Pontos de atenção
- Instância única, sem modo cluster (`registerWithEureka`/`fetchRegistry` de demonstração).
- Futuro (spec 012): em Kubernetes, avaliar se o Eureka continua ou se o DNS do cluster substitui (fora da 004, que mantém o Eureka).
