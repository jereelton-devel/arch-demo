---
name: spec
description: Cria ou atualiza uma especificação em resources/specs/ antes de implementar uma mudança não trivial no CineGate (nova feature, novo serviço, upgrade, refatoração, correção com impacto em contrato, item do planning/roadmap). Use quando o usuário pedir uma spec, um plano, ou uma mudança que afete mais de um arquivo/serviço.
---

# Spec-driven no CineGate

1. Leia `resources/specs/README.md` (índice e regras), `resources/specs/ROADMAP.md` (número reservado, RF/IMPL de
   origem e dependências) e `resources/specs/_template.md`.
2. Leia `resources/specs/000-baseline-arquitetura.md`, os trechos relevantes de `resources/planning/planning-0001.md`
   e o código dos serviços afetados em `platform/` (incluindo `application.properties` e, se houver roteamento, o do
   `cinegate-router`).
3. Crie `resources/specs/NNN-titulo-curto.md` a partir do template, com status `rascunho`. Use o número reservado no
   ROADMAP ou o próximo livre. Preencha:
   - Origem: RF/IMPL do planning (ou "melhoria técnica").
   - Contratos: paths completos sob `/huntercodexs/api/v1/cinegate/<recurso>` (rota Zuul por recurso), headers `Access-Code`/`Authorization`,
     rotas Zuul, tabelas/colunas e propriedades.
   - Plano em passos pequenos, cada um compilável isoladamente.
   - Critérios de aceite verificáveis por **testes JUnit 4 + Mockito dentro do serviço** (unitários e de fluxo com
     MockMvc). Não use smoke tests externos.
4. Adicione a linha no índice de `resources/specs/README.md`.
5. Apresente um resumo ao usuário e **pare** até a spec ser aprovada (status → `aprovada`).
6. Durante a implementação, marque os requisitos `[x]`, registre decisões em "Riscos e decisões", preencha o
   "Registro de execução" e mude o status para `em-andamento` / `concluida`.
7. Ao concluir, atualize `ESTADO-ATUAL.md` e a situação do RF/IMPL no `ROADMAP.md`; melhorias fora de escopo vão
   para `BACKLOG.md`.
