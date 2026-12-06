# Estado atual da plataforma

- **Atualizado em:** 2026-12-06 (spec 025: ids públicos UUID; nova ordem do bloco 1 aprovada, próxima spec: 026 cobrança do ingresso pelo parceiro, em rascunho)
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
- Compra em tempo real (spec 003): reserva de 10 min com `Idempotency-Key` → tipos de ingresso com preços do parceiro
  → confirmação → cartão (síncrono) ou PIX (assíncrono, aviso do PAYMENT por rota interna) → nota → ingressos por
  e-mail; recusa, cancelamento, expiração, compensação com estorno (`RESERVATION_LOST`) e estorno de sessão cancelada
  (`REFUNDED`). Eventos do parceiro (webhook via ROUTER com HMAC) e reconciliação do ORDER (60 s). Conta de serviço
  interna (`cinegate_internal` + `SYS-INTERNAL`) para callbacks e jobs.
- Conta do cliente final (spec 015): app com client `cinegate_customer_app` + Access-Code `APP-WEB`; cadastro com
  termo, CEP e CPF (compensação entre USERS, USER-ADDRESSES, AUTHORIZATOR e MAILER), validação por e-mail, login com
  bloqueio por tentativas, perfil (`/accounts/me`) e compra no nome do cliente do token (ROUTER injeta `X-Customer-Id`;
  pedidos de outro cliente → 404).
- Dados do comprador e LGPD (spec 016): CPF na nota por escolha do cliente no `confirm` (`documentOnInvoice`; sem
  CPF na conta → `5022`), identidade fiscal pela rota interna do USERS, CPF cifrado no INVOICE (AES-256-GCM,
  `INVOICE_DATA_KEY`) e mascarado nas respostas e no e-mail de ingressos; notas do parceiro em
  `/partners/me/invoices` (lista mascarada, detalhe completo só das notas emitidas em nome dele);
  `personal_data_access_log` (sem o CPF) no USERS e no INVOICE; termo 1.1 com aviso (`termsUpdateAvailable`) e aceite
  (`POST /accounts/me/terms`); cada serviço conecta com o próprio usuário MySQL (`GRANT` só no próprio banco).
- Infraestrutura local: `resources/support/docker/docker-compose.yml` (MySQL 8 :3708 com um banco por serviço + seeds,
  Mailpit :1025/:8025).
- Scripts locais: `resources/support/scripts/` (`env.sh`, `build-all.sh`, `start-all.sh`, `stop-all.sh`, `status.sh`,
  `generate-collections.py`).
- Collections: Bruno em `resources/support/bruno/cinegate` (**fonte da verdade**, 19 pastas / 250 requisições; pastas 18–20 = cenários da spec 022, matriz em `MATRIZ-CASOS-DE-USO.md`) e
  Postman gerada em `resources/support/postman/cinegate.postman_collection.json`.
- CI: `.github/workflows/ci.yml` (`./mvnw -B clean package` com JDK 8).
- Idioma (spec 021, 2026-12-06): comentários, configuração, SQL, scripts, testes e collection em inglês; continuam em
  pt-BR só o conteúdo do cliente final (e-mails, termo, descrição da nota), os dados brasileiros de exemplo e os
  identificadores de contrato herdados (campos do ViaCEP, códigos `INTEIRA`/`MEIA_*` do parceiro; BACKLOG).

## Como verificar

| Verificação | Comando | Resultado esperado |
|---|---|---|
| Consumo da plataforma | `resources/planning/requisitos-de-hardware.md` | 13 JVMs 4,8 GB (pico 5,0) + MySQL/Mailpit 0,46 GB; subida 183 s; recomendado 16 GB (2026-12-04) |
| Build + testes (unitários/fluxo) | `./mvnw clean package` | BUILD SUCCESS: 659 testes, sem banco/rede (2026-12-06, spec 025 concluída) |
| Plataforma local | `resources/support/scripts/start-all.sh` e depois `status.sh` | 11 apps UP no Eureka (ROUTER + 10 de aplicação) e o simulador rodando |
| Fluxos manuais | Bruno → ambiente `local` → Run collection (pastas 01–20 em ordem) | asserts verdes (2026-12-06, spec 025: 250 requisições / 464 asserts, 0 falhas, após `down -v` e de novo sem `down -v`) |

Não há smoke tests externos: a decisão de 2026-12-03 é que os testes de fluxo fiquem **dentro das aplicações**
(JUnit 4 + Mockito/MockMvc). Desde a spec 002, todo controller tem teste de fluxo (caminho feliz e cada `errorCode`),
todo serviço atrás do ROUTER tem o status check testado, o ROUTER tem o `run()` completo testado e o DISCOVERY tem a
segurança testada. Única exceção: os endpoints OAuth2 do AUTHORIZATOR (`/oauth/token`, `check_token`), cobertos por
testes unitários e pela pasta Bruno 01 até a spec 006 (JWT), que troca o OAuth2 legado. Padrão dos testes: AGENTS.md, "Testes (política)".

## Limitações conhecidas

- Sem mensageria: eventos são callbacks HTTP internos via ROUTER, idempotentes, com retentativa e reconciliação.
- Adquirente (PAYMENT), emissor de nota (INVOICE) e sistema do parceiro (PARTNER-SIMULATOR) são simulados.
- Stack legada (Java 8, Boot 2.0.1, Zuul, Spring Security OAuth2) → spec 004, caminho A (Java 11 + Boot 2.3 + Hoxton, mantendo Eureka/Zuul/OAuth2).
- Endpoints OAuth2 do AUTHORIZATOR sem teste de fluxo (exigem `JdbcTokenStore`/banco) → spec 006.
- Sem frontend do cliente final (o app é simulado pela collection) → spec 014. Login do cliente diferencia "e-mail sem
  conta" de "senha errada" e não limita tentativas por IP (BACKLOG).
- Bancos criados antes das specs 003/015 precisam de ALTERs no ORDER e dos seeds novos (conta interna, client do app,
  `APP-WEB`) (README, "Como rodar localmente").
- A reconciliação do ORDER não reemite nota de pedido `PAID` sem nota (BACKLOG). A expiração de reserva é testada na
  collection com o tempo de reserva do simulador em segundos (pastas 18 e 20).
- Timeout na confirmação após o pagamento: o ORDER libera a reserva e estorna; se o parceiro real já tiver confirmado,
  o assento fica vendido sem pedido (consulta do estado da reserva no parceiro → BACKLOG).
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
