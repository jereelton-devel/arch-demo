# 023 — CEP somente síncrono (remoção do webhook do POSTAL-CODE)

- **Status:** concluída
- **Data:** 2026-12-06
- **Origem:** melhoria técnica (pedido do usuário em 2026-12-06: "o CEP não precisa de um webhook, pois todas as
  chamadas devem ser síncronas; no modelo original era apenas um exemplo"; "o serviço de CEP não faz sentido usar
  webhook, uma vez que ele sempre será bate e volta")
- **Serviços afetados:** CINEGATE-POSTAL-CODE (contrato e código); CINEGATE-USER-ADDRESSES (DTO do client, sem mudança
  de comportamento); collection Bruno/Postman; documentação
- **Depende de:** nenhuma

## Contexto

O `POST /huntercodexs/api/v1/cinegate/address` aceita um campo opcional `webhook`. Sem ele, responde o endereço na hora
(200). Com ele, responde 202 com corpo vazio, faz a busca em segundo plano (`@Async`) e envia o resultado por `POST`
para a URL informada. O modo assíncrono veio do modelo original como exemplo e trouxe custo próprio:

- validação contra SSRF (`WebhookValidator`, `service.webhook.block-private-network`, padrão `false` na demonstração);
- erros da busca assíncrona que só aparecem no log, porque o chamador já recebeu 202;
- `@EnableAsync`, `AsyncService` e o código de erro `SERVICE_ERROR_WEBHOOK_INVALID`.

Nenhum serviço usa o modo assíncrono: o USER-ADDRESSES (único chamador, que também atende o cadastro do USERS) sempre
envia `webhook` vazio. Só a pasta Bruno `02` tem uma requisição assíncrona de exemplo. A consulta de CEP é sempre
"bate e volta".

Resultado esperado: o POSTAL-CODE só responde de forma síncrona, sem webhook, sem chamada de saída para URL do
chamador e sem a superfície de SSRF. Os **webhooks do parceiro** (`/partners/events`, HMAC) não mudam.

## Escopo

- Dentro:
  - remover o modo assíncrono do POSTAL-CODE: campo `webhook` do `AddressRequestDto`, `AsyncService`,
    `WebhookValidator`, `@EnableAsync`, `AddressResponseMapper.mapperInitialResponseDto`, o erro
    `SERVICE_ERROR_WEBHOOK_INVALID` e a propriedade `service.webhook.block-private-network`;
  - remover o campo `webhook` do `CepRequestDto` do USER-ADDRESSES (hoje sempre vazio);
  - testes: remover os do modo assíncrono e acrescentar o que documenta D1;
  - Bruno: remover `02 CEP/Address (async webhook)` e o campo `webhook` de `Address (sync)`; Postman regenerada;
  - documentação: README do serviço e da raiz, baseline 000, matriz de casos de uso (NU3), ESTADO-ATUAL.
- Fora:
  - webhooks/eventos do parceiro (spec 003): sem mudança;
  - formato legado de erro (`CodexsResponser*`) e campos do ViaCEP em português (BACKLOG, itens existentes);
  - cache, RULES e o restante do contrato síncrono: ficam iguais.

## Requisitos

- [x] R1 — `POST /address` responde sempre de forma síncrona: 200 com o endereço, ou o erro de hoje (400, 401, 404,
  406, 500). Nunca 202 e nunca chamada a uma URL do chamador.
- [x] R2 — Campo `webhook` enviado por um chamador antigo: ignorado (D1), resposta síncrona 200.
- [x] R3 — Código do modo assíncrono removido (lista do escopo), sem código morto nem propriedade órfã; o
  `application.properties` (CRLF) preserva o final de linha.
- [x] R4 — USER-ADDRESSES sem o campo `webhook` no client; o cadastro de endereço e o do cliente final continuam iguais.
- [x] R5 — Bruno e Postman sem o modo assíncrono; documentação atualizada.

## Contratos

- `POST /huntercodexs/api/v1/cinegate/address` (`Access-Code`, `Authorization: Bearer`), rota Zuul sem mudança:
  - requisição: `{"rulesCode": "XYZ12345", "postalCode": "12090002"}` (o campo `webhook` deixa de existir; se vier, é
    ignorado);
  - resposta: 200 com o endereço (campos do ViaCEP, como hoje); a resposta 202 deixa de existir;
  - erros: os mesmos de hoje, menos o de webhook inválido (`SERVICE_ERROR_WEBHOOK_INVALID`, 400).
- Propriedade removida: `service.webhook.block-private-network` (`WEBHOOK_BLOCK_PRIVATE_NETWORK`).
- Banco: sem mudança.

## Plano

1. POSTAL-CODE: remover o modo assíncrono (`AddressService` chama só o `SyncService`), as classes e a propriedade;
   ajustar Swagger.
2. Testes do POSTAL-CODE: remover `AsyncServiceTest`, `WebhookValidatorTest` e os testes de webhook do
   `AddressFlowTest`; acrescentar o teste do R2.
3. USER-ADDRESSES: remover `webhook` do `CepRequestDto` e ajustar o teste que o verifica.
4. Bruno: remover a requisição assíncrona e o campo `webhook`; `generate-collections.py`.
5. Documentação e verificação final (`./mvnw clean package`, Bruno completa com a plataforma no ar).

## Critérios de aceite

- [x] Teste de fluxo: requisição com `webhook` → 200 síncrono, sem chamada a URL; requisição sem `webhook` → 200.
- [x] Nenhuma referência a `webhook`/`@Async` no código do POSTAL-CODE e do USER-ADDRESSES (`grep`).
- [x] `./mvnw clean package` verde (números no registro).
- [x] Bruno 01–20 completa sem falhas, com o POSTAL-CODE e o USER-ADDRESSES reiniciados; Postman regenerada.

## Riscos e decisões

| Data | Decisão / risco | Motivo |
|---|---|---|
| 2026-12-06 | D1 (decisão do usuário) — campo `webhook` enviado por um chamador é **ignorado**: resposta 200 síncrona | não quebra nenhum chamador; o Jackson do Spring Boot já ignora campos desconhecidos |
| 2026-12-06 | Webhooks do parceiro mantidos (decisão do usuário: "mantida onde estiver") | só o CEP é bate e volta |
| 2026-12-06 | Contrato HTTP muda (sai o 202) sem versão nova da API | o modo assíncrono não tem chamador além da pasta Bruno de exemplo |

## Registro de execução

| Data | O que foi feito | Verificação |
|---|---|---|
| 2026-12-06 | Spec escrita (rascunho), com levantamento do código | — |
| 2026-12-06 | Aprovada pelo usuário com D1 = ignorar o campo | — |
| 2026-12-06 | POSTAL-CODE: `AsyncService`, `WebhookValidator`, `@EnableAsync`, `mapperInitialResponseDto`, erro 130 (`SERVICE_ERROR_WEBHOOK_INVALID`) e a propriedade `service.webhook.block-private-network` removidos; campo `webhook` fora do `AddressRequestDto` (ignorado pelo Jackson se vier). Testes: saem `AsyncServiceTest` (3), `WebhookValidatorTest` (6) e 3 testes de webhook do `AddressFlowTest`; entra `webhookFieldOfAnOldCallerIsIgnoredAndTheAnswerIsSynchronous` (URLs pública, loopback, inválida e vazia → 200, nenhuma chamada além de RULES e ViaCEP) | `./mvnw -pl platform/cinegate-postal-code test`: 29 testes (eram 40) |
| 2026-12-06 | USER-ADDRESSES: `webhook` fora do `CepRequestDto` e do `CepClient`; assert removido do `UserAddressFlowTest` | 17 testes verdes |
| 2026-12-06 | Bruno: `02 CEP/Address (async webhook)` removida, `webhook` fora de `Address (sync)`; Postman regenerada. Docs: READMEs (raiz e serviço; variável `WEBHOOK_BLOCK_PRIVATE_NETWORK` removida da tabela), AGENTS, baseline 000, ESTADO-ATUAL, matriz (NU3), ROADMAP; diagrama: item C1 em `ATUALIZACOES-PENDENTES.md` | `./mvnw -o clean package`: BUILD SUCCESS, **659 testes** (670 − 12 + 1); POSTAL-CODE e USER-ADDRESSES reiniciados, Bruno 01–20 sem `down -v`: **250 requisições / 464 asserts / 0 falhas** (a contagem inclui o `03 Rules/Check Token.bru` novo do usuário, ainda não commitado) |
