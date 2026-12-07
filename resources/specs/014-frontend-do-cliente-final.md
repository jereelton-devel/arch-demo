# 014 — Frontend do cliente final (app CineGate)

- **Status:** concluida (aprovada em 2026-12-06 com D1–D6; implementada e verificada em 2026-12-06)
- **Data:** 2026-12-06
- **Origem:** IMPL006/011, RF001 (compra online), RF007 (interface), RF010 (acessibilidade na UI); bloco 1 do ROADMAP
  (decisão do usuário, 2026-12-06: frontends funcionais primeiro, Flutter liberado como exceção ao portão de ferramentas)
- **Serviços afetados:** novo app `frontend/cinegate-app` (Flutter); CINEGATE-ROUTER (CORS e preflight, seed do
  Access-Code `APP-WEB` com a rota de CEP, D3). O CINEGATE-USERS não mudou: o link de validação já apontava para a porta
  4200
- **Depende de:** 015, 026, 033 (concluídas)

## Contexto

Hoje o "app" do cliente final é simulado pela collection Bruno. O usuário quer enxergar o produto e testar
visualmente o cadastro do usuário, a venda do ingresso e os demais cenários. Esta spec cria o app **sobre as APIs que
já existem**: cadastro, conta, sessões, assentos, pedido, pagamento no parceiro e cancelamento. Nenhuma regra de
negócio nova nasce aqui. O pagamento é feito no ambiente do parceiro: o app abre o checkout ou mostra o PIX e
acompanha o status. As telas do parceiro simulado ("Cine Demo") vêm na spec 034. Até lá, o pagamento de demonstração
é feito pela collection Bruno (ou por `curl`) e o app mostra o resultado.

## Escopo

- **Dentro:**
  - App Flutter **web** (Chrome) com a identidade visual "Sala escura"
    (`resources/planning/identidade-visual-frontend.md`).
  - Telas da jornada do cliente final (abaixo).
  - Cliente HTTP do backend via ROUTER.
  - Sessão OAuth2 do app (token anônimo, login, refresh e logout).
  - Textos em recurso pt-BR (ARB).
  - Testes do app.
  - Script para subir o app.
  - Os ajustes no backend que o navegador exige.
- **Fora:**
  - Telas do parceiro simulado (034).
  - Console de operação (035).
  - Cadastro do cinema (029).
  - Build mobile (Android/iOS): o código já nasce compatível, mas o empacotamento fica para depois, no BACKLOG.
  - Catálogo de filmes e jornada "filme primeiro" (008).
  - Layout real da sala (009).
  - Ingresso em PDF/QR (028).
  - Troca de senha e exclusão da conta (017).
  - Seleção de idioma (027).
  - Carrinho com várias sessões (BACKLOG; nesta spec, um pedido por vez).

## Telas (requisitos)

- [x] **R1 — Estrutura do app.**
  - Projeto em `frontend/cinegate-app` (fora do reactor Maven).
  - Tema central com os tokens da identidade visual.
  - Fontes Bebas Neue e Inter **embutidas** em `assets/` (licença OFL; sem download em tempo de execução).
  - Rotas com `go_router` (URL navegável, inclusive `/account/verify?token=`).
  - Layout responsivo (celular até desktop).
  - Textos do cliente em `lib/l10n/app_pt.arb` (`flutter gen-l10n`; o gerador exige o arquivo do idioma base, `pt`,
    e o app fixa o locale `pt_BR`), nunca fixos em Dart, conforme a regra do "conteúdo do cliente".
  - Código, comentários e testes em inglês.
- [x] **R2 — Sessão do app.**
  - Token anônimo (`client_credentials` do `cinegate_customer_app` + `APP-WEB`) para as rotas anônimas.
  - Login (`password`) e renovação automática pelo `refresh_token` quando o token vence.
  - Logout.
  - O token fica no armazenamento do navegador (`shared_preferences`; ver riscos).
  - As respostas `401`/`50013` levam ao login e voltam para onde o cliente estava.
- [x] **R3 — Início (cinemas e sessões).**
  - Lista de parceiros (`GET /partners`).
  - Sessões de cada parceiro (`GET /partners/{id}/showtimes`): cartão com filme, sala, horário, preço "a partir de" e
    selos:
    - "começou há X min" (venda com o filme começado aberta);
    - "vendas encerradas" (menos de 40 min para o fim, ou sessão sem `endsAt` já iniciada).
  - O app só **mostra** o que o backend vai responder. A regra continua no ORDER (`5025`–`5027`).
- [x] **R4 — Mapa de assentos.**
  - Grade montada a partir dos códigos (`A1`, `A2`...: fila = letra, coluna = número), com a tela no topo.
  - Estados `AVAILABLE`/`RESERVED`/`SOLD` e os tipos `WHEELCHAIR`/`COMPANION`, com cor **e** ícone.
  - Seleção de até 10 assentos.
  - Botão "Reservar" (exige login: sem conta → cadastro; com conta → login).
- [x] **R5 — Reserva e checkout.**
  - `POST /orders` com `Idempotency-Key` gerada no app (repetir o toque não cria outro pedido).
  - Filme já começado: diálogo de aceite obrigatório antes de enviar `lateEntryAccepted: true`. O `5026` vindo do
    `pay` também abre o diálogo.
  - Barra com o cronômetro da reserva (`expiresAt`).
  - Escolha do tipo de ingresso por assento (preços do parceiro) e confirmação com o total.
  - Erros traduzidos em mensagens claras: assento tomado, reserva expirada (`5013`), vendas encerradas (`5025`), sala
    cheia (`5027`) etc.
- [x] **R6 — Pagamento no parceiro.**
  - Escolha do meio: cartão ou PIX (`POST /orders/{id}/pay`).
  - Cartão: botão "Pagar no ambiente do cinema", que abre a `checkoutUrl` em nova aba.
  - PIX: código copia-e-cola e QR desenhado no app a partir do texto do PIX (pacote `qr_flutter`).
  - Tela de espera que consulta o pedido a cada poucos segundos até `PAID`, `CANCELED` ou expirar, com o motivo.
  - Pedido pago: ingressos (códigos), nota do parceiro quando chegar e aviso de que o e-mail foi enviado.
- [x] **R7 — Meus pedidos.**
  - Lista (`GET /orders`) e detalhe com status, motivo de cancelamento, pagamento, estorno e nota.
  - Cancelar antes de pagar: `RESERVED`/`CONFIRMED`, sem motivo.
  - **Cancelar compra paga em até 15 min**: lista de motivos + comentário (obrigatório em "Outro"), contagem do tempo
    que falta (`paidConfirmedAt` + 15 min), confirmação e resultado (`REFUNDED`, estorno pendente ou concluído).
    `5028` mostra que a janela acabou.
- [x] **R8 — Cadastro do usuário (cliente final).**
  - Formulário de `POST /accounts/sign-up`: nome, e-mail, senha, CPF (máscara e dígitos verificadores no app), telefone,
    nascimento, CEP, número e complemento.
  - Termo vigente (`GET /accounts/terms`, exibido em markdown) com aceite obrigatório.
  - Erros por campo (`2000`–`2099`).
  - Ao final, tela "confira seu e-mail" com reenvio (`POST /accounts/verification/resend`).
- [x] **R9 — Validação do e-mail.**
  - Rota `/account/verify?token=` chama `POST /accounts/verification` e leva ao login.
  - O link do e-mail aponta para o app (`users.verification.link`, hoje `http://localhost:4200/account/verify?token=`):
    o app roda na porta **4200**.
- [x] **R10 — Perfil.**
  - `GET/PUT /accounts/me`, com o CPF mascarado como o backend devolve.
  - Aviso de termo novo (`termsUpdateAvailable`) com leitura e aceite (`POST /accounts/me/terms`).
- [x] **R11 — Backend para o navegador (ROUTER).**
  - CORS de verdade para o Zuul: filtro de servlet de ordem mais alta, com as origens em
    `router.cors.allowed-origins` (padrão `http://localhost:4200`; a 034/035 acrescentam as delas).
  - Headers permitidos: `Authorization`, `Access-Code`, `Content-Type`, `Idempotency-Key`.
  - O preflight `OPTIONS` é respondido pelo filtro de CORS **sem** passar pelo `AccessControlRouterFilter` (hoje
    exigiria Access-Code).
  - Origem fora da lista → sem headers CORS (o navegador bloqueia).
  - Substitui o `CorsConfig` atual (origem fixa `localhost:9009`, que não vale para as rotas do Zuul) e a propriedade
    sem uso `cors.allowed.origins`.
  - O ROUTER é o único dono do CORS: descarta os headers `Access-Control-*` que os serviços mandam na resposta repassada
    (o `@CrossOrigin` legado do POSTAL-CODE mandava `*`, e o navegador recusa dois `Access-Control-Allow-Origin`).
  - Testes no ROUTER.
- [x] **R12 — Script e documentação.**
  - `resources/support/scripts/start-app.sh`: `flutter build web` + `serve-web.py` (servidor estático da stdlib do
    Python que devolve o `index.html` para as rotas do app), na porta 4200; `--no-build` e `--stop`.
  - README do app: como subir, apontar para o ROUTER (`--dart-define=API_BASE_URL=...`) e pagar pela collection até a
    034.
  - Skill `run-local` atualizada.

## Contratos

- **Sem endpoint novo de negócio.** O app usa as rotas do `APP-WEB`: `/accounts/**`, `/partners$`,
  `/partners/*/showtimes`, `/orders` e, pela D3, `/address$` e `/check-rules$` (a consulta de CEP chama o RULES com o
  mesmo token e Access-Code). Rotas anônimas: termo, cadastro, validação, parceiros, sessões e CEP.
- **ROUTER:**
  - propriedade `router.cors.allowed-origins` (env `ROUTER_CORS_ALLOWED_ORIGINS`), lista separada por vírgula;
  - `OPTIONS` sem Access-Code só para o preflight CORS (com `Origin` e `Access-Control-Request-Method`).
- **Configuração do app:**
  - `API_BASE_URL` (padrão `http://localhost:33001`);
  - `APP_ACCESS_CODE` (`APP-WEB`), `APP_CLIENT_ID` e `APP_CLIENT_SECRET` (os de demonstração) e `APP_RULES_CODE`
    (`XYZ12345`, o código do POSTAL-CODE no RULES), por `--dart-define`.
- **Erros mostrados ao cliente:** mapeados pelo `errorCode` (`2000`–`2099` USERS, `5000`–`5099` ORDER, `500xx` ROUTER)
  para textos do ARB. Código desconhecido → mensagem genérica com o código.

## Plano

1. ROUTER: filtro CORS + preflight, propriedade e testes (`./mvnw -pl platform/cinegate-router test`).
2. App: esqueleto (projeto, tema, fontes, rotas, ARB, configuração), cliente HTTP, sessão OAuth2 e tratamento de
   erros; testes unitários.
3. Início, sessões e mapa de assentos; testes de widget.
4. Reserva, aceite, tipos, confirmação, pagamento e espera; testes.
5. Cadastro, termo, validação do e-mail, login e perfil; testes.
6. Meus pedidos e cancelamentos (antes de pagar e pago em 15 min); testes.
7. Script, README, `run-local`, CI e verificação manual completa com a plataforma no ar.
8. Docs: `ESTADO-ATUAL.md`, ROADMAP, matriz (coluna nova "Tela"), baseline, `ATUALIZACOES-PENDENTES.md` (ator "app web"
   → ROUTER, CORS) e `requisitos-de-hardware.md` (consumo do servidor do app e do build).

## Testes e verificação

- **App (sem rede):**
  - `flutter analyze` sem avisos e `flutter test`;
  - testes unitários do cliente HTTP com `MockClient` do pacote `http` (token, refresh, erros, `Idempotency-Key`), da
    montagem da grade de assentos e das regras de exibição (selos, cronômetro, janela de 15 min);
  - testes de widget das telas principais com o backend simulado.
- **ROUTER:** testes do filtro CORS (origem permitida e negada, preflight sem Access-Code, requisição normal ainda
  exige Access-Code).
- **Backend:** `./mvnw clean package` verde e collection Bruno completa sem falhas (o contrato HTTP não muda; o CORS
  só acrescenta headers).
- **Manual (registrada aqui), com a plataforma no ar e o app na porta 4200:**
  - cadastro → e-mail no Mailpit → link abre o app → login;
  - compra com cartão e com PIX (pagamento pela collection) → `PAID` → ingressos;
  - venda com o filme começado (aceite, sala cheia) e vendas encerradas;
  - cancelamento antes de pagar e da compra paga;
  - reserva expirando na tela;
  - perfil e termo novo.
- **CI:** job novo no `.github/workflows/ci.yml` com `flutter analyze` + `flutter test` (D5).

## Critérios de aceite

- [x] As jornadas R3–R10 funcionam no Chrome contra a plataforma local, sem chamar nenhum serviço fora do ROUTER.
- [x] Nenhum texto do cliente fixo em Dart (tudo no ARB pt-BR).
- [x] `flutter analyze` e `flutter test` verdes; testes do ROUTER verdes; `./mvnw clean package` verde.
- [x] Collection Bruno completa sem falhas, com e sem `down -v` (com `down -v`: 295/628/0; sem: só a corrida
  intermitente conhecida, ver registro).
- [x] Verificação manual registrada (roteiro acima), com capturas de tela anexadas em
  `resources/specs/evidencias/014/` (D6).

## Riscos e decisões

| Data | Decisão / risco | Motivo |
|---|---|---|
| 2026-12-06 | Flutter 3.24.5 (já instalado em `~/flutter`, Dart 3.5.4), web primeiro | Exceção ao portão de ferramentas aprovada pelo usuário; mobile depois com o mesmo código |
| 2026-12-06 | **D1 — App em `frontend/cinegate-app`** (pasta nova na raiz; `frontend/` recebe também a 034 e a 035) (aprovada) | Separa os frontends dos serviços Maven de `platform/`; o POM agregador não muda |
| 2026-12-06 | **D2 — Pacotes mínimos:** `http`, `go_router`, `provider`, `shared_preferences`, `qr_flutter`, `intl`/`flutter_localizations`, `flutter_markdown` (aprovada) | Sem framework pesado de estado; cada pacote tem uso claro |
| 2026-12-06 | **D3 — Preenchimento do endereço pelo CEP no cadastro:** liberar a rota de CEP (`/address/**`) como rota anônima do `APP-WEB` (aprovada). Alternativa: o app não consulta o CEP e o USERS completa o endereço (comportamento atual) | Melhora o formulário, mas abre uma rota pública que consulta o ViaCEP (abuso → limitação de taxa na 013) |
| 2026-12-06 | **D4 — Segredo do client `cinegate_customer_app` dentro do app** (aprovada) | Inevitável num app de navegador com o OAuth2 legado (client público sem PKCE). É de demonstração e o escopo é limitado (`customer`, rotas do `APP-WEB`); o tratamento certo (PKCE/JWT) é da 006/013 e vai para o BACKLOG |
| 2026-12-06 | **D5 — Job do Flutter no CI** (aprovada) | Mantém o app verificável como o backend; aumenta o tempo do CI |
| 2026-12-06 | **D6 — Evidências visuais** (capturas da verificação manual) no repositório (aprovada) | Registra que a jornada foi vista funcionando; alternativa: só o registro em texto |
| 2026-12-06 | Risco: token e refresh token no `localStorage` (alvo de XSS) | Aceito para a demonstração; cookies `HttpOnly`/BFF entram na 013 (BACKLOG) |
| 2026-12-06 | Risco: até a 034, o pagamento não fecha pela tela (é feito pela collection) | A 034 vem logo depois e transforma a `checkoutUrl` numa tela do parceiro |
| 2026-12-06 | Risco: o mapa de assentos é uma grade deduzida dos códigos (sem corredores ou geometria) | O layout real vem da 009; o widget do mapa já nasce separado, para ser trocado |
| 2026-12-06 | `intl` fixado em `0.19.0` | Versão exigida pelo `flutter_localizations` do Flutter 3.24.5 |
| 2026-12-06 | `flutter_markdown` (termo de uso) está descontinuado no pub.dev, mas funciona no Flutter 3.24 | Troca por outro renderizador no BACKLOG |
| 2026-12-06 | D3: a rota de CEP precisa também de `/check-rules$` no `APP-WEB` (o POSTAL-CODE valida o `rulesCode` no RULES com o token e o Access-Code recebidos), e o app envia o `rulesCode` do POSTAL-CODE | Sem isso o CEP responde erro ao app; o `rulesCode` é de demonstração como o segredo do client (D4) |
| 2026-12-06 | **Bug encontrado na verificação:** a resposta do CEP saía com dois `Access-Control-Allow-Origin` (ROUTER + `*` do `@CrossOrigin` legado do POSTAL-CODE) e o navegador a recusava. O `CorsFilter` do ROUTER passa a descartar os headers `Access-Control-*` dos serviços (e soma o `Vary`); teste que falhava antes | O ROUTER é o único dono da política de CORS; tirar o `@CrossOrigin` dos serviços fica no BACKLOG (limpeza) |
| 2026-12-06 | Assentos com nó de acessibilidade próprio (código + estado, botão) | A verificação no navegador mostrou que o leitor de tela só lia a legenda da sala (RF010) |
| 2026-12-06 | Os assentos escolhidos sem login voltam com o cliente depois do login (`?seats=` na URL de retorno) | Achado da verificação: o cliente perdia a seleção |
| 2026-12-06 | O `chargeId` não vem na resposta do pedido; a demonstração o tira do código PIX ou da `checkoutUrl` (como a collection) | A spec 034 fecha o pagamento pela tela do parceiro; nada muda no contrato |
| 2026-12-06 | `start-app.sh` compila sem service worker (`--pwa-strategy=none`) | O cache do service worker escondia o build novo no reload |
| 2026-12-07 | **Pedido do usuário depois da conclusão:** o app roda num container (`Dockerfile` multi-stage: build na imagem `ghcr.io/cirruslabs/flutter:3.24.5`, servido por `nginx:1.27-alpine`; serviço `cinegate-app` do `docker-compose.yml`, profile `app`, porta 4200). O `serve-web.py` foi removido; o `~/flutter` do host fica para desenvolvimento e testes | Mais próximo do deploy de produção (imagem estática atrás de um nginx); o profile mantém o `up -d` da infraestrutura como estava. `--dart-define` vira argumento de build (uma imagem por ambiente; `config.json` lido em tempo de execução fica no BACKLOG) |
| 2026-12-06 | Corrida conhecida `409 5020` (expiração × alteração do pedido) apareceu uma vez na pasta 20 da collection (`Choose Ticket Type After Expiration`); a pasta rodada de novo passou | Pré-existente (spec 033, BACKLOG), intermitente, sem relação com o app; o item do BACKLOG foi ampliado |

## Registro de execução

| Data | O que foi feito | Verificação |
|---|---|---|
| 2026-12-06 | Rascunho | — |
| 2026-12-06 | Aprovada (D1–D6) | — |
| 2026-12-06 | ROUTER: `CorsFilter` (preflight antes do controle de acesso, origens por `router.cors.allowed-origins`, headers CORS dos serviços descartados), `CorsConfig` removido; seed do `APP-WEB` com `/address$` e `/check-rules$` (também aplicado no banco local) | `CorsFilterTest` (7); ROUTER 77 testes; ao vivo: preflight 200 para `localhost:4200`, 403 para outra origem, um único `Allow-Origin` na resposta |
| 2026-12-06 | App `frontend/cinegate-app`: tema, fontes embutidas, rotas, ARB pt, sessão OAuth2, cliente HTTP, telas R3–R10, CEP no cadastro | `flutter analyze` sem avisos; `flutter test` 31 testes (domínio 10, cliente HTTP 8, telas 13) |
| 2026-12-06 | `start-app.sh` + `serve-web.py`; job `frontend-app` no CI; collection: 3 requisições novas na pasta 16 (CEP pelo app, preflight permitido e negado), gerador da Postman aceita `options` e asserts de header | Bruno completa: 295 requisições / 628 asserts, 1 falha intermitente conhecida (5020, pasta 20), que passou ao repetir a pasta (46/92/0); antes das requisições novas, 292/622/0 |
| 2026-12-06 | `./mvnw clean package` | BUILD SUCCESS, 722 testes (715 + 7 do CORS) |
| 2026-12-07 | `down -v` + `start-all.sh`: seed do `APP-WEB` com `/address$` e `/check-rules$` conferido no banco novo | Bruno completa: 295 requisições / 628 asserts / 0 falhas |
| 2026-12-06 | **Verificação manual no Chrome** (headless, guiado pelo DevTools Protocol, com a plataforma no ar e o app na porta 4200), capturas em `resources/specs/evidencias/014/`: início (01, 15 celular); cadastro com o endereço pelo CEP (02) → confira o e-mail (03) → link do Mailpit abre o app e valida (04); mapa (05) → login (06) → volta com os assentos (06b) → tipos (07) → pagamento (08) → PIX com QR (09) → cobrança aprovada no simulador → pago, ingressos e nota (10) → cancelar com motivo "Outro" + comentário (11) → estornado (12); meus pedidos (13); perfil com CPF mascarado (14); pedido no celular (16); cartão: checkout do cinema (17) → aprovado → pago; cancelar antes de pagar (18, 19) | Todas as etapas ok. Cobertos só pelos testes de widget, não pelo navegador: venda com o filme começado (aceite, sala cheia `5027`), `5026` no `pay`, sem botão de cancelar depois de 15 min, reserva expirando na tela e termo novo no perfil (não há sessão começada nem termo novo nos dados locais) |
| 2026-12-07 | App em container (pedido do usuário): `Dockerfile` multi-stage + `nginx.conf` + `.dockerignore` em `frontend/cinegate-app`, serviço `cinegate-app` (profile `app`) no `docker-compose.yml`, `start-app.sh` com `docker compose`, `status.sh` mostra o container, `serve-web.py` removido, passo `docker build` no job `frontend-app` do CI | Build da imagem ~50 s (imagem final 73 MB, container ~8 MB de RAM, healthy); nginx: rotas do app → `index.html`, arquivo inexistente → 404, gzip, `no-cache` + ETag (304); Chrome headless com a plataforma no ar: início com as sessões pelo ROUTER (captura `20-container-nginx.png`), `/account/verify?token=...` aberto direto mostra a confirmação, `/orders` sem login leva ao login |
