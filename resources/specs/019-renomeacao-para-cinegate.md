# 019 — Renomeação da plataforma para CineGate

- **Status:** concluida (2026-12-04)
- **Data:** 2026-12-04
- **Origem:** melhoria técnica / marca (pedido do usuário em 2026-12-04)
- **Serviços afetados:** todos (13 serviços), infraestrutura local (docker, scripts), collections, documentação
- **Depende de:** nenhuma. Executar **antes** da spec 016 (primeira do bloco de negócio): quanto mais código novo,
  maior a troca. Não fere o portão do ROADMAP (não é upgrade de stack nem ferramenta nova).

## Contexto

A plataforma se chama ARCH DEMO (`arch-demo`, `arch_demo`, `archdemo`), um nome de projeto técnico. O usuário escolheu
**CineGate** por apelo comercial, depois de comparar CineLink, CineArch, Sessio e outros. Pesquisa de 2026-12-04:
sem produto de software atual com esse nome; existe uma rede de cinemas antiga em Londres (Cinegate) e o app
GATEsync (validação de entrada do CINEsync). Antes de usar a marca fora do repositório, o usuário deve consultar o
INPI e o Registro.br (`cinegate.com.br`).

O nome atual aparece em **~2.400 pontos de 664 arquivos** (medido em 2026-12-04, fora `trash/`, `target/`,
`diagrams/old/`):

| Variante | Ocorrências | Arquivos | Onde |
|---|---|---|---|
| `archdemo` | 1557 | 517 | pacotes Java `com.huntercodexs.archdemo.*` (74 pastas, incluindo `config/archdemo`), `groupId` dos POMs |
| `arch-demo` | 643 | 197 | prefixo das APIs `/huntercodexs/arch-demo/...`, rotas Zuul, clients, testes, Bruno, docs; usuário do Eureka; nomes do compose |
| `arch-demo-status` | 84 | 36 | endpoint do status check (ROUTER + 11 serviços) |
| `arch_demo` | 188 | 52 | 12 bancos `arch_demo_*`; clients OAuth2 `arch_demo_client_1/2`, `arch_demo_internal`, `arch_demo_customer_app`, `arch_demo_partner_cine_demo` |
| `ARCH_DEMO` | 14 | 14 | variável `ARCH_DEMO_LOG_DIR` |
| `ARCH DEMO` / `ARCH-DEMO` | 26 | 20 | nome em README, AGENTS, specs, títulos |

Pontos sensíveis:
- **Credenciais Basic em base64** (`Access-Code` → `clientId:secret`) no seed do ROUTER, em testes do ROUTER e do
  `InternalTokenProvider` (ORDER, PAYMENT, PARTNER-INTEGRATION), no README e no README do AUTHORIZATOR: trocar o
  `clientId` exige **regerar o base64**, não só substituir texto.
- **Bancos e volume do docker:** o nome do banco muda e o projeto do compose (`name: arch-demo`) também, o que gera
  volume novo. Exige recriar os bancos (`down -v`), **com autorização do usuário na hora**.
- **Pasta do repositório e repositório GitHub** (`arch-demo`): ver D1.

## Mapeamento

| Hoje | Novo |
|---|---|
| ARCH DEMO / ARCH-DEMO (nome) | **CineGate** |
| `com.huntercodexs.archdemo.<svc>` | `com.huntercodexs.cinegate.<svc>` |
| pacote `...<svc>.config.archdemo` (AliveController/Service) | `...<svc>.config.cinegate` |
| POM raiz `artifactId arch-demo`, `name ARCH DEMO`; `groupId com.huntercodexs.archdemo.*` | `cinegate`, `CineGate`; `com.huntercodexs.cinegate.*` |
| `/huntercodexs/arch-demo/<service>/api` | `/huntercodexs/cinegate/<service>/api` |
| `.../arch-demo-status` | `.../cinegate-status` |
| bancos `arch_demo_<svc>` | `cinegate_<svc>` |
| clients OAuth2 `arch_demo_*` | `cinegate_*` (secrets de demonstração mantidos) |
| `EUREKA_USERNAME` padrão `arch-demo` | `cinegate` |
| `ARCH_DEMO_LOG_DIR` | `CINEGATE_LOG_DIR` |
| compose `name: arch-demo`, `arch-demo-mysql`, `arch-demo-mailpit`, `00-arch-demo.sh` | `cinegate`, `cinegate-mysql`, `cinegate-mailpit`, `00-cinegate.sh` |
| collection `bruno/arch-demo`, `postman/arch-demo.postman_collection.json` | `bruno/cinegate`, `postman/cinegate.postman_collection.json` |

Ficam como estão: `huntercodexs` (namespace do dono), nomes dos serviços (`SERVICE-*`), Access-Codes
(`SYS-INTERNAL`, `APP-WEB`, `PTN-CINE-DEMO`, ...), códigos de erro, portas, secrets de demonstração, versão
`1.0.0-SNAPSHOT`, `LICENSE`, `trash/`, `resources/diagrams/` (o usuário edita; ver R9).

Regra de nomenclatura (evitar a ambiguidade "gate" × gateway): o CINEGATE-ROUTER continua sendo "o ROUTER" / "API
Gateway da plataforma"; nenhum componente se chama "gate"; o futuro gateway de parceiros terá nome próprio (ex.:
`cinegate-partner-edge`).

## Escopo

- Dentro: tudo o que está no mapeamento, nos 13 serviços, scripts, docker, collections, skills e documentação viva.
- Fora:
  - conteúdo dos diagramas e das imagens (`resources/diagrams/`, `resources/midias/*.png`): só anotação (R9);
  - registros históricos (ver D2);
  - renomear a pasta local e o repositório GitHub (ação do usuário, D1);
  - registro de marca/domínio.

## Requisitos

- [x] R1 — **Linha de base:** antes de mudar, `./mvnw clean package` (577 testes) e a collection Bruno completa com
  os bancos recriados, sem falhas. Resultado registrado.
- [x] R2 — **Código Java:** pastas `com/huntercodexs/archdemo` → `com/huntercodexs/cinegate` (main e test, via
  `git mv` para preservar o histórico), `package`/`import`, `config.archdemo` → `config.cinegate`, `groupId` e POM
  raiz. Nenhum comportamento muda.
- [x] R3 — **Contratos HTTP:** `api.prefix` dos serviços, rotas Zuul, `authorizator.uri.*`, endpoints OAuth2,
  constantes de path nos clients (`RouterClient`, `*Client`), `allowedRoutes`/`anonymousRoutes` no seed do ROUTER,
  testes e Swagger.
- [x] R4 — **Status check:** `arch-demo-status` → `cinegate-status` no filtro do ROUTER, nos `AliveController`, no
  lookahead do `PartnerController` e nos testes (inclusive `StatusCheckFlowTest`).
- [x] R5 — **Dados e credenciais:** bancos `cinegate_*` (init, datasources, `createDatabaseIfNotExist`), clients
  OAuth2 `cinegate_*` nos seeds do AUTHORIZATOR e do ROUTER, **base64 regerado** em todo lugar que o contém,
  `EUREKA_USERNAME`, `CINEGATE_LOG_DIR`, `env.sh`.
- [x] R6 — **Infra local:** compose (`name`, containers), `00-cinegate.sh`, scripts (`status.sh` etc.), skill
  `run-local`, `.github/workflows/ci.yml` se citar o nome.
- [x] R7 — **Collections:** pasta Bruno renomeada, `environments/local.bru` (clients, paths), scripts das requisições;
  Postman regenerada (`generate-collections.py`, nome de arquivo novo).
- [x] R8 — **Documentação viva:** README, AGENTS.md, CLAUDE.md, skills, `resources/specs` (README, ROADMAP,
  ESTADO-ATUAL, BACKLOG, baseline 000 nas partes descritivas, specs em rascunho 016/019), `resources/planning`
  (hardware, arquitetura de dados), com a regra de nomenclatura acima no AGENTS.md.
- [x] R9 — **Diagramas e imagens:** não editar; anotar em `resources/diagrams/ATUALIZACOES-PENDENTES.md` (nome no
  diagrama, prefixos, bancos) e listar as imagens de `resources/midias` que mostram o nome antigo.
- [x] R10 — **Varredura final:** `grep -rIi "arch.\?demo"` (fora de `.git`, `target`, `trash`, `diagrams/old`) só
  encontra itens da lista permitida (D2, imagens, nota histórica de renomeação).

## Plano

Cada passo compila e passa nos testes sozinho (o prefixo e os bancos mudam juntos com seus testes).

1. R1 — linha de base (build + Bruno completa; o `down -v` pede autorização).
2. R2 — pacotes e POMs; `./mvnw clean package`.
3. R3 + R4 — prefixos, rotas e status check; `./mvnw clean package`.
4. R5 + R6 — bancos, clients OAuth2, base64, Eureka, logs, compose e scripts; `./mvnw clean package`.
5. R7 — collections.
6. Verificação ponta a ponta: com autorização, `docker compose down -v` (volume antigo `arch-demo_mysql-data`) e
   `up -d` com o projeto novo; `build-all.sh`, `start-all.sh`, `status.sh` (13 processos, instâncias UP no Eureka);
   collection Bruno completa sem falhas.
7. R8 + R9 + R10 — documentação, anotações, varredura, registro na spec; `CONTEXT.md`.

Substituições mecânicas por script com lista explícita de arquivos, **preservando CRLF** (conferir com
`grep -c $'\r'` antes/depois e `git diff --stat`: uma troca de poucas linhas não pode aparecer como o arquivo
inteiro).

## Critérios de aceite

- [x] `./mvnw clean package` verde com o **mesmo número de testes** da linha de base (577) e nenhum teste removido.
- [x] Plataforma sobe com os nomes novos: 13 processos, instâncias UP no Eureka, ROUTER respondendo.
- [x] Collection Bruno completa (renomeada) sem falhas, com o **mesmo número de requisições e asserts** da linha de
  base.
- [x] Varredura (R10) sem ocorrências fora da lista permitida.
- [x] Nenhum arquivo CRLF convertido para LF.
- [x] Postman regenerada; README, AGENTS e skills com o nome novo.

## Riscos e decisões

| Data | Decisão / risco | Motivo |
|---|---|---|
| 2026-12-04 | **Decidido (usuário):** nome **CineGate**, renomeação completa (marca + identificadores técnicos) | apelo comercial; CineLink tem produto ativo no mesmo setor; CineArch fraco como marca |
| 2026-12-04 | Executar antes da 016 | cada spec de negócio adiciona código com o nome antigo |
| 2026-12-04 | Execução: o termo `terms-1.0.md` mantém "ARCH DEMO" | é o texto que as contas existentes aceitaram (versão imutável); o nome novo entra no termo 1.1 (spec 016) |
| 2026-12-04 | Execução: na "documentação original" do README foram trocados os identificadores técnicos (paths, pacotes, bancos, clients, status), e mantida a narrativa com o nome antigo ("ambiente ARCH-DEMO, ARCH-PRO ou CODEXS-ARCH") | ali há instruções de uso que ficariam erradas; o nome na narrativa é registro histórico (D2) |
| 2026-12-04 | Execução: `resources/midias/arch-demo-databases.png` renomeado para `cinegate-databases.png` (conteúdo intacto, anotado em N5); diretórios movidos com `git mv` (renomeações ficam *staged*) | preserva o histórico dos arquivos |
| 2026-12-04 | Risco: base64 das credenciais Basic esquecido → 401 no ROUTER | varredura por `YXJjaF9kZW1v` (base64 de `arch_demo`) além do texto; Bruno completa pega o resto |
| 2026-12-04 | Risco: volume antigo do docker fica órfão (`arch-demo_mysql-data`) | removê-lo no `down -v`, com autorização |
| 2026-12-04 | Risco: a memória do Claude Code é indexada pelo caminho da pasta; renomear a pasta (D1) "perde" a memória e o contexto salvos | antes de renomear a pasta, copiar `~/.claude/projects/<caminho-antigo>/memory` para o caminho novo; o `CONTEXT.md` do repositório não é afetado |
| 2026-12-04 | **D1 (sem resposta na aprovação):** pasta local e repositório GitHub continuam `arch-demo`; renomear é ação do usuário, quando quiser (copiar a memória do Claude Code antes) | a spec não depende disso |
| 2026-12-04 | **D1 (usuário, depois da conclusão):** a pasta e o repositório **não serão renomeados**; no futuro o CineGate vira um projeto e um repositório novos | encerra a pendência D1 |
| 2026-12-04 | **D2 decidida (usuário): manter** os registros históricos com "ARCH DEMO", com a nota de nome anterior. Antes: **D2:** registros históricos (linhas datadas de "Registro de execução" e "Riscos e decisões" das specs concluídas, histórico do `CONTEXT.md`, a parte "documentação original" do README) mantêm "ARCH DEMO"? Proposta: **manter** como estão, com uma nota única "ARCH DEMO = nome anterior da CineGate (até 2026-12-04)" | reescrever histórico falsifica o registro do que foi feito com o nome da época |

## Registro de execução

| Data | O que foi feito | Verificação |
|---|---|---|
| 2026-12-04 | **Linha de base (R1):** bancos recriados; `./mvnw clean package` 577 testes; Bruno completa 108 requisições / 189 asserts / 0 falhas | `base-build.log`, `base-bruno.log` |
| 2026-12-04 | **R2:** 26 pastas `com/huntercodexs/archdemo` + 11 `config/archdemo` movidas com `git mv`; 1557 trocas em 516 arquivos; POM raiz `cinegate`/`CineGate` | `./mvnw clean package`: 577 testes |
| 2026-12-04 | **R3–R5 (código):** 142 prefixos, 63 status check, 76 `arch_demo`, 39 `arch-demo` (Eureka, testes, e-mail `no-reply@cinegate.local`), 13 `CINEGATE_LOG_DIR`, **15 credenciais base64 regeradas**; 100 arquivos | `./mvnw clean package`: 577 testes; CRLF conferido contra o caminho original (nenhuma conversão) |
| 2026-12-04 | **R6–R7:** compose `cinegate` (containers `cinegate-mysql`/`cinegate-mailpit`), `00-cinegate.sh`, scripts, skills; pasta Bruno `cinegate` (109 arquivos); Postman regenerada `cinegate.postman_collection.json` (15 pastas, 108 requisições) | — |
| 2026-12-04 | **Verificação ponta a ponta:** projeto docker antigo removido (volume `arch-demo_mysql-data`, autorizado); 12 bancos `cinegate_*` criados com seeds; Access-Codes apontando para os clients `cinegate_*`; `start-all.sh` OK, serviços UP no Eureka; Bruno completa **108 / 189 / 0**, igual à linha de base | `new-bruno.log` |
| 2026-12-04 | **R8–R10:** AGENTS (regra de nome), README (nota de nome anterior), baseline 000, ROADMAP, ESTADO-ATUAL, planejamento, 016, template; N3–N5 em `ATUALIZACOES-PENDENTES.md`; varredura final só com itens permitidos (specs concluídas, CONTEXT, narrativa original do README, termo 1.0, esta spec). **Spec concluída** | `grep -rIi "arch.?demo"` |
| 2026-12-04 | Aprovada pelo usuário; autorizados os dois resets dos bancos (linha de base e final) e a remoção do volume antigo | — |
| 2026-12-04 | Rascunho da spec com o inventário (~2.400 ocorrências em 664 arquivos) | — |
