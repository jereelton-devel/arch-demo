# 022 — Testes de cenário, falhas do parceiro, concorrência e tempo

- **Status:** concluida
- **Data:** 2026-12-06
- **Origem:** IMPL025 (testes de integração), RF005 (integração com terceiros); casos de uso de
  `resources/business/cinegate.md`. Pedido do usuário em 2026-12-06.
- **Serviços afetados:** CINEGATE-PARTNER-SIMULATOR (controles de demonstração); PARTNER-INTEGRATION e ORDER só se
  os cenários revelarem defeitos (corrigidos com teste, conforme a política); collection Bruno; documentação.
- **Depende de:** 003, 015, 016 (fluxos existentes). Vem **antes** da spec de cobrança pelo parceiro (análise 0002).

## Contexto

As camadas de teste de hoje são: testes unitários e de fluxo dentro de cada serviço (borda mockada) e a collection
Bruno (manual, ponta a ponta). A Bruno é organizada por serviço, percorre principalmente o caminho feliz e usa um
parceiro simulado que **sempre funciona**: o simulador não tem modo de falha, não permite criar sessões (repetir a
collection exige `down -v`) e o tempo só passa de verdade (reserva de 10 min).

Faltam: (1) as **jornadas** dos casos de uso, do jeito que o cliente percorre; (2) o comportamento da plataforma
quando o **parceiro falha** (lento, fora do ar, recusa, eventos duplicados ou fora de ordem); (3) **concorrência e
tempo** (disputa de assento, reserva que expira) sem esperar minutos.

Decisões do usuário (2026-12-06): fase 1 com jornadas, simulador com falhas e concorrência/tempo; antes da cobrança
pelo parceiro; execução automatizada (bru CLI/CI) espera o portão; kit de homologação do parceiro vai para o BACKLOG.

## Escopo

- Dentro:
  - matriz de casos de uso (documento vivo) ligando cada cenário aos testes que o cobrem;
  - controles de demonstração no PARTNER-SIMULATOR: criar sessões, injetar falhas, controlar o tempo de reserva,
    reenviar/perturbar eventos;
  - pastas Bruno novas: jornadas, falhas do parceiro, concorrência e tempo; a collection completa passa a poder ser
    repetida **sem** `down -v`;
  - testes de fluxo para os controles novos e para cada defeito que os cenários revelarem.
- Fora:
  - execução automatizada das collections (bru CLI, CI, ambiente de teste): BACKLOG, depois do portão;
  - carga e concorrência em volume (muitas requisições em paralelo): BACKLOG (depois da 012);
  - kit de homologação do parceiro (collection contra o sistema de um parceiro real): BACKLOG, ligado ao onboarding;
  - cenários de cobrança/pagamento novos: entram na spec de cobrança pelo parceiro (as jornadas desta spec usam o
    pagamento atual e serão ajustadas por ela).

## Requisitos

- [x] R1 — **Matriz de casos de uso** (`resources/specs/MATRIZ-CASOS-DE-USO.md`): cada caso de uso (atores, passos,
  serviços, resultado esperado) com a cobertura (teste de fluxo, pasta Bruno) e o que falta. Inclui os 4 cenários do
  `cinegate.md` e os casos já implementados (parceiro, eventos, LGPD). Regra nova no AGENTS: toda spec atualiza a matriz.
- [x] R2 — **Criar sessões no simulador:** `POST /partner-simulator/api/demo/showtimes` (título, sala, início,
  fileiras × colunas, tipos de ingresso; padrão igual ao `DemoDataLoader`). Resolve o item do BACKLOG "endpoint de
  demonstração no simulador para criar sessões".
- [x] R3 — **Falhas injetáveis no simulador:** `PUT/GET/DELETE /partner-simulator/api/demo/faults`, por operação
  (`SHOWTIMES`, `SHOWTIME`, `RESERVE`, `CONFIRM`, `RELEASE`) e modo (`DELAY` com ms, `ERROR` com status HTTP,
  `REJECT` = recusa de negócio), com contador de vezes (ex.: falha só na próxima chamada). Em memória, só na instância;
  `DELETE` restaura o normal.
- [x] R4 — **Eventos perturbados:** reenviar um evento já enviado (mesmo `eventId`), enviar fora de ordem, com
  assinatura inválida ou timestamp fora da janela (`POST /partner-simulator/api/demo/events/...`).
- [x] R5 — **Tempo controlável:** tempo de retenção da reserva configurável em segundos pela API de demonstração
  (`PUT /partner-simulator/api/demo/settings` com `holdSeconds`) e intervalo do job de expiração curto o bastante para
  o cenário rodar em segundos. Padrões continuam os de hoje (10 min, 30 s).
- [x] R6 — Controles de demonstração protegidos pelo `X-Api-Key` e desligáveis
  (`partner.demo.controls-enabled`, padrão `true` só porque o serviço é um simulador).
- [x] R7 — **Bruno, jornadas** (pasta `18 Journeys`): UC1 sem conta → cadastro → validação → login → compra →
  ingressos; UC1b sem conta → cadastro → desiste (conta fica, sem pedido); UC2 logado → compra; UC2b logado → reserva →
  desiste (cancela) e → abandona (reserva expira com `holdSeconds` curto). Cada jornada cria a própria sessão (R2).
- [x] R8 — **Bruno, falhas do parceiro** (pasta `19 Partner Faults`): parceiro lento abaixo e acima do timeout,
  fora do ar (erro 5xx) e recusa em cada operação (listar, reservar, confirmar após o pagamento, liberar); eventos
  duplicados, fora de ordem, com assinatura inválida e timestamp vencido. Cada cenário confere o estado final do
  pedido e dos assentos (nada preso, nada vendido duas vezes, estorno quando couber).
- [x] R9 — **Bruno, concorrência e tempo** (pasta `20 Concurrency and Time`): dois clientes no mesmo assento (o
  segundo recebe `8003`), venda na bilheteria do assento reservado, reserva que expira durante a escolha dos tipos e
  durante o pagamento.
- [x] R10 — Pasta 14 usa uma sessão criada pelo R2 (em vez de cancelar uma sessão do seed): a collection completa
  roda duas vezes seguidas sem `down -v`.
- [x] R11 — Comportamento atual é o contrato: o que os cenários mostrarem vira assert. Defeito encontrado (ex.:
  assento preso ou pedido inconsistente após falha do parceiro) é corrigido no serviço com um teste de fluxo que
  falha no código anterior e registrado aqui.

## Contratos

- **PARTNER-SIMULATOR** (fora do ROUTER, `X-Api-Key`), recurso novo `/partner-simulator/api/demo/*`:
  `POST /demo/showtimes`, `PUT|GET|DELETE /demo/faults`, `POST /demo/events/{eventId}/replay`,
  `POST /demo/events` (evento arbitrário, com opções de assinatura/timestamp), `PUT|GET /demo/settings`,
  `GET /demo/events`, `DELETE /demo/faults/{operation}` e `POST /demo/expirations` (roda a expiração na hora, para não
  depender do job de 30 s). Erros novos: `9010` controles desligados (403), `9011` evento não encontrado (404), `9012`
  falha injetada (status escolhido).
  Erros na faixa `9000`–`9099`. Propriedade nova: `partner.demo.controls-enabled=${PARTNER_DEMO_CONTROLS:true}`.
- **Plataforma:** nenhum endpoint novo, nenhuma rota Zuul nova. Correção do R11 no ORDER (`OrderSettlement`): ao
  compensar um pedido cujos assentos não foram confirmados após o pagamento, a reserva é liberada no parceiro
  (falha tolerada) antes do estorno. Nenhum contrato HTTP muda.
- Banco: nenhuma tabela nova (falhas e configurações em memória; sessões criadas usam as tabelas atuais).

## Plano

1. R1: matriz com os casos atuais e lacunas (só documentação).
2. R2 + R6: criação de sessões no simulador (+ testes de fluxo); R10: pasta 14 usando sessão criada.
3. R3: falhas injetáveis (interceptor/serviço de falhas no simulador) + testes de fluxo.
4. R4 + R5: eventos perturbados e tempo de reserva configurável + testes de fluxo.
5. R8: pasta `19 Partner Faults`; para cada comportamento inesperado, R11 (teste de fluxo no serviço + correção).
6. R9: pasta `20 Concurrency and Time`.
7. R7: pasta `18 Journeys`.
8. Documentação: matriz, AGENTS (camada de cenários na política de testes), READMEs (simulador, serviços corrigidos),
   skill `run-local` (pastas 01–20, collection repetível), ESTADO-ATUAL, BACKLOG, Postman.

## Critérios de aceite

- [x] Testes de fluxo do simulador para cada controle de demonstração (sucesso, `X-Api-Key` ausente, controles
  desligados, restauração das falhas).
- [x] Para cada defeito encontrado: teste de fluxo no serviço que falha antes da correção.
- [x] `./mvnw clean package` verde (631 + os novos): **670**.
- [x] Bruno 01–20 completa com 0 falhas, **duas vezes seguidas sem `down -v`**; Postman regenerada. (Rodou três vezes
  seguidas sobre os bancos já usados, sem recriar; a execução com bancos recém-recriados depende de autorização para o
  `down -v` e fica pendente.)
- [x] Matriz de casos de uso sem caso implementado "sem cobertura" (ou com a lacuna justificada).

## Riscos e decisões

| Data | Decisão / risco | Motivo |
|---|---|---|
| 2026-12-06 | Escopo da fase 1: jornadas, simulador com falhas, concorrência e tempo (usuário) | decisão do usuário; kit de homologação → BACKLOG; execução automatizada espera o portão |
| 2026-12-06 | Antes da cobrança pelo parceiro (usuário) | a spec de cobrança já nasce testada contra os cenários e acrescenta os de cobrança |
| 2026-12-06 | Concorrência "real" (requisições simultâneas) fora do escopo; disputa de assento testada em sequência | sem ferramenta nova; o simulador já trata a corrida com lock otimista (409), coberto por teste de serviço |
| 2026-12-06 | Risco: as jornadas usam o pagamento atual e serão refeitas pela spec de cobrança | aceito; os passos de reserva, conta, eventos e falhas continuam valendo |
| 2026-12-06 | Execução: `POST /demo/expirations` acrescentado aos contratos | o job de expiração do simulador roda a cada 30 s; sem disparo manual os cenários de abandono esperariam até 30 s ou mudariam o padrão |
| 2026-12-06 | **Defeito (R11):** timeout do parceiro na confirmação após o cartão deixava o assento `SOLD` para um pedido estornado (pasta 19, "Seat Not Sold Without An Order") | o ORDER estornava sem liberar a reserva e o parceiro aplicava a confirmação atrasada. Correção: `OrderSettlement.loseReservation` libera a reserva (falha tolerada). Testes que falhavam antes: `OrderFlowTest.partnerTimeoutOnConfirmReleasesTheReservationAndRefunds`, `OrderServiceTest.lostReservationIsReleasedInThePartner` (+ `releaseFailureDoesNotStopTheCompensation`) |
| 2026-12-06 | Resíduo do defeito → BACKLOG | se um parceiro real já tiver aplicado a confirmação quando a liberação chega, ela falha; resolver exige consultar o estado da reserva no parceiro |
| 2026-12-06 | Cenários de expiração aceitam dois códigos (`5013` ou `5010`/`5019`) | dependendo de quem expira primeiro (o pedido no ato, o job do parceiro ou a reconciliação), o pedido já pode estar CANCELED; o estado final (CANCELED/EXPIRED, nada cobrado) é sempre conferido |
| 2026-12-06 | Eventos recusados (assinatura errada, timestamp antigo): só o status 401 é conferido no cenário | o cliente HTTP do JDK no simulador descarta o corpo de um 401; os `errorCode` 8010/8011 seguem cobertos por `PartnerEventFlowTest` e pela pasta 14 |
| 2026-12-06 | Risco: controles de demonstração vazarem para um parceiro real | ficam só no simulador (sistema externo de mentira), atrás de `X-Api-Key` e desligáveis |

## Registro de execução

| Data | O que foi feito | Verificação |
|---|---|---|
| 2026-12-06 | Spec escrita (rascunho) | — |
| 2026-12-06 | Aprovada pelo usuário | — |
| 2026-12-06 | R1: `MATRIZ-CASOS-DE-USO.md` (cliente, compra, parceiro, falhas do parceiro, núcleo) + regra no AGENTS | — |
| 2026-12-06 | R2–R6: controles de demonstração no simulador (`DemoController`, pacote `demo`: `FaultRegistry`, `FaultInterceptor`, `DemoSettings`; `PlatformNotifier.sendOnce`/histórico; `PartnerEvent.custom`; `ShowtimeService.create`) | simulador: 64 → **100 testes** (`DemoFlowTest`, `FaultTest`, notifier, services) |
| 2026-12-06 | R7–R9: pastas `18 Journeys` (38 req.), `19 Partner Faults` (45), `20 Concurrency and Time` (31); R10: pasta 07 cria a sessão da execução, 14 cria a sessão a cancelar, 16/17 usam a sessão da 07 | 1ª execução das pastas 18–20: 5 falhas (2 da collection, 1 corrida de tempo, 1 limitação do cliente HTTP, **1 defeito**) |
| 2026-12-06 | R11: correção do ORDER (liberação na compensação) | ORDER: 130 → **133 testes**; os 2 testes novos falhavam antes da correção |
| 2026-12-06 | Verificação final (plataforma no ar, simulador e ORDER reiniciados com o código novo, **sem** `down -v`) | Bruno 01–20 três vezes seguidas: **250 requisições / 464 asserts / 0 falhas** em cada uma (a 1ª teve 1 falha da própria collection, corrigida); `./mvnw clean package`: BUILD SUCCESS, **670 testes**, 0 falhas; Postman regenerada (19 pastas, 250 requisições) |
| 2026-12-06 | Pedido do usuário: pastas 18–20 organizadas com uma subpasta por cenário (`00 Setup`, `01 ...`, limpeza no fim); `generate-collections.py` passa a gerar grupos aninhados na Postman | Bruno 01–20 (4ª execução seguida, sem `down -v`): **250 requisições / 464 asserts / 0 falhas**; Postman: 19 pastas, 250 requisições |
