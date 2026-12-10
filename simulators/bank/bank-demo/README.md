# bank-demo — app do banco simulado do cliente "Banco Demo" (specs 042 e 043)

App web (Angular) do **banco do cliente**, um terceiro apartado da plataforma CineGate e do cinema. Fala só com o
BANK-SIMULATOR (`simulators/bank/bank-simulator`, porta 33020), nunca com o ROUTER nem com o simulador do cinema.
Identidade própria de banco (índigo, dinheiro em verde e vermelho), diferente do app CineGate e do Cine Demo, e uma
faixa fixa avisando que é **banco simulado, sem dinheiro real**.

Telas:
- **Entrar** (`/login`): agência, conta e senha (contas de demonstração no README do BANK-SIMULATOR: `0001` /
  `12345-6` ou `65432-1`, senha `123456`). Sessão de 30 min no `sessionStorage` da aba; ao vencer, volta ao login.
- **Início** (`/`): titular, saldo, últimas movimentações e "Saldo de demonstração" (até R$ 1.000,00 por vez).
- **Pagar com Pix** (`/pix`): colar o copia e cola mostrado no app CineGate → conferir recebedor (o cinema), valor,
  descrição e prazo → senha → comprovante com o identificador E2E. Uma `Idempotency-Key` por tela de confirmação:
  repetir o envio não paga duas vezes. Resultado: enviado, em processamento (o banco ainda avisa o cinema) ou
  devolvido (com o motivo).
- **Cartão** (`/card`, spec 043): gerar o cartão de débito virtual com a senha (número, validade e CVV aparecem uma
  única vez, com "Copiar número"; o banco guarda só os hashes), cartão mascarado (`•••• 1234`), bloquear e
  desbloquear com a senha, gerar outro (o atual deixa de funcionar). É o cartão digitado no checkout do cinema quando o
  cliente escolhe "Cartão de débito".
- **Extrato** (`/statement`): paginado, mais recente primeiro; inclui "Compra no débito" (saída) e "Estorno no débito"
  (entrada).

## Subir

```bash
resources/support/scripts/start-app.sh bank-demo     # container bank-demo (nginx) em http://localhost:4400
resources/support/scripts/start-app.sh --stop bank-demo
```

Use a porta **4400**: é a origem liberada no CORS do banco (`bank.cors.allowed-origins`). O endereço do banco está em
`src/environments/environment.ts` (compilado no build).

## Desenvolver e testar

```bash
cd simulators/bank/bank-demo
PATH=~/.node/bin:$PATH npm ci
PATH=~/.node/bin:$PATH npm start      # ng serve em http://localhost:4400
PATH=~/.node/bin:$PATH npm test       # Vitest + jsdom, sem rede
PATH=~/.node/bin:$PATH npx ng build   # build estrito
```

Testes: domínio (`format`: dinheiro, datas, valor digitado, chave de idempotência), textos (`i18n`), API e sessão com
`HttpTestingController` (token, sessão vencida, guarda das rotas) e telas com a API falsa (`screens.spec.ts`: login,
início e depósito, PIX do código ao comprovante, devolução, extrato). No CI: job `frontend-bank-demo`.

## Estrutura

```
src/app/
  api/       bank-api (rotas do banco), session-store e session (token, interceptor, guarda), api-error
  domain/    format (dinheiro, datas UTC, valor digitado, Idempotency-Key)
  i18n/      pt-BR.json (todos os textos) e o pipe t
  ui/        login, home, pix, statement, entry-list, pipes
  models.ts  contrato do BANK-SIMULATOR
```

## Pontos de atenção

- Textos só no `pt-BR.json`, nunca fixos nos componentes.
- O banco manda `LocalDateTime` em UTC sem zona: o app lê como UTC (`parseUtc`) e mostra no fuso do navegador.
- Não é um frontend da plataforma: não chama o ROUTER nem usa Access-Code (a regra "frontends da plataforma em
  Flutter" não se aplica; Angular é a escolha para os simuladores de terceiros).
