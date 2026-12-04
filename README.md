# CineGate

> **CineGate** é o nome da plataforma desde 2026-12-04 (spec 019). O nome anterior era **ARCH DEMO** (`arch-demo`);
> registros históricos (specs concluídas, checkpoints e a documentação original abaixo) mantêm o nome da época.

Plataforma demonstrativa de **arquitetura de microsserviços** em Java/Spring: uma plataforma de **venda de ingressos
de cinema como serviço**. Não temos cinema: atendemos **parceiros** (operadores de cinema) que integram o sistema
deles ao nosso, e o cliente final compra pela plataforma. A base é o **cadastro de usuários** (dados pessoais,
endereços com consulta de CEP e envio de e-mails). Sobre ela estão a **integração com os parceiros** e a **venda**:
reserva de assentos no parceiro, pagamento (adquirente simulada), nota (emissor simulado) e ingressos por e-mail
([baseline da arquitetura](resources/specs/000-baseline-arquitetura.md)). Requisitos do produto em
[`resources/planning/planning-0001.md`](resources/planning/planning-0001.md).

- Idioma: Português Brasil (pt-br). O README em inglês foi removido; veja [resources/specs/ESTADO-ATUAL.md](resources/specs/ESTADO-ATUAL.md)
- Versão dos artefatos: 1.0.0-SNAPSHOT


# Sumário

- Objetivo da plataforma
- Arquitetura em resumo
- Estrutura do repositório
- Requisitos
- Como rodar localmente
- Como consumir as APIs
- Collections (Bruno e Postman)
- Testes e CI
- Como adicionar um novo microsserviço
- Documentação de trabalho (specs, backlog, agentes)
- Detalhes da arquitetura (documentação original, com diagramas)


# Objetivo da plataforma

- Cadastro de **dados pessoais básicos** dos usuários → `SERVICE-USERS`
- Cadastro de **endereços** dos usuários, preenchidos a partir do CEP → `SERVICE-USER-ADDRESSES` (usa o `SERVICE-POSTAL-CODE`)
- **Envio de mensagens por e-mail** para usuários cadastrados → `SERVICE-MAILER`
- **Integração com os sistemas dos parceiros** (cinemas): sessões, mapa de assentos e reservas → `SERVICE-PARTNER-INTEGRATION`
  (o parceiro de demonstração é o `SERVICE-PARTNER-SIMULATOR`)
- **Pedidos de ingressos** do cliente final: reserva os assentos no parceiro, cobra, emite a nota e envia os ingressos
  → `SERVICE-ORDER`
- **Pagamentos** dos pedidos (adquirente simulada) → `SERVICE-PAYMENT`
- **Notas** dos pedidos, emitidas em nome do parceiro (emissor simulado) → `SERVICE-INVOICE`
- **Acesso dos parceiros** pela plataforma: client OAuth2 próprio e Access-Code que só alcança a integração, com o
  parceiro identificado pela credencial → `SERVICE-ROUTER` + `SERVICE-AUTHORIZATOR`
- **Conta do cliente final** (spec 015): cadastro pelo app com termo de uso, CEP e CPF, validação por e-mail, login e
  compra no nome do cliente do token → `SERVICE-USERS` + `SERVICE-AUTHORIZATOR` + `SERVICE-ROUTER` + `SERVICE-ORDER`

Cada função fica em um microsserviço com banco próprio. A comunicação entre serviços é síncrona (REST), sempre
passando pelo `SERVICE-ROUTER`. Ainda não há eventos/mensageria (veja as limitações conhecidas em [resources/specs/ESTADO-ATUAL.md](resources/specs/ESTADO-ATUAL.md)).

O plano de trabalho e o registro do que foi feito estão em [`resources/specs/`](resources/specs/README.md); a evolução
prevista pelo planning (catálogo, salas, promoções, JWT, API-first, observabilidade, K8s, frontend etc.) está no
[`ROADMAP.md`](resources/specs/ROADMAP.md).

**Integração com parceiros:** nos dois sentidos e **sempre pelo ROUTER**; o SERVICE-PARTNER-INTEGRATION nunca é exposto
diretamente. A plataforma chama o sistema do parceiro (`X-Api-Key`), e o parceiro acessa a plataforma pelo ROUTER
(`client_credentials` + Access-Code de parceiro). Os eventos do parceiro (webhooks, spec 003) também são assinados com
HMAC-SHA256 (`X-Timestamp` + `X-Signature`).


# Arquitetura em resumo

![Arquitetura da plataforma](resources/diagrams/Platform-Architecture.png)

> Diagrama editável no [draw.io](https://app.diagrams.net): abra `resources/diagrams/Platform-Architecture.drawio.png`
> (imagem com o diagrama embutido). Versões antigas e visões descontinuadas (Components/Design) ficam em
> `resources/diagrams/old/`.

| Namespace | Serviço | Pasta | Porta | Banco (MySQL :3708) | Função |
|---|---|---|---|---|---|
| — | SERVICE-DISCOVERY | `platform` | 33000 | — | Eureka Server (basic auth) |
| — | SERVICE-ROUTER | `platform` | 33001 | `cinegate_router` | Gateway (Zuul): roteamento, Access-Code, validação de token, status dos serviços |
| core | SERVICE-AUTHORIZATOR | `platform` | aleatória | `cinegate_authorizator` | Servidor OAuth2 (token, refresh, check_token). Tokens persistidos no banco. Credenciais dos clientes finais (BCrypt, bloqueio por tentativas) |
| core | SERVICE-RULES | `platform` | aleatória | `cinegate_rules` | Regras de uso dos serviços (`serviceId` + `rulesCode`) |
| core | SERVICE-POSTAL-CODE | `platform` | aleatória | `cinegate_postal_code` | Consulta de CEP (ViaCEP) com cache, modo síncrono ou assíncrono (webhook) |
| users | SERVICE-USERS | `platform` | aleatória | `cinegate_users` | Dados pessoais dos usuários e conta do cliente final (cadastro, termo, validação do e-mail, perfil) |
| users | SERVICE-USER-ADDRESSES | `platform` | aleatória | `cinegate_user_addresses` | Endereços dos usuários (valida usuário + completa pelo CEP) |
| users | SERVICE-MAILER | `platform` | aleatória | `cinegate_mailer` | Envio de e-mail aos usuários + histórico |
| integration | SERVICE-PARTNER-INTEGRATION | `platform` | aleatória | `cinegate_partner_integration` | Cadastro dos parceiros + um conector por tipo de sistema; único serviço que fala com os parceiros |
| sales | SERVICE-ORDER | `platform` | aleatória | `cinegate_order` | Pedidos do cliente final: reserva, pagamento, nota, ingressos e e-mail (orquestra a compra) |
| sales | SERVICE-PAYMENT | `platform` | aleatória | `cinegate_payment` | Pagamentos dos pedidos; adquirente simulada atrás da interface `PaymentGateway` |
| sales | SERVICE-INVOICE | `platform` | aleatória | `cinegate_invoice` | Notas dos pedidos em nome do parceiro; emissor simulado atrás da interface `InvoiceIssuer` |
| externo (simulador) | SERVICE-PARTNER-SIMULATOR | `platform` | 33010 | `cinegate_partner_simulator` | Simula o sistema de um parceiro (sessões, assentos, reservas). Fora do Eureka e do ROUTER; exige `X-Api-Key` |

Os namespaces são agrupamentos lógicos (diagrama e documentação); todos os serviços ficam em `platform`.

**Fluxo de compra** (spec 003, sempre via ROUTER):

```
cliente final → ROUTER → ORDER
  POST /orders                ORDER → USERS (comprador) → PARTNER-INTEGRATION (sessão, tipos de ingresso, reserva
                              com Idempotency-Key) → parceiro            ⇒ RESERVED (assentos presos por 10 min, expiresAt)
  PUT  /orders/{id}/tickets   tipo de ingresso por assento (INTEIRA, MEIA_ESTUDANTE...) ⇒ total = soma dos preços do parceiro
  POST /orders/{id}/confirm   confere a reserva no parceiro             ⇒ CONFIRMED (tipos e total travados)
  POST /orders/{id}/pay       ORDER → PAYMENT
                                cartão aprovado: PARTNER-INTEGRATION confirma (SOLD) → PAID → ingressos → INVOICE → MAILER
                                cartão recusado: libera os assentos → CANCELED (PAYMENT_REFUSED)
                                PIX: PAYMENT_PENDING + QR code; o PAYMENT avisa o ORDER na liquidação (rota interna)

parceiro → ROUTER (client_credentials + PTN-CINE-DEMO + HMAC) → PARTNER-INTEGRATION → ORDER (rota interna)
  RESERVATION_EXPIRED | RESERVATION_RELEASED → pedido aberto CANCELED
  SHOWTIME_CANCELED → abertos CANCELED, pagos estornados (REFUNDED)       SEATS_CHANGED → só log
ORDER, a cada 60 s: reservas vencidas → CANCELED (EXPIRED); PIX sem aviso → consulta o PAYMENT; estornos pendentes
```

Estados do pedido: `RESERVED → CONFIRMED → PAID | PAYMENT_PENDING → PAID`, `CANCELED` (cliente, recusa, vencimento,
evento do parceiro ou reserva perdida após o pagamento, com estorno) e `PAID → REFUNDED` (sessão cancelada). Chamadas
sem usuário (callbacks, jobs) usam a conta de serviço interna (`cinegate_internal` + `SYS-INTERNAL`), a única aceita
pelo ROUTER em rotas `/internal/`.

**Acesso do parceiro:** o parceiro usa o próprio client OAuth2 (grant `client_credentials`) e o Access-Code
`PTN-CINE-DEMO`. O ROUTER só deixa esse Access-Code alcançar `/service-partner-integration/` (403 `50009` fora dela) e
envia ao serviço o header `X-Partner-Code`, derivado da credencial e nunca aceito do cliente (400 `50010`). Com ele o
SERVICE-PARTNER-INTEGRATION só mostra os dados do próprio parceiro, em modo leitura (403 `8008`).

**Conta do cliente final** (spec 015): o app usa o client OAuth2 `cinegate_customer_app` e o Access-Code `APP-WEB`.

```
app sem login: token client_credentials (anônimo) → só termo, cadastro, validação e catálogo (senão 401 50013)
  POST /accounts/sign-up → USERS: usuário PENDING_VERIFICATION → endereço (USER-ADDRESSES + CEP)
                           → credencial (AUTHORIZATOR, rota interna) → e-mail com o token (MAILER)
  POST /accounts/verification {token} → credencial ativada → conta ACTIVE
login: grant password (e-mail + senha) no client do app → token com user_name = customer:{userId}
  ROUTER: token do client do Access-Code (senão 401 50014) → injeta X-Customer-Id (400 50012 se vier do cliente)
  GET/PUT /accounts/me, POST /orders (comprador = cliente), GET /orders (só os dele), pedido alheio → 404 5001
```

Login bloqueado até validar o e-mail; 5 senhas erradas bloqueiam por 15 min. Em requisições de cliente, o ORDER chama
os demais serviços com a conta interna (o `APP-WEB` só alcança as rotas de entrada).

Stack: Java 8, Spring Boot 2.0.1, Spring Cloud Finchley (Eureka, Zuul, Ribbon, Hystrix, Sleuth), Spring Security
OAuth2, JPA/Hibernate + MySQL, Micrometer/Prometheus (endpoint `/actuator/prometheus`), springdoc-openapi, Lombok.
Os serviços originais também têm um appender Logstash (`logstash.host:5000`) e Zipkin (desligado por padrão); ELK e
Zipkin **não** fazem parte do ambiente local.


# Estrutura do repositório

```
cinegate/
├── platform/                 # um projeto Maven por serviço (independentes)
│   └── service-*/            #   src/main/resources/database.sql = DDL + dados de exemplo do serviço
├── pom.xml, mvnw             # POM agregador (só lista os módulos) + Maven Wrapper
├── resources/
│   ├── planning/             # planejamento do produto (planning-0001.md: RF001–RF020, IMPL001–IMPL043)
│   ├── specs/                # specs, baseline, roadmap, estado atual (ESTADO-ATUAL.md) e backlog
│   ├── diagrams/             # diagramas atuais (draw.io); old/ = histórico
│   ├── midias/               # imagens usadas neste README
│   └── support/
│       ├── docker/           # docker-compose: MySQL 8.0 (:3708) + Mailpit (SMTP :1025, UI :8025)
│       ├── scripts/          # env, build, start, stop, status, gerador da collection Postman
│       ├── bruno/cinegate/  # collection Bruno (fonte da verdade)
│       └── postman/          # collection Postman (v2.1), gerada a partir da Bruno
├── .github/workflows/ci.yml  # CI: build + testes
└── AGENTS.md, CLAUDE.md      # guia para agentes de IA e colaboradores
```


# Requisitos

- **JDK 8** (testado com `jdk1.8.0_212`). Os scripts usam `~/.jdk/jdk1.8.0_212` se `JAVA_HOME` não estiver definido.
- **Docker** com Docker Compose (MySQL 8.0 e Mailpit).
- **Maven 3.9**: já incluso pelo Maven Wrapper (`./mvnw`), que baixa o Maven na primeira execução.
- Acesso à internet: dependências Maven (Maven Central e `repo.spring.io/milestone`) e consulta de CEP (`viacep.com.br`).
- Portas livres: 3708 (MySQL), 1025/8025 (Mailpit), 33000 (Eureka), 33001 (Router), 33010 (simulador do parceiro). Os
  demais serviços usam porta aleatória.
- **Hardware:** a plataforma inteira (13 JVMs + MySQL + Mailpit) usa ~5,4 GB de RAM. Mínimo de 8 GB (só a plataforma);
  **recomendado 16 GB** e 4 núcleos com SSD (plataforma + IDE + navegador). Medição, perfis e previsão para
  Kubernetes: [`resources/planning/requisitos-de-hardware.md`](resources/planning/requisitos-de-hardware.md).


# Como rodar localmente

```bash
# 1. infraestrutura (MySQL com os bancos e dados de exemplo + Mailpit)
docker compose -f resources/support/docker/docker-compose.yml up -d

# 2. build de todos os serviços (use --tests para rodar os testes)
resources/support/scripts/build-all.sh

# 3. sobe os serviços na ordem correta (discovery, router, simulador do parceiro, demais) e espera o Eureka (~2 min)
resources/support/scripts/start-all.sh

# 4. fluxos ponta a ponta: collection Bruno (ver "Collections") com a plataforma no ar

# status / parar
resources/support/scripts/status.sh
resources/support/scripts/stop-all.sh
```

- Painel do Eureka: http://localhost:33000 (usuário `cinegate`, senha em `eureka.security.password`).
- E-mails enviados: http://localhost:8025 (Mailpit).
- Logs: `resources/support/.run/logs/<servico>.out` (saída do processo) e `~/logs/SERVICE-*/` (`logging.file`).
- Reset do banco (recarrega todos os `database.sql`): `docker compose -f resources/support/docker/docker-compose.yml down -v`.
  Necessário também em ambientes criados antes da renomeação SERVICE-DEMO → SERVICE-POSTAL-CODE (banco
  `cinegate_postal_code` e regra do RULES vêm dos seeds). Os serviços de vendas/integração criam o próprio banco se ele não
  existir (`createDatabaseIfNotExist`); o parceiro e as sessões de demonstração são criados na subida.
- Para rodar pela IDE, suba primeiro a infraestrutura (passo 1), depois DISCOVERY → ROUTER → demais serviços.
- Memória: os scripts sobem 13 JVMs com `JAVA_OPTS=-Xms64m -Xmx256m -XX:MaxMetaspaceSize=160m -XX:+UseSerialGC`
  (cerca de 5 GB no total). Sem o limite, cada JVM do Java 8 reserva 1/4 da RAM. Sobrescreva com `JAVA_OPTS`.
- Bancos do ORDER criados antes da spec 003: o `ddl-auto=update` cria as tabelas e colunas novas, mas não alarga
  `orders.status` nem libera `orders.total`. Rode `ALTER TABLE orders MODIFY status varchar(20) NOT NULL;` e
  `ALTER TABLE orders MODIFY total decimal(10,2) NULL;` no `cinegate_order` (ou `down -v`).
- Bancos criados antes da conta de serviço interna (spec 003, fase 1) não têm o client `cinegate_internal` nem o
  Access-Code `SYS-INTERNAL`: recrie o volume (`down -v`) ou rode os `INSERT` com `id` 4 dos `database.sql` do
  AUTHORIZATOR e do ROUTER (a coluna `internalAccess` é criada pelo `ddl-auto=update`).
- Bancos criados antes do acesso de parceiros recebem as tabelas e colunas novas pelo `ddl-auto=update`, mas
  não os registros novos de seed (client OAuth2 `cinegate_partner_cine_demo` e Access-Code `PTN-CINE-DEMO`). Recrie
  o volume (`down -v`) ou rode os `INSERT` com `id` 3 dos `database.sql` do AUTHORIZATOR e do ROUTER.
- Bancos criados antes da conta do cliente final (spec 015): o `ddl-auto=update` cria as tabelas e colunas novas
  (`customer_credentials`, `user_email_verifications`, colunas de conta em `users` com os usuários existentes `ACTIVE`,
  `customerAccess`/`anonymousRoutes` em `access_control_router`), mas não os seeds: recrie o volume (`down -v`) ou rode
  os `INSERT` com `id` 5 dos `database.sql` do AUTHORIZATOR (client `cinegate_customer_app`) e do ROUTER (Access-Code
  `APP-WEB`).

### Variáveis de ambiente (todas opcionais; o padrão é o valor de demonstração)

| Variável | Padrão | Uso |
|---|---|---|
| `DB_HOST`, `DB_PORT`, `DB_USERNAME`, `DB_PASSWORD` | `localhost`, `3708`, `root`, `root123` | MySQL de todos os serviços (conexão e planejamento dos bancos: [`resources/planning/arquitetura-de-dados.md`](resources/planning/arquitetura-de-dados.md)) |
| `EUREKA_USERNAME`, `EUREKA_PASSWORD` | `cinegate`, `1234567890-1111-2222-3411111-000001` | Eureka e checagem de status |
| `ROUTER_ACCESS_CODE` | `XYZ-123` | Access-Code usado pelos serviços quando a requisição original não traz um |
| `ROUTER_SELF_URL` | `http://localhost:33001` | URL do próprio ROUTER usada na checagem de status dos serviços (nunca o `Host` da requisição) |
| `ROUTER_URL` | `http://localhost:33001` | Router usado pelos serviços USERS, USER-ADDRESSES, MAILER e ORDER |
| `JAVA_OPTS` | `-Xms64m -Xmx256m -XX:MaxMetaspaceSize=160m -XX:+UseSerialGC` | Opções da JVM de cada serviço nos scripts |
| `CEP_RULES_CODE` | `XYZ12345` | rulesCode enviado pelo USER-ADDRESSES ao serviço de CEP |
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_FROM` (+ `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_SMTP_AUTH`, `MAIL_SMTP_STARTTLS`) | `localhost`, `1025`, `no-reply@cinegate.local` | SMTP do MAILER |
| `PARTNER_SIMULATOR_URL` | `http://localhost:33010` | URL do parceiro de demonstração (cadastrada na primeira subida do PARTNER-INTEGRATION) |
| `PARTNER_CINE_DEMO_API_KEY` / `PARTNER_SIMULATOR_API_KEY` | `cine-demo-api-key-0001` | API key do parceiro `CINE-DEMO`: a enviada pelo PARTNER-INTEGRATION e a esperada pelo simulador (devem ser iguais) |
| `PARTNER_SIMULATOR_PORT` | `33010` | Porta do simulador do parceiro |
| `PARTNER_WEBHOOK_SECRET` / `PARTNER_CINE_DEMO_WEBHOOK_SECRET` | `cine-demo-webhook-secret-0001` | Segredo HMAC dos eventos do parceiro: o usado pelo simulador e o esperado pelo PARTNER-INTEGRATION (devem ser iguais) |
| `PLATFORM_ROUTER_URL`, `PLATFORM_CLIENT_ID`, `PLATFORM_CLIENT_SECRET`, `PLATFORM_ACCESS_CODE` | `http://localhost:33001`, `cinegate_partner_cine_demo`, `11111111-2222-3333-4444-777777777777`, `PTN-CINE-DEMO` | Credencial com que o simulador envia os eventos à plataforma (via ROUTER) |
| `PARTNER_HOLD_MINUTES`, `PARTNER_EXPIRATION_JOB_ENABLED`, `PARTNER_EXPIRATION_JOB_INTERVAL_MS`, `PARTNER_NOTIFICATIONS_ENABLED` | `10`, `true`, `30000`, `true` | Reserva no simulador: tempo de retenção, job de expiração e envio de eventos |
| `INTERNAL_CLIENT_ID`, `INTERNAL_CLIENT_SECRET`, `INTERNAL_ACCESS_CODE` | `cinegate_internal`, `11111111-2222-3333-4444-888888888888`, `SYS-INTERNAL` | Conta de serviço interna (ORDER, PAYMENT, PARTNER-INTEGRATION, USERS) |
| `USERS_TERMS_VERSION` | `1.0` | Termo de uso vigente (texto em `service-users/src/main/resources/terms/terms-<versao>.md`) |
| `USERS_VERIFICATION_TTL_HOURS`, `USERS_VERIFICATION_RESEND_INTERVAL_SECONDS`, `USERS_VERIFICATION_LINK` | `24`, `60`, `http://localhost:4200/account/verify?token=` | Token de validação do e-mail: validade, intervalo mínimo do reenvio e link do e-mail |
| `AUTH_CUSTOMER_MAX_FAILED_ATTEMPTS`, `AUTH_CUSTOMER_LOCK_MINUTES` | `5`, `15` | Bloqueio do login do cliente final por senhas erradas |
| `PAYMENT_PIX_SETTLE_SECONDS` | `5` | Liquidação automática do PIX na adquirente simulada (`0` desliga; use `simulate-pix`) |
| `ORDER_RECONCILE_ENABLED`, `ORDER_RECONCILE_INTERVAL_MS`, `ORDER_PIX_GRACE_SECONDS` | `true`, `60000`, `30` | Reconciliação do ORDER e tolerância do PIX após o fim da reserva |
| `WEBHOOK_BLOCK_PRIVATE_NETWORK` | `false` | `true` bloqueia webhooks para rede privada/loopback no SERVICE-POSTAL-CODE (use `true` fora do ambiente local) |
| `CINEGATE_LOG_DIR` | `~/logs` | Diretório dos arquivos de log |
| `JAVA_HOME`, `MVN` | `~/.jdk/jdk1.8.0_212`, `./mvnw` | Usados pelos scripts de `resources/support/scripts` |


# Como consumir as APIs

Todas as chamadas passam pelo **SERVICE-ROUTER** (`http://localhost:33001`).

1. **Gerar o token** (basic auth = client OAuth2; corpo = operador):

```bash
curl -X POST -u 'cinegate_client_1:11111111-2222-3333-4444-555555555555' \
  'http://localhost:33001/huntercodexs/cinegate/service-authorizator/api/rest/oauth/v1/oauth/token' \
  -d 'grant_type=password&username=OAUTH2DEMO_USER&password=1234567890'
```

2. **Chamar um serviço** com `Access-Code` e `Authorization: Bearer <access_token>`:

```bash
curl -X POST 'http://localhost:33001/huntercodexs/cinegate/service-users/api/users' \
  -H 'Access-Code: XYZ-123' -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"name":"Maria da Silva","email":"maria@example.com","phone":"12999998888","birthDate":"1990-05-20"}'
```

### Dados de demonstração (carregados pelos `database.sql`)

| Tipo | Valor |
|---|---|
| Clients OAuth2 | `cinegate_client_1` / `11111111-2222-3333-4444-555555555555` (read, write) e `cinegate_client_2` / `11111111-2222-3333-4444-666666666666` (read) |
| Client OAuth2 do parceiro | `cinegate_partner_cine_demo` / `11111111-2222-3333-4444-777777777777` (scope `partner`: somente `client_credentials`) |
| Operadores | `OAUTH2DEMO_ADMIN`, `OAUTH2DEMO_USER`, `OAUTH2DEMO_CLIENT` — senha `1234567890` (armazenada em BCrypt) |
| Access-Codes (router) | `XYZ-123` (client 1) e `XYZ-456` (client 2), acesso a todas as rotas; `PTN-CINE-DEMO` (parceiro `CINE-DEMO`), só `/huntercodexs/cinegate/service-partner-integration/` |
| Adquirente simulada (PAYMENT) | `PIX` sempre aprova; `CREDIT_CARD` exige `cardToken`: `tok_declined` e `tok_insufficient_funds` são recusados, qualquer outro token (ex.: `tok_visa`) é aprovado |
| Regras (rules) | `SERVICE-POSTAL-CODE` + `XYZ12345` |
| Parceiro (criado na subida) | `1` / `CINE-DEMO` / "Cine Demo" → SERVICE-PARTNER-SIMULATOR |
| Sessões do simulador (criadas na subida) | 2 sessões no dia seguinte, salas com filas A–E e 8 assentos por fila |

### Endpoints

Prefixo de cada serviço: `/huntercodexs/cinegate/<service-name>/api`.

| Serviço | Método e path | Descrição |
|---|---|---|
| AUTHORIZATOR | `POST .../service-authorizator/api/rest/oauth/v1/oauth/token` | token (`grant_type=password` ou `refresh_token`; parceiros: `client_credentials`) |
| AUTHORIZATOR | `POST .../service-authorizator/api/rest/oauth/v1/oauth/check_token` | valida um token (basic auth do client) |
| AUTHORIZATOR | `GET .../service-authorizator/api/test` | endpoint de teste |
| AUTHORIZATOR | `POST .../service-authorizator/api/internal/customers`, `.../internal/customers/{userId}/activate`, `DELETE .../internal/customers/{userId}` | credencial do cliente final (só Access-Code `SYS-INTERNAL`; usadas pelo USERS) |
| USERS | `GET .../service-users/api/accounts/terms` | termo de uso vigente `{version, content}` (anônimo no `APP-WEB`) |
| USERS | `POST .../service-users/api/accounts/sign-up` | cadastro `{name, email, password, document, phone, birthDate, postalCode, number, complement, acceptedTermsVersion}` → 201 `PENDING_VERIFICATION` |
| USERS | `POST .../accounts/verification` `{token}`, `POST .../accounts/verification/resend` `{email}` | valida o e-mail (→ `ACTIVE`) / reenvia (sempre 202) |
| USERS | `GET`, `PUT .../service-users/api/accounts/me` | dados do cliente logado (CPF mascarado) / altera nome, telefone e nascimento |
| RULES | `POST .../service-rules/api/check-rules` | `{serviceId, rulesCode}` → `{status, message}` |
| POSTAL-CODE | `POST .../service-postal-code/api/address` | `{rulesCode, postalCode, webhook}`; webhook vazio = 200 síncrono, preenchido = 202 e POST no webhook |
| USERS | `POST`, `GET .../service-users/api/users` (`?email=`) | cria / lista |
| USERS | `GET`, `PUT`, `DELETE .../service-users/api/users/{id}` | detalhe / atualiza / remove |
| USER-ADDRESSES | `POST`, `GET .../service-user-addresses/api/addresses` (`?userId=`) | cria `{userId, postalCode, number, complement}` / lista |
| USER-ADDRESSES | `GET`, `DELETE .../service-user-addresses/api/addresses/{id}` | detalhe / remove |
| MAILER | `POST`, `GET .../service-mailer/api/messages` (`?userId=`) | envia `{userId, subject, body}` / histórico |
| MAILER | `GET .../service-mailer/api/messages/{id}` | detalhe |
| PARTNER-INTEGRATION | `GET .../service-partner-integration/api/partners` | parceiros `{id, code, name}` (com credencial de parceiro: só ele) |
| PARTNER-INTEGRATION | `GET .../service-partner-integration/api/partners/me` | o parceiro identificado pela credencial (só com Access-Code de parceiro) |
| PARTNER-INTEGRATION | `GET .../partners/{partnerId}/showtimes`, `.../showtimes/{showtimeId}` | sessões / sessão com mapa de assentos |
| PARTNER-INTEGRATION | `POST .../partners/{partnerId}/reservations` | reserva `{showtimeId, seats}` no parceiro (header `Idempotency-Key` opcional; resposta com `expiresAt`) |
| PARTNER-INTEGRATION | `POST .../service-partner-integration/api/partners/events` | evento do parceiro (só com credencial de parceiro + `X-Timestamp` + `X-Signature: sha256=<hmac>` do corpo bruto): 202 aceito, 200 repetido |
| PARTNER-INTEGRATION | `POST .../partners/{partnerId}/reservations/{code}/confirm` ou `/release` | confirma (vende) / libera |
| ORDER | `POST`, `GET .../service-order/api/orders` (`?userId=`) | cria `{userId, partnerId, showtimeId, seats}` (header `Idempotency-Key` opcional; `RESERVED` com `expiresAt` e `ticketTypes`) / lista. Cliente logado (`APP-WEB`): `userId` opcional (diferente → 403 `5021`) e lista só os pedidos dele |
| ORDER | `PUT .../service-order/api/orders/{id}/tickets` | `{quantity, items: [{seat, ticketType}]}` → `items` e `total` (só `RESERVED`) |
| ORDER | `POST .../service-order/api/orders/{id}/confirm` | `CONFIRMED` (exige um tipo por assento e a reserva viva no parceiro) |
| ORDER | `GET .../service-order/api/orders/{id}`, `POST .../orders/{id}/cancel` | detalhe / cancela (`RESERVED` ou `CONFIRMED`) e libera os assentos |
| ORDER | `POST .../service-order/api/orders/{id}/pay` | paga um pedido `CONFIRMED` `{method: PIX\|CREDIT_CARD, cardToken}`: cartão aprovado → `PAID` com `paymentId`, `invoiceNumber`, `tickets` e `ticketsSent`; recusado → `CANCELED` (`PAYMENT_REFUSED`); PIX → `PAYMENT_PENDING` com `pix.qrCode` |
| ORDER | `POST .../service-order/api/internal/orders/{id}/payment-events`, `.../internal/partner-events` | callbacks do PAYMENT e do PARTNER-INTEGRATION (só Access-Code `SYS-INTERNAL`) |
| PAYMENT | `POST`, `GET .../service-payment/api/payments` (`?orderId=`) | cobra `{orderId, amount, method, cardToken, expiresAt}` (201 `APPROVED`, `REFUSED` ou, no PIX, `PENDING` com `pixQrCode`) / lista |
| PAYMENT | `POST .../service-payment/api/payments/{id}/simulate-pix` | demonstração: `{approve}` liquida o PIX na hora (senão a adquirente simulada liquida em ~5 s) |
| PAYMENT | `POST .../service-payment/api/internal/payments/{id}/refund` | estorno (só Access-Code `SYS-INTERNAL`; idempotente) |
| PAYMENT | `GET .../service-payment/api/payments/{id}` | detalhe (o token do cartão nunca é gravado nem devolvido) |
| INVOICE | `POST`, `GET .../service-invoice/api/invoices` (`?orderId=`) | emite `{orderId, partnerId, amount, description}` (uma por pedido) / lista |
| INVOICE | `GET .../service-invoice/api/invoices/{id}` | detalhe (`number` `SIM-ano-xxxxxxxx` e `verificationCode`) |

Erros:
- **Router**: `{"code": 5000x, "message": "..."}`. Use o `message` para identificar o erro: os códigos de
  status do serviço e de token se repetem (ex.: `50001` = "invalid access code" ou "status service (basic auth error)").
  `50008` = path inválido, `50009` = rota não permitida para o Access-Code (403), `50010` = cliente enviou
  `X-Partner-Code` (400), `50011` = rota `/internal/` com Access-Code não interno (403), `50012` = cliente enviou
  `X-Customer-Id` (400), `50013` = rota exige cliente logado (401), `50014` = token de outro client que não o do
  Access-Code (401).
- **Serviços**: `{"errorCode": <int>, "message": "..."}`. Faixas: POSTAL-CODE `10–180`, USERS `2000–2099`,
  USER-ADDRESSES `3000–3099`, MAILER `4000–4099`, ORDER `5000–5099`, PAYMENT `6000–6099`, INVOICE `7000–7099`,
  PARTNER-INTEGRATION `8000–8099`, PARTNER-SIMULATOR `9000–9099`, AUTHORIZATOR `10000–10099` (só nas rotas
  internas). Próximo serviço: `11000–11099`. Conta do cliente (spec 015): `2003` termo, `2004` CPF repetido, `2005`
  token de validação inválido, `2006` conta já validada, `2007` endereço recusado, `2008` falha num serviço do
  cadastro, `2009` sem cliente logado, `2010` operador tentou trocar o e-mail (login) de um cliente; `5021` pedido
  para outro usuário. POSTAL-CODE: CEP fora do formato (8 dígitos, `-` opcional) → 400 `409`. Na compra (spec
  003): `5013` reserva vencida (pedido cancelado), `5014` tipos incompletos, `5015` tipo/assento inválido, `5016`
  quantidade divergente, `5017` callback inválido, `5018` reserva perdida após o pagamento (estornado), `5019` pedido
  fora de `RESERVED`, `5020` alteração simultânea; `8010`/`8011` assinatura/timestamp do evento do parceiro.

### Swagger (via router)

- SERVICE-POSTAL-CODE: http://localhost:33001/huntercodexs/cinegate/service-postal-code/swagger-ui/index.html
- SERVICE-USERS: http://localhost:33001/huntercodexs/cinegate/service-users/swagger-ui/index.html
- SERVICE-USER-ADDRESSES: http://localhost:33001/huntercodexs/cinegate/service-user-addresses/swagger-ui/index.html
- SERVICE-MAILER: http://localhost:33001/huntercodexs/cinegate/service-mailer/swagger-ui/index.html
- SERVICE-PARTNER-INTEGRATION: http://localhost:33001/huntercodexs/cinegate/service-partner-integration/swagger-ui/index.html
- SERVICE-ORDER: http://localhost:33001/huntercodexs/cinegate/service-order/swagger-ui/index.html
- SERVICE-PAYMENT: http://localhost:33001/huntercodexs/cinegate/service-payment/swagger-ui/index.html
- SERVICE-INVOICE: http://localhost:33001/huntercodexs/cinegate/service-invoice/swagger-ui/index.html
- SERVICE-PARTNER-SIMULATOR (acesso direto, fora do router): http://localhost:33010/partner-simulator/swagger-ui/index.html


# Collections (Bruno e Postman)

- **Bruno**: abra a pasta `resources/support/bruno/cinegate` no Bruno e selecione o ambiente `local`.
- **Postman**: importe `resources/support/postman/cinegate.postman_collection.json` (variáveis ficam na própria collection).

Execute a collection inteira, em ordem (`01 OAuth2` → `16 Customer Account`; no Postman, "Run collection"). O `Get Token`
salva o `accessToken`, e as requisições de criação e listagem salvam os ids usados pelas próximas. As pastas `13` e
`14` esperam eventos assíncronos (pre-request de 3 a 9 s) e a `14` fala direto com o simulador do parceiro
(`partnerSimulatorUrl`, `partnerApiKey`).

| Pasta | Fluxo |
|---|---|
| `01`–`06` | OAuth2, CEP, regras, usuário, endereço e e-mail |
| `07 Partner Integration` | parceiros, sessões e mapa de assentos |
| `08 Orders` | pedido `RESERVED` com `Idempotency-Key` (a repetição devolve o mesmo pedido), consulta, cancelamento (libera os assentos) e pagamento de pedido cancelado (409) |
| `09 Purchase` | compra completa: escolhe assentos livres, cria o pedido, erros `5014`/`5016`/`5010`, tipos de ingresso (INTEIRA + MEIA_ESTUDANTE), confirmação, pagamento com cartão (`tok_visa`), pedido `PAID`, pagamento, nota e ingressos (o e-mail chega no Mailpit) |
| `10 Refused Payment` | cartão sem token (400) e cartão recusado (`tok_declined`): pedido `CANCELED` e assentos liberados |
| `11 Partner Access` | token `client_credentials` do parceiro, `/partners/me`, as próprias sessões, outro parceiro (403) e rota fora da integração (403) |
| `13 PIX` | PIX liquidado pela adquirente simulada (`PAYMENT_PENDING` → `PAID`, cancelamento negado) e PIX recusado (`simulate-pix`) → `CANCELED` |
| `14 Partner Events` | parceiro libera a reserva na bilheteria (`PARTNER_RELEASED`), cancela uma sessão com pedido pago (`REFUNDED`), venda na bilheteria (`SEATS_CHANGED`), evento sem assinatura (401 `8010`) e rota interna com `XYZ-123` (403 `50011`). Cancelar a sessão é definitivo: para repetir, recrie os dados (`down -v`) |
| `15 Cleanup` | remove o endereço e o usuário |
| `16 Customer Account` | app do cliente (`APP-WEB`): token anônimo, termo, `50013`/`50012`/`50014`, cadastro, e-mail repetido (`2002`), login antes da validação, token lido do Mailpit (`mailpitUrl`), validação, login e refresh, `/accounts/me`, compra no nome do cliente (`5021` para outro usuário), lista só com o pedido dele, pedido alheio (404) e remoção pelo operador (o login deixa de funcionar). Usa o token de operador da pasta `01` |

Além do status HTTP, os testes conferem campos do corpo (ex.: `status = PAID`, `errorCode = 5010`). Os assentos
vendidos ficam `SOLD` no simulador, por isso a compra escolhe os últimos assentos livres da sessão. A collection
**Bruno é a fonte da verdade**: edite/crie os `.bru` e rode `python3 resources/support/scripts/generate-collections.py`
para regenerar a Postman (o script falha se encontrar um script Bruno que não sabe traduzir).


# Testes e CI

```bash
./mvnw clean package          # build + testes de todos os serviços (sem banco, sem rede)
```

Não há smoke tests externos: os testes ficam **dentro de cada serviço**, com JUnit 4 + Mockito. São testes unitários
de domínio/services/clients e testes de fluxo do contrato HTTP (MockMvc com clients e gateways mockados; ampliação
prevista na spec 002 do roadmap). A verificação manual ponta a ponta usa a collection Bruno com a plataforma no ar.

O CI (`.github/workflows/ci.yml`) roda `./mvnw -B clean package` em todo push na `main` e em pull requests.


# Como adicionar um novo microsserviço

1. Copie a estrutura de `service-users` (padrão mais recente): `pom.xml`, `application.properties`
   (`server.port=0`, `spring.application.name`, `api.prefix`, banco próprio), `config/cinegate` (status) e
   `config/error`.
2. Crie o banco em `resources/support/docker/mysql/init/00-cinegate.sh` e o `database.sql` do serviço.
3. Registre as rotas no `service-router` (`zuul.routes.<servico>.*` e `<servico>-swagger`).
4. Adicione o serviço em `pom.xml` (módulos), `resources/support/scripts/env.sh` (`APP_SERVICES`) e na collection Bruno
   (depois regenere a Postman). Escreva testes unitários e de fluxo (MockMvc) no próprio serviço.

Sistemas externos simulados (como o `SERVICE-PARTNER-SIMULATOR`) não se registram no Eureka nem passam pelo ROUTER:
usam porta fixa e entram em `EXTERNAL_SERVICES` no `env.sh`. Um novo parceiro real é um novo `PartnerConnector` no
SERVICE-PARTNER-INTEGRATION, sem mudança nos serviços de vendas.

O checklist completo está em `.claude/skills/new-service/SKILL.md`.


# Documentação de trabalho

- [`resources/planning/planning-0001.md`](resources/planning/planning-0001.md): objetivo, requisitos funcionais e
  itens de implementação do produto.
- [`resources/specs/`](resources/specs/README.md): índice das specs, template e regras (spec-driven).
- [`resources/specs/000-baseline-arquitetura.md`](resources/specs/000-baseline-arquitetura.md): arquitetura implementada.
- [`resources/specs/ROADMAP.md`](resources/specs/ROADMAP.md): planning → situação → próximas specs.
- [`resources/specs/ESTADO-ATUAL.md`](resources/specs/ESTADO-ATUAL.md): o que existe, como verificar e limitações
  conhecidas.
- [`resources/specs/BACKLOG.md`](resources/specs/BACKLOG.md): melhorias fora de escopo e requisitos de longo prazo.
- [`AGENTS.md`](AGENTS.md) / [`CLAUDE.md`](CLAUDE.md): convenções do repositório para colaboradores e agentes de IA.


# Detalhes da arquitetura

As seções a seguir são a documentação original do projeto (diagramas e fluxos do núcleo ROUTER / AUTHORIZATOR /
RULES / POSTAL-CODE, antigo SERVICE-DEMO), revisadas onde o comportamento mudou.

# Overview

> Sobre

O objetivo desse projeto é mostrar como funciona um ambiente com uma arquitetura orientada a microsserviços, onde é 
possível notar que essa filosofia de trabalho torna o ambiente mais organizado, fácil de entender e por fim, fácil de 
manter. 

A arquitetura orientada a microsserviços é uma exigência de mercado que precisa desenvolver rapidamente soluções com 
garantias, segurança, organização, escalabilidade, flexibilidade entre outros.

Por isso é importante antes de tudo entender bem o conceito para depois aplica-los, na prática, garantindo uma satisfatória 
integração entre desenvolvimento e manutenção.

Durante as explicações abaixo serão usadas os seguintes termos:

- check-service-status
  - esse procedimento é interno ao SERVICE-ROUTER e tem a função de verificar se um serviço está OK
- request-token
  - procedimento inicial para que um operador possa gerar um token OAuth2 e ter uma autorização para consumir serviços
- request-service
  - procedimento utilizado quando o operador quer consumir um serviço qualquer (exemplo: SERVICE-POSTAL-CODE)
- check-token
  - procedimento interno e automático que o serviço SERVICE-ROUTER executa para validar uma operação via OAuth2
- access-token
  - token aleatório gerado pelo SERVICE-AUTHORIZATOR que deve ser utilizado para validação nas transações

> Detalhes

Foram desenvolvidos alguns modelos gráficos, diagramas e fluxogramas, para ilustrar de muitas maneiras como o ambiente 
cinegate funciona. O diagrama de sequência é o mais específico para verificar o funcionamento técnico e direto dos 
fluxos presentes nessa arquitetura, um exemplo seria o fluxo get-token para autorização e autenticação.

Os modelos gráficos são os seguintes: 

- Complete Flow
- Details
- Compact
- Request Token
- Request Service
- Check Token
- Data Relation
- Sequence
- Sequence (Nginx)
- Sequence Service Status (Router Details)

Todos esses diagramas serão detalhados e explicados logo mais abaixo.


# Como funciona

O diagrama esquemático "Complete Flow" mostra como são feitas as requisições de request-token, check-token e
request-service, sendo abordado todo o fluxo e tempo de vida da requisição, repare que existe um fluxo interno ao 
SERVICE-ROUTER que verifica se um serviço está OK (check-service-status).

A requisição é feita por um REQUESTER qualquer, exemplo usando o POSTMAN, chegando até o SERVICE-ROUTER que é o gateway
do ambiente e o qual possui o conhecimento de todos os micro serviços contidos no ambiente. Todos os serviços são
acessados por meio desse SERVICE-ROUTER (API-GATEWAY) que ao capturar um request por uma rota qualquer, acessa o recurso
alvo através de informações obtidas do serviço de SERVICE-DISCOVERY (EUREKA) onde todos os serviços do ambiente 
estão devidamente autenticados e registrados.

O micro serviço SERVICE-ROUTER verifica a requisição, caso seja uma requisição request-token, apenas encaminha
a mesma para o serviço SERVICE-AUTHORIZATOR. Caso seja uma requisição de request-service, realiza automaticamente uma
chamada para si mesmo do tipo check-token para garantir a segurança da transação, ou seja, antes de executar um
request-service é preciso executar um request-token. 

>> Um ponto importante nesse fluxo é o procedimento automático que o SERVICE-ROUTER faz definido como 
> check-service-status para validar se o serviço está disponível. Atualmente ele é sempre executado (não há 
> propriedade para desativá-lo).

> Complete Flow

![img.png](resources/midias/Complete-Flow.png)

Nos casos das requisições to tipo request-service e check-token, é obrigatório que o REQUESTER informe o código de 
acesso ao SERVICE-ROUTER referente ao CLIENT/MICROSERVICE que deseja consumir, ex SERVICE-POSTAL-CODE (Address) identificado pelo 
código de acesso "XYZ-123", para que o SERVICE-ROUTER possa obter a autorização básica do CLIENT/MICROSERVICE, sendo que 
a requisição do tipo check-token é automaticamente feita pelo SERVICE-ROUTER. 

A requisição request-token tem que estar alinhada com a requisição check-token, ou seja, os dados para autorização de 
uso do CLIENT/MICROSERVICE precisam estar corretos, conforme mostrado na imagem abaixo:

> Data Relation

![img.png](resources/midias/Data-Relation.png)

Veja que o REQUESTER (Operator) esta usando os dados para autorização de um CLIENT/MICROSERVICE nomeado cinegate_client_1 
seguido por sua secret-key 11111111-2222-3333-4444-555555555555, os quais formam a STRING final para autorização 
no SERVICE-AUTHORIZATOR, sendo essa STRING usada como BASIC-AUTH conforme mostrado abaixo:

<pre>
Data-Client[username]: cinegate_client_1
Data-Client[password]: 11111111-2222-3333-4444-555555555555
Basic-Auth[base64]: Y2luZWdhdGVfY2xpZW50XzE6MTExMTExMTEtMjIyMi0zMzMzLTQ0NDQtNTU1NTU1NTU1NTU1
</pre>

<pre>
Request-Header[Authorization]: Basic Y2luZWdhdGVfY2xpZW50XzE6MTExMTExMTEtMjIyMi0zMzMzLTQ0NDQtNTU1NTU1NTU1NTU1
Request-Body[grant_type]: password
Request-Body[username]: OAUTH2DEMO_USER
Request-Body[password]: 1234567890 
</pre>

Isso faz com que seja gerado um token no SERVICE-AUTHORIZATOR para o REQUESTER consumir o CLIENT/MICROSERVICE identificado 
na Request-Header[Authorization] acima.

Nas próximas requisições será necessário enviar o token gerado para esse CLIENT/MICROSERVICE com o código de acesso do 
SERVICE-ROUTER, que nesse caso é XYZ-123 referente do CLIENT/MICROSERVICE no ambiente, conforme a seguir:

<pre>
Access-Code: XYZ-123
</pre>

<pre>
Basic-Auth[base64]: Y2luZWdhdGVfY2xpZW50XzE6MTExMTExMTEtMjIyMi0zMzMzLTQ0NDQtNTU1NTU1NTU1NTU1
</pre>

<pre>
Request-Header[Authorization]: Basic Y2luZWdhdGVfY2xpZW50XzE6MTExMTExMTEtMjIyMi0zMzMzLTQ0NDQtNTU1NTU1NTU1NTU1
Request-Body[access-token]: bcb88919-562f-4564-9976-afc8672b613b
</pre>

Todo o processo de autorização e autenticação é feito através do SERVICE-ROUTER integrado ao SERVICE-AUTHORIZATOR, veja 
que no final desse processo temos a requisição to tipo request-service que chama um serviço SERVICE-POSTAL-CODE passando os 
seguintes parametros:

<pre>
Request-Header[Access-Code]: XYZ-123
Request-Header[Authorization]: Bearer bcb88919-562f-4564-9976-afc8672b613b
Request-Body[JSON]: {"rulesCode": "XYZ12345","postalCode": "12090002","webhook": ""}
</pre>

Conforme mencionado acima, o Access-Code é usado para obter a autorização BASIC-AUTH do CLIENT/MICROSERVICE que junto ao 
access-token contido em "Request-Header[Authorization]: Bearer bcb88919-562f-4564-9976-afc8672b613b" torna possível 
validar a transação referente a requisição atual. 

Ainda nesse fluxo, logo após o processo de autorização e autenticação, existe um serviço chamado SERVICE-RULES que 
está encarregado de validar regras de uso do ambiente e dos serviços disponíveis no mesmo, diminuindo o risco de uso 
inapropriado. Esse serviço faz a gerência do ambiente considerando as configurações e permissões de cada 
serviço no ambiente, ou seja, ele é quem diz se uma aplicação, exemplo SERVICE-POSTAL-CODE, pode prosseguir e ser executada na 
plataforma, e se está corretamente configurada. Toda a configuração desse serviço é feita no banco de dados e acessada 
através do JPA para então ser processada dentro do SERVICE-RULES conforme as regras devidamente aplicadas.


# Mais detalhes

A seguir um detalhamento mais profundo do ambiente, tendo uma visão mais ampla de como estão organizados os 
serviços e operações, quais são as entidades (models) de cada serviço e uma representação simbólica do banco de dados. 
É possível ver que cada serviço está separado por sua função específica e possui uma base de dados propria, assim como 
recursos externos ou adjacentes referentes a uma única unidade de trabalho. 

> Details

![img.png](resources/midias/Details.png)

Sem muitos detalhes o fluxograma abaixo mostra de maneira bem compacta e direta o fluxo completo de operações feitas no 
ambiente orientado a micro-serviços ARCH-DEMO, ARCH-PRO ou ainda CODEXS-ARCH.

> Compact

![img.png](resources/midias/Compact.png)

> Router Details

O diagrama de sequência abaixo ilustra como o serviço roteador de requisições REST atua de modo a verificar se os serviços 
estão realmente disponíveis antes mesmo de encaminhar a requisição para seu destino. A etapa Check Service Status é 
automaticamente executada no SERVICE-ROUTER quando uma requisição chega até ele, sendo de facil entendimento ou 
compreensão seu funcionamento mediante, análise do código-fonte.

![img.png](resources/midias/Sequence-Diragram-Router-Details.png)

Essa verificação "service status" precisa ser adicionada em todos os micro serviços que fazem parte do ambiente de 
trabalho da plataforma, nesse caso ARCH-DEMO ou ARCH-PRO ou ainda CODEXS-ARCH. Esse procedimento é feito incluindo 
em cada micro serviço um controller para receber e responder a requisições REST devidamente autorizadas por meio da 
autenticação básica "BASIC AUTH".

Para configurar um novo serviço no ambiente siga as instruções abaixo:

- Crie um novo "package", exemplo "cinegate", dentro de um "package" já existente, exemplo "config", conforme ilustrado abaixo:

![img.png](resources/midias/Service-Status.png)

- Crie os arquivos AliveController.java e AliveService.java dentro do "package" criado anteriormente, veja os exemplos 
abaixo para criar esses arquivos:

> NOTA: Não altere a lógica dos arquivos, apenas configure as rotas e os dados a serem utilizados

AliveController.java
<pre>
 1 package com.huntercodexs.cinegate.postalcode.config.cinegate;
 2 
 3 import lombok.extern.slf4j.Slf4j;
 4 import org.springframework.beans.factory.annotation.Autowired;
 5 import org.springframework.web.bind.annotation.*;
 6 
 7 import javax.servlet.http.HttpServletRequest;
 8 
 9 @Slf4j
10 @RestController
11 @CrossOrigin(origins = "*")
12 @RequestMapping("${api.prefix}")
13 public class AliveController {
14
15     @Autowired
16     AliveService aliveService;
17 
18     @GetMapping(path = "/address/cinegate-status")
19     @ResponseBody
20     public String alive(HttpServletRequest request) {
21         return aliveService.alive(request);
22     }
23 
24 }
</pre>

Na linha 18 do código acima use a seguinte configuração para um correto funcionamento: 
/${service-endpoint}/cinegate-status, pois esse endpoint será chamado pelo SERVICE-ROUTER durante uma requisição REST, 
por exemplo, a requisição abaixo

<pre>
http://localhost:33001/huntercodexs/cinegate/service-postal-code/api/address
</pre>

espera que exista um endpoint /address/cinegate-status no serviço alvo SERVICE-POSTAL-CODE (Address) conforme a seguir

<pre>
http://localhost:33001/huntercodexs/cinegate/service-postal-code/api/address/cinegate-status
</pre>

AliveService.java
<pre>
 1 package com.huntercodexs.cinegate.postalcode.config.cinegate;
 2 
 3 import lombok.extern.slf4j.Slf4j;
 4 import org.springframework.beans.factory.annotation.Value;
 5 import org.springframework.stereotype.Service;
 6 
 7 import javax.servlet.http.HttpServletRequest;
 8 import java.nio.charset.StandardCharsets;
 9 import java.util.Base64;
10 
11 @Slf4j
12 @Service
13 public class AliveService {
14 
15     @Value("${eureka.security.login}")
16     String basicAuthService;
17 
18     public String alive(HttpServletRequest request) {
19         String authorization = request.getHeader("Authorization");
20         if (authorization == null) {
21             return null;
22         }
23         try {
24             String basicAuthRequest = new String(
25                     Base64.getDecoder().decode(authorization.replaceFirst("Basic ", "").trim()),
26                     StandardCharsets.UTF_8);
27             if (basicAuthRequest.equals(basicAuthService)) {
28                 return "alive";
29             }
30         } catch (IllegalArgumentException e) {
31             log.warn("Invalid basic auth on service status request");
32         }
33         return null;
34     }
35 
36 }
</pre>

> NOTA: os serviços da plataforma de usuários (USERS, USER-ADDRESSES, MAILER) usam um único mapeamento genérico
> `@GetMapping(path = "/**/cinegate-status")`, que atende todos os endpoints do serviço (inclusive paths com id,
> como `/users/{id}`); por isso os ids nos controllers são restritos a dígitos (`{id:[0-9]+}`).

No código acima é preciso ficar atento apenas na linha 15, onde é configurado o valor para realizar autenticação do tipo 
"BASIC AUTH", por exemplo:

<pre>
eureka.security.login=cinegate:1234567890-1111-2222-3411111-000001
</pre>

> NOTA: Esse valor é o mesmo utilizado para registrar a aplicação ou micro serviço no SERVICE-DISCOVERY (Eureka), por 
> isso não altere ele de modo algum, ele deve ser configurado no arquivo application.properties

Dessa forma sempre que o SERVICE-ROUTER receber uma requisição para rotear, ele primeiro ira verificar se o serviço 
esta disponível através de uma chamada REST, enviando na HEADER da requisição o valor de "eureka.security.login" para 
realizar a autenticação básica: Basic YXJjaC1kZW1vOjEyMzQ1Njc4OTAtMTExMS0yMjIyLTM0MTExMTEtMDAwMDAx.

# Diagrama de Sequencia

O diagrama de sequência abaixo mostra um fluxo completo de requisição feita pelo REQUESTER com a intenção em consumir o
serviço chamado POSTAL-CODE (SERVICE-POSTAL-CODE). Nota se que todo o fluxo começa após a requisição request-token ser iniciada, 
a qual é encaminhada pelo ROUTER (SERVICE-ROUTER) ao serviço AUTHORIZATOR (SERVICE-AUTHORIZATOR) para geração do token.

São duas requisições: request-token e request-service feitas pelo REQUESTER, porém o REQUESTER (operador) tem que estar 
previamente cadastrado no serviço AUTHORIZATOR (SERVICE-AUTHORIZATOR). O ROUTER (SERVICE-ROUTER) gerencia todas as 
chamadas, nesse caso ainda sem o uso de um WEBSERVER com REVERSE-PROXY, e assim que finalizadas todas as operações 
uma resposta é enviada ao REQUESTER para ser visualizada.

> Sequence

![img.png](resources/midias/Sequence.png)


# Processo de Autorização

A seguir é ilustrado um fluxo completa para uma requisição do tipo request-token, onde é possível observar o que ja foi 
dito anteriormente sobre os dados que devem ser enviados para autorizar, autenticar e gerar um token para um REQUESTER 
qualquer. Veja que temos os dados do CLIENT/MICROSERVICE informados na HEADER da requisição com o formato BASIC-AUTH, 
assim como as credenciais do operador que nesse caso é um usuário chamado OAUTH2DEMO_USER, repare também que é informado 
o tipo GRANT-TYPE que o serviço AUTHORIZATOR (SERVICE-AUTHORIZATOR) espera, nesse caso "password".

O serviço ROUTER (SERVICE-ROUTER) recebe a requisição e encaminha para o serviço AUTHORIZATOR (SERVICE-AUTHORIZATOR) que 
ao concluir as operações de autenticação, gera um access-token e response ao ROUTER (SERVICE-ROUTER) para ser retornado 
ao REQUESTER. A partir desse ponto o REQUESTER deve salvar o access-token e informa-lo em nas futuras requisições.

***Nesse caso não existe a header de controle de acesso identificada como: Access-Token***

> Request Token Flow

![img.png](resources/midias/Request-Token.png)

O fluxo a seguir chamado request-service depende inevitavelmente do fluxo anterior request-token, pois é preciso gerar o 
access-token e usa-lo nessa etapa. Veja que no fluxo existe um bloco ilustrando uma requisição desse tipo simulando uma 
operação real, onde podemo notar a existência do token na HEADER da requisição. Ainda nesse ponto temos outra HEADER 
chamada Access-Code a qual é utilizada para obter a STRING BASIC-AUTH de autorização do CLIENT/MICROSERVICE, esse processo 
é feito internamente pelo ROUTER (SERVICE-ROUTER), pois é preciso saber quem foi autorizado a executar uma operação.

Continuando nesse processo de request-service temos a requisição interna e automática chamada check-token ativada 
pelo ROUTER (SERVICE-ROUTER) sempre que ele recebe uma requisição do tipo request-service. Essa etapa da operação ocorre 
no backend do ambiente, e quando tudo ocorre bem, o serviço ROUTER (SERVICE-ROUTER) encaminha a requisição request-service 
para seu destino original.

Logo após a "prova de fogo" ou o "desafio" de autorização e autenticação, a requisição chega até o serviço POSTAL-CODE 
(SERVICE-POSTAL-CODE) o qual faz uma chamada ao RULES (SERVICE-RULES), que valida se o código Rules-Code e o Service-Id estão 
corretos, e é claro demais regras para consumir esse serviço, as quais são especificas e inerentes ao ambiente onde os 
serviços estão rodando.

> NOTA: O SERVICE-RULES é um micro serviço com a responsabilidade garantir que os micro serviços estejam corretamente 
> configurados e permitidos dentro de um ambiente restrito de processamento.

> Request Service Flow

![img.png](resources/midias/Request-Service.png)

A etapa de verificação de token previamente gerado anteriormente esta contida na requisição request-service e ja 
foi abordada anteriormente nesse conteudo. Sendo assim não necessita de muitas explanações sobre os escopos ja citados, 
entretanto na imagem abaixo podemos notar uma novidade no bloco do serviço AUTHORIZATOR (SERVICE-AUTHORIZATOR), vemos que 
o token gerado nas etapas anteriores está sendo mantido em memória na máquina que esta executando o SERVICE-AUTHORIZATOR, 
e é assim que o OAuth2 faz a verificação do token enviado na requisição check-token.

> ATUALIZAÇÃO: os tokens agora são persistidos no banco `cinegate_authorizator` (JdbcTokenStore, tabelas 
> `oauth_access_token` e `oauth_refresh_token`). Eles sobrevivem a reinícios e são válidos em qualquer instância do 
> SERVICE-AUTHORIZATOR registrada no Eureka. O diagrama abaixo mostra a versão original (em memória). É claro, esse é um procedimento 
interno ao OAuth2 e não cabe aqui explanar sobre as operações feitas nesse escopo do processo.

> Check Token Flow

![img.png](resources/midias/Check-Token.png)


# Ambiente Seguro

No ambiente abaixo é exibido um ambiente mais restrito a acessos externos, anteriormente tínhamos uma estrutura aberta 
de micro serviços rodando independentemente, porém com uma exposição de seus integrantes a agentes externos, tornando 
inseguro a plataforma.

Com a proposta de infra-estrutura mostrada na figura a seguir, foi inserido um WEBSERVER para orquestrar as requisições 
externas de tal modo que toda a plataforma de serviços desde o ROUTER (SERVICE-ROUTER) até um serviço qualquer, por exemplo, 
o POSTAL-CODE (SERVICE-POSTAL-CODE) estão protegidos de acessos indevidos, pois o IP e a porta onde estão rodando são privados.

A requisição é feita pelo REQUESTER (operador) a qual chega até seu objetivo final passando pelas mesmas etapas abordadas 
nesse documento, porém com a implementação do NGINX que trabalha de forma reversa com as requisições encaminhando e 
traduzindo as requisições para dentro do ambiente seguro.

Note que existe uma rede interna limitada pela subnet 10.0.0.0/16 onde os seus integrantes podem se comunicar, mas não 
podem ser acessados de fora dessa rede senão for pelo NGINX. Note ainda que é possível personalizar a url de entrada 
no NGINX para com o ROUTER (SERVICE-ROUTER), por exemplo:

- NGINX
<pre>
Request Token
http://localhost:33001/nginx/huntercodexs/cinegate/service-authorizator/api/rest/oauth/v1/oauth/token
</pre>

- ROUTER
<pre>
Reverse Proxy
http://10.0.0.2:33400/huntercodexs/cinegate/service-authorizator/api/rest/oauth/v1/oauth/token
</pre>

Isso permite ocultar tanto o endpoint real dos micro serviços como também a porta onde ele esta sendo executando.

> NOTA: Para oferecer ainda mais segurança, pode-se utilizar um domínio próprio com um protocolo seguro de comunicação, 
> por exemplo: http://api.domain.com/nginx/huntercodexs/cinegate/service-authorizator/api/rest/oauth/v1/oauth/token

> Using Nginx Webserver

![img.png](resources/midias/Secure-Environment.png)


# Como usar

Para clonar, rodar e testar a plataforma, veja as seções **Requisitos**, **Como rodar localmente** e **Como consumir 
as APIs** no início deste documento.

<pre>
git clone https://github.com/jereelton-devel/cinegate.git
</pre>

***Ainda será necessário configurar o projeto para rodar no ambiente seguro com o uso de containers docker***

Na imagem abaixo está ilustrado os micro-serviços registrados no SERVICE-DISCOVERY (EUREKA) os quais estão disponíveis 
para serem acessador através do SERVICE-ROUTER.

![img.png](resources/midias/service-discovery-sample.png)

Outro ponto importante é a base de dados dedicadas para cada serviço, não possuindo ligações entre as mesmas, o que poderia 
causar confusão ja que estamos falando de micro serviços.

Na figura abaixo temos uma imagem desse cenário:

![img.png](resources/midias/cinegate-databases.png)

> SERVICE-DISCOVERY 

Esse serviço é o responsável pelas informações outros serviços com relação ao estado, endereço (IP), porta e demais 
recursos, dados esses que serão informados ao SERVICE-ROUTER quando necessário.

> SERVICE-ROUTER

Serviço responsável por rotear todas as requisições feitas para o ambiente ARCH-DEMO, esse serviço verifica com o serviço 
SERVICE-DISCOVERY onde esta o serviço alvo para encaminhar a requisição, seja para requisitar um token, seja para validar 
um token, seja para verificar se um serviço está disponível ou para consumir algum recurso na plataforma.

> SERVICE-AUTHORIZATOR

Serviço responsável pela geração e validação de tokens OAuth2.

> SERVICE-RULES

Nesse serviço estão as regras de negócio do ambiente, todo micro serviço deve estar alinhado com as regras impostas por 
esse integrante.

> SERVICE-POSTAL-CODE

Serviço de exemplo para consultar endereços via Correios com um CEP qualquer, antes chamado SERVICE-POSTAL-CODE (renomeado em uma spec anterior, cujo histórico não foi versionado).


# OpenAPI (Swagger)

A documentação de uma API é um ponto muito importante em um projeto, oferecendo qualidade, manutenção, entendimento e 
suporte aos desenvolvedores tanto da propria API quanto daqueles desenvolvedores que vão consumir a API. Por isso o uso 
desse conceito será aplicado aqui nesse projeto fazendo o uso do Swagger que é um framework para documentar APIs, 
também conhecido como OpenAPI.

O fluxo de operação no ambiente para uso do OpenAPI (Swagger) pode ser observado no diagrama de sequência abaixo:

![img.png](resources/midias/OpenAPI-Details.png)

Para documentar uma API que esta dentro de um micro serviço no ambiente ARCH-DEMO siga as instruções abaixo:

- Adicione a dependência no serviço que precisa ser documentado (exemplo: SERVICE-POSTAL-CODE):

<pre>
      &lt;dependency&gt;
          &lt;groupId>org.springdoc&lt;/groupId&gt;
          &lt;artifactId>springdoc-openapi-ui&lt;/artifactId&gt;
          &lt;version>1.6.4&lt;/version&gt;
      &lt;/dependency&gt;
</pre>

- Faça a documentação da API, para exemplificar veja os exemplos abaixo:
  
> Controller ou RestController

<pre>
 1	package com.huntercodexs.cinegate.postalcode.controller;
 2	
 3	import com.huntercodexs.cinegate.postalcode.config.codexsresponser.dto.CodexsResponserDto;
 4	import com.huntercodexs.cinegate.postalcode.dto.AddressRequestDto;
 5	import com.huntercodexs.cinegate.postalcode.dto.AddressResponseDto;
 6	import com.huntercodexs.cinegate.postalcode.service.AddressService;
 7	import io.swagger.v3.oas.annotations.Operation;
 8	import io.swagger.v3.oas.annotations.media.Content;
 9	import io.swagger.v3.oas.annotations.media.Schema;
10	import io.swagger.v3.oas.annotations.responses.ApiResponse;
11	import io.swagger.v3.oas.annotations.responses.ApiResponses;
12	import io.swagger.v3.oas.annotations.tags.Tag;
13	import lombok.extern.slf4j.Slf4j;
14	import org.springframework.beans.factory.annotation.Autowired;
15	import org.springframework.http.MediaType;
16	import org.springframework.http.ResponseEntity;
17	import org.springframework.web.bind.annotation.*;
18	
19	import javax.validation.Valid;
20	
21	@Slf4j
22	@RestController
23	@CrossOrigin(origins = "*")
24	@RequestMapping("${api.prefix}")
25	@Tag(name = "Address Service")
26	public class AddressController {
27	
28	    @Autowired
29	    AddressService addressService;
30	
31	    @Operation(
32	            summary = "Find Address",
33	            description = "Microservice to get an address from anyone postal code"
34	    )
35	    @ApiResponses(value = {
36	            @ApiResponse(responseCode = "200", description = "Address found successfull", content = {
37	                    @Content(mediaType = "application/json", schema = @Schema(implementation = AddressResponseDto.class))
38	            }),
39	            @ApiResponse(responseCode = "400", description = "Invalid request", content = {
40	                    @Content(mediaType = "application/json", schema = @Schema(implementation = CodexsResponserDto.class))
41	            }),
42	            @ApiResponse(responseCode = "401", description = "Access denied", content = {
43	                    @Content(mediaType = "application/json", schema = @Schema(implementation = CodexsResponserDto.class))
44	            }),
45	            @ApiResponse(responseCode = "404", description = "Address not found", content = {
46	                    @Content(mediaType = "application/json", schema = @Schema(implementation = CodexsResponserDto.class))
47	            }),
48	            @ApiResponse(responseCode = "406", description = "Not accceptable", content = {
49	                    @Content(mediaType = "application/json", schema = @Schema(implementation = CodexsResponserDto.class))
50	            }),
51	            @ApiResponse(responseCode = "500", description = "Internal error", content = {
52	                    @Content(mediaType = "application/json", schema = @Schema(implementation = CodexsResponserDto.class))
53	            })
54	    })
55	    @PostMapping(path = "/address", produces = MediaType.APPLICATION_JSON_VALUE)
56	    @ResponseBody
57	    public ResponseEntity&lt;AddressResponseDto&gt; getAddress(
58	            @Valid @RequestBody(required = true) AddressRequestDto addressRequestDto
59	    ) {
60	        return addressService.getAddress(addressRequestDto);
61	    }
62	
63	}
</pre>

> Error Response DTO

<pre>
 1	package com.huntercodexs.cinegate.postalcode.config.codexsresponser.dto;
 2	
 3	import io.swagger.v3.oas.annotations.media.Schema;
 4	import lombok.AllArgsConstructor;
 5	import lombok.Getter;
 6	import lombok.NoArgsConstructor;
 7	import lombok.Setter;
 8	
 9	@Setter
10	@Getter
11	@NoArgsConstructor
12	@AllArgsConstructor
13	@Schema(description = "This object refers to Codexs Responser Handler", name = "Codexs Responser")
14	public class CodexsResponserDto {
15	
16	    @Schema(
17	            description = "Runtime code error or excetion defined in the application.",
18	            example = "9000",
19	            required = true)
20	    public int errorCode;
21	
22	    @Schema(
23	            description = "Message refer to errorCode defined in the application.",
24	            example = "Address not found",
25	            required = true)
26	    public String message;
27	}
</pre>

> Request DTO

<pre>
 1	package com.huntercodexs.cinegate.postalcode.dto;
 2	
 3	import io.swagger.v3.oas.annotations.media.Schema;
 4	import lombok.*;
 5	
 6	import javax.validation.constraints.NotBlank;
 7	import javax.validation.constraints.NotEmpty;
 8	import javax.validation.constraints.NotNull;
 9	
10	@Getter
11	@Setter
12	@ToString
13	@NoArgsConstructor
14	@AllArgsConstructor(access = AccessLevel.PRIVATE)
15	@Schema(description = "This object refers to Address Request", name = "Address Request")
16	public class AddressRequestDto {
17	
18	    @Schema(
19	            description = "Rules code to access rules server according with the rules defined.",
20	            example = "XYZ-123",
21	            required = true)
22	    @NotNull @NotEmpty @NotBlank
23	    String rulesCode;
24	
25	    @Schema(
26	            description = "Postal code number (only numbers).",
27	            example = "12090002",
28	            required = true)
29	    @NotNull @NotEmpty @NotBlank
30	    String postalCode;
31	
32	    @Schema(
33	            description = "Webhook callback.",
34	            example = "http://api.sample.com/receptor",
35	            required = false)
36	    String webhook;
37	}
</pre>

> Response DTO

<pre>
 1	package com.huntercodexs.cinegate.postalcode.dto;
 2	
 3	import io.swagger.v3.oas.annotations.media.Schema;
 4	import lombok.*;
 5	
 6	@Getter
 7	@Setter
 8	@ToString
 9	@NoArgsConstructor
10	@AllArgsConstructor(access = AccessLevel.PRIVATE)
11	@Schema(description = "This object refers to Address Response", name = "Address Response")
12	public class AddressResponseDto {
13	
14	    @Schema(
15	            description = "Postal number refer to query.",
16	            example = "12090002",
17	            required = true)
18	    public String cep;
19	
20	    @Schema(
21	            description = "Name of the place found",
22	            example = "R Alameda Santos",
23	            required = true)
24	    public String logradouro;
25	
26	    @Schema(
27	            description = "Addtional information about address found.",
28	            example = "Ao lado do shopping BigHouse",
29	            required = true)
30	    public String complemento;
31	
32	    @Schema(
33	            description = "District name.",
34	            example = "Campo Belo",
35	            required = true)
36	    public String bairro;
37	
38	    @Schema(
39	            description = "City or downtown.",
40	            example = "Sao Paulo",
41	            required = true)
42	    public String localidade;
43	
44	    @Schema(
45	            description = "State Acronym.",
46	            example = "PR",
47	            required = true)
48	    public String uf;
49	
50	    @Schema(
51	            description = "Others information about address (ibge).",
52	            example = "12345",
53	            required = false)
54	    public String ibge;
55	
56	    @Schema(
57	            description = "Username of the user to be create (email or cpf).",
58	            example = "12345",
59	            required = false)
60	    public String gia;
61	
62	    @Schema(
63	            description = "Phone Digit Code to address found (ddd).",
64	            example = "88888888888",
65	            required = false)
66	    public String ddd;
67	
68	    @Schema(
69	            description = "Others information about address (siafi).",
70	            example = "12345",
71	            required = false)
72	    public String siafi;
73	}
</pre>

> NOTA: Caso queira ocultar algum controller na documentação use @Hidden conforme exemplo abaixo:

<pre>
 1	package com.huntercodexs.cinegate.postalcode.config.cinegate;
 2	
 3	import io.swagger.v3.oas.annotations.Hidden;
 4	import io.swagger.v3.oas.annotations.Operation;
 5	import lombok.extern.slf4j.Slf4j;
 6	import org.springframework.beans.factory.annotation.Autowired;
 7	import org.springframework.web.bind.annotation.*;
 8	
 9	import javax.servlet.http.HttpServletRequest;
10	
11	@Slf4j
12	@RestController
13	@CrossOrigin(origins = "*")
14	@RequestMapping("${api.prefix}")
15	@Hidden
16	public class AliveController {
17	
18	    @Autowired
19	    AliveService aliveService;
20	
21	    @Operation(hidden = true)
22	    @GetMapping(path = "/address/cinegate-status")
23	    @ResponseBody
24	    public String alive(HttpServletRequest request) {
25	        return aliveService.alive(request);
26	    }
27	
28	}
</pre>

> Configure o arquivo application.properties do SERVICE-POSTAL-CODE conforme sugestão a seguir:

<pre>
# SWAGGER
#-------------------------------------------------------------------------------------------------------------------
# See more: https://springdoc.org/properties.html
#true, false
springdoc.swagger-ui.enabled=true
#Application path
springdoc.swagger-ui.path=/huntercodexs/cinegate/service-postal-code/swagger-ui
#Ordered
springdoc.swagger-ui.operationsSorter=method
#StandaloneLayout, BaseLayout
springdoc.swagger-ui.layout=StandaloneLayout
#/api-docs, api-docs-guard, /api-docs-custom
springdoc.api-docs.path=/api-docs/service-postal-code
#true, false
springdoc.model-and-view-allowed=true
</pre>

***Um ponto importante é ficar atento a configuração do springdoc.api-docs.path=/api-docs/service-postal-code, pois ele deverá 
estar alinhado com a configuração de rotas no SERVICE-ROUTER conforme mostrado mais abaixo***

Após realizar todos os ajustes mencionados acima, e também a documentação da API, verifique se é possível acessar o 
swagger pela uri definida em springdoc.swagger-ui.path, conforme exemplo abaixo:

<pre>
http://localhost:41233/huntercodexs/cinegate/service-postal-code/swagger-ui/index.html
</pre>

Para isso é preciso informar corretamente qual a porta que o micro serviço está sendo executado, nesse caso 41233. Ao 
acessar a página será possível visualizar uma tela conforme mostrada a seguir:

![img.png](resources/midias/OpenAPI-Swagger.png)

- Ajuste o SERVICE-ROUTER para atender os requisitos de segurança do ambiente

Até agora só era possível acessar o Swagger através do link direto e tendo o conhecimento de onde o serviço esta sendo 
executado, porém, será necessário ajustar o SERVICE-ROUTER para entender essas requisições OpenAPI e direcionar para a 
rota correta.

> Adicione a seguinte configuração no arquivo application.properties do SERVICE-ROUTER

<pre>
zuul.routes.service-postal-code-swagger.path=/api-docs/service-postal-code/**
zuul.routes.service-postal-code-swagger.service-id=SERVICE-POSTAL-CODE
zuul.routes.service-postal-code-swagger.strip-prefix=false
zuul.routes.service-postal-code-swagger.sensitive-headers=
</pre>

Repare que existe uma nova entrada referente ao SERVICE-POSTAL-CODE, porém agora ela se refere ao recurso OpenAPI contida o 
micro serviço SERVICE-POSTAL-CODE configurado na linha zuul.routes.service-postal-code-swagger.path=/api-docs/service-postal-code/**

***Veja que a linha zuul.routes.service-postal-code-swagger.path=/api-docs/service-postal-code refere-se ao path configurado no micro 
serviço SERVICE-POSTAL-CODE mostrado anteriormente***

Após fazer as alterações no SERVICE-ROUTER, acesse o Swagger do micro serviço SERVICE-POSTAL-CODE pela url 

<pre>
http://localhost:33001/huntercodexs/cinegate/service-postal-code/swagger-ui/index.html
</pre>

> NOTA. No ambiente seguro as rotas internas não ficam disponíveis ao público, assim como as portas onde os micro 
> serviços estão sendo executados.