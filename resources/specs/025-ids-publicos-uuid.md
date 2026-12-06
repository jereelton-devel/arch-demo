# 025 — Ids públicos (UUID) fora do banco de cada serviço

- **Status:** concluída
- **Data:** 2026-12-06
- **Origem:** RF011 / IMPL015/033 (segurança); achado do usuário em 2026-12-06
- **Serviços afetados:** CINEGATE-USERS, CINEGATE-AUTHORIZATOR, CINEGATE-ROUTER, CINEGATE-USER-ADDRESSES,
  CINEGATE-MAILER, CINEGATE-PARTNER-INTEGRATION, CINEGATE-ORDER, CINEGATE-PAYMENT, CINEGATE-INVOICE
- **Depende de:** nenhuma

## Contexto

As APIs expõem os ids sequenciais (`AUTO_INCREMENT`) dos registros: em rotas (`/users/{id}`, `/orders/{id}`...), em
respostas, nas referências guardadas por outros serviços (`orders.userId`, `payments.orderId`), no principal do token do
usuário (`customer:{userId}`) e no `X-Customer-Id`. O acesso a dado alheio já é barrado (pedido de outro usuário → 404),
mas o id sequencial revela o volume de usuários e de vendas, facilita a enumeração e aparece em logs, e-mails e links.
Quanto mais serviços e contratos existirem (auditoria 024, catálogo, onboarding, frontend), mais cara fica a troca.

## Escopo

- Dentro: toda entidade cujo id sai do banco do serviço ganha um **id público** UUID; rotas, respostas, corpos,
  headers, token e referências entre serviços passam a usar o id público.
- Fora:
  - ids que já são públicos por natureza: código do parceiro (`CINE-DEMO`), `reservationCode`, código do ingresso,
    número da nota, `eventId`, `orderKey` (Idempotency-Key);
  - PARTNER-SIMULATOR: representa o sistema externo do parceiro; os ids dele (sessão, reserva) são do parceiro e já
    são tratados como opacos pela plataforma (D3);
  - legados sem id de registro exposto ao cliente (RULES, POSTAL-CODE, tabela de Access-Code do ROUTER, clients e
    operadores do AUTHORIZATOR);
  - tabelas sem id exposto (verificações de e-mail, `personal_data_access_log`, eventos deduplicados): continuam só com
    o id interno.

## Requisitos

- [x] R1 — Entidades expostas ganham a coluna `publicId` `char(36)` (UUID v4, `UUID.randomUUID()`), única, não nula e
  imutável, gerada na criação. O `id` `bigint AUTO_INCREMENT` continua como chave primária e nas FKs internas.
- [x] R2 — O id interno **nunca** sai do banco do serviço: o campo JSON `id` das respostas passa a ser o id público, e
  as rotas usam `{id:<UUID>}` (padrão `PublicId.PATTERN` em cada serviço; o status check continua sem conflito).
- [x] R3 — Referências entre serviços guardam e enviam o id público (`userId`, `orderId`, `partnerId`, `paymentId`,
  `addressId`, `invoiceId`): colunas `char(36)`, DTOs `String`.
- [x] R4 — Usuário (spec 015): o principal do token passa a `customer:{publicId}`, a credencial do AUTHORIZATOR guarda o
  id público e o ROUTER injeta o id público no `X-Customer-Id` (validado como UUID).
- [x] R5 — Testes de fluxo e unitários atualizados; Bruno e Postman sem asserts que dependam de id numérico.
- [x] R6 — `database.sql` de cada serviço, README dos serviços, `AGENTS.md` (regra para código novo) e baseline
  atualizados.

## Contratos

- Mudança de contrato **sem versão nova** (mesmo critério da spec 023: plataforma de demonstração, sem consumidor
  externo em produção): todo campo de id exposto troca de número para texto UUID.
- Rotas: `{id:[0-9]+}` → `{id:` + `PublicId.PATTERN` + `}`; `/internal/customers/{userId}` idem.
- Banco: `publicId char(36) not null` + `UNIQUE KEY uk_<tabela>_public_id`; colunas de referência a outro serviço
  `bigint` → `char(36)`. Bancos locais recriados (`down -v`, autorizado pelo usuário em 2026-12-06).

## Plano

1. USERS (dono do usuário): `publicId`, rotas, conta, clients (MAILER, USER-ADDRESSES, AUTHORIZATOR), identidade da nota.
2. AUTHORIZATOR (credencial e principal) e ROUTER (`X-Customer-Id`).
3. USER-ADDRESSES e MAILER.
4. PARTNER-INTEGRATION (parceiro).
5. ORDER, PAYMENT e INVOICE.
6. Bruno/Postman, documentação, `down -v`, plataforma no ar e collection completa.

## Critérios de aceite

- [x] Nenhuma resposta, rota, header ou token expõe id `AUTO_INCREMENT` (revisão dos DTOs e testes de fluxo).
- [x] Testes unitários e de fluxo atualizados; `./mvnw clean package` verde.
- [x] Collection Bruno completa sem falhas após `down -v`, e repetida sem `down -v`; Postman regenerada.

## Riscos e decisões

| Data | Decisão / risco | Motivo |
|---|---|---|
| 2026-12-06 | D1: o id público circula **também entre serviços** (colunas de referência, rotas `/internal/`, token, `X-Customer-Id`) | decisão do usuário: o banco de cada serviço é privado; entre serviços só API ou eventos |
| 2026-12-06 | D2: bancos locais recriados com `down -v`, sem migração de dados | decisão do usuário: dados de demonstração |
| 2026-12-06 | D3: PARTNER-SIMULATOR fora | decisão do usuário: ids do sistema do parceiro, opacos para a plataforma |
| 2026-12-06 | Jobs internos (PIX do PAYMENT, encaminhamento de eventos do PARTNER-INTEGRATION) continuam com o id interno | o id é lido e usado dentro do próprio serviço, sem sair do banco; a rota de demonstração `simulate-pix` usa o id público |
| 2026-12-06 | E-mails, descrição padrão da nota e logs citam o id público do pedido (antes "pedido 3") | o número sequencial revelava o volume de vendas; um número de pedido curto para o cliente fica para o BACKLOG se for desejado |
| 2026-12-06 | Coluna na própria tabela em vez de tabela de de-para; UUID v4 em `char(36)` | busca direta por índice único, sem tabela de mapeamento a manter; v4 não exige dependência nova (stack congelada) e não revela horário |

## Registro de execução

| Data | O que foi feito | Verificação |
|---|---|---|
| 2026-12-06 | USERS, AUTHORIZATOR, ROUTER, USER-ADDRESSES, MAILER, PARTNER-INTEGRATION: `publicId`, rotas UUID, referências `char(36)`, token `customer:{publicId}`, `X-Customer-Id` UUID | testes de cada módulo verdes |
| 2026-12-06 | ORDER, PAYMENT, INVOICE: `publicId`, ids tipados (`UserId`, `PartnerId`, `PaymentId`, `OrderId`) com UUID, rotas internas e callbacks com o id público, DDL | ORDER 133, PAYMENT 51, INVOICE 40 testes verdes |
| 2026-12-06 | Bruno: 41 requisições sem id numérico fixo (`partnerId`/`userId` como texto `{{var}}`, parceiro/nota inexistentes com UUID zerado); Postman regenerada; AGENTS (regra "Ids públicos"), skill `new-service`, baseline, READMEs dos 9 serviços | `./mvnw clean package`: BUILD SUCCESS, 659 testes; `down -v` + `start-all.sh` + collection completa: 250 requisições / 464 asserts / 0 falhas; repetida sem `down -v`: 250 / 464 / 0 |
