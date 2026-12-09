# BANK-SIMULATOR — banco simulado do cliente (spec 042)

Sistema **de terceiro**, apartado da plataforma CineGate (por isso sem `cinegate` no nome, na pasta, no pacote ou no
banco de dados): é o **banco do cliente**. O cliente compra no app CineGate, copia o PIX "copia e cola" da cobrança do
cinema e paga aqui, no app Banco Demo (`frontend/bank-demo`). O banco debita a conta e **avisa o cinema** (recebedor),
que paga a cobrança e avisa a plataforma (`CHARGE_PAID`), que avisa o cliente. Dinheiro de demonstração, sem nada real.

```
app CineGate → plataforma pede a cobrança ao cinema → cliente paga no BANCO → banco avisa o cinema
→ cinema avisa a plataforma → plataforma avisa o cliente (tela do pedido + e-mail com os ingressos)
```

- Porta fixa **33020**, prefixo `/bank-simulator/api`. **Fora do Eureka e do ROUTER**: a plataforma não fala com ele.
- Escuta só em `127.0.0.1` pelos scripts (spec 039), como os demais.
- Build pelo POM raiz (reactor e CI), mas é um projeto Maven independente (`./mvnw -f simulators/bank-simulator/pom.xml package`).

## Contas de demonstração

Criadas na subida quando não existem (`DemoAccounts`, `bank.demo.*`):

| Agência | Conta | Titular | Senha | Saldo inicial |
|---|---|---|---|---|
| 0001 | 12345-6 | Maria Silva | 123456 | R$ 1.000,00 |
| 0001 | 65432-1 | João Souza | 123456 | R$ 1.000,00 |

O saldo de demonstração é reposto pelo próprio app ("Adicionar saldo", até R$ 1.000,00 por vez).

## API

Todas as rotas, menos o login, exigem `Authorization: Bearer <token>`. Erro: `{"errorCode", "message"}`.
Swagger em `http://localhost:33020/bank-simulator/swagger-ui/index.html`.

| Rota | O quê |
|---|---|
| `POST /sessions` `{branch, account, password}` → `201 {token, expiresAt, holderName}` | login (sessão de 30 min; só o SHA-256 do token é guardado). 3 senhas erradas bloqueiam por 15 min |
| `DELETE /sessions` → `204` | sair |
| `GET /accounts/me` | titular, agência, conta e saldo |
| `GET /accounts/me/statement?page=0&size=20` | extrato (mais recente primeiro, total em `X-Total-Count`, até 50 por página) |
| `POST /accounts/me/deposits` `{amount}` → `201` | saldo de demonstração |
| `POST /pix/preview` `{pixCode}` | recebedor, valor, prazo e descrição, consultados no recebedor |
| `POST /pix/payments` `{pixCode, password}` + `Idempotency-Key` → `201` | paga: senha, débito, aviso ao recebedor. A mesma chave paga uma vez só |

Resultado do pagamento (`status`): `SETTLED` (o recebedor aceitou), `RETURNED` (recusou: o dinheiro volta, com
`returnReason`) ou `PENDING_NOTICE` (não respondeu: o `PixNoticeJob` reenvia a cada 30 s e devolve depois de 10
tentativas).

## Recebedores e aviso

- O recebedor é achado pelo **prefixo do código** (papel do DICT/URL do payload no PIX real):
  `bank.pix.receivers=PIX-PARTNER-SIM=http://localhost:33010/partner-simulator` (vários separados por vírgula).
- Consulta: `GET {base}/checkout/pix?code=`. Aviso: `POST {base}/pix/settlements` com
  `{endToEndId, pixCode, amount, paidAt, payerBank}`, `X-Timestamp` e `X-Signature` (`sha256=` + HMAC-SHA256 de
  `timestamp.corpo` com `bank.pix.receiver-secret`, o mesmo `partner.pix.bank-secret` do simulador do cinema).
- O aviso **não leva dado pessoal** do pagador (nome, CPF): só o banco (`payerBank`).

## Dados

Banco `bank_simulator` (usuário `bank_simulator`, criado por `resources/support/docker/mysql/init/02-bank-simulator.sh`;
num volume existente: `docker exec -i cinegate-mysql bash < resources/support/docker/mysql/init/02-bank-simulator.sh`).
Tabelas criadas pelo serviço (`ddl-auto=update`); referência com as FKs em `src/main/resources/database.sql`:
`bank_accounts`, `bank_sessions`, `bank_entries` (extrato e PIX), `scheduled_locks` (`JobLock` do job de reenvio).

## Erros (14000–14099)

`14000` dados inválidos · `14001` agência, conta ou senha inválidas (401) · `14002` conta bloqueada (423) · `14003`
sessão inválida ou vencida (401) · `14004` valor inválido · `14010` código PIX desconhecido (422) · `14011` cobrança
vencida ou já paga (409) · `14012` recebedor indisponível (502) · `14013` saldo insuficiente (422) · `14014` senha
errada (401) · `14015` `Idempotency-Key` ausente (400) · `14016` alteração simultânea (409) · `14099` inesperado.

## Configuração (variáveis de ambiente, valores de demonstração)

`BANK_SIMULATOR_PORT` (33020), `DB_HOST`/`DB_PORT`/`DB_USERNAME`/`DB_PASSWORD`, `BANK_CORS_ALLOWED_ORIGINS`
(`http://localhost:4400`), `BANK_PIX_RECEIVERS`, `BANK_PIX_RECEIVER_SECRET`, `BANK_SIMULATOR_LOG_DIR`.

## Testes

`./mvnw -pl simulators/bank-simulator test`: domínio (saldo, bloqueio, extrato, E2E), cliente do recebedor
(`MockRestServiceServer`: consulta, assinatura, recusas), fluxo HTTP (`BankFlowTest`, repositórios em memória e
recebedor mockado), contas de demonstração e CORS. Ponta a ponta: Bruno `27 Bank Simulator` e
`21 Partner Checkout/04`.

## Pontos de atenção

- Não é serviço da plataforma: não use `RouterClient`, Access-Code nem `cinegate` aqui.
- O código PIX (`PIX-PARTNER-SIM|<chargeId>|<valor>`) ainda não é o BR Code real (BACKLOG).
