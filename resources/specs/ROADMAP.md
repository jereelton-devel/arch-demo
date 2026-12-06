# Roadmap — planning-0001 → specs

Mapa entre os requisitos de [`../planning/planning-0001.md`](../planning/planning-0001.md) e as specs. Cada
divergência entre o planning e a stack atual vira uma spec futura; **nada muda no código sem spec aprovada**.

Situação: **existente** (atende), **parcial** (existe base, falta completar), **não iniciado**.

## Requisitos funcionais

| RF | Resumo | Situação | Base atual | Spec |
|---|---|---|---|---|
| RF001 | Compra online, formas de pagamento | parcial | checkout em etapas (reserva 10 min → tipos → confirmação → pagamento) + MAILER (spec 003, concluída); conta, login e compra pelo cliente final (spec 015, concluída); dados do comprador e LGPD (spec 016, concluída); **cobrança pelo parceiro** (cartão no checkout dele ou PIX dele, status por evento, pagamento tardio e estorno pedidos ao parceiro, nota do parceiro; spec 026, concluída) | 018 (pós-venda), 017 (conta), 028 (ingresso/comprovante), 014 (frontend), BACKLOG (boleto, carteiras, pagamento pela plataforma) |
| RF002 | Horários e disponibilidade por sala | parcial | sessões e assentos vêm do sistema do parceiro (PARTNER-INTEGRATION); mudanças chegam por eventos do parceiro (spec 003) | 009 |
| RF003 | Gestão de salas (assentos, horários, capacidade) | não iniciado | hoje é responsabilidade do parceiro (questão aberta) | 009 |
| RF004 | Catálogo de filmes | não iniciado | — | 008 |
| RF005 | Integração com terceiros (pagamento, fidelidade, marketing) | parcial | `PartnerConnector` bidirecional (eventos do parceiro via ROUTER com HMAC; spec 003) com a cobrança do parceiro (`requestCharge`, `charge`, `refundCharge`, eventos `CHARGE_*`/`INVOICE_ISSUED`; spec 026); `PaymentGateway` e `InvoiceIssuer` simulados, fora do fluxo de compra | BACKLOG (modo `PLATFORM`) |
| RF006 | Relatórios e estatísticas | não iniciado | — | 011 |
| RF007 | Personalização da interface | não iniciado | — | 014 |
| RF008 | Promoções, cupons, códigos promocionais | não iniciado | — | 010 |
| RF009 | Redes sociais | não iniciado | — | BACKLOG |
| RF010 | Acessibilidade (legendas, audiodescrição, UI adaptada) | parcial | tipo de ingresso `PCD` e assentos `WHEELCHAIR`/`COMPANION` do parceiro (spec 003) | 008 (metadados) / 014 (UI) |
| RF011 | Segurança (autenticação, criptografia, proteção) | parcial | OAuth2 + Access-Code + filtro do ROUTER; token amarrado ao client do Access-Code, identidade do cliente final (`X-Customer-Id`), senhas BCrypt com bloqueio por tentativas (spec 015); CPF da nota cifrado (AES-256-GCM) e mascarado, registro de acesso a dado pessoal, usuário MySQL por serviço (spec 016) | 017 (direitos do titular), 006, 013 |
| RF012 | Escalabilidade | parcial | Eureka/Ribbon, um banco por serviço | 012 |
| RF013 | Monitoramento e manutenção | parcial | actuator (`health,info,metrics,prometheus`), Sleuth | 007 |
| RF014 | Dispositivos móveis | não iniciado | — | BACKLOG (depois da 014) |
| RF015 | Recomendação | não iniciado | — | BACKLOG |
| RF016 | Análise de dados | não iniciado | — | BACKLOG (depois da 011) |
| RF017 | Inteligência artificial | não iniciado | — | BACKLOG |
| RF018 | Realidade aumentada/virtual | não iniciado | — | BACKLOG |
| RF019 | Gamificação | não iniciado | — | BACKLOG |
| RF020 | Geolocalização | não iniciado | — | BACKLOG |

## Definições técnicas (divergências com a stack atual)

| Definição do planning | Hoje | Spec |
|---|---|---|
| Backend Java 8 **ou 11** + Spring Boot (avaliar compatibilidade) | Java 8, Boot 2.0.1, Cloud Finchley, Zuul, OAuth2 legado | 004 (caminho A: Java 11 + Boot 2.3 + Hoxton, mantendo Eureka/Zuul/OAuth2) |
| Autenticação e autorização com **JWT** | OAuth2 com token opaco (`JdbcTokenStore`) + `check_token` | 006 |
| Documentação **API-first** (openapi-generator, YAML) | springdoc gerado a partir do código | 005 |
| Observabilidade Prometheus + Grafana, avaliar **OpenTelemetry** | endpoint prometheus exposto, Sleuth/Zipkin desligado | 007 |
| Testes unitários, de integração e de carga (JUnit, Mockito, Selenium) | 577 testes unitários e de fluxo (JUnit 4 + Mockito/MockMvc) | 002 (unit/fluxo), BACKLOG (carga, Selenium) |
| Docker em dev; homologação; produção com **Kubernetes** | Docker só para MySQL/Mailpit; serviços rodam no host | 012 |
| HTTPS, OWASP, cookies seguros, rotação de chaves, backup | HTTP local, segredos de demonstração por env var | 013 |
| Frontend Flutter (web e mobile; decisão do usuário, 2026-12-06) | não existe | 014 |
| PostgreSQL ou MySQL (começar com MySQL) | MySQL 8 | mantido; migração só via spec |

## Ordem sugerida das próximas specs

Cada linha é escrita com a skill `spec` quando chegar a vez (número reservado). O **número é só identificação**; a
ordem de execução é a das tabelas abaixo.

**Critério (decisão do usuário, 2026-12-04):** primeiro as regras de negócio e o funcionamento da plataforma; a
evolução técnica e a modernização ficam por último. Exceção só quando uma spec de negócio for impossível sem uma
técnica (hoje nenhuma é).

**Portão para o bloco técnico (decisão do usuário, 2026-12-04):** nenhuma versão de stack (Java, Spring Boot,
Spring Cloud, bibliotecas) é atualizada e nenhuma ferramenta nova (observabilidade, containers, gerador de contratos)
é incluída antes de a plataforma estar **100% funcional**: todas as specs do bloco 1 concluídas, `./mvnw clean package`
verde e a collection Bruno completa sem falhas, com os bancos recriados. Só então começa o bloco 2, a partir da 004.

Concluídas:

| Nº | Título | Objetivo | IMPL | Depende de |
|---|---|---|---|---|
| 002 | [Testes de fluxo nas aplicações](002-testes-de-fluxo-nas-aplicacoes.md) (**concluída**) | Substituir os antigos smoke tests externos por testes de fluxo **dentro de cada serviço** (MockMvc + `RouterClient`/clients/gateways mockados, sem banco/rede), cobrindo os fluxos núcleo, usuários e vendas; incluir o CINEGATE-DISCOVERY (hoje sem testes) | IMPL025 | — |
| 003 | [Compra em tempo real e integração bidirecional](003-compra-em-tempo-real-e-integracao-bidirecional.md) (**concluída**) | Checkout em etapas (reserva imediata → tipos → quantidade → confirmação → pagamento), tipos/preços do parceiro, expiração de 10 min, PIX assíncrono, estorno, eventos parceiro → plataforma (webhook via ROUTER, assinatura HMAC), reconciliação e credencial interna | IMPL009 | — (testes de fluxo próprios) |
| 015 | [Contas do cliente final](015-contas-do-cliente-final.md) (**concluída**) | Criar conta (dados básicos, CEP, dados pessoais, termo de uso, validação por e-mail), login do cliente final e compra usando o usuário do token; fluxos "sem conta → criar conta" e "não logado → login" do diagrama de compra | IMPL005/015 | 003 |
| 019 | [Renomeação da plataforma para CineGate](019-renomeacao-para-cinegate.md) (**concluída**) | ARCH DEMO → CineGate em marca e identificadores, sem mudar comportamento | — (marca) | — |
| 020 | [Serviços `cinegate-<nome>` e prefixo único das APIs](020-servicos-cinegate-e-prefixo-unico.md) (**concluída**) | Módulos `cinegate-<nome>` e APIs sob `/huntercodexs/api/v1/cinegate/<recurso>`, roteadas por recurso | — (marca) | 019 |
| 016 | [Dados do comprador na nota e comprovação com o parceiro (LGPD)](016-dados-do-comprador-e-lgpd.md) (**concluída**) | CPF na nota por escolha do cliente, notas do parceiro, registro de acesso, termo 1.1, usuário MySQL por serviço | IMPL015/033 | 015, 003 |
| 022 | [Testes de cenário, falhas do parceiro, concorrência e tempo](022-testes-de-cenario-e-integracao.md) (**concluída**, 2026-12-06) | Matriz de casos de uso, controles de demonstração no simulador e pastas Bruno 18–20 | IMPL025 | 003, 015, 016 |
| 021 | [Tradução geral para o inglês](021-traducao-geral-para-ingles.md) (**concluída**, 2026-12-06) | Comentários, configuração, SQL, scripts, testes e collection em inglês (regra "Idioma do projeto"), sem mudança de comportamento; conteúdo do cliente, dados de exemplo e identificadores de contrato ficam (D1–D4) | — (melhoria técnica / idioma, pedido do usuário) | — |
| 023 | [CEP somente síncrono](023-cep-somente-sincrono.md) (**concluída**, 2026-12-06) | O POSTAL-CODE responde sempre na mesma requisição: removidos o modo assíncrono com `webhook` (202 + POST à URL) e a validação contra SSRF; campo `webhook` antigo ignorado; webhooks do parceiro sem mudança | — (melhoria técnica, pedido do usuário) | — |
| 025 | [Ids públicos (UUID)](025-ids-publicos-uuid.md) (**concluída**, 2026-12-06) | O id `AUTO_INCREMENT` não sai do banco de cada serviço: coluna `publicId` UUID nas entidades expostas (USERS, USER-ADDRESSES, MAILER, PARTNER-INTEGRATION, ORDER, PAYMENT, INVOICE), rotas/respostas/referências entre serviços com o id público, token `customer:{publicId}` e `X-Customer-Id` UUID | RF011, IMPL015/033 (segurança; achado do usuário) | — |

### 1. Negócio e funcionamento da plataforma (próximas)

Ordem aprovada pelo usuário em 2026-12-06 (a partir da [análise 0002](../business/analise-0002.md), com os números
renumerados; 019, 020, 016 e 022 concluídas ficam no histórico acima e na tabela "Concluídas").

| Ordem | Nº | Título | Objetivo | IMPL | Depende de |
|---|---|---|---|---|---|
| 1 | 026 | [Cobrança do ingresso pelo parceiro](026-cobranca-do-ingresso-pelo-parceiro.md) (**concluída**, 2026-12-06) | O ORDER pede a cobrança ao parceiro (`PartnerConnector.requestCharge`), o cliente paga no ambiente do parceiro, o status chega por evento HMAC + reconciliação; estorno pedido ao parceiro; nota fiscal do ingresso emitida pelo parceiro; PAYMENT e INVOICE fora do fluxo padrão (mantidos) | IMPL009 | 003, 016, 022, 025 |
| 2 | 018 | Consistência do pós-venda (revista) | O que sobra depois da 026: MAILER grava `FAILED` em toda falha de envio, nota do parceiro × estorno, pedido pago sem nota do parceiro, **bloqueio distribuído dos jobs `@Scheduled`** (ShedLock 4.x compatível com Java 8 ou bloqueio próprio por tabela), para rodar com várias réplicas | IMPL009 | 026 |
| 3 | 024 | Serviço de auditoria (CINEGATE-AUDIT) | Auditoria da plataforma: exclusão dos dados do usuário (exigida pela 017), acessos a dado pessoal (migra os `personal_data_access_log` do USERS e do INVOICE) e outras ações sensíveis; append-only, sem dado pessoal, gravação por rotas `/internal/`; desenho no `BACKLOG.md` | IMPL015/033 | 016 |
| 3 | 017 | Autoatendimento da conta e direitos do titular (LGPD) | Recuperação e troca de senha, troca de e-mail com nova validação, histórico de pedidos, exportação e exclusão da conta (art. 18 da LGPD), limpeza de dados órfãos; a exclusão afeta **todos os serviços** com dado do usuário (por API ou evento) e fica registrada no CINEGATE-AUDIT (decisão do usuário, 2026-12-06; ver `AGENTS.md`) | IMPL005/015 | 015, 016, 024 |
| 4 | 027 | Idioma do cliente (i18n) | Idioma preferido na conta; textos do cliente (e-mails, termo, ingresso, comprovante) em recursos por idioma, padrão pt-BR (BACKLOG "Idioma do cliente") | — | 017 |
| 5 | 008 | Catálogo e modelo de integração do parceiro | **Decisões primeiro:** modelo híbrido (`connectorType=PLATFORM`) e hierarquia parceiro → cinemas → salas. Depois: catálogo canônico de filmes, vínculo das sessões dos parceiros, consulta "filme → cinemas → sessões"; fecha a questão aberta 1 (catálogo e sessões) | IMPL008/014 | 003 |
| 6 | 009 | Salas, sessões e disponibilidade | Novo serviço **CINEGATE-ROOM-EDITOR** (faixa 12000–12099): estúdio de salas, biblioteca de modelos (compartilhamento obrigatório e anônimo), importação de planta por imagem com IA e vínculo dos códigos com o sistema do parceiro; **layout da sala** (geometria, `layoutVersion`, evento `ROOM_LAYOUT_CHANGED`) separado da **disponibilidade por sessão** (contrato atual + `BLOCKED`); gestão hospedada para parceiros sem sistema (ver BACKLOG "Estúdio de salas" e "Layout da sala para o mapa de assentos") | IMPL007 | 008 |
| 7 | 028 | Ingresso PDF/QR, comprovante e check-in | Ingresso com QR (só o código) e PDF sob demanda, resumo da compra e **comprovante simbólico verificável** (dados de pagamento informados pelo parceiro, 026), no idioma do cliente; check-in pelo parceiro sem dado pessoal (`ISSUED → USED`, `CANCELED`); junta os itens do BACKLOG "Ingresso em PDF/QR" | IMPL009 | 026, 027 |
| 8 | 029 | Onboarding do parceiro | Autocadastro (cinemas, salas, integração e plano), aprovação pela plataforma, emissão e rotação das credenciais (client OAuth2, Access-Code, API key, segredo HMAC) | — | 008, 009 |
| 9 | 010 | Promoções e cupons | Cupons no pedido; quem paga o desconto (se for a plataforma, vira crédito na fatura) | IMPL012 | 008 |
| 9 | 011 | Relatórios | Vendas, ocupação e desempenho por parceiro; recurso de plano/premium | IMPL010 | 008, 009, 028 |
| 10 | 030 | Planos e faturamento | Planos e recursos premium, assinatura do parceiro, **medição** (mensalidade + taxa por ingresso + premium), fechamento da fatura e nota da plataforma ao parceiro (CINEGATE-INVOICE); decidir o destino do RULES | — | 026, 029, 011 |
| 10 | 031 | Cobrança da fatura | Emissão da cobrança, vencimento, baixa do pagamento, inadimplência (bloqueio de premium/vendas) | — | 030 |
| 11 | 014 | Frontend do cliente final | Aplicação **Flutter** (web e mobile; decisão do usuário, 2026-12-06): jornada "filme primeiro", carrinho só no frontend (BACKLOG), conta, compra, mapa de assentos, ingresso com QR | IMPL006/011 | 008, 009, 017, 027, 028 |
| 11 | 032 | Portal do parceiro | Frontend do parceiro: onboarding, estúdio de salas, sessões hospedadas, check-in, relatórios, fatura | — | 029, 030, 011 |

Por que esta ordem:
1. **026** primeiro: corrige o fluxo de venda que já existe (a plataforma cobra hoje, contra a decisão de 2026-12-06), e
   tudo o que vem depois (ingresso, comprovante, check-in, medição da taxa) depende de "pago informado pelo parceiro".
2. **018** depois da 026, porque metade dela (estorno na adquirente da plataforma) deixa de existir.
3. **024 → 017** completam a conta do cliente e os direitos do titular.
4. **027** (idioma) antes do ingresso/comprovante, para eles já nascerem em recursos por idioma.
5. **008 → 009** são o núcleo do produto (RF002–RF004); **028** e **029** fecham a operação com o parceiro.
6. **010/011** crescem sobre pedido, catálogo e sessões; **030/031** precisam de plano (029), relatórios (011) e fatos
   de venda confiáveis (026, 028).
7. **014/032** (frontends) por último no negócio: precisam do catálogo, das sessões e do ingresso para ter o que mostrar.

### 2. Evolução técnica e modernização (por último)

| Ordem | Nº | Título | Objetivo | IMPL | Depende de |
|---|---|---|---|---|---|
| 12 | 004 | Upgrade de stack (**caminho A**, decidido em 2026-12-04) | Upgrade conservador: Java 11 + Spring Boot 2.3.x + Spring Cloud Hoxton, **mantendo Eureka, Zuul (com o `AccessControlRouterFilter`), Ribbon/Hystrix e o Spring Security OAuth2 legado**. Sem mudança de contrato HTTP nem de código de erro; aceite = os 577 testes e a collection Bruno completa (108/108) iguais antes e depois, um serviço por vez, em branch própria. Troca do Zuul/OAuth2 fora desta spec (BACKLOG; OAuth2 → 006) | IMPL002/003 | 002 |
| 13 | 006 | Autenticação JWT | Tokens JWT assinados (com rotação de chave) e validação local no ROUTER, mantendo Access-Code | IMPL005/015 | 004 |
| 14 | 013 | Segurança | HTTPS, OWASP (XSS/CSRF/SQLi), cookies seguros, rotação de segredos, backup/restore, monitoramento de segurança; usuário MySQL por serviço, se não entrar na 016 (D4) | IMPL015/033 | 006; recebe da 016 a cifra do CPF no USERS e a rotação de chaves |
| 15 | 005 | API-first | Contratos OpenAPI YAML por serviço + openapi-generator (interfaces/DTOs); substituir springdoc gerado | IMPL026 | 004 |
| 16 | 007 | Observabilidade | Prometheus + Grafana (docker), dashboards por serviço; avaliar OpenTelemetry para métricas/traces/logs; atualizar a previsão de hardware (`resources/planning/requisitos-de-hardware.md`, +1–2 GB de observabilidade) | IMPL017/031/032/035 | 004 |
| 17 | 012 | Containerização e ambientes | Imagens Docker por serviço, compose completo, homologação, manifests K8s; transformar a previsão de Kubernetes de `resources/planning/requisitos-de-hardware.md` em requests/limits medidos; bancos conforme `resources/planning/arquitetura-de-dados.md`: 4 grupos de instâncias gerenciadas (Acesso, Clientes, Vendas, Apoio) com primário + réplica e failover, fora do cluster; usuário por serviço; pools dimensionados por réplicas | IMPL016/027–030/036 | 004, 007 (recomendado), 013 (HTTPS) |

Por que esta ordem: **004** é a base das demais (Java 11). **006 → 013** fecham segurança (JWT, HTTPS, OWASP,
segredos), que é a parte técnica com mais impacto para o negócio. **005** (API-first) reescreve contratos já
estáveis. **007** (observabilidade) e **012** (containers/Kubernetes) preparam a operação distribuída e usam a
previsão de `resources/planning/requisitos-de-hardware.md`.

Custo conhecido de adiar a parte técnica: cada spec de negócio adiciona código em Java 8/Boot 2.0.1 que a 004 vai
migrar. O risco é baixo no caminho A (mesmas APIs do Spring, 577+ testes de rede de segurança), mas a 004 fica maior.
Se aparecer uma necessidade técnica bloqueante (ex.: biblioteca de cifra, vulnerabilidade), ela sobe de prioridade.

IMPL018–024 e IMPL037–043 (mobile, recomendação, análise de dados, IA, AR/VR, gamificação, geolocalização) estão
no [`BACKLOG.md`](BACKLOG.md). IMPL034 (caching, balanceamento e otimização de consultas) entra em cada spec de
domínio e na 012.

## Questões abertas

1. **Dono de salas/sessões/catálogo (RF003/RF004).** Hoje o sistema do parceiro é a fonte da verdade (o simulador
   guarda sessões e mapa de assentos). O planning sugere a gestão pela plataforma. Decidir nas specs 008/009.
   **Parcialmente decidido (2026-12-06, usuário):** a **geometria da sala** (planta) é da plataforma, no serviço
   CINEGATE-ROOM-EDITOR; os **códigos e o status dos assentos** continuam do sistema do parceiro (a bilheteria física
   vende os mesmos lugares). Falta decidir o dono das sessões e do catálogo.
2. ~~Parceiro → plataforma~~ **Decidido (2026-12-03, spec 003):** o PARTNER-INTEGRATION não é exposto; o parceiro
   entra sempre pelo ROUTER e os eventos são assinados com HMAC (`X-Timestamp` + `X-Signature`).
3. ~~Java 8 × 11 (spec 004)~~ **Decidido (2026-12-04, usuário): caminho A.** Java 11 + Spring Boot 2.3.x + Spring
   Cloud Hoxton, o último trem com Zuul/Ribbon/Hystrix (removidos no Spring Cloud 2020.0). Eureka, Zuul e o OAuth2
   legado são mantidos, e a plataforma não pode mudar de comportamento. Descartado por ora: caminho B (Java 17 +
   Boot 3 + Spring Cloud Gateway + novo servidor de autorização), que reescreveria o ROUTER e o AUTHORIZATOR; fica no
   BACKLOG como spec futura, só se o usuário pedir. Ressalva conhecida: o Hoxton está fora de suporte (sobrevida, não
   solução definitiva).
4. ~~De quem é o cliente final?~~ **Decidido (2026-12-04, usuário):** da **plataforma** (USERS + AUTHORIZATOR, sem
   `partnerId`); o parceiro não recebe dados pessoais. Para comprovações (nota fiscal, entrada no cinema), a spec 016
   define o que pode ser compartilhado, com base legal na LGPD. Pendentes na 016: D1 (verificação na entrada agora ou
   no BACKLOG), D2 (cifrar o CPF do USERS agora ou na 013), D3 (exigir o aceite do termo 1.1), D4 (usuário MySQL por serviço agora ou na 013).
5. **Dados do comprador para o parceiro além da nota** (ex.: nome no ingresso nominal, fidelidade do próprio
   cinema): fora da 016; cada caso novo exige base legal e decisão do usuário.
6. ~~Quem cobra o ingresso e como a plataforma cobra o parceiro?~~ **Decidido (2026-12-06, usuário):** a plataforma
   **não cobra o ingresso** (nem em nome do parceiro): ela **pede a cobrança ao parceiro** por uma integração e fica
   sabendo do status da venda (pago, recusado, expirado, estornado); dinheiro, meio de pagamento e adquirente são do
   parceiro. A plataforma cobra o parceiro **depois**, com prazo maior, em etapas separadas: **vendas** → **faturamento**
   (medição e fatura) → **cobrança**. Fatura = **mensalidade fixa do plano + taxa por ingresso vendido + recursos
   premium**. Muda o CINEGATE-PAYMENT e parte da 018 → **spec 026** (pontos em aberto da L6 decididos em 2026-12-06: nota do ingresso emitida pelo parceiro, cobrança vence com a reserva, pagamento tardio estornado, ressalva de LGPD para o checkout do parceiro, parceiro sem sistema de pagamento sem venda online paga até o modo `PLATFORM`; **spec 026 concluída em 2026-12-06**); faturamento e cobrança da fatura → **specs 030/031**. **Futuro (decisão do usuário, 2026-12-06):** opção completa
   de cobrança e pagamento **pela plataforma**, escolhida pelo parceiro que não tem sistema de pagamento ou não quer
   usá-lo (o CINEGATE-PAYMENT atual é a base; BACKLOG). Análise e pontos em aberto:
   [`../business/analise-0001.md`](../business/analise-0001.md) (L6/L7). Specs reservadas em 2026-12-06 (ordem aprovada): 026–032.
