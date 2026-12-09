# 040 — Correlation-Id: rastreio de uma transação em todos os serviços

- **Status:** concluida
- **Data:** 2026-12-08
- **Origem:** RF013 / IMPL017/031 (monitoramento, rastreamento), planning-0001; pedido do usuário depois da spec 039
- **Serviços afetados:** CINEGATE-ROUTER (principal), todos os serviços (propriedades de rastreio), CINEGATE-PARTNER-SIMULATOR
  (D3)
- **Depende de:** nenhuma (mecanismo próprio, sem dependência nova; independente do Sleuth/Zipkin, D1)
- **Prioridade:** **0**, junto da 038/039 (D7, aprovada pelo usuário em 2026-12-08)

## Contexto

O usuário pediu um rastreador de transações tipo correlation-id em todos os serviços.

Levantamento (2026-12-08):
- 12 dos 13 serviços já têm o **Spring Cloud Sleuth** (Finchley), que cria um `traceId` por requisição e o repassa nos
  headers B3 (`X-B3-TraceId`, `X-B3-SpanId`) pelo Zuul do ROUTER e pelos `RestTemplate` montados com o
  `RestTemplateBuilder` (`RouterClient`, `InternalTokenProvider`).
- Os logs já mostram `[traceId/spanId]` (`logging.pattern.level`). Conferido nos logs: uma compra da collection Bruno
  aparece com o mesmo `traceId` no ORDER, no AUTHORIZATOR e no PARTNER-INTEGRATION.

O que falta para ser um correlation-id de verdade:
1. **Quem chama não recebe o id.** Nenhuma resposta traz o identificador; o cliente, o parceiro ou o suporte não têm o
   que informar para achar a transação nos logs.
2. **O id do cliente é ignorado.** Um parceiro ou frontend que já tem um id da própria transação não consegue
   enviá-lo para encontrar a mesma transação dos dois lados.
3. **Formato desigual.** O ROUTER gera ids de 128 bits (`traceId128=true`); 7 serviços geram de 64 bits quando a
   transação começa neles (jobs, por exemplo).
4. **O PARTNER-SIMULATOR não tem o Sleuth:** as chamadas que recebe do PARTNER-INTEGRATION e os eventos que envia à
   plataforma perdem o id.
5. **Não há uma linha por requisição no ROUTER** (quem chamou, o quê, resultado, tempo, id): para achar uma transação
   é preciso conhecer o horário.

**Decisão do usuário (2026-12-08):** o Sleuth e o Zipkin provavelmente serão removidos do projeto no futuro; o
correlation-id **não** deve depender deles. Ele é um mecanismo próprio (header `X-Correlation-Id` + MDC do log +
repasse nas chamadas HTTP), que continua funcionando com ou sem o Sleuth.

Resultado esperado: toda resposta do ROUTER traz `X-Correlation-Id`; o mesmo valor aparece nos logs de todos os
serviços que participaram, e um `grep` nos logs acha a transação inteira.

## Escopo

- Dentro: requisitos R1–R8.
- Fora:
  - Coletor de traces (Zipkin/Jaeger), painel e OpenTelemetry: spec 007 (observabilidade). Esta spec deixa o id pronto
    para ela.
  - Mostrar o id nas telas de erro dos frontends ("código para o suporte"): BACKLOG (D5).
  - Ligar eventos assíncronos à transação que os originou (ex.: `CHARGE_PAID` minutos depois do `pay`): cada evento é
    uma transação nova, com o próprio id; a ligação continua pelo id do pedido/reserva.

## Requisitos

- [x] R1 — **Id próprio em todos os 13 serviços** (D1): classes `config/correlation` copiadas em cada serviço
  (projetos independentes, como o `PublicId`): `CorrelationId` (formato, geração, MDC), `CorrelationIdFilter`
  (entrada), `CorrelationIdInterceptor` (saída) e `CorrelationIdConfig`. Formato: 32 caracteres hexadecimais
  minúsculos (UUID v4 sem hífens). Chave do MDC `correlationId`; `logging.pattern.level` de todos os serviços com
  `[%X{correlationId}]` no lugar do `[%X{traceId}/%X{spanId}]` do Sleuth.
- [x] R2 — **Entrada:** cada serviço lê o `X-Correlation-Id` da requisição (válido: 32 hexadecimais ou UUID,
  normalizado) ou gera um novo; o id fica no MDC durante a requisição e é limpo no fim (threads do Tomcat reutilizadas).
- [x] R3 — **ROUTER, borda:** aceita o id do cliente quando válido (D2), senão gera; repassa ao serviço o header
  normalizado (o do cliente, se inválido, não segue); escreve `X-Correlation-Id` em **toda** resposta: repassada,
  recusada pelo próprio ROUTER (`500xx`), erro do Zuul, preflight do CORS e o atalho do `/admin`. Os serviços não
  devolvem o header (só a borda), para não duplicar.
- [x] R4 — **CORS:** `X-Correlation-Id` em `Access-Control-Allow-Headers` e `Access-Control-Expose-Headers` do ROUTER.
- [x] R5 — **Saída:** toda chamada HTTP que um serviço faz para a plataforma leva o id atual: `RestTemplate` montados
  pelo `RestTemplateBuilder` (via `RestTemplateCustomizer`: `RouterClient`, `InternalTokenProvider`,
  `SimulatorConnector`, `PlatformNotifier`/`PlatformTokenProvider` do simulador), o `RestTemplate` do ROUTER
  (status check e `check_token`) e o `RulesService` do POSTAL-CODE. Chamadas a terceiros fora da plataforma (ViaCEP)
  não recebem o header.
- [x] R6 — **Threads e jobs:** tarefas entregues a executores (`OrderNotifier` do PAYMENT, `PartnerEventForwarder` do
  PARTNER-INTEGRATION, `PlatformNotifier` do simulador) levam o id de quem as criou; cada rodada de job `@Scheduled`
  (ORDER, PAYMENT, PARTNER-INTEGRATION, simulador) ganha um id novo, que segue nas chamadas que ela fizer.
- [x] R7 — **PARTNER-SIMULATOR (D3):** entra no mesmo mecanismo (entrada, saída, threads, jobs, log), sem o Sleuth.
- [x] R8 — **Linha de acesso no ROUTER (D6):** uma linha `INFO` por requisição, no fim: método, path (sem query
  string), status, duração (ms) e Access-Code, com o correlation-id no prefixo do log. Sem token, `Authorization`,
  corpo nem dado pessoal. Desligável por `router.access-log.enabled`.
- [x] R9 — **Documentação:** seção "Como rastrear uma transação" no README, READMEs do ROUTER e do simulador,
  `AGENTS.md` (regra para serviço novo: copiar `config/correlation`), skill `new-service`, ESTADO-ATUAL, ROADMAP
  (RF013), CASOS-DE-USO (caso do operador/suporte), BACKLOG (frontends), collection Bruno.

## Contratos

- **Header `X-Correlation-Id`:**
  - resposta do ROUTER: em todas, ex. `X-Correlation-Id: 6b18966f0dab4c155197cebaab63cd55`;
  - requisição ao ROUTER (opcional): 32 hexadecimais ou UUID; volta normalizado (minúsculo, sem hífens); inválido é
    trocado por um novo;
  - entre serviços: sempre presente nas chamadas pela plataforma.
- Nenhum corpo de resposta muda (D4); nenhum código de erro novo.
- **Propriedades:** `logging.pattern.level=[%X{correlationId}] %-5p [%t] %C{2} - %m%n` nos 13 serviços (CRLF
  preservado); `router.access-log.enabled=true` no ROUTER. As propriedades do Sleuth ficam como estão (fora do escopo).
- **Collection Bruno:** asserts do `X-Correlation-Id` (presente, 32 hexadecimais; o enviado volta igual; o UUID volta
  normalizado; o inválido é trocado; presente também numa recusa `500xx`).

## Plano

1. Modelo no `cinegate-users`: `config/correlation` (4 classes) + testes (formato, filtro com MDC limpo no fim,
   interceptor, `propagate`/`runAsNew`).
2. Cópia para os outros 12 serviços (pacote de cada um) + testes; registro do filtro e do `RestTemplateCustomizer`.
3. ROUTER: filtro de borda (aceita/gera, repassa ao Zuul pelo request, header em toda resposta, linha de acesso),
   interceptor no `RestTemplate` do status check/`check_token`, CORS; testes de fluxo (repasse, recusa `500xx`,
   preflight, linha de acesso sem token).
4. Chamadas fora do builder (POSTAL-CODE `RulesService`), executores e jobs (R6).
5. `logging.pattern.level` nos 13 `application.properties`.
6. `./mvnw clean package`; no ar: compra completa com um `X-Correlation-Id` enviado e `grep` do id em `~/logs`;
   collection Bruno completa.
7. Documentação (R9), Postman regenerada.

## Critérios de aceite

- [x] Testes unitários e de fluxo do ROUTER: id do cliente válido/UUID/inválido, header em repasse, recusa `500xx` e
  erro do Zuul, CORS, linha de acesso sem token.
- [x] Testes do mecanismo em cada serviço (formato, filtro, interceptor, threads).
- [x] `./mvnw clean package` verde.
- [x] No ar: uma compra completa encontrada por um único id em todos os serviços que participaram.
- [x] Collection Bruno completa sem falhas e Postman regenerada.

## Decisões (aprovadas pelo usuário em 2026-12-08)

- **D1 — Qual id.** **Mecanismo próprio, independente do Sleuth e do Zipkin** (decisão do usuário: eles provavelmente
  serão removidos). A proposta original, usar o `traceId` do Sleuth, foi descartada.
- **D2 — Id enviado pelo cliente.** **Aceitar se válido** (32 hexadecimais ou UUID), senão gerar.
- **D3 — PARTNER-SIMULATOR.** **Entra no mecanismo.**
- **D4 — Corpo de erro.** **Só o header**; nenhum contrato muda.
- **D5 — Frontends.** **Fora, no BACKLOG** (mostrar "código para o suporte" nas telas de erro).
- **D6 — Linha de acesso no ROUTER.** **Sim**, sem token nem dado pessoal.
- **D7 — Prioridade.** **0**, junto da 038/039.

## Riscos e decisões

| Data | Decisão / risco | Motivo |
|---|---|---|
| 2026-12-08 | Risco: um cliente pode reutilizar o mesmo `X-Correlation-Id` em várias requisições (logs misturados) | O id é só para rastreio, não dá acesso a nada; a linha de acesso do ROUTER separa as requisições pelo horário e pelo path |
| 2026-12-08 | O ROUTER registra também as próprias chamadas internas (status check e `check_token`, que passam por ele) com o mesmo id | Não é ruído: mostra cada passo da transação e o tempo de cada um; a linha é desligável (`router.access-log.enabled`) |
| 2026-12-08 | Os serviços não devolvem o header; só o ROUTER (a borda) | Evita header duplicado na resposta repassada pelo Zuul |
| 2026-12-08 | Nas propriedades, o `[%X{traceId}/%X{spanId}]` do Sleuth saiu do `logging.pattern.level` (substituído por `[%X{correlationId}]`); o resto da configuração do Sleuth ficou | O usuário decidiu que Sleuth/Zipkin devem sair do projeto (BACKLOG); o log passa a depender só do id próprio |
| 2026-12-08 | Risco: amostragem 100% e linha de acesso aumentam o volume de log | Demonstração local; em produção, a 007 ajusta a amostragem e o coletor |

## Registro de execução

| Data | O que foi feito | Verificação |
|---|---|---|
| 2026-12-08 | Levantamento: Sleuth em 12 serviços (sem no simulador); `traceId128` só no ROUTER, DISCOVERY, AUTHORIZATOR, RULES e POSTAL-CODE; logs com `[traceId/spanId]`; nos logs da collection, o trace `6b18966f0dab8c155197cebaab63cd55` aparece no ORDER, no AUTHORIZATOR e no PARTNER-INTEGRATION; nenhuma resposta traz o id | Spec em rascunho |
| 2026-12-08 | R1–R2, R5–R7: `config/correlation` (`CorrelationId`, `CorrelationIdFilter`, `CorrelationIdInterceptor`, `CorrelationIdConfig` com `RestTemplateCustomizer`) nos 12 serviços + simulador, com testes; jobs (`OrderReconciliationJob`, `PixExpirationJob`, `SimulatedPixSettler`, `PartnerEventForwardJob`, `ReservationExpirationJob`) com `CorrelationId.runAsNew`; executores (`OrderNotifier`, `PartnerEventForwarder`, `PlatformNotifier`) com `CorrelationId.propagate`; `RulesService` do POSTAL-CODE com o interceptor (o `AddressClient` do ViaCEP, não); `logging.pattern.level=[%X{correlationId}] ...` nos 13 `application.properties` (CRLF preservado) | `CorrelationIdTest` (7) e `CorrelationIdFilterTest` (4) em cada serviço |
| 2026-12-08 | R3–R4, R8 no ROUTER: `CorrelationIdEdgeFilter` (primeiro filtro; aceita/gera, request com o header normalizado para o Zuul, header em toda resposta, linha de acesso), `CorrelationIdConfig`, interceptor no `RestTemplate` do status check/`check_token`, CORS (permite e expõe, ordem logo depois do id), `router.access-log.enabled` | `CorrelationIdEdgeFilterTest` (7: id válido/UUID/ausente/inválido, recusa, linha de acesso sem token/CPF/query, Access-Code forjado, desligar), `CorsFilterTest`: ROUTER 115 testes; `./mvnw clean package`: 1010 testes, BUILD SUCCESS |
| 2026-12-08 | No ar (plataforma reiniciada): `X-Correlation-Id` em 401, 404, preflight do CORS (com `Allow-Headers`) e `/admin`; UUID do cliente volta normalizado; `pay` de uma compra da collection (`82a4bb02...`): ROUTER (8 linhas de acesso: status check, `check_token`, PARTNER-INTEGRATION, cobrança), simulador ("Charge ... requested") e ORDER ("waiting for the payment") com o mesmo id; evento assíncrono (`e474f268...`): rodada do job do simulador → aviso em segundo plano → ROUTER → PARTNER-INTEGRATION → repasse em segundo plano → ROUTER → ORDER ("canceled by the partner"), um único id | `grep` em `~/logs/CINEGATE-*`; Bruno `24 Correlation Id`: 4 requisições / 4 asserts, 0 falhas |
| 2026-12-08 | Docs: README ("Como rastrear uma transação"), READMEs do ROUTER e do simulador, `AGENTS.md` (regra do correlation-id), skill `new-service`, ESTADO-ATUAL, ROADMAP (RF013), CASOS-DE-USO (UC-0069; preparação com o usuário do operador, que tinha ficado com a credencial antiga na 039), BACKLOG (id nas telas de erro; remover Sleuth/Zipkin), ATUALIZACOES-PENDENTES (CI1); Postman regenerada (356 requisições) | — |
| 2026-12-08 | Collection Bruno completa com a spec 040 no ar (pastas 01–23; a 24, criada durante a rodada, foi rodada à parte) | 352 requisições / 755 asserts + 4 / 4 (pasta 24) = 356 / 759, 0 falhas |
