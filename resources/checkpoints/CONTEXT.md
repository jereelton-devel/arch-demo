# CONTEXT — checkpoint do trabalho (2026-12-07, fim da sessão da spec 014)

Documento para retomar o trabalho em outra sessão sem o histórico da conversa. As regras gerais do repositório estão
no `AGENTS.md` (canônico) e no `CLAUDE.md`. O estado do projeto está em `resources/specs/ESTADO-ATUAL.md`, `ROADMAP.md`
e `BACKLOG.md`. As versões anteriores deste arquivo ficam no histórico do git.

**Branch:** `refactor/cinegate` (principal: `main`), sem commits à frente de `origin/refactor/cinegate`.

**Commits desta sessão** (pedidos pelo usuário com "sim"):
- `1eb87ee` feat, specs 018 + 033;
- `f283834` docs, ROADMAP reorganizado.

**Spec 014 inteira NÃO commitada.** Está tudo no working tree (lista na seção 6). O usuário não pediu commit; a última
pergunta feita a ele foi "Quer que eu faça o commit?", ainda sem resposta.

**Plataforma no ar** ao encerrar:
- `cinegate-mysql` e `cinegate-mailpit` rodando no Docker;
- os 13 serviços (`start-all.sh`) e o app (`start-app.sh`, porta 4200) rodando.

Os bancos foram recriados com `down -v` nesta sessão (2026-12-07). Para parar tudo: `resources/support/scripts/stop-all.sh`
(agora também para o app) e, se quiser, `docker compose -f resources/support/docker/docker-compose.yml down`.

---

## 1. Objetivo do projeto ou atividade

**Projeto: CineGate.** Plataforma demonstrativa de microsserviços Java/Spring para venda de ingressos de cinema como
serviço. Os requisitos estão em `resources/planning/planning-0001.md`.

**Forma de trabalho: spec-driven.**
- A spec é aprovada pelo usuário antes de implementar.
- Respostas e documentação em pt-BR.
- Código, comentários, configuração, SQL, testes e Bruno em inglês.
- O usuário quer respostas breves.

**Prioridade atual** (decisão do usuário, 2026-12-06; ROADMAP reorganizado e commitado em `f283834`):
- **Bloco 1, urgente: frontends funcionais.**
  - **014:** app do cliente (concluída nesta sessão).
  - **034:** parceiro simulado "Cine Demo", com o checkout do cartão, a página do PIX e os controles de demonstração.
  - **035:** console de operação.
  - **029, etapa 1:** o cinema se cadastra na plataforma, o operador aprova e as credenciais são emitidas. Sem cadastro
    de salas: cada cinema ganha uma sala padrão retangular com N assentos.
- **Bloco 2: regras de negócio.** Specs 024, 017, 027, 008, 009, 028, 029 etapa 2, 010/011, 030/031 e 032.
- **Bloco 3: técnica.** Specs 004, 006, 013, 005, 007 e 012.

**Terminologia do usuário:**
- "cadastro do cliente (cinema)" é o cinema se cadastrando na plataforma;
- "cadastro do usuário (cliente final)" é a pessoa que cria conta para comprar ingresso.

**Atividade desta sessão:**
1. Specs 018 e 033 implementadas e commitadas.
2. ROADMAP reorganizado.
3. Spec 014 escrita, aprovada (D1–D6), implementada, verificada e documentada. Status: `concluida`.

## 2. Contexto técnico e arquitetural

**Backend:**
- Stack: Java 8, Spring Boot 2.0.1, Spring Cloud Finchley (o ROUTER usa M9), Zuul, Eureka, OAuth2 legado e MySQL :3708.
- 13 serviços Maven em `platform/`; o POM da raiz só agrega os módulos.
- Todo tráfego passa pelo CINEGATE-ROUTER :33001, com o prefixo `/huntercodexs/api/v1/cinegate`.

**Frontend:**
- Flutter 3.24.5 / Dart 3.5.4 em `~/flutter`, fora do PATH (usar `~/flutter/bin/flutter`).
- Exceção aprovada ao portão de "nenhuma ferramenta nova".
- App em `frontend/cinegate-app`, só web por enquanto.

**App do cliente:**
- Access-Code `APP-WEB`.
- Client OAuth2 `cinegate_customer_app`, secret de demonstração `11111111-2222-3333-4444-999999999999`.
- Token anônimo por `client_credentials`; login por `password` + `refresh_token` (`user_name = customer:{publicId}`).
- O ROUTER injeta `X-Customer-Id`.

**Formatos do backend:**
- Datas: `LocalDateTime` UTC sem zona. O app acrescenta "Z" ao ler e mostra na hora local.
- Corpo de erro:
  - serviços: `{errorCode, message}`;
  - ROUTER: `{code, message}`;
  - OAuth2: `{error, error_description}`.
- Login `invalid_grant`: as descrições são "Invalid Credentials", "account not verified" e "account locked, try again
  later".

**Porta do app: 4200.**
- `users.verification.link` = `http://localhost:4200/account/verify?token=`.
- Origem padrão do CORS do ROUTER.

**Pagamento (spec 026):** o parceiro cobra.
- PIX: `charge.pixQrCode` = `PIX-PARTNER-SIM|<chargeId>|<valor>`.
- Cartão: `charge.checkoutUrl` = `http://localhost:33010/partner-simulator/api/demo/charges/<chargeId>/pay`. A spec 034
  transforma essa URL numa página.
- O pedido **não** traz o `chargeId` (BACKLOG).
- Aprovação de demonstração: `POST /partner-simulator/api/demo/charges/{chargeId}/pay {"outcome":"APPROVED"}` com
  `X-Api-Key: cine-demo-api-key-0001`.

**Simulador:** `POST /partner-simulator/api/demo/showtimes {"movieTitle","room"}` cria uma sessão de teste.

## 3. Requisitos funcionais e não funcionais

**Spec 014** (`resources/specs/014-frontend-do-cliente-final.md`): R1–R12 implementados.
- **R1 — estrutura:**
  - tema "Sala escura" (`resources/planning/identidade-visual-frontend.md`, agora "em uso");
  - fontes Bebas Neue e Inter embutidas (OFL);
  - rotas com `go_router`;
  - layout responsivo;
  - textos do cliente só no ARB `lib/l10n/app_pt.arb`.
- **R2 — sessão:** token anônimo, login, refresh automático no 401 com nova tentativa única, e logout.
- **R3 — início:** selos "começou há X min" e "vendas encerradas".
- **R4 — mapa:** até 10 assentos; cor + ícone por estado e tipo.
- **R5 — reserva:**
  - `Idempotency-Key`;
  - diálogo de aceite da entrada com o filme começado, também no `5026` do `pay`;
  - cronômetro;
  - tipos de ingresso e confirmação.
- **R6 — pagamento no parceiro:**
  - cartão: abre a `checkoutUrl`;
  - PIX: QR com `qr_flutter` e copia e cola;
  - consulta a cada 3 s;
  - pedido pago mostra ingressos e nota.
- **R7 — pedidos:** meus pedidos; cancelar sem motivo antes de pagar; cancelar pago em até 15 min com motivo, comentário
  obrigatório em OTHER.
- **R8 — cadastro:** CPF validado no app, termo em markdown, endereço mostrado pelo CEP.
- **R9 — validação:** `/account/verify?token=`.
- **R10 — perfil:** CPF mascarado, aceite de termo novo.
- **R11 — CORS no ROUTER.**
- **R12 — script e docs.**

**Não funcionais:**
- Nenhum texto do cliente fixo em Dart.
- Nenhum dado pessoal vai ao parceiro.
- O app não contém regra de negócio: só mostra o que o backend decide.

## 4. Decisões técnicas tomadas e suas justificativas

**Aprovadas pelo usuário com a spec:**

| Decisão | Conteúdo |
|---|---|
| D1 | App em `frontend/cinegate-app`; a pasta `frontend/` também receberá a 034 e a 035 |
| D2 | Pacotes mínimos: `http`, `go_router`, `provider`, `shared_preferences`, `qr_flutter`, `intl` (fixado em 0.19.0, exigência do `flutter_localizations`), `flutter_markdown` (descontinuado, mas funciona; troca no BACKLOG), `url_launcher`, `flutter_localizations`, `flutter_web_plugins` |
| D3 | CEP anônimo no `APP-WEB` |
| D4 | O secret do client fica dentro do app (PKCE/cookies no BACKLOG) |
| D5 | Job do Flutter no CI |
| D6 | Capturas em `resources/specs/evidencias/014/` |

**D3 em detalhe:** a consulta de CEP exigiu liberar `/address$` **e** `/check-rules$` em `allowedRoutes` e
`anonymousRoutes`. O POSTAL-CODE chama o RULES repassando o token e o Access-Code recebidos. O app envia
`rulesCode=XYZ12345` (`--dart-define APP_RULES_CODE`).

**Decisões tomadas durante a implementação** (registradas na spec):
- **ARB `app_pt.arb`** com `@@locale pt`: o gen-l10n exige o idioma base. O app fixa o locale `pt_BR`.
- **O ROUTER é o único dono do CORS:**
  - o `CorsFilter` descarta os `Access-Control-*` das respostas dos serviços;
  - o `Vary` dos serviços é somado ao do ROUTER, não colocado no lugar dele;
  - a limpeza dos `@CrossOrigin` legados dos serviços foi para o BACKLOG.
- **Assentos com nó de acessibilidade próprio:** `Semantics(container, excludeSemantics, label "<código>, <estado>",
  button)`.
- **Assentos preservados no login:** voltam pela URL de retorno `?seats=A1,A2`; o `ShowtimeScreen` recebe
  `initialSeats`.
- **Servidor do app:** `start-app.sh` faz `flutter build web --release --pwa-strategy=none` (o cache do service worker
  escondia builds novos). O build é servido por `serve-web.py` (Python stdlib, devolve `index.html` para as rotas do app).

**Descartado:**
- `flutter run -d web-server` como servidor padrão do app.
- Os ids de cobrança não foram adicionados ao contrato do pedido (só BACKLOG).

## 5. Implementações realizadas

Todas no working tree, não commitadas.

**ROUTER:**
- `config/cors/CorsFilter.java` (novo) substitui o `CorsConfig.java`, removido com `git rm`.
  - É um `@Configuration` + `Filter`, registrado com `FilterRegistrationBean` em `HIGHEST_PRECEDENCE`, padrão `/*`.
  - Origens vêm de `router.cors.allowed-origins`.
  - Preflight (OPTIONS + `Access-Control-Request-Method`):
    - origem permitida: 200, com Allow-Methods `GET, POST, PUT, DELETE, PATCH, OPTIONS`, Allow-Headers
      `Authorization, Access-Code, Content-Type, Idempotency-Key` e Max-Age 1800;
    - outra origem: 403.
  - Nas demais requisições, a resposta passa pelo wrapper `RouterOwnedCors`.
- `CorsFilterTest`: 7 testes. O ROUTER tem 77 testes no total.
- `application.properties`: a linha `cors.allowed.origins` virou
  `router.cors.allowed-origins=${ROUTER_CORS_ALLOWED_ORIGINS:http://localhost:4200}` (CRLF preservado).
- `database.sql`: linha do `APP-WEB` com `/address$` e `/check-rules$` nas duas listas, mais um comentário.

**App `frontend/cinegate-app`:**
- `lib/`:
  - `config/app_config.dart`: `API_BASE_URL`, `APP_ACCESS_CODE`, `APP_CLIENT_ID`, `APP_CLIENT_SECRET`, `APP_RULES_CODE`;
  - `api/`: `api_client.dart`, `api_error.dart`, `cinegate_api.dart` (`CineGateApi` / `HttpCineGateApi`, incluindo
    `address()`);
  - `session/`: `Session`, `TokenStore`;
  - `models/`: `catalog`, `order`, `account` (com `PostalAddress`), `json`;
  - `domain/`: `seat_map`, `sales_window`, `cancel_window`, `cpf`, `ids`, `formats` (com `parseBrDate`);
  - `theme/`;
  - `ui/messages.dart`;
  - `ui/widgets/`: `app_shell`, `async_view`, `countdown_bar`, `form_card`, `logo`, `now_builder`, `seat_map_view`,
    `status_chip`, `terms_view`;
  - `ui/screens/`: `home`, `showtime`, `late_entry_dialog`, `order` (`TicketsStep`, `PaymentStep`, `ChargeStep`,
    `PaidStep`, `ClosedStep`, `CancelPaidDialog`), `orders`, `login`, `sign_up`, `account_email_screens`
    (`CheckEmailScreen`, `VerifyEmailScreen`), `profile`;
  - `router.dart` (redireciona `/orders*` e `/profile` para o login);
  - `app.dart`;
  - `main.dart` (`usePathUrlStrategy`).
- `test/`: `domain_test` (10), `api_client_test` (8), `screens_test` (13), `fake_api.dart`, `fixtures.dart`. Total: 31.
- `README.md` do app; `web/index.html` e `manifest.json` com o título CineGate e as cores do tema.

**Scripts:**
- `resources/support/scripts/start-app.sh` (opções `--no-build` e `--stop`; pid e logs em `.run/`, `cinegate-app.out`);
- `serve-web.py`;
- `status.sh` mostra o app; `stop-all.sh` chama `start-app.sh --stop`.

**Collection:**
- Pasta Bruno `16 Customer Account`, requisições novas:
  - seq 31: `App Postal Code Lookup`;
  - seq 32: `CORS Preflight From The App`;
  - seq 33: `CORS Preflight From Another Origin`.
- Variável `appOrigin` no `environments/local.bru`.
- `generate-collections.py`:
  - `METHODS` agora inclui `options`;
  - asserts `res.headers["x"]` viram `pm.response.headers.get`;
  - `bru.getEnvVar` vira `pm.variables.get`.
- Postman regenerada (295 requisições).

**CI:** job `frontend-app` no `.github/workflows/ci.yml` (`subosito/flutter-action@v2`, 3.24.5, `pub get`, `analyze`,
`test`).

**Docs atualizadas:**
- a spec 014 (concluida, com decisões e registro de execução);
- `specs/README.md`, `ROADMAP.md`, `ESTADO-ATUAL.md`;
- `MATRIZ-CASOS-DE-USO.md` (coluna "Tela (app, spec 014)" nas tabelas Usuário e Compra);
- `000-baseline-arquitetura.md`;
- `BACKLOG.md`;
- `diagrams/ATUALIZACOES-PENDENTES.md` (itens F1–F3);
- `planning/requisitos-de-hardware.md` (servidor do app ~20 MB; build com pico de ~1,1 GB em ~37 s);
- `identidade-visual-frontend.md`;
- `AGENTS.md`, `CLAUDE.md` e a skill `run-local`;
- READMEs do ROUTER e do POSTAL-CODE.

**Evidências:** 20 PNGs em `resources/specs/evidencias/014/` (01–19 e 06b).

**Verificação final:**
- `flutter analyze`: limpo.
- `flutter test`: 31 testes passando.
- `./mvnw clean package`: BUILD SUCCESS, 722 testes.
- Bruno após `down -v`: 295 requisições / 628 asserts / 0 falhas.
- Navegador: jornada completa no Chrome.

## 6. Arquivos e componentes envolvidos

Saída do `git status` não commitada:

**Modificados:**
- `.claude/skills/run-local/SKILL.md`, `.github/workflows/ci.yml`, `AGENTS.md`, `CLAUDE.md`;
- `platform/cinegate-postal-code/README.md`;
- `platform/cinegate-router/{README.md, src/main/resources/application.properties, src/main/resources/database.sql}`;
- `resources/diagrams/ATUALIZACOES-PENDENTES.md`;
- `resources/planning/{identidade-visual-frontend.md, requisitos-de-hardware.md}`;
- `resources/specs/{000-baseline-arquitetura.md, BACKLOG.md, ESTADO-ATUAL.md, MATRIZ-CASOS-DE-USO.md, README.md, ROADMAP.md}`;
- `resources/support/bruno/cinegate/environments/local.bru`;
- `resources/support/postman/cinegate.postman_collection.json`;
- `resources/support/scripts/{generate-collections.py, status.sh, stop-all.sh}`;
- este `CONTEXT.md`.

**Removido (staged):** `platform/cinegate-router/src/main/java/.../config/cors/CorsConfig.java`.

**Novos:**
- `frontend/` (69 arquivos; `build/` e `.dart_tool/` ignorados);
- `platform/cinegate-router/src/{main,test}/java/.../config/cors/`;
- `resources/specs/014-frontend-do-cliente-final.md`;
- `resources/specs/evidencias/`;
- as 3 `.bru` novas da pasta 16;
- `resources/support/scripts/{serve-web.py, start-app.sh}`.

## 7. Problemas encontrados e respectivas soluções

| Problema | Solução |
|---|---|
| `git rm` do `CorsConfig` apagou o diretório vazio | Recriado o diretório e escrito o arquivo |
| Conflito de versão do `intl` | `intl: 0.19.0` |
| O gen-l10n exige o idioma base | ARB renomeado para `app_pt.arb` |
| Campo `http` sombreava o prefixo de import | Campo renomeado para `client` |
| No `FakeApi`, os campos chamavam as funções de fixture com o mesmo nome | Import `fixtures.dart as fx` |
| Overflow de `Row` em tela estreita (selos, opções de pagamento) | `Flexible`; selos abaixo do horário |
| Moeda com espaço inseparável nos testes | `textContaining` |
| No navegador, o CEP aparecia "não encontrado": dois `Access-Control-Allow-Origin` (ROUTER + `*` do `@CrossOrigin` do POSTAL-CODE) | `RouterOwnedCors` no `CorsFilter` |
| O `Vary: Origin` do ROUTER era sobrescrito pelo do serviço | `setHeader("Vary")` vira `addHeader` |
| Os assentos não eram nós de acessibilidade | `Semantics` no `SeatTile` |
| A seleção de assentos se perdia no login | `?seats=` na URL de retorno |
| Preço dos itens no meio da linha | `Text.rich` dentro de `Expanded` |
| Código do ingresso quebrava linha | Cartão com largura 300 |
| Cartões da home sem ocupar a largura no celular | `LayoutBuilder` com colunas calculadas |
| O service worker servia o build antigo | `--pwa-strategy=none` |
| A collection falhou uma vez na pasta 20: `Choose Ticket Type After Expiration` recebeu `5020` | Corrida pré-existente `@Version` × expiração; passou ao repetir; item do BACKLOG ampliado; **não corrigido** |

**Ferramenta de verificação da sessão** (fora do repositório, no diretório temporário do job; pode sumir):
- runner Bruno `run2.mjs` (ganhou `options`, `bru.getEnvVar`, `.to.contain` e `.to.be.a`);
- driver CDP em Python stdlib (`cdp.py`, `journey*.py`).

O "como fazer" está na memória `flutter-web-visual-check`.

## 8. Pendências e atividades não concluídas

**Commit da spec 014: pendente.** Aguarda pedido do usuário. Formato do título: `tipo: [estado] [contexto] descrição`,
em inglês. Rodapé obrigatório: `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`. Sugestão de título:
`feat: [stabled] [spec-014] customer web app in Flutter, CORS in the router and anonymous postal code for the app`.

**Não verificado no navegador** (só por testes de widget; os dados locais não têm sessão em andamento nem termo novo):
- venda com o filme começado (aceite, `5027`);
- `5026` no `pay`;
- ausência do botão de cancelar após 15 min;
- reserva expirando na tela;
- termo novo no perfil.

**Itens que vieram desta spec para o BACKLOG:**
- PKCE/BFF e cookies `HttpOnly`;
- remover os `@CrossOrigin`/CORS legados dos serviços;
- `chargeId` na resposta do pedido;
- trocar o `flutter_markdown`;
- limitar a taxa do CEP anônimo;
- testes E2E do app no CI;
- app mobile (empacotamento, token seguro, deep link);
- a corrida `5020` (agora também no `PUT /orders/{id}/tickets`).

## 9. Próximos passos

**Primeira atividade ao retomar:** perguntar se o usuário quer commitar a spec 014 (está tudo pronto e verificado) e,
se sim, commitar.

Depois, seguir o ROADMAP, bloco 1:
1. **Spec 034** (frontend do parceiro simulado "Cine Demo"): escrever o rascunho com a skill `spec` e apresentar ao
   usuário para aprovação antes de implementar.
   - Telas do sistema externo simulado, com identidade visual própria: checkout do cartão e página do PIX (no lugar da
     `checkoutUrl` JSON atual) e os controles de demonstração.
   - A origem nova entra em `router.cors.allowed-origins`, se a tela chamar o ROUTER. O simulador fica fora do ROUTER
     (`X-Api-Key`), então avaliar o CORS no próprio simulador.
2. **Spec 035:** console de operação.
3. **Spec 029, etapa 1.**

## 10. Observações importantes

**Regras do projeto:**
- Não commitar nem dar push sem pedido explícito.
- Não editar os diagramas; anotar em `resources/diagrams/ATUALIZACOES-PENDENTES.md`.
- Não usar `trash/`, `resources/diagrams/old/` nem `tasks.ods`.
- Preservar CRLF: todos os `application.properties`, os POMs dos serviços e parte do authorizator/rules. Conferir com
  `grep -c $'\r'` e depois `git diff --stat`.
- Nenhuma versão de stack sobe e nenhuma ferramenta nova entra antes dos blocos 1 e 2 (exceção: o Flutter e o
  necessário para servir os frontends).
- Textos do cliente sempre no ARB. Erro novo: chave `error_<código>` no ARB **e** uma linha em `lib/ui/messages.dart`.

**Ambiente:**
- Build: `JAVA_HOME=~/.jdk/jdk1.8.0_212 ./mvnw -o clean package`.
- Bruno ponta a ponta: runner em `node:20-alpine` via Docker (não há node no host; ver a memória
  `bruno-run-via-docker-node`).

**Comportamentos a lembrar:**
- Os `ERROR` no log do build do ROUTER são esperados (testes de falha).
- O ROUTER leva ~15–30 s para enxergar instâncias novas depois de reiniciado.
- Ao reiniciar só o ROUTER: `kill $(cat resources/support/.run/cinegate-router.pid)` e `start-all.sh` (ele sobe só o
  que falta).
- O app lista as sessões criadas pela collection (muitas). O cartão de uma sessão nova pode ficar abaixo da dobra.

**Para a 034:** o `@CrossOrigin` legado de alguns serviços é inofensivo enquanto o ROUTER os filtrar. Não "consertar"
duplicidade de CORS nos serviços sem spec (está no BACKLOG).
