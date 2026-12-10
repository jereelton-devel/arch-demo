# AGENTS.md — CineGate

Guia canônico para agentes de IA (Claude Code, Codex, Copilot, Cursor etc.) e humanos que trabalham neste repositório.
`CLAUDE.md` importa este arquivo; mantenha as regras gerais **aqui**.

## Visão geral

Plataforma demonstrativa de microsserviços em Java/Spring para cinema: venda de ingressos como serviço. Parceiros
(operadores de cinema) integram o sistema deles ao nosso; o cliente final compra pela plataforma. Base: cadastro de
usuários (dados pessoais, endereços com CEP, e-mail).

- Produto e requisitos (RF001–RF020, IMPL001–IMPL043): `resources/planning/planning-0001.md`.
- Requisitos de hardware (medição local + previsão distribuída/Kubernetes, documento vivo):
  `resources/planning/requisitos-de-hardware.md`.
- Arquitetura de dados (bancos hoje, conexão local, recomendação para cluster): `resources/planning/arquitetura-de-dados.md`.
- Diagramas: `resources/diagrams/` (`Platform-Architecture.png` = diagrama oficial, editável em
  `Platform-Architecture.drawio.png`; `old/` = histórico, não usar). Os diagramas são editados pelo usuário: mudanças
  de arquitetura ainda não desenhadas ficam anotadas em `resources/diagrams/ATUALIZACOES-PENDENTES.md`.
- Arquitetura implementada: `resources/specs/000-baseline-arquitetura.md`. Estado e próximos passos:
  `resources/specs/ESTADO-ATUAL.md` e `resources/specs/ROADMAP.md`.

Cada serviço é um projeto Maven **independente** em `platform/` (os terceiros simulados, em `simulators/<terceiro>/`,
spec 044), com um `README.md` próprio (objetivo, API,
dependências, dados e pontos de atenção; mantenha-o atualizado ao mudar o serviço); o `pom.xml` da raiz é só um agregador (ver
"Build Maven: o POM agregador da raiz").

| Serviço | Porta | Banco (MySQL :3708) | Papel |
|---|---|---|---|
| CINEGATE-DISCOVERY | 33000 | — | Eureka Server (basic auth do usuário de máquina) + Spring Boot Admin 2.0.6 em `/admin` (spec 038; usuário do operador `cinegate.admin.*` com BCrypt, CSRF e bloqueio por tentativas, spec 039; também pelo ROUTER, sem Access-Code, só de redes permitidas) |
| CINEGATE-ROUTER | 33001 | `cinegate_router` | Zuul + `AccessControlRouterFilter` (path, status do serviço, Access-Code, check_token) |
| CINEGATE-AUTHORIZATOR | aleatória | `cinegate_authorizator` | OAuth2 (token, refresh, check_token); JdbcTokenStore; credenciais do cliente final (spec 015) |
| CINEGATE-RULES | aleatória | `cinegate_rules` | Regras (`/check-rules`) |
| CINEGATE-POSTAL-CODE | aleatória | `cinegate_postal_code` | Consulta de CEP (ViaCEP + cache), somente síncrona (spec 023) |
| CINEGATE-USERS | aleatória | `cinegate_users` | Dados pessoais; conta do cliente final (cadastro, termo, validação do e-mail, perfil) |
| CINEGATE-USER-ADDRESSES | aleatória | `cinegate_user_addresses` | Endereços (valida USERS, completa pelo POSTAL-CODE) |
| CINEGATE-MAILER | aleatória | `cinegate_mailer` | E-mail via SMTP (Mailpit local) + histórico |
| CINEGATE-PARTNER-INTEGRATION | aleatória | `cinegate_partner_integration` | Parceiros + `PartnerConnector` por tipo de sistema; único serviço que fala com os parceiros |
| CINEGATE-ORDER | aleatória | `cinegate_order` | Pedidos: reserva (USERS + PARTNER-INTEGRATION), tipos de ingresso, confirmação, cobrança pedida ao parceiro (cartão no checkout dele ou PIX dele; spec 026), ingressos e e-mail (MAILER); eventos do parceiro, reconciliação e estorno pedido ao parceiro |
| CINEGATE-PAYMENT | aleatória | `cinegate_payment` | Pagamentos; adquirente simulada (`PaymentGateway` / `SimulatedPaymentGateway`). Fora do fluxo de compra desde a spec 026 (reservado ao modo `PLATFORM`, BACKLOG) |
| CINEGATE-INVOICE | aleatória | `cinegate_invoice` | Notas em nome do parceiro; emissor simulado (`InvoiceIssuer` / `SimulatedInvoiceIssuer`). Fora do fluxo de compra desde a spec 026 (a nota é emitida pelo parceiro) |
| CINEGATE-SHORTENER | aleatória | `cinegate_shortener` | Links curtos (spec 041): criados pelos serviços na rota interna, abertos por qualquer navegador em `/s/{code}` do ROUTER (sem Access-Code), `302` só para origens permitidas, validade obrigatória; usado no e-mail de confirmação |
| PARTNER-SIMULATOR | 33010 | `partner_simulator` | Sistema **externo** simulado do parceiro, em `simulators/cinema/partner-simulator` (fora do Eureka/ROUTER, header `X-Api-Key`; sem `cinegate` no nome, pacote `com.huntercodexs.partnersimulator`, spec 044); recebe a liquidação do PIX do banco do cliente (`/partner-simulator/pix/settlements`, assinada, spec 042) |

**Fora da plataforma** (spec 042): o **BANK-SIMULATOR** (`simulators/bank/bank-simulator`, porta **33020**, banco e usuário
MySQL `bank_simulator`, pacote `com.huntercodexs.banksimulator`, erros 14000–14099) é o banco simulado **do cliente**,
um terceiro como o simulador do cinema, e **sem `cinegate` em nada** (decisão do usuário, 2026-12-09): contas de
demonstração, saldo, extrato, consulta e pagamento do PIX "copia e cola" e aviso assinado (HMAC) ao recebedor, que é
sempre o cinema. Também é o **emissor do cartão de débito** (spec 043): cartão virtual da conta (número e CVV
mostrados uma vez, só os hashes guardados), autorização e estorno pedidos pelos cinemas credenciados como lojistas
(`/bank-simulator/card`, assinados com HMAC; cinema acha o banco pelo BIN `506799`); a recusa do débito não encerra a
cobrança. Fora do Eureka e do ROUTER; a plataforma não fala com ele. Cadeia real: o cliente paga no banco dele
→ o banco avisa o cinema → o cinema avisa a plataforma (`CHARGE_PAID`) → a plataforma avisa o cliente.

Frontends (fora do reactor Maven), cada um com `README.md` próprio. Da plataforma, em `frontend/`: `cinegate-app` (app
do cliente final, **Flutter** web na porta **4200**, spec 014). Dos terceiros simulados, junto do sistema de cada um
(spec 044): `simulators/cinema/cine-demo` (site do parceiro **simulado** "Cine Demo", **Angular**,
porta **4300**, spec 034: checkout do cartão e back-office; fala só com o PARTNER-SIMULATOR, com
CORS em `partner.cors.allowed-origins`) e `bank-demo` (app do banco **simulado do cliente** "Banco Demo", **Angular**,
porta **4400**, spec 042: entrar, saldo, pagar PIX, extrato, cartão de débito virtual da 043; fala só com o BANK-SIMULATOR, CORS em
`bank.cors.allowed-origins`). Angular só nos simuladores de terceiros, Cine Demo e Banco Demo (decisões do usuário,
2026-12-07 e 2026-12-09); os frontends da plataforma são Flutter. Os frontends da plataforma falam só com o ROUTER; o CORS é do ROUTER (`router.cors.allowed-origins`, filtro
`config/cors/CorsFilter`, que também descarta os headers CORS dos serviços). Frontend novo: origem nessa propriedade;
header novo enviado pelo navegador: nos `Access-Control-Allow-Headers` do filtro.

Regra de comunicação: cliente → ROUTER → serviço. Chamadas **entre** serviços também passam pelo ROUTER, repassando
`Authorization: Bearer` e `Access-Code` (ver `RouterClient` nos serviços novos e `rules/RulesService` no POSTAL-CODE).
Entre serviços, a troca de informações se dá **unicamente por API (via ROUTER) ou por eventos** (decisão do usuário,
2026-12-06); eventos/mensageria ainda não existem (BACKLOG), então hoje é tudo por API.

Integração com parceiros: **bidirecional e sempre pelo ROUTER**. O PARTNER-INTEGRATION **nunca** é exposto
diretamente.
- Saída (plataforma → sistema do parceiro): PARTNER-INTEGRATION com `X-Api-Key`.
- Entrada (parceiro → plataforma): ROUTER com `client_credentials` + Access-Code de parceiro (`X-Partner-Code`
  injetado pelo ROUTER).
- Eventos/webhooks do parceiro: também exigem assinatura HMAC-SHA256 (`X-Timestamp` + `X-Signature`, corpo bruto,
  janela anti-replay), conforme a spec 003.

Isolamento futuro do tráfego B2B = um gateway dedicado a parceiros, e não expor o serviço.

Cinemas de demonstração (spec 036): `CINE-DEMO` (São Paulo – SP, `PTN-CINE-DEMO`, chave `cine-demo-api-key-0001`) e
`CINE-CENTRO` (Rio de Janeiro – RJ, `PTN-CINE-CENTRO`, client `cinegate_partner_cine_centro`, chave
`cine-centro-api-key-0001`), servidos pelo **mesmo** PARTNER-SIMULATOR como inquilinos escolhidos pela `X-Api-Key`
(dados, falhas e eventos isolados; cada um assina os eventos com as próprias credenciais). Um parceiro = um cinema, com
o endereço no PARTNER-INTEGRATION (`GET /partners?city=&state=`), até a hierarquia parceiro → cinemas da 008/029.
A mídia dos filmes (`posterUrl`/`bannerUrl` da sessão) é só URL enviada pelo parceiro: a plataforma repassa, sem
baixar nem guardar. A ficha do filme (bloco `movie` da sessão: sinopse, classificação indicativa, gêneros, direção,
elenco, trailer...) também vem do parceiro, com todos os campos opcionais, e o PARTNER-INTEGRATION a repassa saneando
campo a campo.

Cliente final (spec 015): app com client OAuth2 `cinegate_customer_app` (scope `customer`: `client_credentials` =
token anônimo; `password` + `refresh_token` = cliente logado, `user_name = customer:{userId}`, com o id público do usuário) e Access-Code `APP-WEB`
(`customerAccess=1`). O ROUTER exige que o token seja do client do Access-Code (`50014`), injeta `X-Customer-Id`
(rejeita o header vindo do cliente, `50012`) e, sem cliente logado, só aceita as `anonymousRoutes` (`50013`). O USERS é
dono da conta; o AUTHORIZATOR, da credencial (rotas `/internal/customers`). Os serviços que recebem `X-Customer-Id`
amarram os dados ao cliente (pedido alheio → 404) e chamam os demais com a conta interna (`RouterClient`).

**Dados do cliente e LGPD (decisão do usuário, 2026-12-04):** o cliente final é **da plataforma**, não do cinema
parceiro (conta sem `partnerId`; uma conta compra em qualquer parceiro). O parceiro recebe só sessão, assentos,
códigos de reserva/ingresso e valores: **nenhum dado pessoal** (nome, e-mail, CPF, telefone, endereço) sai da
plataforma, salvo nos casos da spec 016 (comprador na nota que o parceiro emite, por escolha do cliente; verificação
sim/não do titular). Não crie endpoint, evento ou payload que leve dado pessoal ao parceiro fora disso. Não registre
CPF completo em log; nas respostas, CPF mascarado (`***.982.247-**`).

**Cobrança no ambiente do parceiro (spec 026, decisão do usuário, 2026-12-06):** o parceiro vende e cobra o ingresso;
a plataforma só **pede** a cobrança (código da reserva, valor, meio e prazo, sem dado pessoal) e acompanha o status
pelos eventos `CHARGE_*`. O que o cliente **digita** no checkout ou no PIX do parceiro (titular e dados do cartão, CPF
do PIX ou da nota) é informado por ele diretamente ao parceiro: não é dado que a plataforma envia, nem recebe ou guarda.
Essa é a única ressalva à regra acima, e o termo de uso (1.2) avisa o cliente. A plataforma recebe do parceiro só o
resultado, o código da transação e o número da nota.

**Exclusão dos dados do usuário (decisão do usuário, 2026-12-06):** quando o usuário pede a exclusão dos dados, **todos
os serviços** que guardam dado dele são afetados, cada um conforme o dado com que trabalha (excluir, anonimizar ou reter
pela obrigação legal, como a nota fiscal), por API ou evento, nunca por acesso ao banco de outro serviço. A exclusão é
registrada numa **tabela de auditoria** mantida por um dos microsserviços (quem pediu, quando, o que cada serviço fez e
o que foi retido e por quê), sem guardar o dado pessoal excluído. Serviço novo que guarde dado do usuário entra nesse
fluxo. Desenho na spec 017.

## Stack (não atualizar sem spec aprovada)

Java **1.8**, Spring Boot **2.0.1.RELEASE**, Spring Cloud **Finchley.RC1** (ROUTER: **Finchley.M9**), Eureka, Zuul,
Ribbon, Hystrix, Sleuth, Spring Security OAuth2 (legado), JPA/Hibernate 5.2 + MySQL 8 (driver 5.1.46), Lombok,
springdoc-openapi 1.6.4, JUnit 4 + Mockito.

O planning-0001 prevê Java 11, JWT, API-first (openapi-generator), Prometheus/Grafana/OpenTelemetry, Kubernetes e
frontend em Flutter (web e mobile; decisão do usuário, 2026-12-06; **urgente**, bloco 1 do ROADMAP; o app do cliente
web já existe pela spec 014, com Flutter 3.24.5 em `~/flutter` e a identidade visual de
`resources/planning/identidade-visual-frontend.md`). Essas divergências estão no `resources/specs/ROADMAP.md` como specs futuras e **não** devem
ser implementadas sem a spec correspondente aprovada. O Java 11 vem pela spec 004 (caminho A, mantendo Eureka e Zuul).

## Build Maven: o POM agregador da raiz

O `pom.xml` da raiz (`packaging pom`) só tem a lista `<modules>` com os 14 serviços e o BANK-SIMULATOR
(`simulators/bank/bank-simulator`, fora da plataforma, só para o build e o CI). Ele existe para que um único
comando, `./mvnw clean package` na raiz, compile e teste todos os serviços de uma vez (o *reactor* do Maven, na ordem
listada). É o que usam o CI (`.github/workflows/ci.yml`), o `build-all.sh` e a verificação padrão das specs. Também
permite selecionar módulos com `-pl` (ex.: `./mvnw -pl platform/cinegate-users test`) usando o Maven Wrapper da raiz.

Ele é **agregador, não parent**:
- Cada serviço herda de `spring-boot-starter-parent` e declara as próprias versões (o ROUTER usa Spring Cloud
  Finchley.M9; os demais, Finchley.RC1). A raiz não define dependências, versões, plugins nem propriedades, e não gera
  artefato.
- Cada serviço continua compilável e implantável sozinho, sem a raiz: `./mvnw -f platform/cinegate-<nome>/pom.xml
  package`. É a independência que se espera de microsserviços (cada um com o próprio ciclo de versão e deploy).

Regras:
- **Serviço novo:** inclua o módulo em `<modules>` (senão ele fica fora do build, do CI e dos testes) e em `env.sh`
  (skill `new-service`).
- **Não transforme a raiz em parent/BOM** nem centralize versões nela sem spec. Na spec 004 (upgrade), isso pode ser
  avaliado como uma opção (um BOM para alinhar as versões dos 14 serviços), sem perder o build isolado de cada um.
- A `version` da raiz (`1.0.0-SNAPSHOT`) é só identificação; não é herdada pelos serviços.

## Comandos

```bash
export JAVA_HOME=~/.jdk/jdk1.8.0_212                       # JDK 8 desta máquina (os scripts usam esse caminho por padrão)
./mvnw clean package                                        # build + testes de todos os módulos (verificação padrão)
./mvnw -pl platform/cinegate-users test                      # testes de um módulo
docker compose -f resources/support/docker/docker-compose.yml up -d   # MySQL :3708 + Mailpit (:1025 SMTP, :8025 UI)
resources/support/scripts/build-all.sh [--tests]            # build (sem testes por padrão)
resources/support/scripts/start-all.sh                      # sobe os serviços (e o simulador do parceiro) na ordem e espera o Eureka
resources/support/scripts/status.sh | stop-all.sh
resources/support/scripts/start-app.sh [--no-build|--stop] [cinegate-app|cine-demo|bank-demo]  # frontends (nginx): :4200, :4300 e :4400
(cd frontend/cinegate-app && ~/flutter/bin/flutter analyze && ~/flutter/bin/flutter test)   # testes do app
(cd simulators/cinema/cine-demo && PATH=~/.node/bin:$PATH npm test && PATH=~/.node/bin:$PATH npx ng build)   # testes do Cine Demo
(cd simulators/bank/bank-demo && PATH=~/.node/bin:$PATH npm test && PATH=~/.node/bin:$PATH npx ng build)   # testes do Banco Demo
python3 resources/support/scripts/generate-collections.py   # regenera a collection Postman a partir da Bruno
```

Logs dos processos: `resources/support/.run/logs/<servico>.out`. Reset do banco: `docker compose ... down -v`.

## Testes (política)

- **Não há smoke tests externos.** Toda verificação automatizada vive **dentro das aplicações**, com JUnit 4 +
  Mockito, sem banco e sem rede (roda no CI com `./mvnw clean package`).
- Por serviço: testes unitários de domínio/services/clients e **testes de fluxo** do contrato HTTP (MockMvc com
  `RouterClient`, clients, gateways e repositórios mockados), cobrindo o caminho feliz e os erros (`errorCode`).
- Padrão do teste de fluxo (spec 002): um `<Recurso>FlowTest` por controller em `src/test/.../controller`;
  `MockMvcBuilders.standaloneSetup(controller, aliveController)` com `addPlaceholderValue("api.prefix", ...)`, o
  `ApiExceptionHandler` do serviço (POSTAL-CODE: `CodexsResponserRequestHandler`), `StringHttpMessageConverter` +
  Jackson sem timestamps numéricos; **service e clients reais**, mockando só a borda (`RouterClient`, `RestTemplate`,
  `JavaMailSender`, gateways/issuers, repositórios em memória). Campos `@Autowired` dos legados são preenchidos com
  `ReflectionTestUtils.setField`, sem mudar código de produção.
- Todo serviço atrás do ROUTER testa o status check (`.../cinegate-status`: `alive` com o basic de
  `eureka.security.login`, corpo vazio sem ele) com todos os controllers carregados (`StatusCheckFlowTest` ou dentro do
  fluxo), para que nenhuma rota capture o path do status. ROUTER: `run()` completo com `RestTemplate` e tabela de
  Access-Code mockados. DISCOVERY: contexto real do Eureka em porta aleatória (basic auth).
- **Frontends** (spec 014): `flutter analyze` sem avisos e `flutter test` (unitários de domínio e do cliente HTTP com
  `MockClient`; widget das telas com um `FakeApi`, sem rede), também no CI (job `frontend-app`). Textos do cliente só
  no ARB (`lib/l10n/app_pt.arb`), nunca fixos em Dart. Mudança visível no app → verificação no navegador com a
  plataforma no ar, registrada na spec (capturas em `resources/specs/evidencias/<spec>/`). Cine Demo (spec 034):
  `npm test` (Vitest + jsdom: domínio, serviços HTTP com `HttpTestingController`, telas com serviços falsos, sem rede)
  e `ng build` estrito sem avisos, no job `frontend-cine-demo`; textos em `src/app/i18n/pt-BR.json`. Banco Demo
  (spec 042): o mesmo, no job `frontend-bank-demo`.
- **O comportamento atual é o contrato:** um teste novo documenta o que o serviço faz hoje; bug encontrado é corrigido
  com um teste que falha no código anterior e registrado na spec (não "congelado" no teste). Exceções ficam fora dos
  testes de fluxo só com justificativa na spec (ex.: endpoints OAuth2 do AUTHORIZATOR, `JdbcTokenStore` → spec 006, que troca o OAuth2 legado).
- A collection Bruno (`resources/support/bruno/cinegate`) é a ferramenta de verificação **manual** ponta a ponta com
  a plataforma no ar. Pastas 01–17 por serviço/recurso; **cenários** (spec 022): `18 Journeys` (casos de uso do
  cliente), `19 Partner Faults` (parceiro lento, fora do ar, recusas, eventos perturbados) e `20 Concurrency and
  Time` (disputa de assento, expiração em segundos), `21 Partner Checkout` (checkout público do Cine Demo, spec 034) e
  `22 Storefront` (vitrine do app: cinemas e cidades, mídia da sessão, 2º cinema isolado, pedidos paginados, spec 036),
  e `27 Bank Simulator` (banco do cliente: sessão, saldo, extrato, PIX de uma cobrança do cinema, spec 042; o
  `21 Partner Checkout/04` paga o PIX por ele) e `28 Debit Card` (cartão de débito do banco no checkout do cinema:
  aprovação, recusas que mantêm a cobrança pendente, bloqueio, estorno, rotas de lojista assinadas, spec 043). Os cenários usam os **controles de demonstração do simulador**
  (`/partner-simulator/api/demo/*`: criar sessão, injetar falha, tempo de reserva, expirar agora, enviar/reenviar
  evento) e criam a própria sessão, então a collection completa roda de novo **sem** `down -v`. Uma subpasta por
  cenário (`00 Setup`, `01 ...`, limpeza no fim); cenário novo = subpasta nova. Variáveis de runtime ausentes
  (tokens, ids, sessões dos setups) são obtidas pelo pre-request da collection (`collection.bru`, mapa `providers`):
  variável nova salva por um setup entra nesse mapa.
- **Casos de uso** (`resources/specs/CASOS-DE-USO.md`, `UC-NNNN`, substitui a antiga matriz): toda spec que cria ou
  muda um caso de uso atualiza o documento (passos, situação e cobertura: fluxo, pasta Bruno e tela). Caso novo recebe
  o próximo número livre; caso planejado entra com a spec que o entrega.

## Convenções de código

- **Idioma do projeto: inglês (decisão do usuário, 2026-12-05).** Todo artefato do projeto é escrito em inglês:
  código e identificadores, comentários e Javadoc, mensagens de log e de erro, **descrições** (`<description>` dos
  POMs, que vira o `application-description` do serviço; `@Schema`/`@Operation`/`@Tag` do springdoc; descrições de
  seeds e da collection), configuração (`.properties`, `.yml`,
  `pom.xml`, compose), scripts (`.sh`, `.py`), testes (nomes e mensagens) e a collection Bruno. Vale também para o
  **banco de dados e tudo o que depende dele**: nomes de bancos, usuários, tabelas, colunas, índices, constraints e
  valores de `enum`/status, além do DDL (`database.sql`), dos seeds, dos comentários SQL, dos scripts de init do
  Docker (`resources/support/docker/mysql/init/`) e das entidades JPA e converters que mapeiam o schema. A **documentação** (`README.md`, `AGENTS.md`, `CLAUDE.md`, specs, planning, checkpoints, skills) continua em
  pt-br. **Exceção, o conteúdo do cliente:** textos lidos pelo cliente final ou que geram um produto físico ou
  documento dele (e-mails, termo de uso, ingressos, descrição da nota, PDFs e impressos) seguem o **idioma selecionado
  pelo usuário** (decisão de 2026-12-05). Esses textos ficam fora do código, em recursos por idioma (ex.:
  `messages_<locale>`, `terms-<versão>_<locale>.md`), nunca fixos em Java. Enquanto a seleção de idioma não existir
  (item "Idioma do cliente" no `BACKLOG.md`), vale o pt-BR. Arquivos que ainda têm português: traduzir ao tocá-los, sem mudar comportamento, ou pela tradução geral
  registrada no `resources/specs/BACKLOG.md`.
- **Nome:** a plataforma se chama **CineGate** (identificador `cinegate`); até 2026-12-04 era ARCH DEMO (spec 019).
  Registros históricos (specs concluídas, checkpoints) mantêm o nome antigo. Nenhum componente se chama "gate": o
  CINEGATE-ROUTER é o ROUTER (API Gateway da plataforma); um futuro gateway de parceiros terá nome próprio (ex.:
  `cinegate-partner-edge`).
- Pacote base `com.huntercodexs.cinegate.<servico>`; endpoints sob `${api.prefix}` = `/huntercodexs/api/v1/cinegate` (prefixo único, spec 020), seguido do recurso (`/accounts/me`, `/orders`); o ROUTER roteia por recurso (uma rota Zuul por recurso). Serviços e módulos se chamam `cinegate-<nome>` / `CINEGATE-<NOME>` (spec 020).
- Status check obrigatório: o ROUTER chama `{path}/cinegate-status` com basic auth = `eureka.security.login` antes de
  repassar. Serviços novos usam `@GetMapping("/**/cinegate-status")` e ids nos paths restritos ao UUID
  (`{id:" + PublicId.PATTERN + "}`).
- **Ids públicos (spec 025):** o id `AUTO_INCREMENT` de um registro **nunca sai do banco do serviço**. Entidade cujo id
  é exposto (rota, resposta, corpo, header, token, evento, log, e-mail) ganha a coluna `publicId` `char(36)` (UUID v4,
  `PublicId.newId()`, única, não nula e imutável). O campo JSON `id` é o `publicId`, a busca é `findByPublicId`, e as
  referências a registros de outro serviço (`userId`, `orderId`, `partnerId`...) guardam e enviam o id público
  (colunas `char(36)`, DTOs `String` validados com `@Pattern(regexp = PublicId.PATTERN)`). O `id` interno continua como
  chave primária e nas FKs do próprio banco. Serviço novo copia `domain/PublicId` do `cinegate-users`.
- **Serviços novos** (padrão de referência: `cinegate-users`): `config/error` (`ApiError` com faixa de códigos própria,
  `ApiException`, `ApiExceptionHandler`), corpo de erro `{"errorCode", "message"}`, DTOs com Bean Validation, mapper
  estático, timestamps UTC truncados em segundos (colunas `datetime`).
  Faixas: USERS 2000–2099, USER-ADDRESSES 3000–3099, MAILER 4000–4099, ORDER 5000–5099, PAYMENT 6000–6099,
  INVOICE 7000–7099, PARTNER-INTEGRATION 8000–8099, PARTNER-SIMULATOR 9000–9099, AUTHORIZATOR 10000–10099 (só rotas
  internas; reservadas: CINEGATE-AUDIT 11000–11099 (spec 024) e CINEGATE-ROOM-EDITOR 12000–12099 (spec 009)),
  SHORTENER 13000–13099 (spec 041); BANK-SIMULATOR 14000–14099 (spec 042, fora da plataforma); próximo serviço:
  15000–15099.
  ROUTER: `50008` path inválido, `50009` rota não permitida para o Access-Code, `50010` cliente enviou `X-Partner-Code`,
  `50011` rota `/internal/` com Access-Code não interno, `50012` cliente enviou `X-Customer-Id`, `50013` rota exige
  cliente logado, `50014` token de outro client que não o do Access-Code, `50015` `/admin` fora das redes permitidas
  (`router.admin.allowed-networks`, spec 039). Atalhos públicos do ROUTER (sem Access-Code, token nem status check, com
  as proteções de path): a documentação, o `/admin` (038/039) e o link curto `/s/{code}` (spec 041).
- **Conta de serviço interna:** jobs e callbacks entre serviços (sem usuário) usam o client OAuth2 `cinegate_internal`
  (`client_credentials`) + Access-Code `SYS-INTERNAL` (`internalAccess=1`) via `InternalTokenProvider`. O
  `RouterClient.exchange` repassa o token do usuário e cai na conta interna se não houver (ou se a requisição for de
  cliente final, com `X-Customer-Id`); `exchangeInternal` usa sempre a interna. Rotas `.../internal/...` só aceitam Access-Code interno.
- **Access-Code com rotas restritas:** `access_control_router.allowedRoutes` (padrões separados por vírgula; vazio =
  todas; prefixo por segmentos, `*` = um segmento, `$` no fim = path exato), `anonymousRoutes` (spec 015) e `partnerCode` (o ROUTER envia `X-Partner-Code` ao serviço e rejeita esse header vindo do cliente). Parceiros
  usam client OAuth2 com scope `partner` (somente `client_credentials`).
- **Provedores externos** (adquirente, emissor de nota, sistema do parceiro) ficam atrás de uma interface no serviço
  dono; a implementação simulada é um `@Component` trocável.
- **OOP nos serviços de vendas:** value objects imutáveis em `domain/` (ex.: `Money`, `SeatCode`,
  `SeatSelection`, ids tipados) validados no construtor (`IllegalArgumentException` → 400), persistidos por
  `AttributeConverter` em `database/converter`. DTOs continuam com tipos simples + Bean Validation (contrato JSON);
  entidades sem setters de status, com fábrica (`OrderEntity.reserve`) e transições (`cancel()`) regidas pelo `enum`.
- **Compra em tempo real (specs 003 e 026):** `RESERVED → (tickets) → CONFIRMED → PAYMENT_PENDING → PAID`,
  `CANCELED` e `PAID → REFUNDED` (`OrderStatus.canChangeTo`). O `pay` pede a cobrança ao parceiro (uma por reserva);
  o parceiro vende os assentos junto com o pagamento (sem `confirm` separado) e avisa por `CHARGE_PAID` /
  `CHARGE_REFUSED` / `CHARGE_EXPIRED` / `CHARGE_REFUNDED` / `INVOICE_ISSUED`; pagamento depois do prazo é estornado
  (o ORDER pede o `refundCharge`). Horário da sessão (spec 033, `SalesRules`): venda até 40 min antes do fim
  (`endsAt`), depois do início só com aceite e sala ≥ 60% livre; o cliente cancela o pedido `PAID` em até 15 min com
  motivo (`REFUNDED` + estorno). Passos comuns (expirar, aprovar, compensar, estornar) em
  `OrderSettlement`. Chamadas que podem ser repetidas são idempotentes: `Idempotency-Key` no `POST /orders` (também
  enviada à reserva do parceiro), callbacks `/internal/` (o chamador reenvia em qualquer não-2xx; eventos do parceiro
  deduplicados por `partnerId`+`eventId`) e estorno (`refundRequestedAt`/`refundedAt`, reenviado pela reconciliação).
  Entidades alteradas por callbacks/jobs usam `@Version` (conflito → 409). Tempo via bean `Clock` (testável).
- CINEGATE-POSTAL-CODE mantém o formato legado (`CodexsResponserException` / `CodexsResponserSettings`).
- Um banco por serviço, sem FK entre serviços e sem consulta a banco de outro serviço (o código precisa continuar
  funcionando com os bancos em servidores diferentes; ver `resources/planning/arquitetura-de-dados.md`). Dentro do banco
  de um serviço, as tabelas relacionadas usam FK (levantamento no `BACKLOG.md`). Jobs
  `@Scheduled` novos devem ser idempotentes e prontos para várias réplicas: a rodada só roda com o `job/JobLock` do
  serviço (tabela `scheduled_locks` no próprio banco, relógio do banco; copie a classe e a `ScheduledLockEntity` do
  `cinegate-order`, spec 018). DDL de referência em `src/main/resources/database.sql` e criação do
  banco em `resources/support/docker/mysql/init/00-cinegate.sh`.
- Configuração sensível sempre por variável de ambiente com default de demonstração: `${DB_PASSWORD:cinegate_users_pwd}`.
  Cada serviço usa o próprio usuário MySQL (`cinegate_<serviço>`, `GRANT` só no próprio banco, spec 016); serviço
  novo com banco ganha o usuário pelo `01-cinegate-users.sh` (todo banco `cinegate_*`).
- **Correlation-id (spec 040):** todo serviço tem `config/correlation` (copie do `cinegate-users`: `CorrelationId`,
  filtro de entrada, interceptor de saída no `RestTemplateBuilder` e config) e `logging.pattern.level` com
  `[%X{correlationId}]`. `RestTemplate` criado com `new` para chamar a plataforma recebe o `CorrelationIdInterceptor`
  (nunca nos clientes de terceiros); tarefa entregue a executor usa `CorrelationId.propagate`, rodada de `@Scheduled`
  usa `CorrelationId.runAsNew`. O ROUTER devolve o `X-Correlation-Id` em toda resposta. Não dependa do Sleuth/Zipkin
  para isso (decisão do usuário: devem sair do projeto).
- Use `@Slf4j`; nada de `System.out.println`. Não exponha mais endpoints do actuator que `health,info,metrics,prometheus`.
- Novo serviço ou rota: siga `.claude/skills/new-service/SKILL.md` (rotas Zuul por recurso, inclusive para recurso novo de serviço existente, módulo no POM raiz, `env.sh`, seed,
  collection Bruno, testes de fluxo, README).
- Commits seguem o padrão existente: `tipo: [estado] [contexto] descrição` (ex.: `feat: [stabled] [work] ...`).
  **Mensagens de commit em inglês** (título e corpo; decisão do usuário, 2026-12-05, a partir do `5a4271f`). Os commits
  anteriores, em português, ficam como estão.

## Finais de linha (importante)

Vários arquivos legados usam **CRLF** (todos os `application.properties`, os POMs dos serviços e parte dos `.java` do
authorizator/rules); os demais usam LF. Preserve o final de linha original ao editar: confira com
`grep -c $'\r' <arquivo>` antes e use `git diff --stat` depois. Uma alteração de poucas linhas que aparece como o arquivo
inteiro no diff indica que o CRLF foi perdido.

## Fluxo de trabalho (spec-driven)

1. Mudança não trivial → spec em `resources/specs/` (modelo `_template.md`, índice em `README.md`, número reservado
   no `ROADMAP.md` quando existir), aprovada antes de implementar. Indique os RF/IMPL de origem do planning.
2. Implemente em passos pequenos, com testes unitários e de fluxo no próprio serviço. Rode `./mvnw clean package`.
   Se tocar comportamento HTTP, valide também manualmente pela collection Bruno com a plataforma no ar.
3. Atualize a spec (checkboxes + registro de execução), `ESTADO-ATUAL.md`, `ROADMAP.md`, os casos de uso (`CASOS-DE-USO.md`), README e a collection
   (Bruno → `generate-collections.py`). Se a mudança afetar o desenho da arquitetura (serviço, ator, seta, rota
   interna, passo do ROUTER), anote-a em `resources/diagrams/ATUALIZACOES-PENDENTES.md`; não edite os diagramas.
   Se mudar o consumo de recursos (serviço/processo novo, `JAVA_OPTS`, versão de Java/Spring, infraestrutura nova no
   compose/cluster), meça de novo e atualize `resources/planning/requisitos-de-hardware.md` (seção "Quando atualizar").
4. Melhorias encontradas fora do escopo vão para `resources/specs/BACKLOG.md`, não para o código.

## Estrutura do repositório

```
platform/                 # um projeto Maven por serviço da plataforma
frontend/                 # frontends da plataforma (cinegate-app = app do cliente, Flutter, 014)
simulators/               # terceiros simulados fora da plataforma, um por pasta com sistema e site (spec 044):
  cinema/                 #   partner-simulator (sistema do cinema, 33010) + cine-demo (site, Angular, 034)
  bank/                   #   bank-simulator (banco do cliente, 33020, 042) + bank-demo (app, Angular, 042)
resources/planning/       # planejamento do produto (planning-NNNN.md)
resources/specs/          # specs, baseline, roadmap, estado atual, backlog
resources/diagrams/       # diagramas atuais (old/ = histórico; old/midias/ = imagens da documentação original)
resources/support/        # docker, scripts, bruno, postman, .run (runtime, ignorado)
.claude/skills/           # skills do projeto (spec, run-local, new-service)
```

## Limites e cuidados

- **Não** commitar/pushar sem pedido explícito. **Não** alterar `LICENSE`.
- `trash/` (inclusive dentro dos serviços), `resources/diagrams/old/`, `tasks.ods`: não usar nem editar, salvo pedido.
- Credenciais nos `application.properties`/`database.sql` são **de demonstração**. Nunca introduza credenciais reais.
- Upgrades de Java/Spring Boot/Spring Cloud ou troca do Zuul/OAuth2 só via spec. Spec 004 = **caminho A** (decisão do
  usuário, 2026-12-04): Java 11 + Boot 2.3 + Hoxton, **mantendo Eureka, Zuul e o OAuth2 legado**, sem mudar o
  comportamento da plataforma. Não proponha trocar o Zuul ou o Eureka dentro da 004.
- **Frontend e negócio antes da técnica (decisões do usuário, 2026-12-04 e 2026-12-06):** primeiro os **frontends
  funcionais** sobre o backend atual (bloco 1 do ROADMAP: app do cliente 014, parceiro simulado 034, console de
  operação 035, e o cadastro do cinema na plataforma, 029 etapa 1), depois as regras de negócio e os requisitos funcionais (bloco 2), e a evolução técnica por último
  (bloco 3). Spec de negócio que muda o que o cliente, o operador ou o parceiro veem atualiza também as telas.
  **Nenhuma versão de stack sobe** (nem de biblioteca, salvo correção de segurança bloqueante, com spec) e nenhuma
  ferramenta nova entra até a plataforma estar 100% funcional: blocos 1 e 2 concluídos, `./mvnw clean package` verde
  e a collection Bruno completa sem falhas. **Exceção:** o Flutter (e o necessário para servir os frontends) entra já
  no bloco 1; o backend segue na stack atual. **Exceção (2026-12-08, prioridade 0):** o Spring Boot Admin 2.0.6
  embutido no CINEGATE-DISCOVERY (spec 038), por ser parte do desenho original da plataforma. Dependências novas de uma spec de negócio
  usam versões compatíveis com a stack atual (Java 8, Boot 2.0.1).
- **Rede local (spec 039):** pelos scripts, só o ROUTER escuta em todas as interfaces; os demais (discovery, simulador e
  serviços) escutam em `127.0.0.1` e se registram no Eureka com esse endereço (`service_java_opts` em `env.sh`). Não
  exponha serviço novo na rede: ele entra nessa regra sozinho. Em cluster, o equivalente é a `NetworkPolicy` (spec 012).
- Os scripts sobem 15 JVMs com heap limitado (`JAVA_OPTS` em `resources/support/scripts/env.sh`); sem o limite a
  máquina fica sem memória e o sistema mata processos. Consumo medido (~6,5 GB com MySQL e Mailpit) e perfis de máquina:
  `resources/planning/requisitos-de-hardware.md`.
