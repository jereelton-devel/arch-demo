# CONTEXT — checkpoint do trabalho (2026-12-04, fim da sessão)

Documento para retomar o trabalho em outra sessão sem o histórico da conversa. Regras gerais do repositório:
`AGENTS.md` (canônico) e `CLAUDE.md`. Estado do projeto: `resources/specs/ESTADO-ATUAL.md`, `ROADMAP.md`,
`BACKLOG.md`. A versão anterior deste arquivo (checkpoints de 2026-12-03 e 2026-12-04) está no git (último commit).

- **Branch:** `refactor/cinegate` (principal: `main`). Último commit: `65dfd3d wip: regras de negocio e definicoes
  para banco de dados`, feito pelo usuário.
- **Não commitado:** toda a spec 019 (renomeação para CineGate). `git status`: 603 RM, 58 M, 22 R, 2 D, 3 ??. As
  renomeações de pastas/arquivos foram feitas com `git mv` e estão *staged*.
- **Plataforma:** parada. Docker (projeto `cinegate`): `cinegate-mysql` (:3708) e `cinegate-mailpit` (:1025/:8025) no ar.

---

## 1. Objetivo do projeto ou atividade

- **Projeto:** **CineGate** (identificador `cinegate`; até 2026-12-04 chamava-se ARCH DEMO). Plataforma demonstrativa de
  microsserviços Java/Spring para venda de ingressos de cinema como serviço. Parceiros (operadores de cinema) integram
  o sistema deles; o cliente final compra pela plataforma. Requisitos: `resources/planning/planning-0001.md`
  (RF001–RF020, IMPL001–IMPL043).
- **Forma de trabalho:** spec-driven. Spec em `resources/specs/` aprovada antes de implementar; execução em passos,
  com validação do usuário.
- **Atividade atual:** nenhuma em execução. A spec 019 foi concluída nesta sessão. A próxima é a **016** (rascunho,
  aguardando as decisões D1–D4 e a aprovação do usuário).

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
  - prefixo `${api.prefix}` = `/huntercodexs/cinegate/<service-name>/api`; status check `.../cinegate-status` (basic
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
- **Spec 016 (rascunho, não implementada):** `resources/specs/016-dados-do-comprador-e-lgpd.md`, R1–R12. Princípio
  "verificar em vez de compartilhar":
  - CPF na nota só por escolha do cliente (`POST /orders/{id}/confirm` com `documentOnInvoice` opcional);
  - USERS: rota interna `GET /internal/users/{id}/invoice-identity`;
  - INVOICE: `buyerDocument` cifrado com AES-256-GCM, CPF mascarado nas respostas (`***.982.247-**`);
  - parceiro lê só as próprias notas: `GET /partners/me/invoices?orderId=` e `GET /partners/me/invoices/{id}` no
    PARTNER-INTEGRATION;
  - `personal_data_access_log` para toda resposta com CPF completo;
  - verificação do titular com resposta só sim/não (R8);
  - ingresso com titular mascarado (R9); termo `terms-1.1.md` (`users.terms.version=1.1`) (R10); sem CPF completo em log (R11).
- **Requisitos não funcionais do repositório:**
  - pt-br em respostas e docs; identificadores em inglês;
  - preservar CRLF/LF (`application.properties` e POMs dos serviços são CRLF): `grep -c $'\r'` antes, `git diff --stat` depois;
  - credenciais só de demonstração, via `${VAR:default}`;
  - testes só dentro dos serviços (JUnit 4 + Mockito, sem banco/rede); Bruno = verificação manual ponta a ponta;
  - não commitar/pushar sem pedido; não alterar `LICENSE`; não usar `trash/`, `resources/diagrams/old/`, `tasks.ods`;
  - não editar diagramas: anotar em `resources/diagrams/ATUALIZACOES-PENDENTES.md`;
  - 13 JVMs só com o heap limitado (`JAVA_OPTS` em `resources/support/scripts/env.sh`).

## 4. Decisões técnicas tomadas e suas justificativas

| Decisão (2026-12-04, do usuário) | Justificativa / registro |
|---|---|
| **Spec 004 = caminho A:** Java 11 + Boot 2.3.x + Spring Cloud Hoxton, **mantendo Eureka, Zuul e OAuth2 legado**, sem mudar comportamento | Preserva o funcionamento atual. **Descartado dentro da 004:** caminho B (Boot 3 + Spring Cloud Gateway), no BACKLOG; troca do OAuth2 → spec 006. Registrado em ROADMAP, AGENTS, BACKLOG, ESTADO-ATUAL; memória `spec-004-path-a` |
| **Negócio antes da técnica** + **portão:** nenhuma versão de stack/biblioteca sobe e nenhuma ferramenta nova entra até o bloco 1 do ROADMAP estar 100% (specs concluídas, build verde, Bruno completa sem falhas, bancos recriados) | Plataforma funcional como produto antes de modernizar. Dependência nova em spec de negócio deve ser compatível com Java 8 / Boot 2.0.1. Registrado em ROADMAP e AGENTS ("Limites"); memória `business-before-tech` |
| **Ordem das specs:** bloco 1 = 019 → 016 → 018 → 017 → 008 → 009 → 010 → 011 → 014; bloco 2 = 004 → 006 → 013 → 005 → 007 → 012 | Critério acima. **Descartada:** a recomendação anterior de fazer 004 logo após a 002 |
| **Cliente é da plataforma**, não do parceiro; nenhum dado pessoal vai ao parceiro fora da spec 016; CPF nunca completo em log | Modelo de "venda como serviço". AGENTS "Dados do cliente e LGPD" |
| **Nome CineGate** (escolhido pelo apelo comercial, após avaliar CineLink e CineArch) | Spec 019. Regra no AGENTS: nada se chama "gate"; o SERVICE-ROUTER é "o ROUTER"; futuro gateway de parceiros com nome próprio (ex.: `service-partner-edge`) |
| Spec 019 D2: registros históricos mantêm "ARCH DEMO" | Specs concluídas (002, 003, 015), histórico de checkpoints, narrativa original do README, `terms-1.0.md` (texto aceito pelas contas; o nome novo entra no termo 1.1 da 016) |
| Versão `22.01.1-SNAPSHOT` → `1.0.0-SNAPSHOT` | Pedido do usuário |
| POM da raiz continua agregador; não virar parent/BOM sem spec | AGENTS "Build Maven" (BOM pode ser avaliado na 004) |
| Arquitetura de dados futura: Kubernetes para os serviços; bancos gerenciados fora do cluster em 4 grupos (Acesso, Clientes, Vendas, Apoio) com primário + réplica; usuário MySQL por serviço; bloqueio distribuído dos jobs (ShedLock 4.x ou bloqueio próprio por tabela; decidir na 018) | `resources/planning/arquitetura-de-dados.md`. **Planejado, não implementado.** Local continua com 1 servidor durante o bloco 1 |
| Spec 002: endpoints OAuth2 do AUTHORIZATOR fora dos testes de fluxo | Exigem `JdbcTokenStore`/banco; spec 006 troca o OAuth2 |

## 5. Implementações realizadas

**Implementado e commitado (até `65dfd3d`):** specs 000, 001, 002, 003, 015; documento de hardware; arquitetura de
dados; versão 1.0.0; spec 016 (rascunho); ordem do ROADMAP; decisões acima registradas.

- Spec 002 (concluída): fluxo em todos os serviços; `StatusCheckFlowTest` no ORDER, PAYMENT e PARTNER-INTEGRATION;
  `InvoiceFlowTest` (9); bugs B1–B8 corrigidos; AGENTS "Testes (política)" ampliado.
- `resources/planning/requisitos-de-hardware.md`: medição de 2026-12-04 (13 JVMs 4,8 GB, pico 5,0; MySQL 0,45 GB;
  ~5,4 GB total; heap usado ≤ 87 MB de 256; subida 183 s; build 76 s, ~1,6 GB); perfis local 8 / **16** / 24–32 GB;
  previsão Compose e Kubernetes (pod 448Mi/640Mi, CPU 100m/1000m).

**Implementado e NÃO commitado: spec 019 (concluída)**
- Pacotes, prefixos, status, bancos, clients, Eureka, variável de log, mailer, POM raiz, compose, script de init,
  Bruno, Postman, skills, AGENTS, CLAUDE, README (nota do nome anterior), baseline 000, ROADMAP, ESTADO-ATUAL, specs
  README, `_template`, 016, docs de planejamento.
- `resources/midias/arch-demo-databases.png` → `cinegate-databases.png` (conteúdo da imagem ainda mostra o nome antigo).
- Verificação: `./mvnw clean package` **577 testes, 0 falhas** (igual antes/depois); Bruno completa com bancos recriados
  **108 requisições / 189 asserts / 0 falhas** (igual à linha de base); volume docker antigo removido (autorizado).
- Conferência final (pedido do usuário, fim da sessão): no disco, **0** ocorrências de `arch demo|arch-demo|archdemo`
  fora de `.md`; 110 em `.md`, todas intencionais (CONTEXT/histórico, `ATUALIZACOES-PENDENTES.md`, specs 002/003/015,
  README nota/narrativa, spec 019, linha 019 do ROADMAP, AGENTS regra de nome, `terms-1.0.md`). O último commit tem
  2352 ocorrências, por isso o GitHub/IDE ainda mostra o nome antigo até o commit.

**Planejado (não iniciado):** 016, 018, 017, 008, 009, 010, 011, 014; depois 004, 006, 013, 005, 007, 012.

## 6. Arquivos e componentes envolvidos

- Specs: `resources/specs/019-renomeacao-para-cinegate.md` (concluída, **não versionada**),
  `016-dados-do-comprador-e-lgpd.md` (rascunho), `ROADMAP.md`, `ESTADO-ATUAL.md`, `BACKLOG.md`, `README.md`.
- Planejamento: `resources/planning/requisitos-de-hardware.md`, `resources/planning/arquitetura-de-dados.md`.
- Docs: `AGENTS.md`, `CLAUDE.md`, `README.md`, `.claude/skills/{spec,run-local,new-service}/SKILL.md`,
  `resources/diagrams/ATUALIZACOES-PENDENTES.md` (N3–N5: nome nos diagramas).
- Infra: `resources/support/docker/docker-compose.yml` (`name: cinegate`), `resources/support/docker/mysql/init/00-cinegate.sh`,
  `resources/support/scripts/env.sh`.
- Collections: `resources/support/bruno/cinegate/`, `resources/support/postman/cinegate.postman_collection.json`
  (a pasta `postman/` aparece como não versionada; o arquivo antigo `arch-demo.postman_collection.json` está como removido).
- Termo de uso: `platform/service-users/src/main/resources/terms/terms-1.0.md` (mantido).
- Memória do Claude Code: `~/.claude/projects/-home-jereelton-Documents-Devel-Java-demo-projects-git-jereelton-devel-arch-demo/memory/`
  (`spec-004-path-a.md`, `business-before-tech.md`, `diagram-updates-noted-not-edited.md`, `MEMORY.md`).
- **Fora do meu controle:** `resources/diagrams/Platform-Architecture.png` aparece como removido do índice (`D `) e não
  versionado (`??`) ao mesmo tempo; não foi alterado por mim (provável ação do usuário no diagrama). Um `git add` resolve.

## 7. Problemas encontrados e respectivas soluções

- Teste de mutação da 002 (remover o lookahead do `PartnerController`) bloqueado pelo classificador de permissões: não
  feito, registrado na spec 002.
- Bug na edição do ROADMAP (texto foi para a coluna IMPL): corrigido.
- Substituição em massa transformou "ARCH DEMO por CineGate" em "CineGate por CineGate" na linha 019: corrigido para
  "ARCH DEMO (nome anterior) por CineGate".
- Falsos positivos de CRLF após `git mv` (caminho do HEAD mudou): reconferido com detecção de renomeação; nenhum CRLF perdido.
- `git add -N .` marcou a spec 019 como intent-to-add: desfeito com `git reset -- resources/specs/019-renomeacao-para-cinegate.md`.
- Sem `node`/`bru` CLI: a Bruno é executada por um script Python próprio no scratchpad da sessão (fora do repositório;
  pode ter sido apagado). Executor no CI continua no BACKLOG.
- Pasta Bruno 14 cancela uma sessão do simulador: repetir a collection completa exige `down -v`.

## 8. Pendências e atividades não concluídas

1. **Commit da spec 019** (só quando o usuário pedir). Sugestão: `refactor: [stabled] [spec-019] renomeia a plataforma
   ARCH DEMO para CineGate`. Antes, resolver o estado do `Platform-Architecture.png`.
2. **Spec 019 D1 (ação do usuário):** renomear a pasta local `arch-demo` e o repositório GitHub
   (`jereelton-devel/arch-demo`). **Antes de renomear a pasta, copiar o diretório de memória do Claude Code** para o
   caminho novo (`~/.claude/projects/<novo-caminho-com-hifens>/memory`).
3. Variáveis exportadas no shell do usuário com nomes antigos (`ARCH_DEMO_LOG_DIR`, `EUREKA_USERNAME=arch...`) devem
   ser atualizadas por ele.
4. **Spec 016:** decisões pendentes
   - **D1:** verificação do titular na entrada (R8) nesta spec ou BACKLOG?
   - **D2:** cifrar o CPF da tabela de usuários agora ou na spec 013 (proposta: só INVOICE agora)?
   - **D3:** exigir aceite do termo 1.1 ou só avisar no próximo login?
   - **D4:** usuário MySQL por serviço na 016 ou na 013 (proposta: 016)?
5. Diagramas: itens pendentes em `ATUALIZACOES-PENDENTES.md` (inclui N3–N5 do nome) — o usuário redesenha.
6. Questão aberta do ROADMAP antes da 008: dono de catálogo, salas e sessões (plataforma × parceiro).

## 9. Próximos passos

**Primeira atividade ao retomar:** perguntar ao usuário se já commitou a spec 019 (e se fez a D1), e então obter as
decisões D1–D4 da spec 016 e a aprovação dela. Não implementar nada da 016 antes da aprovação.

Depois:
1. Implementar a 016 conforme o "Plano" da spec (INVOICE → USERS → ORDER → PARTNER-INTEGRATION), com testes unitários e
   de fluxo, `./mvnw clean package`, nova pasta Bruno, `generate-collections.py`, docs e registro de execução.
2. Escrever (skill `spec`) e executar 018 → 017 → 008 → 009 → 010 → 011 → 014.
3. Só com o bloco 1 100% (portão): 004 (caminho A) e o resto do bloco 2. Na 004, remedir e atualizar o documento de hardware.

## 10. Observações importantes para evitar decisões equivocadas ou retrabalho

- **Não** recomendar a 004 ou outra spec técnica como próxima enquanto houver spec de negócio na fila.
- **Não** subir versão de stack/biblioteca nem incluir ferramenta (observabilidade, containers, gerador de contratos) antes do portão.
- **Não** propor trocar Zuul/Eureka/OAuth2 dentro da 004.
- **Não** "corrigir" as ocorrências de ARCH DEMO que ficaram de propósito (seção 5) sem pedido do usuário.
- **Não** criar endpoint, evento ou payload que leve dado pessoal ao parceiro fora da 016; CPF mascarado nas respostas.
- **Não** dar nome "gate" a componentes.
- `docker compose ... down -v` só com autorização explícita (a dada na 019 valeu só para aqueles dois resets).
- Status check: ROUTER chama `{path}/cinegate-status`; nunca usar `getRequestURL()`/`Host` para montar a URL (B1).
- INVOICE continua respondendo `409 7002` para nota repetida; a idempotência fica no `InvoiceClient` do ORDER.
- Ao mudar consumo de recursos (serviço novo, `JAVA_OPTS`, versão de Java/Spring, infra nova), remedir e atualizar
  `requisitos-de-hardware.md`; ao mudar bancos/usuários/pools/jobs, atualizar `arquitetura-de-dados.md`.
- O usuário commita por conta própria; nunca commitar/pushar sem pedido explícito.
