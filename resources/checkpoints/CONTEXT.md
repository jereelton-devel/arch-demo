# CONTEXT — checkpoint do trabalho (2026-12-10, pausa curta durante a revisão do frontend pelo usuário)

Documento para retomar o trabalho em outra sessão sem o histórico da conversa. As regras gerais do repositório estão
no `AGENTS.md` (canônico) e no `CLAUDE.md`. O estado do projeto está em `resources/specs/ESTADO-ATUAL.md`, `ROADMAP.md`
e `BACKLOG.md`. Versão anterior deste arquivo: commit `14ad895` (fim do dia 2026-12-09).

**Branch:** `refactor/cinegate` (principal: `main`), **2 commits à frente** de `origin/refactor/cinegate` (o push dos
commits até `14ad895` já tinha sido feito pelo usuário; push novo só com pedido). Working tree limpo, salvo este
`CONTEXT.md` (commitar só se o usuário pedir).

**Sessão de 2026-12-10 (esta):**

| Commit | Conteúdo |
|---|---|
| `1b664c7` | Correção (042): OpenAPI do BANK-SIMULATOR em `/api-docs/bank-simulator` (era `/bank-simulator/api-docs`), no padrão dos demais; Swagger UI continua em `/bank-simulator/swagger-ui`; registro na spec 042 |
| `ceb1d4a` | `.gitignore` com `resources/PASSWORDS-BASE.md` |

- **Arquivo de senhas (novo, fora do git):** `resources/PASSWORDS-BASE.md`, pedido do usuário, com todas as senhas e
  segredos de demonstração em tabelas (acessos de pessoas, MySQL, clients OAuth2 + Access-Codes, parceiros, banco do
  cliente), cada valor com a variável de ambiente que o troca. **Regra do usuário: mantê-lo sempre atualizado** quando
  uma tarefa criar/remover/trocar credencial (memória `passwords-base-file`). Não commitar.
- **Validação do usuário:** o backend da plataforma foi validado por ele ("está tudo certo"). Ele está **terminando a
  revisão do frontend com os casos de uso** e pediu para **aguardar o comando dele** antes de seguir.
- **Ambiente no ar** (pausa curta, nada foi parado): `cinegate-mysql`, `cinegate-mailpit`, 15 processos Java
  (`start-all.sh`) e os containers `cinegate-app` (:4200), `cine-demo` (:4300), `bank-demo` (:4400) (`start-app.sh
  --no-build`). O bank-simulator foi reiniciado com o jar novo da correção acima.

**Commits do checkpoint anterior (2026-12-09), todos já no `origin`:** `52ec305` (041), `4e182a5` (017 etapa 1),
`0c6e989`, `de00e1d`, `46b68c4` (042), `98c5054` (BACKLOG boleto), `f8ff780` (043), `a12c2f0` (044), `14ad895`
(checkpoint).

---

## 1. Objetivo do projeto ou atividade

**Projeto: CineGate.** Plataforma demonstrativa de microsserviços Java/Spring para venda de ingressos de cinema como
serviço. Requisitos em `resources/planning/planning-0001.md`.

**Forma de trabalho: spec-driven** (skill `spec`): a spec é aprovada pelo usuário antes de implementar. Respostas e
documentação em pt-BR; código, comentários, configuração, SQL, testes, Bruno e mensagens de commit em inglês.

**Terminologia do usuário:** **cliente**/**parceiro** = dono do cinema; **usuário** = quem compra (no código,
"cliente final", `customer`); **operador** = equipe da plataforma.

**Atividade das últimas specs desta sessão** (as que tenho detalhadas):
1. **042** — tirar o PIX do Cine Demo: o usuário paga no **banco dele** (simulado, fora da plataforma), o banco avisa
   o cinema, o cinema avisa a plataforma (`CHARGE_PAID`), a plataforma avisa o usuário.
2. **043** — cartão de **débito** emitido por esse banco e autorizado por ele no checkout do cinema.
3. **044** — pedido do usuário: simulador do cinema também em `simulators/`, sem `cinegate` no nome, e frontends dos
   simuladores separados dos da plataforma.

## 2. Contexto técnico e arquitetural

- Stack: Java 8, Spring Boot 2.0.1, Spring Cloud Finchley RC1 (ROUTER: M9, Zuul 1), Eureka, OAuth2 legado, MySQL
  :3708, JPA com `open-in-view=false`. JDK `~/.jdk/jdk1.8.0_212`; Maven `./mvnw`; Node `~/.node/bin`; Flutter
  `~/flutter/bin/flutter`.
- **Estrutura do repositório depois da 044:**
  ```
  platform/                    # 13 serviços da plataforma (cinegate-*)
  frontend/cinegate-app/       # app do usuário (Flutter, :4200); só frontends da plataforma aqui
  simulators/
    cinema/partner-simulator/  # PARTNER-SIMULATOR :33010, pacote com.huntercodexs.partnersimulator, banco partner_simulator
    cinema/cine-demo/          # site do cinema (Angular, :4300)
    bank/bank-simulator/       # BANK-SIMULATOR :33020, pacote com.huntercodexs.banksimulator, banco bank_simulator
    bank/bank-demo/            # app do banco (Angular, :4400)
  ```
- POM raiz = agregador com 15 módulos (13 + `simulators/cinema/partner-simulator` + `simulators/bank/bank-simulator`).
- `env.sh`: `EXTERNAL_SERVICES=(partner-simulator bank-simulator)`; `service_jar` procura em `platform/<nome>` e
  `simulators/*/<nome>`.
- MySQL init: `00-cinegate.sh` (bancos `cinegate_*` + seeds de `platform/`), `01-cinegate-users.sh` (usuário por banco
  `cinegate_*`), `02-bank-simulator.sh`, `03-partner-simulator.sh` (banco e usuário próprios, sem `cinegate`).
- Simuladores ficam **fora do Eureka e do ROUTER**; a plataforma fala com o simulador do cinema só pelo
  PARTNER-INTEGRATION (`X-Api-Key`), e **nunca** fala com o banco.
- Cadeia de pagamento: PIX — usuário paga no Banco Demo → BANK-SIMULATOR avisa o cinema
  (`/partner-simulator/pix/settlements`, assinado HMAC) → cinema emite `CHARGE_PAID` → plataforma. Débito — usuário
  digita o cartão no checkout do Cine Demo → PARTNER-SIMULATOR pede a autorização ao banco
  (`/bank-simulator/card/authorizations`, lojista assinado) → liquida a cobrança → `CHARGE_PAID`.

## 3. Requisitos funcionais e não funcionais

**Spec 042** (concluída): BANK-SIMULATOR com contas de demonstração (agência `0001`, contas `12345-6` Maria Silva e
`65432-1` João Souza, senha `123456`, saldo R$ 1.000,00), sessão de 30 min com bloqueio após 3 senhas erradas, saldo,
extrato, consulta e pagamento do PIX "copia e cola" com `Idempotency-Key`, aviso assinado (HMAC) ao recebedor (sempre o
cinema). Erros 14000–14099. App Banco Demo (Angular, :4400, CORS `bank.cors.allowed-origins`). Sem `cinegate` em nada
(decisão do usuário).

**Spec 043** (concluída):
- Banco = emissor: cartão de débito virtual por conta (BIN `506799`, Luhn; número e CVV mostrados **uma vez**, só
  HMACs guardados), bloquear/desbloquear/gerar outro; rotas de lojista
  `POST ${bank.card.prefix:/bank-simulator/card}/authorizations` e `/{code:[A-Z0-9]{10}}/refunds`, assinadas com
  `X-Merchant-Id`, `X-Timestamp`, `X-Signature` (`sha256=` + hex de `timestamp.body`, janela 300 s); lojistas em
  `bank.card.merchants` (`CINE-DEMO:Cine Demo:cine-demo-merchant-secret-0001`,
  `CINE-CENTRO:Cine Demo Centro:cine-centro-merchant-secret-0001`). Erros 14021–14027; extrato com `CARD_DEBIT` e
  `CARD_REFUND`.
- Cinema: meio `DEBIT_CARD`, rota de checkout `/charges/{id}/debit-payments`, emissor achado pelo BIN
  (`partner.card.issuers`, `partner.card.merchants`); recusa **não encerra** a cobrança (9027 com `reason`), banco fora
  do ar 9026; estorno pede primeiro ao banco; se a liquidação falha depois da aprovação, estorna na hora.
- ORDER e PARTNER-INTEGRATION aceitam `DEBIT_CARD` (nenhum dado de cartão na plataforma). App CineGate com a opção
  débito; Cine Demo com o checkout de débito; Banco Demo com a tela `/card`. Caso de uso novo **UC-0071**.

**Spec 044** (concluída): R1 pastas; R2 nome `PARTNER-SIMULATOR` (módulo, `spring.application.name`, pacote, log em
`${PARTNER_SIMULATOR_LOG_DIR}/PARTNER-SIMULATOR/`); R3 banco `partner_simulator` com migração preservando dados;
R4 build/scripts/compose/CI; R5 docs. **Nada de contrato mudou** (portas, prefixos `/partner-simulator/*`, `X-Api-Key`,
erros 9000–9099, código PIX `PIX-PARTNER-SIM`).

**Specs 041 e 017 etapa 1:** concluídas nesta sessão, antes do trecho que tenho em detalhe; ver
`041-encurtador-de-links.md` (CINEGATE-SHORTENER, faixa 13000–13099, `/s/{code}` no ROUTER) e
`017-autoatendimento-da-conta.md` (etapa 2 depende da 024).

## 4. Decisões técnicas tomadas e suas justificativas

| Decisão | Justificativa / origem |
|---|---|
| Banco do usuário separado do cinema, sem `cinegate` em nada | Decisão do usuário (2026-12-09), cadeia real de pagamento (memória `bank-simulator-real-chain`) |
| Frontends dos simuladores em Angular; da plataforma em Flutter | Decisões do usuário (2026-12-07 e 2026-12-09) |
| Recusa do débito mantém a cobrança pendente | Spec 043: o usuário pode tentar outro meio ou outro cartão |
| Banco guarda só HMAC do número e do CVV | Spec 043: dado de cartão não fica legível em lugar nenhum |
| Boleto não implementado agora | Avaliação de 2026-12-09 (BACKLOG): primeiro a reserva antecipada com prazo, depois PIX com vencimento; boleto só sob demanda do parceiro |
| Nome `partner-simulator`, **não** `cinema-simulator` | Spec 044, D1: o nome está nos prefixos HTTP, no código PIX e nas URLs dos parceiros no PARTNER-INTEGRATION |
| Agrupar por terceiro (`simulators/cinema`, `simulators/bank`), sistema + site | Spec 044, D2; terceiro novo = pasta nova |
| Migrar o banco do simulador com `RENAME TABLE` | Spec 044, D3: pedidos da plataforma referenciam reservas/cobranças do cinema |
| Specs concluídas mantêm nomes antigos | Registro histórico (como na spec 019) |
| OpenAPI de todo serviço/simulador em `/api-docs/<nome>` | Correção pedida pelo usuário (2026-12-10) no BANK-SIMULATOR |
| Senhas num único `resources/PASSWORDS-BASE.md` fora do git, sempre atualizado | Pedido do usuário (2026-12-10) |

**Descartadas** (não repetir):
- PIX pago dentro do Cine Demo (substituído pelo banco na 042).
- `cinema-simulator` como nome (044, D1).
- `simulators/frontend/{cine-demo,bank-demo}` (espalharia cada terceiro em dois lugares).

## 5. Implementações realizadas

Tudo abaixo está **implementado e commitado**.

**043 — BANK-SIMULATOR** (`simulators/bank/bank-simulator/.../banksimulator/`): `domain/{CardStatus,
AuthorizationStatus, CardNumbers}`, entidades `CardEntity`, `CardAuthorizationEntity` (+ repositórios),
`EntryEntity.cardDebit/cardRefund`, `card/{Merchant, MerchantDirectory}`, `CardService`, `CardAuthorizationService`,
`Ledger.cardDebit/cardRefund`, `CardController` (`${api.prefix}/cards/me`, block, unblock) e
`MerchantCardController`; tabelas `bank_cards`, `bank_card_authorizations`; testes `CardFlowTest`, `CardNumbersTest`.

**043 — PARTNER-SIMULATOR** (`simulators/cinema/partner-simulator/.../partnersimulator/`): `ChargeMethod.DEBIT_CARD`
(`isCard()`), `card/{CardIssuerClient, DebitResult}`, `CheckoutService.payWithDebit`, `ChargeService.settleDebit`,
`ApiErrorDto.reason`, coluna `cardIssuer`; teste `DebitCheckoutFlowTest`.

**043 — plataforma e frontends:** `ChargeMethod.DEBIT_CARD` no ORDER e no PARTNER-INTEGRATION
(`OrderFlowTest.debitCardCheckoutInThePartner`, `SimulatorConnectorTest.debitCardChargeCarriesTheCheckoutUrl`);
app CineGate (ARB `payDebit`, `debitTitle`, `debitHint`; `order_screen.dart`); Cine Demo (`checkout-api.payWithDebit`,
`checkout.declined.<reason>`); Banco Demo (`ui/card.ts`, rota `/card`).

**043 — Bruno:** pasta `28 Debit Card` (00 Setup com login próprio, 01–04); variável `bankCardUrl`;
`collection.bru` providers `debitShowtimeId`, `debitCard*`. Evidências `resources/specs/evidencias/043/01`–`12`.

**044:** `git mv` das quatro pastas e do pacote (318 renomeações); `03-partner-simulator.sh`; POM raiz, `env.sh`,
compose, CI (`frontend-cine-demo`, `frontend-bank-demo` com os caminhos novos), Dockerfiles; docs e skills; nota SR1
em `ATUALIZACOES-PENDENTES.md`. Volume local migrado: tabelas movidas (charges 331, reservations 525, seats 7280,
showtimes 208, ticket_types 1040), banco e usuário `cinegate_partner_simulator` removidos.

**Última verificação (044, 2026-12-09):**

| Verificação | Resultado |
|---|---|
| `./mvnw clean package` | BUILD SUCCESS, 1153 testes, 15 módulos |
| App CineGate | `flutter analyze` sem avisos, 75 testes |
| Cine Demo / Banco Demo | 43 / 18 testes; `ng build` sem avisos |
| Plataforma pelos scripts | 15 processos + 3 containers no ar com os nomes novos |
| Bruno completa | 448 requisições, 930 asserts, 0 falhas (Postman: 447 requisições) |
| Init do MySQL num container descartável | cria `partner_simulator` e `bank_simulator`, sem o banco antigo |

## 6. Arquivos e componentes envolvidos

- `simulators/cinema/partner-simulator/**`, `simulators/cinema/cine-demo/**`, `simulators/bank/**`
- `platform/cinegate-order`, `platform/cinegate-partner-integration` (`ChargeMethod`, conector do simulador)
- `frontend/cinegate-app/lib/l10n/app_pt.arb`, `.../order_screen.dart`
- `pom.xml`, `resources/support/scripts/env.sh`, `resources/support/docker/docker-compose.yml`,
  `resources/support/docker/mysql/init/0{0,2,3}-*.sh`, `.github/workflows/ci.yml`
- `resources/support/bruno/cinegate/{27 Bank Simulator, 28 Debit Card}`, `environments/local.bru`, `collection.bru`
- `resources/specs/{042,043,044}-*.md`, `CASOS-DE-USO.md` (71 casos), `ESTADO-ATUAL.md`, `ROADMAP.md`, `BACKLOG.md`
- `AGENTS.md`, `CLAUDE.md`, `README.md`, `.claude/skills/{run-local,new-service}/SKILL.md`

- `simulators/bank/bank-simulator/src/main/resources/application.properties` (`springdoc.api-docs.path`), `.gitignore`,
  `resources/PASSWORDS-BASE.md` (local), `resources/specs/042-banco-simulado-do-usuario.md` (registro de 2026-12-10)

## 7. Problemas encontrados e respectivas soluções

| Problema | Solução |
|---|---|
| `LazyInitializationException` em `card.getAccount().isLocked()` (rotas de lojista fora de transação) | Carregar a conta pelo `AccountRepository` |
| Estorno com `accountId` nulo (fábrica lia campos direto de um proxy Hibernate) | Usar getters e passar a conta explicitamente |
| `jsonPath` ambíguo (MockMvc × `MockRestServiceServer`) | `MockRestRequestMatchers.jsonPath` qualificado |
| Número de cartão de teste falhava no Luhn | `5067991234567898` |
| Pasta 28 da Bruno falhava com 14003 (a 27 termina com logout) | Login próprio no `28/00 Setup` |
| Cobrança de débito de teste paga e esquecida | Estornada à mão (reserva `bdabd57c-b6c4-44d5-a1f1-d46b82e5a3e2`) |

**Ferramentas de verificação** (scratchpad, podem sumir): runner da Bruno
`/tmp/claude-1000/s/207730651922/scratchpad/runner/run.mjs` (rodar com `PATH=~/.node/bin:$PATH node run.mjs
resources/support/bruno/cinegate [pastas]`); scripts de navegador em `.../scratchpad/tools/` (`browse.py`,
`journey043.py`, `decline043.py`, `cancel043.py`). Memórias `bruno-run-via-docker-node` e `flutter-web-visual-check`.

## 8. Pendências e atividades não concluídas

- **Retorno da revisão do frontend × casos de uso** (`resources/specs/CASOS-DE-USO.md`, 71 casos): o usuário está
  terminando; aplicar os ajustes que ele trouxer antes de qualquer spec nova.
- **Push** dos 2 commits de 2026-12-10 (só com pedido).
- Oferecido e **sem resposta**: incluir no `AGENTS.md` a regra de manter o `PASSWORDS-BASE.md` atualizado (hoje só na
  memória do Claude).
- **Diagramas** (o usuário desenha): `ATUALIZACOES-PENDENTES.md` com BK1–BK3 (042), DB1–DB2 (043) e SR1 (044), além
  dos itens anteriores.
- **BACKLOG**: cartão de **crédito** pelo banco; reserva antecipada com prazo / PIX com vencimento / boleto (avaliação
  registrada).
- Spec 017, etapa 2 (depende da 024).
- Pendências anteriores: remover Sleuth/Zipkin; correlation-id nas telas de erro; corrida intermitente `5020` na pasta
  20 da Bruno.

## 9. Próximos passos

**Primeira atividade ao retomar:** conferir se o ambiente continua no ar (`resources/support/scripts/status.sh`;
se não, `start-all.sh` e `start-app.sh --no-build`) e **aguardar o comando do usuário** com o resultado da revisão do
frontend pelos casos de uso. Não iniciar spec nova antes disso.

Depois, ROADMAP, bloco 1:
1. **Spec 035:** console de operação (Flutter; UC-0043 a UC-0046).
2. **Spec 029, etapa 1:** cadastro do cinema e aprovação pelo operador.

Cada spec com a skill `spec`, implementada só depois da aprovação.

## 10. Observações importantes

- Não commitar nem dar push sem pedido explícito. Commits em inglês, terminando com
  `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
- **Caminhos novos (044):** não procure mais `platform/cinegate-partner-simulator`, `frontend/cine-demo`,
  `frontend/bank-demo` nem `simulators/bank-simulator`; o banco do simulador é `partner_simulator`. Volume anterior à
  044: migração no README do simulador ("Dados e dependências").
- Terceiro simulado novo: `simulators/<terceiro>/<sistema>` + site ao lado, sem `cinegate`, banco por script próprio
  no init, `EXTERNAL_SERVICES` (skill `new-service`).
- A plataforma nunca fala com o banco; nenhum dado pessoal vai ao parceiro (LGPD); dados de cartão só entre usuário,
  cinema e banco.
- Preservar CRLF dos arquivos legados (`grep -c $'\r'`, `git diff --stat`).
- Não editar diagramas; não usar `trash/`, `resources/diagrams/old/`, `tasks.ods`.
- Nenhuma versão de stack sobe e nenhuma ferramenta nova entra antes dos blocos 1 e 2 (exceções registradas no
  `AGENTS.md`).
- Senhas e segredos de demonstração: `resources/PASSWORDS-BASE.md` (fora do git; atualizar a cada credencial nova).
- OpenAPI dos simuladores: `/api-docs/partner-simulator` (:33010) e `/api-docs/bank-simulator` (:33020); Swagger UI em
  `/<simulador>/swagger-ui`.
- Acesso ao banco: http://localhost:4400 (agência `0001`, conta `12345-6` ou `65432-1`, senha `123456`); Swagger
  http://localhost:33020/bank-simulator/swagger-ui/index.html.
- `./mvnw clean` com os serviços no ar apaga os jars: parar antes.
