# Roadmap — planning-0001 → specs

Mapa entre os requisitos de [`../planning/planning-0001.md`](../planning/planning-0001.md) e as specs. Cada
divergência entre o planning e a stack atual vira uma spec futura; **nada muda no código sem spec aprovada**.

Situação: **existente** (atende), **parcial** (existe base, falta completar), **não iniciado**.

## Requisitos funcionais

| RF | Resumo | Situação | Base atual | Spec |
|---|---|---|---|---|
| RF001 | Compra online, formas de pagamento | parcial | checkout em etapas (reserva 10 min → tipos → confirmação → pagamento), cartão síncrono e PIX assíncrono com estorno (adquirente simulada) + INVOICE + MAILER (spec 003, concluída); conta, login e compra pelo cliente final (spec 015, concluída); CPF na nota por escolha do cliente (spec 016, concluída) | 017 (conta), 018 (pós-venda), 014 (frontend), BACKLOG (boleto, carteiras) |
| RF002 | Horários e disponibilidade por sala | parcial | sessões e assentos vêm do sistema do parceiro (PARTNER-INTEGRATION); mudanças chegam por eventos do parceiro (spec 003) | 009 |
| RF003 | Gestão de salas (assentos, horários, capacidade) | não iniciado | hoje é responsabilidade do parceiro (questão aberta) | 009 |
| RF004 | Catálogo de filmes | não iniciado | — | 008 |
| RF005 | Integração com terceiros (pagamento, fidelidade, marketing) | parcial | `PartnerConnector` bidirecional (eventos do parceiro via ROUTER com HMAC), `PaymentGateway`, `InvoiceIssuer` (simulados; spec 003) | BACKLOG |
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
| 021 | [Tradução geral para o inglês](021-traducao-geral-para-ingles.md) (**concluída**, 2026-12-06) | Comentários, configuração, SQL, scripts, testes e collection em inglês (regra "Idioma do projeto"), sem mudança de comportamento; conteúdo do cliente, dados de exemplo e identificadores de contrato ficam (D1–D4) | — (melhoria técnica / idioma, pedido do usuário) | — |
| 023 | [CEP somente síncrono](023-cep-somente-sincrono.md) (**concluída**, 2026-12-06) | O POSTAL-CODE responde sempre na mesma requisição: removidos o modo assíncrono com `webhook` (202 + POST à URL) e a validação contra SSRF; campo `webhook` antigo ignorado; webhooks do parceiro sem mudança | — (melhoria técnica, pedido do usuário) | — |
| 025 | [Ids públicos (UUID)](025-ids-publicos-uuid.md) (**concluída**, 2026-12-06) | O id `AUTO_INCREMENT` não sai do banco de cada serviço: coluna `publicId` UUID nas entidades expostas (USERS, USER-ADDRESSES, MAILER, PARTNER-INTEGRATION, ORDER, PAYMENT, INVOICE), rotas/respostas/referências entre serviços com o id público, token `customer:{publicId}` e `X-Customer-Id` UUID | RF011, IMPL015/033 (segurança; achado do usuário) | — |

### 1. Negócio e funcionamento da plataforma (próximas)

| Ordem | Nº | Título | Objetivo | IMPL | Depende de |
|---|---|---|---|---|---|
| 1 | 019 | [Renomeação da plataforma para CineGate](019-renomeacao-para-cinegate.md) (**concluída**) | Trocar ARCH DEMO (nome anterior) por CineGate em marca e identificadores (pacotes, prefixos das APIs, status check, bancos, clients OAuth2, compose, collections, docs), sem mudar comportamento; aceite = mesmos testes e mesma Bruno completa | — (melhoria técnica / marca) | — |
| 1 | 020 | [Serviços `cinegate-<nome>` e prefixo único das APIs](020-servicos-cinegate-e-prefixo-unico.md) (**concluída**) | `service-<nome>` → `cinegate-<nome>` em módulos, Eureka e docs; todas as APIs sob `/huntercodexs/api/v1/cinegate/<recurso>`, com o ROUTER roteando por recurso; aceite = mesmos testes e mesma Bruno completa | — (melhoria técnica / marca, pedido do usuário) | 019 |
| 2 | 016 | [Dados do comprador na nota e comprovação com o parceiro (LGPD)](016-dados-do-comprador-e-lgpd.md) (**concluída**) | CPF na nota por escolha do cliente (cifrado em repouso, mascarado nas respostas), notas do parceiro com o comprador, registro de acesso, termo 1.1 (aviso, sem bloqueio) e usuário MySQL por serviço; verificação do titular na entrada → BACKLOG | IMPL015/033 | 015, 003 |
| 3 | 022 | [Testes de cenário, falhas do parceiro, concorrência e tempo](022-testes-de-cenario-e-integracao.md) (**concluída**, 2026-12-06) | Matriz de casos de uso, controles de demonstração no simulador (sessões, falhas, tempo de reserva, eventos) e pastas Bruno 18–20 (jornadas, falhas do parceiro, concorrência e tempo); collection repetível sem `down -v` | IMPL025 | 003, 015, 016 |
| 3 | 018 | Consistência do pós-venda | Estorno cancela a nota fiscal, a reconciliação reemite a nota de pedido `PAID` sem nota, idempotency key no estorno junto à adquirente, MAILER grava `FAILED` em toda falha de envio; **bloqueio distribuído dos jobs `@Scheduled`** (5 jobs; ShedLock 4.x compatível com Java 8 ou bloqueio próprio por tabela), para rodar com várias réplicas | IMPL009 | 003 (antes da 016 alterar o INVOICE, ou junto) |
| 4 | 024 | Serviço de auditoria (CINEGATE-AUDIT) (número reservado em 2026-12-06) | Novo serviço que guarda a auditoria da plataforma: exclusão dos dados do usuário (exigida pela 017), acessos a dado pessoal (migra os `personal_data_access_log` do USERS e do INVOICE) e, depois, outras ações sensíveis; append-only, sem dado pessoal, gravação por rotas `/internal/`; desenho e custos no `BACKLOG.md` (proposta de 2026-12-06). Pode virar a primeira fase da 017 | IMPL015/033 | 016 |
| 4 | 017 | Autoatendimento da conta e direitos do titular (LGPD) | Recuperação e troca de senha, troca de e-mail com nova validação, histórico de pedidos e notas pelo cliente, exportação e exclusão da conta (art. 18 da LGPD; a nota fica retida pela obrigação fiscal), limpeza de dados órfãos (endereços, verificações) na exclusão; a exclusão afeta **todos os serviços** com dado do usuário, cada um conforme o seu dado (por API ou evento), e fica registrada numa **tabela de auditoria** no serviço de auditoria (CINEGATE-AUDIT, spec 024; decisão do usuário, 2026-12-06; ver `AGENTS.md`) | IMPL005/015 | 015, 016, 024 |
| 5 | 008 | Catálogo de filmes | Novo serviço de catálogo (sinopse, elenco, duração, classificação, acessibilidade); questão aberta: fonte = plataforma ou parceiro | IMPL008/014 | 003 |
| 6 | 009 | Salas, sessões e disponibilidade | Decidir o dono das sessões (plataforma × parceiro) e expor consulta de horários/disponibilidade. Novo serviço **CINEGATE-ROOM-EDITOR** (faixa 12000–12099): estúdio de salas, biblioteca de modelos (compartilhamento obrigatório e anônimo), importação de planta por imagem com IA e vínculo dos códigos com o sistema do parceiro (decisões do usuário de 2026-12-06, ver BACKLOG "Estúdio de salas"). **Entrada (proposta de 2026-12-06):** separar o **layout da sala** (geometria, estável, com `layoutVersion`, em cache na plataforma, mudança por evento `ROOM_LAYOUT_CHANGED`) da **disponibilidade por sessão** (o contrato atual + estado `BLOCKED`); formato padrão da plataforma, traduzido pelo `PartnerConnector` de cada tipo de sistema (ver BACKLOG "Layout da sala para o mapa de assentos") | IMPL007 | 003, 008 |
| 7 | 010 | Promoções e cupons | Cupons/códigos promocionais aplicados no pedido | IMPL012 | 003 (pedido); 008 se houver cupom por filme |
| 8 | 011 | Relatórios | Vendas, ocupação e desempenho de filmes por parceiro | IMPL010 | 008, 009 |
| 9 | 014 | Frontend | Aplicação **Flutter** (web e mobile, um só código; decisão do usuário, 2026-12-06) (cliente final), com temas e acessibilidade, sobre os contratos atuais (OAuth2 `password` do app); a troca para JWT (006) é transparente para o app | IMPL006/011 | 008, 009 (016/017 para as telas de conta) |

Por que esta ordem:
0. **019** (renomeação) vem antes de tudo: cada spec nova acrescenta código com o nome antigo. Não é upgrade nem
   ferramenta, então não fere o portão.
1. **016** concluída (2026-12-04): CPF na nota, notas do parceiro, registro de acesso, termo 1.1 e usuário MySQL por serviço.
2. **018** corrige lacunas do fluxo de venda atual (nota que fica válida após o estorno, pedido pago sem nota); é
   pequena e mexe no INVOICE, então convém fazer junto ou logo depois da 016.
3. **017** completa a conta do cliente (sem recuperação de senha a plataforma não opera de verdade) e os direitos do
   titular, que dependem das regras de retenção definidas na 016.
4. **008 → 009** são o núcleo do produto (RF002–RF004). Antes da 008 é preciso decidir a questão aberta 1 (dono de
   catálogo, salas e sessões).
5. **010** (promoções) e **011** (relatórios) crescem sobre pedido, catálogo e sessões.
6. **014** (frontend) por último no negócio: precisa do catálogo e das sessões para ter o que mostrar.

### 2. Evolução técnica e modernização (por último)

| Ordem | Nº | Título | Objetivo | IMPL | Depende de |
|---|---|---|---|---|---|
| 10 | 004 | Upgrade de stack (**caminho A**, decidido em 2026-12-04) | Upgrade conservador: Java 11 + Spring Boot 2.3.x + Spring Cloud Hoxton, **mantendo Eureka, Zuul (com o `AccessControlRouterFilter`), Ribbon/Hystrix e o Spring Security OAuth2 legado**. Sem mudança de contrato HTTP nem de código de erro; aceite = os 577 testes e a collection Bruno completa (108/108) iguais antes e depois, um serviço por vez, em branch própria. Troca do Zuul/OAuth2 fora desta spec (BACKLOG; OAuth2 → 006) | IMPL002/003 | 002 |
| 11 | 006 | Autenticação JWT | Tokens JWT assinados (com rotação de chave) e validação local no ROUTER, mantendo Access-Code | IMPL005/015 | 004 |
| 12 | 013 | Segurança | HTTPS, OWASP (XSS/CSRF/SQLi), cookies seguros, rotação de segredos, backup/restore, monitoramento de segurança; usuário MySQL por serviço, se não entrar na 016 (D4) | IMPL015/033 | 006; recebe da 016 a cifra do CPF no USERS e a rotação de chaves |
| 13 | 005 | API-first | Contratos OpenAPI YAML por serviço + openapi-generator (interfaces/DTOs); substituir springdoc gerado | IMPL026 | 004 |
| 14 | 007 | Observabilidade | Prometheus + Grafana (docker), dashboards por serviço; avaliar OpenTelemetry para métricas/traces/logs; atualizar a previsão de hardware (`resources/planning/requisitos-de-hardware.md`, +1–2 GB de observabilidade) | IMPL017/031/032/035 | 004 |
| 15 | 012 | Containerização e ambientes | Imagens Docker por serviço, compose completo, homologação, manifests K8s; transformar a previsão de Kubernetes de `resources/planning/requisitos-de-hardware.md` em requests/limits medidos; bancos conforme `resources/planning/arquitetura-de-dados.md`: 4 grupos de instâncias gerenciadas (Acesso, Clientes, Vendas, Apoio) com primário + réplica e failover, fora do cluster; usuário por serviço; pools dimensionados por réplicas | IMPL016/027–030/036 | 004, 007 (recomendado), 013 (HTTPS) |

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
   premium**. Muda o CINEGATE-PAYMENT e parte da 018. **Futuro (decisão do usuário, 2026-12-06):** opção completa
   de cobrança e pagamento **pela plataforma**, escolhida pelo parceiro que não tem sistema de pagamento ou não quer
   usá-lo (o CINEGATE-PAYMENT atual é a base; BACKLOG). Análise e pontos em aberto:
   [`../business/analise-0001.md`](../business/analise-0001.md) (L6/L7). Specs novas ainda não reservadas.
