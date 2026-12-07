# 034 — Frontend do parceiro simulado (Cine Demo)

- **Status:** concluida (aprovada em 2026-12-07 com D1–D8; concluída em 2026-12-07)
- **Data:** 2026-12-07
- **Origem:** demonstração (specs 022 e 026); bloco 1 do ROADMAP (decisão do usuário, 2026-12-06: frontends funcionais
  primeiro). **Angular** por decisão do usuário (2026-12-07); Angular e Node entram como exceção ao portão de ferramentas, só para este app
- **Serviços afetados:** novo app `frontend/cine-demo` (Angular); CINEGATE-PARTNER-SIMULATOR (checkout público,
  leituras do back-office, CORS, `checkoutUrl`). Nenhum serviço da plataforma muda; o ROUTER não muda (o simulador é
  externo e fica fora dele)
- **Depende de:** 014 (jornada do cliente que chega ao checkout), 026 (cobrança no parceiro), 022 (controles de demonstração)

## Contexto

Desde a spec 026 o parceiro cobra o ingresso: a plataforma pede a cobrança e o cliente paga **no ambiente do
parceiro**. Hoje esse ambiente não tem tela: a `checkoutUrl` aponta para um endpoint JSON dos controles de demonstração
(`POST /demo/charges/{id}/pay`, que exige `X-Api-Key`), e o PIX é só um texto. Pelo app (014) a compra não fecha sem a
collection Bruno ou um `curl`. Além disso, os cenários das pastas 18–20 (falhas, expiração, eventos) só rodam pela
collection.

Resultado esperado: um site do "Cine Demo", com identidade própria (tema claro, `identidade-visual-frontend.md`), em
duas áreas:
1. **Área do cliente (pública):** o checkout do cartão e a página do PIX, para onde o app do cliente leva a pessoa.
   É o que um cinema real teria.
2. **Back-office e demonstração (com `X-Api-Key`):** sessões e mapa da sala, bilheteria, reservas, cobranças,
   estornos e notas, eventos enviados à plataforma, e os controles de demonstração. O back-office é do cinema; os
   controles existem só porque é um simulador.

## Escopo

- Dentro:
  - app Angular `frontend/cine-demo` (porta **4300**): componentes standalone, roteador do Angular, `HttpClient`,
    formulários reativos, textos num arquivo por idioma;
  - endpoints públicos de checkout no simulador, fora do `X-Api-Key` (o `chargeId` é um UUID aleatório e funciona
    como o "link de pagamento");
  - leituras novas para o back-office (reservas e cobranças recentes);
  - CORS no simulador para a origem do app;
  - a `checkoutUrl` passa a abrir a tela do checkout;
  - script para subir o app, docs, collection, CI.
- Fora (BACKLOG, se relevante):
  - autenticação de operador do cinema (login/usuários): o back-office usa a chave `X-Api-Key` digitada na tela;
  - o portal do parceiro **real** (spec 032) e o cadastro do cinema (029);
  - mudar o app do cliente (014): ele já abre a `checkoutUrl` em outra aba e consulta o pedido a cada 3 s;
  - app mobile do Cine Demo.

## Requisitos

### Área do cliente (pública)

- [x] **R1 — Estrutura.** App Angular (standalone components, `provideRouter`, `provideHttpClient`, formulários
  reativos), sem biblioteca de componentes (CSS próprio, para o app continuar leve). Tema claro do Cine Demo (fundo
  `#F7F7F2`, primária `#0F766E`, destaque `#F97316`, Poppins nos títulos, embutida com a licença OFL), cabeçalho
  "Cine Demo — ambiente do parceiro (simulado)" e faixa fixa "ambiente de demonstração". Textos lidos pelo cliente fora
  do código, em `src/app/i18n/pt-BR.json` (pipe/serviço de tradução próprio, sem dependência nova). URLs limpas
  (o servidor devolve `index.html` nas rotas do app).
- [x] **R2 — Checkout do cartão** (`/checkout/{chargeId}`). Mostra o resumo da cobrança (cinema, filme, sala, horário,
  assentos, valor, prazo com contagem regressiva) e o formulário do cartão (titular, número, validade, CVV, com
  validação de formato e Luhn no formulário). Pagar chama o simulador; o resultado vem dos **cartões de teste** (ver
  Contratos). Depois do pagamento: tela de "pagamento aprovado/recusado, volte ao CineGate" (pode fechar a aba; o app
  do cliente já acompanha o pedido). Cobrança expirada, paga, recusada ou estornada → mostra o estado, sem formulário.
- [x] **R3 — Página do PIX** (`/pix`). Simula o **app do banco** do cliente: campo para colar o "PIX copia e cola"
  que o app CineGate mostra, resumo da cobrança e botões "Pagar" / "Recusar". Também aceita `/pix?code=<copia e cola>` (campo preenchido).
- [x] **R4 — Dados do cartão.** O que o cliente digita vai só ao simulador (o "parceiro"), como na spec 026: o
  simulador usa o número para decidir o resultado e **não grava nem registra em log** titular, número, validade ou
  CVV; a cobrança não ganha coluna nova. Nada disso passa pela plataforma.

### Back-office e demonstração (com `X-Api-Key`)

- [x] **R5 — Acesso.** Tela pede a chave `X-Api-Key` (pré-preenchida com o valor de demonstração do
  `environment.ts`), guardada só no `sessionStorage`; um `HttpInterceptor` a envia nas rotas `/api` (com
  `X-Back-Office: true`, ver decisões). Chave errada (401) → esquece a chave e volta ao acesso.
- [x] **R6 — Sessões.** Lista (`GET /showtimes`), detalhe com o mapa da sala (estado e tipo de cada assento, cores
  próprias do Cine Demo), criar sessão (`POST /demo/showtimes`: filme, sala, início, duração, preço, filas ×
  assentos), cancelar sessão (`SHOWTIME_CANCELED`).
- [x] **R7 — Bilheteria.** No mapa: vender assentos no balcão (`box-office-sales`) e liberar uma reserva no balcão
  (`box-office-release`), para gerar `SEATS_CHANGED` / `RESERVATION_RELEASED`.
- [x] **R8 — Reservas e cobranças.** Listas recentes (novas leituras) com status, prazo e a cobrança de cada reserva;
  ações de demonstração na cobrança: aprovar, recusar, aprovar sem nota, aprovar atrasado (`late`), emitir a nota
  (`/demo/charges/{id}/pay` e `/invoice`). Estorno e nota cancelada aparecem na lista.
- [x] **R9 — Eventos.** Eventos recentes enviados à plataforma (tipo, horário, status devolvido), reenvio com o mesmo
  `eventId` e envio avulso perturbado (`occurredAt` antigo, assinatura errada, `X-Timestamp` deslocado).
- [x] **R10 — Controles de demonstração.** Falhas por operação (`DELAY`/`ERROR`/`REJECT`, `times`), tempo de reserva
  (`holdSeconds`) e "expirar agora". Com `partner.demo.controls-enabled=false`, a área mostra o `9010` e esconde as
  ações de demonstração (o back-office de leitura continua).

### Simulador e infraestrutura

- [x] **R11 — Checkout público no simulador.** Controller novo fora do `api.prefix` (sem `X-Api-Key` e sem o
  `FaultInterceptor`), não afetado pelo `controls-enabled` (um parceiro real tem checkout).
- [x] **R12 — `checkoutUrl`.** `partner.checkout-base-url` passa a ser
  `${PARTNER_CHECKOUT_BASE_URL:http://localhost:4300/checkout}` e a URL fica `<base>/<chargeId>`. O endpoint
  `/demo/charges/{id}/pay` continua (a collection usa); os scripts da collection que tiram o `chargeId` da URL passam a
  pegar o último segmento.
- [x] **R13 — CORS no simulador.** `partner.cors.allowed-origins=${PARTNER_CORS_ALLOWED_ORIGINS:http://localhost:4300}`,
  filtro no padrão do `CorsFilter` do ROUTER (preflight 200/403, Allow-Headers `X-Api-Key, Content-Type, X-Back-Office`).
- [x] **R14 — Script e documentação.** `start-app.sh` sobe os dois apps (`cinegate-app` :4200 e `cine-demo` :4300;
  opção para um só), `status.sh`/`stop-all.sh` mostram e param os dois; README do app e do simulador, skill
  `run-local`, `AGENTS.md`/`CLAUDE.md`, `requisitos-de-hardware.md`, `ATUALIZACOES-PENDENTES.md` (ator "cliente →
  checkout do parceiro").

## Contratos

Simulador (porta 33010, externo, fora do ROUTER):

| Método e path | Acesso | Descrição |
|---|---|---|
| `GET /partner-simulator/checkout/charges/{chargeId}` | público | Resumo: `chargeId`, `method`, `status`, `amount`, `expiresAt`, `paidAt`, `invoiceNumber`, `movieTitle`, `room`, `startsAt`, `seats`, `partnerName` ("Cine Demo"). Sem `reservationCode` |
| `POST /partner-simulator/checkout/charges/{chargeId}/card-payments` | público | `{holder, number, expiry "MM/YY", cvv}` → resumo atualizado. Só cobrança `CREDIT_CARD` pendente |
| `POST /partner-simulator/checkout/charges/{chargeId}/pix-payments` | público | `{pixCode, outcome: APPROVED \| REFUSED}`; o `pixCode` tem de ser o da cobrança. Só `PIX` pendente |
| `GET /partner-simulator/checkout/pix?code=...` | público | Resolve o "copia e cola" no resumo (para a página `/pix`) |
| `GET /partner-simulator/api/demo/reservations?showtimeId=&limit=` | `X-Api-Key` | Reservas recentes com a cobrança de cada uma |
| `GET /partner-simulator/api/demo/charges?status=&limit=` | `X-Api-Key` | Cobranças recentes (`ChargeDto` + filme/assentos) |

Cartões de teste (número válido por Luhn; qualquer titular, validade futura e CVV de 3 dígitos):
- `4111 1111 1111 1111` → aprovado, com nota;
- `4000 0000 0000 0002` → recusado (`CHARGE_REFUSED`, libera a reserva);
- `4000 0000 0000 0010` → aprovado sem nota (nota emitida depois pelo back-office);
- outro número válido → aprovado.

Erros novos (faixa 9000–9099): `9019` dados do cartão inválidos (400; Luhn, validade vencida, CVV), `9020` meio de
pagamento diferente do da cobrança (409), `9021` código PIX não corresponde à cobrança (422). Cobrança inexistente,
expirada ou não pendente: `9013`, `9016`, `9017` (existentes). O efeito do pagamento é o mesmo do
`/demo/charges/{id}/pay` (vende os assentos, eventos `CHARGE_PAID`/`INVOICE_ISSUED` ou `CHARGE_REFUSED`).

Propriedades novas/alteradas: `partner.checkout-base-url` (default novo), `partner.cors.allowed-origins`.
Banco: sem mudança. ROUTER, ORDER, PARTNER-INTEGRATION: sem mudança (a `checkoutUrl` é só repassada).

App `frontend/cine-demo` (`src/environments/environment.ts`): `simulatorBaseUrl`
(`http://localhost:33010/partner-simulator`), `demoApiKey` (pré-preenchimento do back-office).

## Plano

1. Simulador: `CheckoutController` + `CheckoutService` (usa o `ChargeService`; cartões de teste em
   `domain/TestCard`), DTOs, erros 9019–9021, testes unitários e `CheckoutFlowTest`.
2. Simulador: leituras do back-office (`/demo/reservations`, `/demo/charges`) com testes no `DemoFlowTest`.
3. Simulador: `CorsFilter` + `CorsFilterTest`; `checkoutUrl` nova; ajuste dos testes e do README.
4. Collection: scripts do `chargeId`, pasta nova `21 Partner Checkout` (resumo, cartão aprovado/recusado/sem nota,
   dados inválidos, PIX com código errado, preflight); regenerar a Postman.
5. Ferramentas: Node LTS em `~/.node` (fora do PATH, como o `~/flutter`) e o projeto criado com o Angular CLI pelo
   `npx` (sem CLI global); versões fixadas no `package.json` e `package-lock.json` commitado.
   App: estrutura, tema, textos, serviços HTTP, área do cliente (R1–R4) e testes.
6. App: back-office e demonstração (R5–R10) e testes.
7. Container do Cine Demo como o do `cinegate-app` (`Dockerfile` multi-stage: `ng build` numa imagem `node`, servido por
   nginx; serviço no `docker-compose.yml`, profile `app`), `start-app.sh` com os dois apps, CI (job novo
   `frontend-cine-demo` com `actions/setup-node`, `npm ci`, testes headless e build estrito), docs (`AGENTS.md`,
   `CLAUDE.md`, ROADMAP, identidade visual: Flutter continua o padrão do 014/035; Angular só no Cine Demo).
8. Verificação no navegador: compra pelo app CineGate pagando com cartão e com PIX no Cine Demo; um cenário de cada
   pasta 19/20 pelo back-office. Capturas em `resources/specs/evidencias/034/`.

## Critérios de aceite

- [x] Testes unitários e de fluxo do simulador (checkout público sem `X-Api-Key`, cartões de teste, erros 9019–9021,
  cobrança expirada/não pendente, leituras novas, CORS) e status do simulador inalterado nos demais testes.
- [x] Cine Demo: build de produção sem avisos e testes verdes, headless (unitários de domínio e Luhn, serviços HTTP
  com `HttpTestingController`, componentes das telas com os serviços falsos, sem rede). App CineGate inalterado.
- [x] `./mvnw clean package` verde.
- [x] Collection Bruno completa sem falhas (com e sem `down -v`); Postman regenerada.
- [x] Jornada no navegador: app CineGate → Cine Demo (cartão e PIX) → pedido pago com ingressos no app, sem nenhum
  dado pessoal do cliente sair da plataforma.
- [x] Matriz de casos de uso, `ESTADO-ATUAL.md`, `ROADMAP.md` e README atualizados.

## Riscos e decisões

Para aprovação:

| Nº | Decisão proposta | Alternativa |
|---|---|---|
| D1 | App Angular separado `frontend/cine-demo` na porta 4300; build estático num container nginx, como o `cinegate-app` | Servir o build pelo próprio simulador (mesma origem, sem CORS), mas o build Maven passaria a depender do Node |
| D2 | Checkout público no simulador, protegido só pelo `chargeId` (UUID aleatório), como um link de pagamento | Manter tudo atrás do `X-Api-Key` (a chave iria para o navegador do cliente) |
| D3 | Resultado do cartão pelos cartões de teste; dados do cartão descartados (nem banco nem log) | Botões "aprovar/recusar" no checkout, sem formulário de cartão |
| D4 | PIX pela página "banco simulado" do Cine Demo, colando o copia e cola; o app CineGate não muda | Botão no app CineGate que abre `/pix/{chargeId}` (muda a 014) |
| D5 | Back-office com a `X-Api-Key` digitada (sem login de operador) e leituras novas sob `/demo` | Endpoints de back-office fora do `/demo`, ativos mesmo com os controles desligados |
| D6 | `start-app.sh` passa a gerenciar os dois apps; CI com job próprio para o Cine Demo | Script separado `start-partner-app.sh` |
| D7 | Node LTS instalado em `~/.node` (fora do PATH); Angular na versão estável atual (confirmada e fixada ao criar o projeto); testes com o runner padrão do CLI, headless | Rodar `npm`/`ng` só dentro do container `node` (sem Chrome para os testes) |
| D8 | Angular só no Cine Demo; o app do cliente (014) e o console (035) seguem em Flutter (**confirmada pelo usuário, 2026-12-07**) | Migrar os demais frontends |

| Data | Decisão / risco | Motivo |
|---|---|---|
| 2026-12-07 | Frontend do Cine Demo em **Angular**, não Flutter (decisão do usuário) | Atualização do usuário sobre o rascunho |
| 2026-12-07 | O frontend da plataforma continua em Flutter; só o simulador do parceiro é Angular (decisão do usuário) | D8 confirmada |
| 2026-12-07 | Spec aprovada com D1–D8 (decisão do usuário) | — |
| 2026-12-07 | Versões fixadas: Node **26.14.0** (LTS) em `~/.node`, Angular CLI 22.3.0 / core 22.3.2, TypeScript 6.0.3; app **zoneless** (padrão do Angular 22) | Estável atual ao criar o projeto (D7) |
| 2026-12-07 | Testes com o runner padrão do Angular 22: **Vitest + jsdom** (sem Chrome; roda igual no host e no CI) | Substitui o "headless" do D7: não precisa de navegador |
| 2026-12-07 | Sem ferramenta de lint (o CLI 22 não traz uma); o build de produção com `strict` do TypeScript e dos templates faz o papel de verificação estática no CI | Não adicionar ferramenta nova (portão do AGENTS.md) |
| 2026-12-07 | Textos em `src/app/i18n/pt-BR.json`, importados no build (`resolveJsonModule`), e não em `src/assets` | Sem requisição extra nem estado "carregando textos"; trocar de idioma = outro JSON |
| 2026-12-07 | Header `X-Back-Office: true`: o `FaultInterceptor` não aplica falhas injetadas a chamadas do back-office | Sem isso, uma falha armada para a plataforma (`times=1`) era consumida pela própria tela do Cine Demo |
| 2026-12-07 | Leituras do back-office (`/demo/reservations`, `/demo/charges`) funcionam mesmo com `controls-enabled=false` (só as ações exigem o flag) | O back-office de leitura é do cinema, não da demonstração (R10) |
| 2026-12-07 | `/pix?code=` em vez de `/pix/{chargeId}`; o código PIX vai codificado na URL (`%7C`) | O `|` do código cru faz o Tomcat responder 400; a página do banco simulado trabalha com o código, não com o id |
| 2026-12-07 | `checkoutUrl` = `<base>/<chargeId>` (sem `/pay`); scripts da collection tiram o id com `split("/").pop()` e conferem `/checkout/` | R12 |
| 2026-12-07 | Pasta 19 "04 Timeout On Reserve / Create Order Again (same key)": o teste comparava arrays com `equal` (falha no runner estrito); passou a comparar `seats.join(",")` | Bug do teste, achado na execução completa |

## Registro de execução

| Data | O que foi feito | Verificação |
|---|---|---|
| 2026-12-07 | Simulador: `CheckoutController`/`CheckoutService` (`/partner-simulator/checkout`), `domain/CardPayment` (Luhn, validade, CVV, cartões de teste; `toString` sem dados), erros 9019–9021, `BackOfficeService` + `/demo/reservations` e `/demo/charges`, `CorsFilter`, `X-Back-Office` no `FaultInterceptor`, `checkoutUrl` nova | 140 testes do simulador verdes (novos: `CheckoutFlowTest` 10, `BackOfficeFlowTest` 3, `CardPaymentTest`, `CorsFilterTest` 4, `FaultTest` +1) |
| 2026-12-07 | Collection: pasta `21 Partner Checkout` (setup, cartão aprovado/recusado/sem nota, PIX no banco, back-office, CORS: 27 requisições), scripts do `chargeId`, ajuste da pasta 19; Postman regenerada | Collection completa **322 requisições / 686 asserts / 0 falhas**, sem `down -v` (plataforma já usada por execuções anteriores) |
| 2026-12-07 | App `frontend/cine-demo`: área do cliente (checkout do cartão com contagem regressiva e cartões de teste, banco simulado do PIX), back-office (acesso, sessões, mapa da sala, bilheteria, reservas, cobranças com ações, eventos, controles de demonstração), tema claro com Poppins (OFL) | `ng build` de produção sem avisos (~100 kB transferidos); `ng test` **33 testes / 10 arquivos** verdes |
| 2026-12-07 | Container `cine-demo` (node 26.14.0-alpine → nginx 1.27-alpine, `/healthz`, bundles com hash em cache longo), compose (profile `app`, porta 4300), `start-app.sh [--no-build\|--stop] [cinegate-app\|cine-demo]`, `status.sh`/`stop-all.sh`, job de CI `frontend-cine-demo` | Build da imagem 12 s (com cache das camadas), container `healthy`, ~7 MB de RAM |
| 2026-12-07 | Verificação no navegador (Chrome headless + CDP): pedido do cliente pela plataforma → `checkoutUrl` abre o Cine Demo → cartão inválido apontado → cartão de teste aprovado → app CineGate mostra o pedido **Pago** com os ingressos e a nota do cinema; PIX pago pelo banco simulado; telas do back-office | Capturas em `evidencias/034/` (01–14, inclusive o checkout no celular); nenhum dado pessoal no checkout (só filme, sala, horário, assentos e valor) |
| 2026-12-07 | `./mvnw clean package` | Verde: **744 testes**, 0 falhas |
