# Specs do CineGate

Registro do trabalho (humano e de IA) em formato **spec-driven**: toda mudança não trivial nasce aqui, é aprovada e
só então implementada. Regras gerais em [`AGENTS.md`](../../AGENTS.md).

## Documentos de referência

| Documento | Conteúdo |
|---|---|
| [`../planning/planning-0001.md`](../planning/planning-0001.md) | Objetivo, requisitos funcionais (RF001–RF020), definições técnicas e itens de implementação (IMPL001–IMPL043) |
| [`../diagrams/`](../diagrams) | Diagramas atuais (`old/` = histórico, não usar) |
| [`000-baseline-arquitetura.md`](000-baseline-arquitetura.md) | Arquitetura implementada (serviços, contratos, convenções) |
| [`ROADMAP.md`](ROADMAP.md) | Mapa RF/IMPL → situação → spec planejada, e a ordem das próximas specs |
| [`ESTADO-ATUAL.md`](ESTADO-ATUAL.md) | Estado consolidado: o que existe, como verificar, limitações conhecidas |
| [`CASOS-DE-USO.md`](CASOS-DE-USO.md) | Casos de uso da plataforma (`UC-NNNN`): passos, situação (implementado, parcial, planejado) e cobertura de testes |
| [`BACKLOG.md`](BACKLOG.md) | Melhorias fora de escopo e requisitos de longo prazo |
| [`_template.md`](_template.md) | Modelo de spec |

## Índice

| Nº | Título | Status | Origem |
|---|---|---|---|
| 000 | [Baseline da arquitetura](000-baseline-arquitetura.md) | concluida | código + diagramas |
| 001 | [Reestruturação do repositório e registro de trabalho de IA](001-reestruturacao-e-registro-ia.md) | concluida | IMPL001 |
| 002 | [Testes de fluxo nas aplicações](002-testes-de-fluxo-nas-aplicacoes.md) | concluida | IMPL025 |
| 003 | [Compra em tempo real e integração bidirecional com parceiros](003-compra-em-tempo-real-e-integracao-bidirecional.md) | concluida | RF001/002/005/010, IMPL009/015 |
| 015 | [Contas do cliente final](015-contas-do-cliente-final.md) | concluida | RF001/RF011, IMPL015 |
| 019 | [Renomeação da plataforma para CineGate](019-renomeacao-para-cinegate.md) | concluida | melhoria técnica / marca |
| 016 | [Dados do comprador na nota e comprovação com o parceiro (LGPD)](016-dados-do-comprador-e-lgpd.md) | concluída | RF001/RF011, IMPL015/033 |
| 020 | [Serviços `cinegate-<nome>` e prefixo único das APIs](020-servicos-cinegate-e-prefixo-unico.md) | concluída | melhoria técnica / marca |
| 021 | [Tradução geral para o inglês do português restante](021-traducao-geral-para-ingles.md) | concluída | melhoria técnica / idioma |
| 022 | [Testes de cenário, falhas do parceiro, concorrência e tempo](022-testes-de-cenario-e-integracao.md) | concluída | IMPL025, RF005 |
| 023 | [CEP somente síncrono (remoção do webhook do POSTAL-CODE)](023-cep-somente-sincrono.md) | concluída | melhoria técnica |
| 025 | [Ids públicos (UUID) fora do banco de cada serviço](025-ids-publicos-uuid.md) | concluída | RF011, IMPL015/033 (segurança) |
| 026 | [Cobrança do ingresso pelo parceiro](026-cobranca-do-ingresso-pelo-parceiro.md) | concluída | RF001/RF005, IMPL009 |
| 018 | [Consistência do pós-venda](018-consistencia-do-pos-venda.md) | concluída | IMPL009 |
| 033 | [Venda com a sessão em andamento e cancelamento pelo cliente](033-venda-tardia-e-cancelamento-pelo-cliente.md) | concluída | RF001, IMPL009 |
| 014 | [Frontend do cliente final (app CineGate)](014-frontend-do-cliente-final.md) | concluida | IMPL006/011, RF001, RF007, RF010 |
| 034 | [Frontend do parceiro simulado (Cine Demo)](034-frontend-do-parceiro-simulado.md) | concluida | demonstração (specs 022/026) |
| 036 | [Vitrine do app do cliente: menu, cinemas por cidade, mídia e paginação](036-vitrine-do-app-do-cliente.md) | concluida | RF007, ajustes do usuário sobre a 014 |
| 038 | [Spring Boot Admin no CINEGATE-DISCOVERY](038-spring-boot-admin.md) | concluida | RF013, IMPL017/035; prioridade 0 |
| 039 | [Segurança do Admin, do Eureka e do acesso direto aos serviços](039-seguranca-do-admin-e-do-discovery.md) | concluida | RF011, IMPL015/033; prioridade 0 |
| 040 | [Correlation-Id: rastreio de uma transação em todos os serviços](040-correlation-id.md) | concluida | RF013, IMPL017/031; prioridade 0 |
| 041 | [Encurtador de links (CINEGATE-SHORTENER)](041-encurtador-de-links.md) | concluida | RF011; pedido do usuário |
| 042 | [Banco simulado do usuário (BANK-SIMULATOR e app Banco Demo)](042-banco-simulado-do-usuario.md) | concluida | RF001/RF005; pedido do usuário |
| 043 | [Cartão de débito autorizado pelo banco do usuário](043-cartao-de-debito-pelo-banco.md) | concluida | RF001/RF005; pedido do usuário |
| 044 | [Simuladores de terceiros apartados da plataforma](044-simuladores-apartados-da-plataforma.md) | concluida | melhoria técnica; pedido do usuário |
| 017 | [Autoatendimento da conta e direitos do titular](017-autoatendimento-da-conta.md) | em-andamento (etapa 1 concluída; etapa 2 depende da 024) | IMPL005/015, UC-0011–UC-0013 |

As próximas specs (002 em diante) estão listadas como **planejadas** no [`ROADMAP.md`](ROADMAP.md) e entram neste
índice quando forem escritas.

## Regras

- Numeração sequencial com três dígitos: `NNN-titulo-curto.md` (minúsculas, hífens). Use o próximo número livre do
  índice; se a spec vier do roadmap, mantenha o número reservado lá.
- Ciclo de status: `rascunho` → `aprovada` → `em-andamento` → `concluida` (ou `cancelada` / `substituida por NNN`).
- Toda spec indica os **RF/IMPL de origem** do planning (ou "melhoria técnica" quando não houver).
- Só se implementa spec `aprovada`. Durante a execução: marque os requisitos `[x]`, registre decisões em
  "Riscos e decisões" e preencha o "Registro de execução" (data, o que foi feito, verificação).
- Ao concluir: atualize `ESTADO-ATUAL.md`, o `ROADMAP.md` (situação do RF/IMPL) e, se aplicável, README, collections e
  `AGENTS.md`.
- Verificação padrão: `./mvnw clean package` (testes unitários e de fluxo com JUnit 4 + Mockito, sem banco/rede).
  Não há smoke tests externos; os testes de fluxo vivem dentro de cada serviço.
