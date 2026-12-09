# CONTEXT — checkpoint do trabalho (2026-12-08, fim da sessão das specs 038, 039, 040 e da correção do banner)

Documento para retomar o trabalho em outra sessão sem o histórico da conversa. As regras gerais do repositório estão
no `AGENTS.md` (canônico) e no `CLAUDE.md`. O estado do projeto está em `resources/specs/ESTADO-ATUAL.md`, `ROADMAP.md`
e `BACKLOG.md`. As versões anteriores deste arquivo ficam no histórico do git.

**Branch:** `refactor/cinegate` (principal: `main`). Working tree **limpo**; `origin/refactor/cinegate` já está em
`c8f589f` (o push foi feito pelo usuário). Só este `CONTEXT.md` fica por commitar, se o usuário pedir.

**Commits desta sessão** (todos pedidos pelo usuário com "pode commitar"):

| Commit | Conteúdo |
|---|---|
| `2ab4b05` | Pendências da sessão anterior: cidade do cinema no back-office do Cine Demo e "Como testar" de cada caso de uso |
| `63b287b` | Spec 038: Spring Boot Admin 2.0.6 embutido no CINEGATE-DISCOVERY em `/admin`, também pelo ROUTER |
| `f779bdb` | Spec 038 R8: atualizações ao vivo do Admin pelo ROUTER (SSE, filtro `post` do Zuul) |
| `12874c3` | Spec 038 R9/R10: login por formulário e logout no navegador; link de cada serviço abre o Swagger UI pelo ROUTER |
| `5d62a0d` | Spec 039: usuário do operador, CSRF e bloqueio por tentativas no Admin/Eureka; `/admin` só de redes permitidas; serviços só em `127.0.0.1` |
| `8fd035b` | Spec 040: correlation-id `X-Correlation-Id` em todos os serviços, independente do Sleuth/Zipkin |
| `c8f589f` | Correção (spec 036): o catálogo de demonstração do simulador se renova sozinho (o banner da Home tinha sumido) |

**Plataforma no ar ao encerrar:** Docker (`cinegate-mysql`, `cinegate-mailpit`, `cinegate-app` :4200, `cine-demo`
:4300) e os 13 serviços (`start-all.sh`), todos com os jars da spec 040; o simulador já com a correção do catálogo.
Para parar: `resources/support/scripts/stop-all.sh`.

---

## 1. Objetivo do projeto ou atividade

**Projeto: CineGate.** Plataforma demonstrativa de microsserviços Java/Spring para venda de ingressos de cinema como
serviço. Requisitos em `resources/planning/planning-0001.md`.

**Forma de trabalho: spec-driven** (skill `spec`): a spec é aprovada pelo usuário antes de implementar. Respostas e
documentação em pt-BR; código, comentários, configuração, SQL, testes, Bruno e mensagens de commit em inglês.

**Terminologia do usuário:** **cliente**/**parceiro** = dono do cinema; **usuário** = quem compra (no código,
"cliente final", `customer`); **operador** = equipe da plataforma.

**Atividade desta sessão:**
1. Spec 038 (prioridade 0, pedida pelo usuário): Spring Boot Admin no discovery, como no desenho original.
2. Achados do usuário no Admin (SSE, logout, link dos serviços) → R8–R10 da 038.
3. Spec 039: segurança do Admin/Eureka e acesso direto aos serviços.
4. Spec 040: rastreador de transações (correlation-id) em todos os serviços.
5. Banner da Home sumido → catálogo de demonstração renovável no simulador.

**Fase do usuário:** ele está revisando escopo, negócio, regras, usabilidade e os casos de uso
(`resources/specs/CASOS-DE-USO.md`), testando no navegador. O retorno dessa revisão **ainda está pendente**.

## 2. Contexto técnico e arquitetural

- Stack: Java 8, Spring Boot 2.0.1, Spring Cloud Finchley RC1 (ROUTER: M9, Zuul 1), Eureka, OAuth2 legado, MySQL :3708,
  Spring Security 5.0.4, Tomcat 8.5.29, springdoc 1.6.4. JDK em `~/.jdk/jdk1.8.0_212`; Maven `./mvnw`.
- 13 serviços Maven independentes em `platform/`; o POM da raiz só agrega.
- Todo tráfego da plataforma passa pelo CINEGATE-ROUTER :33001 (prefixo `/huntercodexs/api/v1/cinegate`).
- CINEGATE-DISCOVERY :33000 = Eureka + **Spring Boot Admin 2.0.6** em `/admin` (também `http://localhost:33001/admin`).
- PARTNER-SIMULATOR :33010 (`/partner-simulator/api`, `X-Api-Key`) = sistema externo dos cinemas, fora do Eureka/ROUTER;
  dois inquilinos: `CINE-DEMO` (São Paulo) e `CINE-CENTRO` (Rio).
- Frontends: `frontend/cinegate-app` (Flutter, :4200) e `frontend/cine-demo` (Angular, :4300).
- Rede local (039): pelos scripts, só o ROUTER escuta em todas as interfaces; discovery, simulador e serviços escutam
  em `127.0.0.1` (`service_java_opts`, `CINEGATE_BIND_ADDRESS`, `PUBLIC_SERVICES` em `env.sh`).

## 3. Requisitos funcionais e não funcionais

**Spec 038** (`038-spring-boot-admin.md`, concluída): R1 Admin em `/admin` sem mudar o Eureka; R2 autenticação (hoje
pela 039); R3 lista as aplicações com health/info/métricas; R4 discovery UP no painel; R5 atalho `/admin` no ROUTER
sem Access-Code/token/status check, com as proteções de path (`50008`), só `/admin` e `/admin/...`; R6 UI pelo ROUTER
(base relativa da 2.0.6); R7 actuator continua `health,info,metrics,prometheus`; R8 SSE pelo ROUTER
(`EventStreamResponseFilter`); R9 login por formulário + logout (máquinas seguem com basic); R10 link do serviço =
Swagger UI pelo ROUTER (sem Swagger → health).

**Spec 039** (`039-seguranca-do-admin-e-do-discovery.md`, concluída): R1 usuário humano `cinegate.admin.username` /
`cinegate.admin.password-hash` (BCrypt, papel `ADMIN`); R2 usuário de máquina (`eureka.security.*`, papel `EUREKA`) só
em `/eureka/**` e `/actuator/**` (painel e `/admin` → 403); R3 `DelegatingPasswordEncoder`; R4 CSRF
(`CookieCsrfTokenRepository`, ignora `/eureka/**`, `/admin/instances`, `/actuator/**`); R5 bloqueio após 5 erros em
15 min por 15 min (`cinegate.admin.max-failed-attempts`, `failure-window`, `lock-duration`; em memória); R6
`router.admin.allowed-networks` (CIDR, `remoteAddr`, ignora `X-Forwarded-For`; fora → 403 `50015`); R7 nenhuma outra
rota muda; R8/R9 serviços só em `127.0.0.1`; R10 Swagger pelo ROUTER anuncia o ROUTER (`ForwardedHeaderFilter`);
R11 docs.

**Spec 040** (`040-correlation-id.md`, concluída): header `X-Correlation-Id`, chave MDC `correlationId`, id = 32 hex
minúsculos (UUID aceito e normalizado; inválido trocado). Toda resposta do ROUTER traz o header (inclusive recusas,
erros, preflight e `/admin`); só o ROUTER o devolve. Passa nas chamadas entre serviços, threads de executor, jobs (id
novo por rodada) e no simulador; não vai a terceiros (ViaCEP). Linha de acesso por requisição no ROUTER
(`router.access-log.enabled`, env `ROUTER_ACCESS_LOG_ENABLED`). Decisões aprovadas D1–D7 (D1 mecanismo próprio; D2
aceita id válido do cliente; D3 simulador incluído; D4 só header; D5 frontends → BACKLOG; D6 access log no ROUTER;
D7 prioridade 0).

**Correção do catálogo (spec 036):** o cinema sem sessão futura dos filmes de demonstração (agendada, começando a mais
de `partner.demo.catalog-lead-minutes`=120) ganha um novo dia delas, amanhã (UTC), na subida e a cada 10 min.

## 4. Decisões técnicas tomadas e suas justificativas

| Decisão | Justificativa / origem |
|---|---|
| Spring Boot Admin embutido no discovery, prioridade 0, exceção ao portão de ferramentas | Decisão do usuário (2026-12-08): faz parte do desenho original |
| Na lista do Admin, link do serviço = Swagger (não health) | Usuário perguntou e decidiu manter o Swagger |
| Usuário do operador de demonstração: `cinegate-admin` / `cinegate-admin-demo-0001` (hash BCrypt em `cinegate.admin.password-hash`) | Spec 039; credencial só de demonstração |
| Usuário de máquina no formulário → volta a `/admin/login?error` e invalida a sessão (não Whitelabel 403) | Achado durante a 039 |
| `ForwardedHeaderFilter` nos 8 serviços com Swagger (não `server.use-forward-headers`) | springdoc monta a URL do servidor pelo `request.getRequestURL()` |
| `-Deureka.instance.ipAddress` (camelCase) no `env.sh` | O cliente Eureka da Finchley só lê assim; sem isso o discovery aparecia OFFLINE no Admin |
| Correlation-id **próprio**, sem Sleuth/Zipkin; `[%X{traceId}/%X{spanId}]` saiu do `logging.pattern.level` | Usuário: Sleuth e Zipkin devem sair do projeto no futuro (BACKLOG) |
| Classes do correlation-id copiadas por serviço (`config/correlation`), como o `PublicId` | Serviços Maven independentes |
| `RestTemplateCustomizer` cobre os `RestTemplate` do `RestTemplateBuilder`; `new RestTemplate()` para a plataforma recebe o interceptor explicitamente (`ZipkinConfig` do ROUTER, `RulesService.withCorrelationId` do POSTAL-CODE) | Clientes de terceiros não recebem o header |
| Só o ROUTER devolve o header | Evita header duplicado na resposta do Zuul |
| ROUTER registra também as próprias chamadas internas (status check, `check_token`) com o mesmo id | Mostra cada passo e o tempo; desligável |
| `DemoCatalogJob` sem `JobLock` | O simulador é um sistema externo de instância única, como o `ReservationExpirationJob` |
| "Amanhã" do catálogo em UTC | Comportamento que já existia; à noite (BRT) as sessões criadas são de dois dias à frente na data local |

**Descartadas** (não repetir):
- Spec 040 desenhada sobre o Sleuth (o usuário redirecionou para um mecanismo próprio).
- `spring.boot.admin.ui.public-url` (só existe a partir do Admin 2.1).
- `server.use-forward-headers` para o Swagger (não mudava a URL do springdoc).

## 5. Implementações realizadas

Tudo abaixo está **implementado e commitado**.

**DISCOVERY** (`platform/cinegate-discovery/.../config/`): Spring Boot Admin 2.0.6 (`AdminConfig`, lista dividida à
mão porque o `@Value` do Boot 2.0 não divide vírgulas); `security/SecurityConfig` (formulário + basic, CSRF, `/error`
liberado), `AdminSecurityProperties`, `LoginAttempts`, `LockingAuthenticationProvider`.

**ROUTER:** atalho `/admin` no `AccessControlRouterFilter`; `EventStreamResponseFilter` (SSE); `AllowedNetworks`
(`router.admin.allowed-networks`, `50015`); `config/correlation/CorrelationIdEdgeFilter` (primeiro filtro,
`HIGHEST_PRECEDENCE`) e `CorrelationIdConfig`; `config/cors/CorsFilter` (permite e expõe `X-Correlation-Id`, ordem
`HIGHEST_PRECEDENCE + 1`); interceptor no `RestTemplate` do `config/tracing/ZipkinConfig`.

**Todos os 13 serviços:** `config/correlation/{CorrelationId, CorrelationIdFilter, CorrelationIdInterceptor,
CorrelationIdConfig}` (o ROUTER tem o filtro de borda no lugar do filtro comum), testes `CorrelationIdTest` e
`CorrelationIdFilterTest`; `logging.pattern.level=[%X{correlationId}] %-5p [%t] %C{2} - %m%n`.
- Jobs com `CorrelationId.runAsNew` (`run()` → `runRound()`): `OrderReconciliationJob`, `PixExpirationJob`,
  `SimulatedPixSettler`, `PartnerEventForwardJob`, `ReservationExpirationJob`, `DemoCatalogJob`.
- Executores com `CorrelationId.propagate`: `OrderNotifier` (PAYMENT), `PartnerEventForwarder` (PI), `PlatformNotifier`
  (simulador).

**Serviços com Swagger:** `ForwardedHeadersConfig` (039).

**`env.sh`:** `CINEGATE_BIND_ADDRESS`, `PUBLIC_SERVICES`, `service_java_opts` (bind em `127.0.0.1` + `ipAddress`).

**Simulador (correção do banner):** `DemoDataLoader.ensureUpcomingCatalog()` (subida e job),
`job/DemoCatalogJob` (`partner.demo.catalog-job.enabled`, `interval-ms`=600000),
`ShowtimeRepository.findByTenantAndMovieTitleInAndStartsAtAfter`, `DemoDataLoaderTest` (+3).

**Bruno:** `23 Admin` (variáveis `adminUsername`/`adminPassword`) e `24 Correlation Id` (4 requisições); Postman
regenerada (356 requisições).

**Docs:** README (seções de acesso e "Como rastrear uma transação"), READMEs do discovery, ROUTER e simulador,
`AGENTS.md` (Admin, `50015`, bind local, regra do correlation-id), skills `run-local` e `new-service`,
`ESTADO-ATUAL`, `ROADMAP` (RF011, RF013), `CASOS-DE-USO` (UC-0068 Admin, UC-0069 rastrear transação; 69 casos:
46 ✅, 5 ⚠️, 18 🕓), `BACKLOG`, `ATUALIZACOES-PENDENTES` (inclui CI1), `requisitos-de-hardware.md` (038).
Evidência do banner: `resources/specs/evidencias/036/28-banner-catalogo-renovado.png`.

**Última verificação:**

| Verificação | Resultado |
|---|---|
| `./mvnw clean package` completo (spec 040) | BUILD SUCCESS, 1010 testes |
| Simulador depois da correção do catálogo | 180 testes |
| Bruno completa (spec 040 no ar) | 352 requisições / 755 asserts + pasta 24 (4/4), 0 falhas |
| No ar | header em 401/404/preflight/`/admin`; UUID normalizado; uma compra e um evento assíncrono rastreados por um único id nos logs; banner de volta na Home |

## 6. Arquivos e componentes envolvidos

Nada pendente de commit além deste `CONTEXT.md`. Principais pontos de código desta sessão:
- `platform/cinegate-discovery/src/main/java/.../discovery/config/{AdminConfig, security/*}`
- `platform/cinegate-router/src/main/java/.../router/config/{correlation/*, cors/CorsFilter, tracing/ZipkinConfig}`,
  `AllowedNetworks`, `EventStreamResponseFilter`, `AccessControlRouterFilter`
- `platform/*/src/main/java/.../config/correlation/*` e `src/test/java/.../config/correlation/*`
- `platform/*/src/main/resources/application.properties` (padrão de log; ROUTER: `router.access-log.enabled`,
  `router.admin.allowed-networks`; discovery: `cinegate.admin.*`; simulador: `partner.demo.catalog-*`)
- `platform/cinegate-partner-simulator/.../config/demo/DemoDataLoader.java`, `job/DemoCatalogJob.java`
- `resources/support/scripts/env.sh`
- `resources/support/bruno/cinegate/{23 Admin, 24 Correlation Id}`
- `resources/specs/{038,039,040}-*.md`, `036-vitrine-do-app-do-cliente.md`

## 7. Problemas encontrados e respectivas soluções

| Problema | Solução |
|---|---|
| Logout do Admin dava 404 e o navegador voltava ao painel | Login por formulário com sessão (038 R9) |
| Link do serviço no Admin abria `ip:porta/` com Whitelabel 404 | Link = Swagger UI pelo ROUTER (038 R10) |
| Painel do Admin não atualizava ao vivo pelo ROUTER | `EventStreamResponseFilter` descarrega o SSE (038 R8) |
| `@Value` com lista não dividia no Boot 2.0 | Divisão manual no `AdminConfig` |
| CSRF 403 virava 401 (a página de erro exigia login) | `/error` liberado |
| `index.html` do Admin sem `name="_csrf"` | Teste confere `parameterName: "_csrf"` |
| Swagger pelo ROUTER anunciava `ip:porta` do serviço | `ForwardedHeaderFilter` |
| Discovery OFFLINE no Admin | `-Deureka.instance.ipAddress` (camelCase) |
| Runner da Bruno sem `match` do chai | Usar `include` / regex com `.test()` |
| Banner da Home sumiu (as sessões com banner tinham passado; catálogo criado só uma vez) | `DemoCatalogJob` + `ensureUpcomingCatalog` |
| Reiniciar só um serviço | `source env.sh`; `kill $(cat $(pid_file <serviço>))`; esperar; `rm` do pid; `start-all.sh` (sobe só o que falta) |

**Ferramentas de verificação** (scratchpad da sessão, `/tmp/claude-1000/s/610266653496/scratchpad/`, podem sumir):
`cdp.py` e `shot.py` (Chrome headless + CDP, memória `flutter-web-visual-check`); `runner/run.mjs` (runner da Bruno,
memória `bruno-run-via-docker-node`; aceita `res.headers[...]`).

## 8. Pendências e atividades não concluídas

- **Revisão do usuário** dos casos de uso (`CASOS-DE-USO.md`) e do produto: retorno pendente.
- **BACKLOG desta sessão:**
  - frontends mostram o correlation-id nas telas de erro (040, D5; o Cine Demo fala com o simulador, que não devolve o
    header);
  - remover Sleuth e Zipkin dos serviços (dependências, `spring.sleuth.*`, `spring.zipkin.*`, `ZipkinConfig`/`Sampler`);
  - itens de segurança anotados na 039 (ex.: actuator com basic auth).
- `ATUALIZACOES-PENDENTES.md` com itens da 038/039/040 (CI1) para o usuário desenhar.
- Duplicação conhecida (sessão anterior): endereço do cinema no simulador **e** no PARTNER-INTEGRATION.
- Corrida intermitente `5020` na pasta 20 da Bruno (pré-existente, BACKLOG).

## 9. Próximos passos

**Primeira atividade ao retomar:** perguntar ao usuário como foi a revisão dos casos de uso e tratar o que ele
encontrou (ajustes no documento ou nas telas).

Depois, seguir o ROADMAP, bloco 1:
1. **Spec 035:** console de operação (UC-0043 a UC-0046).
2. **Spec 029, etapa 1:** cadastro do cliente (cinema) e aprovação pelo operador (UC-0001, UC-0005).

Escrever cada spec com a skill `spec` e implementar só depois da aprovação.

## 10. Observações importantes

- Não commitar nem dar push sem pedido explícito. Mensagens de commit em inglês, terminando com
  `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
- Preservar o final de linha: os `application.properties` legados (authorizator, discovery, postal-code, router,
  rules) são CRLF; os demais, LF. Conferir com `grep -c $'\r'` e `git diff --stat`.
- Não editar diagramas (anotar em `ATUALIZACOES-PENDENTES.md`); não usar `trash/`, `resources/diagrams/old/`,
  `tasks.ods`.
- Nenhuma versão de stack sobe e nenhuma ferramenta nova entra antes dos blocos 1 e 2 (exceções: Flutter, Angular no
  Cine Demo e o Spring Boot Admin da 038).
- Serviço novo: copiar `config/correlation` do `cinegate-users` e usar o padrão de log com `[%X{correlationId}]`; não
  colocá-lo em `PUBLIC_SERVICES` (escuta só em `127.0.0.1`).
- Login do Admin: operador `cinegate-admin` / `cinegate-admin-demo-0001`; o usuário de máquina do Eureka
  (`cinegate` / `1234567890-1111-2222-3411111-000001`) não abre o painel (403). Após 5 senhas erradas, bloqueio de 15 min (reiniciar o discovery limpa).
- `./mvnw clean` com os serviços no ar apaga os jars: parar antes ou reconstruir só o módulo.
- A Home do app só mostra o banner com sessões futuras dos filmes de demonstração; o `DemoCatalogJob` cuida disso.
- O ROUTER leva ~15–30 s para enxergar instâncias novas depois de um reinício.
- Pedidos de layout ambíguos: conferir a referência visual antes de implementar.
