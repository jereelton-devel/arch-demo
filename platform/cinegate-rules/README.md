# CINEGATE-RULES

> Liberação de uso de um serviço por código de regra (`rulesCode`).

## Objetivo
Dizer se um consumidor pode usar um serviço: cada par `serviceId` + `rulesCode` tem uma regra e uma configuração,
ativas ou não. Hoje só o POSTAL-CODE usa (o USER-ADDRESSES envia o `rulesCode` ao consultar o CEP).

## Funcionalidades
- `POST /huntercodexs/api/v1/cinegate/check-rules` com `{serviceId, rulesCode}` → `{status, message}`
  (`Rules OK` / `Rules NOK` / `Rules Exception`). Regra ou configuração ausente ou inativa = não liberado.

## Dados e dependências
- Banco `cinegate_rules`: `rules`, `rules_settings`. Seed: `serviceId = CINEGATE-POSTAL-CODE`, `rulesCode = XYZ12345`.
- Não chama outros serviços; é chamado pelo POSTAL-CODE (via ROUTER).

## Testes
12 testes (serviço e fluxo, incluindo status check).

## Pontos de atenção
- Serviço legado da demonstração original, com contrato próprio (sem `errorCode`) e uso restrito a um caso.
- Não há CRUD de regras: elas vêm do seed. Se a ideia de "planos e recursos premium" (análise de negócio, L7) evoluir,
  avaliar se a liberação por regra deve migrar para esse modelo.
