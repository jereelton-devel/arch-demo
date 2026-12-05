# CONTEXT — checkpoint do trabalho (2026-12-04, specs 016 e 020 concluídas)

Documento para retomar o trabalho em outra sessão sem o histórico da conversa. Regras gerais do repositório:
`AGENTS.md` (canônico) e `CLAUDE.md`. Estado do projeto: `resources/specs/ESTADO-ATUAL.md`, `ROADMAP.md`,
`BACKLOG.md`. Versões anteriores deste arquivo (checkpoints de 2026-12-03 e 2026-12-04, então em
`resources/chckpoints/`) estão no histórico do git (antes do commit `66d384a`).

- **Branch:** `refactor/cinegate` (principal: `main`), sincronizada com `origin/refactor/cinegate`. Commits do usuário:
  `8e41012 wip: define nome de projeto (cinegate)` (spec 019 inteira, 694 arquivos) e `66d384a wip: remove pastas e
  adiciona comandos para IA` (pasta `resources/chckpoints` → `resources/checkpoints`, com os comandos `now.md`/`today.md`
  e os modelos `checkpoint-template-agora.md`/`-hoje.md`).
- **Working tree com a spec 016 inteira não commitada** (o usuário commita). Antes da 016, a working tree estava limpa. O usuário removeu as pastas `trash/`
  locais (ignoradas pelo git; tinham o nome antigo e apareciam na busca da IDE).
- **Plataforma:** parada (bancos recriados com `down -v` no passo 7 da 016, autorizado). Docker (projeto `cinegate`): `cinegate-mysql` (:3708) e `cinegate-mailpit` (:1025/:8025) no ar.

---

## 1. Objetivo do projeto ou atividade

- **Projeto:** **CineGate** (identificador `cinegate`; até 2026-12-04 chamava-se ARCH DEMO). Plataforma demonstrativa de
  microsserviços Java/Spring para venda de ingressos de cinema como serviço. Parceiros (operadores de cinema) integram
  o sistema deles; o cliente final compra pela plataforma. Requisitos: `resources/planning/planning-0001.md`
  (RF001–RF020, IMPL001–IMPL043).
- **Forma de trabalho:** spec-driven. Spec em `resources/specs/` aprovada antes de implementar; execução em passos,
  com validação do usuário.
- **Atividade atual:** nenhuma em execução. A spec **020** (serviços `cinegate-<nome>` e prefixo único
  `/huntercodexs/api/v1/cinegate/<recurso>`, ROUTER por recurso) foi concluída em 2026-12-04, a pedido do usuário, depois
  da **016**. **Parada obrigatória:** o
  usuário retoma as análises antes de qualquer recurso novo (não iniciar a 018 sem ele).

## 2. Contexto técnico e arquitetural

- **Stack (congelada; ver "Portão" na seção 4):** Java 1.8 (`~/.jdk/jdk1.8.0_212`), Spring Boot 2.0.1.RELEASE, Spring
  Cloud Finchley.RC1 (ROUTER: Finchley.M9), Eureka, Zuul, Ribbon, Hystrix, Sleuth, Spring Security OAuth2 legado
  (`JdbcTokenStore`), JPA/Hibernate + MySQL 8 (driver 5.1.46), Lombok, springdoc 1.6.4, JUnit 4 + Mockito. Build: `./mvnw`.
- **Módulos:** 13 projetos Maven independentes em `platform/`. O `pom.xml` da raiz é **agregador, não parent**
  (`packaging pom` + `<modules>`; groupId/artifactId `cinegate`, nome `CineGate`, versão `1.0.0-SNAPSHOT` só de
  identificação). Cada serviço herda de `spring-boot-starter-parent` e compila sozinho
  (`./mvnw -f platform/service-x/pom.xml package`). Versão de todos os serviços: `1.0.0-SNAPSHOT`.
- **Serviços:** DISCOVERY :33000, ROUTER :33001, AUTHORIZATOR, RULES, POSTAL-CODE, USERS, USER-ADDRESSES, MAILER,
  PARTNER-INTEGRATION, ORDER, PAYMENT, INVOICE (portas aleatórias), PARTNER-SIMULATOR :33010 (sistema externo do
  parceiro, fora do Eureka/ROUTER, `X-Api-Key`).
- **Comunicação:** cliente → ROUTER → serviço; entre serviços também via ROUTER (`RouterClient`, repassando
  `Authorization: Bearer` e `Access-Code`). Sem mensageria.
- **Identificadores (após a spec 019):**
  - pacote base `com.huntercodexs.cinegate.<servico>`; pacote de status `config.cinegate` (`AliveController`/`AliveService`);
  - prefixo `${api.prefix}` = `/huntercodexs/api/v1/cinegate` + recurso (spec 020; antes `/huntercodexs/cinegate/service-<nome>/api`); status check `.../cinegate-status` (basic
    auth = `eureka.security.login`; usuário padrão do Eureka `cinegate`);
  - bancos `cinegate_*` (12; o DISCOVERY não tem banco), criados em `resources/support/docker/mysql/init/00-cinegate.sh`;
  - clients OAuth2: `cinegate_internal` + `SYS-INTERNAL`, `cinegate_customer_app` + `APP-WEB`,
    `cinegate_partner_cine_demo` + `PTN-CINE-DEMO` (credenciais base64 regeneradas na 019);
  - `CINEGATE_LOG_DIR`; e-mail remetente `no-reply@cinegate.local`;
  - collections: `resources/support/bruno/cinegate` e `resources/support/postman/cinegate.postman_collection.json`.
- **Bancos hoje:** 12 bancos lógicos em **um** MySQL, usuário `root` em todos, Hikari `maximum-pool-size=3`, sem consulta
  cruzada nem FK entre serviços. Conexão: `docker exec -it cinegate-mysql mysql -uroot -proot123`.
- **Jobs `@Scheduled` (idempotentes, sem bloqueio entre réplicas):** `OrderReconciliationJob` (ORDER),
  `PixExpirationJob` e `SimulatedPixSettler` (PAYMENT), `PartnerEventForwardJob` (PARTNER-INTEGRATION),
  `ReservationExpirationJob` (PARTNER-SIMULATOR).
- **Filtro do ROUTER, faixas de erro, contas e padrões de código:** ver AGENTS.md (seções "Visão geral" e "Convenções").

## 3. Requisitos funcionais e não funcionais

- **Specs concluídas:** 000 baseline, 001 reestruturação, 002 testes de fluxo, 003 compra em tempo real e integração
  bidirecional, 015 contas do cliente final, 019 renomeação para CineGate.
- **Spec 016 (concluída):** `resources/specs/016-dados-do-comprador-e-lgpd.md`. CPF na nota por escolha do cliente
  (`documentOnInvoice` no confirm; `5022`), identidade pela rota interna do USERS (`2011`), CPF cifrado no INVOICE
  (AES-256-GCM, `INVOICE_DATA_KEY`) e mascarado nas respostas e no e-mail de ingressos, notas do parceiro
  (`/partners/me/invoices`: lista mascarada, detalhe completo; `8012`/`8013`), `personal_data_access_log` no USERS e no
  INVOICE, termo 1.1 com aviso e aceite (`POST /accounts/me/terms`), usuário MySQL por serviço
  (`01-cinegate-users.sh`, `DB_USERNAME`/`DB_PASSWORD` por serviço, `DB_ROOT_PASSWORD` no compose). Decisões D1–D4 do
  usuário: verificação do titular → BACKLOG; cifra do CPF do USERS → spec 013; termo só com aviso; usuário MySQL nesta spec.

## 4. Decisões técnicas tomadas e suas justificativas

| Decisão (2026-12-04, do usuário) | Justificativa / registro |
|---|---|
| **Spec 004 = caminho A:** Java 11 + Boot 2.3.x + Spring Cloud Hoxton, **mantendo Eureka, Zuul e OAuth2 legado**, sem mudar comportamento | Preserva o funcionamento atual. **Descartado dentro da 004:** caminho B (Boot 3 + Spring Cloud Gateway), no BACKLOG; troca do OAuth2 → spec 006. Registrado em ROADMAP, AGENTS, BACKLOG, ESTADO-ATUAL; memória `spec-004-path-a` |
| **Negócio antes da técnica** + **portão:** nenhuma versão de stack/biblioteca sobe e nenhuma ferramenta nova entra até o bloco 1 do ROADMAP estar 100% (specs concluídas, build verde, Bruno completa sem falhas, bancos recriados) | Plataforma funcional como produto antes de modernizar. Dependência nova em spec de negócio deve ser compatível com Java 8 / Boot 2.0.1. Registrado em ROADMAP e AGENTS ("Limites"); memória `business-before-tech` |
| **Ordem das specs:** bloco 1 = 019 → 016 → 018 → 017 → 008 → 009 → 010 → 011 → 014; bloco 2 = 004 → 006 → 013 → 005 → 007 → 012 | Critério acima. **Descartada:** a recomendação anterior de fazer 004 logo após a 002 |
| **Cliente é da plataforma**, não do parceiro; nenhum dado pessoal vai ao parceiro fora da spec 016; CPF nunca completo em log | Modelo de "venda como serviço". AGENTS "Dados do cliente e LGPD" |
| **Nome CineGate** (escolhido pelo apelo comercial, após avaliar CineLink e CineArch) | Spec 019. Regra no AGENTS: nada se chama "gate"; o CINEGATE-ROUTER é "o ROUTER"; futuro gateway de parceiros com nome próprio (ex.: `cinegate-partner-edge`) |
| Spec 019 D2: registros históricos mantêm "ARCH DEMO" | Specs concluídas (002, 003, 015), histórico de checkpoints, narrativa original do README, `terms-1.0.md` (texto aceito pelas contas; o nome novo entra no termo 1.1 da 016) |
| Versão `22.01.1-SNAPSHOT` → `1.0.0-SNAPSHOT` | Pedido do usuário |
| POM da raiz continua agregador; não virar parent/BOM sem spec | AGENTS "Build Maven" (BOM pode ser avaliado na 004) |
| Arquitetura de dados futura: Kubernetes para os serviços; bancos gerenciados fora do cluster em 4 grupos (Acesso, Clientes, Vendas, Apoio) com primário + réplica; usuário MySQL por serviço; bloqueio distribuído dos jobs (ShedLock 4.x ou bloqueio próprio por tabela; decidir na 018) | `resources/planning/arquitetura-de-dados.md`. **Planejado, não implementado.** Local continua com 1 servidor durante o bloco 1 |
| Spec 002: endpoints OAuth2 do AUTHORIZATOR fora dos testes de fluxo | Exigem `JdbcTokenStore`/banco; spec 006 troca o OAuth2 |

## 5. Implementações realizadas

**Implementado e commitado (até `65dfd3d`, antes da 019):** specs 000, 001, 002, 003, 015; documento de hardware; arquitetura de
dados; versão 1.0.0; spec 016 (rascunho); ordem do ROADMAP; decisões acima registradas.

- Spec 002 (concluída): fluxo em todos os serviços; `StatusCheckFlowTest` no ORDER, PAYMENT e PARTNER-INTEGRATION;
  `InvoiceFlowTest` (9); bugs B1–B8 corrigidos; AGENTS "Testes (política)" ampliado.
- `resources/planning/requisitos-de-hardware.md`: medição de 2026-12-04 (13 JVMs 4,8 GB, pico 5,0; MySQL 0,45 GB;
  ~5,4 GB total; heap usado ≤ 87 MB de 256; subida 183 s; build 76 s, ~1,6 GB); perfis local 8 / **16** / 24–32 GB;
  previsão Compose e Kubernetes (pod 448Mi/640Mi, CPU 100m/1000m).

**Implementado e commitado em `8e41012`: spec 019 (concluída)**
- Pacotes, prefixos, status, bancos, clients, Eureka, variável de log, mailer, POM raiz, compose, script de init,
  Bruno, Postman, skills, AGENTS, CLAUDE, README (nota do nome anterior), baseline 000, ROADMAP, ESTADO-ATUAL, specs
  README, `_template`, 016, docs de planejamento.
- `resources/midias/arch-demo-databases.png` → `cinegate-databases.png` (conteúdo da imagem ainda mostra o nome antigo).
- Verificação: `./mvnw clean package` **577 testes, 0 falhas** (igual antes/depois); Bruno completa com bancos recriados
  **108 requisições / 189 asserts / 0 falhas** (igual à linha de base); volume docker antigo removido (autorizado).
- Conferência final (pedido do usuário, fim da sessão): no disco, **0** ocorrências de `arch demo|arch-demo|archdemo`
  fora de `.md`; 110 em `.md`, todas intencionais (CONTEXT/histórico, `ATUALIZACOES-PENDENTES.md`, specs 002/003/015,
  README nota/narrativa, spec 019, linha 019 do ROADMAP, AGENTS regra de nome, `terms-1.0.md`). Minhas buscas excluíam
  `trash/` (regra do AGENTS); a IDE achava o nome antigo nessas pastas locais, já removidas pelo usuário.

**Implementado, não commitado: spec 016 (concluída)** — ver registro de execução na spec. Verificação: `./mvnw clean
package` **631 testes, 0 falhas**; Bruno completa (pastas 01–17, bancos recriados) **135 requisições / 247 asserts / 0
falhas**; nenhum CPF válido nos logs; CPF cifrado no banco; registros de acesso sem CPF.

**Planejado (não iniciado):** 018, 017, 008, 009, 010, 011, 014; depois 004, 006, 013, 005, 007, 012.

## 6. Arquivos e componentes envolvidos

- Specs: `resources/specs/019-renomeacao-para-cinegate.md` (concluída),
  `016-dados-do-comprador-e-lgpd.md` (concluída), `ROADMAP.md`, `ESTADO-ATUAL.md`, `BACKLOG.md`, `README.md`.
- Planejamento: `resources/planning/requisitos-de-hardware.md`, `resources/planning/arquitetura-de-dados.md`.
- Docs: `AGENTS.md`, `CLAUDE.md`, `README.md`, `.claude/skills/{spec,run-local,new-service}/SKILL.md`,
  `resources/diagrams/ATUALIZACOES-PENDENTES.md` (N3–N5: nome nos diagramas).
- Infra: `resources/support/docker/docker-compose.yml` (`name: cinegate`), `resources/support/docker/mysql/init/00-cinegate.sh`,
  `resources/support/scripts/env.sh`.
- Collections: `resources/support/bruno/cinegate/`, `resources/support/postman/cinegate.postman_collection.json` (o arquivo antigo
  `arch-demo.postman_collection.json` foi removido).
- Termo de uso: `platform/cinegate-users/src/main/resources/terms/terms-1.0.md` (mantido).
- Memória do Claude Code: `~/.claude/projects/-home-jereelton-Documents-Devel-Java-demo-projects-git-jereelton-devel-arch-demo/memory/`
  (`spec-004-path-a.md`, `business-before-tech.md`, `diagram-updates-noted-not-edited.md`, `MEMORY.md`).
- Checkpoints: `resources/checkpoints/` (`CONTEXT.md`; `now.md` e `today.md` mandam executar
  `checkpoint-template-agora.md` / `checkpoint-template-hoje.md`).

## 7. Problemas encontrados e respectivas soluções

- Teste de mutação da 002 (remover o lookahead do `PartnerController`) bloqueado pelo classificador de permissões: não
  feito, registrado na spec 002.
- Bug na edição do ROADMAP (texto foi para a coluna IMPL): corrigido.
- Substituição em massa transformou "ARCH DEMO por CineGate" em "CineGate por CineGate" na linha 019: corrigido para
  "ARCH DEMO (nome anterior) por CineGate".
- Falsos positivos de CRLF após `git mv` (caminho do HEAD mudou): reconferido com detecção de renomeação; nenhum CRLF perdido.
- `git add -N .` marcou a spec 019 como intent-to-add: desfeito com `git reset -- resources/specs/019-renomeacao-para-cinegate.md`.
- Sem `node`/`bru` CLI na máquina: na 016 a Bruno rodou com um executor JS próprio (`run.mjs`, scratchpad da sessão,
  fora do repositório; pode ter sido apagado) na imagem docker `node:20-alpine` já baixada (`docker run --rm --network
  host -v <collection>:/c:ro -v <dir-do-run.mjs>:/r:ro node:20-alpine node /r/run.mjs /c`). Executor no CI continua no BACKLOG.
- Pasta Bruno 14 cancela uma sessão do simulador: repetir a collection completa exige `down -v`.

## 8. Pendências e atividades não concluídas

1. Este `CONTEXT.md` atualizado no fim da sessão está **não commitado** (o usuário commita).
2. **Spec 019 D1:** o usuário decidiu **não** renomear a pasta nem o repositório (virará um projeto/repositório novo no futuro).
3. Variáveis exportadas no shell do usuário com nomes antigos (`ARCH_DEMO_LOG_DIR`, `EUREKA_USERNAME=arch...`) devem
   ser atualizadas por ele.
4. Volume MySQL antigo de outra máquina: rodar `01-cinegate-users.sh` (idempotente) ou recriar com `down -v`.
5. Diagramas: itens pendentes em `ATUALIZACOES-PENDENTES.md` (inclui N3–N5 do nome) — o usuário redesenha.
6. Questão aberta do ROADMAP antes da 008: dono de catálogo, salas e sessões (plataforma × parceiro).

## 9. Próximos passos

**Primeira atividade ao retomar:** aguardar a análise do usuário sobre a 016 (parada obrigatória). Não iniciar a 018
nem outra spec sem o pedido dele.

Depois (quando o usuário liberar):
1. Escrever (skill `spec`) e executar 018 → 017 → 008 → 009 → 010 → 011 → 014.
2. Só com o bloco 1 100% (portão): 004 (caminho A) e o resto do bloco 2. Na 004, remedir e atualizar o documento de hardware.

## 10. Observações importantes para evitar decisões equivocadas ou retrabalho

- **Não** recomendar a 004 ou outra spec técnica como próxima enquanto houver spec de negócio na fila.
- **Não** subir versão de stack/biblioteca nem incluir ferramenta (observabilidade, containers, gerador de contratos) antes do portão.
- **Não** propor trocar Zuul/Eureka/OAuth2 dentro da 004.
- **Não** "corrigir" as ocorrências de ARCH DEMO que ficaram de propósito (seção 5) sem pedido do usuário.
- **Não** criar endpoint, evento ou payload que leve dado pessoal ao parceiro fora da 016; CPF mascarado nas respostas e nunca completo em log.
- **Não** dar nome "gate" a componentes.
- `docker compose ... down -v` só com autorização explícita (as dadas na 019 e no passo 7 da 016 valeram só para aqueles resets).
- Status check: ROUTER chama `{path}/cinegate-status`; nunca usar `getRequestURL()`/`Host` para montar a URL (B1).
- INVOICE continua respondendo `409 7002` para nota repetida; a idempotência fica no `InvoiceClient` do ORDER.
- Ao mudar consumo de recursos (serviço novo, `JAVA_OPTS`, versão de Java/Spring, infra nova), remedir e atualizar
  `requisitos-de-hardware.md`; ao mudar bancos/usuários/pools/jobs, atualizar `arquitetura-de-dados.md`.
- O usuário commita por conta própria; nunca commitar/pushar sem pedido explícito.
