# Backlog

Melhorias encontradas fora de escopo e requisitos de longo prazo. Itens daqui só viram código depois de uma spec
aprovada (ver [`README.md`](README.md)). Itens com spec reservada ficam no [`ROADMAP.md`](ROADMAP.md).

## Requisitos de longo prazo (planning-0001)

| Item | Origem | Observação |
|---|---|---|
| Integração com redes sociais (compartilhar filmes, horários, promoções) | RF009 / IMPL013 | depende de 008/010 |
| Aplicativos móveis | RF014 / IMPL018 / IMPL037 | depois do frontend (014) e do API-first (005) |
| Recomendação de filmes | RF015 / IMPL019 / IMPL038 | depende do catálogo (008) e de histórico de compras |
| Análise de dados de comportamento | RF016 / IMPL020 / IMPL039 | depois dos relatórios (011) |
| Inteligência artificial (recomendação personalizada) | RF017 / IMPL021 / IMPL040 | depois da recomendação |
| Realidade aumentada/virtual | RF018 / IMPL022 / IMPL041 | exploratório |
| Gamificação (desafios, conquistas, recompensas) | RF019 / IMPL023 / IMPL042 | depende de fidelidade |
| Geolocalização (cinemas próximos) | RF020 / IMPL024 / IMPL043 | exige endereço/coordenadas dos cinemas (003/009) |
| Sistemas de fidelidade e marketing | RF005 / IMPL009 | via conectores, como `PartnerConnector` |
| Outras formas de pagamento (Pix, boleto, carteiras) | RF001 | evolução do `PaymentGateway` |
| Opção completa de cobrança e pagamento pela plataforma (parceiro sem sistema de pagamento próprio ou que não quer usá-lo) | RF001 / RF005 | decisão do usuário de 2026-12-06: opção escolhida pelo parceiro; o padrão é o parceiro cobrar e informar o status (ROADMAP, questão 6). Base: CINEGATE-PAYMENT atual (`PaymentGateway`, cartão, PIX, estorno). Exige repasse ao parceiro e conciliação, adquirente/subadquirente real, PCI DSS, chargeback/antifraude, nota e LGPD do pagador. Spec própria depois da cobrança pelo parceiro; ver `resources/business/analise-0001.md` (L6) |
| Testes de carga e Selenium | IMPL025 | depois do frontend (014) e da containerização (012) |
| Kit de homologação do parceiro (collection que valida o sistema de um parceiro contra o contrato esperado pela plataforma: sessões, reserva, confirmação, liberação, eventos HMAC e cobrança) | RF005 / IMPL025 | decisão do usuário de 2026-12-06: fora da spec 022; retomar com o onboarding do parceiro (análise 0002) |
| Verificação do titular na entrada sem revelar dados (parceiro envia código do ingresso + CPF apresentado e recebe só `{"match": bool}`; limite de tentativas; registro de acesso sem o CPF tentado) | RF011 / IMPL015/033 | tirada da spec 016 (D1 do usuário, 2026-12-04); retomar com meia-entrada ou ingresso nominal. Desenho no histórico da 016 (antigo R8: `POST /partners/me/tickets/{code}/holder-check`, `document-check` interno no USERS, titular do ingresso no ORDER) |

## Melhorias técnicas

| Item | Observação |
|---|---|
| Restrição por método HTTP nas rotas do Access-Code (`allowedRoutes`/`anonymousRoutes`) | spec 015 resolveu o caso do app com padrões `*`/`$`; métodos tornariam as regras mais finas (ex.: app só com `GET` no PARTNER-INTEGRATION) |
| Remover os endereços (USER-ADDRESSES) quando o usuário é removido no USERS | hoje ficam órfãos; achado na spec 015 (o `DELETE /users/{id}` já remove a credencial do cliente) — **reservado na spec 017** (ROADMAP, 2026-12-04) |
| Mensageria/eventos entre serviços (ex.: pedido pago → nota/e-mail assíncronos) | hoje é tudo síncrono via ROUTER |
| Upgrade completo da stack ("caminho B"): Java 17 + Spring Boot 3 + Spring Cloud atual, Zuul → Spring Cloud Gateway (reescrever o `AccessControlRouterFilter`) e servidor de autorização novo | descartado por ora em 2026-12-04 (decisão do usuário pelo caminho A na spec 004: manter Eureka/Zuul/OAuth2); só vira spec se o usuário pedir. Motivo para voltar ao tema: o Spring Cloud Hoxton está fora de suporte |
| Avaliar migração MySQL → PostgreSQL | o planning permite; só se houver necessidade |
| Trocar assentos de um pedido em andamento | fora da spec 003 (hoje: cancelar e criar outro pedido) |
| Cancelar a nota fiscal no estorno | fora da spec 003 — **reservado na spec 018** (ROADMAP, 2026-12-04) |
| Comprovação de meia-entrada (estudante/idoso/PcD) | fora da spec 003 — **reservado na spec 016 (D1)** (ROADMAP, 2026-12-04) |
| Tempo real para o navegador (SSE/WebSocket do mapa de assentos) | depois do frontend (014) |
| README em inglês | `README-EN.md` foi removido; recriar quando a documentação estabilizar |
| Idioma do cliente (i18n do conteúdo do cliente final) | decisão do usuário de 2026-12-05: os textos do cliente e os que geram produto físico ou documento dele (e-mails de validação, ingressos e sessão cancelada; termo de uso; ingressos; descrição da nota; PDFs e impressos futuros) seguem o idioma selecionado pelo usuário. Exige: preferência de idioma na conta (USERS, com padrão `pt-BR`, e talvez `Accept-Language` para o anônimo); textos fora do código, em recursos por locale (`messages_<locale>`, `terms-<versão>_<locale>.md`); o ORDER e o USERS passando o idioma ao montar e-mail e ingresso; `GET P/accounts/terms` por idioma. Atenção: a nota fiscal brasileira (NFS-e) tem regras próprias de idioma, então definir na spec se a descrição da nota segue o usuário ou fica em pt-BR por obrigação fiscal. Candidata a entrar na spec 017 (conta) ou a ganhar spec própria antes da 014 (frontend) |
| Renomear identificadores de contrato em português | o que sobrou da tradução geral (**spec 021**, 2026-12-06; D3): (1) colunas `cep`, `logradouro`, `complemento`, `bairro`, `localidade`, `uf`, `ibge`, `gia`, `ddd` e `siafi` da tabela `address_service_demo` (POSTAL-CODE), que copiam os campos do ViaCEP e aparecem na resposta da API (`AddressResponseDto`); renomear muda o contrato HTTP, os seeds, a Bruno e o consumidor USER-ADDRESSES; (2) códigos de tipo de ingresso do parceiro (`INTEIRA`, `MEIA_ESTUDANTE`, `MEIA_IDOSO`), que vêm do sistema do parceiro e aparecem nas respostas do PARTNER-INTEGRATION e do ORDER. Cada um exige spec própria. Os textos do cliente final (e-mails, termo, ingressos, descrição da nota) ficam no item "Idioma do cliente" (D1 da 021) |
| Idempotency key no estorno junto à adquirente | spec 003, fase 4: com adquirente real, evita estorno duplo se a gravação falhar após o estorno — **reservado na spec 018** (ROADMAP, 2026-12-04) |
| Reemitir nota de pedidos `PAID` sem nota na reconciliação do ORDER | spec 003, fase 6: hoje depende de um novo aviso do PAYMENT — **reservado na spec 018** (ROADMAP, 2026-12-04) |
| Consultar o estado da reserva no parceiro antes de compensar | spec 022 (19 Partner Faults): após um timeout na confirmação, o ORDER libera a reserva e estorna; se o parceiro real já tiver aplicado a confirmação, a liberação falha e o assento fica vendido sem pedido. Exige uma operação de consulta da reserva no `PartnerConnector` (e na reconciliação) |
| Cenários de carga e requisições simultâneas | spec 022: a disputa de assento é testada em sequência; a corrida real (lock otimista do simulador → 409) só tem teste de serviço. Junto com "Testes de carga e Selenium" |
| Executor da collection Bruno no CI (bru CLI) | spec 003, fase 7: a verificação ponta a ponta foi manual (plataforma local). Decisão do usuário de 2026-12-06 (spec 022): espera o portão; muda a política "sem smoke tests externos" |
| Mensagem única no login do cliente e limite de tentativas por IP | spec 015, fase 1: hoje o `invalid_grant` diz se o e-mail tem conta (necessário para o fluxo "sem conta → criar conta") |
| Troca do e-mail do cliente final (com nova validação e atualização da credencial no AUTHORIZATOR) | spec 002, B5: hoje o CRUD do operador recusa (`2010`) e o perfil (`/accounts/me`) não altera o e-mail — **reservado na spec 017** (ROADMAP, 2026-12-04) |
| MAILER: gravar como `FAILED` também falhas que não sejam `MailException` (ex.: endereço inválido) | spec 002, fase 0: hoje respondem `4099` sem histórico — **reservado na spec 018** (ROADMAP, 2026-12-04) |
| Remover as verificações de e-mail (`user_email_verifications`) ao remover o usuário | spec 002, fase 0: hoje ficam órfãs (o token responde `2005`, sem efeito para o cliente) — **reservado na spec 017** (ROADMAP, 2026-12-04) |
| Bloqueio por tentativas no login do operador (`password` do `operator_authorizator`), como o do cliente final (`failedAttempts`/`lockedUntil`), e fim do caminho de senha em texto puro legado (`isValidCredentials`) | análise de 2026-12-04 (após a spec 016): hoje o operador, que alcança todas as rotas, não tem bloqueio, e o código ainda aceita senha sem hash |
| Papéis do operador aplicados nas rotas (`ROLE_ADMIN`/`ROLE_USER`/`ROLE_CLIENT` existem no `operator_authorizator`, mas nenhum serviço nem o ROUTER os confere) | análise de 2026-12-04: `OAUTH2DEMO_USER` pode o mesmo que o `ADMIN`; o `XYZ-123` tem `allowedRoutes` vazio (todas). Definir a matriz papel × rota (ex.: no ROUTER, a partir das authorities do `check_token`) |
| Secrets dos clients OAuth2 com hash (hoje em base64, reversível, comparados com `NoOpPasswordEncoder`), rotação e limite de tentativas no `client_credentials` (parceiro e conta interna) | análise de 2026-12-04: ligado à spec 013 (segredos/cifra) e à 006 (troca do OAuth2 legado); também o basic do Access-Code na tabela do ROUTER |
