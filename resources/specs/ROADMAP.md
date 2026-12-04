# Roadmap — planning-0001 → specs

Mapa entre os requisitos de [`../planning/planning-0001.md`](../planning/planning-0001.md) e as specs. Cada
divergência entre o planning e a stack atual vira uma spec futura; **nada muda no código sem spec aprovada**.

Situação: **existente** (atende), **parcial** (existe base, falta completar), **não iniciado**.

## Requisitos funcionais

| RF | Resumo | Situação | Base atual | Spec |
|---|---|---|---|---|
| RF001 | Compra online, formas de pagamento | parcial | checkout em etapas (reserva 10 min → tipos → confirmação → pagamento), cartão síncrono e PIX assíncrono com estorno (adquirente simulada) + INVOICE + MAILER (spec 003, concluída); conta, login e compra pelo cliente final (spec 015, concluída) | 014 (frontend), BACKLOG (boleto, carteiras) |
| RF002 | Horários e disponibilidade por sala | parcial | sessões e assentos vêm do sistema do parceiro (PARTNER-INTEGRATION); mudanças chegam por eventos do parceiro (spec 003) | 009 |
| RF003 | Gestão de salas (assentos, horários, capacidade) | não iniciado | hoje é responsabilidade do parceiro (questão aberta) | 009 |
| RF004 | Catálogo de filmes | não iniciado | — | 008 |
| RF005 | Integração com terceiros (pagamento, fidelidade, marketing) | parcial | `PartnerConnector` bidirecional (eventos do parceiro via ROUTER com HMAC), `PaymentGateway`, `InvoiceIssuer` (simulados; spec 003) | BACKLOG |
| RF006 | Relatórios e estatísticas | não iniciado | — | 011 |
| RF007 | Personalização da interface | não iniciado | — | 014 |
| RF008 | Promoções, cupons, códigos promocionais | não iniciado | — | 010 |
| RF009 | Redes sociais | não iniciado | — | BACKLOG |
| RF010 | Acessibilidade (legendas, audiodescrição, UI adaptada) | parcial | tipo de ingresso `PCD` e assentos `WHEELCHAIR`/`COMPANION` do parceiro (spec 003) | 008 (metadados) / 014 (UI) |
| RF011 | Segurança (autenticação, criptografia, proteção) | parcial | OAuth2 + Access-Code + filtro do ROUTER; token amarrado ao client do Access-Code, identidade do cliente final (`X-Customer-Id`), senhas BCrypt com bloqueio por tentativas (spec 015) | 006, 013 |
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
| Frontend Angular ou Flutter | não existe | 014 |
| PostgreSQL ou MySQL (começar com MySQL) | MySQL 8 | mantido; migração só via spec |

## Ordem sugerida das próximas specs

Cada linha é escrita com a skill `spec` quando chegar a vez (número reservado).

| Nº | Título | Objetivo | IMPL | Depende de |
|---|---|---|---|---|
| 002 | [Testes de fluxo nas aplicações](002-testes-de-fluxo-nas-aplicacoes.md) (**concluída**) | Substituir os antigos smoke tests externos por testes de fluxo **dentro de cada serviço** (MockMvc + `RouterClient`/clients/gateways mockados, sem banco/rede), cobrindo os fluxos núcleo, usuários e vendas; incluir o SERVICE-DISCOVERY (hoje sem testes) | IMPL025 | — |
| 003 | [Compra em tempo real e integração bidirecional](003-compra-em-tempo-real-e-integracao-bidirecional.md) (**concluída**) | Checkout em etapas (reserva imediata → tipos → quantidade → confirmação → pagamento), tipos/preços do parceiro, expiração de 10 min, PIX assíncrono, estorno, eventos parceiro → plataforma (webhook via ROUTER, assinatura HMAC), reconciliação e credencial interna | IMPL009 | — (testes de fluxo próprios) |
| 015 | [Contas do cliente final](015-contas-do-cliente-final.md) (**concluída**) | Criar conta (dados básicos, CEP, dados pessoais, termo de uso, validação por e-mail), login do cliente final e compra usando o usuário do token; fluxos "sem conta → criar conta" e "não logado → login" do diagrama de compra | IMPL005/015 | 003 |
| 004 | Upgrade de stack (**caminho A**, decidido em 2026-12-04) | Upgrade conservador: Java 11 + Spring Boot 2.3.x + Spring Cloud Hoxton, **mantendo Eureka, Zuul (com o `AccessControlRouterFilter`), Ribbon/Hystrix e o Spring Security OAuth2 legado**. Sem mudança de contrato HTTP nem de código de erro; aceite = os 577 testes e a collection Bruno completa (108/108) iguais antes e depois, um serviço por vez, em branch própria. Troca do Zuul/OAuth2 fora desta spec (BACKLOG; OAuth2 → 006) | IMPL002/003 | 002 |
| 005 | API-first | Contratos OpenAPI YAML por serviço + openapi-generator (interfaces/DTOs); substituir springdoc gerado | IMPL026 | 004 (recomendado) |
| 006 | Autenticação JWT | Tokens JWT assinados (com rotação de chave) e validação local no ROUTER, mantendo Access-Code | IMPL005/015 | 004 |
| 007 | Observabilidade | Prometheus + Grafana (docker), dashboards por serviço; avaliar OpenTelemetry para métricas/traces/logs; atualizar a previsão de hardware (`resources/planning/requisitos-de-hardware.md`, +1–2 GB de observabilidade) | IMPL017/031/032/035 | 004 (OTel) |
| 008 | Catálogo de filmes | Novo serviço de catálogo (sinopse, elenco, duração, classificação, acessibilidade); questão aberta: fonte = plataforma ou parceiro | IMPL008/014 | 003 |
| 009 | Salas, sessões e disponibilidade | Decidir o dono de salas/sessões (plataforma × parceiro) e expor consulta de horários/disponibilidade | IMPL007 | 003, 008 |
| 010 | Promoções e cupons | Cupons/códigos promocionais aplicados no pedido | IMPL012 | 002 |
| 011 | Relatórios | Vendas, ocupação e desempenho de filmes por parceiro | IMPL010 | 008, 009 |
| 012 | Containerização e ambientes | Imagens Docker por serviço, compose completo, homologação, manifests K8s; transformar a previsão de Kubernetes de `resources/planning/requisitos-de-hardware.md` em requests/limits medidos | IMPL016/027–030/036 | 004 |
| 013 | Segurança | HTTPS, OWASP (XSS/CSRF/SQLi), cookies seguros, rotação de segredos, backup/restore, monitoramento de segurança | IMPL015/033 | 006 |
| 014 | Frontend | Aplicação Angular ou Flutter (cliente final), com temas e acessibilidade | IMPL006/011 | 005, 006 |

IMPL018–024 e IMPL037–043 (mobile, recomendação, análise de dados, IA, AR/VR, gamificação, geolocalização) estão
no [`BACKLOG.md`](BACKLOG.md). IMPL034 (caching, balanceamento e otimização de consultas) entra em cada spec de
domínio e na 012.

## Questões abertas

1. **Dono de salas/sessões/catálogo (RF003/RF004).** Hoje o sistema do parceiro é a fonte da verdade (o simulador
   guarda sessões e mapa de assentos). O planning sugere a gestão pela plataforma. Decidir nas specs 008/009.
2. ~~Parceiro → plataforma~~ **Decidido (2026-12-03, spec 003):** o PARTNER-INTEGRATION não é exposto; o parceiro
   entra sempre pelo ROUTER e os eventos são assinados com HMAC (`X-Timestamp` + `X-Signature`).
3. ~~Java 8 × 11 (spec 004)~~ **Decidido (2026-12-04, usuário): caminho A.** Java 11 + Spring Boot 2.3.x + Spring
   Cloud Hoxton, o último trem com Zuul/Ribbon/Hystrix (removidos no Spring Cloud 2020.0). Eureka, Zuul e o OAuth2
   legado são mantidos, e a plataforma não pode mudar de comportamento. Descartado por ora: caminho B (Java 17 +
   Boot 3 + Spring Cloud Gateway + novo servidor de autorização), que reescreveria o ROUTER e o AUTHORIZATOR; fica no
   BACKLOG como spec futura, só se o usuário pedir. Ressalva conhecida: o Hoxton está fora de suporte (sobrevida, não
   solução definitiva).
