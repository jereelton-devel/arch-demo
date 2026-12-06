# CINEGATE-POSTAL-CODE

> Consulta de endereço por CEP (ViaCEP), com cache local e modo síncrono ou assíncrono (webhook).

## Objetivo
Completar endereços a partir do CEP para o cadastro (USER-ADDRESSES, conta do cliente final), sem depender do ViaCEP
a cada consulta.

## Funcionalidades
- `POST /huntercodexs/api/v1/cinegate/address` com `{rulesCode, postalCode, webhook?}`:
  - confere o `rulesCode` no RULES (`serviceId = CINEGATE-POSTAL-CODE`);
  - procura no cache (tabela local) e, se não achar, consulta o ViaCEP e grava;
  - sem `webhook`: responde o endereço (200); com `webhook`: responde 202 e envia o resultado por `POST` à URL.
- Proteção contra SSRF no webhook: só http/https e, com `WEBHOOK_BLOCK_PRIVATE_NETWORK=true`, bloqueia rede
  privada/loopback.
- Swagger pelo ROUTER: `http://localhost:33001/huntercodexs/api/v1/cinegate/docs/cinegate-postal-code/swagger-ui`
  (`/api-docs/cinegate-postal-code`).

## Dados e dependências
- Banco `cinegate_postal_code`: `address_service_demo` (cache, colunas com os nomes do ViaCEP).
- Chama: RULES (via ROUTER) e o ViaCEP (externo). Chamado por USER-ADDRESSES (e, por ele, pelo cadastro do USERS).

## Erros
Formato legado `CodexsResponserException` / `CodexsResponserSettings` (sem a faixa `errorCode` dos serviços novos).

## Testes
40 testes (sync, async, cache, validação do webhook, status check).

## Pontos de atenção
- Formato de resposta legado e campos em português do ViaCEP (`logradouro`, `bairro`...) no contrato: renomear é
  item do BACKLOG ("Renomear identificadores de contrato em português").
- `WEBHOOK_BLOCK_PRIVATE_NETWORK` vem `false` por padrão (demonstração local); deve ser `true` em qualquer ambiente real.
- O nome da tabela (`address_service_demo`) é herança da demonstração original.
