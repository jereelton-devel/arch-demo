# 044 — Simuladores de terceiros apartados da plataforma (reorganização do repositório)

- **Status:** concluida (aprovada e implementada em 2026-12-09)
- **Data:** 2026-12-09
- **Origem:** melhoria técnica (pedido do usuário, 2026-12-09: "colocar o partner-simulator na pasta simulators,
  removendo o prefixo cinegate, e não misturar frontend da plataforma e dos simuladores")
- **Serviços afetados:** CINEGATE-PARTNER-SIMULATOR (vira PARTNER-SIMULATOR), BANK-SIMULATOR, Cine Demo e Banco Demo
  (só mudam de pasta); scripts, compose, CI, POM raiz, init do MySQL, documentação
- **Depende de:** 042 e 043 (concluídas)

## Contexto

A spec 042 criou `simulators/` para o banco do usuário, um terceiro sem `cinegate` em nada. O simulador do cinema é
tão externo quanto o banco (fora do Eureka e do ROUTER, fala com a plataforma só como um parceiro real), mas continua
em `platform/` com o nome, o pacote e o banco de dados da plataforma. E `frontend/` mistura o app da plataforma
(Flutter) com os sites dos dois terceiros (Angular).

Resultado esperado: o repositório mostra pela estrutura o que é a plataforma e o que é terceiro simulado, cada
terceiro numa pasta como uma empresa à parte (sistema + site), **sem nenhuma mudança de comportamento**.

```
platform/                  # só os 13 serviços da plataforma
frontend/
  cinegate-app/            # só os frontends da plataforma (Flutter; o console da 035 entra aqui)
simulators/
  cinema/
    partner-simulator/     # sistema do cinema (porta 33010)        ← platform/cinegate-partner-simulator
    cine-demo/             # site do cinema (Angular, porta 4300)   ← frontend/cine-demo
  bank/
    bank-simulator/        # banco do usuário (porta 33020)         ← simulators/bank-simulator
    bank-demo/             # app do banco (Angular, porta 4400)     ← frontend/bank-demo
```

## Escopo

- Dentro: mover as pastas (`git mv`, preservando o histórico); renomear o simulador do cinema para
  **PARTNER-SIMULATOR** (módulo, pacote, nome da aplicação, log e banco de dados) sem `cinegate`; ajustar build,
  scripts, compose, CI, init do MySQL, skills e documentação viva; migrar os dados do banco local.
- Fora: mudar porta, rotas, prefixos HTTP, `X-Api-Key`, faixa de erros (9000–9099), código PIX (`PIX-PARTNER-SIM|...`),
  regras ou telas. Specs concluídas e checkpoints mantêm os nomes antigos (registro histórico, como na spec 019).

## Requisitos

- [x] **R1 — Pastas.** `platform/cinegate-partner-simulator` → `simulators/cinema/partner-simulator`;
  `frontend/cine-demo` → `simulators/cinema/cine-demo`; `simulators/bank-simulator` → `simulators/bank/bank-simulator`;
  `frontend/bank-demo` → `simulators/bank/bank-demo`. `frontend/` fica só com o `cinegate-app`; `platform/` só com os
  serviços da plataforma.
- [x] **R2 — Nome do simulador do cinema sem `cinegate`.** Módulo/`artifactId`/`spring.application.name`
  `PARTNER-SIMULATOR`; pacote `com.huntercodexs.partnersimulator` (main e test); classe principal mantida
  (`PartnerSimulatorApplication`); log em `${PARTNER_SIMULATOR_LOG_DIR:${user.home}/logs}/PARTNER-SIMULATOR/`
  (mesmo padrão do BANK-SIMULATOR); comentários e descrições em inglês que citam `CINEGATE-PARTNER-SIMULATOR`, em
  qualquer serviço, passam a `PARTNER-SIMULATOR`.
- [x] **R3 — Banco de dados.** `cinegate_partner_simulator` → `partner_simulator`, usuário `partner_simulator` /
  `${DB_PASSWORD:partner_simulator_pwd}` com `GRANT` só no próprio banco, criado por um script de init próprio
  (`03-partner-simulator.sh`, como o `02-bank-simulator.sh`) e retirado do `00-cinegate.sh` (o `01-cinegate-users.sh`
  só cuida dos `cinegate_*`). Volume existente: migração documentada que **preserva os dados** (as reservas e
  cobranças do cinema são referenciadas pelos pedidos da plataforma), com `RENAME TABLE` de um schema para o outro.
- [x] **R4 — Build e execução.** POM raiz com os módulos novos; `env.sh` (`EXTERNAL_SERVICES=(partner-simulator
  bank-simulator)`, jar procurado em `simulators/*/<nome>`), `start-all.sh`, `status.sh`, `stop-all.sh`,
  `start-app.sh` (nomes dos containers e portas iguais), compose (contextos dos Dockerfiles) e CI
  (`working-directory` e cache dos jobs `frontend-cine-demo` e `frontend-bank-demo`).
- [x] **R5 — Documentação viva.** `AGENTS.md`, `CLAUDE.md`, README raiz e de cada pasta movida, skills
  (`run-local`, `new-service`: "sistema externo simulado" vai para `simulators/<terceiro>/`), `ESTADO-ATUAL`,
  `ROADMAP`, `BACKLOG`, `requisitos-de-hardware.md` e `arquitetura-de-dados.md` (nome do banco),
  `identidade-visual-frontend.md`, docs da collection Bruno que citam o nome; `ATUALIZACOES-PENDENTES.md` (rótulo do
  ator externo no diagrama).

## Contratos

Nenhum contrato muda: porta 33010 e 33020, prefixos `/partner-simulator/api`, `/partner-simulator/checkout`,
`/partner-simulator/pix`, `/bank-simulator/api` e `/bank-simulator/card`, `X-Api-Key`, assinaturas, URLs
registradas para os parceiros no PARTNER-INTEGRATION, `bank.pix.receivers`, `partner.card.issuers`, códigos de erro e
collection Bruno (só textos de documentação).

Banco: schema `partner_simulator` com as mesmas tabelas (`ddl-auto=update` e `database.sql` iguais, só o nome do
banco nos comentários). Propriedades: `spring.datasource.url`/`username`/`password` com o banco e o usuário novos;
variável nova `PARTNER_SIMULATOR_LOG_DIR` no lugar do `CINEGATE_LOG_DIR` nesse serviço.

## Plano

1. **Mover sem renomear** (`git mv` das quatro pastas) e ajustar POM raiz, `env.sh`, compose, CI e `start-app.sh`.
   `./mvnw clean package` verde e `npm test`/`ng build` dos dois sites nas pastas novas.
2. **Renomear o simulador do cinema:** `artifactId`, `name`, `spring.application.name`, log, pacote (`git mv` dos
   diretórios de main e test + troca do `package`/`import`), comentários que citam o nome nos outros serviços.
   `./mvnw clean package` verde.
3. **Banco de dados:** `03-partner-simulator.sh`, saída do `00-cinegate.sh`, datasource novo; migração do volume
   local (criar banco e usuário, `RENAME TABLE cinegate_partner_simulator.<t> TO partner_simulator.<t>` para cada
   tabela, conferir as contagens, remover o banco antigo), registrada no README do simulador.
4. **Plataforma no ar:** `stop-all.sh`, `start-all.sh` (o simulador sobe com o nome e o banco novos), `start-app.sh`
   dos três frontends, `status.sh`; collection Bruno completa; um pedido antigo (de antes da migração) continua
   consultável e a reconciliação não reclama.
5. **Documentação** (R5) e registro na spec.

## Critérios de aceite

- [x] `git log --follow` mostra o histórico dos arquivos movidos.
- [x] Nenhuma ocorrência de `cinegate` nos arquivos do PARTNER-SIMULATOR (código, configuração, POM, SQL), salvo
  textos que se referem à plataforma (ex.: URL do ROUTER, client OAuth2 do parceiro, nome do webhook).
- [x] `frontend/` só com o `cinegate-app`; `platform/` sem simuladores.
- [x] `./mvnw clean package` verde com o mesmo número de testes (1153); app CineGate, Cine Demo e Banco Demo com os
  mesmos testes verdes e builds sem avisos; CI com os caminhos novos.
- [x] Banco `partner_simulator` com os dados migrados (contagens iguais) e o antigo removido; ambiente novo
  (`down -v`) cria o banco pelo init.
- [x] Plataforma no ar pelos scripts e collection Bruno completa sem falhas.

## Riscos e decisões

| Data | Decisão / risco | Motivo |
|---|---|---|
| 2026-12-09 | **D1** Nome `partner-simulator`, não `cinema-simulator` | O nome está no contrato HTTP (prefixos `/partner-simulator/*`), no código PIX (`PIX-PARTNER-SIM`) e nas URLs dos parceiros gravadas no PARTNER-INTEGRATION; `cinema-simulator` transformaria uma mudança de pasta numa mudança de contrato. Tirar só o `cinegate` mantém tudo coerente |
| 2026-12-09 | **D2** Agrupar por terceiro (`simulators/cinema`, `simulators/bank`), cada um com sistema e site | Cada terceiro fica como uma empresa à parte; um terceiro novo (ex.: adquirente, emissor de nota) entra como pasta nova |
| 2026-12-09 | **D3** Migrar os dados com `RENAME TABLE`, sem recriar o banco | As reservas e cobranças do cinema são referenciadas pelos pedidos da plataforma; recriar quebraria a consulta e a reconciliação dos pedidos antigos |
| 2026-12-09 | **D4** Faixa de erros, porta e prefixos sem mudança; specs concluídas com os nomes antigos | Mudança só de organização, sem efeito para a plataforma, a collection ou os apps |
| 2026-12-09 | Risco: referência esquecida a um caminho antigo (script, CI, Dockerfile) | Busca por `cinegate-partner-simulator`, `frontend/cine-demo`, `frontend/bank-demo` e `simulators/bank-simulator` zerada fora do histórico; CI e scripts verificados de ponta a ponta |

## Registro de execução

| Data | O que foi feito | Verificação |
|---|---|---|
| 2026-12-09 | Passo 1: `git mv` das quatro pastas (`platform/cinegate-partner-simulator` → `simulators/cinema/partner-simulator`, `frontend/cine-demo` → `simulators/cinema/cine-demo`, `simulators/bank-simulator` → `simulators/bank/bank-simulator`, `frontend/bank-demo` → `simulators/bank/bank-demo`); POM raiz, `env.sh` (`EXTERNAL_SERVICES`, `service_jar` em `simulators/*/<nome>`), compose, CI e Dockerfiles | `platform/` com os 13 serviços, `frontend/` só com o `cinegate-app` |
| 2026-12-09 | Passo 2: `artifactId`/`name`/`spring.application.name` `PARTNER-SIMULATOR`, pacote `com.huntercodexs.partnersimulator` (main e test, `git mv`), log em `${PARTNER_SIMULATOR_LOG_DIR}/PARTNER-SIMULATOR/`; `CINEGATE-PARTNER-SIMULATOR` → `PARTNER-SIMULATOR` nos comentários do PARTNER-INTEGRATION, do BANK-SIMULATOR, do Cine Demo e na collection Bruno (só documentação e o nome checado na pasta 23) | `./mvnw clean package`: BUILD SUCCESS, 1153 testes (os mesmos), 15 módulos; sem `cinegate` no código do simulador além da URL do ROUTER e dos clients OAuth2 dos cinemas |
| 2026-12-09 | Passo 3: `03-partner-simulator.sh` (banco e usuário `partner_simulator`), saída do `00-cinegate.sh`, datasource novo. Volume local: `RENAME TABLE` das 5 tabelas para `partner_simulator`, `DROP` do banco e do usuário antigos | Contagens iguais antes e depois (charges 331, reservations 525, seats 7280, showtimes 208, ticket_types 1040); MySQL descartável com o init limpo cria `partner_simulator` e `bank_simulator` sem o antigo |
| 2026-12-09 | Passo 4: plataforma no ar pelos scripts com os nomes novos e os três frontends pelo `start-app.sh` (contextos novos) | `status.sh`: 15 processos (`partner-simulator` incluído) e 3 containers; log em `~/logs/PARTNER-SIMULATOR/`; cobrança antiga (reserva `bdabd57c-...`, de antes da migração) consultável; collection Bruno completa: 448 requisições, 930 asserts, 0 falhas |
| 2026-12-09 | Frontends nas pastas novas; passo 5: AGENTS, CLAUDE, README raiz e das pastas movidas, skills `run-local` e `new-service`, ESTADO-ATUAL, ROADMAP, BACKLOG (item do simulador do parceiro removido, entregue aqui), `identidade-visual-frontend.md`, `requisitos-de-hardware.md`, ATUALIZACOES-PENDENTES (SR1) | App CineGate: `flutter analyze` sem avisos, 75 testes; Cine Demo: 43 testes; Banco Demo: 18 testes; `ng build` sem avisos nos dois |
