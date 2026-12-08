# 038 — Spring Boot Admin no CINEGATE-DISCOVERY

- **Status:** concluida
- **Data:** 2026-12-08
- **Origem:** RF013 / IMPL017/035 (monitoramento e manutenção), planning-0001; desenho do projeto do usuário
  [`spring-boot-admin-demo`](https://github.com/jereelton-devel/spring-boot-admin-demo)
- **Serviços afetados:** CINEGATE-DISCOVERY, CINEGATE-ROUTER
- **Depende de:** nenhuma
- **Prioridade:** **0**, na frente de todos os blocos do ROADMAP (decisão do usuário, 2026-12-08)

## Contexto

O CineGate nasceu do mesmo desenho do `spring-boot-admin-demo` do usuário, em que o Spring Boot Admin roda
**embutido no Eureka Server** (`@EnableEurekaServer` + `@EnableAdminServer`, `spring.boot.admin.context-path=/admin`)
e é acessado **pelo gateway Zuul** (`zuul.routes.admin.path=/admin/**` → discovery,
`spring.boot.admin.ui.public-url=http://<gateway>/admin`). Ele descobre as aplicações pelo próprio Eureka, sem
cliente do Admin nos serviços.

No CineGate só a rota ficou: o ROUTER tem `zuul.routes.admin.*` apontando para o CINEGATE-DISCOVERY desde o commit
inicial (`913ced5`), mas o discovery nunca recebeu a dependência nem a anotação. Hoje `http://localhost:33001/admin/`
responde `404 {"code":50003,"message":"status service (not found)"}`: o `AccessControlRouterFilter` procura
`/admin/cinegate-status` no discovery e não encontra. O usuário entende o Admin como parte do estado atual da
plataforma, não como evolução, e o colocou como prioridade 0.

Resultado esperado: painel do Spring Boot Admin em `http://localhost:33001/admin` (pelo ROUTER) e em
`http://localhost:33000/admin` (direto), com o login do Eureka, mostrando todos os serviços registrados (saúde,
detalhes, informações e métricas).

## Escopo

- Dentro:
  - `spring-boot-admin-starter-server` no CINEGATE-DISCOVERY, versão **2.0.x** (a linha compatível com o Spring Boot
    2.0.1; o demo usa 2.1.3 porque está no Boot 2.1.3). Nenhuma versão de stack muda.
  - `@EnableAdminServer` na `CinegateDiscoveryApplication`, `spring.boot.admin.context-path=/admin` e
    `spring.boot.admin.ui.public-url` pelo ROUTER (`${ADMIN_PUBLIC_URL:http://localhost:33001/admin}`).
  - Acesso pelo ROUTER: o `AccessControlRouterFilter` deixa passar `/admin` e `/admin/**` sem Access-Code, token nem
    status check, como já faz com o Swagger; a proteção é o basic auth do discovery (o mesmo login do Eureka).
  - O próprio discovery aparece no painel: o Admin lê o actuator dele com o login do Eureka (metadados
    `user.name`/`user.password` da instância).
  - Documentação: README da raiz (seção "Acessos pelo navegador"), README do discovery e do ROUTER, `ESTADO-ATUAL.md`,
    ROADMAP (RF013), `requisitos-de-hardware.md` (memória do discovery, medida de novo), anotação em
    `resources/diagrams/ATUALIZACOES-PENDENTES.md`, `AGENTS.md` (exceção ao portão de ferramentas).
- Fora (vai para `BACKLOG.md` se for relevante):
  - Notificações do Admin (e-mail, Slack etc.).
  - Prometheus/Grafana e OpenTelemetry (continuam na spec 007).
  - CINEGATE-PARTNER-SIMULATOR no painel: é o sistema **externo** do parceiro, fora do Eureka (ver D3).
  - Proteção do actuator nas portas dos serviços (hoje aberto na porta de cada um; segue para a spec 013).

## Requisitos

- [x] R1 — O CINEGATE-DISCOVERY sobe o Spring Boot Admin 2.0.x em `/admin`, junto do Eureka, sem mudar o Eureka
  (`/eureka/**`, painel em `/`, basic auth).
- [x] R2 — `/admin/**` exige o basic auth do Eureka (`eureka.security.login`); sem ele, 401.
- [x] R3 — O Admin lista todas as aplicações registradas no Eureka (os 12 serviços da plataforma), com status,
  health com detalhes, info e métricas.
- [x] R4 — O CINEGATE-DISCOVERY aparece no painel com status UP (o Admin usa o login do Eureka no actuator dele).
- [x] R5 — Pelo ROUTER, `http://localhost:33001/admin` abre o painel: o filtro não exige Access-Code nem token em
  `/admin` e `/admin/**`, não faz o status check, e repassa o `Authorization` (basic) ao discovery
  (`sensitive-headers=` vazio, já configurado). O atalho segue as mesmas proteções de path do Swagger
  (`normalizedPath`: `;`, separadores codificados e dot-segments → 400 `50008`), e só vale para `/admin` exato ou
  `/admin/...` (ex.: `/administrator` continua no fluxo normal).
- [x] R6 — A UI funciona pelo ROUTER. ~~`spring.boot.admin.ui.public-url`~~: a propriedade só existe a partir do Admin
  2.1; na 2.0.6 a UI usa base relativa (`<base href="/admin/">`), que já resolve pelo ROUTER (ver Riscos e decisões).
- [x] R8 — (pedido do usuário depois da conclusão, 2026-12-08) As atualizações ao vivo do painel (Server-Sent Events)
  chegam também pelo ROUTER: filtro `post` `EventStreamResponseFilter`, só para `text/event-stream`.
- [x] R9 — (achado do usuário, 2026-12-08: o "Logout" do Admin caía num 404 em `/admin/logout` e o navegador voltava
  ao painel) Login por formulário com sessão para o navegador e logout que encerra a sessão, como recomenda o Spring
  Boot Admin; as máquinas continuam com basic auth (401 + `WWW-Authenticate`). Redirecionamentos pelo ROUTER ficam no
  ROUTER (`ForwardedHeaderFilter`).
- [x] R10 — (achado do usuário, 2026-12-08: o link de cada aplicação na lista do Admin abria `http://ip:porta/` do
  serviço, com Whitelabel 404) O link abre o Swagger UI do serviço pelo ROUTER; serviço sem Swagger mostra o link do
  health. Health e actuator lidos pelo Admin continuam na instância.
- [x] R7 — Exposição do actuator dos serviços conforme a decisão D2 (a): a regra `health,info,metrics,prometheus` fica; nenhum serviço muda.

## Contratos

- **Rotas Zuul (ROUTER):** `zuul.routes.admin.*` já existe (`/admin/**` → `CINEGATE-DISCOVERY`, `strip-prefix=false`,
  `sensitive-headers=`). Sem rota nova.
- **Filtro do ROUTER:** novo atalho `isAdminPath(path)` (`^/admin(/.*)?$`), ao lado do `isDocumentationPath`.
  Nenhum código de erro novo.
- **Endereços:**
  - `http://localhost:33001/admin` (pelo ROUTER) e `http://localhost:33000/admin` (direto), basic auth
    `cinegate` / `1234567890-1111-2222-3411111-000001` (`EUREKA_USERNAME` / `EUREKA_PASSWORD`).
  - API do Admin (usada pela UI): `/admin/applications`, `/admin/instances`, `/admin/instances/events` (SSE).
- **Propriedades novas (CINEGATE-DISCOVERY, `application.properties`, LF):**
  - `spring.boot.admin.context-path=/admin`
  - `eureka.instance.metadata-map.user.name=${eureka.security.username}` e
    `eureka.instance.metadata-map.user.password=${eureka.security.password}` (credencial do actuator do discovery
    para o Admin; o Admin não envia esse login aos demais serviços, que não têm os metadados)
- **Variável de ambiente nova:** nenhuma (a `ADMIN_PUBLIC_URL` prevista caiu com a `public-url`, ver R6).
  `eureka.client.fetchRegistry` passou a `true` no discovery, para o Admin enxergar os serviços.
- **Banco:** nenhum. O Admin guarda os eventos em memória.

## Plano

1. **Discovery:** dependência `de.codecentric:spring-boot-admin-starter-server` 2.0.x (a última da linha 2.0,
   conferida no Maven Central) no `pom.xml` (CRLF), `@EnableAdminServer` e as propriedades. Build do módulo.
2. **Testes do discovery** (contexto real em porta aleatória, como o `SecurityConfigTest`): `/admin` sem credencial →
   401; com o login → 200 (HTML da UI); `/admin/applications` com o login → 200 (JSON); `/eureka/apps` e o
   painel do Eureka continuam iguais.
3. **ROUTER:** atalho `isAdminPath` no `AccessControlRouterFilter`. Testes: unitários do padrão (`/admin`,
   `/admin/`, `/admin/applications`, `/administrator` fora, `/x/admin` fora) e `run()` completo com `/admin/**`
   repassado sem Access-Code nem status check (`RestTemplate` mockado sem chamadas), e path inválido → `50008`.
4. **Actuator dos serviços** conforme D2.
5. **Verificação na plataforma no ar:** `stop-all.sh`, `./mvnw clean package`, `start-all.sh`; painel pelo ROUTER e
   direto, com os 12 serviços UP, health com detalhes e métricas; capturas em `resources/specs/evidencias/038/`.
   Confirmar que o SSE (`/admin/instances/events`) funciona pelo Zuul (ver risco R-SSE).
6. **Documentação** listada no escopo; nova medição de memória do discovery.

## Critérios de aceite

- [x] Testes do discovery (Admin com e sem login, Eureka inalterado) e do ROUTER (atalho `/admin`) passando.
- [x] `./mvnw clean package` verde.
- [x] Collection Bruno completa sem falhas (nenhum contrato de API muda; confirma que o atalho não afetou as rotas).
  Pasta nova `23 Admin`: sem login → 401, UI e `GET /admin/applications` pelo ROUTER e direto, `/administrator` fora do atalho.
- [x] Painel aberto no navegador pelo ROUTER e direto, com os 12 serviços UP (capturas em `evidencias/038/`).
- [x] README, `ESTADO-ATUAL.md`, ROADMAP, `requisitos-de-hardware.md`, `ATUALIZACOES-PENDENTES.md` e `AGENTS.md`
  atualizados.

## Decisões (aprovadas pelo usuário em 2026-12-08)

- **D1 — Onde roda o Admin.** **Aprovado:** **embutido no CINEGATE-DISCOVERY**, como no demo do usuário (sem JVM nova,
  rota `/admin` já existente). Alternativa: serviço próprio `cinegate-admin` (mais uma JVM, ~300–400 MB).
- **D2 — Actuator dos serviços.** O `AGENTS.md` limita a exposição a `health,info,metrics,prometheus`; o demo usa
  `*`.
  - (a) **Manter a regra** (**aprovado**): o painel mostra status, health com detalhes, info e métricas (JVM, HTTP,
    banco); as abas de env, loggers, threads, beans, mappings e heap dump ficam vazias. Nenhum serviço muda.
  - (b) **Abrir mais endpoints de leitura** (`loggers,threaddump,mappings,env,configprops,httptrace`), sem
    `heapdump`/`shutdown`: o painel fica completo, mas o actuator hoje é aberto na porta de cada serviço e o `env`
    mostra configuração (o Spring mascara as chaves com `password`/`secret`/`key`). Exige mudar a regra do
    `AGENTS.md` e os 12 `application.properties`.
  - (c) **`*` como no demo.** Não recomendado pelo mesmo motivo, mais o `heapdump` (memória do processo).
- **D3 — PARTNER-SIMULATOR.** **Aprovado:** **fora do painel**, por ser o sistema externo do parceiro (fora do Eureka).
  Alternativa: incluí-lo por configuração estática no Admin, marcado como externo.
- **D4 — Exceção ao portão de ferramentas.** **Aprovado.** O Admin é ferramenta nova antes dos blocos 1 e 2; a decisão do usuário
  (2026-12-08, prioridade 0) é registrada como exceção no `AGENTS.md` e no ROADMAP, como já foi feito com o Flutter.

## Riscos e decisões

| Data | Decisão / risco | Motivo |
|---|---|---|
| 2026-12-08 | Prioridade 0, na frente de todos os blocos | Decisão do usuário: o Admin pertence ao estado atual da plataforma (desenho original, rota `/admin` órfã) |
| 2026-12-08 | Seguir o desenho do `spring-boot-admin-demo` | Decisão do usuário |
| 2026-12-08 | SBA 2.0.x, não 2.1.x | O 2.1 exige Boot 2.1; a stack (Boot 2.0.1) não sobe |
| 2026-12-08 | Risco R-SSE: a UI usa Server-Sent Events (`/admin/instances/events`); pelo Zuul (Finchley.M9) a resposta pode ficar presa no buffer ou cair no timeout do Hystrix/Ribbon | Verificar no passo 5. Se falhar, ajustar o timeout da rota `admin` ou documentar o acesso direto em `:33000/admin` como principal |
| 2026-12-08 | **R-SSE confirmado:** pelo ROUTER, o stream SSE não entrega nem os headers em 75 s (direto, o `:ping` chega em segundos). Causa: o `SendResponseFilter` do Zuul 1 copia a resposta sem `flush`, e os eventos ficam no buffer de 8 KB do Tomcat. Timeout não resolve. A UI abre pelo ROUTER com o estado do momento (as listas vêm por JSON), mas não se atualiza sozinha | Primeiro documentado (recarregar pelo ROUTER) e levado ao BACKLOG; **corrigido no mesmo dia a pedido do usuário** com o `EventStreamResponseFilter` (R8) |
| 2026-12-08 | Risco das dependências: o Admin 2.0.6 traz WebFlux/reactor-netty e Thymeleaf | `dependency:tree` conferido: o servlet continua sendo o Tomcat 8.5.29 (com web + webflux, o Boot escolhe o servlet); Eureka inalterado (`AdminServerTest.eurekaKeepsWorkingNextToTheAdmin` + `SecurityConfigTest`) |
| 2026-12-08 | `spring.boot.admin.ui.public-url` do demo não existe na linha 2.0 | Removida; a base relativa `/admin/` funciona direto e pelo ROUTER (teste `adminUiUsesARelativeBaseSoItWorksThroughTheRouter`) |
| 2026-12-08 | `eureka.client.fetchRegistry=true` no discovery (antes `false`, "instância única") | O Admin descobre as aplicações pelo `DiscoveryClient`, que precisa do registro buscado (como no demo) |

## Registro de execução

| Data | O que foi feito | Verificação |
|---|---|---|
| 2026-12-08 | Spec aprovada pelo usuário com D1 embutido, D2 (a), D3 fora e D4 registrada | — |
| 2026-12-08 | Spec escrita (rascunho) a partir do demo do usuário e do levantamento do discovery, do filtro do ROUTER e do actuator dos 12 serviços (todos com `health/info/metrics` 200 na própria porta; o discovery exige o basic) | — |
| 2026-12-08 | Discovery: `spring-boot-admin-starter-server` 2.0.6, `@EnableAdminServer`, `context-path=/admin`, `fetchRegistry=true`, metadados `user.name`/`user.password` (CRLF preservado); `AdminServerTest` (5 testes) | `./mvnw -pl platform/cinegate-discovery test`: 9 testes verdes |
| 2026-12-08 | ROUTER: atalho `isAdminPath` (`^/admin(/.*)?$`) no `AccessControlRouterFilter`, depois da validação do path e dos headers proibidos; testes do padrão e do `run()` (repasse sem Access-Code/status check, `50008` com `;` e `..`, `/administrator` fora) | `./mvnw -pl platform/cinegate-router test`: 81 testes verdes |
| 2026-12-08 | `./mvnw -o clean package` completo com os serviços parados | BUILD SUCCESS, 13 módulos, 795 testes, 0 falhas |
| 2026-12-08 | Plataforma no ar: `/admin` pelo ROUTER e direto (401 sem login, 200 com), 12 aplicações UP (inclusive o DISCOVERY), detalhes do USERS com health/info/métricas; SSE pelo ROUTER não entrega (R-SSE), direto entrega | Capturas `evidencias/038/01-admin-pelo-router.png`, `02-admin-direto.png`, `03-detalhes-users-pelo-router.png` |
| 2026-12-08 | Collection Bruno completa (pastas 01–23), runner mínimo em Node | 349 requisições / 750 asserts: 1 falha de ambiente (`22 .../Media Is Served With CORS`: os containers dos frontends tinham sido parados pelo `stop-all.sh`); com o `start-app.sh --no-build`, a pasta 22 passou (22/22). Pasta 23: 5/5 |
| 2026-12-08 | Memória medida: discovery 432 MB de RSS (antes 351), 101 threads, metaspace 79 MB | `requisitos-de-hardware.md` atualizado |
| 2026-12-08 | Docs: README (Acessos pelo navegador, tabela de serviços), READMEs do discovery e do ROUTER, `AGENTS.md` (tabela e exceção ao portão), ESTADO-ATUAL, ROADMAP (prioridade 0), CASOS-DE-USO (UC-0068), BACKLOG (SSE pelo ROUTER), ATUALIZACOES-PENDENTES (SB1–SB2), skill `run-local`, Postman regenerada | — |
| 2026-12-08 | Commit `63b287b` (Admin no discovery, atalho `/admin`) | — |
| 2026-12-08 | R8, a pedido do usuário: `EventStreamResponseFilter` no ROUTER (filtro `post`, ordem `SEND_RESPONSE_FILTER_ORDER - 1`): para `text/event-stream` sem gzip, escreve os headers, `flushBuffer()` e copia o stream com `flush` a cada leitura; fecha o stream do serviço e esvazia o contexto (o `SendResponseFilter` não roda). Demais respostas inalteradas | `EventStreamResponseFilterTest` (6 testes; sem o `flush`, o teste do defeito falha); ROUTER: 87 testes verdes |
| 2026-12-08 | Verificação no ar: pelo ROUTER, headers na hora e `:ping` a cada poucos segundos; com o stream aberto, o MAILER derrubado chegou como `UNKNOWN` em ~16 s; a UI aberta pelo ROUTER com o MAILER fora passou sozinha a "12 aplicações, all up" quando ele voltou, sem recarregar | Captura `evidencias/038/04-atualizacao-ao-vivo-pelo-router.png` |
| 2026-12-08 | Collection Bruno completa com o `EventStreamResponseFilter` no ar | 349 requisições / 750 asserts, 0 falhas |
| 2026-12-08 | Commit `f779bdb` (eventos ao vivo pelo ROUTER) | — |
| 2026-12-08 | R9, achado do usuário: com só basic auth, o "Logout" do Admin (`POST /admin/logout`) dava 404 e o navegador reenviava a credencial guardada. `SecurityConfig` do discovery: `formLogin` na página `/admin/login` do Admin, `logout` em `/admin/logout` → `/admin/login?logout`, `httpBasic` mantido; pontos de entrada explícitos (HTML → login, XHR → 401 sem `WWW-Authenticate`, resto → basic), porque com o `formLogin` o padrão do Spring Security mandava as máquinas sem credencial para o login (302 em vez de 401, pego pelos testes); `ForwardedHeaderFilter` para os redirecionamentos pelo ROUTER. Efeito colateral: no navegador, o painel do Eureka (`:33000/`) também passa pela tela de login do Admin | `AdminLoginTest` (7 testes); discovery: 16 testes verdes |
| 2026-12-08 | Verificação no ar pelo ROUTER: sem sessão → `/admin/login`; login → painel com 12 aplicações; logout → "Logout successful"; voltar ao `/admin` pede o login de novo; `/admin/applications` sem sessão → login; máquinas sem credencial → 401 | Capturas `evidencias/038/05-login-do-admin-pelo-router.png` e `06-logout-do-admin.png` |
| 2026-12-08 | Collection Bruno completa com o login por formulário no ar | 349 requisições / 750 asserts, 0 falhas |
| 2026-12-08 | R10, achado do usuário: o link da aplicação na lista do Admin é o `serviceUrl` do registro, que o conversor padrão do Eureka monta com a raiz da instância (`http://ip:porta/`, sem mapeamento nos serviços → 404, e fora do ROUTER). `DocumentationLinkServiceInstanceConverter` (substitui o `EurekaServiceInstanceConverter`, bean em `admin/AdminConfig`): `serviceUrl` = Swagger UI pelo ROUTER para os serviços de `cinegate.admin.documented-services`, vazio para os demais (a UI mostra o health); health e `managementUrl` inalterados. No Boot 2.0 o `@Value` não divide lista por vírgula (pego pelo teste de contexto): a divisão é feita no `AdminConfig` | `DocumentationLinkServiceInstanceConverterTest` (3 testes) e `AdminServerTest` (+1); discovery: 20 testes verdes |
| 2026-12-08 | Verificação no ar pelo ROUTER: 12 aplicações UP; 8 links abrem o Swagger pelo ROUTER (clique no USERS → Swagger do USERS); AUTHORIZATOR, RULES e ROUTER abrem o JSON do health, DISCOVERY pede o login; clique na linha → detalhes da instância (health, info, métricas) | Capturas `evidencias/038/07-links-das-aplicacoes.png`, `08-link-abre-o-swagger.png`, `09-detalhes-do-servico.png` |
| 2026-12-08 | Bruno `23 Admin` com o R10 no ar (asserts novos: link do USERS = Swagger pelo ROUTER; RULES sem link) e Postman regenerada | 5 requisições / 11 asserts, 0 falhas |
