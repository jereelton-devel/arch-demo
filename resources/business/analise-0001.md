# Análise 0001 — `cinegate.md` × planning, specs e plataforma atual

Data: 2026-12-06. Fonte analisada: [`cinegate.md`](cinegate.md) (documento de negócio do usuário). Comparado com
`resources/planning/planning-0001.md`, `resources/specs/ROADMAP.md`, `BACKLOG.md` e o código atual (specs 000–003,
015, 016, 019, 020). Nada foi implementado; as propostas abaixo dependem de decisão do usuário.

## 0. Terminologia (conflito a resolver primeiro)

| `cinegate.md` | Projeto (AGENTS, specs, código) |
|---|---|
| **cliente** = dono de cinema | **parceiro** (`partner`, PARTNER-INTEGRATION) |
| **usuário** = quem compra o ingresso | **cliente final** (`customer`, spec 015) |

Proposta: manter os termos do projeto (já estão no código, nos códigos de erro, nos Access-Codes e na LGPD da 016) e
registrar o glossário no `cinegate.md` ou no AGENTS. Abaixo uso os termos do projeto.

## 1. O que o documento pede e a plataforma já faz

| Pedido do documento | Onde já existe |
|---|---|
| Cadastro do cliente final com validação de e-mail e senha; login | spec 015 (`P/accounts/sign-up`, `verification`, OAuth2 `password`, BCrypt + bloqueio por tentativas) |
| Desistir da compra e manter a conta (e o login) | comportamento atual: a conta não depende do pedido; reserva expira em 10 min e libera os assentos |
| Garantir que o assento não seja vendido duas vezes | reserva imediata no sistema do parceiro + expiração de 10 min + confirmação/liberação (spec 003) |
| Mapa de assentos com PcD | assentos `WHEELCHAIR`/`COMPANION` e tipos `INTEIRA`, `MEIA_ESTUDANTE`, `MEIA_IDOSO`, `PCD` vindos do parceiro |
| Pagamento seguro (cartão, PIX) | cartão síncrono e PIX assíncrono com estorno (`PaymentGateway` simulado), **mas cobrado pela plataforma**: muda com a decisão de L6 |
| Ingresso digital enviado ao cliente | códigos `TKT-XXXXXXXXXX` (aleatórios, `SecureRandom`) por e-mail (MAILER) |
| Marcar o assento como vendido | confirmação da reserva no sistema do parceiro após o pagamento |
| Nota fiscal | INVOICE emite em nome do parceiro (com CPF do comprador por escolha dele, spec 016) |

## 2. Lacunas (o documento pede e não existe)

### L1. QR code no ingresso e ingresso imprimível
Hoje o ingresso é só o código no corpo do e-mail. Falta gerar o QR (com o código ou um conteúdo assinado) e um
ingresso imprimível (PDF). É conteúdo do cliente: segue o idioma selecionado (regra de 2026-12-05). Biblioteca de QR/PDF
precisa de versão compatível com Java 8 (ex.: ZXing 3.4.x), dentro do portão (dependência de spec de negócio).

### L2. Validação do ingresso na entrada (check-in)
O documento exige que o parceiro tenha um mecanismo para validar o QR. Não existe: o parceiro recebe os códigos, mas não
há endpoint para validar e marcar como usado. Proposta:
- `POST P/partners/me/tickets/{code}/check-in` (credencial de parceiro), idempotente, que responde válido/usado/inválido,
  sessão e assento, **sem dado pessoal** (regra LGPD do AGENTS);
- estado do ingresso no ORDER (`ISSUED → USED`, e `CANCELED` no estorno);
- opção para quem valida sem rede: QR assinado (HMAC com segredo do parceiro) e sincronização posterior;
- liga com o item do BACKLOG "verificação do titular na entrada" (`{"match": bool}`), que atende meia-entrada.

### L3. Modelo de integração do parceiro ("escolher opções de integração")
O documento diz que o parceiro escolhe como integra **e** que ele cadastra filmes, horários e assentos. Isso responde a
**questão aberta 1 do ROADMAP** (dono de catálogo/salas/sessões) com um modelo **híbrido**:
- **parceiro com sistema próprio**: o sistema dele é a fonte da verdade (hoje, `PartnerConnector` + eventos HMAC);
- **parceiro sem sistema**: cadastra salas, mapa de assentos, filmes e sessões **na plataforma**.

Recomendação: implementar o caso "sem sistema" como mais um `connectorType` (ex.: `PLATFORM`), cujo conector usa um
serviço novo de salas/sessões da própria plataforma. Assim o ORDER e o fluxo de compra não mudam: reservar, confirmar e
liberar continuam passando pelo `PartnerConnector`. Muda o escopo das specs 008 e 009.

### L4. Catálogo agregado e jornada "filme primeiro"
O documento descreve: escolher o filme (lista de todos os cinemas) → cinema → horário → assento. Hoje a jornada é
parceiro → sessões, e o filme é texto livre (`movieTitle`) no sistema do parceiro. Falta:
- catálogo canônico de filmes (sinopse, duração, classificação indicativa, acessibilidade; spec 008);
- vincular as sessões de cada parceiro ao filme do catálogo (mapeamento de títulos/ids externos);
- consultas `filmes em cartaz` → `cinemas que exibem o filme` → `sessões`, para o app (`anonymousRoutes`).

### L5. Cadastro do parceiro pelo próprio parceiro (onboarding)
Hoje o parceiro é criado pelo operador (`POST P/partners`) e as credenciais (client OAuth2, Access-Code, `X-Api-Key`,
segredo HMAC) vêm do seed. O documento pede autocadastro: dados do cinema (nome, endereço, capacidade), escolha da
integração e do plano. Faltam: conta/login do parceiro (portal), hierarquia **parceiro → cinemas → salas** (hoje não
há "cinema" separado do parceiro), emissão e rotação das credenciais, aprovação pela plataforma (KYC/contrato) e um
frontend do parceiro (a 014 cobre só o app do cliente final).

### L6. Dinheiro direto ao parceiro + taxa da plataforma (conflito com o desenho atual)
O documento diz que o pagamento vai **direto ao parceiro** e "nenhum valor fica com a plataforma nesse momento", mas o
modelo de negócio cobra **taxa por ingresso**. Hoje o PAYMENT tem uma adquirente só, sem recebedor: na prática o
dinheiro entra na conta da plataforma. Caminhos (decisão do usuário):
- **(a) split na adquirente** (marketplace/subconta do parceiro): a adquirente divide na liquidação (parceiro recebe o
  valor menos a taxa; a plataforma, a taxa). Atende "direto ao parceiro" e cobra a taxa sem fatura;
- **(b) credenciais da adquirente do próprio parceiro** (gateway por parceiro): o dinheiro é 100% dele, e a taxa vira
  fatura mensal da plataforma (com inadimplência);
- impactos comuns: estorno e chargeback (quem devolve), nota da taxa emitida **pela plataforma** ao parceiro (hoje o
  INVOICE só emite em nome do parceiro) e conciliação.
Recomendação inicial: (a).

**Decisão do usuário (2026-12-06, revista no mesmo dia):** a plataforma **não cobra o ingresso**, nem em nome do
parceiro. Ela **pede ao parceiro que faça a cobrança**, por uma integração, e **fica sabendo do status** da venda
(pagamento aprovado, recusado, expirado, estornado). O dinheiro, o meio de pagamento e a adquirente são do parceiro. A
plataforma cobra o parceiro depois, numa etapa separada (L7).

Desenho proposto (respeitando a decisão):

```
cliente final ──► ROUTER ──► ORDER ── pede a cobrança ──► PARTNER-INTEGRATION ──► sistema do parceiro
     │                         ▲                                                    │ (adquirente do parceiro)
     │                         └── status da venda (evento HMAC via ROUTER + consulta na reconciliação) ◄┘
     └──────── paga no checkout do parceiro (link/redirect, QR do PIX do parceiro) ─────────────────►
```

1. Reserva, tipos e confirmação continuam iguais (spec 003).
2. **Pedido de cobrança:** o ORDER pede ao parceiro, pelo PARTNER-INTEGRATION, uma cobrança do pedido (valor, itens,
   código da reserva, prazo = fim da reserva, `Idempotency-Key`). Novo método no `PartnerConnector` (ex.:
   `requestCharge`). O parceiro responde com os dados para o cliente pagar **no ambiente do parceiro**: URL do checkout
   (cartão) e/ou o QR do PIX dele. O pedido fica `PAYMENT_PENDING`.
3. **Pagamento:** o cliente paga diretamente ao parceiro. A plataforma **não recebe nem trafega dados de cartão** (fica
   fora do escopo PCI) e não recebe dinheiro.
4. **Status:** o parceiro avisa pelo canal de eventos que já existe (webhook via ROUTER, `client_credentials` + HMAC,
   deduplicação por `partnerId`+`eventId`, spec 003): `CHARGE_PAID`, `CHARGE_REFUSED`, `CHARGE_EXPIRED`,
   `CHARGE_REFUNDED`. Para evento perdido, a reconciliação do ORDER consulta o status no parceiro (novo método de
   consulta no conector).
5. **Pago:** o ORDER confirma os assentos, gera os ingressos e envia o e-mail, como hoje. **Só há ingresso com status
   pago informado pelo parceiro.** Isso também é o controle da medição (L7): o parceiro só tem ingresso emitido pela
   plataforma se reportar a venda.
6. **Estorno:** a plataforma **pede** o estorno ao parceiro (ex.: sessão cancelada, falha ao confirmar assentos) e
   espera o evento `CHARGE_REFUNDED` para marcar `REFUNDED`.

Impacto no que existe (grande; precisa de spec própria):
- **CINEGATE-PAYMENT** deixa de ser o caminho padrão (adquirente da plataforma, `PaymentGateway`, cartão tokenizado,
  PIX simulado, `SimulatedPixSettler`, `PixExpirationJob`), mas **não deve ser removido**: é a base da futura opção de
  pagamento pela plataforma (abaixo). Na spec da cobrança pelo parceiro, ele fica fora do fluxo padrão (ou registra as
  cobranças pedidas aos parceiros), e a cobrança simulada do parceiro vai para o **PARTNER-SIMULATOR** (checkout e PIX
  do parceiro simulados, com evento de pagamento).
- **ORDER:** o `POST P/orders/{id}/payments` (cartão/PIX) vira "pedir a cobrança ao parceiro"; os estados ficam
  (`CONFIRMED → PAYMENT_PENDING → PAID`, `REFUNDED`), mas as transições passam a vir dos eventos do parceiro.
- **Spec 018 (próxima da fila):** parte dela fica obsoleta ("idempotency key no estorno junto à adquirente" deixa de
  ser da plataforma) e o "estorno cancela a nota" depende de quem emite a nota (abaixo). Recomendo reavaliar a 018
  depois de decidir esta spec, ou fazer a spec do pagamento pelo parceiro antes dela.
- **Bruno:** pastas 09 (compra), 10 (pagamento recusado), 13 (PIX) e 14 (eventos) mudam.
- **Formas de pagamento** (cartão, PIX, boleto) passam a ser do parceiro; a plataforma só mostra o que o parceiro
  oferece. O problema do boleto com a reserva de 10 min continua (L8).

**Futuro (decisão do usuário, 2026-12-06): opção completa de pagamento pela plataforma.** Para parceiros que **não
têm** sistema de pagamento próprio ou **não querem usá-lo**, a plataforma vai oferecer cobrança e pagamento feitos por
ela. É uma **opção escolhida pelo parceiro** (por exemplo no onboarding, L5), não o padrão. O padrão continua sendo a
cobrança pelo parceiro. Como deve encaixar:
- modo de cobrança por parceiro (ex.: `PARTNER` = padrão, o parceiro cobra; `PLATFORM` = a plataforma cobra), lido pelo
  ORDER na hora de pedir a cobrança; o resto do fluxo (status → ingressos → e-mail) é o mesmo;
- o CINEGATE-PAYMENT atual (`PaymentGateway`, cartão, PIX, estorno) é a base desse modo, com a adquirente real no
  lugar da simulada;
- a plataforma passa a receber o dinheiro do parceiro e precisa **repassá-lo** (prazo de repasse, conciliação,
  extrato), e pode reter a taxa no repasse ou manter a fatura (L7) — decidir na spec;
- exigências que esse modo traz e o padrão não traz: contrato com adquirente/subadquirente (ou atuar como
  facilitadora de pagamento, com as regras do Banco Central), PCI DSS (tokenização na adquirente, sem guardar cartão),
  chargeback e antifraude, nota fiscal e o tratamento de dados do pagador pela plataforma (LGPD);
- provável recurso premium ou plano próprio (L7).
Registrado no BACKLOG e na questão 6 do ROADMAP; vira spec própria depois da cobrança pelo parceiro.

Pontos em aberto (para a spec) — **decididos em 2026-12-06, ver [spec 026](../specs/026-cobranca-do-ingresso-pelo-parceiro.md) (D1–D5):**
- **Parceiro sem sistema próprio (L3, `connectorType=PLATFORM`):** até existir a opção abaixo, ele precisa de um meio
  próprio de cobrança (ex.: a conta dele num provedor de pagamento) integrado à plataforma.
- **Nota fiscal do ingresso:** hoje o INVOICE da plataforma emite em nome do parceiro. Se o parceiro cobra, é natural
  que ele mesmo emita a nota (e o CPF na nota da spec 016 passa a ser dado que o cliente informa ao parceiro). Manter o
  INVOICE como está ou passar a emissão ao parceiro?
- **LGPD:** no checkout do parceiro o cliente informa dados ao parceiro (titular do cartão, CPF/e-mail exigidos pelo
  PIX ou pelo antifraude). A plataforma não envia nada; é o cliente quem informa, direto ao parceiro. Isso precisa
  constar no termo de uso e na regra "nenhum dado pessoal sai da plataforma" do AGENTS (ajustar o texto da regra).
- **Prazo:** a cobrança expira junto com a reserva (10 min)? Ou o parceiro estende a reserva enquanto o pagamento está
  pendente?
- **Divergência:** pagamento aprovado depois de a reserva expirar (o parceiro estorna? a plataforma pede o estorno?).

### L7. Modelo de cobrança (plano + taxa por ingresso + premium)
Não existe nada. Decisão do usuário (2026-12-06): a plataforma cobra o parceiro **depois** das vendas, o que dá a ele
um prazo maior para pagar, em etapas distintas e bem definidas:

| Etapa | O que faz | Hoje |
|---|---|---|
| **Vendas** | o cliente compra; o parceiro cobra e informa o status (L6); ficam registrados os ingressos vendidos e estornados | ORDER (com a cobrança ainda feita pela plataforma) |
| **Faturamento** | medição e controle por período: mensalidade + taxa por ingresso + premium; fecha a fatura do parceiro | não existe |
| **Cobrança** | cobra a fatura, controla vencimento (prazo do parceiro), pagamento e inadimplência | não existe |

Fatura do parceiro = **mensalidade fixa do plano + taxa por ingresso vendido + recursos adicionais (premium)**. A
medição usa fatos imutáveis por ingresso (pago, estornado, data, parceiro), sem consultar o banco de outro serviço.
Em aberto: taxa fixa ou percentual (e se varia por plano/volume/porte); ingresso estornado gera taxa?; período de
apuração e vencimento; inadimplência (bloqueio de vendas ou de premium); nota da fatura emitida pela plataforma. Precisa de: catálogo de planos e de recursos premium (ex.: relatórios da 011), assinatura do parceiro
(plano + adicionais, com vigência), medição das vendas, fechamento da fatura e cobrança. A decidir na spec: um serviço
por etapa (ex.: `cinegate-billing` para medição e fatura, `cinegate-collection` para cobrança) ou um serviço só com
módulos separados; faixas de erro a partir de 11000–11099. Depende de L5, L6 e da 011.

### L8. Itens pontuais
- **Boleto:** incompatível com a reserva de 10 min (compensação em 1–3 dias úteis). Recomendo não oferecer para ingresso
  (ou só com regra própria para sessões distantes); fica no BACKLOG como já está.
- **Crianças:** não há tipo de ingresso infantil nem checagem de classificação indicativa na compra. Tipos de ingresso
  vêm do parceiro (basta o parceiro oferecer); a classificação depende do catálogo (008).
- **"Filmes online":** exibição online (streaming, link de acesso, sem assento) é um produto novo, fora de tudo o que
  existe. Recomendo BACKLOG até o usuário confirmar se está no escopo.
- **"Ingresso com os dados do usuário final":** hoje o e-mail mostra o titular mascarado (spec 016). O ingresso pode ter
  nome do titular; o parceiro **não** recebe esses dados pelo check-in (L2), só pela verificação sim/não.

## 3. Proposta de impacto no ROADMAP (para decisão; nada foi alterado)

> **Substituída** pela ordem da [análise 0002](analise-0002.md) (2026-12-06), que considera as decisões de cobrança.

| Ordem | Spec | Mudança proposta |
|---|---|---|
| 1 | 018 Consistência do pós-venda | sem mudança |
| 2 | 017 Autoatendimento da conta | sem mudança |
| 3 | **nova** Modelo de integração do parceiro | decide L3 (híbrido, `connectorType=PLATFORM`) e a hierarquia parceiro → cinemas → salas; pode ser a seção de decisões da 008 em vez de spec própria |
| 4 | 008 Catálogo | passa a ser catálogo **agregado** + vínculo das sessões dos parceiros (L4) |
| 5 | 009 Salas, sessões e disponibilidade | passa a ser a gestão hospedada para parceiros sem sistema (L3) + consulta filme → cinemas → sessões |
| 6 | **nova** Ingresso com QR e check-in | L1 + L2 (+ verificação do titular do BACKLOG, se decidido) |
| 7 | **nova** Onboarding do parceiro | L5 (backend; portal do parceiro como frontend à parte) |
| 2–3 | **nova** Cobrança do ingresso pelo parceiro | L6: a plataforma pede a cobrança ao parceiro e acompanha o status (eventos + reconciliação); PAYMENT removido ou reaproveitado; simulador com checkout/PIX; antes ou junto da 018, que fica parcialmente obsoleta |
| 9 | 010 Promoções | sem mudança (quem paga o desconto: parceiro ou plataforma; se for a plataforma, vira crédito na fatura) |
| 10 | 011 Relatórios | sem mudança (vira funcionalidade de plano, L7) |
| 11 | **nova** Planos, faturamento e cobrança | L7: planos e premium, medição (mensalidade + taxa por ingresso + premium), fatura e cobrança com prazo; pode virar duas specs (faturamento; cobrança) |
| 12 | 014 Frontend | incluir a jornada "filme primeiro"; portal do parceiro separado |

Todas são de negócio (bloco 1): o portão continua valendo, e o bloco 1 fica maior antes da 004.

## 4. Decisões pedidas ao usuário

1. Terminologia: manter parceiro/cliente final no projeto (§0)?
2. Modelo de integração híbrido com `connectorType=PLATFORM` (L3)? Fecha a questão aberta 1 do ROADMAP.
3. ~~Dinheiro (L6)?~~ **Decidido (2026-12-06):** a plataforma não cobra o ingresso; pede a cobrança ao parceiro por integração e acompanha o status. A plataforma cobra o parceiro depois (plano + taxa por ingresso + premium), em etapas separadas (vendas → faturamento → cobrança). Pontos em aberto: lista em L6 (parceiro sem sistema, nota fiscal, LGPD, prazo, divergência).
4. Incluir no ROADMAP as specs novas e a ordem do §3?
5. "Filmes online" e boleto: BACKLOG?
6. Check-in: só online ou também QR assinado para validação sem rede (L2)?
