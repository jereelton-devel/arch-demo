# NNN — Título

- **Status:** rascunho
- **Data:** AAAA-MM-DD
- **Origem:** RFxxx / IMPLxxx (planning-0001) ou "melhoria técnica"
- **Serviços afetados:** SERVICE-...
- **Depende de:** specs NNN (ou "nenhuma")

## Contexto

Por que a mudança é necessária, qual problema resolve e o resultado esperado.

## Escopo

- Dentro:
- Fora (vai para `BACKLOG.md` se for relevante):

## Requisitos

- [ ] R1 —
- [ ] R2 —

## Contratos

- Endpoints (paths completos sob `/huntercodexs/api/v1/cinegate/<recurso>`; recurso novo = rota Zuul nova), métodos, headers (`Access-Code`,
  `Authorization: Bearer`), corpo de requisição/resposta e códigos de erro (`{"errorCode", "message"}`, faixa do
  serviço).
- Rotas Zuul no CINEGATE-ROUTER (`zuul.routes.*`), `allowedRoutes`/`partnerCode` se houver Access-Code novo.
- Banco: tabelas/colunas (`database.sql`), propriedades novas (`${VAR:default}`).

## Plano

Passos pequenos, cada um compilável e testável isoladamente.

1.
2.

## Critérios de aceite

- [ ] Testes unitários (JUnit 4 + Mockito) para regras de domínio e services.
- [ ] Testes de fluxo (MockMvc + clients/gateways mockados) cobrindo caminho feliz e erros de contrato.
- [ ] `./mvnw clean package` verde.
- [ ] Collection Bruno atualizada e Postman regenerada (`generate-collections.py`), se o contrato HTTP mudou.

## Riscos e decisões

| Data | Decisão / risco | Motivo |
|---|---|---|

## Registro de execução

| Data | O que foi feito | Verificação |
|---|---|---|
