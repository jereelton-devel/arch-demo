# Matriz de casos de uso

Documento vivo (spec 022). Liga cada caso de uso da plataforma aos testes que o cobrem. **Toda spec que cria ou muda
um caso de uso atualiza esta matriz** (regra do `AGENTS.md`).

Camadas de teste:
- **Fluxo:** testes JUnit dentro do serviço (`*FlowTest`, MockMvc com a borda mockada). Rodam no CI com
  `./mvnw clean package`.
- **Bruno:** collection `resources/support/bruno/cinegate`, pastas `NN`, com a plataforma no ar. A verificação ponta a
  ponta é manual, ou feita pelo agente quando pedido (a execução automatizada espera o portão; ver BACKLOG).

Atores (terminologia do `resources/business/cinegate.md`, ver §0 da análise 0001): **visitante** (usuário no app sem
login), **usuário** (pessoa que compra ingressos, logada no app `APP-WEB`; no código e nas specs técnicas aparece como
"cliente final", `customer`), **parceiro** (o cinema, que o documento de negócio chama de "cliente"), **operador** (client
`cinegate_client_1`), **sistema do parceiro** (integração do cinema, `PTN-*`), **plataforma** (jobs e callbacks internos,
`SYS-INTERNAL`).

Legenda da cobertura: ✅ coberto; ⚠️ parcial (ver a coluna "Lacuna"); — não se aplica.

A coluna **Tela** (spec 014) diz como o app do cliente mostra o caso: números = capturas da verificação no navegador
(`evidencias/014/`); "widget" = coberto só pelos testes de widget do app (`flutter test`). Parceiro e operador ganham
tela nas specs 034 e 035. O sistema do parceiro simulado (Cine Demo, spec 034) tem a própria seção abaixo, com as
capturas em `evidencias/034/`.

## Usuário (casos de uso do `resources/business/cinegate.md`)

| ID | Caso de uso | Serviços | Fluxo | Bruno | Tela (app, spec 014) | Lacuna |
|---|---|---|---|---|---|---|
| UC1 | Visitante navega (parceiros, sessões, mapa de assentos), cria a conta, valida o e-mail, entra, compra e recebe os ingressos | ROUTER, AUTHORIZATOR, USERS, MAILER, ORDER, PARTNER-INTEGRATION, PAYMENT, INVOICE | ✅ `AccountFlowTest`, `TermsFlowTest`, `OrderFlowTest` (usuário), `AccessControlRouterFilterFlowTest` | ✅ 18 (UC1), 16 | ✅ início, mapa, cadastro, link do e-mail, login, pedido e ingressos (evid. 01–10) | — |
| UC1b | Visitante cria a conta e desiste antes de comprar | USERS, AUTHORIZATOR | ✅ `AccountFlowTest` | ✅ 18 (UC1b) | ✅ cadastro → confira o e-mail → link (02–04) | — |
| UC2 | Usuário logado (sessão renovada) compra | AUTHORIZATOR, ORDER e seguintes | ✅ `OrderFlowTest` | ✅ 18 (UC2), 16 | ✅ login → pedido → PIX → pago (06–10) | — |
| UC2b | Usuário reserva e desiste (cancela); o assento volta a ficar livre | ORDER, PARTNER-INTEGRATION | ✅ `OrderFlowTest` | ✅ 18 (UC2b), 08 | ✅ cancelar antes de pagar (18–19) | — |
| UC2c | Usuário reserva e abandona; a reserva expira e o pedido é cancelado sem ação dele | simulador, PARTNER-INTEGRATION, ORDER | ✅ `PartnerEventFlowTest`, `InternalOrderFlowTest` | ✅ 18 (UC2c), 20 | ⚠️ cronômetro e recarga ao vencer (widget; não visto no navegador) | — |
| UC3 | Visitante tenta comprar sem login | ROUTER | ✅ `AccessControlRouterFilterChecksFlowTest` (`50013`) | ✅ 18, 16 | ✅ "Entre para reservar" → login → volta com os assentos (05–06b) | — |
| UC4 | Usuário vê e atualiza a conta, aceita o termo vigente e exclui a conta | USERS, AUTHORIZATOR | ✅ `AccountFlowTest`, `TermsAcceptanceFlowTest`, `InternalCustomerFlowTest` | ✅ 16, 17 | ⚠️ perfil e aceite de termo novo (14; termo novo só no widget); exclusão sem tela (017) | troca de senha, recuperação e exportação → spec 017 |
| UC5 | Dados do comprador (LGPD): o CPF da nota é informado no checkout do parceiro (spec 026); o `documentOnInvoice` antigo é ignorado; nenhum dado pessoal no pedido de cobrança; titular mascarado no e-mail | ORDER, PARTNER-INTEGRATION, simulador | ✅ `OrderFlowTest` (`confirmIgnoresTheOldInvoiceChoice`, `ticketsEmailMasksTheHolderAndWaitsForTheInvoice`), `SimulatorConnectorTest` | ✅ 17 (`Partner Charge Without Personal Data`) | ✅ o app não pede CPF; o checkout do cartão abre no parceiro (17) | — |
| UC6 | Usuário só vê os próprios pedidos (pedido alheio → 404) | ROUTER, ORDER | ✅ `OrderFlowTest`, `AccessControlRouterFilterFlowTest` (`50012`) | ✅ 16 | ✅ meus pedidos (13) | — |

## Compra (operador ou usuário)

| ID | Caso de uso | Serviços | Fluxo | Bruno | Tela (app, spec 014) | Lacuna |
|---|---|---|---|---|---|---|
| CP1 | Reserva com `Idempotency-Key` (repetir devolve o mesmo pedido) | ORDER, PARTNER-INTEGRATION, simulador | ✅ `OrderFlowTest`, `SimulatorFlowTest` | ✅ 08, 19 (timeout + nova tentativa) | ✅ `Idempotency-Key` gerada no app, nova a cada seleção (teste do cliente HTTP) | — |
| CP2 | Tipos de ingresso, confirmação e total travado | ORDER | ✅ `OrderFlowTest` | ✅ 09 | ✅ tipos por assento e total (07–08) | — |
| CP3 | Cartão no checkout do parceiro (spec 026): cobrança pedida (`PAYMENT_PENDING` + `checkoutUrl`), `pay` repetido devolve a mesma cobrança, `CHARGE_PAID` → assentos vendidos pelo parceiro, `PAID` com comprovante, nota do parceiro, ingressos por e-mail | ORDER, PARTNER-INTEGRATION, simulador, MAILER | ✅ `OrderFlowTest` (`cardCheckoutInThePartner`), `OrderServiceTest`, `ChargeFlowTest`, `PartnerEventFlowTest` | ✅ 09, 16, 17, 18 | ✅ abre a `checkoutUrl` (17); paga no checkout do Cine Demo e volta pago (034: 02–06) | — |
| CP4 | Cartão recusado no checkout do parceiro (`CHARGE_REFUSED`): pedido cancelado e assentos liberados | ORDER, simulador | ✅ `OrderFlowTest` (`pixCheckoutInThePartnerRefused`), `OrderEventServiceTest` | ✅ 10 | ⚠️ motivo mostrado no pedido cancelado (não visto no navegador) | — |
| CP5 | PIX do parceiro: pendente (`pixQrCode`), não cancelável pelo usuário, pago, recusado, nota emitida depois (`INVOICE_ISSUED`) | ORDER, simulador | ✅ `OrderFlowTest`, `InternalOrderFlowTest`, `OrderEventServiceTest` | ✅ 13, 18 | ✅ QR + copia e cola, consulta até pago (09–10); pago no banco simulado do Cine Demo (034: 07–08) | — |
| CP6 | Reserva expira durante a escolha ou antes do pagamento (nenhuma cobrança é pedida); cobrança expira com a reserva (`CHARGE_EXPIRED`) | ORDER, simulador | ✅ `OrderFlowTest` (`expiredReservationCancelsTheOrder`), `InternalOrderFlowTest`, `ChargeServiceTest` | ✅ 20 | ⚠️ cronômetro e recarga ao vencer (widget) | — |
| CP8 | Pagamento tardio (depois do prazo ou com o pedido já cancelado): assentos não vendidos, pedido `CANCELED(EXPIRED)` com `lateChargeAt`, estorno pedido ao parceiro; a nota da cobrança tardia é cancelada pelo parceiro (`INVOICE_CANCELED`, spec 018) | ORDER, simulador | ✅ `OrderEventServiceTest` (`chargePaidAfterTheOrderEndedIsRefundedOnce`, `chargePaidAfterTheDeadlineExpiresTheOrderAndIsRefunded`), `OrderFlowTest` (`lateChargeIsRefundedByThePartner`), `ChargeServiceTest` | ✅ 20 (`06 Late Payment Refunded`) | ⚠️ aviso de pagamento tardio no pedido (não visto no navegador) | — |
| CP9 | Pós-venda (spec 018): e-mail de ingressos que falhou reenviado pela reconciliação (até 10 tentativas); nota do parceiro que não chegou buscada na cobrança, `invoiceOverdue` depois de 1 dia; cancelamento da nota de pedido estornado recuperado da cobrança | ORDER, PARTNER-INTEGRATION, simulador, MAILER | ✅ `OrderReconciliationJobTest`, `OrderEntityTest`, `SimulatorConnectorTest` | ⚠️ 09 só confere `invoiceOverdue=false` | ✅ número da nota ou "nota em atraso" (10) | queda do MAILER e evento perdido não simulados na Bruno (exigem derrubar o Mailpit ou esperar o job) |
| CP10 | Venda com a sessão em andamento (spec 033): vendas encerradas 40 min antes do fim (`5025`; sem `endsAt`, no início), aceite da entrada atrasada (`5026`, também no `pay` de reserva feita antes do início), sala ≥ 60% livre (`5027`), cobrança até 30 min antes do fim | ORDER, PARTNER-INTEGRATION, simulador | ✅ `SalesRulesTest`, `OrderFlowTest`, `SimulatorConnectorTest` | ✅ 18/08 | ✅ selos "começou há X min"/"vendas encerradas" (01) e aceite antes de reservar e no `5026` do `pay` (widget) | aceite no `pay` só nos testes (exige reservar minutos antes do início) |
| CP11 | Cliente cancela a compra paga em até 15 min com motivo (spec 033): `REFUNDED` (`CUSTOMER`), estorno pedido ao parceiro (pendente se ele falhar), nota cancelada (`INVOICE_CANCELED`), e-mail; sem motivo `5000`; fora da janela `5028` | ORDER, simulador, MAILER | ✅ `OrderFlowTest`, `SalesRulesTest`, `OrderEntityTest` | ✅ 18/08 | ✅ motivo + comentário, 15 min contados, estornado (10–12) | janela vencida só nos testes (exige esperar 15 min) |
| CP7 | Disputa de assento entre dois usuários (nunca venda dupla) | simulador, ORDER | ✅ `SimulatorFlowTest` (lock otimista → 9003) | ✅ 20 | ✅ mensagem e mapa recarregado (widget) | requisições simultâneas de verdade → BACKLOG (carga) |

## Parceiro e integração

| ID | Caso de uso | Serviços | Fluxo | Bruno | Lacuna |
|---|---|---|---|---|---|
| PA1 | Parceiro consulta os próprios dados e sessões; não alcança outro parceiro nem rotas fora do escopo | ROUTER, PARTNER-INTEGRATION | ✅ `AccessControlRouterFilterFlowTest` (`50009`, `50010`) | ✅ 11 | — |
| PA2 | Parceiro envia eventos assinados (liberação, expiração, sessão cancelada, venda na bilheteria) | simulador, PARTNER-INTEGRATION, ORDER | ✅ `PartnerEventFlowTest`, `InternalOrderFlowTest` | ✅ 14 | — |
| PA3 | Sessão cancelada pelo parceiro depois do pagamento: estorno pedido ao parceiro (`refundCharge`, reenviado pela reconciliação até o `REFUNDED`), nota cancelada pelo parceiro (`INVOICE_CANCELED` → `invoiceCanceledAt`, spec 018) e e-mail | ORDER, PARTNER-INTEGRATION, simulador, MAILER | ✅ `InternalOrderFlowTest`, `OrderFlowTest`, `OrderReconciliationJobTest`, `ChargeServiceTest` | ✅ 14 | — |
| PA4 | Parceiro consulta as notas emitidas pelo INVOICE em nome dele (até a spec 026), com o comprador mascarado | PARTNER-INTEGRATION, INVOICE | ✅ `PartnerInvoiceFlowTest` | ✅ 17 (nota desconhecida → `8012`) | desde a 026 a nota do ingresso é do parceiro; o INVOICE não recebe notas novas |
| PA5 | Venda na bilheteria de assento reservado pela plataforma é recusada | simulador | ✅ `SimulatorFlowTest` | ✅ 20 | — |

## Vitrine do app (spec 036)

Capturas em `evidencias/036/`.

| ID | Caso de uso | Serviços | Fluxo | Bruno | Tela (app, spec 036) | Lacuna |
|---|---|---|---|---|---|---|
| VT1 | Visitante navega pelo menu (Em cartaz, Cinemas, Cidades, Preços; drawer no celular, item ativo) | app | ✅ `storefront_screens_test` (menu, drawer) | — | ✅ 01, 07–08 | — |
| VT2 | Visitante escolhe a cidade (seletor, página Cidades, convite na 1ª visita); a escolha fica no navegador e filtra Em cartaz, Cinemas e Preços | app, PARTNER-INTEGRATION | ✅ `PartnerFlowTest` (`?city=&state=`, `8000`), `storefront_test`, `storefront_screens_test` | ✅ 22 (01) | ✅ 02–03, 05 | busca por proximidade (BACKLOG) |
| VT3 | Visitante escolhe o filme, depois o cinema e o horário (mesmo filme em vários cinemas = um card; cinemas da cidade primeiro) e chega aos assentos | app, PARTNER-INTEGRATION | ✅ `storefront_test` (agrupamento), `storefront_screens_test` (página do filme) | ✅ 22 (03) | ✅ 12–13 | — |
| VT4 | Visitante vê os cinemas com o endereço, abre o mapa externo ("Como chegar") e as sessões do cinema por filme | app, PARTNER-INTEGRATION | ✅ `CinemaAddressTest`, `PartnerFlowTest`, `storefront_screens_test` | ✅ 22 (01) | ✅ 05 | — |
| VT5 | Visitante vê os preços por cinema (faixa por tipo de ingresso) e o aviso VIP | app | ✅ `storefront_test` (faixas), `storefront_screens_test` | — | ✅ 06 | regra VIP → spec 037 |
| VT6 | Cartaz e banner do filme enviados pelo parceiro (imagem, GIF, vídeo); URL inválida recusada pelo parceiro (`9022`) ou descartada pela plataforma; sem mídia, placeholder/banner padrão | simulador, PARTNER-INTEGRATION, app, Cine Demo | ✅ `MediaUrlTest`, `DemoFlowTest`, `SimulatorConnectorTest`, `PartnerFlowTest`, `storefront_screens_test`, `media.spec.ts`, `showtime-detail.spec.ts` | ✅ 22 (02) | ✅ 01, 04, 11 | proxy/moderação da mídia (BACKLOG) |
| VT7 | Listas longas paginadas (20 por página, `?page=`); Meus pedidos paginado no servidor (`X-Total-Count`, `X-Page`; `5000` para tamanho inválido) | app, ORDER, ROUTER | ✅ `OrderFlowTest`, `CorsFilterTest`, `api_client_test`, `storefront_screens_test` | ✅ 22 (04) | ✅ 09–10 | — |
| VT9 | Visitante vê a ficha do filme enviada pelo parceiro (classificação com descritores, gêneros, duração, ano, país, sinopse com "Ler mais", direção, elenco, distribuidora) e assiste ao trailer; campo ausente não aparece; ficha inválida recusada pelo parceiro (`9023`) ou saneada pela plataforma | simulador, PARTNER-INTEGRATION, app, Cine Demo | ✅ `MovieDetailsTest` (simulador e PARTNER-INTEGRATION), `ShowtimeServiceTest`, `DemoFlowTest`, `DemoDataLoaderTest`, `SimulatorConnectorTest`, `PartnerFlowTest`, `storefront_test`, `storefront_screens_test`, `movie.spec.ts`, `showtime-detail.spec.ts` | ✅ 22 (05) | ✅ 19–24 | catálogo canônico de filmes (008) |
| VT10 | Visitante vai à compra pelo botão "Comprar" logo abaixo do horário, data e preço de cada sessão (abre os assentos); sessão com a venda encerrada sem botão; sinopse à direita no desktop | app | ✅ `storefront_screens_test` | — (só tela) | ✅ 25–27 | — |
| VT8 | Dois cinemas no mesmo simulador, isolados pela chave (um não vê sessão, reserva, cobrança nem evento do outro); eventos do 2º cinema aceitos pela plataforma | simulador, ROUTER, PARTNER-INTEGRATION, ORDER | ✅ `TenantIsolationTest`, `TenantsTest`, `PlatformNotifierTest` | ✅ 22 (03) | ✅ back-office "Cinema: <nome>" (11) | — |

## Sistema do parceiro simulado (Cine Demo, spec 034)

Telas do app Angular `frontend/cine-demo` (porta 4300). Fluxo = testes do simulador; Tela = testes do app (`ng test`,
Vitest) e capturas de `evidencias/034/`.

| ID | Caso de uso | Serviços | Fluxo | Bruno | Tela (Cine Demo) | Lacuna |
|---|---|---|---|---|---|---|
| SP1 | Usuário paga com cartão no checkout do parceiro (`checkoutUrl` = `/checkout/<chargeId>`, público): resumo sem dado pessoal, contagem do prazo, validação (Luhn, validade, CVV, `9019`), cartões de teste (aprovado, recusado, aprovado sem nota); dados do cartão não gravados nem registrados | simulador → PARTNER-INTEGRATION → ORDER | ✅ `CheckoutFlowTest`, `CardPaymentTest` | ✅ 21 (01–03) | ✅ `checkout.spec.ts`; 02–06 (desktop e celular) | — |
| SP2 | Usuário paga o PIX no "app do banco" (`/pix`, copia e cola ou `?code=`): pagar ou recusar; código de outra cobrança `9021`; cartão numa cobrança PIX `9020`; cobrança já paga/expirada (`9016`/`9017`) | simulador | ✅ `CheckoutFlowTest` | ✅ 21 (04) | ✅ `pix.spec.ts`; 07–08 | — |
| SP3 | Cinema consulta sessões, mapa da sala, reservas e cobranças (status, nota, estorno, nota cancelada) com a `X-Api-Key`; leituras funcionam com os controles de demonstração desligados | simulador | ✅ `BackOfficeFlowTest` | ✅ 21 (05) | ✅ `charges.spec.ts`, `showtime-detail.spec.ts`; 09–12 | sem login de operador do cinema (chave digitada; portal real na 032) |
| SP4 | Cinema vende no balcão, libera reserva, cancela sessão, aprova/recusa/atrasa uma cobrança e emite a nota depois (eventos à plataforma) | simulador, PARTNER-INTEGRATION, ORDER | ✅ `DemoFlowTest`, `ChargeServiceTest` | ✅ 14, 19, 20, 21 (03) | ✅ `showtime-detail.spec.ts`, `charges.spec.ts`; 11–12 | — |
| SP5 | Demonstração pela tela: falhas injetadas (sem afetar o próprio back-office, `X-Back-Office`), tempo de reserva, expirar agora, reenviar e perturbar eventos | simulador | ✅ `FaultTest`, `DemoFlowTest` | ✅ 19, 20 | ✅ 13–14 | cenários 19/20 completos seguem pela collection |
| SP6 | CORS do simulador só para a origem do Cine Demo | simulador | ✅ `CorsFilterTest` | ✅ 21 (06) | — | — |

## Falhas do parceiro (spec 022)

| ID | Situação | Comportamento esperado | Fluxo | Bruno |
|---|---|---|---|---|
| FP1 | Parceiro fora do ar na consulta de sessões | 502 `8007`, nada em cache | ✅ `SimulatorConnectorTest` (PARTNER-INTEGRATION) | ✅ 19 |
| FP2 | Parceiro lento abaixo do timeout | compra normal, só mais lenta | — | ✅ 19 |
| FP3 | Parceiro recusa a reserva | 409 `5006`, nenhum pedido | ✅ `OrderFlowTest` (`checkoutErrors`) | ✅ 19 |
| FP4 | Timeout na reserva (o parceiro reserva depois) | 502 `5009`; a nova tentativa com a mesma `Idempotency-Key` recupera a reserva | ✅ `SimulatorFlowTest` (idempotência) | ✅ 19 |
| FP5 | Parceiro fora do ar no cancelamento | 502 `5009`, o pedido fica como estava; a nova tentativa cancela | ✅ `OrderServiceTest` | ✅ 19 |
| FP6 | Parceiro recusa a cobrança (reserva não cobrável, spec 026; substitui "recusa a confirmação", que deixou de existir com a D7) | 409 `5013`, CANCELED(EXPIRED), nada cobrado | ✅ `OrderServiceTest` (`reservationNoLongerChargeableCancelsTheOrder`), `PartnerIntegrationClientTest` | ✅ 19 |
| FP7 | Timeout no pedido de cobrança (o parceiro cria a cobrança depois; substitui "timeout na confirmação") | 502 `5009`, pedido continua CONFIRMED; o `pay` repetido devolve a cobrança criada e a compra segue | ✅ `OrderServiceTest` (`partnerUnreachableKeepsTheOrderConfirmed`), `ChargeServiceTest` | ✅ 19 |
| FP8 | Evento repetido (mesmo `eventId`) | `DUPLICATE`, processado uma vez | ✅ `PartnerEventFlowTest` | ✅ 19 |
| FP9 | Evento com assinatura inválida / timestamp fora da janela | 401 `8010` / `8011` | ✅ `PartnerEventFlowTest` | ✅ 14, 19 |
| FP10 | Evento de liberação atrasado (fora de ordem) para pedido já pago | aceito e ignorado: o pedido continua PAID | ✅ `InternalOrderFlowTest` | ✅ 19 |
| FP11 | Evento perdido (parceiro não entrega) | a reconciliação do ORDER consulta a cobrança no parceiro e aplica o status (pendente ou desconhecida depois do prazo + tolerância → expira) | ✅ `OrderReconciliationJobTest` | ⚠️ não simulado na Bruno (exige esperar o job) |

## Núcleo e cadastros (legado e apoio)

| ID | Caso de uso | Fluxo | Bruno |
|---|---|---|---|
| NU1 | Token OAuth2 (password, client_credentials, refresh, check_token) | ⚠️ fora dos testes de fluxo (OAuth2 legado → spec 006) | ✅ 01, 16 |
| NU2 | ROUTER: path inválido, Access-Code, status do serviço, rotas internas | ✅ `AccessControlRouterFilter*FlowTest` | ✅ 11, 14, 16 |
| NU3 | Consulta de CEP, sempre síncrona (spec 023; campo `webhook` antigo ignorado) | ✅ `AddressFlowTest`, `AddressValidationFlowTest` | ✅ 02 |
| NU4 | Regras (`/check-rules`) | ✅ `RulesFlowTest` | ✅ 03 |
| NU5 | Cadastro de usuários e endereços pelo operador | ✅ `UserFlowTest`, `UserAddressFlowTest` | ✅ 04, 05, 15 |
| NU6 | Envio e histórico de e-mails; toda falha de envio fica no histórico como `FAILED` (spec 018) | ✅ `MessageFlowTest` | ✅ 06 |
| NU7 | Jobs numa réplica por vez (`JobLock`, spec 018): ORDER e PARTNER-INTEGRATION | ✅ `JobLockTest`, `OrderReconciliationJobTest`, `PartnerEventForwardJobTest` | ⚠️ uma réplica local; tabela `scheduled_locks` conferida no banco |

## Próximas specs

- **017:** UC4 completo (senha, e-mail, exportação e exclusão com dados órfãos).
