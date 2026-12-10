---
name: new-service
description: Checklist para criar um novo microsserviço no CineGate ou expor um novo endpoint/rota atrás do CINEGATE-ROUTER (Zuul), incluindo Eureka, status check, banco, rotas, testes de fluxo e collections. Use quando o usuário pedir um novo serviço, nova rota ou integrar algo ao router.
---

# Novo microsserviço / nova rota

Exija uma spec aprovada (skill `spec`) antes de começar. Referência: **`platform/cinegate-users`** (serviço simples) e
**`platform/cinegate-user-addresses`** (chama outros serviços via `RouterClient`).

## Novo serviço
1. Crie `platform/cinegate-<nome>` copiando a estrutura de referência:
   - `pom.xml`: Boot 2.0.1.RELEASE, Java 1.8, Spring Cloud Finchley.RC1, artifactId `CINEGATE-<NOME>`.
   - Pacote `com.huntercodexs.cinegate.<nome>`: `config/cinegate` (status `/**/cinegate-status`), `config/error`
     (`ApiError` com a próxima faixa livre, ver AGENTS.md), `controller`, `service`, `dto`, `mapper`, `database/*`
     e, se chamar outros serviços, `config/router/RouterClient` + `client/*`.
   - Ids públicos (spec 025): entidade exposta com `publicId` UUID (`domain/PublicId` copiado do `cinegate-users`),
     paths `/{id:" + PublicId.PATTERN + "}`, `findByPublicId`; o id `AUTO_INCREMENT` nunca sai do banco.
2. `application.properties`: `server.port=0`, `spring.application.name=CINEGATE-<NOME>`,
   `api.prefix=/huntercodexs/api/v1/cinegate` (prefixo único, spec 020; os controllers mapeiam o recurso, ex.: `${api.prefix}/tickets`), banco `cinegate_<nome>` com o usuário próprio
   (`${DB_USERNAME:cinegate_<nome>}` / `${DB_PASSWORD:cinegate_<nome>_pwd}`, spec 016), bloco Eureka/actuator igual
   aos serviços novos, springdoc (`/huntercodexs/api/v1/cinegate/docs/cinegate-<nome>/swagger-ui` e `/api-docs/cinegate-<nome>`).
   Inclua o serviço em `cinegate.admin.documented-services` do discovery (link do Swagger no Spring Boot Admin, spec 038)
   e copie `config/web/ForwardedHeadersConfig` (+ teste) do `cinegate-users`, para o Swagger anunciar o ROUTER (spec 039).
   O `env.sh` já faz o serviço escutar só em `127.0.0.1`; não o coloque em `PUBLIC_SERVICES`.
   Copie `config/correlation` (+ testes) do `cinegate-users` e use `logging.pattern.level=[%X{correlationId}] ...`
   (spec 040); jobs com `CorrelationId.runAsNew`, executores com `CorrelationId.propagate`.
3. `src/main/resources/database.sql` (DDL InnoDB) e o banco no mapa de
   `resources/support/docker/mysql/init/00-cinegate.sh`. Volumes existentes não recebem o seed, por isso
   `ddl-auto=update` cria as tabelas. O usuário do banco vem do `01-cinegate-users.sh` (todo banco `cinegate_*`; em volume
   existente, rodar `docker exec cinegate-mysql bash /docker-entrypoint-initdb.d/01-cinegate-users.sh`).
4. Testes (JUnit 4 + Mockito, sem banco/rede), obrigatórios:
   - Unitários de domínio, services e clients.
   - **De fluxo**: controller com MockMvc e `RouterClient`/clients/gateways/repositórios mockados, cobrindo o caminho
     feliz e os erros (`errorCode`). Eles substituem os antigos smoke tests externos.

## Integração
- ROUTER (`platform/cinegate-router/src/main/resources/application.properties`, arquivo **CRLF**): rotas
  **uma rota por recurso** `zuul.routes.cinegate-<nome>[-<recurso>].*` (`/huntercodexs/api/v1/cinegate/<recurso>/**`; recursos internos em
  `/huntercodexs/api/v1/cinegate/internal/<recurso>/**`) e as de documentação `zuul.routes.cinegate-<nome>-docs.*` (`/huntercodexs/api/v1/cinegate/docs/cinegate-<nome>/**`)
  e `zuul.routes.cinegate-<nome>-api-docs.*` (`/api-docs/cinegate-<nome>/**`), todas com `strip-prefix=false` e
  `sensitive-headers=` vazio. O recurso não pode colidir com o de outro serviço (cada recurso tem um único dono).
  Recurso novo em serviço existente também exige rota nova (e, se o Access-Code tiver `allowedRoutes`, o seed).
- `pom.xml` da raiz (`<module>platform/cinegate-<nome></module>`) e `resources/support/scripts/env.sh` (`APP_SERVICES`).
- Regras de negócio no CINEGATE-RULES, se aplicável (`rules` / `rules_settings`, `serviceId` = `spring.application.name`).
- Sistema externo simulado (ex.: `partner-simulator`): em `simulators/<terceiro>/<sistema>` (site dele ao lado), sem
  `cinegate` no nome, pacote nem banco (banco e usuário criados por um script próprio em
  `resources/support/docker/mysql/init/`), porta fixa, sem Eureka/ROUTER, em `EXTERNAL_SERVICES` no `env.sh` (spec 044).

## Verificação e documentação
- `./mvnw clean package` verde. Depois, com a plataforma no ar (skill `run-local`), faça chamadas via `:33001` com
  `Access-Code` + `Bearer`.
- Requisições novas na collection Bruno (`resources/support/bruno/cinegate`, com `tests`/`docs`). Em seguida rode
  `python3 resources/support/scripts/generate-collections.py` para atualizar a Postman.
- Crie o `README.md` do serviço na pasta dele (mesma estrutura dos demais: objetivo, funcionalidades, API,
  dependências, dados, jobs, erros, pontos de atenção) e, ao mudar um serviço existente, atualize o README dele.
- Atualize o README da raiz (tabela de serviços com o link para o README do serviço, endpoints, Swagger), o AGENTS.md (tabela e faixa de erro), a baseline/
  `ESTADO-ATUAL.md` e a spec.
- Meça o consumo com o serviço novo no ar e atualize `resources/planning/requisitos-de-hardware.md` (tabela por
  processo, totais, histórico; o README resume o total). Cada JVM nova soma ~0,4 GB.
