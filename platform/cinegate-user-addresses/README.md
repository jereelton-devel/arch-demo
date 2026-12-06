# CINEGATE-USER-ADDRESSES

> Endereços dos usuários, completados a partir do CEP.

## Objetivo
Guardar os endereços de cada usuário sem pedir rua, bairro e cidade: o cliente informa CEP, número e complemento e o
serviço completa o resto pelo POSTAL-CODE.

## Funcionalidades
- `POST /addresses` com `{userId, postalCode, number, complement}`: confere o usuário no USERS, busca o endereço no
  POSTAL-CODE (com o `rulesCode` configurado) e grava.
- `GET /addresses[?userId=]`, `GET /addresses/{id}`, `DELETE /addresses/{id}`.

## Dados e dependências
- Banco `cinegate_user_addresses`: `user_addresses` (`userId` sem FK: cada serviço tem seu banco).
- Chama (via ROUTER): USERS e POSTAL-CODE. Chamado por: operador e USERS (cadastro do cliente final).
- Ids públicos (spec 025): `{id}` e `id` são o `publicId` (UUID) do endereço; `userId` é o id público do usuário (`char(36)`).

## Erros
Faixa `3000`–`3099`.

## Testes
17 testes (serviço e fluxo).

## Pontos de atenção
- Endereços ficam órfãos quando o usuário é removido (reservado para a spec 017).
- Hoje o endereço só serve ao cadastro. Pode ganhar uso com a geolocalização (cinemas próximos, RF020) e com a nota
  fiscal, se o endereço do comprador passar a ser exigido.
