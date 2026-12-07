# CINEGATE-POSTAL-CODE

> Consulta de endereço por CEP (ViaCEP), com cache local. Sempre síncrona: a consulta é "bate e volta" (spec 023).

## Objetivo
Completar endereços a partir do CEP para o cadastro (USER-ADDRESSES, conta do cliente final), sem depender do ViaCEP
a cada consulta.

## Funcionalidades
- `POST /huntercodexs/api/v1/cinegate/address` com `{rulesCode, postalCode}`:
  - confere o `rulesCode` no RULES (`serviceId = CINEGATE-POSTAL-CODE`);
  - procura no cache (tabela local) e, se não achar, consulta o ViaCEP e grava;
  - responde o endereço na mesma requisição (200). O modo assíncrono com `webhook` do modelo original foi removido
    (spec 023); um campo `webhook` enviado por um chamador antigo é ignorado.
- Swagger pelo ROUTER: `http://localhost:33001/huntercodexs/api/v1/cinegate/docs/cinegate-postal-code/swagger-ui`
  (`/api-docs/cinegate-postal-code`).

## Dados e dependências
- Banco `cinegate_postal_code`: `address_service_demo` (cache, colunas com os nomes do ViaCEP).
- Chama: RULES (via ROUTER) e o ViaCEP (externo). Chamado por USER-ADDRESSES (e, por ele, pelo cadastro do USERS).

## Erros
Formato legado `CodexsResponserException` / `CodexsResponserSettings` (sem a faixa `errorCode` dos serviços novos).

## Testes
29 testes (consulta, cache, RULES, campo `webhook` ignorado, validação, status check).

## Pontos de atenção
- Chamado também pelo navegador, sem login: o app do cliente consulta o CEP no cadastro com o token anônimo do
  `APP-WEB` (spec 014, D3), e o RULES é chamado com esse mesmo token e Access-Code. O `@CrossOrigin` do
  `AddressController` é legado: o CORS é do ROUTER, que descarta esse header (remoção no BACKLOG).
- Formato de resposta legado e campos em português do ViaCEP (`logradouro`, `bairro`...) no contrato: renomear é
  item do BACKLOG ("Renomear identificadores de contrato em português").
- O nome da tabela (`address_service_demo`) é herança da demonstração original.
