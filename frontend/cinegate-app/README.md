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

A vitrine (Em cartaz, filme, cinemas e preços) mostra só as sessões que ainda podem ser compradas: com a venda
encerrada (40 min antes do fim, spec 033) ou já terminada, a sessão sai da lista, e o filme sem nenhuma sessão à venda
sai de Em cartaz. Só o link direto de uma sessão (`/partners/:pid/showtimes/:sid`) ainda mostra "Vendas encerradas".

| Rota | Tela | Backend |
|---|---|---|
| `/` | **Em cartaz** (spec 036): banner 16:9 dos destaques (imagem, GIF ou vídeo, carrossel de 6 s), seletor "Você está em" (cidade no `localStorage`) e um card por filme (cartaz 2:3, cinemas, próxima sessão, "a partir de"), 20 por página (`?page=`) | `GET /partners`, `GET /partners/{id}/showtimes` |
| `/movies/:slug` | Filme: ficha enviada pelo parceiro (classificação indicativa com as cores oficiais e descritores, gêneros, duração, ano, país, sinopse com "Ler mais", direção, elenco, distribuidora, trailer em diálogo ou link), campo ausente não aparece; sinopse à direita no desktop, embaixo no celular; cada horário com o botão "Comprar" abaixo do preço, que abre os assentos; cinemas que exibem (os da cidade escolhida primeiro) e os horários de cada um, com os selos "começou há X min" e "vendas encerradas"; o horário abre os assentos | idem |
| `/cinemas`, `/cinemas/:pid` | Cinemas da cidade com o endereço e o número de sessões à venda; cinema com "Como chegar" (mapa externo) e as sessões por filme, só as que ainda podem ser compradas (encerradas e terminadas ficam fora) | idem |
| `/cities` | Cidades com cinema; escolher a cidade volta para Em cartaz | `GET /partners` |
| `/prices` | Faixa de preço por tipo de ingresso em cada cinema (das sessões à venda) e o aviso "Clientes VIP: em breve" (regra na spec 037) | idem |
| `/partners/:pid/showtimes/:sid` | Mapa de assentos (até 10), reserva (login antes; os assentos voltam com `?seats=`) e aceite da entrada com o filme começado | `GET .../showtimes/{id}`, `POST /orders` (`Idempotency-Key`) |
| `/orders/:id` | Pedido, conforme o status: tipos de ingresso e confirmação, meio de pagamento, checkout do cinema ou PIX (QR + copia e cola, consulta a cada 3 s), ingressos e nota, cancelamento (antes de pagar, ou pago em até 15 min com motivo), estorno | `PUT /orders/{id}/tickets`, `POST .../confirm`, `POST .../pay`, `POST .../cancel` |
| `/orders` | Meus pedidos, 20 por página, paginados no servidor (`?page=`) | `GET /orders?page&size` (`X-Total-Count`) |
| `/login` | Login (volta para `?from=`), reenvio do e-mail para a conta não validada, "Esqueci minha senha" | `POST /oauth/token` (`password`) |
| `/sign-up` | Cadastro: dados pessoais, CPF validado, endereço mostrado pelo CEP, aceite do termo vigente | `GET /accounts/terms`, `POST /address`, `POST /accounts/sign-up` |
| `/account/check-email`, `/account/verify?token=` | Confira seu e-mail; link do e-mail de validação | `POST /accounts/verification[/resend]` |
| `/profile` | Perfil (CPF mascarado), aviso e aceite de termo novo, sair; seções "E-mail" (novo e-mail com a senha atual, pendente com "Cancelar a troca") e "Senha" (troca e entra de novo sozinho com a senha nova) (spec 017) | `GET/PUT /accounts/me`, `POST /accounts/me/terms`, `POST`/`DELETE /accounts/me/email`, `PUT /accounts/me/password` |
| `/account/forgot-password[?email=]` | Esqueci minha senha: resposta igual para qualquer e-mail; "Já tenho o código" (spec 017) | `POST /accounts/password/forgot` |
| `/account/reset-password[?token=]` | Senha nova pelo link do e-mail (ou o código digitado), com confirmação | `POST /accounts/password/reset` |
| `/account/confirm-email[?token=]` | Confirma o e-mail novo pelo link que chegou nele (ou o código) | `POST /accounts/email/confirmation` |
| `/link-expired` | Link expirado ou inválido: destino do link curto vencido ou desconhecido (spec 041); leva ao login ou ao início | — |

`/orders` e `/profile` exigem login (redirecionam para `/login?from=...`). Menu: barra no topo (Em cartaz, Cinemas,
Cidades, Preços, Meus pedidos, Perfil/Entrar) e menu lateral abaixo de 720 px. Rodapé em todas as telas
(`AppFooter`, dentro do `AppShell`): menu, links da conta (Entrar/Criar conta ou Meus pedidos/Perfil), termo de uso
vigente num diálogo (`GET /accounts/terms`) e o aviso de plataforma demonstrativa.

## Pagar na demonstração

O pagamento acontece no **Cine Demo**, o site do parceiro simulado (spec 034, `simulators/cinema/cine-demo`, porta 4300; suba os
dois com `start-app.sh`):
- **Cartão de crédito:** o app abre a `checkoutUrl` (`http://localhost:4300/checkout/<chargeId>`) em outra aba; use um
  cartão de teste mostrado na própria tela (`4111 1111 1111 1111` aprovado, `4000 0000 0000 0002` recusado).
- **Cartão de débito** (spec 043): o mesmo checkout, com o cartão virtual gerado no Banco Demo
  (`http://localhost:4400`, menu "Cartão"); o banco debita na hora ou recusa com o motivo.
- **PIX:** copie o "copia e cola" no app e pague no Banco Demo (`http://localhost:4400`, "Pagar com Pix", spec 042).

O app mostra o pedido pago em poucos segundos (consulta a cada 3 s). Sem a tela, a cobrança também pode ser aprovada
pelo controle de demonstração do simulador (`POST /partner-simulator/api/demo/charges/<chargeId>/pay
{"outcome":"APPROVED"}` com `X-Api-Key`), como fazem os cenários da collection Bruno (`18 Journeys`).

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
- **Mídia dos filmes** (spec 036): o app carrega a URL que o parceiro envia (`posterUrl`, `bannerUrl`). No navegador o
  Flutter (CanvasKit) lê a imagem por XHR, então o servidor da mídia precisa de CORS (o nginx do Cine Demo libera
  `/media/`). Sem URL ou com erro, o cartaz vira o placeholder com a inicial e o banner, o padrão da plataforma. O tipo
  vem da extensão (`.gif` animação; `.mp4`/`.webm` vídeo sem som, em loop, pelo `video_player`).
- **Filmes agrupados pelo título normalizado** (sem acento, minúsculas): é o que existe até o catálogo da 008.
- **Cidade escolhida** no `localStorage` (`cinegate.city`); cinema sem endereço só aparece em "Todas as cidades".
