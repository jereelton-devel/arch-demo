# 041 — Encurtador de links (CINEGATE-SHORTENER)

- **Status:** concluida (aprovada e implementada em 2026-12-09, prioridade 0)
- **Data:** 2026-12-09
- **Origem:** pedido do usuário (2026-12-09, revisão da arquitetura); RF011 (segurança: sem redirecionamento aberto,
  links com validade)
- **Serviços afetados:** CINEGATE-SHORTENER (novo), CINEGATE-ROUTER, CINEGATE-USERS, `cinegate-app` (tela de link
  expirado)
- **Depende de:** nenhuma (usa o padrão das specs 015, 018, 025 e 040)

## Contexto

O e-mail de confirmação do cadastro (spec 015, UC-0003) leva um link longo, com o token de 43 caracteres na query:
`http://localhost:4200/account/verify?token=<43 caracteres>`. Em produção o link fica ainda maior (domínio real),
quebra em alguns clientes de e-mail, não cabe num SMS/push e expõe o formato interno do app. Os próximos e-mails com
link (recuperação de senha e troca de e-mail da spec 017, UC-0011; link do pedido/ingresso; convites do cadastro do
cinema da 029) terão o mesmo problema.

A plataforma ganha um **encurtador de links próprio**: um serviço que guarda o destino e devolve um código curto,
resolvido pelo ROUTER num caminho público e curto (`http://localhost:33001/s/Ab3dE6gH9jK2`) com um `302` para o
destino. Hoje só o e-mail de confirmação tem link (os e-mails do ORDER não têm); ele é o primeiro consumidor, e
qualquer serviço que mande link ao usuário passa a usar o encurtador pela rota interna.

## Escopo

- Dentro:
  - Serviço novo **CINEGATE-SHORTENER** (faixa de erros 13000–13099): criação de link curto só por rota interna
    (conta `SYS-INTERNAL`), resolução pública com `302`, validade obrigatória, limpeza dos vencidos por job.
  - ROUTER: atalho público `/s/{code}` (sem Access-Code, token nem status check, como o `/admin` da 038), com as
    proteções de path.
  - USERS: o e-mail de confirmação usa o link curto; se o encurtador falhar, manda o link longo (o e-mail não deixa de
    sair).
  - App do cliente: tela "link expirado ou inválido" (`/link-expired`) para onde vai o código vencido ou desconhecido.
  - Infra do serviço novo: módulo no POM raiz, `env.sh`, banco e usuário MySQL (não precisa de Access-Code novo: usa
    o `SYS-INTERNAL`), README, Bruno, testes, requisitos de hardware.
- Fora (BACKLOG):
  - Domínio curto próprio (ex.: `cgt.li`) e HTTPS: configuração de borda (spec 013); aqui a base é uma propriedade.
  - Limitação de taxa no `/s/` (tentativas de adivinhar códigos): segurança da borda (013).
  - Links curtos nos e-mails que ainda não existem (recuperação de senha, troca de e-mail, pedido/ingresso, convites):
    cada spec que criar o e-mail usa o encurtador.
  - Links criados pelo operador ou pelo parceiro (campanhas, QR code de cartaz) e estatísticas por campanha.
  - Encurtar a `checkoutUrl`/PIX do parceiro: é URL do parceiro, mostrada na tela do app, não enviada por e-mail.

## Requisitos

- [x] R1 — **Criação (interna).** `POST /huntercodexs/api/v1/cinegate/internal/short-links` com `targetUrl` e
  `ttlSeconds` (D8), só com Access-Code interno (o ROUTER já recusa `/internal/` sem ele, `50011`).
  Devolve `code`, `shortUrl` e `expiresAt`. Cada chamada cria um código novo.
- [x] R2 — **Código.** 12 caracteres base62 (`[0-9A-Za-z]`, ~71 bits) gerados com `SecureRandom`, únicos (colisão →
  nova tentativa). O código é imprevisível porque o destino pode levar um segredo (o token de confirmação).
- [x] R3 — **Sem redirecionamento aberto.** O destino precisa ter a origem (esquema + host + porta) em
  `shortener.allowed-target-origins` (padrão: o app, `http://localhost:4200`); fora disso → 400 `13001`. Só `http`/
  `https`, sem credenciais na URL, até 2048 caracteres.
- [x] R4 — **Validade obrigatória.** `ttlSeconds` de `shortener.min-ttl-seconds` (60) a `shortener.max-ttl-days` (30
  dias); senão 400 `13002`. O USERS passa a validade do token (24 h).
- [x] R5 — **Resolução pública.** `GET /s/{code}` no ROUTER → `302 Location: <destino>` com
  `Cache-Control: no-store` e `Referrer-Policy: no-referrer` (o destino pode ter o token). Código vencido,
  desconhecido ou fora do formato → `302` para `shortener.expired-redirect`
  (`http://localhost:4200/link-expired`), sem dizer qual dos casos foi. `HEAD` responde igual ao `GET`, sem contar o clique (D9).
- [x] R6 — **Não é de uso único.** Os leitores de e-mail e antivírus abrem o link antes do usuário; o link vale até
  vencer (a confirmação em si continua de uso único no USERS, pelo `POST /accounts/verification`).
- [x] R7 — **Contagem sem dado pessoal.** O serviço guarda `clickCount` e `lastClickedAt`; nada de IP, user agent ou
  id do usuário (LGPD). O link não guarda a quem pertence, então não entra no fluxo de exclusão da spec 017.
- [x] R8 — **Limpeza.** Job `ExpiredLinkPurgeJob` (com `JobLock`, `CorrelationId.runAsNew`) apaga os links vencidos há
  mais de `shortener.purge-after-hours` (padrão 24), apagando o token do banco depois de vencer.
- [x] R9 — **Atalho no ROUTER.** `/s/**` roteado ao SHORTENER sem Access-Code, token nem status check; só
  `GET`/`HEAD` (outro método → 405); qualquer outro path sob `/s/` → `302` para a página de expirado (no serviço); `;`, `%2F` e `..` →
  `50008` no ROUTER; `X-Customer-Id`/`X-Partner-Code` do cliente continuam recusados; `/s` sem barra segue o fluxo
  normal; `X-Correlation-Id` na resposta como em toda resposta do ROUTER.
- [x] R10 — **USERS.** O e-mail de confirmação traz o link curto; o corpo continua com o token para digitar no app. Se
  o encurtador falhar (erro ou fora do ar), registra `WARN` e usa o link longo de hoje.
- [x] R11 — **App.** Rota `/link-expired` com a mensagem, a dica de pedir um novo e-mail de confirmação (o reenvio
  fica no login) e os botões "Entrar" e "Ir para o início" (textos no ARB).
- [x] R12 — **Documentação:** README do serviço, `AGENTS.md` (tabela de serviços, faixa 13000, próxima faixa
  14000), README raiz, `ESTADO-ATUAL`, `ROADMAP`, `CASOS-DE-USO` (UC-0003 e UC-0070 novo), `ATUALIZACOES-PENDENTES`
  (serviço e seta novos), `requisitos-de-hardware.md` (14ª JVM, medida).

## Contratos

**Criar (interna)** — `POST /huntercodexs/api/v1/cinegate/internal/short-links`, `Authorization: Bearer` (conta
interna), `Access-Code: SYS-INTERNAL`:

```json
{ "targetUrl": "http://localhost:4200/account/verify?token=...", "ttlSeconds": 86400 }
```

`201`:

```json
{ "code": "Ab3dE6gH9jK2", "shortUrl": "http://localhost:33001/s/Ab3dE6gH9jK2", "expiresAt": "2026-12-10T15:00:00" }
```

`expiresAt` em UTC, sem fuso (padrão dos serviços). Erros: `13000` corpo inválido (Bean Validation, inclusive
`ttlSeconds` ausente), `13001` destino fora das origens permitidas ou URL inválida, `13002` validade fora do intervalo, `13003` não foi possível gerar um código único (500, improvável).

**Resolver (pública)** — `GET|HEAD /s/{code}` (no ROUTER, sem headers): `302 Location: <destino>` ou
`302 Location: <shortener.expired-redirect>`.

A resposta da criação não devolve o destino (o chamador já o tem), e não há rota de consulta nem de listagem: o
destino com o token só sai pelo `302`.

**ROUTER** (`application.properties`, CRLF):

```properties
zuul.routes.cinegate-shortener-internal.path=/huntercodexs/api/v1/cinegate/internal/short-links/**
zuul.routes.cinegate-shortener-internal.service-id=CINEGATE-SHORTENER
zuul.routes.short-links.path=/s/**
zuul.routes.short-links.service-id=CINEGATE-SHORTENER
zuul.routes.short-links.strip-prefix=false
# + cinegate-shortener-docs e cinegate-shortener-api-docs (Swagger pelo ROUTER)
```

A rota `short-links` fica com os `sensitive-headers` padrão do Zuul (não repassa `Cookie`, `Set-Cookie` nem
`Authorization`). Mais o atalho no `AccessControlRouterFilter` (ao lado do `/admin`), sem `allowed-networks`.

**Banco** `cinegate_shortener` (usuário `cinegate_shortener`):

```sql
CREATE TABLE IF NOT EXISTS `short_links` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `code` char(12) NOT NULL,             -- the public id of the link
  `targetUrl` varchar(2048) NOT NULL,
  `createdAt` datetime NOT NULL,
  `expiresAt` datetime NOT NULL,
  `clickCount` bigint NOT NULL DEFAULT 0,
  `lastClickedAt` datetime DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_short_links_code` (`code`),
  KEY `idx_short_links_expires_at` (`expiresAt`)
);
-- + scheduled_locks (JobLock, spec 018)
```

Colunas em camelCase, como nos demais serviços. O `code` faz o papel do `publicId` (spec 025): é o único
identificador que sai do banco; o `id` não sai.

**Propriedades do SHORTENER:** `shortener.public-base-url=${SHORTENER_PUBLIC_BASE_URL:http://localhost:33001/s/}`,
`shortener.allowed-target-origins=${SHORTENER_ALLOWED_TARGET_ORIGINS:http://localhost:4200}`,
`shortener.min-ttl-seconds=60`, `shortener.max-ttl-days=30`,
`shortener.expired-redirect=${SHORTENER_EXPIRED_REDIRECT:http://localhost:4200/link-expired}`,
`shortener.purge-after-hours=24`, `shortener.purge-job.enabled=true`, `shortener.purge-job.interval-ms=3600000` e
`shortener.job-lock.*` (como o ORDER), todas com variável de ambiente.

**USERS:** `ShortLinkClient` (`RouterClient.exchangeInternal`); `users.short-link.enabled=${USERS_SHORT_LINK_ENABLED:true}`.

## Plano

1. Serviço `platform/cinegate-shortener` a partir do `cinegate-users` (POM, `config/error`, `config/router`,
   `config/correlation`, `domain/ShortCode`, `job/JobLock`, status check, `ForwardedHeadersConfig`, springdoc);
   módulo no POM raiz, `env.sh`, banco no `00-cinegate.sh`, `database.sql`.
2. Domínio e serviço: `ShortCode`, `TargetUrl` (origem permitida), `ShortLinkService` (criar, resolver, contar);
   testes unitários.
3. Controllers `ShortLinkController` (interno) e `RedirectController` (`/s/{code}`); teste de fluxo
   `ShortLinkFlowTest` (os dois controllers e o status check juntos).
4. `ExpiredLinkPurgeJob` + teste.
5. ROUTER: rotas Zuul e atalho `/s/` no filtro; testes do `run()` (sem Access-Code passa, só `GET`/`HEAD`, path
   inválido, header de correlação).
6. USERS: `ShortLinkClient`, e-mail com o link curto e recuo para o longo; testes unitários e de fluxo.
7. App: rota e tela `/link-expired`, textos no ARB, teste de widget; `flutter analyze` e `flutter test`.
8. Bruno `25 Short Links` (criar, resolver, destino recusado, vencido, `/s/` sem Access-Code, cadastro com e-mail
   contendo o link curto via Mailpit) e Postman regenerada.
9. Plataforma no ar: medir a JVM nova, verificar no navegador (link do e-mail → app confirma; link vencido → tela),
   capturas em `resources/specs/evidencias/041/`; docs (R12).

## Critérios de aceite

- [x] Testes unitários (JUnit 4 + Mockito): código (formato, alfabeto, colisão), destino (origens, esquema,
  credenciais, tamanho), validade, resolução (válido, vencido, desconhecido), contagem, job.
- [x] Testes de fluxo (MockMvc): criação `201` e erros `13000`–`13002`; `/s/{code}` → `302` com `no-store` e
  `no-referrer`, vencido/desconhecido/formato inválido → `302` para a página de expirado, `HEAD`; status check com
  todos os controllers.
- [x] ROUTER: `/s/{code}` sem Access-Code chega ao serviço; `POST /s/...` → 405; `/internal/short-links` sem
  Access-Code interno → `50011`.
- [x] USERS: e-mail com o link curto; encurtador fora → e-mail com o link longo e o cadastro segue.
- [x] App: `flutter analyze` sem avisos e `flutter test` verdes.
- [x] `./mvnw clean package` verde.
- [x] Collection Bruno completa sem falhas e Postman regenerada.

## Riscos e decisões

| Data | Decisão / risco | Motivo |
|---|---|---|
| 2026-12-09 | **D1 (aprovada)** Serviço próprio `CINEGATE-SHORTENER` (faixa 13000), e não um recurso dentro do USERS ou do MAILER | O encurtador serve a vários serviços e a links que não são de e-mail; um serviço dono, como os demais. Custo: mais uma JVM (~400 MB) |
| 2026-12-09 | **D2 (aprovada)** Link curto resolvido no ROUTER em `/s/{code}`, fora do prefixo da API | O prefixo `/huntercodexs/api/v1/cinegate` anularia o encurtamento. Em produção, um domínio curto apontando para o ROUTER (013) |
| 2026-12-09 | **D3 (aprovada)** O destino é guardado em claro, com validade obrigatória e limpeza após vencer; o código tem 12 caracteres aleatórios | O destino leva o token de confirmação (o USERS guarda só o hash). Mitiga: código imprevisível, validade igual à do token, sem rota de consulta, `no-referrer`, apagado depois. Alternativa (cifrar o destino com a chave da 016) fica no BACKLOG |
| 2026-12-09 | **D4 (aprovada)** Link de uso múltiplo até vencer | Leitores de e-mail abrem os links antes do usuário; o uso único fica na ação (`POST`) do app |
| 2026-12-09 | **D5 (aprovada)** Código vencido ou desconhecido → tela do app `/link-expired`, sem distinguir os casos | Melhor para o usuário que um erro do ROUTER, e não revela quais códigos existiram |
| 2026-12-09 | **D6 (aprovada)** Falha do encurtador não impede o e-mail: o USERS manda o link longo | O encurtador não pode virar ponto único de falha do cadastro |
| 2026-12-09 | **D7** O serviço novo não traz o Sleuth (nem `spring.sleuth.*`/`spring.zipkin.*`) | O rastreio é o correlation-id da 040, e o usuário decidiu que Sleuth e Zipkin devem sair do projeto (BACKLOG): não faz sentido levá-los a um serviço novo |
| 2026-12-09 | **D8** A criação recebe `ttlSeconds` (e não `expiresAt`) | O chamador sabe o prazo do que envia (24 h do token); o vencimento é calculado pelo relógio do SHORTENER, sem depender do relógio de outro serviço |
| 2026-12-09 | **D9** O `HEAD` não conta clique | Verificadores de link fazem `HEAD`; o clique conta só no `GET` |
| 2026-12-09 | **D10** A Bruno lê o `302` com `settings { followRedirects: false }`; o gerador da Postman traduz para `protocolProfileBehavior.followRedirects=false` | Sem isso o cliente seguiria o redirecionamento até o app e o teste não veria o `Location`. Risco: confirmar no app Bruno da máquina do usuário que a opção é respeitada (o runner da verificação a respeita) |
| 2026-12-09 | **D11** O mapeamento de recuo de `/s/**` (não é link) fica fora do Swagger (`@Hidden`) | O Swagger mostrava `/s`, `/s/` e `/s/**` como operações |
| 2026-12-09 | Origem corrigida: só RF011 + pedido do usuário | O rascunho citava o RF010 como "comunicação", mas o RF010 do planning é acessibilidade |

## Registro de execução

| Data | O que foi feito | Verificação |
|---|---|---|
| 2026-12-09 | Passos 1–4: `platform/cinegate-shortener` (domínio `ShortCode`/`TargetUrl`, `ShortLinkService`, controllers interno e `/s/{code}`, `ExpiredLinkPurgeJob` com `JobLock`, correlation-id, forwarded headers, status check), módulo no POM raiz, `env.sh`, banco no `00-cinegate.sh` e `database.sql` | `./mvnw -f platform/cinegate-shortener/pom.xml package`: 54 testes |
| 2026-12-09 | Passo 5: ROUTER com as rotas Zuul (interna, `/s/**`, Swagger) e o atalho `/s/` no `AccessControlRouterFilter` | ROUTER: 119 testes (+4: atalho sem Access-Code/status check de qualquer rede, proteções de path e de identidade, `/s` e `/short` fora do atalho, `isShortLinkPath`) |
| 2026-12-09 | Passo 6: USERS com `ShortLinkClient` (conta interna) e o e-mail de confirmação com o link curto, recuo para o longo | USERS: 98 testes (+5) |
| 2026-12-09 | Passo 7: app com a rota e a tela `/link-expired` (ARB) | `flutter analyze` sem avisos; `flutter test`: 63 testes |
| 2026-12-09 | Build completo | `./mvnw clean package`: BUILD SUCCESS, 14 módulos, 1076 testes |
| 2026-12-09 | Passo 8: Bruno `25 Short Links` (7 requisições), teste do link curto no e-mail da pasta 16, variáveis `internalClientId`/`internalClientSecret`/`internalAccessCode`, `providers` (`internalToken`, `shortCode`); gerador da Postman com o bloco `settings` | Postman regenerada (363 requisições); collection completa no ar: 363 requisições / 776 asserts, 0 falhas, sem `down -v` (a pasta 25 também passa sozinha) |
| 2026-12-09 | Passo 9: plataforma no ar com 14 JVMs (banco e usuário do SHORTENER criados no volume existente); `curl`: criação `201`, `/s/{code}` → `302` com `no-store`/`no-referrer` e `X-Correlation-Id`, `HEAD` → `302`, desconhecido/malformado → `/link-expired`, `POST /s/...` → `405`, outra origem → `13001`, `XYZ-123` na rota interna → `50011`, clique contado no banco; cadastro real pelo app com o e-mail no Mailpit trazendo `http://localhost:33001/s/...`; Swagger do SHORTENER pelo ROUTER | Capturas no Chrome (CDP): `evidencias/041/01-link-curto-confirma-o-email.png` (link do e-mail → app confirma a conta; login em seguida funcionou) e `02-link-expirado.png`. Memória: SHORTENER 345 MB, 14 JVMs 5,6 GB (`requisitos-de-hardware.md`) |
| 2026-12-09 | Passo 9 (docs): READMEs (raiz, SHORTENER, ROUTER, USERS, app), `AGENTS.md`, skill `run-local`, `ESTADO-ATUAL`, `ROADMAP`, `CASOS-DE-USO` (UC-0003 e UC-0070), `ATUALIZACOES-PENDENTES` (EL1–EL2), `BACKLOG` (domínio curto e limite de taxa, cifra do destino, links de campanha) | — |
