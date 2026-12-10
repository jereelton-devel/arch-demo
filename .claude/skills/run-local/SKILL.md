---
name: run-local
description: Sobe, verifica ou diagnostica o ambiente local do CineGate (MySQL, Mailpit, Eureka, router, authorizator, rules, postal-code, users, user-addresses, mailer, partner-integration, order, payment, invoice, partner-simulator). Use quando o usuário pedir para rodar, testar manualmente, validar uma mudança HTTP, ou quando um serviço não registra/não responde.
---

# Rodar o CineGate localmente

Todos os comandos partem da raiz do repositório. Os scripts ficam em `resources/support/scripts/`, e a configuração
fica em `env.sh`.

## Subir
```bash
docker compose -f resources/support/docker/docker-compose.yml up -d   # MySQL :3708 (bancos + seeds) e Mailpit :1025/:8025
resources/support/scripts/build-all.sh                                 # ou --tests
resources/support/scripts/start-all.sh                                 # discovery -> router -> simulador (:33010) -> demais; espera o Eureka
```
O `start-all.sh` roda os jars em background, com pids e logs em `resources/support/.run/`. A subida leva cerca de
2 min, então rode o script em background ou com timeout alto. São 14 JVMs com heap limitado por `JAVA_OPTS`
(`env.sh`). Processos `Killed` na subida indicam falta de memória.

### Frontends (specs 014 e 034)
```bash
resources/support/scripts/start-app.sh            # os dois: cinegate-app (Flutter, :4200) e cine-demo (Angular, :4300)
resources/support/scripts/start-app.sh cine-demo  # só um (cinegate-app | cine-demo)
resources/support/scripts/start-app.sh --no-build # sobe as últimas imagens, sem rebuild
resources/support/scripts/start-app.sh --stop
```
Porta 4200 = origem do CORS do ROUTER e do link do e-mail de validação. Log: `.run/logs/cinegate-app.out` (build em
`cinegate-app-build.out`). Porta 4300 = origem do CORS do simulador e da `checkoutUrl` do cartão: o app CineGate abre
o checkout do Cine Demo (cartões de teste na tela) e o PIX é pago no "banco simulado" (`http://localhost:4300/pix`,
colando o copia e cola). Back-office do Cine Demo em `/admin` (chave `X-Api-Key` pré-preenchida). Logs:
`.run/logs/cine-demo.out` e `cine-demo-build.out`.

## Verificar
```bash
resources/support/scripts/status.sh    # processos + instâncias UP no Eureka + containers docker
```
- Automatizado: `./mvnw clean package`. Os testes unitários e de fluxo ficam dentro de cada serviço e rodam sem banco
  e sem rede. **Não há smoke tests externos.**
- Manual, ponta a ponta: collection Bruno `resources/support/bruno/cinegate` (ambiente `local`). Rode as pastas
  01–26 em ordem (Run collection) e confira os asserts. As pastas 13 (PIX), 14 (eventos do parceiro) e 18–20
  (cenários da spec 022: jornadas, falhas do parceiro, concorrência e tempo) esperam eventos assíncronos. Cada
  execução cria as próprias sessões pelos controles de demonstração do simulador (`/partner-simulator/api/demo/*`),
  então a collection roda de novo **sem** `down -v`. Nas pastas 18–20 cada cenário é uma subpasta (`00 Setup`
  primeiro, `NN <cenário>`, limpeza no fim). Variável de runtime ausente (`{{journeyShowtimeId}}` vazio ao enviar
  uma requisição isolada) é obtida pelo pre-request do `collection.bru` (mapa `providers`, via `bru.runRequest`). Uma pasta de cenário que parar no meio pode deixar uma falha
  injetada ou um tempo de reserva curto: `DELETE /demo/faults` e `PUT /demo/settings {"holdSeconds": null}` no
  simulador (ou rode a pasta até o fim). A Postman é gerada a partir da Bruno por
  `python3 resources/support/scripts/generate-collections.py`.
- Para validar uma mudança HTTP, rode a collection **antes** e **depois** e explique qualquer diferença.
- Cine Demo: `npm test` + `npx ng build` em `simulators/cinema/cine-demo` (com `PATH=~/.node/bin:$PATH`).
- App do cliente: `flutter analyze` + `flutter test` em `frontend/cinegate-app`; mudança de tela → abrir no Chrome com
  a plataforma no ar e registrar na spec (capturas em `resources/specs/evidencias/<spec>/`).

## Diagnóstico
- Rede (spec 039): só o ROUTER (`:33001`) responde pelo IP da rede; discovery, simulador e serviços só em
  `127.0.0.1` (`CINEGATE_BIND_ADDRESS=0.0.0.0` reabre). Spring Boot Admin e painel do Eureka: usuário do operador
  `cinegate-admin` / `cinegate-admin-demo-0001`; o usuário `cinegate` do Eureka recebe 403 nas telas. Login bloqueado
  (5 erros em 15 min, por usuário + IP): espere 15 min ou reinicie o discovery.
- App sem dados ou "Sem conexão": confira o ROUTER no ar e o CORS (`curl -X OPTIONS -H 'Origin: http://localhost:4200'
  -H 'Access-Control-Request-Method: GET' .../partners` → 200 com `Access-Control-Allow-Origin`); outra porta exige
  `ROUTER_CORS_ALLOWED_ORIGINS`. Resposta com dois `Access-Control-Allow-Origin` = algum caminho fora do `CorsFilter`.
- Cine Demo "O Cine Demo não respondeu": simulador fora do ar (porta 33010) ou CORS (`curl -X OPTIONS -H 'Origin:
  http://localhost:4300' -H 'Access-Control-Request-Method: GET' localhost:33010/partner-simulator/checkout/charges/x`
  → 200); outra porta exige `PARTNER_CORS_ALLOWED_ORIGINS` e `PARTNER_CHECKOUT_BASE_URL`.
- App mostra o build antigo: o `start-app.sh` compila sem service worker; num build feito à mão com PWA, recarregue
  sem cache (Ctrl+Shift+R).
- Serviço não sobe: `resources/support/.run/logs/<servico>.out` (procure `APPLICATION FAILED TO START` / `Caused by`).
- `{"code":5000x,...}` vem do ROUTER (`RouterMessagesSetup` / `ServiceStatusMessagesSetup`):
  - `50003 status service (not found)`: falta o endpoint `.../cinegate-status` no serviço alvo.
  - `50008`: path com `;`, `%2F` ou `..`.
  - `50009`: rota fora das `allowedRoutes` do Access-Code (ex.: `PTN-CINE-DEMO` fora da integração).
  - `50010`: o cliente enviou `X-Partner-Code`.
  - `50011`: rota `/internal/` chamada com Access-Code não interno (só `SYS-INTERNAL`).
  - `50012`: o cliente enviou `X-Customer-Id`; `50013`: rota de cliente com token anônimo do app (`APP-WEB`);
    `50014`: token de outro client que não o do Access-Code (ex.: token de operador com `APP-WEB`).
- Pasta 16 (cliente final): lê o token de validação pela API do Mailpit (`mailpitUrl`); se falhar, confira o e-mail
  em http://localhost:8025 e o log do USERS/MAILER.
- `{"errorCode":...}` vem do serviço (ver o enum `ApiError` do serviço ou `CodexsResponserSettings` no POSTAL-CODE).
- Logo após o start, o ROUTER pode levar ~15–30 s para enxergar instâncias novas (Ribbon/Eureka).
- Endereços para o navegador (telas, Eureka, Mailpit, Swaggers e credenciais de demonstração): seção "Acessos pelo
  navegador" do `README.md` da raiz.
- E-mails: http://localhost:8025. Banco: `docker exec cinegate-mysql mysql -uroot -proot123 <banco>` (administração; cada serviço usa
  `cinegate_<serviço>`/`cinegate_<serviço>_pwd`, só no próprio banco). Volume anterior à spec 016 sem esses usuários
  (serviço falha com `Access denied for user 'cinegate_...'`): `docker exec cinegate-mysql bash
  /docker-entrypoint-initdb.d/01-cinegate-users.sh` (idempotente, não apaga dados).
- Reset completo dos bancos: `docker compose -f resources/support/docker/docker-compose.yml down -v` e depois `up -d`.
  Os seeds vêm de `platform/<servico>/src/main/resources/database.sql`.

## Encerrar
`resources/support/scripts/stop-all.sh`: envia SIGTERM, espera até `STOP_TIMEOUT` (padrão 60 s) e depois manda
SIGKILL. Use `docker compose ... down` se quiser parar também a infraestrutura.
