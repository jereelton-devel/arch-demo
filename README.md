# CineGate

> **CineGate** é o nome da plataforma desde 2026-12-04 (spec 019). O nome anterior era **ARCH DEMO** (`arch-demo`);
> registros históricos (specs concluídas e checkpoints) mantêm o nome da época.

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
- Acessos pelo navegador
- Como rastrear uma transação (correlation-id)
- Como consumir as APIs
- Collections (Bruno e Postman)
- Testes e CI
- Como adicionar um novo microsserviço
- Documentação de trabalho (specs, backlog, agentes)


# Objetivo da plataforma

- Cadastro de **dados pessoais básicos** dos usuários → `CINEGATE-USERS`
- Cadastro de **endereços** dos usuários, preenchidos a partir do CEP → `CINEGATE-USER-ADDRESSES` (usa o `CINEGATE-POSTAL-CODE`)
- **Envio de mensagens por e-mail** para usuários cadastrados → `CINEGATE-MAILER`
- **Integração com os sistemas dos parceiros** (cinemas): sessões, mapa de assentos e reservas → `CINEGATE-PARTNER-INTEGRATION`
  (o parceiro de demonstração é o `PARTNER-SIMULATOR`)
- **Pedidos de ingressos** do cliente final: reserva os assentos no parceiro, cobra, emite a nota e envia os ingressos
  → `CINEGATE-ORDER`
- **Pagamentos** dos pedidos (adquirente simulada) → `CINEGATE-PAYMENT`
- **Notas** dos pedidos, emitidas em nome do parceiro (emissor simulado) → `CINEGATE-INVOICE`
- **Acesso dos parceiros** pela plataforma: client OAuth2 próprio e Access-Code que só alcança a integração, com o
  parceiro identificado pela credencial → `CINEGATE-ROUTER` + `CINEGATE-AUTHORIZATOR`
- **Conta do cliente final** (spec 015): cadastro pelo app com termo de uso, CEP e CPF, validação por e-mail, login e
  compra no nome do cliente do token → `CINEGATE-USERS` + `CINEGATE-AUTHORIZATOR` + `CINEGATE-ROUTER` + `CINEGATE-ORDER`

Cada função fica em um microsserviço com banco próprio. A comunicação entre serviços é síncrona (REST), sempre
passando pelo `CINEGATE-ROUTER`. Ainda não há eventos/mensageria (veja as limitações conhecidas em [resources/specs/ESTADO-ATUAL.md](resources/specs/ESTADO-ATUAL.md)).

O plano de trabalho e o registro do que foi feito estão em [`resources/specs/`](resources/specs/README.md); a evolução
prevista pelo planning (catálogo, salas, promoções, JWT, API-first, observabilidade, K8s, frontend etc.) está no
[`ROADMAP.md`](resources/specs/ROADMAP.md).

**Integração com parceiros:** nos dois sentidos e **sempre pelo ROUTER**; o CINEGATE-PARTNER-INTEGRATION nunca é exposto
diretamente. A plataforma chama o sistema do parceiro (`X-Api-Key`), e o parceiro acessa a plataforma pelo ROUTER
(`client_credentials` + Access-Code de parceiro). Os eventos do parceiro (webhooks, spec 003) também são assinados com
HMAC-SHA256 (`X-Timestamp` + `X-Signature`).


# Arquitetura em resumo

![Arquitetura da plataforma](resources/diagrams/Platform-Architecture.png)

> Diagrama editável no [draw.io](https://app.diagrams.net): abra `resources/diagrams/Platform-Architecture.drawio.png`
> (imagem com o diagrama embutido). Versões antigas e visões descontinuadas (Components/Design) ficam em
> `resources/diagrams/old/`.

| Namespace | Serviço | Pasta (README) | Porta | Banco (MySQL :3708) | Função |
|---|---|---|---|---|---|
| — | CINEGATE-DISCOVERY | [`cinegate-discovery`](platform/cinegate-discovery/README.md) | 33000 | — | Eureka Server (basic auth) + Spring Boot Admin em `/admin` (spec 038) |
| — | CINEGATE-ROUTER | [`cinegate-router`](platform/cinegate-router/README.md) | 33001 | `cinegate_router` | Gateway (Zuul): roteamento, Access-Code, validação de token, status dos serviços |
| core | CINEGATE-AUTHORIZATOR | [`cinegate-authorizator`](platform/cinegate-authorizator/README.md) | aleatória | `cinegate_authorizator` | Servidor OAuth2 (token, refresh, check_token). Tokens persistidos no banco. Credenciais dos clientes finais (BCrypt, bloqueio por tentativas) |
| core | CINEGATE-RULES | [`cinegate-rules`](platform/cinegate-rules/README.md) | aleatória | `cinegate_rules` | Regras de uso dos serviços (`serviceId` + `rulesCode`) |
| core | CINEGATE-POSTAL-CODE | [`cinegate-postal-code`](platform/cinegate-postal-code/README.md) | aleatória | `cinegate_postal_code` | Consulta de CEP (ViaCEP) com cache, somente síncrona (spec 023) |
| users | CINEGATE-USERS | [`cinegate-users`](platform/cinegate-users/README.md) | aleatória | `cinegate_users` | Dados pessoais dos usuários e conta do cliente final (cadastro, termo, validação do e-mail, perfil) |
| users | CINEGATE-USER-ADDRESSES | [`cinegate-user-addresses`](platform/cinegate-user-addresses/README.md) | aleatória | `cinegate_user_addresses` | Endereços dos usuários (valida usuário + completa pelo CEP) |
| users | CINEGATE-MAILER | [`cinegate-mailer`](platform/cinegate-mailer/README.md) | aleatória | `cinegate_mailer` | Envio de e-mail aos usuários + histórico |
| integration | CINEGATE-PARTNER-INTEGRATION | [`cinegate-partner-integration`](platform/cinegate-partner-integration/README.md) | aleatória | `cinegate_partner_integration` | Cadastro dos parceiros + um conector por tipo de sistema; único serviço que fala com os parceiros |
| sales | CINEGATE-ORDER | [`cinegate-order`](platform/cinegate-order/README.md) | aleatória | `cinegate_order` | Pedidos do cliente final: reserva, pagamento, nota, ingressos e e-mail (orquestra a compra) |
| sales | CINEGATE-PAYMENT | [`cinegate-payment`](platform/cinegate-payment/README.md) | aleatória | `cinegate_payment` | Pagamentos dos pedidos; adquirente simulada atrás da interface `PaymentGateway` |
| sales | CINEGATE-INVOICE | [`cinegate-invoice`](platform/cinegate-invoice/README.md) | aleatória | `cinegate_invoice` | Notas dos pedidos em nome do parceiro; emissor simulado atrás da interface `InvoiceIssuer` |
| core | CINEGATE-SHORTENER | [`cinegate-shortener`](platform/cinegate-shortener/README.md) | aleatória | `cinegate_shortener` | Links curtos dos e-mails (spec 041): criados pelos serviços, abertos em `/s/{code}` do ROUTER (`302` para o app, ou para a tela de link expirado) |
| externo (simulador) | PARTNER-SIMULATOR | [`partner-simulator`](simulators/cinema/partner-simulator/README.md) | 33010 | `partner_simulator` | Simula o sistema de um parceiro (sessões, assentos, reservas). Fora do Eureka e do ROUTER; exige `X-Api-Key` |
| fora da plataforma | BANK-SIMULATOR | [`bank-simulator`](simulators/bank/bank-simulator/README.md) | 33020 | `bank_simulator` | Banco simulado **do usuário** (spec 042): contas de demonstração, saldo, extrato, PIX copia e cola com aviso assinado ao cinema; emissor do cartão de débito virtual, autorizado pelo cinema como lojista (spec 043). Fora do Eureka e do ROUTER |

Os namespaces são agrupamentos lógicos (diagrama e documentação); todos os serviços ficam em `platform`.
Cada serviço tem um `README.md` na própria pasta (link na tabela) com objetivo, funcionalidades, API, dependências,
dados, jobs, faixa de erros e pontos de atenção.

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
`PTN-CINE-DEMO`. O ROUTER só deixa esse Access-Code alcançar `/cinegate-partner-integration/` (403 `50009` fora dela) e
envia ao serviço o header `X-Partner-Code`, derivado da credencial e nunca aceito do cliente (400 `50010`). Com ele o
CINEGATE-PARTNER-INTEGRATION só mostra os dados do próprio parceiro, em modo leitura (403 `8008`).

**Conta do cliente final** (spec 015): o app usa o client OAuth2 `cinegate_customer_app` e o Access-Code `APP-WEB`.

```
app sem login: token client_credentials (anônimo) → só termo, cadastro, validação e catálogo (senão 401 50013)
  POST /accounts/sign-up → USERS: usuário PENDING_VERIFICATION → endereço (USER-ADDRESSES + CEP)
                           → credencial (AUTHORIZATOR, rota interna) → e-mail com o token (MAILER)
  POST /accounts/verification {token} → credencial ativada → conta ACTIVE
login: grant password (e-mail + senha) no client do app → token com user_name = customer:{userId}
  ROUTER: token do client do Access-Code (senão 401 50014) → injeta X-Customer-Id (400 50012 se vier do cliente)
  GET/PUT /accounts/me, POST /orders (comprador = cliente), GET /orders (só os dele), pedido alheio → 404 5001
autoatendimento (spec 017; o dono da conta é o userId, o e-mail é só login e contato):
  POST /accounts/password/forgot {email} → sempre 202; conta ativa recebe link curto (60 min) → POST /accounts/password/reset
  PUT /accounts/me/password {currentPassword, newPassword} → AUTHORIZATOR confere, troca e encerra todas as sessões
  POST /accounts/me/email {newEmail, currentPassword} → link curto (24 h) para o e-mail NOVO; o login segue o atual
  POST /accounts/email/confirmation {token} → login trocado no AUTHORIZATOR, e-mail no USERS, aviso ao antigo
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
├── platform/                 # um projeto Maven por serviço da plataforma (independentes)
│   └── cinegate-*/           #   src/main/resources/database.sql = DDL + dados de exemplo do serviço
├── frontend/
│   └── cinegate-app/         # frontends da plataforma (app do cliente, Flutter)
├── simulators/               # terceiros simulados, fora da plataforma (spec 044): sistema + site de cada um
│   ├── cinema/               #   partner-simulator (:33010) + cine-demo (Angular, :4300)
│   └── bank/                 #   bank-simulator (:33020) + bank-demo (Angular, :4400)
├── pom.xml, mvnw             # POM agregador (só lista os módulos) + Maven Wrapper
├── resources/
│   ├── planning/             # planejamento do produto (planning-0001.md: RF001–RF020, IMPL001–IMPL043)
│   ├── specs/                # specs, baseline, roadmap, estado atual (ESTADO-ATUAL.md) e backlog
│   ├── diagrams/             # diagramas atuais (draw.io); old/ = histórico (old/midias/ = imagens da documentação original)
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
- **Hardware:** a plataforma inteira (14 JVMs + MySQL + Mailpit) usa ~6,1 GB de RAM. Mínimo de 8 GB (só a plataforma);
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

# 4. frontends: app do usuário (:4200), Cine Demo (:4300) e Banco Demo (:4400), em containers nginx
resources/support/scripts/start-app.sh

# 5. fluxos ponta a ponta: collection Bruno (ver "Collections") com a plataforma no ar

# status / parar
resources/support/scripts/status.sh
resources/support/scripts/stop-all.sh
```

- Endereços das telas, do Eureka, do Mailpit e dos Swaggers: seção "Acessos pelo navegador".
- Logs: `resources/support/.run/logs/<servico>.out` (saída do processo) e `~/logs/SERVICE-*/` (`logging.file`).
- Reset do banco (recarrega todos os `database.sql`): `docker compose -f resources/support/docker/docker-compose.yml down -v`.
  Necessário também em ambientes criados antes da renomeação SERVICE-DEMO → CINEGATE-POSTAL-CODE (banco
  `cinegate_postal_code` e regra do RULES vêm dos seeds). Os serviços de vendas/integração criam o próprio banco se ele não
  existir (`createDatabaseIfNotExist`); o parceiro e as sessões de demonstração são criados na subida.
- Volume do MySQL criado antes da spec 041 (sem o banco `cinegate_shortener`): sem recriar os dados, crie o banco e o
  usuário do SHORTENER com
  `docker exec cinegate-mysql bash -c 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" -e "CREATE DATABASE IF NOT EXISTS cinegate_shortener" && bash /docker-entrypoint-initdb.d/01-cinegate-users.sh'`
  (o Hibernate cria as tabelas na subida).
- Volume do MySQL criado antes da spec 017: aplique uma vez o SQL da seção "Contratos" da spec 017 (tabela
  `user_account_tokens` com a FK e as três rotas anônimas novas do `APP-WEB` no ROUTER).
- Para rodar pela IDE, suba primeiro a infraestrutura (passo 1), depois DISCOVERY → ROUTER → demais serviços.
- Memória: os scripts sobem 14 JVMs com `JAVA_OPTS=-Xms64m -Xmx256m -XX:MaxMetaspaceSize=160m -XX:+UseSerialGC`
  (cerca de 5,6 GB no total). Sem o limite, cada JVM do Java 8 reserva 1/4 da RAM. Sobrescreva com `JAVA_OPTS`.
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
| `DB_HOST`, `DB_PORT`, `DB_USERNAME`, `DB_PASSWORD` | `localhost`, `3708`, `cinegate_<serviço>`, `cinegate_<serviço>_pwd` (spec 016: um usuário por serviço, só o próprio banco; o `root` do compose usa `DB_ROOT_PASSWORD`) | MySQL de todos os serviços (conexão e planejamento dos bancos: [`resources/planning/arquitetura-de-dados.md`](resources/planning/arquitetura-de-dados.md)) |
| `EUREKA_USERNAME`, `EUREKA_PASSWORD` | `cinegate`, `1234567890-1111-2222-3411111-000001` | Eureka e checagem de status |
| `ROUTER_ACCESS_CODE` | `XYZ-123` | Access-Code usado pelos serviços quando a requisição original não traz um |
| `ROUTER_SELF_URL` | `http://localhost:33001` | URL do próprio ROUTER usada na checagem de status dos serviços (nunca o `Host` da requisição) |
| `ROUTER_URL` | `http://localhost:33001` | Router usado pelos serviços USERS, USER-ADDRESSES, MAILER e ORDER |
| `JAVA_OPTS` | `-Xms64m -Xmx256m -XX:MaxMetaspaceSize=160m -XX:+UseSerialGC` | Opções da JVM de cada serviço nos scripts |
| `CEP_RULES_CODE` | `XYZ12345` | rulesCode enviado pelo USER-ADDRESSES ao serviço de CEP |
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_FROM` (+ `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_SMTP_AUTH`, `MAIL_SMTP_STARTTLS`) | `localhost`, `1025`, `no-reply@cinegate.local` | SMTP do MAILER |
| `PARTNER_SIMULATOR_URL` | `http://localhost:33010` | URL do parceiro de demonstração (cadastrada na primeira subida do PARTNER-INTEGRATION) |
| `INVOICE_DATA_KEY` | chave de demonstração (32 bytes em base64) | chave AES-256-GCM do CPF do comprador na nota (spec 016); inválida → o INVOICE não sobe |
| `USERS_TERMS_VERSION` | `1.1` | versão vigente do termo de uso (`resources/terms/terms-<versão>.md` no USERS) |
| `PARTNER_CINE_DEMO_API_KEY` / `PARTNER_SIMULATOR_API_KEY` | `cine-demo-api-key-0001` | API key do parceiro `CINE-DEMO`: a enviada pelo PARTNER-INTEGRATION e a esperada pelo simulador (devem ser iguais) |
| `PARTNER_SIMULATOR_PORT` | `33010` | Porta do simulador do parceiro |
| `PARTNER_WEBHOOK_SECRET` / `PARTNER_CINE_DEMO_WEBHOOK_SECRET` | `cine-demo-webhook-secret-0001` | Segredo HMAC dos eventos do parceiro: o usado pelo simulador e o esperado pelo PARTNER-INTEGRATION (devem ser iguais) |
| `PLATFORM_ROUTER_URL`, `PLATFORM_CLIENT_ID`, `PLATFORM_CLIENT_SECRET`, `PLATFORM_ACCESS_CODE` | `http://localhost:33001`, `cinegate_partner_cine_demo`, `11111111-2222-3333-4444-777777777777`, `PTN-CINE-DEMO` | Credencial com que o simulador envia os eventos à plataforma (via ROUTER) |
| `PARTNER_HOLD_MINUTES`, `PARTNER_EXPIRATION_JOB_ENABLED`, `PARTNER_EXPIRATION_JOB_INTERVAL_MS`, `PARTNER_NOTIFICATIONS_ENABLED` | `10`, `true`, `30000`, `true` | Reserva no simulador: tempo de retenção, job de expiração e envio de eventos |
| `INTERNAL_CLIENT_ID`, `INTERNAL_CLIENT_SECRET`, `INTERNAL_ACCESS_CODE` | `cinegate_internal`, `11111111-2222-3333-4444-888888888888`, `SYS-INTERNAL` | Conta de serviço interna (ORDER, PAYMENT, PARTNER-INTEGRATION, USERS) |
| `USERS_VERIFICATION_TTL_HOURS`, `USERS_VERIFICATION_RESEND_INTERVAL_SECONDS`, `USERS_VERIFICATION_LINK` | `24`, `60`, `http://localhost:4200/account/verify?token=` | Token de validação do e-mail: validade, intervalo mínimo do reenvio e link do e-mail |
| `AUTH_CUSTOMER_MAX_FAILED_ATTEMPTS`, `AUTH_CUSTOMER_LOCK_MINUTES` | `5`, `15` | Bloqueio do login do cliente final por senhas erradas |
| `PAYMENT_PIX_SETTLE_SECONDS` | `5` | Liquidação automática do PIX na adquirente simulada (`0` desliga; use `simulate-pix`) |
| `ORDER_RECONCILE_ENABLED`, `ORDER_RECONCILE_INTERVAL_MS`, `ORDER_PIX_GRACE_SECONDS` | `true`, `60000`, `30` | Reconciliação do ORDER e tolerância do PIX após o fim da reserva |
| `CINEGATE_LOG_DIR` | `~/logs` | Diretório dos arquivos de log |
| `JAVA_HOME`, `MVN` | `~/.jdk/jdk1.8.0_212`, `./mvnw` | Usados pelos scripts de `resources/support/scripts` |


# Acessos pelo navegador

Com a plataforma no ar (passos de "Como rodar localmente"). Credenciais de demonstração.

**Telas**

| O quê | Endereço | Acesso |
|---|---|---|
| App do usuário (Flutter) | http://localhost:4200 | Cadastro e login pelo próprio app |
| Cine Demo: site e checkout do cartão | http://localhost:4300 | — |
| Banco Demo: banco do usuário, paga o PIX (spec 042) | http://localhost:4400 | Agência `0001`, conta `12345-6` (Maria Silva) ou `65432-1` (João Souza), senha `123456` |
| Cine Demo: back-office | http://localhost:4300/admin/login | Chave `cine-demo-api-key-0001` (Cine Demo, São Paulo) ou `cine-centro-api-key-0001` (Cine Demo Centro, Rio de Janeiro) |
| Mailpit (todos os e-mails enviados) | http://localhost:8025 | — |
| Spring Boot Admin (status, health, info e métricas de cada serviço) | http://localhost:33001/admin (pelo ROUTER, só da rede local ou privada) ou http://localhost:33000/admin (direto, só nesta máquina) | Usuário do operador `cinegate-admin`, senha `cinegate-admin-demo-0001` (`ADMIN_USERNAME`/`ADMIN_PASSWORD_HASH`, hash BCrypt), na tela de login do Admin; o "Logout" do menu encerra a sessão. 5 senhas erradas bloqueiam o login por 15 min |
| Eureka (serviços registrados e porta de cada um) | http://localhost:33000 (só nesta máquina) | No navegador, o usuário do operador (linha acima; a mesma sessão abre o Admin e o painel do Eureka) |
| Eureka: registro em XML (todos ou um serviço) | http://localhost:33000/eureka/apps e http://localhost:33000/eureka/apps/CINEGATE-USERS | Operador ou o usuário de máquina dos serviços: `cinegate`, senha `1234567890-1111-2222-3411111-000001` (`EUREKA_USERNAME`/`EUREKA_PASSWORD`), que só alcança `/eureka/**` e `/actuator/**` (no Admin e no painel, 403). `/eureka/` sozinho é a base da API REST dos clientes e responde 404 |
| Saúde do ROUTER (Eureka, banco, Hystrix) | http://localhost:33001/actuator/health | — |

O Spring Boot Admin (spec 038) roda dentro do CINEGATE-DISCOVERY e descobre os serviços pelo Eureka. Como o actuator
dos serviços expõe só `health`, `info`, `metrics` e `prometheus`, as abas de env, loggers e threads ficam vazias.
O PARTNER-SIMULATOR não aparece (é o sistema externo do parceiro, fora do Eureka). O link de cada serviço na
lista abre o Swagger dele pelo ROUTER.

**Rede (spec 039):** pelos scripts, só o ROUTER (`:33001`) aceita conexões de outros aparelhos; o discovery, o
simulador e os serviços escutam só nesta máquina (`127.0.0.1`), então ninguém na rede chama um serviço sem passar pelo
ROUTER. Para abrir de propósito (ex.: depurar de outra máquina): `CINEGATE_BIND_ADDRESS=0.0.0.0` antes do
`start-all.sh`. O `/admin` pelo ROUTER só atende a rede local e as redes privadas (`ROUTER_ADMIN_ALLOWED_NETWORKS`;
de fora: 403, código `50015`).
O painel se atualiza ao vivo também pelo ROUTER (eventos SSE repassados pelo `EventStreamResponseFilter`). Prometheus e Grafana estão
na spec 007.

**Swagger UI** (pelo ROUTER, exceto o simulador). As chamadas da plataforma exigem `Authorization: Bearer` e
`Access-Code` (ver "Como consumir as APIs"); para os fluxos completos, use a collection Bruno.

| Serviço | Swagger |
|---|---|
| CINEGATE-USERS | http://localhost:33001/huntercodexs/api/v1/cinegate/docs/cinegate-users/swagger-ui/index.html |
| CINEGATE-USER-ADDRESSES | http://localhost:33001/huntercodexs/api/v1/cinegate/docs/cinegate-user-addresses/swagger-ui/index.html |
| CINEGATE-POSTAL-CODE | http://localhost:33001/huntercodexs/api/v1/cinegate/docs/cinegate-postal-code/swagger-ui/index.html |
| CINEGATE-MAILER | http://localhost:33001/huntercodexs/api/v1/cinegate/docs/cinegate-mailer/swagger-ui/index.html |
| CINEGATE-PARTNER-INTEGRATION | http://localhost:33001/huntercodexs/api/v1/cinegate/docs/cinegate-partner-integration/swagger-ui/index.html |
| CINEGATE-ORDER | http://localhost:33001/huntercodexs/api/v1/cinegate/docs/cinegate-order/swagger-ui/index.html |
| CINEGATE-PAYMENT | http://localhost:33001/huntercodexs/api/v1/cinegate/docs/cinegate-payment/swagger-ui/index.html |
| CINEGATE-INVOICE | http://localhost:33001/huntercodexs/api/v1/cinegate/docs/cinegate-invoice/swagger-ui/index.html |
| CINEGATE-SHORTENER | http://localhost:33001/huntercodexs/api/v1/cinegate/docs/cinegate-shortener/swagger-ui/index.html |
| PARTNER-SIMULATOR (direto, fora do ROUTER; header `X-Api-Key`) | http://localhost:33010/partner-simulator/swagger-ui/index.html |
| BANK-SIMULATOR (direto, fora da plataforma; sessão Bearer) | http://localhost:33020/bank-simulator/swagger-ui/index.html |

**Sem tela:** CINEGATE-AUTHORIZATOR (OAuth2) e CINEGATE-RULES. Os serviços de porta aleatória mudam de porta a cada
subida (veja a atual no Eureka); o acesso normal é sempre pelo ROUTER (`:33001`). Fora do navegador: MySQL
(`localhost:3708`) e SMTP do Mailpit (`:1025`). Conferir tudo de uma vez: `resources/support/scripts/status.sh`.


# Como rastrear uma transação (correlation-id)

Toda resposta do ROUTER traz o header **`X-Correlation-Id`** (spec 040): 32 caracteres hexadecimais que identificam a
transação em todos os serviços que participaram dela. O mesmo id aparece no início de cada linha de log
(`[correlationId]`) do ROUTER, dos serviços, das chamadas entre eles, das tarefas em segundo plano e do simulador do
parceiro. Cada rodada de job tem um id próprio.

- **Enviar o próprio id** (opcional): `X-Correlation-Id: <32 hexadecimais>` ou um UUID. O ROUTER o mantém e o devolve
  normalizado (minúsculo, sem hífens); valor inválido é trocado por um id novo.
- **Achar a transação:** `grep -r <id> ~/logs/CINEGATE-*` (arquivos de `logging.file`).
- **Linha de acesso do ROUTER:** uma por requisição, ex.
  `[0123...cdef] INFO ... CorrelationIdEdgeFilter - POST /huntercodexs/api/v1/cinegate/orders 201 182ms access-code=APP-WEB`
  (sem token, corpo nem query string; desligável com `ROUTER_ACCESS_LOG_ENABLED=false`). O status check que o ROUTER
  faz antes de repassar também aparece, com o mesmo id.
- Nos navegadores, o header é legível pelos frontends (CORS). O mecanismo é próprio da plataforma, independente do
  Sleuth e do Zipkin.

```bash
curl -s -D - -o /dev/null -H 'X-Correlation-Id: 0123456789abcdef0123456789abcdef' \
  http://localhost:33001/huntercodexs/api/v1/cinegate/partners | grep -i correlation
grep -r 0123456789abcdef0123456789abcdef ~/logs/CINEGATE-*
```


# Como consumir as APIs

Todas as chamadas passam pelo **CINEGATE-ROUTER** (`http://localhost:33001`).

1. **Gerar o token** (basic auth = client OAuth2; corpo = operador):

```bash
curl -X POST -u 'cinegate_client_1:11111111-2222-3333-4444-555555555555' \
  'http://localhost:33001/huntercodexs/api/v1/cinegate/oauth/token' \
  -d 'grant_type=password&username=OAUTH2DEMO_USER&password=1234567890'
```

2. **Chamar um serviço** com `Access-Code` e `Authorization: Bearer <access_token>`:

```bash
curl -X POST 'http://localhost:33001/huntercodexs/api/v1/cinegate/users' \
  -H 'Access-Code: XYZ-123' -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"name":"Maria da Silva","email":"maria@example.com","phone":"12999998888","birthDate":"1990-05-20"}'
```

### Dados de demonstração (carregados pelos `database.sql`)

| Tipo | Valor |
|---|---|
| Clients OAuth2 | `cinegate_client_1` / `11111111-2222-3333-4444-555555555555` (read, write) e `cinegate_client_2` / `11111111-2222-3333-4444-666666666666` (read) |
| Client OAuth2 do parceiro | `cinegate_partner_cine_demo` / `11111111-2222-3333-4444-777777777777` (scope `partner`: somente `client_credentials`) |
| Operadores | `OAUTH2DEMO_ADMIN`, `OAUTH2DEMO_USER`, `OAUTH2DEMO_CLIENT` — senha `1234567890` (armazenada em BCrypt) |
| Access-Codes (router) | `XYZ-123` (client 1) e `XYZ-456` (client 2), acesso a todas as rotas; `PTN-CINE-DEMO` (parceiro `CINE-DEMO`), só `/huntercodexs/api/v1/cinegate/partners` |
| Adquirente simulada (PAYMENT) | `PIX` sempre aprova; `CREDIT_CARD` exige `cardToken`: `tok_declined` e `tok_insufficient_funds` são recusados, qualquer outro token (ex.: `tok_visa`) é aprovado |
| Regras (rules) | `CINEGATE-POSTAL-CODE` + `XYZ12345` |
| Parceiro (criado na subida) | `1` / `CINE-DEMO` / "Cine Demo" → PARTNER-SIMULATOR |
| Sessões do simulador (criadas na subida) | 2 sessões no dia seguinte, salas com filas A–E e 8 assentos por fila |

### Endpoints

Prefixo único de todos os serviços (spec 020): `/huntercodexs/api/v1/cinegate`, seguido do recurso; `...` nas tabelas = `http://localhost:33001/huntercodexs/api/v1/cinegate`. O ROUTER encaminha cada recurso ao serviço dono (ex.: `/accounts`, `/users` → USERS; `/orders` → ORDER).

| Serviço | Método e path | Descrição |
|---|---|---|
| AUTHORIZATOR | `POST .../oauth/token` | token (`grant_type=password` ou `refresh_token`; parceiros: `client_credentials`) |
| AUTHORIZATOR | `POST .../oauth/check_token` | valida um token (basic auth do client) |
| AUTHORIZATOR | `GET .../test` | endpoint de teste |
| AUTHORIZATOR | `POST .../internal/customers`, `.../internal/customers/{userId}/activate`, `DELETE .../internal/customers/{userId}` | credencial do cliente final (só Access-Code `SYS-INTERNAL`; usadas pelo USERS) |
| AUTHORIZATOR | `PUT .../internal/customers/{userId}/password`, `POST .../password/check`, `PUT .../email` | spec 017: senha nova (encerra as sessões), confere a senha (`10003`/`10004`), troca o login (só `SYS-INTERNAL`) |
| USERS | `GET .../accounts/terms` | termo de uso vigente `{version, content}` (anônimo no `APP-WEB`) |
| USERS | `POST .../accounts/sign-up` | cadastro `{name, email, password, document, phone, birthDate, postalCode, number, complement, acceptedTermsVersion}` → 201 `PENDING_VERIFICATION` |
| USERS | `POST .../accounts/verification` `{token}`, `POST .../accounts/verification/resend` `{email}` | valida o e-mail (→ `ACTIVE`) / reenvia (sempre 202) |
| USERS | `GET`, `PUT .../accounts/me` | dados do cliente logado (CPF mascarado; `termsUpdateAvailable` quando há termo novo) / altera nome, telefone e nascimento |
| USERS | `POST .../accounts/me/terms` | aceita o termo vigente `{acceptedTermsVersion}` (outra versão → `2003`) |
| USERS | `POST .../accounts/password/forgot` `{email}`, `POST .../accounts/password/reset` `{token, newPassword}` | spec 017 (anônimas): pede o link (sempre 202) / senha nova (204; `2012` link inválido) |
| USERS | `PUT .../accounts/me/password` `{currentPassword, newPassword}` | troca a senha (204; `2013` atual errada, `2015` bloqueada, `2016` igual) |
| USERS | `POST`, `DELETE .../accounts/me/email`, `POST .../accounts/email/confirmation` `{token}` | pede o e-mail novo com a senha atual (202, `pendingEmail`; `2002`, `2013`, `2014`) / cancela / confirma (anônima; `2012`, `2002`) |
| USERS | `GET .../internal/users/{id}/invoice-identity?orderId=` | nome + CPF completo para a nota (só `SYS-INTERNAL`; acesso registrado; sem CPF → `2011`) |
| RULES | `POST .../check-rules` | `{serviceId, rulesCode}` → `{status, message}` |
| POSTAL-CODE | `POST .../address` | `{rulesCode, postalCode}`; sempre síncrono: 200 com o endereço (spec 023; um campo `webhook` antigo é ignorado) |
| USERS | `POST`, `GET .../users` (`?email=`) | cria / lista |
| USERS | `GET`, `PUT`, `DELETE .../users/{id}` | detalhe / atualiza / remove |
| USER-ADDRESSES | `POST`, `GET .../addresses` (`?userId=`) | cria `{userId, postalCode, number, complement}` / lista |
| USER-ADDRESSES | `GET`, `DELETE .../addresses/{id}` | detalhe / remove |
| MAILER | `POST`, `GET .../messages` (`?userId=`) | envia `{userId, subject, body}` / histórico |
| MAILER | `GET .../messages/{id}` | detalhe |
| PARTNER-INTEGRATION | `GET .../partners` | parceiros `{id, code, name}` (com credencial de parceiro: só ele) |
| PARTNER-INTEGRATION | `GET .../partners/me` | o parceiro identificado pela credencial (só com Access-Code de parceiro) |
| PARTNER-INTEGRATION | `GET .../partners/{partnerId}/showtimes`, `.../showtimes/{showtimeId}` | sessões / sessão com mapa de assentos |
| PARTNER-INTEGRATION | `POST .../partners/{partnerId}/reservations` | reserva `{showtimeId, seats}` no parceiro (header `Idempotency-Key` opcional; resposta com `expiresAt`) |
| PARTNER-INTEGRATION | `GET .../partners/me/invoices` (`?orderId=`), `.../partners/me/invoices/{id}` | notas emitidas em nome do parceiro da credencial: lista com CPF mascarado / detalhe com o CPF completo do comprador (acesso registrado; nota de outro parceiro → 404 `8012`) |
| PARTNER-INTEGRATION | `POST .../partners/events` | evento do parceiro (só com credencial de parceiro + `X-Timestamp` + `X-Signature: sha256=<hmac>` do corpo bruto): 202 aceito, 200 repetido |
| PARTNER-INTEGRATION | `POST .../partners/{partnerId}/reservations/{code}/confirm` ou `/release` | confirma (vende) / libera |
| ORDER | `POST`, `GET .../orders` (`?userId=`) | cria `{userId, partnerId, showtimeId, seats}` (header `Idempotency-Key` opcional; `RESERVED` com `expiresAt` e `ticketTypes`) / lista. Cliente logado (`APP-WEB`): `userId` opcional (diferente → 403 `5021`) e lista só os pedidos dele |
| ORDER | `PUT .../orders/{id}/tickets` | `{quantity, items: [{seat, ticketType}]}` → `items` e `total` (só `RESERVED`) |
| ORDER | `POST .../orders/{id}/confirm` | `CONFIRMED` (exige um tipo por assento e a reserva viva no parceiro); corpo opcional `{documentOnInvoice}` = CPF na nota (conta sem CPF → `5022`; pode mudar até o pagamento) |
| ORDER | `GET .../orders/{id}`, `POST .../orders/{id}/cancel` | detalhe / cancela (`RESERVED` ou `CONFIRMED`) e libera os assentos |
| ORDER | `POST .../orders/{id}/pay` | paga um pedido `CONFIRMED` `{method: PIX\|CREDIT_CARD, cardToken}`: cartão aprovado → `PAID` com `paymentId`, `invoiceNumber`, `tickets` e `ticketsSent`; recusado → `CANCELED` (`PAYMENT_REFUSED`); PIX → `PAYMENT_PENDING` com `pix.qrCode` |
| ORDER | `POST .../internal/orders/{id}/payment-events`, `.../internal/partner-events` | callbacks do PAYMENT e do PARTNER-INTEGRATION (só Access-Code `SYS-INTERNAL`) |
| PAYMENT | `POST`, `GET .../payments` (`?orderId=`) | cobra `{orderId, amount, method, cardToken, expiresAt}` (201 `APPROVED`, `REFUSED` ou, no PIX, `PENDING` com `pixQrCode`) / lista |
| PAYMENT | `POST .../payments/{id}/simulate-pix` | demonstração: `{approve}` liquida o PIX na hora (senão a adquirente simulada liquida em ~5 s) |
| PAYMENT | `POST .../internal/payments/{id}/refund` | estorno (só Access-Code `SYS-INTERNAL`; idempotente) |
| PAYMENT | `GET .../payments/{id}` | detalhe (o token do cartão nunca é gravado nem devolvido) |
| INVOICE | `POST`, `GET .../invoices` (`?orderId=`) | emite `{orderId, partnerId, amount, description, buyer?}` (uma por pedido; `buyer {name, document}` com o CPF cifrado no banco) / lista (comprador com CPF mascarado) |
| INVOICE | `GET .../invoices/{id}` | detalhe (`number` `SIM-ano-xxxxxxxx` e `verificationCode`) |
| INVOICE | `GET .../internal/invoices?partnerId=`, `.../internal/invoices/{id}/full?partnerId=` | notas do parceiro (CPF mascarado) / nota com o CPF completo (só `SYS-INTERNAL`; acesso registrado) |

Erros:
- **Router**: `{"code": 5000x, "message": "..."}`. Use o `message` para identificar o erro: os códigos de
  status do serviço e de token se repetem (ex.: `50001` = "invalid access code" ou "status service (basic auth error)").
  `50008` = path inválido, `50009` = rota não permitida para o Access-Code (403), `50010` = cliente enviou
  `X-Partner-Code` (400), `50011` = rota `/internal/` com Access-Code não interno (403), `50012` = cliente enviou
  `X-Customer-Id` (400), `50013` = rota exige cliente logado (401), `50014` = token de outro client que não o do
  Access-Code (401), `50015` = `/admin` (Spring Boot Admin) fora das redes permitidas (403, spec 039).
- **Serviços**: `{"errorCode": <int>, "message": "..."}`. Faixas: POSTAL-CODE `10–180`, USERS `2000–2099`,
  USER-ADDRESSES `3000–3099`, MAILER `4000–4099`, ORDER `5000–5099`, PAYMENT `6000–6099`, INVOICE `7000–7099`,
  PARTNER-INTEGRATION `8000–8099`, PARTNER-SIMULATOR `9000–9099`, AUTHORIZATOR `10000–10099` (só nas rotas
  internas). Próximo serviço: `11000–11099`. Conta do cliente (spec 015): `2003` termo, `2004` CPF repetido, `2005`
  token de validação inválido, `2006` conta já validada, `2007` endereço recusado, `2008` falha num serviço do
  cadastro, `2009` sem cliente logado, `2010` operador tentou trocar o e-mail (login) de um cliente; `5021` pedido
  para outro usuário. Comprador na nota (spec 016): `2011` conta sem CPF (rota interna), `5022` CPF na nota sem CPF na
  conta, `8012` nota não encontrada para o parceiro, `8013` falha no INVOICE. POSTAL-CODE: CEP fora do formato (8 dígitos, `-` opcional) → 400 `409`. Na compra (spec
  003): `5013` reserva vencida (pedido cancelado), `5014` tipos incompletos, `5015` tipo/assento inválido, `5016`
  quantidade divergente, `5017` callback inválido, `5018` reserva perdida após o pagamento (estornado), `5019` pedido
  fora de `RESERVED`, `5020` alteração simultânea; `8010`/`8011` assinatura/timestamp do evento do parceiro.

### Swagger

Os endereços do Swagger de cada serviço estão na seção "Acessos pelo navegador".


# Collections (Bruno e Postman)

- **Bruno**: abra a pasta `resources/support/bruno/cinegate` no Bruno e selecione o ambiente `local`.
- **Postman**: importe `resources/support/postman/cinegate.postman_collection.json` (variáveis ficam na própria collection).

Execute a collection inteira, em ordem (`01 OAuth2` → `25 Short Links`; no Postman, "Run collection"). O `Get Token`
salva o `accessToken`, e as requisições de criação e listagem salvam os ids usados pelas próximas. As pastas `13` e
`14` e as de cenário (`18`–`20`) esperam eventos assíncronos (pre-request de 1 a 9 s) e falam direto com o simulador
do parceiro (`partnerSimulatorUrl`, `partnerApiKey`). Cada execução cria as próprias sessões no simulador (controles de
demonstração, spec 022), então a collection pode ser repetida **sem** recriar os bancos. As pastas `18`–`20` têm uma
subpasta por cenário (ex.: `19 Partner Faults/04 Timeout On Reserve`).

Os ids e tokens salvos pelas requisições (`bru.setVar`) são **variáveis de runtime**: não aparecem no environment
`local` e só existem depois que a requisição que as salva roda na mesma sessão do Bruno. Para que uma requisição ou um
cenário também funcione sozinho, o script de pre-request da collection (`collection.bru`) roda antes, com
`bru.runRequest`, a requisição que fornece cada variável ausente (`accessToken`, `userId`, `partnerId`, `showtimeId`,
assentos da `09`, `journeyShowtimeId` e demais variáveis dos `00 Setup`). Os passos de um cenário (ex.: o pedido
reservado no passo anterior) ainda dependem dos passos anteriores da mesma subpasta: rode a subpasta inteira. Variável
nova salva por um setup entra no mapa `providers` do `collection.bru`.

| Pasta | Fluxo |
|---|---|
| `01`–`06` | OAuth2, CEP, regras, usuário, endereço e e-mail |
| `07 Partner Integration` | parceiros, sessões, criação de uma sessão nova para a execução (simulador) e mapa de assentos |
| `08 Orders` | pedido `RESERVED` com `Idempotency-Key` (a repetição devolve o mesmo pedido), consulta, cancelamento (libera os assentos) e pagamento de pedido cancelado (409) |
| `09 Purchase` | compra completa: escolhe assentos livres, cria o pedido, erros `5014`/`5016`/`5010`, tipos de ingresso (INTEIRA + MEIA_ESTUDANTE), confirmação, pagamento com cartão (`tok_visa`), pedido `PAID`, pagamento, nota e ingressos (o e-mail chega no Mailpit) |
| `10 Refused Payment` | cartão sem token (400) e cartão recusado (`tok_declined`): pedido `CANCELED` e assentos liberados |
| `11 Partner Access` | token `client_credentials` do parceiro, `/partners/me`, as próprias sessões, outro parceiro (403) e rota fora da integração (403) |
| `13 PIX` | PIX liquidado pela adquirente simulada (`PAYMENT_PENDING` → `PAID`, cancelamento negado) e PIX recusado (`simulate-pix`) → `CANCELED` |
| `14 Partner Events` | parceiro libera a reserva na bilheteria (`PARTNER_RELEASED`), cancela uma sessão com pedido pago (`REFUNDED`), venda na bilheteria (`SEATS_CHANGED`), evento sem assinatura (401 `8010`) e rota interna com `XYZ-123` (403 `50011`). Cancelar a sessão é definitivo: para repetir, recrie os dados (`down -v`) |
| `15 Cleanup` | remove o endereço e o usuário |
| `16 Customer Account` | app do cliente (`APP-WEB`): token anônimo, termo, `50013`/`50012`/`50014`, cadastro, e-mail repetido (`2002`), login antes da validação, token lido do Mailpit (`mailpitUrl`), validação, login e refresh, `/accounts/me`, compra no nome do cliente (`5021` para outro usuário), lista só com o pedido dele, pedido alheio (404) e remoção pelo operador (o login deixa de funcionar). Usa o token de operador da pasta `01` |
| `17 Buyer Data (LGPD)` | spec 016: termo 1.1 (aceite de versão antiga `2003`), compra com "CPF na nota" (`documentOnInvoice`; trocar após o pagamento → `5019`), nota do operador com CPF mascarado, notas do parceiro (lista mascarada, detalhe com CPF completo, nota inexistente `8012`), parceiro barrado nas rotas internas do INVOICE e do USERS (`50011`), titular mascarado no e-mail de ingressos e remoção do cliente. Usa o token de operador da pasta `01` |
| `18 Journeys` | casos de uso do cliente no app (spec 022): sem conta → cadastro → validação → compra → ingressos (UC1); cadastra e desiste (UC1b); logado compra de novo (UC2); reserva e cancela (UC2b); reserva e abandona, com expiração em segundos (UC2c) |
| `19 Partner Faults` | parceiro fora do ar (`8007`), lento, recusando a reserva (`5006`), em timeout na reserva (`5009` + nova tentativa com a mesma `Idempotency-Key`), fora do ar no cancelamento, recusando ou demorando na confirmação após o cartão (`5018`, estorno e assento liberado); eventos repetido (`DUPLICATE`), com assinatura errada, com timestamp antigo e fora de ordem |
| `20 Concurrency and Time` | dois clientes no mesmo assento (`5006`), bilheteria × reserva (`9003`), reserva que expira na escolha, antes do pagamento ou pelo job do parceiro |
| `21 Partner Checkout` | checkout público do Cine Demo (spec 034): resumo sem `X-Api-Key`, cartão aprovado/recusado/sem nota pelos cartões de teste, dados inválidos (`9019`), PIX pelo copia e cola pago no banco do usuário (spec 042: `9020`/`9021`, `9025`), leituras do back-office e preflight CORS da origem `:4300` |
| `22 Storefront` | vitrine do app (spec 036): cinemas com endereço (filtro por cidade e UF), mídia da sessão (pôster e banner, `9022` para URL inválida), o segundo cinema (`CINE-CENTRO`) isolado do `CINE-DEMO` e os pedidos página a página (`X-Total-Count`, `X-Page`) |
| `23 Admin` | Spring Boot Admin (specs 038/039) pelo ROUTER e direto no discovery, com o usuário do operador; usuário de máquina → 403; outras redes → 403 `50015`; CSRF |
| `24 Correlation Id` | spec 040: `X-Correlation-Id` em toda resposta do ROUTER (inclusive recusas), id válido do cliente mantido e normalizado, inválido trocado |
| `25 Short Links` | spec 041: conta interna cria o link curto (`201`), `/s/{code}` sem Access-Code → `302` para o app com `no-store`/`no-referrer`, código desconhecido → tela de link expirado, destino de outra origem (`13001`), validade fora do intervalo (`13002`) e criação sem Access-Code interno (`50011`). A pasta `16` confere que o e-mail de confirmação traz o link curto |
| `26 Account Self-Service` | spec 017 (etapa 1): esqueci a senha (resposta igual para e-mail desconhecido), redefinição pelo link do e-mail (senha fraca `2000`, link usado), sessões antigas e refresh recusados, troca de senha (atual errada, igual à atual), troca de e-mail com confirmação no novo endereço, aviso ao antigo, login só com o novo e sessão mantida (`2012`–`2016`) |
| `27 Bank Simulator` | spec 042: banco simulado do usuário (BANK-SIMULATOR, fora da plataforma): login (`14001`, `14000`, `14003`), saldo, saldo de demonstração (`14004`), extrato com `X-Total-Count`, PIX de uma cobrança do cinema (consulta, código desconhecido `14010`, sem `Idempotency-Key` `14015`, senha errada `14014`, pagamento, repetição com a mesma chave, já paga `14011`), CORS da origem `:4400` e logout. A pasta `21/04` paga o PIX pelo banco e confere a recusa do aviso sem assinatura (`9025`) |
| `28 Debit Card` | spec 043: cartão de débito do banco do usuário no checkout do cinema: setup (sessão e cartão virtual novos da Maria), débito aprovado com o código de autorização como transação e estorno pedido pela plataforma (`CARD_DEBIT`/`CARD_REFUND` no extrato), recusas que mantêm a cobrança pendente (saldo `INSUFFICIENT_BALANCE`, CVV `WRONG_CVV`, outro banco `CARD_NOT_ACCEPTED`, rota do crédito `9020`), bloqueio do cartão (`14014`, `CARD_BLOCKED`) e rotas de lojista sem assinatura (`14027`) |

Além do status HTTP, os testes conferem campos do corpo (ex.: `status = PAID`, `errorCode = 5010`). Os assentos
vendidos ficam `SOLD` no simulador; como cada execução usa sessões novas, isso não impede repetir a collection. Os
casos de uso, com os passos, a situação e a cobertura (fluxo + pasta), estão em `resources/specs/CASOS-DE-USO.md`. A collection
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

1. Copie a estrutura de `cinegate-users` (padrão mais recente): `pom.xml`, `application.properties`
   (`server.port=0`, `spring.application.name`, `api.prefix`, banco próprio), `config/cinegate` (status) e
   `config/error`.
2. Crie o banco em `resources/support/docker/mysql/init/00-cinegate.sh` e o `database.sql` do serviço.
3. Registre as rotas no `cinegate-router` (`zuul.routes.<servico>.*` e `<servico>-swagger`).
4. Adicione o serviço em `pom.xml` (módulos), `resources/support/scripts/env.sh` (`APP_SERVICES`) e na collection Bruno
   (depois regenere a Postman). Escreva testes unitários e de fluxo (MockMvc) no próprio serviço.

Sistemas externos simulados (como o `PARTNER-SIMULATOR`) não se registram no Eureka nem passam pelo ROUTER:
usam porta fixa e entram em `EXTERNAL_SERVICES` no `env.sh`. Um novo parceiro real é um novo `PartnerConnector` no
CINEGATE-PARTNER-INTEGRATION, sem mudança nos serviços de vendas.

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
