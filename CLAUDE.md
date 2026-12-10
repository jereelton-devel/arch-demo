# CLAUDE.md

@AGENTS.md

## Específico do Claude Code

- Idioma: responda e documente em **português (pt-br)**; todo o resto do projeto (código, comentários, logs,
  `.properties`, banco de dados e schema, SQL, scripts, testes, collection) em **inglês** (ver "Idioma do projeto" no `AGENTS.md`).
- Skills do projeto em `.claude/skills/`:
  - `spec`: criar/atualizar uma spec em `resources/specs/` antes de implementar (consulte o `ROADMAP.md`).
  - `run-local`: subir, verificar e diagnosticar a plataforma local (scripts de `resources/support/scripts/`).
  - `new-service`: checklist para adicionar um microsserviço ou uma rota atrás do CINEGATE-ROUTER.
- JDK 8 desta máquina: `~/.jdk/jdk1.8.0_212`. Maven: use `./mvnw` (há também `~/maven/bin/mvn`).
- Flutter desta máquina: `~/flutter` (3.24.5, fora do PATH; use `~/flutter/bin/flutter`). App do cliente em
  `frontend/cinegate-app` (`start-app.sh`: container `cinegate-app`, nginx, porta 4200; o `~/flutter` do host fica
  para desenvolvimento e testes).
- Node desta máquina: `~/.node` (26.14.0 LTS, fora do PATH; use `PATH=~/.node/bin:$PATH`). Cine Demo (parceiro
  simulado, Angular) em `simulators/cinema/cine-demo` (`start-app.sh`: container `cine-demo`, nginx, porta 4300) e Banco Demo
  (banco simulado do cliente, Angular, spec 042) em `simulators/bank/bank-demo` (container `bank-demo`, porta 4400; API no
  BANK-SIMULATOR, `simulators/bank/bank-simulator`, porta 33020).
- Antes de editar um serviço, leia seu `application.properties` e, se envolver roteamento, o do `cinegate-router`.
- Ao concluir uma tarefa, liste os serviços afetados e o que foi verificado (testes unitários e de fluxo via
  `./mvnw clean package`, e a collection Bruno quando o contrato HTTP mudar). Registre a execução na spec.
