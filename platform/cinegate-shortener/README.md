# CINEGATE-SHORTENER

> Encurtador de links da plataforma (spec 041).

## Objetivo
Dar aos links enviados ao usuário (e-mail hoje; SMS e push no futuro) um endereço curto, resolvido pelo ROUTER:
`http://localhost:33001/s/Ab3dE6gH9jK2` → `302` para o destino. O primeiro consumidor é o e-mail de confirmação do
cadastro (USERS); a troca de e-mail e a recuperação de senha (spec 017) serão os próximos.

## Funcionalidades
- `POST /internal/short-links` com `{targetUrl, ttlSeconds}` → `201 {code, shortUrl, expiresAt}`. Só pela conta
  interna (Access-Code `SYS-INTERNAL`: o ROUTER recusa `/internal/` sem ele, `50011`). Cada chamada cria um código
  novo. A resposta não devolve o destino, e não há rota de consulta nem de listagem.
- `GET|HEAD /s/{code}` (fora do prefixo da API, público pelo ROUTER, sem Access-Code, token nem status check) →
  `302 Location: <destino>` com `Cache-Control: no-store` e `Referrer-Policy: no-referrer`. Código vencido,
  desconhecido ou fora do formato → `302` para a tela "Link expirado" do app (`shortener.expired-redirect`), sem dizer
  qual dos casos foi. O link vale várias vezes até vencer (leitores de e-mail abrem os links antes do usuário).
- Job `ExpiredLinkPurgeJob` (a cada hora, com `JobLock`): apaga os links vencidos há mais de
  `shortener.purge-after-hours` (24 h), porque o destino pode levar um token.

## Regras
- **Código:** 12 caracteres base62 (`[0-9A-Za-z]`, ~71 bits) de `SecureRandom`, único (colisão → outro sorteio). O
  código é o id público do link (spec 025); o `id` interno não sai do banco.
- **Destino:** URL absoluta `http`/`https`, sem credenciais, até 2048 caracteres, com a origem em
  `shortener.allowed-target-origins` (padrão: o app, `http://localhost:4200`). Sem redirecionamento aberto.
- **Validade:** obrigatória, de `shortener.min-ttl-seconds` (60 s) a `shortener.max-ttl-days` (30 dias).
- **LGPD:** só conta os cliques (`clickCount`, `lastClickedAt`); não guarda dono, IP nem user agent, então não entra no
  fluxo de exclusão de dados (spec 017).

## Dados e dependências
- Banco `cinegate_shortener` (usuário `cinegate_shortener`): `short_links` e `scheduled_locks`.
- Não chama nenhum serviço. Chamado por: USERS (e-mail de confirmação), via ROUTER.
- Sem Sleuth/Zipkin: o rastreio é o correlation-id da spec 040.

## Erros
Faixa `13000`–`13099`: `13000` corpo inválido, `13001` destino inválido ou de origem não permitida, `13002` validade
fora do intervalo, `13003` nenhum código único gerado (500).

## Testes
54 testes: domínio (`ShortCode`, `TargetUrl`), serviço, fluxo HTTP (criação, redirecionamento, `HEAD`, erros e status
check com todos os controllers), job e `JobLock`, correlation-id e forwarded headers. Collection Bruno: pasta
`25 Short Links`.

## Pontos de atenção
- O destino fica em claro no banco até ser apagado (decisão D3 da spec 041); por isso a validade é obrigatória e
  curta para links com token.
- Sem limitação de taxa no `/s/` (tentativas de adivinhar códigos): fica com a segurança da borda (spec 013).
- Em produção, o `shortener.public-base-url` aponta para um domínio curto próprio servido pelo ROUTER (spec 013).
