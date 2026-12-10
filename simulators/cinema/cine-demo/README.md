# cine-demo — site do parceiro simulado "Cine Demo" (spec 034)

App **Angular** que faz o papel do site de um cinema parceiro. É a tela do PARTNER-SIMULATOR, um sistema
**externo** à plataforma: fala só com o simulador (porta 33010), nunca com o ROUTER. Tem identidade própria (tema
claro, `resources/planning/identidade-visual-frontend.md`) para ficar claro que o cliente saiu do CineGate.

Angular é exclusivo deste app (decisão do usuário, 2026-12-07); os frontends da plataforma são Flutter.

Duas áreas:
- **Cliente (pública):**
  - `/checkout/<chargeId>`: checkout do cartão. É a `checkoutUrl` da cobrança, aberta pelo app CineGate. Mostra
    resumo, contagem do prazo, formulário com validação (Luhn, validade, CVV) e os cartões de teste. Cobrança
    `DEBIT_CARD` (spec 043): "Pagamento no débito", sem cartões de teste, com a dica do cartão virtual do Banco Demo;
    a recusa do banco mostra o motivo (`checkout.declined.<reason>`) e o formulário continua para tentar de novo.
  - O PIX **não** é pago aqui: desde a spec 042 o cliente paga no banco dele (Banco Demo, `simulators/bank/bank-demo`), que
    avisa o cinema. Uma cobrança PIX aberta no checkout mostra só esse aviso.
  - Os dados do cartão vão só ao simulador, que não os grava nem registra em log.
- **Back-office do cinema (`/admin`, chave `X-Api-Key`):**
  - Sessões: criar, cancelar, mapa da sala, venda e liberação no balcão, reservas.
  - Cobranças: aprovar, recusar, aprovar sem nota, aprovar atrasado, emitir a nota. Atualiza a cada 5 s.
  - Eventos enviados à plataforma: reenvio com o mesmo `eventId` e envio avulso perturbado.
  - Controles de demonstração: falhas injetadas, tempo de reserva, expirar agora.
  - A chave fica só no `sessionStorage`. O interceptor envia `X-Back-Office: true`, para a tela não consumir as
    falhas armadas para a plataforma.

## Subir

Pré-requisitos: o simulador no ar (`resources/support/scripts/start-all.sh`) e o Docker. O `Dockerfile` compila na
imagem `node:26.14.0-alpine` (`npm ci` + `ng build`) e serve o `dist/cine-demo/browser` com `nginx:1.27-alpine`
(`nginx.conf`: `index.html` nas rotas do app, bundles com hash em cache longo, `/healthz`).

```bash
resources/support/scripts/start-app.sh cine-demo            # só o Cine Demo em http://localhost:4300
resources/support/scripts/start-app.sh                      # os três apps (cinegate-app :4200, cine-demo :4300, bank-demo :4400)
resources/support/scripts/start-app.sh --no-build cine-demo # última imagem, sem rebuild
resources/support/scripts/start-app.sh --stop cine-demo
```

Use a porta **4300**: é a origem liberada no CORS do simulador (`partner.cors.allowed-origins`) e a da `checkoutUrl`
(`partner.checkout-base-url`). Para outra porta, ajuste `PARTNER_CORS_ALLOWED_ORIGINS` e `PARTNER_CHECKOUT_BASE_URL`
no simulador. O endereço do simulador e a chave de demonstração ficam em `src/environments/environment.ts`, compilados
no build.

## Desenvolver e testar

Node 26.14.0 (LTS) em `~/.node`, fora do PATH. Versões fixadas no `package.json` e no `package-lock.json`: Angular
22.3, TypeScript 6.0, Vitest 5.1 + jsdom.

```bash
export PATH=~/.node/bin:$PATH
cd simulators/cinema/cine-demo
npm ci
npm start          # ng serve em http://localhost:4300 (recarrega ao salvar)
npm test           # Vitest + jsdom, sem navegador e sem rede
npx ng build       # build de produção (TypeScript e templates estritos; sem avisos)
```

Testes: domínio (`card`, `format`, `seat-map`), textos (`i18n`), serviços HTTP com `HttpTestingController`
(`checkout-api`, `api-key`), e telas com serviços falsos (`checkout`, `charges`, `showtime-detail`). Também
rodam no CI (job `frontend-cine-demo`).

## Estrutura

```
src/
  environments/   endereço do simulador e chave de demonstração
  styles.css      tema do Cine Demo (variáveis CSS, botões, formulários, tabelas, selos de status)
  app/
    app.ts, app.routes.ts, app.config.ts   moldura, rotas e providers (zoneless, HttpClient com interceptor)
    models.ts     contratos JSON do simulador
    domain/       cartão (Luhn, formatação), datas/valores, mapa da sala
    i18n/         pt-BR.json (todos os textos) + serviço I18n e pipe `t`
    api/          CheckoutApi (público), PartnerApi (back-office), chave/interceptor/guard, erros → mensagens
    ui/           home, checkout, contagem, resumo; admin/ (acesso, sessões, detalhe, cobranças, eventos, demonstração)
public/fonts/     Poppins SemiBold/Bold (licença OFL)
public/media/     mídia de demonstração dos filmes (spec 036): posters/<slug>.png (600×900) e banners/<slug>.png|gif|webm
                  (16:9); ilustrações próprias geradas para a demonstração, sem direitos de terceiros
```

## Pontos de atenção

- **Mídia dos filmes** (spec 036): o nginx serve `/media/` com `Access-Control-Allow-Origin: *` (o app CineGate, em
  outra origem, lê as imagens por XHR) e os tipos declarados (`video/webm`). O simulador aponta as sessões de
  demonstração para `partner.demo.media-base-url` (padrão `http://localhost:4300/media`). No back-office, o detalhe da
  sessão edita o cartaz e o banner com pré-visualização (`PUT /demo/showtimes/{id}/media`) e a ficha do filme
  (`PUT /demo/showtimes/{id}/movie`, todos os campos opcionais; listas uma por linha), e a barra mostra o cinema
  da chave usada e onde ele fica: "Cinema: Cine Demo · Bela Vista, São Paulo – SP" com `cine-demo-api-key-0001`,
  "Cinema: Cine Demo Centro · Centro, Rio de Janeiro – RJ" com `cine-centro-api-key-0001`.

- O simulador grava `LocalDateTime` em UTC sem zona: o app lê esses horários como UTC (`parseUtc`) e mostra no fuso
  do navegador.
- O código PIX tem `|`: ele vai codificado na URL (`%7C`), senão o Tomcat responde 400.
- Textos do cliente só no `pt-BR.json`, nunca fixos nos componentes. Um idioma novo é outro JSON (BACKLOG, idioma do
  cliente).
