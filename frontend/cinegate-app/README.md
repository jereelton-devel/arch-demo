# cinegate-app — app do cliente final (spec 014)

App Flutter **web** onde o cliente final se cadastra, escolhe a sessão e os assentos, compra e acompanha os
pedidos. Ele fala **só com o CINEGATE-ROUTER**, com o Access-Code `APP-WEB` e o client OAuth2 `cinegate_customer_app`
(spec 015). Não tem regra de negócio própria: só mostra o que o backend decide (janela de venda, 15 min para cancelar)
e traduz os `errorCode` em mensagens. O pagamento acontece no ambiente do parceiro (spec 026): o app abre o checkout
do cinema ou mostra o PIX e acompanha o pedido até o parceiro avisar.

Identidade visual "Sala escura": `resources/planning/identidade-visual-frontend.md`.

## Subir

Pré-requisitos: a plataforma no ar (`resources/support/scripts/start-all.sh`) e o Docker. O app roda no container
`cinegate-app` (serviço do `docker-compose.yml`, profile `app`): o `Dockerfile` compila o app na imagem
`ghcr.io/cirruslabs/flutter:3.24.5` e copia o `build/web` para um `nginx:1.27-alpine` (`nginx.conf`: `index.html` nas
rotas do app, `index.html` e bootstrap sem cache, gzip, `/healthz`). O Flutter do host (`~/flutter`) só é preciso para
desenvolver e rodar os testes.

```bash
resources/support/scripts/start-app.sh            # imagem Docker (build web + nginx) em http://localhost:4200
resources/support/scripts/start-app.sh --no-build # sobe a última imagem, sem rebuild
resources/support/scripts/start-app.sh --stop
```

Use a porta **4200**: é a origem liberada no CORS do ROUTER (`router.cors.allowed-origins`) e a do link do e-mail de
validação (`users.verification.link`). Logs: `docker logs cinegate-app` (nginx) e
`resources/support/.run/logs/cinegate-app-build.out` (build da imagem).

Para desenvolver com hot reload: `cd frontend/cinegate-app && flutter run -d chrome --web-port 4200`.

## Configuração (`--dart-define`)

| Variável | Padrão (demonstração) | Uso |
|---|---|---|
| `API_BASE_URL` | `http://localhost:33001` | ROUTER (o único endereço do backend que o app conhece) |
| `APP_ACCESS_CODE` | `APP-WEB` | Access-Code do app |
| `APP_CLIENT_ID` / `APP_CLIENT_SECRET` | `cinegate_customer_app` / segredo de demonstração | Client OAuth2 do app (D4: num app de navegador o segredo não é segredo; PKCE no BACKLOG) |
| `APP_RULES_CODE` | `XYZ12345` | `rulesCode` da consulta de CEP no cadastro (D3) |

O `start-app.sh` repassa essas variáveis como argumentos de build da imagem quando estão no ambiente (o valor fica
compilado no app: uma imagem por ambiente).

## Telas

| Rota | Tela | Backend |
|---|---|---|
| `/` | Cinemas e sessões, com os selos "começou há X min" e "vendas encerradas" | `GET /partners`, `GET /partners/{id}/showtimes` |
| `/partners/:pid/showtimes/:sid` | Mapa de assentos (até 10), reserva (login antes; os assentos voltam com `?seats=`) e aceite da entrada com o filme começado | `GET .../showtimes/{id}`, `POST /orders` (`Idempotency-Key`) |
| `/orders/:id` | Pedido, conforme o status: tipos de ingresso e confirmação, meio de pagamento, checkout do cinema ou PIX (QR + copia e cola, consulta a cada 3 s), ingressos e nota, cancelamento (antes de pagar, ou pago em até 15 min com motivo), estorno | `PUT /orders/{id}/tickets`, `POST .../confirm`, `POST .../pay`, `POST .../cancel` |
| `/orders` | Meus pedidos | `GET /orders` |
| `/login` | Login (volta para `?from=`), reenvio do e-mail para a conta não validada | `POST /oauth/token` (`password`) |
| `/sign-up` | Cadastro: dados pessoais, CPF validado, endereço mostrado pelo CEP, aceite do termo vigente | `GET /accounts/terms`, `POST /address`, `POST /accounts/sign-up` |
| `/account/check-email`, `/account/verify?token=` | Confira seu e-mail; link do e-mail de validação | `POST /accounts/verification[/resend]` |
| `/profile` | Perfil (CPF mascarado), aviso e aceite de termo novo, sair | `GET/PUT /accounts/me`, `POST /accounts/me/terms` |

`/orders` e `/profile` exigem login (redirecionam para `/login?from=...`).

## Pagar na demonstração (até a spec 034)

A tela do checkout do parceiro ainda não existe (spec 034). Com o pedido em "Aguardando pagamento", aprove a cobrança
no simulador, e o app mostra o pedido pago em poucos segundos:

```bash
# chargeId: PIX -> o meio do código "PIX-PARTNER-SIM|<chargeId>|valor"; cartão -> .../charges/<chargeId>/pay da checkoutUrl
curl -X POST -H 'X-Api-Key: cine-demo-api-key-0001' -H 'Content-Type: application/json' \
  -d '{"outcome":"APPROVED"}' http://localhost:33010/partner-simulator/api/demo/charges/<chargeId>/pay
```

Os cenários da collection Bruno (`18 Journeys`) fazem o mesmo.

## Estrutura

```
lib/
  config/     AppConfig (--dart-define)
  api/        ApiClient (Access-Code, Bearer, 401 -> refresh e repete), CineGateApi (rotas do APP-WEB), ApiError
  session/    Session (token anônimo, login, refresh, logout) e TokenStore (shared_preferences)
  models/     JSON do backend (datas UTC sem zona -> DateTime UTC)
  domain/     regras de exibição: grade de assentos, janela de venda (033), 15 min para cancelar, CPF, formatos
  theme/      tokens e tema Material 3 escuro
  ui/         telas, widgets e messages.dart (errorCode -> texto do ARB)
  l10n/       app_pt.arb: todos os textos do cliente (pt-BR); gerado por `flutter gen-l10n`
assets/fonts/ Bebas Neue e Inter embutidas (OFL)
test/         unitários (domínio, cliente HTTP com MockClient) e de widget (FakeApi, sem rede)
```

## Testes

```bash
cd frontend/cinegate-app
flutter analyze
flutter test
```

Rodam no CI (job `frontend-app`). A verificação ponta a ponta no navegador, com a plataforma no ar, está registrada na
spec 014, com as capturas em `resources/specs/evidencias/014/`.

## Pontos de atenção

- **Textos do cliente só no ARB** (`lib/l10n/app_pt.arb`), nunca fixos em Dart. Código de erro novo do backend: chave
  `error_<código>` no ARB e uma linha em `lib/ui/messages.dart`.
- **Token no `localStorage`** (via `shared_preferences`): aceito para a demonstração; cookies `HttpOnly`/BFF no BACKLOG.
- **O CORS é do ROUTER:** origem nova (outra porta, outro frontend) entra em `router.cors.allowed-origins`. O ROUTER
  descarta os headers CORS que os serviços mandam.
- **Header novo enviado pelo app** precisa entrar nos `Access-Control-Allow-Headers` do `CorsFilter` do ROUTER.
- **Mapa de assentos** deduzido dos códigos (fila = letra, coluna = número); o layout real da sala vem da spec 009.
- O build do `start-app.sh` é sem service worker (`--pwa-strategy=none`), para que um build novo apareça no reload.
