# PARTNER-SIMULATOR

> Simulação do sistema **externo** de um cinema parceiro (sessões, assentos, reservas, bilheteria).

## Objetivo
Permitir testar a integração com parceiros sem um cinema real. Representa um sistema de terceiros: porta fixa
(`:33010`), fora do Eureka e do ROUTER, com API própria (`/partner-simulator/api`) e header `X-Api-Key`.

Fica em `simulators/cinema/` junto com o site do cinema, o Cine Demo (`simulators/cinema/cine-demo`), e não tem
`cinegate` no nome, no pacote (`com.huntercodexs.partnersimulator`) nem no banco (spec 044). Build pelo POM raiz
(reactor e CI), mas é um projeto Maven independente (`./mvnw -f simulators/cinema/partner-simulator/pom.xml package`).
Log em `${PARTNER_SIMULATOR_LOG_DIR:~/logs}/PARTNER-SIMULATOR/`.

**Vários cinemas numa instância** (spec 036): cada `X-Api-Key` é um cinema (inquilino): `CINE-DEMO`
(`partner.code`/`partner.api-key`, São Paulo) e `CINE-CENTRO` (`partner.extra-tenants[0].*`, Rio de Janeiro). Cada
cinema tem bairro, cidade e estado na configuração (`partner.district`/`city`/`state` e
`partner.extra-tenants[n].district`/`city`/`state`, o mesmo endereço cadastrado para o parceiro no
PARTNER-INTEGRATION), mostrados no back-office. Sessões, reservas, cobranças,
back-office, falhas injetadas e eventos recentes são de cada cinema (o outro recebe `9001`); os eventos saem com o
token, o Access-Code e o segredo HMAC do cinema da sessão. Os jobs e o checkout público enxergam todos. Sessões antigas
(sem a coluna `tenant`) ficam do `CINE-DEMO`.

## Funcionalidades
- Sessões: `GET /showtimes`, `GET /showtimes/{id}` (tipos de ingresso `INTEIRA`, `MEIA_ESTUDANTE`, `MEIA_IDOSO`,
  `PCD`; mapa de assentos `AVAILABLE`/`RESERVED`/`SOLD`, incluindo `WHEELCHAIR`/`COMPANION`).
- Reservas: `POST /reservations` (com `Idempotency-Key`), `.../{code}/confirm`, `.../{code}/release`.
- Cobrança (spec 026): `POST /reservations/{code}/charge` (`{amount, method: PIX | CREDIT_CARD | DEBIT_CARD, expiresAt}`; uma por
  reserva, repetir devolve a mesma; prazo = menor entre o pedido e o fim da reserva), `GET .../charge` e
  `POST .../charge/refund`. O cartão é pago no checkout simulado (`checkoutUrl`) e o PIX pelo payload
  `PIX-PARTNER-SIM|chargeId|valor`. Pagar **vende os assentos** junto (atômico); recusar libera a reserva; a cobrança
  expira com a reserva (`CHARGE_EXPIRED` no lugar do `RESERVATION_EXPIRED`); nota emitida pelo parceiro (`NFP-...`),
  cancelada no estorno (`invoiceCanceledAt`, evento `INVOICE_CANCELED`, spec 018).
- Ações de bilheteria (demonstração): `POST /showtimes/{id}/box-office-sales`, `POST /showtimes/{id}/cancel`,
  `POST /reservations/{code}/box-office-release`.
- Eventos para a plataforma: webhook pelo ROUTER, com a credencial do parceiro (`client_credentials` +
  `PTN-CINE-DEMO`) e assinatura HMAC (`RESERVATION_EXPIRED`, `RESERVATION_RELEASED`, `SHOWTIME_CANCELED`,
  `SEATS_CHANGED` e, na spec 026, `CHARGE_PAID`, `CHARGE_REFUSED`, `CHARGE_EXPIRED`, `CHARGE_REFUNDED`,
  `INVOICE_ISSUED`, com o bloco `charge`: id, meio, valor, transação, pagamento e nota; nenhum dado pessoal; na spec
  018, `INVOICE_CANCELED`).
- **Checkout público** (spec 034), em `/partner-simulator/checkout` (sem `X-Api-Key`, sem falhas injetadas, ativo
  mesmo com os controles de demonstração desligados; o `chargeId` UUID é o "link de pagamento"). Usado pelo app
  **Cine Demo** (`simulators/cinema/cine-demo`, porta 4300):
  - `GET /charges/{chargeId}`: resumo (cinema, filme, sala, horário, assentos, valor, prazo, status, nota); sem
    código da reserva nem dado pessoal;
  - `POST /charges/{chargeId}/card-payments` (`{holder, number, expiry "MM/YY", cvv}`): valida (Luhn, validade, CVV;
    `9019`) e paga pelo **cartão de teste**: `4111 1111 1111 1111` aprovado com nota, `4000 0000 0000 0002` recusado,
    `4000 0000 0000 0010` aprovado sem nota, outro válido aprovado. Os dados do cartão **não são gravados nem
    registrados em log** (`toString` mascarado);
  - `GET /pix?code=`: a cobrança de um copia e cola (consultada pelo banco do cliente antes de pagar; código de outra
    cobrança `9021`). A antiga `POST /charges/{chargeId}/pix-payments` (banco dentro do cinema) saiu na spec 042.
- Débito pelo banco do cliente (spec 043): cobrança `DEBIT_CARD` com a mesma `checkoutUrl` do crédito e a rota
  `POST /partner-simulator/checkout/charges/{chargeId}/debit-payments` (`{holder, number, expiry, cvv}`; validação
  local `9019`; cobrança de outro meio `9020`). O cinema acha o banco pelo BIN (`partner.card.issuers=506799=<url>`) e
  pede a autorização assinada como lojista (`X-Merchant-Id` = código do inquilino, segredo em
  `partner.card.merchants`). Aprovada → cobrança paga com o `authorizationCode` como `transactionId`, nota emitida e
  `CHARGE_PAID`. **Recusada → `422` `9027` com `reason`** (`INVALID_CARD`, `CARD_BLOCKED`, `CARD_EXPIRED`,
  `WRONG_CVV`, `INSUFFICIENT_BALANCE`, `ACCOUNT_LOCKED`, `CARD_NOT_ACCEPTED` para BIN sem banco, `DECLINED`) e a
  cobrança **continua pendente**. Banco fora do ar → `502` `9026`. O `refund` de uma cobrança de débito paga pede o
  estorno ao banco antes (falha → `9026`, e o ORDER reenvia pela reconciliação). Os dados do cartão não são gravados
  nem logados; a coluna `cardIssuer` guarda só o BIN.
- Liquidação do PIX pelo banco do cliente (spec 042): `POST /partner-simulator/pix/settlements` (prefixo
  `pix.prefix`, sem `X-Api-Key`), corpo `{endToEndId, pixCode, amount, paidAt, payerBank}`, assinado pelo banco
  (`X-Timestamp` + `X-Signature` = `sha256=` + HMAC-SHA256 de `timestamp.corpo bruto` com
  `partner.pix.bank-secret`, janela `partner.pix.signature-tolerance-seconds`; senão `9025`). Confere o valor (`9024`),
  o prazo (`9016`) e se está pendente (`9017`), paga a cobrança com o `endToEndId` como `transactionId`, emite a nota
  e publica o `CHARGE_PAID`. Repetir o mesmo `endToEndId` devolve a cobrança paga, sem efeito novo.
  - A `checkoutUrl` das cobranças de cartão é `partner.checkout-base-url` + `/<chargeId>`
    (`http://localhost:4300/checkout/<id>`, a tela do Cine Demo).
- Leituras do back-office (spec 034): `GET /demo/reservations?showtimeId=&limit=` (com a cobrança de cada reserva) e
  `GET /demo/charges?status=&limit=` (com filme, assentos e nota), mais recentes primeiro (padrão 50, máx. 200);
  funcionam mesmo com os controles de demonstração desligados.
- CORS (spec 034): `config/cors/CorsFilter` responde o preflight das origens de `partner.cors.allowed-origins`
  (padrão `http://localhost:4300`) com 200 e das demais com 403; headers `X-Api-Key`, `Content-Type`, `X-Back-Office`.
- Dados de demonstração criados na subida (`DemoDataLoader`) quando não há sessões.
- **Controles de demonstração** (spec 022), em `/partner-simulator/api/demo` (mesmo `X-Api-Key`; desligáveis com
  `partner.demo.controls-enabled=false` → 403 `9010`; estado em memória, só nesta instância):
  - `POST /demo/showtimes`: cria uma sessão (padrão: amanhã 20:00, 120 min, 30,00, 5 × 8 assentos; `startsAt` e
    `durationMinutes` aceitos; a sessão informa o fim, `endsAt`, spec 033; `posterUrl`/`bannerUrl` opcionais, spec 036);
  - `PUT /demo/showtimes/{id}/media` (`{posterUrl, bannerUrl}`, spec 036): troca ou remove (`null`) a mídia da sessão,
    devolvida em `GET /showtimes[/{id}]`; só URL absoluta `http(s)` até 500 caracteres (senão `9022`). Os filmes de
    demonstração usam a mídia do Cine Demo (`partner.demo.media-base-url`);
  - `PUT /demo/showtimes/{id}/movie` (spec 036, R14): ficha do filme da sessão (`originalTitle`, `synopsis`,
    `ageRating` L/10/12/14/16/18, `contentDescriptors`, `genres`, `director`, `cast`, `country`, `releaseYear`,
    `distributor`, `trailerUrl`), todos os campos opcionais; corpo vazio remove; inválida → `9023`. Também aceita no
    `POST /demo/showtimes` e é devolvida em `GET /showtimes[/{id}]` (`movie`). Os filmes de demonstração recebem as
    fichas fictícias de `src/main/resources/demo/movies.json` (as colunas `movie*` nascem pelo Hibernate em bancos
    antigos);
  - `PUT|GET|DELETE /demo/faults` e `DELETE /demo/faults/{operation}`: injeta uma falha por operação chamada pela
    plataforma (`SHOWTIMES`, `SHOWTIME`, `RESERVE`, `CONFIRM`, `RELEASE`, `CHARGE`, `CHARGE_STATUS`,
    `CHARGE_REFUND`) no modo `DELAY` (`delayMs`), `ERROR` (`status`, `errorCode` `9012`) ou `REJECT` (recusa de
    negócio: 9001/9003/9007/9006/9014/9013/9015), com `times` opcional;
  - `POST /demo/charges/{chargeId}/pay` (`{outcome: APPROVED | REFUSED, issueInvoice, late}`): o cliente paga (ou é
    recusado) no checkout/PIX do parceiro; `issueInvoice=false` deixa a nota para depois; `late=true` aprova depois
    do prazo, inclusive uma cobrança já expirada, **sem vender os assentos** (a plataforma pede o estorno);
  - `POST /demo/charges/{chargeId}/invoice`: o parceiro emite a nota de uma cobrança paga (`INVOICE_ISSUED`); numa
    cobrança já estornada, a nota nasce cancelada (`INVOICE_ISSUED` + `INVOICE_CANCELED`, spec 018);
  - `PUT|GET /demo/settings`: `holdSeconds` = tempo de reserva em segundos (`null` = `partner.hold-minutes`); a resposta
    traz também o cinema da chave e onde ele fica (`cinemaCode`, `cinemaName`, `cinemaDistrict`, `cinemaCity`,
    `cinemaState`, spec 036);
  - `POST /demo/expirations`: roda a expiração agora (mesmo efeito do job);
  - `GET /demo/events`, `POST /demo/events/{eventId}/replay` e `POST /demo/events`: eventos recentes, reenvio com o
    mesmo `eventId` e evento avulso (com `occurredAt` antigo, assinatura errada ou `X-Timestamp` deslocado), enviados
    uma vez e de forma síncrona; a resposta traz o status devolvido pela plataforma.
  - Chamadas com `X-Back-Office: true` (a tela do Cine Demo) não recebem as falhas injetadas: as falhas são para as
    chamadas da plataforma, e a tela não pode consumir uma falha `times=1`.

## Dados e dependências
- Banco e usuário `partner_simulator` (até a spec 044, `cinegate_partner_simulator`), criados pelo
  `resources/support/docker/mysql/init/03-partner-simulator.sh`: `showtimes`, `ticket_types`, `seats`, `reservations`,
  `charges`. Volume anterior à 044: rode o script e mova as tabelas, preservando os dados (os pedidos da plataforma
  apontam para as reservas e cobranças daqui):
  `RENAME TABLE cinegate_partner_simulator.charges TO partner_simulator.charges, ...` (as cinco tabelas), confira as
  contagens e depois `DROP DATABASE cinegate_partner_simulator; DROP USER 'cinegate_partner_simulator'@'%';`.
- Chama: ROUTER (token + webhook de eventos). Chamado por: PARTNER-INTEGRATION (conector `SIMULATOR`).
- Correlation-id (spec 040): usa o `X-Correlation-Id` recebido (ou gera um) nos logs e o envia nas chamadas à
  plataforma; o aviso de evento em segundo plano leva o id de quem o criou e cada rodada do job tem um id próprio.

## Jobs
`ReservationExpirationJob` (30 s): expira reservas vencidas (e a cobrança pendente delas) e avisa a plataforma.
`POST /demo/expirations` faz o mesmo na hora.

`DemoCatalogJob` (10 min, também na subida): **cada** filme de demonstração sem sessão futura num cinema (agendada e
começando a mais de `partner.demo.catalog-lead-minutes`, 120) ganha uma sessão nova lá, amanhã (UTC), com cartaz,
banner e ficha. A conferência é filme a filme: o filme cujas sessões acabam mais cedo não espera os outros. Assim
todo filme de demonstração está sempre à venda na vitrine do app, que só lista o que ainda pode ser comprado (spec 036). Desligável com
`PARTNER_DEMO_CATALOG_JOB_ENABLED=false`.

## Erros
Faixa `9000`–`9099` (cobrança: `9013` não encontrada, `9014` reserva não cobrável, `9015` não estornável, `9016`
cobrança expirada, `9017` não pendente, `9018` não paga; checkout: `9019` dados do cartão inválidos, `9020` meio de
pagamento diferente, `9021` código PIX não corresponde a uma cobrança; spec 036: `9022` URL de mídia inválida, `9023` ficha do filme inválida;
spec 042: `9024` valor do PIX diferente da cobrança, `9025` aviso do banco sem assinatura válida; spec 043: `9026`
banco do cartão indisponível (502), `9027` débito recusado (422, com `reason`)).

## Testes
Testes unitários e de fluxo (inclui `DemoFlowTest`, `FaultTest`, `ChargeServiceTest`, `ChargeFlowTest`,
`CheckoutFlowTest`, `BackOfficeFlowTest`, `CardPaymentTest`, `DebitCheckoutFlowTest` e `CorsFilterTest`):
`./mvnw -pl simulators/cinema/partner-simulator test`.

## Pontos de atenção
- Os controles de demonstração existem só porque este serviço é um simulador: um parceiro real não tem nada parecido.
  Usados pelas pastas 18–20 da Bruno e para criar as sessões das pastas 07 e 14.
- O cliente HTTP do JDK descarta o corpo de uma resposta 401: no envio avulso de evento recusado, `platformBody` vem
  vazio (o `platformStatus` 401 basta; o `errorCode` aparece no log da plataforma).
- Os códigos de tipo de ingresso em português são do "sistema do parceiro" e fazem parte do contrato (BACKLOG).
