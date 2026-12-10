# Identidade visual dos frontends (proposta)

- **Status:** em uso desde a spec 014 (proposta de 2026-12-06, aprovada com a spec; implementada em
  `frontend/cinegate-app/lib/theme/`). Ainda não há design do usuário: esta é a sugestão inicial,
  pensada para ser trocada sem reescrever as telas (tudo vem de um tema central do Flutter, `ThemeData` + tokens).
- **Frontends:** app do cliente final (014), parceiro simulado "Cine Demo" (034) e console de operação (035).

## Conceito: "Sala escura"

Fundo escuro como uma sala de cinema com as luzes apagadas; a cor aparece onde está a ação, como a tela e o letreiro.
- **Carmim de cortina** para a ação principal (comprar, pagar, confirmar).
- **Dourado de pipoca/estrela** para destaque e seleção (assento escolhido, preço, tempo que falta).
- **Violeta neon de letreiro** para navegação e elementos secundários.
- O modo escuro é o padrão. Um modo claro sai dos mesmos tokens e fica para depois.

## Paleta do app CineGate (cliente final)

| Token | Cor | Uso |
|---|---|---|
| `background` | `#0F0D15` | Fundo das telas ("sala escura") |
| `surface` | `#1C1826` | Cartões, folhas, barra inferior |
| `surfaceHigh` | `#2A2438` | Campos, cartões em destaque, menus |
| `primary` | `#E63950` | Carmim de cortina: botões de ação (Comprar, Pagar), marca |
| `primaryDark` | `#B3243A` | Botão pressionado, gradiente do cabeçalho |
| `accent` | `#FFB627` | Dourado: assento selecionado, preço, cronômetro da reserva, estrelas |
| `secondary` | `#8B5CF6` | Violeta neon: links, abas, chips, ícones de navegação |
| `info` | `#22D3EE` | Ciano: avisos informativos, acessibilidade |
| `success` | `#2DD4A3` | Pago, e-mail validado, estorno concluído |
| `warning` | `#FFB627` | Reserva acabando, filme já começou (aceite) |
| `error` | `#FF5A5F` | Recusado, expirado, erros de formulário |
| `textPrimary` | `#F4F1FA` | Texto principal |
| `textSecondary` | `#A39DB3` | Texto de apoio, legendas |
| `divider` | `#3A3350` | Linhas e bordas |

Gradiente de destaque (banner, cabeçalho da compra): `#E63950 → #8B5CF6` (cortina → letreiro), a 135°.

Contraste: o texto principal sobre `background` e sobre `surface` passa com folga do AA (≥ 4,5:1). Sobre `primary` e
sobre `accent` o texto deve ser escuro (`#0F0D15`), ou a combinação precisa ser conferida na spec 014.

## Mapa de assentos

| Estado | Cor | Observação |
|---|---|---|
| Livre (`AVAILABLE`) | `#3A3350` com borda `#8B5CF6` | Toque para selecionar |
| Selecionado | `#FFB627` | Com o código do assento em texto escuro |
| Reservado por outro (`RESERVED`) | `#6B6480` | Desabilitado |
| Vendido (`SOLD`) | `#4A2030` com "×" | Desabilitado |
| Cadeirante (`WHEELCHAIR`) / acompanhante (`COMPANION`) | borda `#22D3EE` + ícone | Acessibilidade (RF010) |

A tela fica no topo do mapa, como um arco com brilho suave (`#F4F1FA` a 20%). A cor nunca é o único sinal: cada
estado tem também ícone ou padrão, para quem não distingue cores.

## Tipografia e forma

- **Títulos:** Bebas Neue, em caixa alta, como um letreiro de cinema (filme, sessão, valor total).
- **Texto:** Inter, de 14 a 16 px no corpo (legível no celular).
- **Números** (preço, cronômetro, código do ingresso): Inter com algarismos tabulares, para não "pular" na contagem.
- **Forma:** cantos de 12 px nos cartões e 999 px nos botões e chips. Sombras quase invisíveis: no fundo escuro, a
  diferença entre `surface` e `surfaceHigh` faz o papel da sombra.
- **Ícones:** Material Symbols Rounded.

## Componentes principais (app)

- **Cartão de sessão:** horário em Bebas Neue, sala, preço "a partir de" em dourado, selo "começou há X min" em
  `warning` quando a venda com o filme começado estiver aberta (spec 033).
- **Barra da reserva:** cronômetro dourado dos 10 min, sempre visível durante a compra. Fica vermelho no último minuto.
- **Diálogo de aceite** (filme já começou): texto claro, caixa de seleção obrigatória e botão carmim.
- **Ingresso:** cartão com recorte lateral (picote), o código em fonte tabular e espaço para o QR (spec 028).
- **Status do pedido:** chips coloridos com os tokens de estado (`RESERVED` violeta, `PAYMENT_PENDING` dourado, `PAID`
  verde, `CANCELED`/`REFUNDED` cinza com o motivo).

- **Vitrine (spec 036):**
  - **Menu:** barra no topo no desktop (item ativo em dourado) e menu lateral (drawer, fundo `surface`) abaixo de 720 px.
  - **Banner:** 16:9, cantos arredondados no desktop e largura total no celular. Degradê escuro de baixo para cima
    para a legenda (título em Bebas Neue pequeno, cinemas em `textSecondary`) e o botão carmim "Ver horários";
    indicadores em pílula dourada. Sem destaque, o banner padrão: logo sobre um degradê radial `surfaceHigh` →
    `background`.
  - **Cartaz:** 2:3, raio 12. Sem imagem, a inicial do filme em Bebas Neue branca sobre o degradê carmim → neon, nunca
    o ícone de imagem quebrada. Filme sem sessão à venda fica esmaecido (60%).
  - **Seletor de cidade:** pino dourado, "Você está em:" e uma pílula `surfaceHigh` com a cidade. O convite da
    primeira visita usa uma caixa neon translúcida.
  - **Paginação:** centralizada; "Anterior / 1 2 … / Próxima", com a página atual num círculo carmim.
  - **Rodapé:** fundo `surface` com borda `divider` em cima; logo e frase da marca, colunas Navegue / Sua conta /
    Institucional (títulos em Bebas Neue, links em `textSecondary`), e a linha final com o © e o aviso de plataforma
    demonstrativa. Em página curta fica no fim da tela; no celular as colunas quebram em linhas.
  - **Página do filme:** pôster, título, classificação, detalhes e o Trailer (contornado). No desktop (≥ 1000 px) a
    sinopse e os créditos ficam numa coluna à direita; no celular, embaixo.
  - **Cartão do horário:** hora, data e sala, preço "a partir de" em `accent` e, logo abaixo, o botão **Comprar**
    (`primary`, largura do cartão, ícone de ingresso) que abre os assentos; com a venda encerrada, sem botão.
  - **Preços VIP:** bloco com o degradê dourado → neon translúcido e a medalha dourada.

## Parceiro simulado "Cine Demo" (034)

Em uso desde a spec 034 (2026-12-07), no app **Angular** `simulators/cinema/cine-demo` (tokens em `src/styles.css`, variáveis
CSS; Poppins SemiBold/Bold embutida em `public/fonts` com a licença OFL). Assentos: livre verde-água claro, selecionado
laranja, reservado bege, vendido cinza, cadeirante com o símbolo ♿.

Identidade **diferente de propósito**, para que fique claro ao testar que o cliente saiu da plataforma e está no
ambiente do cinema parceiro (checkout do cartão e PIX):
- **Tema claro:** fundo `#F7F7F2`, superfície `#FFFFFF`, texto `#1F2933`.
- **Cores:** primária azul-petróleo `#0F766E`, destaque laranja de bilheteria `#F97316`.
- **Tipografia:** Poppins nos títulos.
- **Cabeçalho:** "Cine Demo — ambiente do parceiro (simulado)" e um aviso fixo de "ambiente de demonstração".

## Console de operação (035)

Usa os tokens do app numa versão mais densa: tabelas, filtros, painel lateral e `secondary` (violeta) como cor de
navegação. O carmim fica só para ações que mudam dados.

## Logo

Definido pelo usuário em 2026-12-07 (esboço próprio): o nome **CINEGATE** em Bebas Neue, com o degradê horizontal
carmim (`#E63950`) → violeta (`#8B5CF6`), impresso numa **faixa de filme** preta de dois quadros, com perfurações
brancas nas bordas de cima e de baixo.

- No app é desenhado em código (`lib/ui/widgets/logo.dart`: `CineGateLogo(size:)`, com `size` = altura das letras, e
  `FilmStripPainter`), então é vetorial e nítido em qualquer tamanho. Barra do topo e menu lateral: `size: 30`;
  banner padrão: `size: 64`.
- Ícones (favicon 32 px, `Icon-192/512` e as versões *maskable* com margem sobre `background`): um quadro de filme
  quadrado com "CG" no mesmo degradê, porque o nome inteiro não cabe num ícone.
- Fundo preto da faixa mesmo no tema escuro: as perfurações brancas desenham o contorno.
