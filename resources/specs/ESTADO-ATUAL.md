# Estado atual da plataforma

- **Atualizado em:** 2026-12-06 (spec 026 concluída: o parceiro vende e cobra o ingresso; próxima spec do bloco 1:
  018, consistência do pós-venda)
- Arquitetura detalhada: [`000-baseline-arquitetura.md`](000-baseline-arquitetura.md). Próximos passos:
  [`ROADMAP.md`](ROADMAP.md).

## O que existe

- 13 serviços em `platform/cinegate-<nome>` (`CINEGATE-<NOME>` no Eureka; spec 020), com as APIs atrás do ROUTER sob o
  prefixo único `/huntercodexs/api/v1/cinegate/<recurso>` (o ROUTER roteia por recurso); DISCOVERY e o simulador do
  parceiro ficam fora desse prefixo.
- Serviços em `platform/` (projetos Maven independentes; `pom.xml` da raiz é só agregador): DISCOVERY, ROUTER,
  AUTHORIZATOR, RULES, POSTAL-CODE, USERS, USER-ADDRESSES, MAILER, PARTNER-INTEGRATION, ORDER, PAYMENT, INVOICE e
  PARTNER-SIMULATOR (externo simulado).
- Fluxos funcionais: OAuth2 (token, refresh, check_token), consulta de CEP (síncrona, spec 023), cadastro de usuários e
  endereços, envio de e-mail, consulta de sessões/assentos no parceiro e acesso do parceiro via ROUTER
  (`PTN-CINE-DEMO`).
- Ids públicos (spec 025): o id `AUTO_INCREMENT` de um registro não sai do banco do serviço; rotas, respostas,
  referências entre serviços, token do cliente (`customer:{publicId}`) e `X-Customer-Id` usam o `publicId` (UUID).
- Compra em tempo real (specs 003 e 026): reserva de 10 min com `Idempotency-Key` → tipos de ingresso com preços do
  parceiro → confirmação → **cobrança pedida ao parceiro** (cartão no checkout dele ou PIX dele; só código da reserva, valor, meio e prazo,
  sem dado pessoal; uma por reserva) → o cliente paga no ambiente do parceiro → `CHARGE_PAID` (o parceiro vende os
  assentos junto) → ingressos por e-mail; nota emitida pelo parceiro (`INVOICE_ISSUED`). Recusa e expiração da
  cobrança, cancelamento, pagamento tardio estornado (`lateChargeAt`), estorno de sessão cancelada pedido ao parceiro
  (`REFUNDED`). Eventos do parceiro (webhook via ROUTER com HMAC) e reconciliação do ORDER (60 s, consulta a cobrança
  no parceiro). PAYMENT e INVOICE fora do fluxo de compra (mantidos para o modo `PLATFORM` e o faturamento). Conta de
  serviço interna (`cinegate_internal` + `SYS-INTERNAL`) para callbacks e jobs.
- Conta do cliente final (spec 015): app com client `cinegate_customer_app` + Access-Code `APP-WEB`; cadastro com
  termo, CEP e CPF (compensação entre USERS, USER-ADDRESSES, AUTHORIZATOR e MAILER), validação por e-mail, login com
  bloqueio por tentativas, perfil (`/accounts/me`) e compra no nome do cliente do token (ROUTER injeta `X-Customer-Id`;
  pedidos de outro cliente → 404).
- Dados do comprador e LGPD (specs 016 e 026): nenhum dado pessoal vai ao parceiro; o que o cliente digita no
  checkout/PIX do parceiro (cartão, CPF da nota) vai direto a ele (ressalva D4 no `AGENTS.md`). O `documentOnInvoice`
  do `confirm` é ignorado desde a 026 (a identidade fiscal do USERS e o INVOICE ficam sem chamador no fluxo). CPF
  mascarado nas respostas e no e-mail de ingressos; `personal_data_access_log` (sem o CPF) no USERS e no INVOICE;
  termo 1.2 (pagamento no ambiente do parceiro) com aviso (`termsUpdateAvailable`) e aceite (`POST /accounts/me/terms`);
  cada serviço conecta com o próprio usuário MySQL (`GRANT` só no próprio banco).
- Infraestrutura local: `resources/support/docker/docker-compose.yml` (MySQL 8 :3708 com um banco por serviço + seeds,
  Mailpit :1025/:8025).
- Scripts locais: `resources/support/scripts/` (`env.sh`, `build-all.sh`, `start-all.sh`, `stop-all.sh`, `status.sh`,
  `generate-collections.py`).
- Collections: Bruno em `resources/support/bruno/cinegate` (**fonte da verdade**, 19 pastas / 276 requisições; pastas 18–20 = cenários da spec 022, matriz em `MATRIZ-CASOS-DE-USO.md`) e
  Postman gerada em `resources/support/postman/cinegate.postman_collection.json`.
- CI: `.github/workflows/ci.yml` (`./mvnw -B clean package` com JDK 8).
- Idioma (spec 021, 2026-12-06): comentários, configuração, SQL, scripts, testes e collection em inglês; continuam em
  pt-BR só o conteúdo do cliente final (e-mails, termo, descrição da nota), os dados brasileiros de exemplo e os
  identificadores de contrato herdados (campos do ViaCEP, códigos `INTEIRA`/`MEIA_*` do parceiro; BACKLOG).

## Como verificar

| Verificação | Comando | Resultado esperado |
|---|---|---|
| Consumo da plataforma | `resources/planning/requisitos-de-hardware.md` | 13 JVMs 4,8 GB (pico 5,0) + MySQL/Mailpit 0,46 GB; subida 183 s; recomendado 16 GB (2026-12-04) |
| Build + testes (unitários/fluxo) | `./mvnw clean package` | BUILD SUCCESS: 664 testes, sem banco/rede (2026-12-06, spec 026 concluída) |
| Plataforma local | `resources/support/scripts/start-all.sh` e depois `status.sh` | 11 apps UP no Eureka (ROUTER + 10 de aplicação) e o simulador rodando |
| Fluxos manuais | Bruno → ambiente `local` → Run collection (pastas 01–20 em ordem) | asserts verdes (2026-12-06, spec 026: 276 requisições / 580 asserts, 0 falhas, após `down -v` e de novo sem `down -v`) |

Não há smoke tests externos: a decisão de 2026-12-03 é que os testes de fluxo fiquem **dentro das aplicações**
(JUnit 4 + Mockito/MockMvc). Desde a spec 002, todo controller tem teste de fluxo (caminho feliz e cada `errorCode`),
todo serviço atrás do ROUTER tem o status check testado, o ROUTER tem o `run()` completo testado e o DISCOVERY tem a
segurança testada. Única exceção: os endpoints OAuth2 do AUTHORIZATOR (`/oauth/token`, `check_token`), cobertos por
testes unitários e pela pasta Bruno 01 até a spec 006 (JWT), que troca o OAuth2 legado. Padrão dos testes: AGENTS.md, "Testes (política)".

## Limitações conhecidas

- Sem mensageria: eventos são callbacks HTTP internos via ROUTER, idempotentes, com retentativa e reconciliação.
- Sistema do parceiro (PARTNER-SIMULATOR, com checkout e PIX simulados), adquirente (PAYMENT) e emissor de nota
  (INVOICE) são simulados; PAYMENT e INVOICE estão fora do fluxo de compra desde a spec 026.
- Stack legada (Java 8, Boot 2.0.1, Zuul, Spring Security OAuth2) → spec 004, caminho A (Java 11 + Boot 2.3 + Hoxton, mantendo Eureka/Zuul/OAuth2).
- Endpoints OAuth2 do AUTHORIZATOR sem teste de fluxo (exigem `JdbcTokenStore`/banco) → spec 006.
- Sem frontend do cliente final (o app é simulado pela collection) → spec 014. Login do cliente diferencia "e-mail sem
  conta" de "senha errada" e não limita tentativas por IP (BACKLOG).
- Bancos criados antes das specs 003/015 precisam de ALTERs no ORDER e dos seeds novos (conta interna, client do app,
  `APP-WEB`) (README, "Como rodar localmente").
- Pedido `PAID` sem a nota do parceiro (o `INVOICE_ISSUED` não chegou) não é cobrado do parceiro → spec 018. A
  expiração de reserva é testada na collection com o tempo de reserva do simulador em segundos (pastas 18 e 20).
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
