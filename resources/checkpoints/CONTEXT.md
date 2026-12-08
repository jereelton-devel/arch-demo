# CONTEXT — checkpoint do trabalho (2026-12-07, fim da sessão das specs 034 e 036 e dos casos de uso)

Documento para retomar o trabalho em outra sessão sem o histórico da conversa. As regras gerais do repositório estão
no `AGENTS.md` (canônico) e no `CLAUDE.md`. O estado do projeto está em `resources/specs/ESTADO-ATUAL.md`, `ROADMAP.md`
e `BACKLOG.md`. As versões anteriores deste arquivo ficam no histórico do git.

**Branch:** `refactor/cinegate` (principal: `main`). `origin/refactor/cinegate` está em `836aeb5`: o usuário fez o push.

**Commits desta sessão** (todos pedidos pelo usuário com "pode commitar"):

| Commit | Conteúdo |
|---|---|
| `b559d1c` | Specs 034 (Cine Demo, Angular) e 036 (vitrine do app) |
| `5e29ace` | Ficha do filme (R14), botão de compra, logotipo, rodapé e correção da paginação |
| `66356e4` | Botão "Comprar" em cada cartão de horário e sinopse à direita no desktop |
| `e0b2e74` | `frontend/cinegate-app/images/` no `.gitignore` |
| `836aeb5` | Documento de casos de uso `CASOS-DE-USO.md` (`UC-NNNN`) no lugar da matriz |

**NÃO commitado** (working tree, lista na seção 6):
- o roteiro "Como testar" de cada caso de uso em `CASOS-DE-USO.md`;
- a cidade do cinema no back-office do Cine Demo;
- este `CONTEXT.md`.

O usuário ainda não pediu esse commit.

**Plataforma no ar ao encerrar:**
- Docker: `cinegate-mysql`, `cinegate-mailpit`, `cinegate-app` (:4200) e `cine-demo` (:4300).
- Os 13 serviços, iniciados por `start-all.sh`. O simulador foi reconstruído e reiniciado com a mudança da cidade.

Para parar tudo: `resources/support/scripts/stop-all.sh`.

---

## 1. Objetivo do projeto ou atividade

**Projeto: CineGate.** Plataforma demonstrativa de microsserviços Java/Spring para venda de ingressos de cinema como
serviço. Os requisitos estão em `resources/planning/planning-0001.md`; o negócio, em `resources/business/cinegate.md`.

**Forma de trabalho: spec-driven.**
- A spec é aprovada pelo usuário antes de implementar.
- Respostas e documentação em pt-BR.
- Código, comentários, configuração, SQL, testes e Bruno em inglês.
- O usuário quer respostas breves e testa tudo no navegador.

**Terminologia do usuário** (usada também no `CASOS-DE-USO.md`):
- **cliente** ou **parceiro** = dono do cinema;
- **usuário** = pessoa que compra o ingresso (no código, "cliente final", `customer`).

**Atividade desta sessão:**
1. Specs 034 e 036 concluídas e commitadas.
2. Ajustes pedidos pelo usuário sobre a 036: logotipo, rodapé, paginação, ficha do filme, botão de compra e sinopse.
3. Documento de casos de uso, depois o roteiro de teste por caso, depois a cidade do cinema no back-office.

**Fase atual (dita pelo usuário):** ele vai revisar todo o trabalho feito (escopo, negócio, regras de negócio,
usabilidade e casos de uso) e quer testar **todos os casos de uso testáveis** usando o `CASOS-DE-USO.md`. Só depois
dessa revisão o desenvolvimento volta.

## 2. Contexto técnico e arquitetural

**Backend:**
- Stack: Java 8, Spring Boot 2.0.1, Spring Cloud Finchley (o ROUTER usa M9), Zuul, Eureka, OAuth2 legado e MySQL :3708.
- 13 serviços Maven em `platform/`; o POM da raiz só agrega os módulos.
- Todo tráfego da plataforma passa pelo CINEGATE-ROUTER :33001, com o prefixo `/huntercodexs/api/v1/cinegate`.
- O PARTNER-SIMULATOR (:33010, `/partner-simulator/api`, header `X-Api-Key`) é o sistema **externo** simulado dos
  cinemas: fica fora do Eureka e do ROUTER.

**Frontends** (containers nginx subidos pelo `start-app.sh`):

| App | Pasta | Porta | Tecnologia |
|---|---|---|---|
| App do usuário | `frontend/cinegate-app` | 4200 | Flutter 3.24.5 (`~/flutter/bin/flutter`) |
| Cine Demo (cinema simulado: checkout do cartão, banco PIX, back-office) | `frontend/cine-demo` | 4300 | Angular, exclusivo do Cine Demo; Node em `~/.node/bin` |

**Dois cinemas no mesmo simulador** (spec 036), escolhidos pela `X-Api-Key`:

| Chave | Cinema | Cidade | Access-Code |
|---|---|---|---|
| `cine-demo-api-key-0001` | Cine Demo (`CINE-DEMO`) | Bela Vista, São Paulo – SP | `PTN-CINE-DEMO` |
| `cine-centro-api-key-0001` | Cine Demo Centro (`CINE-CENTRO`) | Centro, Rio de Janeiro – RJ | `PTN-CINE-CENTRO` |

O segundo cinema é `partner.extra-tenants[0].*` no `application.properties` do simulador.

**Ferramentas da demonstração:**
- Cartões de teste do checkout: `4111 1111 1111 1111` aprovado, `4000 0000 0000 0002` recusado, `4000 0000 0000 0010`
  aprovado sem nota.
- Mailpit em `:8025` recebe todos os e-mails.
- O back-office do Cine Demo fica em `/admin/login`; a chave fica no `sessionStorage` com o nome `cine-demo.api-key`.

## 3. Requisitos funcionais e não funcionais

**Spec 036** (`resources/specs/036-vitrine-do-app-do-cliente.md`), status `concluida`:
- **R1–R13:** menu (Em cartaz, Cinemas, Cidades, Preços), cidade escolhida, página do filme, cinemas com endereço,
  preços com o bloco VIP "em breve", cartaz e banner, paginação de 20 e o 2º cinema.
- **R14, ficha do filme:** pedida pelo usuário como "Ficha completa ... o mais completo possível, porém não deve ser
  obrigatório todos os campos".
  - Bloco `movie` da sessão, todos os campos opcionais:

    | Campo | Limite |
    |---|---|
    | `originalTitle` | ≤160 |
    | `synopsis` | ≤2000 |
    | `ageRating` | L, 10, 12, 14, 16 ou 18 |
    | `contentDescriptors` | ≤10 × ≤60 |
    | `genres` | ≤5 × ≤40 |
    | `director` | ≤160 |
    | `cast` | ≤20 × ≤80 |
    | `country` | ≤60 |
    | `releaseYear` | 1888–2100 |
    | `distributor` | ≤80 |
    | `trailerUrl` | http(s), ≤500 |

  - O simulador valida estrito (`9023`).
  - O PARTNER-INTEGRATION saneia campo a campo (inválido vira `null`; ficha vazia vira `movie: null`).
  - O app junta os campos de várias sessões do mesmo filme.

**Spec 034** (Cine Demo): concluída e commitada em `b559d1c`.

**Não funcionais:**
- Textos do usuário só no ARB (`frontend/cinegate-app/lib/l10n/app_pt.arb`) ou no `frontend/cine-demo/src/app/i18n/pt-BR.json`.
- Nenhum dado pessoal vai ao cinema.
- Mudança visível no app é verificada no navegador, com capturas em `resources/specs/evidencias/<spec>/`.

## 4. Decisões técnicas tomadas e suas justificativas

| Decisão | Justificativa / origem |
|---|---|
| Logotipo: faixa de filme preta com perfurações brancas e "CINEGATE" em degradê rosa → roxo (`CineGateLogo`, `FilmStripPainter`); favicon e ícones "CG" | Esboço do usuário |
| Rodapé "grudado" no fim da tela em página curta: `LayoutBuilder` → `SingleChildScrollView` → `ConstrainedBox(minHeight)` → `Column(spaceBetween)` | `IntrinsicHeight` e `SliverFillRemaining` falharam |
| Ficha do filme: todos os campos opcionais; o campo ausente não aparece; classificação com as cores oficiais (L #0C9447, 10 #0F7DC2, 12 #F8C411 com texto preto, 14 #E67824, 16 #DB2827, 18 #1D1815) | Pedido do usuário (D8 da spec 036) |
| Trailer: vídeo MP4/WebM num diálogo com controles e som; outra URL abre em nova aba | — |
| **Botão "Comprar" dentro de cada cartão de horário**, abaixo do preço, abrindo os assentos; sessão encerrada fica sem o botão; vale nas páginas do filme e do cinema (`ShowtimeTile`) | O usuário mostrou numa captura onde queria o botão |
| Sinopse e créditos à direita no desktop (≥ 1000 px); embaixo no celular | Pedido do usuário |
| Cidades derivadas do endereço do cinema cadastrado pelo cliente; sem cadastro de cidades | Decisão do usuário (UC-0002) |
| `CASOS-DE-USO.md` (`UC-NNNN`) substitui a `MATRIZ-CASOS-DE-USO.md`. Cada caso traz passos, Situação (✅ ⚠️ 🕓 ❓), Cobertura e "Antes" (os ids antigos). O número de um caso nunca é reaproveitado | Pedido do usuário: o formato dele e a substituição do documento antigo |
| "Como testar" + "Esperado" em todo caso ✅/⚠️, mais a seção "Preparação para os testes" | O usuário quer testar todos os casos testáveis |
| Cidade do cinema no cabeçalho do back-office ("Cinema: Cine Demo Centro · Centro, Rio de Janeiro – RJ") | O usuário achou o UC-0007 confuso sem a cidade |
| `frontend/cinegate-app/images/` (arquivos-fonte do logo do usuário) no `.gitignore` | Decisão do usuário |

**Descartadas** (não repetir):
- Botão "Comprar ingressos" no cabeçalho do filme, rolando até os horários.
- Barra fixa de compra no rodapé do celular.

O usuário rejeitou as duas: queria o botão no cartão do horário.

## 5. Implementações realizadas

**Já commitadas:**

**Simulador:**
- `domain/MovieDetails`, `dto/MovieDetailsDto` e colunas `movie*` na `ShowtimeEntity`.
- `PUT /demo/showtimes/{id}/movie`; erro `ApiError.INVALID_MOVIE_DETAILS` (9023).
- `DemoDataLoader` lê `src/main/resources/demo/movies.json` e preenche as fichas fictícias na subida.

**PARTNER-INTEGRATION:**
- `domain/MovieDetails` (saneia no builder `sanitized()`), `SimulatorMovieDto`, `MovieDto`.
- `Showtime.movie`.

**App:**
- `MovieDetails` em `models/catalog.dart`; `Movie.details` e `Movie.duration`.
- `ui/widgets/movie_sheet.dart`: `AgeRatingBadge`, `MovieFacts`, `MovieAbout`, `ExpandableText`, `TrailerButton`, `TrailerDialog`.
- `ui/widgets/app_footer.dart`; `logo.dart`.
- `ShowtimeTile` com o botão `buy-<id>`.
- Paginação: `goToPage` monta o `Uri` sem `replace()`; `PaginationBar` volta ao topo.

**Cine Demo:** editor da ficha no detalhe da sessão (`domain/movie.ts`).

**Bruno:** `22 Storefront/05 Movie Sheet`.

**Docs:** `resources/specs/CASOS-DE-USO.md` com 67 casos (44 ✅, 5 ⚠️, 18 🕓).

**No working tree** (não commitadas):

**Simulador:**
- `Tenant` ganhou `district`, `city` e `state`.
- `Tenants` lê `partner.district`/`city`/`state` para o cinema principal; o 2º vem de `partner.extra-tenants[0].district`/`city`/`state`.
- `DemoSettingsDto` ganhou `cinemaDistrict`, `cinemaCity` e `cinemaState`, preenchidos no `DemoController.getSettings`.
- `application.properties` com `São Paulo` em escape Unicode (ver seção 7).

**Cine Demo:**
- `domain/cinema.ts` (`cinemaPlace`) e o cabeçalho em `ui/admin/admin-layout.ts` (`data-testid="cinema-place"`).
- Testes novos: `cinema.spec.ts` e `admin-layout.spec.ts`.

**Bruno:** `22 Storefront/03 Second Cinema/Cinema Of The Key.bru` confere a cidade e o estado; Postman regenerada.

**Docs:**
- `CASOS-DE-USO.md`: preparação para os testes, "Como testar" em 49 casos e a tabela de chave → cinema → cidade.
- Spec 036 (decisão e execução), `ESTADO-ATUAL.md` e os READMEs do simulador e do Cine Demo.

**Evidências:**
- `evidencias/036/` 14–27: logo, rodapé, ficha, trailer e "Comprar".
- `evidencias/034/` 15–16: cidade no back-office (não commitadas).

**Última verificação:**

| Verificação | Resultado |
|---|---|
| `./mvnw clean package` completo | BUILD SUCCESS, antes da mudança da cidade |
| Simulador depois da mudança da cidade | 166 testes |
| PARTNER-INTEGRATION | 96 testes |
| App | `flutter analyze` limpo, 62 testes |
| Cine Demo | 45 testes, `ng build` sem avisos |
| Bruno completa | 344 requisições / 740 asserts / 0 falhas, antes da mudança da cidade |
| Bruno pasta 22, depois da mudança | 24 requisições / 57 asserts / 0 falhas |

## 6. Arquivos e componentes envolvidos

Não commitados (`git status`):

**Modificados:**
- `frontend/cine-demo/{README.md, src/app/models.ts, src/app/ui/admin/admin-layout.ts}`;
- `platform/cinegate-partner-simulator/README.md`;
- `platform/cinegate-partner-simulator/src/main/java/.../config/tenant/{Tenant,Tenants}.java`;
- `platform/cinegate-partner-simulator/src/main/java/.../controller/DemoController.java`;
- `platform/cinegate-partner-simulator/src/main/java/.../dto/demo/DemoSettingsDto.java`;
- `platform/cinegate-partner-simulator/src/main/resources/application.properties`;
- `platform/cinegate-partner-simulator/src/test/java/.../config/tenant/{TenantTesting,TenantsTest}.java` e `.../controller/DemoFlowTest.java`;
- `resources/specs/{036-vitrine-do-app-do-cliente.md, CASOS-DE-USO.md, ESTADO-ATUAL.md}`;
- `resources/support/bruno/cinegate/22 Storefront/03 Second Cinema/Cinema Of The Key.bru`;
- `resources/support/postman/cinegate.postman_collection.json`;
- este `CONTEXT.md`.

**Novos:**
- `frontend/cine-demo/src/app/domain/{cinema.ts, cinema.spec.ts}`;
- `frontend/cine-demo/src/app/ui/admin/admin-layout.spec.ts`;
- `resources/specs/evidencias/034/{15-cinema-e-cidade-sao-paulo.png, 16-cinema-e-cidade-rio.png}`.

Sugestão de commit:
`feat: [stabled] [spec-036] cinema city in the Cine Demo back-office and test guide for each use case`.

## 7. Problemas encontrados e respectivas soluções

| Problema | Solução |
|---|---|
| Paginação não voltava à página 1 | `Uri.replace(queryParameters: null)` mantém a query antiga; o `Uri` passou a ser montado do zero |
| A troca de página não voltava ao topo | `Scrollable.maybeOf(context)?.position.jumpTo(0)` dentro do `PaginationBar`; com o context acima do scroll não funcionava |
| `dart format -l 120` reformatava linhas não relacionadas | Não usar; reverter o ruído (`git checkout` ou edição manual) |
| Ano no rodapé saía "2.026" | Placeholder do ARB como `String` |
| `.properties` são lidos como ISO-8859-1 pelo Spring Boot 2.0 | Acentos em escape Unicode (`São Paulo`) |
| `./mvnw clean` com os serviços no ar apaga os jars | Parar antes (`stop-all.sh`), ou reconstruir só o módulo e reiniciá-lo |
| Reiniciar só um serviço | `kill $(cat resources/support/.run/<serviço>.pid)`, `rm` do pid, `./mvnw -o -q -pl platform/<serviço> package -DskipTests` e `start-all.sh` (sobe só o que falta) |
| Teste de widget não tocava o botão abaixo da tela | `tester.ensureVisible` antes do toque |
| No CDP, o rótulo "Comprar" não aparece como nó próprio (o `MergeSemantics` do cartão junta os rótulos) | Clicar por coordenada |
| O "Ler mais" não aparece no desktop | Esperado: a sinopse cabe em 4 linhas; testar no celular |

**Ferramentas de verificação** (no scratchpad da sessão, `/tmp/claude-1000/s/267882788877/scratchpad/`, podem sumir):
- `cdp/cdp.py` e roteiros `*.py`: Chrome headless + CDP. O "como fazer" está na memória `flutter-web-visual-check`.
- `runner/run.mjs`: runner da Bruno em `node:20-alpine`, conforme a memória `bruno-run-via-docker-node`.

## 8. Pendências e atividades não concluídas

- **Commit** das mudanças da seção 6: aguarda o pedido do usuário.
- **Revisão do usuário**, em andamento: escopo, negócio, regras, usabilidade e casos de uso; testes manuais pelo
  `CASOS-DE-USO.md`. Ele pode trazer correções no documento ou nas telas (como trouxe no UC-0007).
- `./mvnw clean package` completo e a collection Bruno completa ainda não foram rodados depois da mudança da cidade;
  só o módulo do simulador e a pasta 22.
- **Duplicação conhecida:** o endereço do cinema está no simulador (`partner.*` / `extra-tenants`) **e** no
  PARTNER-INTEGRATION (`partner.demo.cinemas[n].*`). Se um mudar, o outro precisa mudar junto; a duplicação está
  comentada nos dois lugares.
- **BACKLOG desta sessão:**
  - formato e áudio da sessão (2D/3D, dublado/legendado);
  - ficha no catálogo canônico (spec 008);
  - corrida `5020` intermitente na pasta 20 (pré-existente).

## 9. Próximos passos

**Primeira atividade ao retomar:**
1. Perguntar ao usuário se quer commitar as mudanças pendentes (seção 6).
2. Perguntar como foi a revisão dos casos de uso e tratar o que ele encontrou.

Antes do commit, rodar com os serviços parados:
- `JAVA_HOME=~/.jdk/jdk1.8.0_212 ./mvnw -o clean package`;
- depois, subir de novo e rodar a collection Bruno completa.

**Depois da revisão**, seguir o ROADMAP, bloco 1:
1. **Spec 035:** console de operação (casos UC-0043 a UC-0046).
2. **Spec 029, etapa 1:** cadastro do cliente (cinema) e aprovação pelo operador (UC-0001, UC-0005).

Escrever cada spec com a skill `spec` e só implementar depois da aprovação.

## 10. Observações importantes

**Regras do projeto:**
- Não commitar nem dar push sem pedido explícito.
- Não editar os diagramas; anotar em `resources/diagrams/ATUALIZACOES-PENDENTES.md`.
- Não usar `trash/`, `resources/diagrams/old/` nem `tasks.ods`.
- Preservar o final de linha (os `application.properties` legados usam CRLF; os do simulador, LF). Conferir com
  `grep -c $'\r'` e `git diff --stat`.
- Nenhuma versão de stack sobe e nenhuma ferramenta nova entra antes dos blocos 1 e 2 (exceção: Flutter, Angular no
  Cine Demo e o necessário para servir os frontends).

**Ao mudar um caso de uso:** atualizar o `CASOS-DE-USO.md` (passos, Situação, Cobertura, Como testar). Caso novo recebe
o próximo `UC-NNNN` livre.

**Frontends:**
- Textos sempre no ARB ou no `pt-BR.json`.
- Mudança visível no app: reconstruir o container (`start-app.sh cinegate-app` ou `start-app.sh cine-demo`), verificar
  no navegador e salvar as capturas.

**Interpretação de pedidos de layout:** quando o pedido for ambíguo, peça ou confira a referência visual antes de
implementar. O botão de compra foi refeito duas vezes por interpretação errada.

**Ambiente:**
- O ROUTER leva ~15–30 s para enxergar instâncias novas depois de reiniciado.
- A home do app lista muitas sessões criadas pela collection; é esperado.
