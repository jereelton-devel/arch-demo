# CONTEXT — checkpoint do trabalho (2026-12-05, fim da sessão de regras de idioma)

Documento para retomar o trabalho em outra sessão sem o histórico da conversa. Regras gerais do repositório:
`AGENTS.md` (canônico) e `CLAUDE.md`. Estado do projeto: `resources/specs/ESTADO-ATUAL.md`, `ROADMAP.md`,
`BACKLOG.md`. Versões anteriores deste arquivo estão no histórico do git.

- **Branch:** `refactor/cinegate` (principal: `main`), **sincronizada** com `origin/refactor/cinegate`.
- **Últimos commits** (sessão anterior, pedidos pelo usuário): `de3ce75` (spec 016), `bf3202a` (spec 020) e
  `1e9072d docs: [stabled] [checkpoint] atualiza CONTEXT.md`. **Nesta sessão não houve commit.**
- **Working tree (não commitado):** `AGENTS.md`, `CLAUDE.md`, `resources/specs/BACKLOG.md`, 8 `pom.xml` (descrição
  traduzida) e este `CONTEXT.md`, alterados nesta sessão; feitos **pelo usuário**: renomeação dos arquivos de checkpoint
  (`restart.md` → `tasks-restart.md`, `now.md` → `tasks-stop-for-a-moment.md`, `today.md` → `tasks-stop-for-today.md`,
  `checkpoint-template-agora.md` → `checkpoint-template-for-a-moment.md`, `checkpoint-template-hoje.md` →
  `checkpoint-template-for-today.md`, já no stage) e uma linha em branco (CRLF) removida do
  `platform/cinegate-router/pom.xml` (não mexer).
- **Plataforma:** serviços parados. Docker: `cinegate-mailpit` no ar; `cinegate-mysql` **parado** (`Exited`), com o
  volume da verificação da 020 (subir com `docker compose -f resources/support/docker/docker-compose.yml up -d`).

---

## 1. Objetivo do projeto ou atividade

- **Projeto:** **CineGate** (identificador `cinegate`; até 2026-12-04 chamava-se ARCH DEMO). Plataforma demonstrativa de
  microsserviços Java/Spring para venda de ingressos de cinema como serviço. Parceiros (operadores de cinema) integram
  o sistema deles; o cliente final compra pela plataforma. Requisitos: `resources/planning/planning-0001.md`
  (RF001–RF020, IMPL001–IMPL043).
- **Forma de trabalho:** spec-driven. Spec em `resources/specs/` aprovada antes de implementar; execução em passos,
  com validação do usuário a cada passo.
- **Atividade atual:** nenhuma spec em execução. A sessão anterior concluiu a **016** (dados do comprador e LGPD) e a
  **020** (serviços `cinegate-<nome>` e prefixo único). Esta sessão só respondeu dúvidas do usuário (bloqueio
  distribuído da 018, origem das specs) e **registrou as regras de idioma do projeto** (seção 3). **Parada obrigatória** (regra do usuário): terminadas as
  funcionalidades/regras de negócio em andamento, parar para o usuário retomar as análises antes de qualquer recurso
  novo. **Não iniciar a 018 nem outra spec sem o pedido dele.**

## 2. Contexto técnico e arquitetural

- **Stack (congelada; ver "Portão" na seção 4):** Java 1.8 (`~/.jdk/jdk1.8.0_212`), Spring Boot 2.0.1.RELEASE, Spring
  Cloud Finchley.RC1 (ROUTER: Finchley.M9), Eureka, Zuul, Ribbon, Hystrix, Sleuth, Spring Security OAuth2 legado
  (`JdbcTokenStore`), JPA/Hibernate 5.2 + MySQL 8 (driver 5.1.46), Lombok, springdoc 1.6.4, JUnit 4 + Mockito 2.
  Build: `./mvnw` na raiz (POM **agregador, não parent**; cada serviço compila sozinho com
  `./mvnw -f platform/cinegate-<nome>/pom.xml package`). Versão: `1.0.0-SNAPSHOT`.
- **Serviços (spec 020):** pastas `platform/cinegate-<nome>`, `spring.application.name`/`artifactId` `CINEGATE-<NOME>`.
  DISCOVERY :33000, ROUTER :33001, AUTHORIZATOR, RULES, POSTAL-CODE, USERS, USER-ADDRESSES, MAILER,
  PARTNER-INTEGRATION, ORDER, PAYMENT, INVOICE (portas aleatórias), PARTNER-SIMULATOR :33010 (sistema externo do
  parceiro, fora do Eureka/ROUTER, `X-Api-Key`, API própria em `/partner-simulator/api`, mantida). Classes de aplicação
  `CinegateRouterApplication`, `CinegateAuthorizatorApplication`, `CinegateDiscoveryApplication`.
- **Prefixo único (spec 020):** `P = /huntercodexs/api/v1/cinegate` + recurso para **todos** os serviços atrás do ROUTER
  (`api.prefix=P`). OAuth2: `P/oauth/token`, `P/oauth/check_token` (`oauth.server.custom.endpoint=P/oauth`); endpoint
  de exemplo do AUTHORIZATOR `P/test`. Swagger: `P/docs/cinegate-<nome>/swagger-ui` e `/api-docs/cinegate-<nome>`.
  Status check: `{path}/cinegate-status` (basic `eureka.security.login`), roteado pelo recurso.
- **ROUTER roteia por recurso** (uma rota Zuul por recurso, `strip-prefix=false`, `sensitive-headers=` vazio; arquivo
  `platform/cinegate-router/src/main/resources/application.properties`, **CRLF**):

  | `P/...` | Serviço |
  |---|---|
  | `oauth/**`, `test/**`, `internal/customers/**` | AUTHORIZATOR |
  | `check-rules/**` | RULES |
  | `address/**` | POSTAL-CODE |
  | `accounts/**`, `users/**`, `internal/users/**` | USERS |
  | `addresses/**` | USER-ADDRESSES |
  | `messages/**` | MAILER |
  | `partners/**` | PARTNER-INTEGRATION |
  | `orders/**`, `internal/orders/**`, `internal/partner-events/**` | ORDER |
  | `payments/**`, `internal/payments/**` | PAYMENT |
  | `invoices/**`, `internal/invoices/**` | INVOICE |
  | `docs/cinegate-<nome>/**`, `/api-docs/cinegate-<nome>/**` | o serviço do nome |

  `/admin/**` → DISCOVERY (sem mudança). Regex de documentação no `AccessControlRouterFilter`:
  `^(/api-docs(/.*)?|/huntercodexs/api/v1/cinegate/docs/cinegate-[a-z0-9-]+/swagger-ui(/.*)?)$`.
- **Comunicação:** cliente → ROUTER → serviço; entre serviços também via ROUTER (`RouterClient`: `exchange` repassa o
  token do usuário ou cai na conta interna; `exchangeInternal` sempre `cinegate_internal` + `SYS-INTERNAL`). Sem mensageria.
- **Access-Codes (seed do `cinegate_router.access_control_router`):** `XYZ-123`/`XYZ-456` (operador, `password`, todas as
  rotas); `PTN-CINE-DEMO` (parceiro, `client_credentials`, `allowedRoutes=P/partners`, `X-Partner-Code: CINE-DEMO`);
  `SYS-INTERNAL` (`internalAccess=1`, único aceito em `/internal/`); `APP-WEB` (cliente final, `customerAccess=1`,
  `allowedRoutes` `P/accounts/`, `P/partners$`, `P/partners/*/showtimes`, `P/orders`; `anonymousRoutes`
  `P/accounts/terms`, `P/accounts/sign-up`, `P/accounts/verification`, `P/partners$`, `P/partners/*/showtimes`).
  Regra das RULES: `serviceId` `CINEGATE-POSTAL-CODE`.
- **Bancos:** 12 bancos `cinegate_*` num MySQL local; **usuário MySQL por serviço** (spec 016): `cinegate_<serviço>` /
  `cinegate_<serviço>_pwd`, `GRANT` só no próprio banco, criado por `resources/support/docker/mysql/init/01-cinegate-users.sh`
  (idempotente; `mysql_native_password`). Propriedades `${DB_USERNAME:cinegate_<x>}`/`${DB_PASSWORD:cinegate_<x>_pwd}`;
  root do compose em `DB_ROOT_PASSWORD` (padrão `root123`). Admin: `docker exec -it cinegate-mysql mysql -uroot -proot123`.
- **Jobs `@Scheduled` (idempotentes, sem bloqueio entre réplicas):** `OrderReconciliationJob`, `PixExpirationJob`,
  `SimulatedPixSettler`, `PartnerEventForwardJob`, `ReservationExpirationJob`.
- **Faixas de erro, filtro do ROUTER (50008–50014) e padrões de código:** AGENTS.md.

## 3. Requisitos funcionais e não funcionais

- **Specs concluídas:** 000, 001, 002, 003, 015, 019, **016**, **020**.
- **Spec 016 (concluída, `de3ce75`)** — `resources/specs/016-dados-do-comprador-e-lgpd.md`:
  - ORDER: `POST P/orders/{id}/confirm` com corpo opcional `{"documentOnInvoice": true}` (conta sem CPF → `5022`; a
    escolha muda até o pagamento, depois `5019`); coluna `orders.documentOnInvoice`; `OrderSettlement.completePaid`
    busca a identidade e envia `buyer {name, document}` ao INVOICE; e-mail de ingressos com
    `Titular: Maria S. (CPF ***.982.247-**)` (`TicketHolder`).
  - USERS: `GET P/internal/users/{id}/invoice-identity?orderId=` (nome + CPF completo, `2011` sem CPF, registro em
    `personal_data_access_log`); `GET P/users/{id}` com CPF mascarado; termo 1.1 (`terms-1.1.md`,
    `users.terms.version=${USERS_TERMS_VERSION:1.1}`), `termsUpdateAvailable` em `GET P/accounts/me` e
    `POST P/accounts/me/terms` (`2003` se não for a vigente).
  - INVOICE: `buyerDocument` cifrado (AES-256-GCM, `v1:`+base64(IV+cifra+tag), `FieldCipher`,
    `EncryptedCpfConverter`, `FieldCipherInstaller`, chave `invoice.data-key=${INVOICE_DATA_KEY:<demo>}`); respostas
    mascaradas; `GET P/internal/invoices?partnerId=[&orderId=]` (mascarada) e `GET P/internal/invoices/{id}/full?partnerId=`
    (completa, `7001` de outro parceiro, registro em `personal_data_access_log`).
  - PARTNER-INTEGRATION: `GET P/partners/me/invoices[?orderId=]` (lista mascarada) e `GET P/partners/me/invoices/{id}`
    (detalhe completo); `8008` sem credencial de parceiro, `8012` nota não encontrada, `8013` falha no INVOICE.
  - Decisões D1–D4 do usuário: verificação do titular na entrada → BACKLOG; cifra do CPF do USERS → spec 013; termo 1.1
    só com aviso (sem bloqueio); usuário MySQL por serviço nesta spec.
- **Spec 020 (concluída, `bf3202a`)** — `resources/specs/020-servicos-cinegate-e-prefixo-unico.md`: renomeação
  `service-<nome>`/`SERVICE-<NOME>` → `cinegate-<nome>`/`CINEGATE-<NOME>` e prefixo único com roteamento por recurso
  (seção 2). Sem mudança de comportamento além de nomes e paths.

- **Regras de idioma (decisões do usuário, 2026-12-05; registradas em `AGENTS.md` "Idioma do projeto", `CLAUDE.md`,
  memória `project-language-english`):**
  - Tudo o que é do projeto fica em **inglês**: código e identificadores, comentários e Javadoc, logs, mensagens de
    erro, **descrições** (`<description>` do POM, que vira o `application-description`; `@Schema`, `@Operation` e
    `@Tag`; seeds; collection), configuração (`.properties`, `.yml`, POM, compose), scripts, testes, collection Bruno e
    o **banco de dados e o que depende dele** (bancos, usuários, tabelas, colunas, índices, constraints, valores de
    enum, DDL, seeds, comentários SQL, scripts de init, entidades e converters JPA).
  - A **documentação** (README, AGENTS, CLAUDE, specs, planning, checkpoints, skills) e as respostas ao usuário
    continuam em **pt-br**. Isso foi interpretação minha, informada ao usuário, que não a contestou.
  - **Conteúdo do cliente:** textos lidos pelo cliente final ou que geram produto físico ou documento dele (e-mails,
    termo de uso, ingressos, descrição da nota, PDFs e impressos) seguem o **idioma selecionado pelo usuário**. Ficam
    em recursos por locale (`messages_<locale>`, `terms-<versão>_<locale>.md`), nunca fixos em Java. Até existir a
    escolha de idioma, vale o pt-BR. Hoje **não há i18n nenhum**: a conta não guarda idioma e os textos estão fixos
    (`AccountService`, `OrderSettlement`, `terms-1.0.md`/`terms-1.1.md`, descrição padrão
    `"Ingressos de cinema - pedido {orderId}"` no `InvoiceRequestDto`).
  - Português existente: traduzir ao tocar no arquivo, sem mudar comportamento (preservando CRLF), ou pela tradução
    geral (item do BACKLOG).

## 4. Decisões técnicas tomadas e suas justificativas

| Decisão (do usuário) | Justificativa / registro |
|---|---|
| **Spec 004 = caminho A** (2026-12-04): Java 11 + Boot 2.3 + Hoxton, **mantendo Eureka, Zuul e OAuth2 legado** | Preserva o funcionamento. **Descartado:** caminho B (Boot 3 + Spring Cloud Gateway) → BACKLOG; troca do OAuth2 → 006. Memória `spec-004-path-a` |
| **Negócio antes da técnica + portão** (2026-12-04): nenhuma versão de stack/biblioteca sobe e nenhuma ferramenta nova entra até o bloco 1 do ROADMAP estar 100% | Memória `business-before-tech`; AGENTS "Limites" |
| **Parada obrigatória** (2026-12-04): concluídas as funcionalidades de negócio em andamento, parar para a análise do usuário | Memória `business-before-tech` |
| **Ordem das specs:** bloco 1 = 019 → 016 → 018 → 017 → 008 → 009 → 010 → 011 → 014; bloco 2 = 004 → 006 → 013 → 005 → 007 → 012 | ROADMAP "Ordem sugerida". A 020 entrou fora da ordem, por pedido direto do usuário |
| **Cliente é da plataforma**; nenhum dado pessoal ao parceiro fora da 016; CPF nunca completo em log, mascarado nas respostas | AGENTS "Dados do cliente e LGPD" |
| Spec 016 D1–D4 (seção 3) | Registro na spec 016 |
| Spec 019 D1 (2026-12-04): **não** renomear a pasta local nem o repositório GitHub `arch-demo` | Virará um projeto/repositório novo no futuro |
| Spec 020 D1: prefixo único `/huntercodexs/api/v1/cinegate` + recurso | **Descartados:** troca literal (`/huntercodexs/cinegate/cinegate-users/api`) e `/huntercodexs/cinegate-users/api` |
| Spec 020 D2: renomear tudo, inclusive registros históricos | Exceções: mensagens de commit já publicadas; tabela de mapeamento da spec 019; cabeçalhos "SERVICE DISCOVERY" (conceito do Eureka); constantes Java `SERVICE_*` do ROUTER; `serviceId` de exemplo `SERVICE-PLUS`; tabela legada `address_service_demo`; API do simulador |
| Spec 020 D3/D4: `down -v` autorizado para a verificação; executar direto (pedido + respostas = aprovação) | Registro na spec 020 |
| Futuro gateway de parceiros: nome `cinegate-partner-edge`; nada se chama só "gate" | AGENTS "Convenções" |
| Lista de notas do parceiro mascarada; CPF completo só no detalhe (com registro) | Minimização (LGPD art. 6º, III), ajuste na execução da 016 |
| R11 da 016 por revisão + varredura de logs, sem utilitário de máscara novo | `toString` dos DTOs/valores com CPF já mascara |
| POM da raiz continua agregador | AGENTS "Build Maven" (BOM pode ser avaliado na 004) |
| **Projeto em inglês** (2026-12-05), inclusive `.properties`, descrições (POM) e banco/schema; documentação em pt-br | Pedidos do usuário nesta sessão; seção 3 |
| **Conteúdo do cliente no idioma do usuário** (2026-12-05): e-mails, termo, ingressos, nota, impressos | Pedido do usuário; padrão pt-BR até a seleção existir; recurso no BACKLOG ("Idioma do cliente") |
| Colunas do ViaCEP (`cep`, `logradouro`, `bairro`, `localidade`, `uf`, `ibge`, `gia`, `ddd`, `siafi`, `complemento`) **não** são renomeadas na tradução simples | Estão na resposta da API do POSTAL-CODE (`AddressResponseDto`) e são consumidas pelo USER-ADDRESSES: renomear muda contrato e precisa de spec própria (anotado no BACKLOG) |

## 5. Implementações realizadas

**Implementado e commitado antes desta sessão:** specs 000, 001, 002, 003, 015, 019; documento de hardware;
arquitetura de dados; versão 1.0.0.

**Implementado e commitado nesta sessão:**
- **Spec 016** (`de3ce75`): ver seção 3. Testes por serviço: INVOICE 40, USERS 78, ORDER 130, PARTNER-INTEGRATION 65.
  Bruno: pasta nova `17 Buyer Data (LGPD)` (27 requisições); pasta 16 espera o termo `1.1`.
  Verificação: `./mvnw clean package` **631 testes, 0 falhas** (eram 577); bancos recriados; Bruno 01–17
  **135 requisições / 247 asserts / 0 falhas** (eram 108/189); CPF cifrado no banco; registros de acesso sem CPF;
  varredura de CPF válido nos logs (`resources/support/.run/logs/*.out` e `~/logs/SERVICE-*`): 0.
- **BACKLOG** (no `de3ce75`), análise de autenticação do usuário: (1) bloqueio por tentativas no login do operador e fim
  da senha em texto puro legado (`isValidCredentials`); (2) papéis do operador (`ROLE_ADMIN`/`ROLE_USER`/`ROLE_CLIENT`)
  aplicados nas rotas (hoje nenhum serviço nem o ROUTER confere); (3) secrets dos clients OAuth2 com hash (hoje base64 +
  `NoOpPasswordEncoder`), rotação e limite de tentativas (ligado às specs 013/006).
- **README** (no `de3ce75`): removida a "documentação original" (seções "Detalhes da arquitetura" até o fim; ~800
  linhas). `resources/midias/` ficou sem referência no README (imagens mantidas; ver pendências).
- **Spec 020** (`bf3202a`): `git mv` das 13 pastas, das 3 classes `Service*Application` e das pastas Bruno
  `02 CEP (CINEGATE-POSTAL-CODE)`/`03 Rules (CINEGATE-RULES)`; prefixo único; 22 rotas Zuul por recurso + rotas de
  documentação; regex de documentação; testes do ROUTER (rota do parceiro `P/partners`, limites `partnersx`/`partners-x`);
  seeds; scripts (`env.sh`), POM raiz, CI; AGENTS, skills `new-service`/`spec`, `_template`, baseline, README, specs,
  ESTADO-ATUAL, ROADMAP, índice, `ATUALIZACOES-PENDENTES.md` (S1, S2, N4).
  Verificação: **631 testes, 0 falhas**; bancos recriados; 11 apps `CINEGATE-*` UP no Eureka; Bruno 01–17
  **135/247/0 falhas**; Swagger dos 8 serviços pelo ROUTER (200); path antigo → 404; Postman regenerada.

**Feito nesta sessão (não commitado, sem spec: só regras e texto):**
- `AGENTS.md`: regra "Idioma do projeto" no topo de "Convenções de código" (inglês, descrições, banco, exceção do
  conteúdo do cliente). `CLAUDE.md`: linha de idioma aponta para ela.
- `resources/specs/BACKLOG.md`, em "Melhorias técnicas":
  - item novo **"Idioma do cliente (i18n do conteúdo do cliente final)"**: preferência de idioma na conta (USERS,
    padrão `pt-BR`, talvez `Accept-Language` para o anônimo), textos em recursos por locale, ORDER e USERS passando o
    idioma, `GET P/accounts/terms` por idioma. Ressalva: a NFS-e tem regras fiscais de idioma, e a spec decide se a
    descrição da nota segue o usuário. Sugerido por mim: entrar na **017** (o usuário ainda não decidiu);
  - item novo **"Traduzir para o inglês o que resta em português no projeto"**: cerca de 63 arquivos fora de
    `target/`/`trash/` (comentários de `application.properties` e `database.sql`, scripts de `support/scripts` e
    `docker/`, testes de USER-ADDRESSES, POSTAL-CODE e ORDER, Bruno, textos de e-mail); bancos, tabelas, índices e
    status já estão em inglês; colunas do ViaCEP ficam para spec própria.
- `<description>` traduzido em 8 POMs (INVOICE, MAILER, ORDER, PARTNER-INTEGRATION, PARTNER-SIMULATOR, PAYMENT, USERS,
  USER-ADDRESSES; os 8 são LF, uma linha cada). Verificação: só `./mvnw -o validate` OK; o `clean package` completo
  **não foi rodado** (mudança só de metadado).
- Memória nova `project-language-english.md` (+ linha no `MEMORY.md`).

**Planejado (não iniciado):** 018, 017, 008, 009, 010, 011, 014; depois 004, 006, 013, 005, 007, 012.

## 6. Arquivos e componentes envolvidos

- Specs: `resources/specs/016-dados-do-comprador-e-lgpd.md`, `020-servicos-cinegate-e-prefixo-unico.md`, `ROADMAP.md`,
  `ESTADO-ATUAL.md`, `BACKLOG.md`, `README.md` (índice), `_template.md`.
- Código 016: INVOICE (`domain/Cpf`, `domain/Buyer`, `config/crypto/FieldCipher`, `database/converter/*`,
  `controller/InternalInvoiceController`, `PersonalDataAccessLogEntity`); USERS (`identity/*`, `TermsAcceptanceRequestDto`,
  `terms/terms-1.1.md`, `PersonalDataAccessLogEntity`); ORDER (`OrderConfirmRequestDto`, `TicketHolder`, `UsersClient`,
  `InvoiceClient`, `OrderSettlement`); PARTNER-INTEGRATION (`invoice/*`, `controller/PartnerInvoiceController`).
- Código 020: `platform/cinegate-router/.../config/filter/AccessControlRouterFilter.java` (regex) e
  `application.properties` (rotas); `application.properties` de todos os serviços (`api.prefix`, springdoc).
- Infra: `resources/support/docker/docker-compose.yml`, `mysql/init/00-cinegate.sh`, `mysql/init/01-cinegate-users.sh`,
  `resources/support/scripts/env.sh`.
- Collections: `resources/support/bruno/cinegate/` (01–17; a 12 não existe), Postman gerada por
  `python3 resources/support/scripts/generate-collections.py`.
- Docs: `AGENTS.md`, `CLAUDE.md`, `README.md`, `.claude/skills/{spec,run-local,new-service}/SKILL.md`,
  `resources/planning/arquitetura-de-dados.md`, `resources/diagrams/ATUALIZACOES-PENDENTES.md`.
- Memória do Claude Code (`~/.claude/projects/-home-jereelton-Documents-Devel-Java-demo-projects-git-jereelton-devel-arch-demo/memory/`):
  `business-before-tech.md`, `spec-004-path-a.md`, `diagram-updates-noted-not-edited.md`,
  `project-language-english.md`, `MEMORY.md`.
- Checkpoints: `resources/checkpoints/` (`CONTEXT.md`, `tasks-restart.md`, `tasks-stop-for-a-moment.md`,
  `tasks-stop-for-today.md`, `checkpoint-template-for-a-moment.md`, `checkpoint-template-for-today.md`; nomes novos dados
  pelo usuário nesta sessão).

## 7. Problemas encontrados e respectivas soluções

- Stubs do `InvoiceClient.issue` de 4 argumentos não casavam com a chamada de 5 (comprador): `isNull()` no 5º argumento.
- Código `2009` já existia no USERS: o "conta sem CPF" virou `2011`.
- Bruno com versão do termo fixa em `"1.0"`: passou a usar `{{termsVersion}}` (lida do `GET P/accounts/terms`).
- **Execução da Bruno sem `bru`/node na máquina:** executor JS próprio `run.mjs` no scratchpad da sessão (fora do
  repositório; pode ter sido apagado), rodado na imagem docker `node:20-alpine` já existente:
  `docker run --rm --network host -v <collection>:/c:ro -v <dir-do-run.mjs>:/r:ro node:20-alpine node /r/run.mjs /c`.
  Detalhes: query fica na própria URL (o `params:query` só espelha); `body: formUrlEncoded`. O Nashorn (`jjs`) não serve
  (sem arrow functions/`await`). Executor no CI continua no BACKLOG.
- Na 020, renomeações que o git não detectou (arquivos pequenos ou reescritos: README do POSTAL-CODE, propriedades do
  ROUTER, `folder.bru` das pastas 02/03) aparecem como A/D; conteúdo correto.
- CRLF: substituições feitas em bytes; diffs dos POMs/`application.properties` conferidos (pequenos; o do ROUTER maior
  pela reescrita das rotas).
- Pasta Bruno 14 cancela uma sessão do simulador: repetir a collection completa exige `down -v`.

## 8. Pendências e atividades não concluídas

1. **Nada desta sessão está commitado** (regras de idioma, BACKLOG, 8 POMs, este `CONTEXT.md`, renomeação dos
   checkpoints feita pelo usuário): o usuário decide se e quando commita.
2. **Imagens de `resources/midias/`** sem uso no README desde a remoção da documentação original: o usuário não pediu
   para apagar; ofereci remover a pasta (aguardando decisão).
3. Diagramas: itens em `ATUALIZACOES-PENDENTES.md` (A, R, N, U, V, P, L, D1–D3 da 016, S1–S2 da 020, N3–N5 do nome) —
   o usuário redesenha.
4. Variáveis antigas no shell do usuário (`ARCH_DEMO_LOG_DIR`, `EUREKA_USERNAME=arch...`) e pastas de log antigas em
   `~/logs/SERVICE-*` (agora `~/logs/CINEGATE-*`): limpeza do lado do usuário.
5. Bancos de outra máquina/volume antigo: recriar com `down -v` (paths e nomes novos nos seeds) ou atualizar
   `access_control_router`/`rules` e rodar `01-cinegate-users.sh`.
6. Questão aberta do ROADMAP antes da 008: dono de catálogo, salas e sessões (plataforma × parceiro).
7. Critério de aceite da 016 "conta com termo 1.0 vê o aviso e aceita o 1.1": coberto só por teste de fluxo
   (`TermsAcceptanceFlowTest`), não pela Bruno.
8. **Onde entra o "Idioma do cliente"**: sugeri a spec 017 (preferência de idioma é dado da conta) ou uma spec própria
   antes da 014; o usuário **não decidiu**. ROADMAP não alterado.
9. **Tradução do português existente**: o usuário não disse se quer uma spec/tarefa de tradução geral agora ou só ao
   tocar nos arquivos (pergunta feita, sem resposta). Colunas do ViaCEP: spec própria, se ele quiser.
10. `./mvnw clean package` completo não foi rodado depois da troca das descrições dos POMs (só `validate`).

## 9. Próximos passos

**Primeira atividade ao retomar:** continuar aguardando a análise do usuário (parada obrigatória depois da 016/020) e
perguntar, juntas, as decisões abertas: pendência 2 (imagens de `resources/midias/`), 8 (spec do "Idioma do cliente")
e 9 (tradução geral agora ou ao tocar). Não iniciar spec nova sem o pedido dele (a próxima da fila é a 018).

Depois (quando o usuário liberar):
1. Escrever (skill `spec`) e executar 018 → 017 → 008 → 009 → 010 → 011 → 014.
2. Só com o bloco 1 100% (portão): 004 (caminho A) e o resto do bloco 2. Na 004, remedir e atualizar o documento de hardware.

## 10. Observações importantes para evitar decisões equivocadas ou retrabalho

- **Recurso novo = rota Zuul nova** no ROUTER (mesmo em serviço existente), sem colidir com recurso de outro serviço;
  se o Access-Code tiver `allowedRoutes`, atualizar o seed. Paths sempre `P/<recurso>`; nunca voltar ao prefixo por serviço.
- **Idioma:** todo arquivo novo ou editado do projeto em inglês (inclusive `.properties`, descrições, SQL e nomes de
  schema); documentação em pt-br; textos do cliente final em recursos por locale, nunca fixos em Java (seção 3). Não
  renomear colunas do ViaCEP nem mudar contrato HTTP como parte de "tradução".
- **Não** recomendar a 004 ou outra spec técnica como próxima enquanto houver spec de negócio na fila.
- **Não** subir versão de stack/biblioteca nem incluir ferramenta antes do portão.
- **Não** propor trocar Zuul/Eureka/OAuth2 dentro da 004.
- **Não** "corrigir" as exceções listadas na decisão D2 da 020 nem as ocorrências históricas de ARCH DEMO.
- **Não** criar endpoint, evento ou payload que leve dado pessoal ao parceiro fora da 016; CPF mascarado nas respostas
  e nunca completo em log.
- **Não** editar diagramas: anotar em `ATUALIZACOES-PENDENTES.md`.
- `docker compose ... down -v` só com autorização explícita (as dadas na 016 e na 020 valeram só para aquelas verificações).
- Preservar CRLF (propriedades de authorizator, postal-code, router, rules; POMs; parte dos `.java` legados).
- Status check: o ROUTER chama `{path}/cinegate-status`; nunca usar `getRequestURL()`/`Host` (B1).
- INVOICE responde `409 7002` para nota repetida; a idempotência fica no `InvoiceClient` do ORDER.
- Ao mudar consumo de recursos, remedir `requisitos-de-hardware.md`; ao mudar bancos/usuários/pools/jobs, atualizar
  `arquitetura-de-dados.md`.
- Commit/push só com pedido explícito do usuário (padrão `tipo: [estado] [contexto] descrição`).
