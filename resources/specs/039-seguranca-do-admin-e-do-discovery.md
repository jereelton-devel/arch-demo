# 039 — Segurança do Spring Boot Admin, do Eureka e do acesso direto aos serviços

- **Status:** concluida
- **Data:** 2026-12-08
- **Origem:** RF011 / IMPL015/033 (segurança), planning-0001; avaliação pedida pelo usuário depois da spec 038
- **Serviços afetados:** CINEGATE-DISCOVERY, CINEGATE-ROUTER; scripts locais (`env.sh`) e os 8 serviços com Swagger
  (só propriedade, R10)
- **Depende de:** 038
- **Prioridade:** **0**, logo depois da 038 (D1, aprovada pelo usuário em 2026-12-08)

## Contexto

O usuário perguntou se o Spring Boot Admin e o Eureka estão seguros. A verificação com a plataforma no ar
(2026-12-08) mostrou que tudo **pede credencial** (sem ela: 401 ou tela de login) e que o Admin **só lê** (actuator
limitado a `health,info,metrics,prometheus`). Mas apareceram estes pontos fracos:

1. **Acesso direto aos serviços, sem o ROUTER.** Os serviços escutam em todas as interfaces e se registram no Eureka
   com o IP da rede (`192.168.15.26`). `GET .../partners` direto no PARTNER-INTEGRATION, sem token e sem Access-Code:
   **200 com os dados dos parceiros**; `actuator/metrics` dos serviços também responde 200 sem credencial. Quem está
   na mesma rede pula o Access-Code, o `check_token` e as regras do ROUTER. Problema anterior à 038.
2. **Uma senha só para pessoas e máquinas.** Os 13 serviços e o status check do ROUTER conhecem a senha que abre o
   Admin e o painel do Eureka. Ela também remove serviços do registro (`DELETE /eureka/apps/...`).
3. **Senha em texto puro** na configuração (`NoOpPasswordEncoder`) e nos metadados do discovery no registro do Eureka
   (`user.password`; o Admin mascara, o `/eureka/apps` não).
4. **Sem limite de tentativas:** 6 senhas erradas seguidas, 6 respostas 401, nenhum bloqueio.
5. **CSRF desligado** (`csrf().disable()`); o Admin 2.0.6 já suporta o token (campo `_csrf` no `login.html`, cookie
   `XSRF-TOKEN` na UI).
6. **`/admin` publicado no ROUTER**, a porta de entrada pública, sem Access-Code (decisão da 038), para qualquer
   origem.
7. **Swagger aberto pelo ROUTER anuncia o servidor direto** (`Servers: http://192.168.15.26:<porta>`): o botão de
   testar chama o serviço sem o ROUTER.
8. **Sem HTTPS:** senha (basic) e cookie de sessão trafegam abertos.

Resultado esperado: Admin e painel do Eureka só para o operador (usuário próprio, senha com hash, bloqueio por
tentativas, CSRF, rede permitida); credencial de máquina só para o que as máquinas usam; serviços alcançáveis só
pelo ROUTER (na máquina local, só pela própria máquina).

Sem versão nova e sem dependência nova: tudo com o Spring Security que o discovery já tem, um filtro Zuul no ROUTER e
propriedades/scripts.

## Escopo

- Dentro: itens 1 a 7 acima (requisitos R1–R10).
- Fora:
  - **HTTPS** (item 8): já está na spec 013 (segurança da borda, HTTPS, cookies seguros); em produção é terminado na
    entrada do cluster (spec 012).
  - Isolamento de rede em produção (Kubernetes `NetworkPolicy`: só o ROUTER fala com os serviços): spec 012. Esta spec
    resolve a máquina local e deixa o desenho anotado.
  - Basic auth no actuator dos 9 serviços sem Spring Security (exigiria a dependência em todos e mexeria na segurança
    de cada um). Com o R8 (só a própria máquina alcança os serviços), o risco local some; em produção, `NetworkPolicy`
    (012). Vai para o `BACKLOG.md` como reforço opcional.
  - Troca do status check do ROUTER (`{path}/cinegate-status` com a credencial de máquina): continua igual.

## Requisitos

**Credenciais (A)**

- [x] R1 — Usuário **humano** próprio para o Admin e o painel do Eureka (`cinegate.admin.username` /
  `cinegate.admin.password-hash`, por variável de ambiente com padrão de demonstração; papel `ADMIN`). A senha fica
  guardada como **hash BCrypt**, nunca em texto puro.
- [x] R2 — Usuário de **máquina** (o atual `eureka.security.*`, papel `EUREKA`) só alcança `/eureka/**` e
  `/actuator/**` do discovery (registro dos serviços e leitura do actuator do próprio discovery pelo Admin). Com ele,
  `/admin/**` e o painel `/` respondem 403. O usuário humano alcança tudo.
- [x] R3 — Senhas conferidas por `DelegatingPasswordEncoder`: `{bcrypt}` para o humano; a de máquina conforme D3.

**Proteções do login (B, C)**

- [x] R4 — **CSRF** ligado para as telas (`CookieCsrfTokenRepository` com o cookie legível pela UI, como recomenda o
  Admin), ignorando as chamadas de máquina: `/eureka/**`, `/admin/instances` (registro) e `/actuator/**`. Login e
  logout da tela passam a exigir o token; um `POST /admin/logout` sem token não encerra a sessão.
- [x] R5 — **Bloqueio por tentativas:** depois de `cinegate.admin.max-failed-attempts` (padrão 5) senhas erradas em
  `cinegate.admin.failure-window` (padrão 15 min), o login fica bloqueado por `cinegate.admin.lock-duration`
  (padrão 15 min), mesmo com a senha certa: formulário → `/admin/login?error`, basic → 401. Chave do bloqueio conforme
  D4. Em memória (instância única do discovery). Registro em log (`WARN`, sem a senha).

**ROUTER (D)**

- [x] R6 — O atalho `/admin` do ROUTER só aceita origens de `router.admin.allowed-networks` (lista de CIDR; padrão:
  loopback e redes privadas, ver D2). Fora delas: 403 com `{"code": 50015, "message": ...}` (formato legado do ROUTER), sem repassar ao
  discovery. O IP de origem é o da conexão (`remoteAddr`); `X-Forwarded-For` vindo do cliente é ignorado.
- [x] R7 — Nenhuma outra rota muda (Access-Code, `check_token` e status check como hoje).

**Acesso direto aos serviços (E)**

- [x] R8 — Na plataforma local (`env.sh`), os serviços atrás do ROUTER e o discovery escutam só na própria máquina
  (`server.address=127.0.0.1`) e se registram no Eureka com esse endereço (`eureka.instance.ip-address=127.0.0.1`).
  O ROUTER continua escutando em todas as interfaces (é a porta de entrada); o PARTNER-SIMULATOR conforme D5. Por
  variável de ambiente (`CINEGATE_BIND_ADDRESS`), para quem precisar abrir a rede de propósito.
- [x] R9 — Pela rede (IP da máquina), uma chamada direta a um serviço ou ao `:33000` é recusada (conexão recusada);
  pelo ROUTER, a plataforma inteira continua funcionando (collection Bruno completa sem falhas, frontends `:4200` e
  `:4300`).
- [x] R10 — O Swagger aberto pelo ROUTER anuncia o ROUTER como servidor (`ForwardedHeaderFilter` do Spring nos 8
  serviços com Swagger, lendo os `X-Forwarded-*` que o Zuul já envia; ver decisão de 2026-12-08), e o botão de testar
  passa pelo ROUTER.

**Documentação**

- [x] R11 — README ("Acessos pelo navegador": usuário do Admin; o que só funciona localmente), README do discovery e
  do ROUTER, `AGENTS.md` (tabela, código `50015`, regra do bind local), skill `run-local`, `ESTADO-ATUAL`, ROADMAP,
  `CASOS-DE-USO` (UC-0068), `ATUALIZACOES-PENDENTES` (usuário do operador, rede do `/admin`), BACKLOG (actuator com
  basic nos serviços; `NetworkPolicy` lembrada na 012).

## Contratos

- **Discovery (`:33000`, só local depois do R8; `/admin` também pelo ROUTER):**

  | Caminho | Humano (`ADMIN`) | Máquina (`EUREKA`) | Sem credencial |
  |---|---|---|---|
  | `/admin/**` (UI e API) | 200 | **403** (hoje 200) | HTML → login; XHR → 401; resto → 401 basic |
  | `/` (painel do Eureka) | 200 | **403** (hoje 200) | idem |
  | `/eureka/**` | 200 | 200 | 401 |
  | `/actuator/**` | 200 | 200 | 401 |
  | `/admin/login`, `/admin/assets/**` | aberto | aberto | aberto |

  - Login e logout do formulário com o campo `_csrf` (o `login.html` do Admin já o envia).
  - Bloqueio: formulário → `302 /admin/login?error`; basic → 401.
- **ROUTER:** `/admin/**` de fora de `router.admin.allowed-networks` → `403 {"code": 50015, "message": "admin not
  allowed from this network"}` (formato legado do ROUTER). Código novo na faixa do ROUTER (`50015`).
- **Propriedades novas (discovery):**
  - `cinegate.admin.username=${ADMIN_USERNAME:cinegate-admin}`
  - `cinegate.admin.password-hash=${ADMIN_PASSWORD_HASH:<bcrypt da senha de demonstração>}`
  - `cinegate.admin.max-failed-attempts=5`, `cinegate.admin.failure-window=15m`, `cinegate.admin.lock-duration=15m`
- **Propriedades novas (ROUTER):** `router.admin.allowed-networks=${ROUTER_ADMIN_ALLOWED_NETWORKS:127.0.0.0/8,::1/128,10.0.0.0/8,172.16.0.0/12,192.168.0.0/16}`
- **Scripts:** `env.sh` acrescenta `-Dserver.address=${CINEGATE_BIND_ADDRESS:-127.0.0.1} -Deureka.instance.ip-address=...`
  para todos menos o ROUTER (e o simulador, se D5 = b).
- **Collection Bruno:** ambiente `local` ganha `adminUsername`/`adminPassword`; a pasta `23 Admin` usa o usuário
  humano e ganha os casos "máquina no Admin → 403" e "CSRF/bloqueio" onde couber em HTTP puro. Sem banco novo.

## Plano

1. Discovery — dois usuários e papéis (R1–R3): `SecurityConfig` com `DelegatingPasswordEncoder`, regras por caminho;
   testes de contexto (humano, máquina, sem credencial) em `AdminLoginTest`/`SecurityConfigTest`/`AdminServerTest`.
2. Discovery — CSRF (R4): cookie de token para as telas, exceções de máquina; testes (login sem token recusado, com
   token aceito; registro do Eureka e `/admin/instances` sem token continuam).
3. Discovery — bloqueio por tentativas (R5): componente em memória (`LoginAttempts`, com `Clock`) ouvindo os eventos
   de falha/sucesso do Spring Security e recusando a autenticação durante o bloqueio; testes unitários (janela,
   expiração) e de contexto (5 erros → senha certa recusada).
4. ROUTER — rede permitida do `/admin` (R6–R7): verificação de CIDR no atalho do `AccessControlRouterFilter` (ou filtro
   `pre` próprio antes dele), erro `50015`; testes unitários (IPv4/IPv6, CIDR inválido na configuração falha na
   subida) e de fluxo (`run()` com IP permitido e recusado, `X-Forwarded-For` ignorado).
5. Bind local (R8–R9): `env.sh`, `start-all.sh`/`status.sh` (endereço de checagem); subir tudo, conferir recusa pelo IP
   da rede e a collection Bruno completa pelo ROUTER, frontends no ar.
6. Swagger pelo ROUTER (R10): `server.use-forward-headers=true` nos 8 serviços (CRLF preservado); conferir o campo
   `Servers` e um "Try it out" pelo ROUTER.
7. Documentação, collection Bruno + Postman, evidências (`evidencias/039/`), medição de memória só se mudar algo
   relevante (não deve).

## Critérios de aceite

- [x] Testes de contexto do discovery cobrindo a tabela de contratos (humano/máquina/sem credencial em cada caminho),
  CSRF e bloqueio.
- [x] Testes unitários e de fluxo do ROUTER para a rede permitida do `/admin` (`50015`).
- [x] `./mvnw clean package` verde.
- [x] No ar: o login do Admin com o usuário humano funciona pelo ROUTER e direto; a credencial de máquina recebe 403
  no Admin e continua registrando os serviços; 5 senhas erradas bloqueiam; chamada direta a um serviço pelo IP da rede
  é recusada; Swagger pelo ROUTER anuncia o ROUTER.
- [x] Collection Bruno completa sem falhas e Postman regenerada.

## Decisões (aprovadas pelo usuário em 2026-12-08, todas pela recomendação)

- **D1 — Prioridade.** (a) **Prioridade 0, logo depois da 038** (recomendado: fecha o que a 038 abriu, e o acesso
  direto aos serviços é o risco real); (b) junto da spec 013 (segurança, bloco 3).
- **D2 — `/admin` pelo ROUTER.** (a) **Manter, restrito a redes permitidas** (recomendado; padrão: loopback e redes
  privadas, ajustável por variável); (b) tirar a rota `/admin` do ROUTER (Admin só direto no `:33000`, que com o R8 fica
  só local); (c) manter aberto como hoje.
- **D3 — Senha de máquina.** (a) **Manter em texto na configuração** (`{noop}`), porque todo serviço precisa dela em
  texto para o basic; a proteção vem de separá-la do acesso humano (R2) e do bind local (R8) (recomendado); (b) gerar o
  hash na subida (ganho pequeno: a senha continua em texto nos `application.properties` dos serviços).
- **D4 — Chave do bloqueio.** (a) **Usuário + IP de origem** (recomendado: quem erra a senha bloqueia só a si; não dá
  para alguém derrubar o registro dos serviços errando a senha de máquina de propósito); (b) só usuário (mais simples,
  mas qualquer um bloqueia o operador e, para a máquina, todos os serviços). Pelo ROUTER, o IP visto pelo discovery é
  o do ROUTER: o bloqueio pelo ROUTER vale para todos que entram por ele.
- **D5 — PARTNER-SIMULATOR.** (a) **Também só local** (recomendado: o Cine Demo roda no navegador da mesma máquina);
  (b) aberto na rede, por ser o "sistema externo" do parceiro.
- **D6 — Usuário de demonstração.** `cinegate-admin` com uma senha de demonstração documentada no README (o hash
  BCrypt fica no `application.properties`), trocável por `ADMIN_USERNAME`/`ADMIN_PASSWORD_HASH`.

## Riscos e decisões

| Data | Decisão / risco | Motivo |
|---|---|---|
| 2026-12-08 | R10 com o `ForwardedHeaderFilter` (`config/web/ForwardedHeadersConfig`) em vez de `server.use-forward-headers=true` | Testado no ar: o springdoc 1.6.4 monta o servidor com `request.getRequestURL()`; o `RemoteIpValve` do Tomcat 8.5.29 (Boot 2.0.1) não troca o host pelo `X-Forwarded-Host`, então a propriedade não bastava. O filtro do Spring (sem dependência nova) troca host, porta e esquema |
| 2026-12-08 | Bind local com `-Deureka.instance.ipAddress` (camelCase) | O auto-configure do Eureka client (Finchley) lê esse nome exato ao montar o health URL dos serviços de porta fixa; com `ip-address`, o discovery registrou o health no IP da rede e o Admin o mostrou OFFLINE (achado na verificação no ar) |
| 2026-12-08 | O formulário de login só aceita o operador: o usuário de máquina volta para `/admin/login?error`, sem sessão | Na verificação no navegador, ele entrava e caía numa página 403 (Whitelabel); assim a tela explica o erro e não fica sessão de máquina no navegador |
| 2026-12-08 | `/error` liberado no discovery | Sem isso, o 403 do CSRF virava 401 (a página de erro pedia login), escondendo o motivo; pego pelo teste |
| 2026-12-08 | O bloqueio por tentativas foi exercitado no ar por curl (não no navegador), com o discovery reiniciado em seguida para liberar o operador | No navegador bloquearia o operador desta máquina por 15 min; também coberto por `LoginAttemptsTest` (janela, duração, chave usuário + IP, limite de chaves) e `LoginLockTest` (contexto real: senha certa recusada durante o bloqueio, usuário de máquina intacto) |
| 2026-12-08 | Risco: com o bind local (R8), nada da plataforma além do ROUTER é alcançável de outro aparelho (ex.: testar o app pelo celular na mesma rede continua possível, porque o app fala só com o ROUTER; o Eureka e o Admin direto, não) | Intencional; `CINEGATE_BIND_ADDRESS=0.0.0.0` reabre para quem precisar |
| 2026-12-08 | Risco: `server.use-forward-headers=true` faz o serviço confiar nos `X-Forwarded-*`. Só é seguro porque, com o R8, só o ROUTER alcança os serviços | Em produção depende da `NetworkPolicy` (012) |
| 2026-12-08 | Risco: o bloqueio em memória zera ao reiniciar o discovery e não serve para várias réplicas | O discovery é instância única (README do discovery); réplicas → spec 012 |

## Registro de execução

| Data | O que foi feito | Verificação |
|---|---|---|
| 2026-12-08 | Avaliação no ar: 401/login sem credencial em `/eureka/apps`, `/actuator/health`, `/admin` (direto e pelo ROUTER); 6 senhas erradas = 6×401 sem bloqueio; `GET /partners` direto no PARTNER-INTEGRATION pelo IP da rede = 200 sem token; `actuator/metrics` do USERS direto = 200; `user.password` aberto em `/eureka/apps/CINEGATE-DISCOVERY` (mascarado no Admin); Swagger pelo ROUTER com `Servers` = IP direto do serviço | Spec em rascunho |
| 2026-12-08 | R1–R5 no discovery: `SecurityConfig` com dois usuários (`{noop}` máquina / `{bcrypt}` operador, `DelegatingPasswordEncoder`), papéis `EUREKA`/`ADMIN` por caminho, CSRF com `CookieCsrfTokenRepository` (fora: `/eureka/**`, `/admin/instances`, `/actuator/**`), `/error` liberado, formulário só para o operador; `AdminSecurityProperties`, `LoginAttempts` (em memória, `Clock`, até 10 000 chaves) e `LockingAuthenticationProvider` (`LockedException` durante o bloqueio). Senha de demonstração `cinegate-admin-demo-0001`, hash BCrypt no `application.properties` (CRLF preservado) | `AdminServerTest` (7), `AdminLoginTest` (10: CSRF no login e no logout, máquina no formulário, renovação do Eureka sem token), `LoginAttemptsTest` (8), `LoginLockTest` (2), `SecurityConfigTest` (4): discovery 34 testes verdes |
| 2026-12-08 | R6–R7 no ROUTER: `AllowedNetworks` (CIDR IPv4/IPv6, só IP literal, entrada inválida falha na subida), `router.admin.allowed-networks` (env `ROUTER_ADMIN_ALLOWED_NETWORKS`), `SERVICE_ADMIN_NETWORK_ERROR` 403 `50015` no atalho `/admin` | `AllowedNetworksTest` (9) e `AccessControlRouterFilterFlowTest` (+5: rede privada, outra rede, `X-Forwarded-For` ignorado, lista vazia fecha, outras rotas intactas): ROUTER 101 testes verdes |
| 2026-12-08 | R8–R10: `env.sh` (`CINEGATE_BIND_ADDRESS`, `PUBLIC_SERVICES`, `service_java_opts`) usado pelo `start-all.sh`; `ForwardedHeadersConfig` + teste nos 8 serviços com Swagger | `./mvnw clean package`: 864 testes, BUILD SUCCESS |
| 2026-12-08 | Verificação no ar (plataforma reiniciada): só `*:33001` escuta na rede, os outros 14 processos em `127.0.0.1`; Eureka com 12 instâncias em `127.0.0.1` (ROUTER no IP da rede); pelo IP da rede, `GET /partners` direto no PARTNER-INTEGRATION e `:33000` → conexão recusada, Swagger pelo ROUTER → 200; máquina no `/admin` e no `/` → 403; operador pelo ROUTER → 200 (inclusive pelo IP da rede, rede privada); Admin com 12 aplicações UP; `api-docs` pelo ROUTER com `servers` = `http://localhost:33001` | Curl; navegador (CDP): login do operador → painel com 12 UP, logout com o token CSRF → "Logout successful", usuário de máquina no formulário → (antes da correção) página 403. Capturas `evidencias/039/01-*` e `02-*` |
| 2026-12-08 | Docs: README (Acessos pelo navegador, rede, `50015`), READMEs do discovery e do ROUTER, `AGENTS.md` (tabela, `50015`, regra da rede local), skills `run-local` e `new-service`, ESTADO-ATUAL, CASOS-DE-USO (UC-0068), ATUALIZACOES-PENDENTES (SG1–SG2), BACKLOG (actuator com basic nos serviços; bloqueio entre réplicas); Bruno `23 Admin` (operador, máquina com 403, Eureka com a máquina, logout sem CSRF → 403) e Postman regenerada (352 requisições) | Bruno `23 Admin`: 8 requisições / 14 asserts, 0 falhas |
| 2026-12-08 | Correção depois da verificação no navegador: formulário só para o operador (máquina → `/admin/login?error`, sem sessão); discovery reiniciado | `AdminLoginTest` atualizado; discovery 34 testes verdes; navegador: operador → 12 UP, logout → "Logout successful", máquina → "Invalid username or password" (captura `evidencias/039/02-usuario-de-maquina-recusado.png`) |
| 2026-12-08 | Bloqueio no ar pelo ROUTER: 5 senhas erradas do operador → 401; senha certa durante o bloqueio → 401; usuário de máquina no Eureka → 200; log `Login locked until ... user=cinegate-admin address=127.0.0.1`. Discovery reiniciado para liberar | Admin de volta com 12 aplicações UP |
| 2026-12-08 | Collection Bruno completa com a spec 039 no ar (serviços só em `127.0.0.1`, frontends no ar) | 352 requisições / 755 asserts, 0 falhas |
