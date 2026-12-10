# Estado atual da plataforma

- **Atualizado em:** 2026-12-09 (spec 044: reorganização do repositório sem mudança de comportamento, com os terceiros
  simulados em `simulators/cinema` (PARTNER-SIMULATOR, sem `cinegate`, e Cine Demo) e `simulators/bank` (BANK-SIMULATOR
  e Banco Demo) e `frontend/` só com a plataforma; antes, a spec 043, prioridade 0: cartão de débito autorizado pelo banco do usuário, com o
  cartão virtual no Banco Demo, o checkout do débito no Cine Demo e o meio `DEBIT_CARD` na plataforma; antes, a spec 042, prioridade 0: banco simulado do usuário, BANK-SIMULATOR e app Banco Demo,
  apartados da plataforma e do cinema: o usuário paga o PIX no banco dele, o banco avisa o cinema, o cinema avisa a
  plataforma; antes, a spec 017, etapa 1, prioridade 0: recuperação e troca de senha e troca de e-mail
  do cliente, com links curtos e telas no app, sem mudar o dono da conta; antes, a spec 041, prioridade 0: encurtador de links CINEGATE-SHORTENER, com o e-mail de
  confirmação levando um link curto `/s/{code}` do ROUTER; antes, em 2026-12-08, a spec 040: correlation-id `X-Correlation-Id` em toda resposta do
  ROUTER e nos logs de todos os serviços; antes, a spec 039: segurança do Admin e do Eureka, com usuário do operador,
  CSRF, bloqueio por tentativas, `/admin` só de redes permitidas e serviços só na máquina local; antes, a spec 038:
  Spring Boot Admin embutido no CINEGATE-DISCOVERY em `/admin`, também pelo ROUTER; antes, em 2026-12-07, a spec 036 concluída: vitrine do app com menu, cidades, cinemas com endereço, filmes com
  cartaz e banner de mídia, paginação e um 2º cinema de demonstração no Rio de Janeiro; antes, a 034: Cine Demo em
  Angular, com o checkout do cartão e o banco simulado do PIX. Próxima spec: 035, console de operação; ROADMAP de
  2026-12-06: frontends funcionais 014 → 034 → 035 e o cadastro do cinema 029 (etapa 1) primeiro, depois negócio a partir
  da 024, técnica por último)
- Arquitetura detalhada: [`000-baseline-arquitetura.md`](000-baseline-arquitetura.md). Próximos passos:
  [`ROADMAP.md`](ROADMAP.md).

## O que existe

- 13 serviços da plataforma em `platform/cinegate-<nome>` (`CINEGATE-<NOME>` no Eureka; spec 020), com as APIs atrás do ROUTER sob o
  prefixo único `/huntercodexs/api/v1/cinegate/<recurso>` (o ROUTER roteia por recurso); DISCOVERY e o simulador do
  parceiro ficam fora desse prefixo.
- Serviços em `platform/` (projetos Maven independentes; `pom.xml` da raiz é só agregador): DISCOVERY, ROUTER,
  AUTHORIZATOR, RULES, POSTAL-CODE, USERS, USER-ADDRESSES, MAILER, PARTNER-INTEGRATION, ORDER, PAYMENT, INVOICE e
  SHORTENER. Terceiros simulados em `simulators/<terceiro>/`, cada um com o sistema e o site (spec 044):
  `simulators/cinema` (PARTNER-SIMULATOR, porta 33010, banco `partner_simulator`, pacote
  `com.huntercodexs.partnersimulator`, e o Cine Demo) e `simulators/bank` (BANK-SIMULATOR e Banco Demo).
- Fora da plataforma (spec 042): **BANK-SIMULATOR** em `simulators/bank/bank-simulator` (porta 33020, banco
  `bank_simulator`, sem `cinegate` no nome, fora do Eureka e do ROUTER), o banco simulado do usuário: contas de
  demonstração (Maria Silva e João Souza, senha 123456), sessão com bloqueio por senha, saldo, extrato, saldo de
  demonstração, consulta e pagamento do PIX copia e cola com `Idempotency-Key`, aviso assinado (HMAC) ao cinema em
  `/partner-simulator/pix/settlements`, devolução quando o cinema recusa e reenvio do aviso por job (`JobLock`).
  Emissor do **cartão de débito** (spec 043): cartão virtual por conta (BIN `506799`, Luhn, número e CVV mostrados uma
  vez, só HMACs guardados; bloquear, desbloquear, gerar outro) e as rotas de lojista `/bank-simulator/card/authorizations`
  (autoriza e debita, idempotente pela cobrança; recusas `14021`–`14024`, `14013`, `14002`) e `/refunds`, assinadas
  pelos cinemas credenciados (`bank.card.merchants`, `14027`). Extrato com `CARD_DEBIT` e `CARD_REFUND`.
- Fluxos funcionais: OAuth2 (token, refresh, check_token), consulta de CEP (síncrona, spec 023), cadastro de usuários e
  endereços, envio de e-mail, consulta de sessões/assentos no parceiro e acesso do parceiro via ROUTER
  (`PTN-CINE-DEMO`).
- Monitoramento (spec 038): Spring Boot Admin 2.0.6 no CINEGATE-DISCOVERY (`http://localhost:33001/admin` pelo ROUTER
  ou `:33000/admin`; tela de login do Admin com o usuário do operador `cinegate-admin` (BCrypt, CSRF, bloqueio após 5
  erros) e logout com sessão; o usuário de máquina do Eureka só alcança `/eureka/**` e `/actuator/**`; pelo ROUTER, só
  de redes locais/privadas, `50015`), com os serviços descobertos pelo Eureka (status, health com detalhes, info e
  métricas; actuator limitado a `health,info,metrics,prometheus`; o link de cada serviço abre o Swagger dele pelo ROUTER). Endereços de todas as telas: README da raiz,
  "Acessos pelo navegador".
- Correlation-id (spec 040): `X-Correlation-Id` em toda resposta do ROUTER (aceito do cliente se válido), repassado
  entre os serviços, threads, jobs e o simulador, e no início de cada linha de log (`[correlationId]`); linha de acesso
  por requisição no ROUTER. Próprio da plataforma, independente do Sleuth/Zipkin. README: "Como rastrear uma transação".
- Links curtos (spec 041): CINEGATE-SHORTENER cria links (`/internal/short-links`, conta interna) para destinos do app
  (origens permitidas), com validade obrigatória e limpeza dos vencidos; o ROUTER os abre em `/s/{code}` sem
  Access-Code (`302`; vencido ou desconhecido → tela "Link expirado" do app). O e-mail de confirmação do cadastro já
  usa o link curto (recuo para o longo se o encurtador falhar).
- Rede local (spec 039): pelos scripts, só o ROUTER (`:33001`) aceita conexões de outros aparelhos; discovery,
  simulador e serviços escutam em `127.0.0.1` (`CINEGATE_BIND_ADDRESS`). O Swagger aberto pelo ROUTER anuncia o ROUTER
  como servidor (`ForwardedHeadersConfig` nos 8 serviços com Swagger).
- Ids públicos (spec 025): o id `AUTO_INCREMENT` de um registro não sai do banco do serviço; rotas, respostas,
  referências entre serviços, token do cliente (`customer:{publicId}`) e `X-Customer-Id` usam o `publicId` (UUID).
- Compra em tempo real (specs 003 e 026): reserva de 10 min com `Idempotency-Key` → tipos de ingresso com preços do
  parceiro → confirmação → **cobrança pedida ao parceiro** (cartão no checkout dele ou PIX dele; só código da reserva, valor, meio e prazo,
  sem dado pessoal; uma por reserva) → o cliente paga no ambiente do parceiro → `CHARGE_PAID` (o parceiro vende os
  assentos junto) → ingressos por e-mail; nota emitida pelo parceiro (`INVOICE_ISSUED`). Recusa e expiração da
  cobrança, cancelamento, pagamento tardio estornado (`lateChargeAt`), estorno de sessão cancelada pedido ao parceiro
  (`REFUNDED`). Eventos do parceiro (webhook via ROUTER com HMAC) e reconciliação do ORDER (60 s, consulta a cobrança
  no parceiro). Pós-venda (spec 018): a reconciliação reenvia o e-mail de ingressos que falhou (até 10 tentativas),
  busca no parceiro a nota que não chegou (`invoiceOverdue` depois de 1 dia) e o cancelamento da nota de um pedido
  estornado (`INVOICE_CANCELED`, `invoiceCanceledAt`); o MAILER grava `FAILED` em toda falha de envio; os jobs do
  ORDER e do PARTNER-INTEGRATION rodam numa réplica por vez (`JobLock`, tabela `scheduled_locks`, relógio do banco).
  Horário da sessão (spec 033): venda até 40 min antes do fim (`endsAt` do parceiro; sem ele, só até o início);
  com o filme começado, só com aceite do cliente (`lateEntryAccepted`) e a sala ≥ 60% livre; cobrança até 30 min
  antes do fim; o cliente cancela a compra paga em até 15 min após a confirmação, com motivo (`REFUNDED`, estorno e
  nota cancelada pelo parceiro); termo de uso 1.3.
  PAYMENT e INVOICE fora do fluxo de compra (mantidos para o modo `PLATFORM` e o faturamento). Conta de
  serviço interna (`cinegate_internal` + `SYS-INTERNAL`) para callbacks e jobs.
- Conta do cliente final (spec 015): app com client `cinegate_customer_app` + Access-Code `APP-WEB`; cadastro com
  termo, CEP e CPF (compensação entre USERS, USER-ADDRESSES, AUTHORIZATOR e MAILER), validação por e-mail, login com
  bloqueio por tentativas, perfil (`/accounts/me`) e compra no nome do cliente do token (ROUTER injeta `X-Customer-Id`;
  pedidos de outro cliente → 404).
- Autoatendimento da conta (spec 017, etapa 1): "Esqueci minha senha" (`/accounts/password/forgot`, sempre `202`;
  link curto de 60 min; `/accounts/password/reset`), troca de senha com a atual (`PUT /accounts/me/password`) e troca de
  e-mail com a senha atual (`POST`/`DELETE /accounts/me/email`, link curto de 24 h para o endereço novo,
  `/accounts/email/confirmation`). O dono da conta é o `userId`: a troca de e-mail muda o login no AUTHORIZATOR e o
  contato no USERS, sem tocar pedidos, endereços nem sessões; o e-mail antigo recebe aviso. Senha nova encerra todas as
  sessões (rotas internas do AUTHORIZATOR). O MAILER envia ao e-mail pendente só pelo `recipient=PENDING_EMAIL`, com o
  endereço buscado no USERS. Textos dos e-mails da conta em `messages/account_pt_BR.properties` do USERS.
- App do cliente final (spec 014): `frontend/cinegate-app`, Flutter **web** na porta 4200 (`start-app.sh`, container nginx), com a
  identidade "Sala escura". Fala só com o ROUTER (`APP-WEB`): sessões com os selos da janela de venda, mapa de
  assentos, reserva (login antes, os assentos voltam depois dele), aceite da entrada com o filme começado, tipos,
  confirmação, pagamento no parceiro (abre o checkout ou mostra o PIX com QR e acompanha o pedido), ingressos e nota,
  cancelamento antes de pagar e da compra paga em 15 min, meus pedidos, cadastro com o endereço pelo CEP (rota anônima
  do `APP-WEB`), validação do e-mail pelo link, login/refresh e perfil com termo novo. Vitrine (spec 036): menu Em
  cartaz / Cinemas / Cidades / Preços (drawer no celular), cidade escolhida no `localStorage`, Em cartaz por filme
  (mesmo filme em vários cinemas = um card), página do filme com a escolha do cinema e do horário, cinemas com endereço
  e "Como chegar", ficha do filme enviada pelo parceiro (classificação indicativa, gêneros, duração, sinopse, direção,
  elenco, trailer; todos os campos opcionais), Preços com o bloco VIP (em breve), cartaz 2:3 com placeholder, banner 16:9 em carrossel com imagem,
  GIF ou vídeo (`video_player`), paginação de 20 (Meus pedidos no servidor), logotipo da faixa de filme e rodapé. Textos
  no ARB pt; 62 testes
  (`flutter test`). O ROUTER responde o preflight CORS das origens de `router.cors.allowed-origins` e é o único dono
  dos headers CORS.
- Cine Demo, parceiro simulado (spec 034): `simulators/cinema/cine-demo`, **Angular** 22 (Node 26.14.0 em `~/.node`) na porta
  4300 (`start-app.sh`, container nginx), tema claro próprio. Área do cliente pública: checkout do cartão (a
  `checkoutUrl` da cobrança abre `/checkout/<chargeId>`; cartões de teste). O PIX não é mais pago aqui (spec 042).
  Cobrança `DEBIT_CARD` (spec 043): o mesmo checkout em modo débito, sem cartões de teste, com o motivo da recusa do
  banco e nova tentativa.
  Back-office com a `X-Api-Key`: sessões e mapa da sala, bilheteria, reservas, cobranças (aprovar, recusar, atrasar,
  emitir nota), eventos (reenvio e envio perturbado) e controles de demonstração. Fala direto com o simulador (CORS
  `partner.cors.allowed-origins`), nunca com o ROUTER. Hospeda a mídia de demonstração dos filmes (`/media`, com CORS;
  ilustrações próprias, spec 036) e o back-office edita o cartaz, o banner e a ficha do filme da sessão e mostra o cinema da chave com a cidade. 41
  testes (`ng test`, Vitest + jsdom; 43 com a spec 043).
- Banco Demo, banco simulado do usuário (spec 042): `simulators/bank/bank-demo`, **Angular** 22 na porta 4400
  (`start-app.sh bank-demo`, container nginx), identidade própria de banco e aviso "sem dinheiro real". Entrar,
  início com saldo e últimas movimentações, saldo de demonstração, "Pagar com Pix" (colar o código → conferir o cinema
  e o valor → senha → comprovante com o E2E; enviado, em processamento ou devolvido com o motivo) e extrato paginado.
  Tela **Cartão** (spec 043): gerar o cartão de débito virtual com a senha (dados mostrados uma vez, copiar número),
  cartão mascarado, bloquear e desbloquear; extrato com "Compra no débito" e "Estorno no débito".
  Fala só com o BANK-SIMULATOR (CORS `bank.cors.allowed-origins`). 18 testes (Vitest + jsdom).
- Dois cinemas de demonstração (spec 036): **Cine Demo** (São Paulo – SP, `PTN-CINE-DEMO`) e **Cine Demo Centro** (Rio de
  Janeiro – RJ, `PTN-CINE-CENTRO`, client `cinegate_partner_cine_centro`), servidos pelo mesmo simulador como
  inquilinos escolhidos pela `X-Api-Key` (sessões, reservas, cobranças, falhas e eventos isolados; eventos assinados com
  as credenciais de cada um). O PARTNER-INTEGRATION guarda o endereço do cinema (`GET /partners?city=&state=`) e repassa
  `posterUrl`/`bannerUrl` da sessão; o ORDER pagina `GET /orders?page&size` (`X-Total-Count`, `X-Page`, expostos pelo
  CORS do ROUTER).
- Dados do comprador e LGPD (specs 016 e 026): nenhum dado pessoal vai ao parceiro; o que o cliente digita no
  checkout/PIX do parceiro (cartão, CPF da nota) vai direto a ele (ressalva D4 no `AGENTS.md`). O `documentOnInvoice`
  do `confirm` é ignorado desde a 026 (a identidade fiscal do USERS e o INVOICE ficam sem chamador no fluxo). CPF
  mascarado nas respostas e no e-mail de ingressos; `personal_data_access_log` (sem o CPF) no USERS e no INVOICE;
  termo 1.2 (pagamento no ambiente do parceiro) com aviso (`termsUpdateAvailable`) e aceite (`POST /accounts/me/terms`);
  cada serviço conecta com o próprio usuário MySQL (`GRANT` só no próprio banco).
- Infraestrutura local: `resources/support/docker/docker-compose.yml` (MySQL 8 :3708 com um banco por serviço + seeds,
  Mailpit :1025/:8025).
- Scripts locais: `resources/support/scripts/` (`env.sh`, `build-all.sh`, `start-all.sh`, `stop-all.sh`, `status.sh`,
  `start-app.sh` (app do cliente em container nginx), `generate-collections.py`).
- Collections: Bruno em `resources/support/bruno/cinegate` (**fonte da verdade**, 19 pastas / 295 requisições; pastas 18–20 = cenários da spec 022, casos de uso em `CASOS-DE-USO.md`) e
  Postman gerada em `resources/support/postman/cinegate.postman_collection.json`.
- CI: `.github/workflows/ci.yml` (`./mvnw -B clean package` com JDK 8; job `frontend-app` com `flutter analyze` e
  `flutter test`).
- Idioma (spec 021, 2026-12-06): comentários, configuração, SQL, scripts, testes e collection em inglês; continuam em
  pt-BR só o conteúdo do cliente final (e-mails, termo, descrição da nota), os dados brasileiros de exemplo e os
  identificadores de contrato herdados (campos do ViaCEP, códigos `INTEIRA`/`MEIA_*` do parceiro; BACKLOG).

## Como verificar

| Verificação | Comando | Resultado esperado |
|---|---|---|
| Consumo da plataforma | `resources/planning/requisitos-de-hardware.md` | 15 JVMs 6,1 GB + MySQL/Mailpit ~0,46 GB (2026-12-09, spec 042: BANK-SIMULATOR 333 MB); recomendado 16 GB |
| Build + testes (unitários/fluxo) | `./mvnw clean package` | BUILD SUCCESS, sem banco/rede (2026-12-09, spec 044: 1153 testes, 15 módulos com os dois simuladores em `simulators/`) |
| App do cliente | `cd frontend/cinegate-app && flutter analyze && flutter test` | sem avisos; 75 testes (2026-12-09, spec 044) |
| Cine Demo | `cd simulators/cinema/cine-demo && npm test && npx ng build` (Node em `~/.node/bin`) | 43 testes; build sem avisos (2026-12-09, spec 044) |
| Banco Demo | `cd simulators/bank/bank-demo && npm test && npx ng build` (Node em `~/.node/bin`) | 18 testes; build sem avisos (2026-12-09, spec 044) |
| Plataforma local | `resources/support/scripts/start-all.sh` e depois `status.sh` | apps UP no Eureka e os dois sistemas externos rodando (simulador do cinema :33010 e BANK-SIMULATOR :33020) |
| Fluxos manuais | Bruno → ambiente `local` → Run collection (pastas 01–27 em ordem) | asserts verdes (2026-12-09, spec 042: 419 requisições / 878 asserts, 0 falhas sem `down -v`, com os frontends no ar; corrida intermitente `5020` conhecida na pasta 20, BACKLOG) |

Não há smoke tests externos: a decisão de 2026-12-03 é que os testes de fluxo fiquem **dentro das aplicações**
(JUnit 4 + Mockito/MockMvc). Desde a spec 002, todo controller tem teste de fluxo (caminho feliz e cada `errorCode`),
todo serviço atrás do ROUTER tem o status check testado, o ROUTER tem o `run()` completo testado e o DISCOVERY tem a
segurança e o Spring Boot Admin testados. Única exceção: os endpoints OAuth2 do AUTHORIZATOR (`/oauth/token`, `check_token`), cobertos por
testes unitários e pela pasta Bruno 01 até a spec 006 (JWT), que troca o OAuth2 legado. Padrão dos testes: AGENTS.md, "Testes (política)".

## Limitações conhecidas

- Sem mensageria: eventos são callbacks HTTP internos via ROUTER, idempotentes, com retentativa e reconciliação.
- Sistema do parceiro (PARTNER-SIMULATOR, com checkout e PIX simulados), adquirente (PAYMENT) e emissor de nota
  (INVOICE) são simulados; PAYMENT e INVOICE estão fora do fluxo de compra desde a spec 026.
- Stack legada (Java 8, Boot 2.0.1, Zuul, Spring Security OAuth2) → spec 004, caminho A (Java 11 + Boot 2.3 + Hoxton, mantendo Eureka/Zuul/OAuth2).
- Endpoints OAuth2 do AUTHORIZATOR sem teste de fluxo (exigem `JdbcTokenStore`/banco) → spec 006.
- A operação da plataforma ainda não tem tela → spec 035, urgente (bloco 1). O back-office do Cine Demo (034) usa a
  `X-Api-Key` digitada, sem login de operador do cinema (portal real na 032). App do cliente só web (mobile no BACKLOG), com o
  token no `localStorage` e o segredo do client no app (spec 014, D4; PKCE/cookies no BACKLOG). Cinema não se cadastra pela plataforma (parceiro de demonstração por seed) → 029, etapa 1 no bloco 1. Login do cliente diferencia "e-mail sem
  conta" de "senha errada" e não limita tentativas por IP (BACKLOG).
- Bancos criados antes das specs 003/015 precisam de ALTERs no ORDER e dos seeds novos (conta interna, client do app,
  `APP-WEB`) (README, "Como rodar localmente"). Bancos anteriores à 036: o Hibernate (`ddl-auto=update`) cria as colunas
  novas do PARTNER-INTEGRATION e do simulador, mas os seeds do 2º cinema (client OAuth2 no AUTHORIZATOR e Access-Code no
  ROUTER) entram por INSERT manual (README do PARTNER-INTEGRATION).
- A vitrine mostra sessão cancelada pelo parceiro como à venda: o PARTNER-INTEGRATION não repassa o `status` (achado da
  036, BACKLOG).
- Nota do parceiro atrasada fica só marcada no pedido (`invoiceOverdue`), sem aviso ao parceiro (spec 018, D3; portal
  do parceiro 032 ou relatórios 011). A expiração de reserva é testada na collection com o tempo de reserva do simulador em segundos (pastas 18 e 20).
- Pagamento tardio decidido pelo relógio do ORDER (`paidAt` do parceiro ≥ prazo da cobrança); uma cobrança por
  reserva, sem troca de meio depois de pedida (BACKLOG).
- Simulador do parceiro com controles de demonstração (`/partner-simulator/api/demo/*`), em memória e só nele.
- Credenciais de demonstração nos `application.properties`/`database.sql`.
- Observabilidade limitada ao actuator; Zipkin desligado → spec 007.

## Histórico

- O histórico de specs anterior (000–004, incluindo a plataforma de vendas e os registros de smoke test) não foi
  versionado e se perdeu na reorganização do repositório (`microservices/` → `platform/`, `specs/` e `support/` →
  `resources/`). O conteúdo técnico foi reconstruído na baseline 000; os registros de execução antigos não existem
  mais.
- Saídas antigas de execução local (logs, `*-smoke*.txt`) continuam em `resources/support/.run/`, que é ignorado
  pelo git, apenas como referência.
