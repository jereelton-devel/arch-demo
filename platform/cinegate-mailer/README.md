# CINEGATE-MAILER

> Envio de e-mails aos usuários e histórico das mensagens.

## Objetivo
Centralizar o envio de e-mail: os outros serviços informam o usuário, o assunto e o texto, e o MAILER resolve o
endereço, envia por SMTP e guarda o histórico.

## Funcionalidades
- `POST /messages` com `{userId, subject, body, recipient?}`: busca o e-mail do usuário no USERS, envia por SMTP
  (local: Mailpit, UI em `http://localhost:8025`) e grava a mensagem como `SENT` ou `FAILED`. `recipient` (spec 017):
  `ACCOUNT_EMAIL` (padrão) ou `PENDING_EMAIL`, o e-mail novo aguardando confirmação, também lido no USERS (sem
  pendente: `4005`). Quem chama nunca informa um endereço.
- `GET /messages[?userId=]` e `GET /messages/{id}`: histórico.
- Usado para: validação de e-mail, recuperação de senha e troca de e-mail (USERS), ingressos, pedido cancelado e sessão cancelada (ORDER).

## Dados e dependências
- Banco `cinegate_mailer`: `messages`.
- Chama: USERS (via ROUTER) e o servidor SMTP. Chamado por: USERS, ORDER e operador.
- Ids públicos (spec 025): `{id}` e `id` são o `publicId` (UUID) da mensagem; `userId` é o id público do usuário (`char(36)`).

## Erros
Faixa `4000`–`4099` (`4004` em falha de envio, `4005` sem e-mail pendente).

## Testes
31 testes (`JavaMailSender` mockado).

## Pontos de atenção
- Toda falha no envio (não só `MailException`) grava a mensagem `FAILED` com o motivo e responde `502`/`4004`
  (spec 018). Não há reenvio pelo operador nem chave de idempotência (BACKLOG).
- Só texto puro e envio síncrono; sem templates nem idioma do cliente (o texto vem pronto de quem chama; item
  "Idioma do cliente"). Um ingresso com QR/PDF (análise de negócio, L1) vai exigir anexo ou HTML.
- Sem fila/reenvio: se o SMTP estiver fora, o chamador decide o que fazer (mensageria está no BACKLOG).
