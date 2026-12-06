# Análise 0002 — Projeto como um todo e ordem proposta das specs

Data: 2026-12-06. Base: os READMEs dos 13 serviços (`platform/cinegate-*/README.md`), a
[análise 0001](analise-0001.md) (negócio × plataforma), as decisões do usuário de 2026-12-06 (cobrança) e o
`resources/specs/ROADMAP.md`. **Proposta para decisão:** o ROADMAP não foi alterado e nenhum número foi reservado.
Esta análise substitui a proposta de ordem da análise 0001 (§3).

## 1. Onde o projeto está

| Item | Situação |
|---|---|
| Serviços | 13 (2 de infraestrutura, 3 núcleo legados, 3 de usuários, 1 de integração, 3 de vendas, 1 simulador externo) |
| Fluxo de negócio pronto | cadastro e login do cliente final, compra em tempo real com reserva no parceiro, cartão/PIX, nota, ingressos por e-mail, eventos do parceiro, estorno, CPF na nota (LGPD) |
| Qualidade | 631 testes unitários e de fluxo (sem banco/rede), Bruno 135 requisições / 247 asserts sem falhas, CI |
| Stack | congelada (Java 8, Boot 2.0.1, Zuul, OAuth2 legado) até o bloco 1 do ROADMAP terminar (portão) |
| Specs concluídas | 000–003, 015, 016, 019, 020, 021 |

### Pontos fortes
- Fronteiras claras: um banco por serviço, sem FK entre serviços, tudo pelo ROUTER, provedores externos atrás de
  interfaces (`PartnerConnector`, `PaymentGateway`, `InvoiceIssuer`).
- Integração com parceiro bidirecional e segura (HMAC, anti-replay, deduplicação, Access-Code por parceiro).
- Domínio de vendas modelado com value objects, transições de estado e idempotência; boa rede de testes.
- LGPD considerada desde o desenho (cliente da plataforma, CPF mascarado/cifrado, registro de acesso).

### Fragilidades transversais (dos READMEs)
| Tema | Onde | Destino |
|---|---|---|
| Cobrança do ingresso feita pela plataforma (contraria a decisão de 2026-12-06) | ORDER, PAYMENT, INVOICE, PARTNER-INTEGRATION, simulador | nova spec (§3, passo 1) |
| Pós-venda incompleto (estorno sem cancelar nota, pago sem nota, falhas do MAILER sem registro) | ORDER, INVOICE, MAILER | 018 (revista) |
| Jobs `@Scheduled` sem bloqueio entre réplicas (5 jobs) | ORDER, PAYMENT, PARTNER-INTEGRATION, simulador | 018 |
| Textos do cliente fixos no Java em pt-BR | USERS, ORDER, INVOICE | nova spec "Idioma do cliente" |
| ORDER acoplado a 5 serviços por chamada síncrona | ORDER | BACKLOG (mensageria); não bloqueia o negócio |
| Conta do cliente sem autoatendimento (senha, e-mail, exclusão) e dados órfãos | USERS, USER-ADDRESSES | 017 |
| Catálogo inexistente; filme é texto livre do parceiro | — | 008 |
| Parceiro criado por seed; sem autocadastro nem hierarquia parceiro → cinemas → salas | PARTNER-INTEGRATION | nova spec (onboarding) |
| Sem faturamento nem cobrança da plataforma | — | novas specs |
| Segurança: secrets reversíveis, operador sem bloqueio, papéis não aplicados, token opaco | AUTHORIZATOR, ROUTER | BACKLOG, 006, 013 |
| Legados com contrato próprio (RULES, POSTAL-CODE, erros do ROUTER) | núcleo | manter; revisar o RULES com os planos (§4) |

## 2. Critérios usados para ordenar

1. **Negócio antes da técnica** e o **portão** (decisões de 2026-12-04): o bloco 2 continua depois.
2. **Corrigir o fluxo que já existe antes de construir em cima dele:** a cobrança pelo parceiro muda o pagamento, e
   tudo o que vem depois (ingresso com QR, check-in, medição da taxa) depende de "pago informado pelo parceiro".
3. **Não fazer trabalho que outra spec desfaz:** a 018 fica para depois da cobrança pelo parceiro (023), porque metade dela
   (estorno na adquirente) deixa de existir.
4. **Infraestrutura de conteúdo antes do conteúdo:** o idioma do cliente vem antes do ingresso com QR/PDF, para o
   ingresso já nascer em recursos por idioma.
5. **Dependências de dados:** o faturamento precisa de plano (onboarding), de recursos premium (relatórios) e de fatos
   de venda confiáveis (cobrança pelo parceiro + check-in).

## 3. Ordem proposta

Números novos a partir de **023** (a 022 ficou com a spec de testes de cenário, decidida depois desta análise), só como proposta.
**Nota de 2026-12-06:** os números propostos abaixo ficaram desatualizados: a 023 foi usada pelo CEP somente síncrono e a
024 foi reservada para o serviço de auditoria (CINEGATE-AUDIT). As specs novas desta tabela recebem números ao serem
reservadas no ROADMAP.

### Bloco 1 — Negócio e funcionamento

| Ordem | Nº | Spec | Objetivo | Depende de |
|---|---|---|---|---|
| 0 | **022** | Testes de cenário, falhas do parceiro, concorrência e tempo ([spec](../specs/022-testes-de-cenario-e-integracao.md), concluída) | Jornadas dos casos de uso, simulador com falhas e tempo controlável; collection repetível sem `down -v` | 003, 015, 016 |
| 1 | **023** (nova) | Cobrança do ingresso pelo parceiro | O ORDER pede a cobrança ao parceiro (`PartnerConnector.requestCharge`), o cliente paga no ambiente do parceiro, o status chega por evento HMAC + reconciliação; estorno pedido ao parceiro; simulador com checkout/PIX simulados; PAYMENT fora do fluxo padrão (mantido para a opção futura). Bruno 09/10/13/14 refeitas | 003, 016 |
| 2 | 018 (revista) | Consistência do pós-venda | O que sobra depois da 023: MAILER grava `FAILED` em toda falha, nota x estorno conforme a decisão sobre quem emite a nota, reemissão de nota de pedido pago, **bloqueio distribuído dos jobs** | 023 |
| 3 | 017 | Autoatendimento da conta e direitos do titular | Recuperação/troca de senha, troca de e-mail, histórico, exportação e exclusão (LGPD), limpeza de órfãos | 015, 016 |
| 4 | **024** (nova) | Idioma do cliente (i18n) | Idioma preferido na conta, textos do cliente em recursos por idioma (e-mails, termo, descrição da nota), padrão pt-BR | 017 (dados da conta) |
| 5 | 008 (ampliada) | Catálogo e modelo de integração do parceiro | **Decisões primeiro:** modelo híbrido (`connectorType=PLATFORM`) e hierarquia parceiro → cinemas → salas. Depois: catálogo canônico de filmes, vínculo das sessões dos parceiros ao catálogo, consulta "filme → cinemas → sessões" | 003 |
| 6 | 009 (ampliada) | Salas, sessões e disponibilidade hospedadas | Gestão na plataforma para parceiros sem sistema (conector `PLATFORM`): salas, mapa de assentos, sessões, tipos de ingresso | 008 |
| 7 | **025** (nova) | Ingresso com QR e check-in | QR (e PDF imprimível) no idioma do cliente; `POST /partners/me/tickets/{code}/check-in` sem dado pessoal; estados do ingresso (`ISSUED → USED`, `CANCELED`); opcional: QR assinado para validação sem rede e verificação do titular (BACKLOG) | 023, 024 |
| 8 | **026** (nova) | Onboarding do parceiro | Autocadastro (dados do cinema, cinemas e salas, escolha da integração e do plano), aprovação pela plataforma, emissão e rotação das credenciais (client OAuth2, Access-Code, API key, segredo HMAC) | 008, 009 |
| 9 | 010 | Promoções e cupons | Cupons no pedido; definir quem paga o desconto (se for a plataforma, vira crédito na fatura) | 008 |
| 10 | 011 | Relatórios | Vendas, ocupação e desempenho por parceiro; passa a ser recurso de plano/premium | 008, 009, 025 |
| 11 | **027** (nova) | Planos e faturamento | Planos e recursos premium, assinatura do parceiro, **medição** (mensalidade + taxa por ingresso + premium) e fechamento da fatura; nota da plataforma ao parceiro | 023, 026, 011 |
| 12 | **028** (nova) | Cobrança da fatura | Emissão da cobrança, vencimento (prazo do parceiro), baixa do pagamento, inadimplência (bloqueio de premium/vendas) | 027 |
| 13 | 014 | Frontend do cliente final | Jornada "filme primeiro", conta, compra, ingresso com QR | 008, 009, 017, 024, 025 |
| 14 | **029** (nova) | Portal do parceiro | Frontend do parceiro: onboarding, catálogo/sessões hospedadas, check-in, relatórios, fatura | 026, 027, 011 |

### Bloco 2 — Técnica (sem mudança)
004 → 006 → 013 → 005 → 007 → 012, como no ROADMAP.

### Fora da ordem (BACKLOG)
- **Pagamento pela plataforma** (opção do parceiro sem sistema de pagamento): depois da 028, porque exige repasse,
  conciliação e regras de facilitador de pagamento. **Ressalva importante:** até ela existir, o parceiro sem sistema
  próprio (conector `PLATFORM`, 009) precisa de um meio de cobrança dele integrado à plataforma.
- Boleto, "filmes online", renomear identificadores de contrato em português, mensageria, gateway de parceiros.

## 4. Riscos e alternativas

- **Bloco 1 quase dobra** (de 7 para 14 specs) antes do portão: mais código em Java 8/Boot 2.0.1 para a 004 migrar, e a
  stack fora de suporte por mais tempo. Alternativa a considerar: aplicar o portão a um "MVP de negócio" (passos 1–8,
  que fecham a operação ponta a ponta com parceiro, ingresso e check-in) e intercalar a 004 antes do faturamento (passos
  11–12, que trazem serviços novos). Decisão do usuário; esta análise mantém o portão como está.
- **023 (cobrança pelo parceiro) é a spec mais arriscada:** reescreve o pagamento do ORDER e quatro pastas da Bruno. Mitigação: manter os
  estados do pedido e o contrato externo do ORDER o mais estável possível, e fazer em fases (conector + simulador →
  ORDER → reconciliação/estorno).
- **Parceiro sem sistema (009) sem meio de cobrança:** o modo hospedado só fica útil de verdade com o pagamento pela
  plataforma ou com a integração da conta do parceiro num provedor de pagamento. Se isso não for resolvido, a 009 pode
  descer na ordem.
- **RULES:** com planos e recursos premium (027), a liberação por `rulesCode` pode virar redundante; decidir na 027 se
  o RULES é absorvido, mantido ou aposentado.
- **Frontend tarde (013–14):** a validação com usuários reais demora. Alternativa: um protótipo do app só sobre os
  contratos existentes, sem esperar o catálogo; não recomendo antes da 008.

## 5. Decisões pedidas ao usuário

1. ~~Aprovar a ordem do §3 e reservar os números no ROADMAP?~~ **Aprovado (2026-12-06):** ordem do §3 com números renumerados (026 cobrança pelo parceiro, 027 i18n, 028 ingresso/comprovante/check-in, 029 onboarding, 030 planos e faturamento, 031 cobrança da fatura, 032 portal do parceiro; 024 = CINEGATE-AUDIT antes da 017). Ver ROADMAP.
2. ~~Antes de escrever a 023, os pontos em aberto da L6~~ **Decidido (2026-12-06), ver spec 026 (D1–D5):** os pontos em aberto da L6 (análise 0001): como o parceiro sem sistema cobra; quem emite a
   nota do ingresso (plataforma ou parceiro); ajuste da regra de LGPD para o checkout do parceiro; prazo da cobrança x
   reserva de 10 min; pagamento aprovado após a reserva expirar.
3. Pendências da análise 0001 (§4): terminologia, modelo híbrido, "filmes online"/boleto no BACKLOG, check-in com ou
   sem QR assinado.
4. ~~Manter o portão como está ou aplicar a alternativa do "MVP de negócio" (§4)?~~ **Decidido (2026-12-06):** portão mantido.
