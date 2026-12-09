# 036 — Vitrine do app do cliente: menu, cinemas por cidade, mídia dos filmes e paginação

- **Status:** concluida (R1–R13 em 2026-12-07, D1–D7; acréscimo **R14 — ficha do filme**, aprovado e concluído em
  2026-12-07, D8)
- **Data:** 2026-12-07
- **Origem:** ajustes pedidos pelo usuário sobre o app da spec 014 (2026-12-07); RF007 (personalização da interface),
  RF003/RF004 em parte (localização do cinema e imagem do filme enviadas pelo parceiro, antes do catálogo da 008)
- **Serviços afetados:** `frontend/cinegate-app` (Flutter); CINEGATE-PARTNER-INTEGRATION (endereço do cinema, mídia
  da sessão repassada); CINEGATE-PARTNER-SIMULATOR e `frontend/cine-demo` (mídia da sessão); CINEGATE-ORDER
  (paginação opcional da lista de pedidos); CINEGATE-ROUTER (header exposto no CORS e seed do Access-Code do 2º cinema);
  CINEGATE-AUTHORIZATOR (seed do client OAuth2 do 2º cinema)
- **Depende de:** 014, 034 (concluídas)

## Contexto

Pedidos do usuário (2026-12-07) sobre o app CineGate:
1. Menu na página inicial com **Em cartaz**, **Cinemas**, **Cidades (UF)** e **Preços** (para usuários VIP).
2. Não está claro **onde o usuário escolhe o cinema e a localidade**. Hoje a tela inicial lista cada parceiro (para a
   plataforma, um parceiro = um cinema) como uma seção com as sessões, sem filtro; o parceiro não tem endereço
   (só `id`, `code`, `name`).
3. Os anúncios (cards das sessões) não têm **imagem do filme/evento**, e o banner da tela inicial precisa de espaço
   para **mídia em paisagem** (imagem, animação ou vídeo).
4. **Paginação** nas listas longas (mais de 20 itens).

Decisões do usuário (2026-12-07), sobre as perguntas da análise:
- **Preços VIP:** por ora só o item de menu e uma página de preços; o benefício VIP (quem é VIP, qual vantagem) vira
  spec própria no ROADMAP.
- **Localização:** nasce no cadastro do parceiro (PARTNER-INTEGRATION): endereço do cinema com CEP, cidade e UF.
  Um parceiro = um cinema até a 008/029 criarem a hierarquia parceiro → cinemas.
- **Imagem do filme:** o **parceiro envia** na sessão (`posterUrl` retrato e `bannerUrl` paisagem); o simulador guarda
  e o back-office do Cine Demo permite informar. Com o catálogo (008), a imagem passa ao filme do catálogo.
- **Banner:** carrossel com os **destaques das sessões** em cartaz que têm `bannerUrl` (imagem, GIF ou vídeo MP4/WebM),
  e um banner padrão da plataforma quando não houver nenhum.

## Escopo

- Dentro:
  - menu principal do app (barra no desktop, menu lateral no celular): Em cartaz, Cinemas, Cidades, Preços, além de
    Meus pedidos e Perfil, que já existem;
  - escolha da cidade (UF) persistida no app e usada como filtro em Em cartaz e Cinemas;
  - páginas novas: Em cartaz (por filme), filme (cinemas e horários), Cinemas, cinema (endereço e sessões), Cidades,
    Preços;
  - mídia: cartaz nos cards, banner em paisagem na tela inicial com imagem/animação/vídeo, placeholder quando faltar;
  - endereço do cinema no PARTNER-INTEGRATION (coluna, seed, DTO) e `posterUrl`/`bannerUrl` na sessão (simulador →
    PARTNER-INTEGRATION → app);
  - paginação (20 por página) nas listas longas;
  - mídia de demonstração **gerada** (ilustrações próprias, sem cartaz real de filme, sem direitos de terceiros),
    hospedada pelo site do parceiro (Cine Demo, `:4300/media/...`), como um cinema real hospedaria a dele.
- Fora (BACKLOG/ROADMAP):
  - benefício e preço VIP (spec nova, a numerar no ROADMAP);
  - catálogo de filmes, sinopse, classificação indicativa e trailer (008);
  - hierarquia parceiro → vários cinemas e cadastro do endereço pelo portal (008/029);
  - busca por proximidade/geolocalização (IMPL de geolocalização, BACKLOG);
  - upload de imagem para a plataforma (a plataforma só recebe a URL do parceiro);
  - banner editável pelo operador (console 035).

## Requisitos

### App CineGate (Flutter)

- [x] **R1 — Menu principal.** Itens: **Em cartaz** (início), **Cinemas**, **Cidades**, **Preços**, mais **Meus
  pedidos** e **Perfil**/Entrar. No desktop, barra no topo (como hoje); abaixo de ~720 px, menu lateral (drawer) com
  os mesmos itens. Item ativo destacado. Rotas: `/`, `/movies/:slug`, `/cinemas`, `/cinemas/:partnerId`, `/cities`,
  `/prices`; as atuais continuam.
- [x] **R2 — Cidade escolhida.** Seletor "Você está em: <Cidade – UF>" no topo da tela inicial e na página Cinemas,
  com as cidades que têm cinema, além de "Todas". A escolha fica no `localStorage`. Sem escolha: "Todas". Na
  primeira visita, com mais de uma cidade, um aviso convida a escolher.
- [x] **R3 — Em cartaz (tela inicial).**
  - Banner (R7) no topo.
  - Abaixo, os **filmes** em cartaz na cidade escolhida, agrupados pelo título normalizado (mesmo filme em vários
    cinemas = um card), com o cartaz, o título, os cinemas que exibem, o próximo horário e o "a partir de R$".
  - Clicar abre a página do filme (R4).
- [x] **R4 — Página do filme.** Banner/cartaz do filme e, por **cinema** (nome, bairro/cidade), os horários
  disponíveis com os selos da janela de venda (spec 033). O horário leva à tela atual de assentos. Este passo deixa
  explícita a escolha do cinema.
- [x] **R5 — Cinemas e Cidades.**
  - **Cinemas:** lista com nome, endereço (logradouro, número, bairro, cidade – UF, CEP) e quantidade de sessões
    ainda à venda, filtrada pela cidade.
  - **Página do cinema:** endereço, botão "Como chegar" (abre o mapa externo com o endereço) e as sessões agrupadas
    por filme, **só as que ainda podem ser compradas** (2026-12-09): sessão com a venda encerrada ou já terminada
    não aparece, e o filme sem nenhuma sessão à venda sai da página.
  - **Cidades:** lista "Cidade – UF" com a quantidade de cinemas. Clicar escolhe a cidade e volta a Em cartaz.
- [x] **R6 — Preços.**
  - Por cinema: os tipos de ingresso (Inteira, Meia estudante, Meia idoso, PCD) com a faixa de preço das sessões em
    cartaz (menor e maior).
  - Um bloco "Clientes VIP", com o texto "benefícios em breve" vindo do ARB, sem regra nem preço VIP.
- [x] **R7 — Banner com mídia.**
  - Área em paisagem (16:9; no celular, largura total), em carrossel com troca automática a cada 6 s, pausa ao
    passar o mouse ou ao tocar, e indicadores.
  - Cada slide é uma sessão em destaque com `bannerUrl` e mostra o título, o cinema e o botão "Ver horários".
  - O tipo da mídia vem da extensão da URL:
    - imagem (`.jpg`, `.png`, `.webp`);
    - animação (`.gif`, `.webp` animado);
    - vídeo (`.mp4`, `.webm`), sem som, em loop, com reprodução automática, usando o pacote `video_player`.
  - Sem destaque: banner padrão da plataforma (asset do app, gradiente da identidade com o logo), que mantém o
    espaço reservado.
- [x] **R8 — Imagem nos cards.**
  - Card de filme e de sessão com o cartaz em retrato (2:3).
  - Sem `posterUrl`, ou com erro ao carregar: placeholder com a inicial do filme no gradiente da identidade, e
    nunca o ícone de imagem quebrada.
  - Carregamento com fade; texto alternativo = título do filme (semântica para leitores de tela).
- [x] **R9 — Paginação.**
  - Listas com mais de 20 itens ganham paginação: 20 por página, controles "Anterior / 1 2 3 … / Próxima" e a
    página na URL (`?page=2`).
  - Vale para Em cartaz (filmes), sessões do cinema, Cinemas, Cidades, Meus pedidos e os horários de um filme por
    cinema.
  - Até 20 itens, sem controles.
  - Meus pedidos pagina no servidor (R12); as demais no app, porque o parceiro devolve a lista inteira.

### Backend

- [x] **R10 — Endereço do cinema (PARTNER-INTEGRATION).**
  - Colunas novas no `partners`: `postalCode`, `street`, `number`, `district`, `city`, `state` (UF, 2 letras).
  - `PartnerDto` ganha o bloco `address`. A lista `GET /partners` ganha o filtro opcional `?city=&state=`.
  - Endereço é dado público do cinema: não é dado pessoal.
  - O seed (`DemoPartnerLoader`) preenche o Cine Demo; bancos existentes recebem `ALTER` documentado no README.
  - O endereço vem do seed/configuração `partner.demo.address.*` até o portal (029).
- [x] **R11 — Mídia da sessão.**
  - O simulador guarda `posterUrl` e `bannerUrl` (opcionais, `varchar(500)`, só `http(s)`) na sessão e devolve os
    dois em `GET /showtimes` e `/showtimes/{id}`.
  - `POST /demo/showtimes` aceita os dois, e `PUT /demo/showtimes/{id}/media` altera depois.
  - O `DemoDataLoader` usa a mídia de demonstração do Cine Demo.
  - O PARTNER-INTEGRATION repassa os campos no `ShowtimeDto`: valida o esquema e descarta URL não `http(s)`, sem
    baixar nem guardar a imagem.
  - O back-office do Cine Demo ganha os campos no "criar sessão" e um "editar mídia" no detalhe, com pré-visualização.
- [x] **R12 — Pedidos paginados (ORDER).**
  - `GET /orders` aceita `page` (0..) e `size` (1–100) opcionais.
  - Com eles, devolve a página, do mais recente para o mais antigo, e os headers `X-Total-Count` e `X-Page`.
  - Sem eles, o comportamento atual continua (contrato da collection).
  - Header novo exposto no CORS do ROUTER (`Access-Control-Expose-Headers`).
- [x] **R13 — Segundo cinema de demonstração (para as cidades fazerem sentido).**
  - Um segundo parceiro, "Cine Demo Centro", em outra cidade, servido pelo **mesmo** simulador como outro cliente
    (inquilino pela `X-Api-Key`): sessões próprias, eventos assinados com as credenciais dele (client OAuth2
    `partner` e Access-Code `PTN-CINE-CENTRO`, segredo HMAC próprio).
  - Seeds no ROUTER, no AUTHORIZATOR e no PARTNER-INTEGRATION.
  - O back-office do Cine Demo escolhe o cinema pela chave usada no acesso.

- [x] **R14 — Ficha do filme (acréscimo de 2026-12-07, D8).** Pedido do usuário: "faltou um componente para mostrar a
  sinopse do filme"; escolhida a ficha completa, "o mais completo possível, porém nenhum campo obrigatório".
  - O parceiro envia, junto da sessão, o bloco opcional `movie`: título original, sinopse, classificação indicativa
    (`L`, `10`, `12`, `14`, `16`, `18`) com os descritores de conteúdo, gêneros, direção, elenco, país, ano,
    distribuidora e trailer (URL `http(s)`, como o banner). Todos os campos são opcionais.
  - Simulador: guarda a ficha na sessão, devolve em `GET /showtimes[/{id}]`, aceita no `POST /demo/showtimes` e altera
    em `PUT /demo/showtimes/{id}/movie` (corpo vazio remove). Ficha inválida → 400 `9023`. Os filmes de demonstração
    ganham fichas fictícias (nomes inventados), umas completas e outras parciais.
  - PARTNER-INTEGRATION: repassa o bloco no `ShowtimeDto`, saneando campo a campo (campo inválido vira `null`, listas
    limitadas, trailer só `http(s)`), sem rejeitar a sessão; ficha toda vazia → `movie: null`.
  - App, página do filme: cartaz, título e título original, selo da classificação com as cores oficiais e os
    descritores, gêneros, duração, ano e país, sinopse com "Ler mais", direção, elenco, distribuidora e o botão
    "Trailer" (vídeo MP4/WebM toca num diálogo com controles; outra URL abre fora do app). Campo ausente não aparece.
    Mesmo filme em vários cinemas: a ficha junta os campos enviados (o primeiro valor de cada campo).
  - Cine Demo: editor da ficha no detalhe da sessão (back-office), com os mesmos limites.
  - Formato e áudio da sessão (2D/3D, dublado/legendado) são da sessão, não do filme: ficam no BACKLOG.

## Contratos

PARTNER-INTEGRATION (via ROUTER, rotas anônimas já existentes do `APP-WEB`):

```
GET /huntercodexs/api/v1/cinegate/partners[?city=Campinas&state=SP]
[{ "id": "<uuid>", "code": "CINE-DEMO", "name": "Cine Demo",
   "address": { "postalCode": "01310-100", "street": "Av. Paulista", "number": "1000", "district": "Bela Vista",
                "city": "São Paulo", "state": "SP" } }]

GET /huntercodexs/api/v1/cinegate/partners/{partnerId}/showtimes
[{ ..., "posterUrl": "http://localhost:4300/media/posters/o-ultimo-algoritmo.png",
        "bannerUrl": "http://localhost:4300/media/banners/o-ultimo-algoritmo.mp4" }]
```

- Os dois campos de mídia são opcionais e aparecem também no detalhe da sessão. Nenhum erro novo no PARTNER-INTEGRATION
  (`state` com formato inválido no filtro → 400 `8000`, o `INVALID_DATA` existente).
- Simulador: `posterUrl`/`bannerUrl` em `ShowtimeDto`/`ShowtimeDetailDto`, no corpo do `POST /demo/showtimes` e em
  `PUT /demo/showtimes/{id}/media` (`{posterUrl, bannerUrl}`, `X-Api-Key`; URL inválida → 400 `9022`).
- ORDER: `GET /orders?page=0&size=20` → lista + headers `X-Total-Count`, `X-Page`; `size` fora de 1–100 ou `page` negativo → 400
  `5000` (`INVALID_DATA` existente).
- Banco:
  - `cinegate_partner_integration.partners` ganha 6 colunas de endereço, anuláveis (parceiros antigos sem
    endereço aparecem em "Cidade não informada").
  - `cinegate_partner_simulator.showtimes` ganha `posterUrl` e `bannerUrl`, e o simulador ganha `tenant`
    (código do cinema) nas tabelas de sessões (R13).
- Propriedades: `partner.demo.cinemas[n].*` (PARTNER-INTEGRATION: código, nome, URL, endereço de cada cinema de
  demonstração; chave e segredo em `partner.api-keys[CODE]` e `partner.webhook-secrets[CODE]`);
  `partner.extra-tenants[n].*` (simulador: código, nome, chave, client OAuth2, Access-Code e segredo HMAC de cada cinema
  além do principal) e `partner.demo.media-base-url` (onde o simulador aponta a mídia de demonstração).
- Ficha do filme (R14), no simulador e repassada pelo PARTNER-INTEGRATION (`GET .../partners/{id}/showtimes[/{id}]`):

```
"movie": {
  "originalTitle": "The Last Algorithm",          ≤ 160
  "synopsis": "...",                               ≤ 2000
  "ageRating": "14",                               L | 10 | 12 | 14 | 16 | 18
  "contentDescriptors": ["Violência"],             até 10, cada ≤ 60
  "genres": ["Ficção científica", "Suspense"],     até 5, cada ≤ 40
  "director": "Helena Vasconcelos",                ≤ 160
  "cast": ["Rafael Monteiro", "Lúcia Andrade"],    até 20, cada ≤ 80
  "country": "Brasil",                             ≤ 60
  "releaseYear": 2026,                             1888..2100
  "distributor": "Distribuidora Demo",             ≤ 80
  "trailerUrl": "http://localhost:4300/media/trailers/x.webm"   ≤ 500, http(s)
}
```

  Simulador: `PUT /demo/showtimes/{id}/movie` (`X-Api-Key`; corpo = o bloco; vazio remove) e o bloco no
  `POST /demo/showtimes`; inválido → 400 `9023`. Banco: colunas `movie*` anuláveis em `showtimes` (listas numa coluna
  `varchar`, um item por linha). PARTNER-INTEGRATION: sem erro novo (saneia).
- App: dependência `video_player` (versão compatível com o Flutter 3.24.5, fixada no `pubspec.lock`); textos novos só
  no ARB.

## Plano

1. PARTNER-INTEGRATION: endereço (entidade com value object `CinemaAddress`, DTO, filtro por cidade, seed),
   testes de fluxo; `posterUrl`/`bannerUrl` no `ShowtimeDto` com saneamento de URL.
2. Simulador: mídia da sessão (colunas, DTOs, `PUT /demo/showtimes/{id}/media`), testes; inquilinos por chave (R13)
   com testes de isolamento (um cinema não vê sessão, reserva nem cobrança do outro).
3. Seeds do 2º cinema (ROUTER, AUTHORIZATOR, PARTNER-INTEGRATION); Bruno: pasta nova `22 Storefront` (endereço,
   filtro por cidade, mídia, 2º cinema isolado, pedidos paginados); Postman.
4. ORDER: paginação opcional da lista, testes de fluxo; ROUTER: header exposto no CORS (teste do `CorsFilter`).
5. Cine Demo: mídia gerada em `public/media` (cartazes PNG e banners PNG/GIF; vídeo só se houver como gerar sem
   ferramenta nova, senão o vídeo é verificado com uma URL pública de teste documentada), campos de mídia no
   back-office.
6. App: menu e drawer, cidade escolhida, rotas e páginas novas, cartaz/placeholder, banner com carrossel e vídeo,
   paginação; testes de widget (`FakeApi`) e unitários (agrupamento por filme, paginação, tipo da mídia).
7. Verificação no navegador (desktop e celular): menu, troca de cidade, filme → cinema → assentos, banner com imagem e
   vídeo, placeholder, paginação (com > 20 sessões criadas pelo controle de demonstração); capturas em
   `evidencias/036/`. Docs: matriz, ESTADO-ATUAL, ROADMAP (spec VIP), READMEs, identidade visual, ATUALIZACOES-PENDENTES.

## Critérios de aceite

- [x] Testes unitários e de fluxo: endereço e filtro por cidade, saneamento das URLs de mídia, mídia no simulador,
  isolamento dos inquilinos, pedidos paginados (com e sem parâmetros), CORS com o header exposto.
- [x] `flutter analyze` sem avisos e `flutter test` verdes (telas novas, paginação, placeholder, banner).
- [x] Cine Demo: `npm test` e `ng build` verdes.
- [x] `./mvnw clean package` verde; collection Bruno completa sem falhas; Postman regenerada.
- [x] Jornada no navegador: escolher a cidade → filme → cinema → horário → assentos, com cartaz e banner (imagem e
  vídeo), e uma lista com mais de 20 itens paginada.
- [x] Nenhum dado pessoal novo trafega (endereço é do cinema; mídia é do parceiro).

## Riscos e decisões

Para aprovação:

| Nº | Decisão proposta | Alternativa |
|---|---|---|
| D1 | Endereço como colunas no `partners` (um parceiro = um cinema) até a 008/029 | Tabela `cinemas` já agora (adianta a hierarquia da 008) |
| D2 | Filmes agrupados no app pelo título normalizado (sem acento, minúsculas, espaços), já que não há catálogo | Agrupar no backend (endpoint novo de "em cartaz" no PARTNER-INTEGRATION, agregando todos os parceiros) |
| D3 | Paginação no servidor só nos pedidos (cresce sem limite); nas demais listas no app, porque o parceiro devolve tudo | Paginar também `GET /partners/{id}/showtimes` (exige o parceiro paginar; muda o conector) |
| D4 | Segundo cinema no mesmo simulador, como inquilino pela `X-Api-Key` (sem JVM nova) | Segunda instância do simulador (outra porta e outro banco: +1 JVM, ~350 MB) ou ficar com um cinema só (cidades com um item) |
| D5 | `video_player` para o vídeo do banner (web e, no futuro, mobile) | `HtmlElementView` com `<video>` (só web, sem dependência) |
| D6 | Mídia de demonstração gerada (ilustrações próprias), servida pelo nginx do Cine Demo | Usar imagens/vídeos de bancos livres na internet (dependência externa na demonstração) |
| D7 | Página Preços sem regra VIP; spec "Cliente VIP" nova no ROADMAP (bloco 2) | Implementar VIP nesta spec |

| Data | Decisão / risco | Motivo |
|---|---|---|
| 2026-12-07 | Preços VIP só como página por ora; localização no cadastro do parceiro; imagem enviada pelo parceiro; banner com os destaques das sessões (decisões do usuário) | Respostas às perguntas da análise |
| 2026-12-07 | Risco: URL de mídia do parceiro é conteúdo externo exibido no app (rastreamento, conteúdo impróprio, HTTP misto em produção) | Aceito para a demonstração (só `http(s)`, sem baixar); em produção, proxy/cache de mídia e moderação → BACKLOG |
| 2026-12-07 | D1–D7 aprovadas como propostas | "aprovado, pode implementar a spec 036" |
| 2026-12-07 | Inquilino do simulador resolvido pela `X-Api-Key` num `ThreadLocal` (`TenantContext`); jobs e o checkout público rodam sem inquilino (enxergam todos); coluna `tenant` com default `CINE-DEMO`, então as sessões antigas continuam do Cine Demo | Um simulador só (D4), sem migrar dados |
| 2026-12-07 | Evento do 2º cinema assinado com as credenciais dele (token, Access-Code e segredo HMAC escolhidos pelo inquilino da sessão do evento); falhas injetadas (`/demo/faults`) também por inquilino | Isolamento de verdade: o ROUTER recusaria o evento com as credenciais do outro cinema |
| 2026-12-07 | Mídia inválida vinda do parceiro chega ao app como `null` (PARTNER-INTEGRATION saneia), e não como erro; no simulador, URL inválida → 400 `9022` | A plataforma não deve quebrar a vitrine por um campo opcional do parceiro |
| 2026-12-07 | Banner padrão como widget (gradiente da identidade + logo), não como imagem em `assets/` | Mesmo efeito, sem arquivo binário novo, e escala em qualquer tela |
| 2026-12-07 | Card de sessão (horário) sem cartaz: o cartaz fica no cabeçalho da página do filme e ao lado de cada filme na página do cinema | Na página do filme todos os horários são do mesmo filme; repetir o cartaz em cada horário só ocuparia espaço |
| 2026-12-07 | Horários de um filme por cinema (página do filme e do cinema) paginados localmente (20 por página, sem `?page=`); a página da URL fica para a lista principal da tela | Uma tela com várias listas não cabe num único `?page=` |
| 2026-12-08 | O catálogo de demonstração do simulador se renova sozinho: na subida e a cada 10 min (`DemoCatalogJob`), o cinema sem sessão futura dos filmes de demonstração (agendada e começando a mais de 2 h, `partner.demo.catalog-lead-minutes`) ganha um novo dia delas, amanhã (UTC). Antes, era criado uma vez só (cinema sem nenhuma sessão) e, passado o dia, o banner sumia da Home | Relatado pelo usuário: o carrossel tinha sumido porque as sessões com banner já tinham passado. O job não usa `JobLock`: o simulador é um sistema externo de instância única, como o `ReservationExpirationJob` |
| 2026-12-07 | O catálogo da vitrine tolera cinema fora do ar: as sessões dele vêm vazias, sem derrubar a página (antes, um erro de um parceiro escondia todos) | Com dois cinemas, um parceiro lento não pode apagar a vitrine |
| 2026-12-07 | Vídeo de demonstração (WebM, 6 s) gravado pelo próprio Chrome do host (canvas + `MediaRecorder`), a partir do banner PNG gerado com Pillow | Sem ferramenta nova (ffmpeg não está instalado) e sem mídia de terceiros (D6) |
| 2026-12-07 | O nginx do Cine Demo libera `Access-Control-Allow-Origin: *` em `/media/` (`location ^~`) e declara os tipos (`video/webm`) | O Flutter web (CanvasKit) lê imagem por XHR; sem CORS o cartaz cairia no placeholder |
| 2026-12-07 | `GET /demo/settings` do simulador devolve `cinemaCode` e `cinemaName` (somente leitura); o back-office mostra "Cinema: <nome>" | R13: o back-office deixa claro qual cinema a chave abriu |
| 2026-12-07 | Card do filme e card do horário viram **um único botão** na semântica (`MergeSemantics` + `button`): cartaz, título, cinemas, próxima sessão e preço lidos juntos | Na verificação com a semântica ligada, o nó do cartaz não tinha ação de toque (leitor de tela não abriria o filme) |
| 2026-12-07 | Paginação: barra centralizada e número da página atual em destaque (cor de "desabilitado" do botão trocada) | Ajuste visto na captura da verificação |
| 2026-12-07 | **Logotipo** definido pelo usuário (esboço): "CINEGATE" em degradê carmim → violeta sobre uma faixa de filme de dois quadros; widget vetorial `CineGateLogo` + `FilmStripPainter`, ícones e favicon com o quadro "CG" | Pedido do usuário depois da implementação; substitui o logo provisório (só o nome) |
| 2026-12-07 | **Rodapé** em todas as telas (`AppFooter` no `AppShell`): marca, Navegue, Sua conta (conforme o login), Termo de uso (diálogo com o termo vigente) e aviso de plataforma demonstrativa; preso ao fim da tela em página curta (coluna com altura mínima da tela, sem medidas intrínsecas, que quebram com o `LayoutBuilder` da grade) | Pedido do usuário depois da implementação ("o CineGate não tem rodapé") |
| 2026-12-07 | **D8 — Ficha do filme (R14):** ficha completa (título original, sinopse, classificação e descritores, gêneros, direção, elenco, país, ano, distribuidora, trailer), todos os campos opcionais, enviada pelo parceiro na sessão | Escolha do usuário ("o mais completo possível, porém não deve ser obrigatório todos os campos"). Até o catálogo canônico da 008, a ficha vem do parceiro como a mídia |
| 2026-12-07 | **Botão "Comprar ingressos" na página do filme** | Pedido do usuário ("não existe um botão claro de COMPRAR"): botão principal no cabeçalho do filme, ao lado do Trailer, que rola até "Escolha o cinema e o horário" (a escolha do horário continua sendo a da compra); no celular, numa barra fixa no rodapé com "a partir de R$"; "Vendas encerradas", desativado, quando nenhuma sessão está à venda. Só tela, sem mudança de contrato |
| 2026-12-07 | **Layout da página do filme, revisto** | Pedido do usuário ("colocar o botão de comprar logo abaixo do horário e detalhes do filme; a sinopse, no desktop, deve flutuar à direita; no mobile pode deixar como está"): o botão vem logo abaixo da duração e dos detalhes, em todas as larguras (a barra fixa do celular saiu); a partir de 1000 px a sinopse e os créditos ficam numa coluna à direita do filme; abaixo disso, continuam embaixo |
| 2026-12-07 | **"Comprar" em cada horário (substitui o botão do cabeçalho)** | O usuário esclareceu, com uma captura de tela, que o botão vai logo abaixo do cartão com horário, data e preço. Cada cartão de sessão (`ShowtimeTile`, página do filme e do cinema) ganha o botão "Comprar", abaixo do preço, que abre os assentos daquela sessão (o cartão inteiro continua clicável); sessão com a venda encerrada fica sem o botão. O botão "Comprar ingressos" do cabeçalho saiu. A sinopse à direita no desktop (≥ 1000 px) foi mantida |
| 2026-12-07 | **Cidade do cinema no back-office do Cine Demo** | Pedido do usuário ao revisar o UC-0007 ("não está claro a cidade que cada chave pertence"): o simulador guarda bairro, cidade e estado de cada cinema na configuração (mesmo endereço do cadastro do parceiro na plataforma) e devolve em `/demo/settings`; o cabeçalho do back-office mostra "Cinema: Cine Demo Centro · Centro, Rio de Janeiro – RJ" |
| 2026-12-07 | **Defeito na paginação** (relatado pelo usuário): avançar funcionava, mas "1" e "Anterior" não voltavam à página 1, porque `uri.replace(queryParameters: null)` do Dart **mantém** a query antiga (`/?page=2` de novo). `goToPage` passa a montar um `Uri` novo. Também: a troca de página volta ao topo da tela (antes ficava no fim, mostrando só os últimos itens e o rodapé) | Testes de widget que falhavam no código anterior: voltar pelo número e por "Anterior" em Em cartaz e em Meus pedidos, e a posição do scroll; conferido no navegador |
| 2026-12-07 | Achado fora do escopo: o PARTNER-INTEGRATION não repassa o `status` da sessão, então sessão cancelada aparece à venda no app (já acontecia antes, ex.: "Showtime To Cancel" da pasta 14) | BACKLOG (não corrigido aqui) |
| 2026-12-09 | **A vitrine mostra só o que ainda pode ser comprado** | Pedido do usuário: as sessões com "Vendas encerradas" e as já terminadas poluíam a página do cinema (Cine Demo: 150 sessões, 32 à venda); pedido seguinte: verificar o resto do app. Em toda a plataforma eram 24 filmes em Em cartaz, 12 sem nenhuma sessão à venda, e 174 sessões, 40 à venda. Critério único = o `saleStateOf` da spec 033 (venda até 40 min antes do fim; depois do início, a venda com aceite continua listada), aplicado no `Catalog` (`onSaleOf`): Em cartaz e o banner (filme sem sessão à venda sai), página do filme (sessões e cinemas sem sessão à venda saem; filme todo encerrado → "Filme não encontrado ou fora de cartaz."), página do cinema, quantidade de sessões em Cinemas e faixas de Preços. As listas abertas são refeitas a cada 30 s (`NowBuilder`). **Ficam como estão:** a tela do horário aberta pelo link direto (e-mail, pedido) continua dizendo "Vendas encerradas", e Meus pedidos é histórico |
| 2026-12-09 | **Defeito na renovação do catálogo de demonstração** (apontado pelo usuário: "quando acabassem as sessões para um filme, seria renovado"): a conferência do `DemoDataLoader` era **por cinema**, então bastava um filme de demonstração com sessão futura para nenhum outro ser renovado; o filme cujas sessões acabavam mais cedo ficava sem sessão à venda e, com a vitrine filtrando o que ainda pode ser comprado, sumiria de Em cartaz nesse intervalo. Agora a conferência é **por filme em cada cinema** e cria só a sessão do filme que falta, amanhã (UTC). Os filmes que restam sem sessão à venda são dados de cenário da collection Bruno (`Pagination Demo NN`, `Ending Scenario`, `Late Sale Scenario`...), que não se renovam e agora não aparecem na vitrine |

## Registro de execução

| Data | O que foi feito | Verificação |
|---|---|---|
| 2026-12-09 | **Renovação filme a filme:** `DemoDataLoader.ensureUpcomingCatalog` cria a sessão de cada filme de demonstração sem sessão futura no cinema (retorna as sessões criadas); `DemoDataLoaderTest`: teste do defeito (só o filme encerrado é renovado, nos dois cinemas; no código anterior nada era criado) e os existentes ajustados | simulador **181 testes** verdes; simulador reiniciado: os 4 filmes de demonstração com sessão à venda nos dois cinemas |
| 2026-12-09 | **Vitrine só com sessões à venda:** `isOnSale`/`onSale` em `domain/sales_window.dart`; `Catalog.onSaleOf`, `movies` e `prices(partnerId, now)` só com as sessões à venda; `CinemaScreen` e `MovieScreen` filtram dentro do `NowBuilder`; contagem da lista de Cinemas. Testes: página do cinema (à venda, com aceite, encerrada, terminada; tudo encerrado → aviso), página do filme (sessão e cinema encerrados saem), Em cartaz sem o filme encerrado, preços sem a sessão encerrada, link direto de sessão encerrada ainda com "Vendas encerradas" | `flutter analyze` sem avisos; `flutter test` **74**; container `cinegate-app` reconstruído; páginas reais só com "Comprar" (`evidencias/036/cinema-so-sessoes-a-venda.png`, `filme-so-sessoes-a-venda.png`, `em-cartaz-so-filmes-a-venda.png`, `precos-so-sessoes-a-venda.png`) |
| 2026-12-07 | **Cidade do cinema no back-office:** `Tenant` com `district`/`city`/`state`, `DemoSettingsDto` com `cinemaDistrict`/`cinemaCity`/`cinemaState`; Cine Demo `domain/cinema.ts` e cabeçalho; Bruno `22/03 Cinema Of The Key` | simulador 166 testes; Cine Demo 45 testes e `ng build` sem avisos; Bruno 22 verde; navegador: as duas chaves (034/15–16) |
| 2026-12-07 | **"Comprar" no cartão do horário** (`ShowtimeTile`; ARB `showtimeBuy`, saem `movieBuy`/`movieSalesClosed`); testes: botão abaixo do preço que abre os assentos, sem botão com a venda encerrada, sinopse à direita no desktop e embaixo no celular | `flutter analyze` sem avisos; 62 testes; navegador: desktop (25), clique abre os assentos (26), celular (27) |
| 2026-12-07 | **Layout revisto:** botão abaixo dos detalhes, sinopse à direita no desktop (≥ 1000 px), sem barra fixa; testes de posição no celular e no desktop | `flutter analyze` sem avisos; 62 testes; navegador: desktop (25) e celular (27); a captura 28 (barra fixa) foi removida |
| 2026-12-07 | **Botão "Comprar ingressos"** (`BuyButton`, `_BuyBar` em `movie_screen.dart`; ARB `movieBuy`, `movieSalesClosed`; 3 testes de widget) | `flutter analyze` sem avisos; 61 testes; navegador: botão no cabeçalho (25) leva aos horários (26), barra fixa no celular (27) e depois do toque (28) |
| 2026-12-07 | **R14, concluído:** PARTNER-INTEGRATION (`MovieDetails` saneado campo a campo, `movie` no `ShowtimeDto`); app (`MovieDetails`/`completedBy`, `Movie.details` e `duration`, `movie_sheet.dart`: selo da classificação com as cores oficiais, fatos, sinopse com "Ler mais", créditos, trailer em diálogo com controles e som, ou link externo); Cine Demo (editor da ficha no detalhe da sessão, `domain/movie.ts`, `error.9023`); Bruno `22 Storefront/05 Movie Sheet`; Postman | `./mvnw clean package` verde (simulador 166, PARTNER-INTEGRATION 96); `flutter analyze` sem avisos e 58 testes; Cine Demo 41 testes e `ng build` sem avisos; Bruno completa: 344 requisições / 740 asserts / 0 falhas; navegador: ficha completa e trailer tocando com som (19–20), ficha e "Ler mais" no celular (21–22), ficha parcial (23), editor no Cine Demo (24) |
| 2026-12-07 | **R14, parte 1 (simulador):** `MovieDetails` (value object, campos opcionais e limites), colunas `movie*` em `showtimes`, `movie` no `ShowtimeDto`, `POST /demo/showtimes` com a ficha, `PUT /demo/showtimes/{id}/movie`, erro `9023`, fichas fictícias em `demo/movies.json` (`DemoDataLoader`). **Pendente:** PARTNER-INTEGRATION (repasse saneado), app (página do filme com a ficha e o trailer), Cine Demo (editor), Bruno, docs e verificação no navegador | `MovieDetailsTest`, `DemoDataLoaderTest`, `ShowtimeServiceTest`, `DemoFlowTest`: 166 testes verdes no simulador |
| 2026-12-07 | **Simulador (R11, R13):** `Tenant`/`Tenants`/`TenantContext` (inquilino pela `X-Api-Key`), coluna `tenant` nas sessões e consultas filtradas (sessões, reservas, cobranças, back-office, falhas, eventos recentes); `PlatformNotifier` com as credenciais de cada cinema; `MediaUrl` (9022), `posterUrl`/`bannerUrl` na sessão, `PUT /demo/showtimes/{id}/media`; `DemoDataLoader` com 4 filmes fictícios por cinema e a mídia de demonstração; `cinemaCode`/`cinemaName` no `/demo/settings` | `TenantsTest`, `MediaUrlTest`, `TenantIsolationTest`, `PlatformNotifierTest` (credenciais do 2º cinema), `DemoFlowTest` (mídia, 9022, cinema da chave), `BackOfficeFlowTest`: 155 testes verdes |
| 2026-12-07 | **PARTNER-INTEGRATION (R10, R11):** `CinemaAddress` (value object), 6 colunas de endereço no `partners`, `address` no `PartnerDto`, filtro `?city=&state=` (8000 para UF inválida), `DemoPartnerLoader` com `partner.demo.cinemas[n]` (Cine Demo em São Paulo – SP, Cine Demo Centro no Rio de Janeiro – RJ), mídia repassada e saneada (`MediaUrl.sanitize`) | `CinemaAddressTest`, `PartnerFlowTest` (endereço, filtros, 8000, mídia saneada), `SimulatorConnectorTest.showtimeMediaIsPassedOnSanitized`: 91 testes verdes |
| 2026-12-07 | **ORDER e ROUTER (R12):** `GET /orders?page&size` (mais recente primeiro, `X-Total-Count`/`X-Page`; sem os parâmetros, como antes; `size` fora de 1–100 ou `page` negativo → 400 `5000`); `Access-Control-Expose-Headers: X-Total-Count, X-Page` no `CorsFilter` | `OrderFlowTest` (página do cliente, só `page` = 20 por página, operador, inválidos), `CorsFilterTest` |
| 2026-12-07 | **Seeds do 2º cinema (R13):** client `cinegate_partner_cine_centro` (AUTHORIZATOR), Access-Code `PTN-CINE-CENTRO` com `partnerCode` `CINE-CENTRO` (ROUTER), cinema e chave no PARTNER-INTEGRATION; aplicados também no MySQL em uso (INSERT manual, ver README do PARTNER-INTEGRATION) | Ao vivo: `GET /partners` com os dois endereços, `?state=RJ` só o Centro, sessões do Centro na plataforma, evento do Centro aceito |
| 2026-12-07 | **Cine Demo:** mídia gerada (4 cartazes PNG 600×900, banners PNG 1280×720, `o-ultimo-algoritmo.gif` animado e `microsservicos-em-marte.webm` de 6 s) em `public/media`, servida com CORS; back-office com URLs de mídia no "criar sessão", editor de mídia com pré-visualização (imagem, GIF e vídeo) no detalhe e "Cinema: <nome>" na barra | `npm test` 37 verdes (`media.spec`, editor de mídia), `ng build` sem avisos |
| 2026-12-07 | **App (R1–R9):** menu (barra no desktop, drawer abaixo de 720 px, item ativo), `CityChoice` (`localStorage`, convite na 1ª visita), Em cartaz por filme (`Catalog`/`Movie`, título normalizado), páginas do filme, Cinemas, cinema ("Como chegar"), Cidades e Preços (faixa por tipo + bloco VIP), `Poster` (2:3, placeholder com a inicial, fade, semântica), `BannerCarousel` (16:9, 6 s, pausa no mouse/toque, indicadores, imagem/GIF/vídeo com `video_player` 2.9.2), `PaginationBar` (20 por página, `?page=`), Meus pedidos paginado no servidor; textos no ARB | `flutter analyze` sem avisos; `flutter test` 52 verdes (`storefront_test`, `storefront_screens_test`, `api_client_test` com `X-Total-Count`) |
| 2026-12-07 | **Bruno:** pasta `22 Storefront` (cinemas e cidades, mídia da sessão com 9022 e CORS da mídia, 2º cinema isolado com evento aceito, pedidos paginados), variáveis novas no mapa `providers` e `partnerCentroApiKey` no ambiente; Postman regenerada | Collection completa: **339 requisições, 724 asserções, 0 falhas**; a pasta 22 roda também sozinha |
| 2026-12-07 | **Verificação final** | `./mvnw clean package` verde (todos os módulos); navegador (Chrome headless + CDP) no desktop e no celular: menu e drawer, troca de cidade gravada no `localStorage`, filme → cinema → horário → assentos, banner com imagem, GIF e vídeo (WebM tocando sem som), Cinemas, Preços, back-office com o editor de mídia, Em cartaz com 24 filmes paginado (20 + 4, `?page=2`; sessões "Pagination Demo" criadas e depois canceladas pelo controle de demonstração) e a jornada filme → cinema (Cine Demo Centro) → horário → assentos. Capturas em `evidencias/036/` (01–13; logotipo novo em 14–15, desktop e celular; rodapé em 16–18: página curta, fim da página e celular). `flutter test`: 54 (2 testes do rodapé) |
| 2026-12-08 | **Catálogo de demonstração renovável (correção):** `DemoDataLoader.ensureUpcomingCatalog` (subida + `DemoCatalogJob`, propriedades `partner.demo.catalog-lead-minutes` e `partner.demo.catalog-job.*`), consulta `findByTenantAndMovieTitleInAndStartsAtAfter` | `DemoDataLoaderTest` (+3: cinema sem sessão futura recebe o dia seguinte com banner e ficha; sessão futura mantém o catálogo; sessão cancelada não conta): simulador 180 testes; no ar: o simulador reiniciado criou as sessões de 2026-12-10 dos dois cinemas e o banner voltou à Home (`evidencias/036/28-banner-catalogo-renovado.png`) |
