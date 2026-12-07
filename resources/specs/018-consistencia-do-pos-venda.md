# 018 — Consistência do pós-venda

- **Status:** concluída (aprovada em 2026-12-06 com D1–D5; implementada em 2026-12-06)
- **Data:** 2026-12-06
- **Origem:** IMPL009 (planning-0001); itens do `BACKLOG.md` reservados para a 018 ("MAILER: gravar como `FAILED`
  também falhas que não sejam `MailException`", "Pedido `PAID` sem a nota do parceiro", "Cancelar a nota fiscal no
  estorno") e a regra do `AGENTS.md` de jobs `@Scheduled` prontos para várias réplicas; revista depois da spec 026
- **Serviços afetados:** CINEGATE-ORDER, CINEGATE-MAILER, CINEGATE-PARTNER-INTEGRATION, CINEGATE-PARTNER-SIMULATOR
- **Depende de:** 026 (concluída)

## Contexto

Com a spec 026, o parceiro cobra o ingresso e emite a nota; a plataforma pede a cobrança, acompanha os eventos e
envia os ingressos por e-mail. A venda em si está consistente (testes de fluxo + Bruno), mas o que acontece **depois**
do `PAID` ainda tem pontas soltas:

1. **E-mail de ingressos que não saiu.** Se o MAILER falha, o pedido fica `PAID` com `ticketsSent=false`, e só um
   evento repetido do parceiro tenta de novo (`OrderSettlement.completePaid`). A reconciliação não reenvia: o cliente
   pagou e pode nunca receber os ingressos.
2. **Falha de envio sem histórico.** O MAILER só grava `FAILED` quando o erro é `MailException`; qualquer outra
   exceção no envio responde `500`/`4099` sem deixar registro (BACKLOG, spec 002 fase 0).
3. **Pedido pago sem a nota do parceiro.** A nota chega no `CHARGE_PAID` ou depois, em `INVOICE_ISSUED`. Se esse
   evento se perde, o pedido fica sem `invoiceNumber` para sempre, e ninguém fica sabendo.
4. **Nota do parceiro × estorno.** Quando o ingresso é estornado (sessão cancelada, pagamento tardio), a nota emitida
   pelo parceiro precisa ser cancelada por ele, que é o emissor. Hoje a plataforma não sabe se isso aconteceu; o dado
   importa para o cliente (a nota dele) e para o faturamento futuro (spec 030: ingresso estornado não gera taxa).
5. **Jobs em várias réplicas.** `OrderReconciliationJob` e `PartnerEventForwardJob` rodam em toda instância. Com duas
   réplicas, a mesma rodada roda duas vezes ao mesmo tempo: pedidos de estorno e repasses duplicados (idempotentes no
   destino, mas com conflitos `@Version` e ruído), e o reenvio do e-mail do item 1 poderia mandar os ingressos duas
   vezes.

Resultado esperado: depois do `PAID`, todo pedido termina com ingressos enviados (ou com a falha visível), com a nota
do parceiro (ou com a falta dela marcada), com a nota cancelada quando estornado, e os jobs rodam uma vez por rodada,
qualquer que seja o número de réplicas.

## Escopo

- Dentro:
  - MAILER: toda falha de envio grava `FAILED` (R1).
  - ORDER: reconciliação reenvia o e-mail de ingressos, com limite de tentativas (R2).
  - ORDER: reconciliação busca a nota do parceiro que não chegou e marca a nota atrasada (R3).
  - Simulador, PARTNER-INTEGRATION e ORDER: cancelamento da nota pelo parceiro no estorno, evento
    `INVOICE_CANCELED` (R4).
  - ORDER e PARTNER-INTEGRATION: bloqueio distribuído dos jobs por tabela no banco do serviço (R5).
- Fora (BACKLOG):
  - Avisar o parceiro da nota atrasada (não há canal plataforma → parceiro para isso; entra com o portal do
    parceiro, spec 032, ou com os relatórios, spec 011). Aqui a falta fica marcada no pedido e no log.
  - Idempotency key no estorno junto à adquirente: desde a 026 só vale para o modo `PLATFORM`; continua no BACKLOG.
  - Jobs do CINEGATE-PAYMENT (`PixExpirationJob`, `SimulatedPixSettler`): o PAYMENT está fora do fluxo de compra e
    mantido sem mudança (026, D9); o bloqueio entra quando ele voltar ao fluxo (modo `PLATFORM`).
  - Job do simulador (`ReservationExpirationJob`): o simulador faz o papel de um sistema externo de instância única.
  - Reenvio manual de um e-mail `FAILED` pelo operador.

## Requisitos

- [x] R1 — **MAILER grava toda falha de envio.** Em `MessageService.send`, qualquer `RuntimeException` no envio (não só
  `MailException`) grava a mensagem `FAILED` com `errorMessage` (truncado em 500) e responde `502`/`4004` com o id da
  mensagem, como a falha de SMTP (antes: `500`/`4099` sem registro). A falha ao buscar o usuário (antes do envio) continua como está (sem registro: não há
  destinatário).
- [x] R2 — **Reenvio do e-mail de ingressos.** A reconciliação do ORDER pega os pedidos `PAID` com `ticketsSent=false`
  parados há mais de `order.tickets-mail.retry-after-seconds` e chama `completePaid`. Cada tentativa conta em
  `ticketsMailAttempts`; ao atingir `order.tickets-mail.max-attempts`, o pedido para de ser tentado e o ORDER registra
  `log.error` com o id público do pedido (sem e-mail no log). O pedido continua `PAID` (o ingresso é válido; o e-mail
  é só a entrega). A resposta do pedido já mostra `ticketsSent`.
- [x] R3 — **Nota do parceiro que não chegou.** A reconciliação pega os pedidos `PAID` sem `invoiceNumber`, pagos há
  mais de `order.invoice.check-after-seconds` e não consultados nos últimos `order.invoice.check-interval-seconds`
  (`invoiceCheckedAt`), e lê a cobrança no parceiro (`PartnerIntegrationClient.charge`, que já traz
  `invoiceNumber`). Se veio, anexa (`attachInvoice`). Se não veio e o pagamento passou de
  `order.invoice.max-wait-seconds`, marca `invoiceOverdueAt` (uma vez, com `log.warn`) e para de consultar. A resposta
  do pedido ganha `invoiceOverdue` (boolean). Um `INVOICE_ISSUED` que chegue depois ainda anexa a nota (e limpa a
  marca).
- [x] R4 — **Nota cancelada no estorno.**
  - Simulador: ao estornar uma cobrança com nota (`ChargeEntity.refund`), cancela a nota (`invoiceCanceledAt`) na
    mesma transação e publica `INVOICE_CANCELED` depois do `CHARGE_REFUNDED`. Nota emitida para uma cobrança já
    estornada (`issueInvoice` em `REFUNDED`) nasce cancelada e publica `INVOICE_ISSUED` + `INVOICE_CANCELED`. O
    `ChargeDto` passa a trazer `invoiceCanceledAt`.
  - PARTNER-INTEGRATION: aceita e repassa `INVOICE_CANCELED` (mesma validação HMAC, deduplicação por
    `partnerId`+`eventId`, exige `charge.chargeId` e `charge.invoiceNumber`); `Charge` / `ChargeDto` levam `invoiceCanceledAt`.
  - ORDER: `INVOICE_CANCELED` grava `invoiceCanceledAt` no pedido se o número bater com o `invoiceNumber` dele
    (número diferente ou pedido sem nota → evento aceito e ignorado, com `log.warn`); idempotente. A reconciliação
    pega os pedidos `REFUNDED` com nota e sem `invoiceCanceledAt` (mesmo intervalo e prazo do R3, com
    `invoiceCheckedAt`) e lê a cobrança; passado o prazo, marca `invoiceOverdueAt`. A resposta do pedido ganha
    `invoiceCanceledAt`.
- [x] R5 — **Bloqueio distribuído dos jobs.** Classe `JobLock` (em `job/`, copiada em cada serviço que tem job, como
  `PublicId`) sobre a tabela `scheduled_locks` do banco do próprio serviço, com o relógio **do banco**
  (`UTC_TIMESTAMP(3)`) para não depender do relógio de cada réplica (a tabela é mapeada por `ScheduledLockEntity` só
  para o `ddl-auto=update` criá-la nos bancos existentes):
  - `tryLock(name, ttl)`: garante a linha (`INSERT IGNORE`) e tenta `UPDATE ... SET lockedUntil = now + ttl,
    lockedBy = <instância> WHERE name = ? AND lockedUntil <= now`; adquiriu se 1 linha mudou.
  - `unlock(name)`: `lockedUntil = max(now, lockedAt + min-hold)` só se `lockedBy` for a própria instância; o
    tempo mínimo (`<serviço>.job-lock.min-hold-seconds`, padrão 50 com o intervalo de 60 s) impede que outra réplica
    rode a mesma rodada logo em seguida, de modo que o conjunto das réplicas roda cerca de uma vez por intervalo.
  - O TTL (`<serviço>.job-lock.ttl-seconds`, padrão 300) cobre uma réplica que morre segurando o bloqueio.
  - `OrderReconciliationJob.run` e `PartnerEventForwardJob.run` só executam com o bloqueio; sem ele, a rodada é pulada
    (`log.debug`). Falha ao acessar a tabela = rodada pulada com `log.warn` (nunca roda sem bloqueio).
  - `<serviço>.job-lock.enabled=true` por padrão; `false` só para testes.

## Contratos

- **ORDER, resposta do pedido** (`GET /huntercodexs/api/v1/cinegate/orders/{id}` e demais que devolvem o pedido):
  campos novos `invoiceOverdue` (boolean) e `invoiceCanceledAt` (UTC, `null` se não cancelada). Sem mudança de rota,
  de corpo de requisição nem de código de erro.
- **Evento do parceiro novo** `INVOICE_CANCELED` (parceiro → ROUTER → PARTNER-INTEGRATION → ORDER, contrato da 026):
  mesmo formato do `INVOICE_ISSUED` (código da reserva e o objeto `charge` com `chargeId` e `invoiceNumber`), sem
  campo pessoal. Validação: falta de `charge.chargeId`/`charge.invoiceNumber` → `8009` no PARTNER-INTEGRATION e
  `5017` no ORDER, como na 026.
- **Simulador:** `ChargeDto` e a consulta `GET .../reservations/{code}/charge` ganham `invoiceCanceledAt`. Sem
  controle de demonstração novo (o cancelamento acontece no estorno, já disparado pelos cenários).
- **Sem rota Zuul nova** (o evento entra pela rota `/partners/events` existente; o repasse ao ORDER pela
  `/internal/partner-events` existente).
- **Banco** (`ddl-auto=update` cria as colunas e a tabela nos bancos existentes; o `database.sql` de referência é
  atualizado):
  - `cinegate_order.orders`: `ticketsMailAttempts int not null default 0`, `invoiceCheckedAt datetime null`,
    `invoiceOverdueAt datetime null`, `invoiceCanceledAt datetime null`.
  - `cinegate_order.scheduled_locks` e `cinegate_partner_integration.scheduled_locks`: `name varchar(64)` PK,
    `lockedUntil datetime(3) not null`, `lockedAt datetime(3) not null`, `lockedBy varchar(255) not null`.
  - `cinegate_partner_simulator.charges`: `invoiceCanceledAt datetime null`.
- **Propriedades novas** (com default de demonstração):
  - ORDER: `order.tickets-mail.retry-after-seconds=${ORDER_TICKETS_MAIL_RETRY_AFTER_SECONDS:60}`,
    `order.tickets-mail.max-attempts=${ORDER_TICKETS_MAIL_MAX_ATTEMPTS:10}`,
    `order.invoice.check-after-seconds=${ORDER_INVOICE_CHECK_AFTER_SECONDS:300}`,
    `order.invoice.check-interval-seconds=${ORDER_INVOICE_CHECK_INTERVAL_SECONDS:600}`,
    `order.invoice.max-wait-seconds=${ORDER_INVOICE_MAX_WAIT_SECONDS:86400}`,
    `order.job-lock.enabled`, `order.job-lock.ttl-seconds=300`, `order.job-lock.min-hold-seconds=50` (variáveis
    `ORDER_JOB_LOCK_*`).
  - PARTNER-INTEGRATION: `partner.job-lock.enabled`, `partner.job-lock.ttl-seconds=300`,
    `partner.job-lock.min-hold-seconds=50` (variáveis `PARTNER_JOB_LOCK_*`).

## Plano

1. **MAILER (R1):** `catch (RuntimeException e)` no envio; teste de fluxo com `JavaMailSender` lançando uma exceção
   que não é `MailException` → `502`/`4099` e mensagem `FAILED` gravada.
2. **Simulador (R4):** `invoiceCanceledAt` em `ChargeEntity`, cancelamento no `refund` e no `issueInvoice` de cobrança
   estornada, evento `INVOICE_CANCELED`; testes em `ChargeServiceTest`/`ChargeFlowTest`.
3. **PARTNER-INTEGRATION (R4):** tipo de evento, validação, repasse e `invoiceCanceledAt` na cobrança; testes em
   `PartnerEventFlowTest`, `PartnerEventForwarderTest`, `SimulatorConnectorTest`.
4. **ORDER, nota (R3, R4):** colunas, `OrderEntity` (`markInvoiceChecked`, `markInvoiceOverdue`, `cancelInvoice`),
   `INVOICE_CANCELED` no `OrderEventService`, consultas novas no repositório, passos novos na reconciliação, campos
   na resposta; testes em `OrderEntityTest`, `OrderEventServiceTest`, `OrderReconciliationJobTest`,
   `InternalOrderFlowTest`, `OrderFlowTest`.
5. **ORDER, e-mail (R2):** `ticketsMailAttempts`, passo de reenvio na reconciliação com limite; testes em
   `OrderReconciliationJobTest` (reenvia, para no limite, não reenvia pedido já enviado).
6. **Bloqueio (R5):** `JobLock` + DDL no ORDER e no PARTNER-INTEGRATION; jobs condicionados ao bloqueio; testes
   unitários de `JobLock` com `JdbcTemplate` mockado (SQL e parâmetros, adquiriu / não adquiriu / erro) e dos jobs
   (sem bloqueio não executa; com bloqueio executa e libera, inclusive após exceção).
7. **Bruno:** asserts novos em `14 Partner Events` (pedido `REFUNDED` por sessão cancelada → `invoiceCanceledAt`
   preenchido, depois do evento) e em `20 Concurrency and Time/06 Late Payment Refunded` (cobrança estornada no
   parceiro com a nota cancelada, se houver); `invoiceOverdue=false` nos pedidos pagos da pasta 09. Postman
   regenerada.
8. **Verificação e docs:** `./mvnw clean package`; plataforma reiniciada (sem `down -v`: `ddl-auto=update` cria o
   que falta) e collection completa; depois `down -v` e de novo. READMEs (ORDER, MAILER, PARTNER-INTEGRATION,
   simulador), `ESTADO-ATUAL.md`, `ROADMAP.md`, matriz (CP3, PA3, CP8 e item novo "pós-venda"), BACKLOG (itens
   resolvidos e os que ficam fora), `ATUALIZACOES-PENDENTES.md` (evento `INVOICE_CANCELED`, tabela de bloqueio).

## Critérios de aceite

- [x] Testes unitários (JUnit 4 + Mockito) de `JobLock`, `OrderEntity`, `ChargeEntity` e dos services/jobs.
- [x] Testes de fluxo cobrindo `INVOICE_CANCELED` (aceito, número diferente ignorado, dados faltando → `8009`/`5017`,
  duplicado), os campos novos da resposta do pedido e a falha de envio do MAILER (`4004` com registro).
- [x] Teste que falha no código anterior para cada defeito: e-mail de ingressos nunca reenviado pela reconciliação
  (R2, `ticketsEmailThatFailedIsSentAgain`) e falha que não é `MailException` sem histórico (R1,
  `nonMailFailureIsRecordedAndAnsweredAsBadGateway`, que substitui `nonMailFailureIsUnknownWithoutHistory`).
- [x] `./mvnw clean package` verde.
- [x] Collection Bruno completa sem falhas, sem `down -v` e depois com `down -v`; Postman regenerada.

## Riscos e decisões

| Data | Decisão / risco | Motivo |
|---|---|---|
| 2026-12-06 | **D1 — Bloqueio próprio por tabela, sem ShedLock** (a aprovar) | O ShedLock é a opção pronta, mas a compatibilidade da versão com Spring 5.0 / Boot 2.0.1 não foi confirmada (o build é offline) e a regra "negócio antes da técnica" pede evitar dependência nova. O bloqueio é ~60 linhas sobre `JdbcTemplate`, testável sem banco. Na spec 004 (upgrade), pode ser trocado pelo ShedLock |
| 2026-12-06 | **D2 — Relógio do banco no bloqueio** (a aprovar) | Réplicas em máquinas diferentes podem ter relógios defasados; comparar `lockedUntil` com o relógio de cada uma permitiria duas execuções. Com `UTC_TIMESTAMP(3)` todas usam o mesmo relógio |
| 2026-12-06 | **D3 — Nota atrasada só marcada, sem aviso ao parceiro** (a aprovar) | Não existe canal plataforma → parceiro para pendências; criar um agora seria contrato novo sem consumidor. A marca (`invoiceOverdue`) fica pronta para o portal (032) e relatórios (011) |
| 2026-12-06 | **D4 — `INVOICE_CANCELED` como evento separado** (a aprovar) | Um campo no `CHARGE_REFUNDED` não cobriria a nota cancelada depois do estorno nem a nota emitida para cobrança já estornada. Um evento por fato segue o padrão da 026 (`INVOICE_ISSUED`) |
| 2026-12-06 | **D5 — PAYMENT e simulador fora do bloqueio** (a aprovar) | PAYMENT fora do fluxo e sem mudança (026, D9); simulador = sistema externo de instância única. Registrados no BACKLOG |
| 2026-12-06 | Risco: e-mail de ingressos em dobro | Se o MAILER enviar mas a resposta se perder, o ORDER reenvia. Aceito: o reenvio do mesmo ingresso não tem efeito colateral para o cliente; idempotência no MAILER fica no BACKLOG |
| 2026-12-06 | Aprovada com D1–D5 | — |
| 2026-12-06 | R1: a falha que não é `MailException` responde `502`/`4004` (a da falha de envio), não `4099` como dizia o rascunho | O `4099` é o erro desconhecido (500); a falha de envio já tinha código próprio, e a mensagem continua igual |
| 2026-12-06 | Bloqueio com tempo mínimo (`min-hold-seconds`) além do TTL | Sem ele, ao liberar no fim da rodada, outra réplica com o agendamento defasado rodaria a mesma rodada logo depois: as rodadas não seriam simultâneas, mas seriam N por intervalo |
| 2026-12-06 | Defeito achado só na subida: a consulta JPQL `findInvoicePending` usava `OrderEntity`, mas a entidade se chama `orders` (`@Entity(name = "orders")`); o ORDER não subia | Os testes não usam banco (política do projeto), então a validação das consultas do Spring Data só acontece com o Hibernate real. Corrigido e verificado na subida + Bruno |
| 2026-12-06 | Cenário Bruno 20/06: o pagamento tardio passa a emitir a nota (`issueInvoice: true`) | Torna determinístico o `INVOICE_CANCELED` (cobrança tardia estornada com nota); o pedido continua sem nota (a cobrança tardia não o completa) |
| 2026-12-06 | R2 (reenvio do e-mail) verificado só por testes | Simular a queda do MAILER na Bruno exigiria derrubar o Mailpit no meio da collection; fica coberto por `OrderReconciliationJobTest` |
| 2026-12-06 | Risco: carga da consulta de nota | Pedidos sem nota consultam o parceiro a cada `check-interval-seconds` até `max-wait-seconds` (com os padrões, até ~144 consultas por pedido em 1 dia). Defaults ajustáveis por variável de ambiente |

## Registro de execução

| Data | O que foi feito | Verificação |
|---|---|---|
| 2026-12-06 | Rascunho escrito a partir do ROADMAP (ordem 2) e dos itens do BACKLOG reservados para a 018 | — |
| 2026-12-06 | Passo 1 — MAILER: toda exceção no envio grava `FAILED` (R1) | `MessageFlowTest` (teste do comportamento antigo trocado pelo novo) |
| 2026-12-06 | Passo 2 — simulador: `invoiceCanceledAt` na cobrança, nota cancelada no estorno e nota emitida para cobrança estornada nasce cancelada, evento `INVOICE_CANCELED` | `ChargeServiceTest` (+2), `ChargeFlowTest`; 118 testes |
| 2026-12-06 | Passo 3 — PARTNER-INTEGRATION: tipo `INVOICE_CANCELED` (exige `charge.invoiceNumber`, `8009`), `invoiceCanceledAt` na cobrança | `PartnerEventFlowTest` (+1 e caso inválido), `SimulatorConnectorTest` (+1) |
| 2026-12-06 | Passos 4 e 5 — ORDER: `INVOICE_CANCELED`, `invoiceOverdue`/`invoiceCanceledAt` na resposta, reconciliação da nota (R3/R4) e reenvio do e-mail com limite (R2); colunas novas | `OrderEntityTest` (+3), `OrderEventServiceTest` (+2), `OrderReconciliationJobTest` (+8), `InternalOrderFlowTest` (+1), `OrderFlowTest` |
| 2026-12-06 | Passo 6 — `JobLock` + `ScheduledLockEntity` + DDL no ORDER e no PARTNER-INTEGRATION; jobs só com o bloqueio | `JobLockTest` (7 em cada serviço), testes dos jobs (sem bloqueio não roda; libera após falha) |
| 2026-12-06 | Passo 7 — Bruno: asserts em 09 (`invoiceOverdue`), 14 (`invoiceCanceledAt` após a sessão cancelada) e 20/06 (cobrança tardia com nota → `INVOICE_CANCELED`; pedido sem nota); Postman regenerada (276 requests) | — |
| 2026-12-06 | Passo 8 — verificação | `./mvnw clean package` verde: **697 testes** (eram 664). Plataforma reiniciada **sem** `down -v` (o `ddl-auto` criou as colunas e as tabelas `scheduled_locks`): collection completa **276 requests, 584 asserts, 0 falhas**; depois `down -v` + subida: **276/584/0**. `scheduled_locks` com uma linha por job, `lockedUntil = lockedAt + 50 s` após cada rodada; pedido `REFUNDED` da pasta 14 com `invoiceCanceledAt`. Logs: só os erros das falhas injetadas pelos cenários |
