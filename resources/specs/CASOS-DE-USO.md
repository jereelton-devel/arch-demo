# Casos de uso da plataforma CineGate

Documento vivo. Substitui a antiga matriz de casos de uso (`MATRIZ-CASOS-DE-USO.md`, spec 022, removida em
2026-12-07): reúne os casos de uso da plataforma (os já implementados e os planejados), cada um com os passos, a
situação e a cobertura de testes. **Toda spec que cria ou muda um caso de uso atualiza este documento** (regra do
`AGENTS.md`). Caso novo recebe o próximo número livre (`UC-NNNN`); o número de um caso nunca é reaproveitado.

## Termos

| Termo | Quem é | No código e nas specs técnicas |
|---|---|---|
| **Usuário** | Pessoa que compra ingressos pelo app CineGate. **Visitante** = usuário sem login | cliente final, `customer` (app `APP-WEB`) |
| **Cliente** (ou **parceiro**) | Dono do cinema, que vende os ingressos pela plataforma (`resources/business/cinegate.md`) | parceiro, `partner`, `PTN-*` |
| **Sistema do cliente** | Sistema de bilheteria e cobrança do cinema, integrado à plataforma | sistema do parceiro (simulado: PARTNER-SIMULATOR + Cine Demo) |
| **Operador** | Equipe da plataforma que acompanha a operação | client `cinegate_client_1`; console na spec 035 |
| **Plataforma** | O próprio CineGate: jobs, callbacks e regras automáticas | conta interna `SYS-INTERNAL` |

## Como ler

Cada caso de uso tem um título, os **passos** (subpassos indentados) e, ao final:
- **Situação:** ✅ implementado · ⚠️ parcial (o que falta está descrito) · 🕓 planejado (spec que o entrega) ·
  ❓ a decidir.
- **Cobertura:** **Fluxo** = testes dentro dos serviços e dos frontends (`./mvnw clean package`, `flutter test`,
  `npm test`); **Bruno** = pasta da collection `resources/support/bruno/cinegate`, com a plataforma no ar; **Tela** =
  capturas da verificação no navegador em `evidencias/<spec>/`.
- **Antes:** ids da matriz antiga (UC1, CP3, VT9...), que specs concluídas e pastas Bruno ainda citam.

## Índice

| Grupo | Casos |
|---|---|
| [1. Cliente: cadastro e configuração](#1-cliente-cadastro-e-configuração) | UC-0001, UC-0002, UC-0005 a UC-0007 |
| [2. Usuário: conta](#2-usuário-conta) | UC-0003, UC-0008 a UC-0013 |
| [3. Usuário: vitrine](#3-usuário-vitrine) | UC-0014 a UC-0019 |
| [4. Usuário: compra](#4-usuário-compra) | UC-0004, UC-0020 a UC-0032 |
| [5. Cliente: operação do cinema](#5-cliente-operação-do-cinema) | UC-0033 a UC-0042 |
| [6. Operador](#6-operador) | UC-0043 a UC-0046 |
| [7. Plataforma: integração, falhas e consistência](#7-plataforma-integração-falhas-e-consistência) | UC-0047 a UC-0056 |
| [8. Plataforma: segurança e serviços de apoio](#8-plataforma-segurança-e-serviços-de-apoio) | UC-0057 a UC-0062 |
| [9. Negócio da plataforma](#9-negócio-da-plataforma) | UC-0063 a UC-0067 |
| [Resumo](#resumo) | situação por grupo |

---

## 1. Cliente: cadastro e configuração

### UC-0001 - Cadastro de Cliente/Parceiro na plataforma

- O cliente acessa o portal do parceiro
- O cliente executa o cadastro da empresa
  - Informa a razão social, o CNPJ e o nome fantasia
  - Informa o responsável e o contato, e valida o e-mail
  - Aceita o contrato e os termos da plataforma
- O cliente informa os cinemas da empresa
  - Nome e endereço de cada cinema (CEP completa o endereço)
- O cliente escolhe a forma de integração
  - Sistema próprio (o cinema já tem bilheteria e cobrança e integra pela API)
  - Sistema hospedado na plataforma (`connectorType=PLATFORM`, decisão da spec 008)
- O cadastro fica pendente de aprovação (UC-0005)
- Aprovado, o cliente recebe as credenciais
  - Client OAuth2 de parceiro, Access-Code, chave `X-Api-Key` e segredo da assinatura dos eventos
- O cinema aparece no app quando tiver sessões publicadas (UC-0033)

**Situação:** 🕓 spec 029, etapa 1 (bloco 1 do ROADMAP). Hoje os clientes são criados por seed: `CINE-DEMO` (São
Paulo) e `CINE-CENTRO` (Rio de Janeiro).
**Cobertura:** —

### UC-0002 - Cadastro de dados do Cliente/Parceiro na plataforma

- O cliente executa o cadastro dos dados do cinema
  - Nome, endereço, contato e capacidade
- O cliente executa o cadastro de salas
  - Desenha a sala no estúdio ou parte de um modelo da biblioteca
  - Marca os tipos de assento (comum, PCD, acompanhante, VIP)
  - Vincula os códigos dos assentos aos do sistema dele
- O cliente executa o cadastro de filmes
  - Escolhe o filme no catálogo da plataforma ou informa a ficha (sinopse, classificação, gêneros, elenco, trailer)
  - Envia o cartaz e o banner
- O cliente executa o cadastro de sessões
  - Filme, sala, data, horário de início e fim, e preços por tipo de ingresso
- As cidades vêm do endereço dos cinemas cadastrados pelo cliente (UC-0015)
  - Não há cadastro de cidades: cadastrar um cinema numa cidade nova já coloca essa cidade no app

**Situação:** 🕓 por partes. Salas: spec 009 (CINEGATE-ROOM-EDITOR) e 029 etapa 2. Filmes: catálogo da spec 008. Sessões
hospedadas: 008/032. Hoje sessões, salas, ficha e mídia vêm do **sistema do cliente** (UC-0033). Cidades:
derivadas do endereço do cinema, sem cadastro próprio (decisão do usuário, 2026-12-07).
**Cobertura:** —

### UC-0005 - Aprovação do cadastro do Cliente pelo Operador

- O operador vê os cadastros pendentes no console
- O operador confere a empresa (CNPJ) e os cinemas
- O operador aprova ou recusa com o motivo
  - Aprovado: as credenciais são geradas e enviadas ao cliente (UC-0001)
  - Recusado: o cliente recebe o motivo por e-mail e pode corrigir o cadastro

**Situação:** 🕓 specs 029 (etapa 1) e 035 (console de operação).
**Cobertura:** —

### UC-0006 - Cliente gerencia as credenciais de integração

- O cliente vê no portal as credenciais ativas
- O cliente gera uma nova chave ou um novo segredo
  - A credencial antiga continua válida por um período de transição
- O cliente revoga a credencial antiga

**Situação:** 🕓 spec 029, etapa 2. Hoje as credenciais são de demonstração, configuradas no seed.
**Cobertura:** —

### UC-0007 - Plataforma atende vários cinemas, isolados entre si

- Cada cinema usa a própria chave e as próprias credenciais
- Um cinema não vê sessão, reserva, cobrança nem evento de outro
- Cada cinema assina os próprios eventos e a plataforma os aceita com as credenciais dele

**Situação:** ✅ (spec 036: dois cinemas no mesmo simulador, escolhidos pela `X-Api-Key`).
**Cobertura:** Fluxo `TenantIsolationTest`, `TenantsTest`, `PlatformNotifierTest` · Bruno 22 (03) · Tela 036/11.
**Antes:** VT8.

---

## 2. Usuário: conta

### UC-0003 - Cadastro de Usuário (Cliente Final)

- O usuário faz o cadastro na plataforma
  - O usuário preenche os dados básicos
    - Nome completo, e-mail, CPF, senha (mínimo de 8 caracteres, com letras e números)
    - Celular e nascimento (opcionais)
    - CEP (completa o endereço), número e complemento
  - O usuário lê e aceita os termos de uso vigentes
  - O usuário recebe o e-mail de validação
- O usuário valida o e-mail pelo link
- O usuário finaliza o cadastro e já pode entrar (UC-0008)
- Variação: o usuário cria a conta e desiste de comprar; a conta continua ativa

**Situação:** ✅ (spec 015; tela na 014).
**Cobertura:** Fluxo `AccountFlowTest`, `TermsFlowTest` · Bruno 16, 18 (02, 07) · Tela 014/02–04.
**Antes:** UC1, UC1b.

### UC-0008 - Login do usuário

- O usuário informa o e-mail e a senha
  - Senha errada repetidas vezes bloqueia a conta por um tempo
  - E-mail não validado não entra
- A sessão é renovada sozinha enquanto o usuário usa o app
- O usuário sai da conta

**Situação:** ✅ (spec 015).
**Cobertura:** Fluxo `AccountFlowTest`; OAuth2 fora dos testes de fluxo (UC-0057) · Bruno 16, 18 (03) · Tela 014/06.
**Antes:** UC2.

### UC-0009 - Usuário vê e atualiza o perfil

- O usuário abre o perfil
- O usuário altera os dados pessoais e o endereço
- O CPF aparece mascarado

**Situação:** ✅ (spec 015).
**Cobertura:** Fluxo `AccountFlowTest` · Bruno 16 · Tela 014/14.
**Antes:** UC4.

### UC-0010 - Usuário aceita a nova versão dos termos de uso

- A plataforma publica uma nova versão dos termos
- No próximo acesso, o app pede o aceite antes de continuar
- O usuário lê e aceita; o aceite fica registrado com a versão e a data

**Situação:** ✅ (specs 015 e 016).
**Cobertura:** Fluxo `TermsAcceptanceFlowTest` · Bruno 16 · Tela: só no teste de widget.
**Antes:** UC4.

### UC-0011 - Usuário recupera ou troca a senha e troca o e-mail

- O usuário pede a recuperação da senha
  - Recebe um link por e-mail, válido por tempo limitado
  - Define uma nova senha
- O usuário logado troca a senha informando a atual
- O usuário troca o e-mail
  - O novo e-mail precisa ser validado antes de valer

**Situação:** 🕓 spec 017.
**Cobertura:** —
**Antes:** lacuna do UC4.

### UC-0012 - Usuário exporta os dados pessoais (LGPD)

- O usuário pede a exportação no perfil
- A plataforma reúne os dados de todos os serviços que os guardam
- O usuário recebe o arquivo

**Situação:** 🕓 spec 017.
**Cobertura:** —

### UC-0013 - Usuário exclui a conta e os dados (LGPD)

- O usuário pede a exclusão e confirma
- Cada serviço que guarda dado do usuário exclui, anonimiza ou retém o dado pela obrigação legal (por exemplo, a
  nota fiscal)
- A exclusão fica registrada na auditoria: quem pediu, quando e o que cada serviço fez, sem o dado excluído
- O usuário recebe a confirmação por e-mail

**Situação:** ⚠️ a rota interna de exclusão da credencial já existe (`InternalCustomerFlowTest`); o fluxo completo vem
pelas specs 017 e 024 (CINEGATE-AUDIT).
**Cobertura:** Fluxo `InternalCustomerFlowTest` (parcial).
**Antes:** UC4.

---

## 3. Usuário: vitrine

### UC-0014 - Visitante navega pela vitrine

- O visitante acessa o app (site)
- O visitante navega pelo menu: Em cartaz, Cinemas, Cidades e Preços
  - No celular, o menu fica numa gaveta lateral
- O visitante vê os destaques no banner e um cartão por filme
- O visitante usa o rodapé (navegação, conta e termos de uso)
- Listas longas são paginadas (20 por página, a página fica no endereço)

**Situação:** ✅ (specs 014 e 036).
**Cobertura:** Fluxo `storefront_screens_test` (menu, gaveta, rodapé, paginação) · Tela 036/01, 07–08, 14–18.
**Antes:** VT1, VT7.

### UC-0015 - Visitante escolhe a cidade

- Na primeira visita, o app convida o visitante a escolher a cidade
- O visitante escolhe pelo seletor ou pela página Cidades
- A escolha fica no navegador e filtra Em cartaz, Cinemas e Preços
- O visitante pode trocar ou limpar a cidade a qualquer momento

**Situação:** ✅ (spec 036). Busca por proximidade (geolocalização): BACKLOG.
**Cobertura:** Fluxo `PartnerFlowTest` (`?city=&state=`, `8000`), `storefront_test`, `storefront_screens_test` ·
Bruno 22 (01) · Tela 036/02–03, 05.
**Antes:** VT2.

### UC-0016 - Visitante vê a página do filme

- O visitante clica no filme em Em cartaz
- O app mostra o banner, o cartaz e a ficha do filme
  - Título e título original
  - Classificação indicativa com as cores oficiais e os descritores
  - Gêneros, duração, ano e país
  - Sinopse (no desktop à direita, no celular embaixo; "Ler mais" quando é longa)
  - Direção, elenco e distribuidora
  - Campo que o cinema não enviou não aparece
- O visitante assiste ao trailer (vídeo no app ou link externo)
- O visitante vê os cinemas que exibem o filme, os da cidade escolhida primeiro, cada um com os horários

**Situação:** ✅ (spec 036, R4 e R14).
**Cobertura:** Fluxo `MovieDetailsTest` (simulador e PARTNER-INTEGRATION), `SimulatorConnectorTest`, `PartnerFlowTest`,
`storefront_test`, `storefront_screens_test` · Bruno 22 (05) · Tela 036/12–13, 19–23.
**Antes:** VT3, VT9.

### UC-0017 - Visitante vê os cinemas e como chegar

- O visitante abre Cinemas e vê cada cinema com o endereço
- O visitante abre o mapa externo ("Como chegar")
- O visitante abre a página do cinema e vê as sessões por filme

**Situação:** ✅ (spec 036).
**Cobertura:** Fluxo `CinemaAddressTest`, `PartnerFlowTest`, `storefront_screens_test` · Bruno 22 (01) · Tela 036/05.
**Antes:** VT4.

### UC-0018 - Visitante consulta os preços

- O visitante abre Preços
- O app mostra a faixa de preço por cinema e tipo de ingresso (inteira, meia, PCD...)
- O app mostra o bloco VIP como "em breve" (UC-0029)

**Situação:** ✅ (spec 036). A regra do VIP fica para a spec 037.
**Cobertura:** Fluxo `storefront_test` (faixas), `storefront_screens_test` · Tela 036/06.
**Antes:** VT5.

### UC-0019 - Mídia do filme enviada pelo cliente

- O cliente envia o cartaz (2:3) e o banner (16:9: imagem, GIF ou vídeo) com a sessão
- A plataforma repassa só a URL, sem baixar nem guardar
  - URL inválida é recusada pelo sistema do cliente (`9022`) ou descartada pela plataforma
- Sem mídia, o app mostra o cartaz e o banner padrão

**Situação:** ✅ (spec 036). Proxy e moderação da mídia: BACKLOG.
**Cobertura:** Fluxo `MediaUrlTest`, `DemoFlowTest`, `SimulatorConnectorTest`, `PartnerFlowTest`,
`storefront_screens_test`, `media.spec.ts` · Bruno 22 (02) · Tela 036/01, 04, 11.
**Antes:** VT6.

---

## 4. Usuário: compra

### UC-0004 - Usuário comprando algum ingresso

- O usuário acessa a plataforma (UC-0014)
- O usuário navega e encontra o filme que deseja assistir (UC-0016)
- O usuário escolhe a cidade onde vai assistir (UC-0015)
- O usuário escolhe o cinema
- O usuário escolhe a data e o horário
  - Clica em "Comprar", logo abaixo do horário, da data e do preço
- O usuário escolhe os assentos no mapa da sala
  - O mapa mostra livres, ocupados, PCD e acompanhante
  - Sem login, o app pede o login e volta com os assentos escolhidos (UC-0020)
- A plataforma reserva os assentos no sistema do cliente
  - A reserva tem prazo (10 min) e um cronômetro na tela
  - A repetição da reserva devolve o mesmo pedido (`Idempotency-Key`)
- O usuário escolhe o tipo de ingresso de cada assento (inteira, meia...) e confere o total
- O usuário clica em finalizar
- O sistema redireciona para o serviço do cliente
  - Cartão: abre o checkout do cliente
  - PIX: mostra o QR do cliente (UC-0021)
- O cliente cobra o usuário
  - Nenhum dado pessoal vai da plataforma ao cliente (só reserva, valor, meio e prazo)
- O usuário paga o ingresso
  - O que o usuário digita (cartão, CPF da nota) vai direto ao cliente
- O cliente confirma o pagamento
  - O cliente vende os assentos junto com o pagamento
- O usuário recebe o comprovante de pagamento do cliente
- A plataforma fica sabendo do sucesso (evento `CHARGE_PAID`)
- A plataforma gera o comprovante (ingresso; não vale como comprovante de pagamento)
  - Ingressos por e-mail, com o titular mascarado
  - O número da nota do cliente aparece no pedido quando chega (`INVOICE_ISSUED`)

**Situação:** ⚠️ implementado até os ingressos por e-mail (specs 003, 015, 026, 034, 036). O ingresso com QR, o PDF e
o comprovante simbólico verificável vêm na spec 028. O comprovante de pagamento do cliente hoje é só a tela de
aprovação do checkout simulado.
**Cobertura:** Fluxo `OrderFlowTest` (`cardCheckoutInThePartner`), `OrderServiceTest`, `ChargeFlowTest`,
`PartnerEventFlowTest`, `CheckoutFlowTest`, `CardPaymentTest`, `checkout.spec.ts` · Bruno 08, 09, 16, 17, 18
(01–03), 21 · Tela 014/01–10, 034/02–06, 036/25–27.
**Antes:** UC1, UC2, CP1, CP2, CP3, SP1, VT3, VT10.

### UC-0020 - Visitante tenta comprar sem login

- O visitante escolhe os assentos e clica em reservar
- O app pede o login ("Entre para reservar")
- O visitante entra ou cria a conta (UC-0003)
- O app volta à sessão com os assentos escolhidos e a compra segue (UC-0004)

**Situação:** ✅ (specs 014 e 015; o ROUTER recusa a rota com `50013`).
**Cobertura:** Fluxo `AccessControlRouterFilterChecksFlowTest` · Bruno 16, 18 (01) · Tela 014/05–06b.
**Antes:** UC3.

### UC-0021 - Usuário paga com PIX

- O usuário escolhe PIX ao finalizar
- O app mostra o QR e o copia e cola do cliente, com o prazo
- O usuário paga no app do banco
  - O pedido pendente de PIX não pode ser cancelado pelo usuário
- O app consulta até o pagamento ser confirmado
- A nota do cliente pode chegar depois (`INVOICE_ISSUED`)
- Variação: o banco recusa o pagamento (UC-0023)

**Situação:** ✅ (specs 026 e 034: banco simulado no Cine Demo).
**Cobertura:** Fluxo `OrderFlowTest`, `InternalOrderFlowTest`, `OrderEventServiceTest`, `CheckoutFlowTest`,
`pix.spec.ts` · Bruno 13, 18, 21 (04) · Tela 014/09–10, 034/07–08.
**Antes:** CP5, SP2.

### UC-0022 - Usuário reserva e desiste (cancela antes de pagar)

- O usuário reserva os assentos
- O usuário cancela o pedido antes de pagar
- Os assentos voltam a ficar livres no sistema do cliente

**Situação:** ✅
**Cobertura:** Fluxo `OrderFlowTest` · Bruno 08, 18 (04) · Tela 014/18–19.
**Antes:** UC2b.

### UC-0023 - Pagamento recusado

- O usuário paga com cartão ou PIX
- O cliente recusa o pagamento (`CHARGE_REFUSED`)
- O pedido é cancelado e os assentos são liberados
- O app mostra o motivo no pedido cancelado

**Situação:** ✅ (o motivo na tela não foi visto no navegador).
**Cobertura:** Fluxo `OrderFlowTest`, `OrderEventServiceTest` · Bruno 10.
**Antes:** CP4.

### UC-0024 - Reserva ou cobrança expira

- O usuário reserva e abandona, ou não paga dentro do prazo
- A reserva expira no sistema do cliente (evento) e o pedido é cancelado sem ação do usuário
  - Antes do pagamento, nenhuma cobrança é pedida
  - A cobrança pendente expira junto com a reserva (`CHARGE_EXPIRED`)
- O app recarrega o pedido quando o cronômetro chega a zero

**Situação:** ✅ (o cronômetro está coberto só no teste de widget).
**Cobertura:** Fluxo `OrderFlowTest` (`expiredReservationCancelsTheOrder`), `PartnerEventFlowTest`,
`InternalOrderFlowTest`, `ChargeServiceTest` · Bruno 18 (05), 20.
**Antes:** UC2c, CP6.

### UC-0025 - Pagamento depois do prazo (estorno automático)

- O usuário paga depois do prazo ou com o pedido já cancelado
- Os assentos não são vendidos
- O pedido fica cancelado (`EXPIRED`), marcado com o pagamento tardio
- A plataforma pede o estorno ao cliente e a nota é cancelada pelo cliente (`INVOICE_CANCELED`)

**Situação:** ✅ (spec 018; o aviso no pedido não foi visto no navegador).
**Cobertura:** Fluxo `OrderEventServiceTest`, `OrderFlowTest` (`lateChargeIsRefundedByThePartner`),
`ChargeServiceTest` · Bruno 20 (06).
**Antes:** CP8.

### UC-0026 - Compra com a sessão em andamento

- O usuário escolhe uma sessão que já começou
- O app mostra "começou há X min"; perto do fim, "vendas encerradas"
  - A venda fecha 40 min antes do fim da sessão (`5025`)
- O usuário aceita a entrada atrasada antes de reservar (`5026`)
- A venda só é aceita com a sala pelo menos 60% livre (`5027`)
- A cobrança pode ser pedida até 30 min antes do fim

**Situação:** ✅ (spec 033).
**Cobertura:** Fluxo `SalesRulesTest`, `OrderFlowTest`, `SimulatorConnectorTest` · Bruno 08, 18 (08) · Tela 014/01 e
teste de widget.
**Antes:** CP10.

### UC-0027 - Usuário cancela a compra paga (arrependimento)

- O usuário abre o pedido pago
- O usuário cancela em até 15 min depois da compra, informando o motivo
  - Sem motivo: `5000`; fora da janela: `5028`
- A plataforma pede o estorno ao cliente; o pedido fica `REFUNDED`
- O cliente cancela a nota; o usuário recebe o e-mail do estorno

**Situação:** ✅ (spec 033).
**Cobertura:** Fluxo `OrderFlowTest`, `SalesRulesTest`, `OrderEntityTest` · Bruno 08, 18 (08) · Tela 014/10–12.
**Antes:** CP11.

### UC-0028 - Dois usuários disputam o mesmo assento

- Dois usuários escolhem o mesmo assento ao mesmo tempo
- Só um consegue a reserva; o outro recebe a mensagem e o mapa é recarregado
- Nunca há venda dupla

**Situação:** ✅ Teste de carga com requisições simultâneas de verdade: BACKLOG.
**Cobertura:** Fluxo `SimulatorFlowTest` (lock otimista, `9003`) · Bruno 20 · Tela: teste de widget.
**Antes:** CP7.

### UC-0029 - Usuário compra com preço VIP ou com cupom

- O usuário VIP vê e paga o preço VIP do cinema
- O usuário informa um cupom no pedido
  - A plataforma valida o cupom e aplica o desconto
  - Fica registrado quem paga o desconto (cinema ou plataforma)

**Situação:** 🕓 specs 037 (VIP) e 010 (cupons).
**Cobertura:** —

### UC-0030 - Usuário acompanha os pedidos

- O usuário abre Meus pedidos (paginado pelo servidor)
- O usuário vê o status, os ingressos e o número da nota de cada pedido
- O usuário só vê os próprios pedidos (pedido de outro: 404)

**Situação:** ✅ (specs 015 e 036).
**Cobertura:** Fluxo `OrderFlowTest`, `AccessControlRouterFilterFlowTest` (`50012`), `api_client_test`,
`storefront_screens_test` · Bruno 16, 18 (06), 22 (04) · Tela 014/13, 036/09–10.
**Antes:** UC6, VT7.

### UC-0031 - Usuário recebe e apresenta o ingresso

- O usuário recebe os ingressos por e-mail depois do pagamento
- O usuário abre o ingresso com QR (só o código) no app ou baixa o PDF
- O usuário apresenta o ingresso na entrada do cinema (UC-0039)

**Situação:** ⚠️ o e-mail de ingressos existe (spec 003); QR, PDF e check-in vêm na spec 028.
**Cobertura:** Fluxo `OrderFlowTest` (e-mail de ingressos) · Bruno 09.

### UC-0032 - Dados pessoais do usuário protegidos na compra (LGPD)

- O pedido de cobrança enviado ao cliente não leva nenhum dado pessoal
- O CPF da nota, se o usuário quiser, é informado por ele no checkout do cliente
- O titular aparece mascarado no e-mail; o CPF nunca vai inteiro a log

**Situação:** ✅ (specs 016 e 026).
**Cobertura:** Fluxo `OrderFlowTest` (`confirmIgnoresTheOldInvoiceChoice`,
`ticketsEmailMasksTheHolderAndWaitsForTheInvoice`), `SimulatorConnectorTest` · Bruno 17 · Tela 014/17.
**Antes:** UC5.

---

## 5. Cliente: operação do cinema

### UC-0033 - Cliente publica sessões, ficha e mídia do filme

- O cliente cria a sessão no sistema dele (filme, sala, horário de início e fim, preços)
- O cliente informa o cartaz, o banner e a ficha do filme (todos os campos opcionais)
  - Ficha inválida é recusada pelo sistema do cliente (`9023`)
- A plataforma consulta as sessões e repassa a ficha saneada campo a campo
- A sessão aparece no app (UC-0016)

**Situação:** ✅ pelo sistema do cliente (Cine Demo, specs 034 e 036). Publicação direto na plataforma: UC-0002.
**Cobertura:** Fluxo `ShowtimeServiceTest`, `DemoFlowTest`, `DemoDataLoaderTest`, `SimulatorConnectorTest`,
`PartnerFlowTest`, `movie.spec.ts`, `showtime-detail.spec.ts` · Bruno 22 (02, 05) · Tela 036/11, 24.
**Antes:** VT6, VT9.

### UC-0034 - Cliente acompanha reservas e cobranças

- O cliente entra no back-office com a chave dele
- O cliente vê as sessões, o mapa da sala e as reservas
- O cliente vê as cobranças: status, nota, estorno e nota cancelada
- As consultas funcionam mesmo com os controles de demonstração desligados

**Situação:** ✅ (spec 034). Login de operador do cinema: portal real na spec 032.
**Cobertura:** Fluxo `BackOfficeFlowTest`, `charges.spec.ts`, `showtime-detail.spec.ts` · Bruno 21 (05) · Tela
034/09–12.
**Antes:** SP3.

### UC-0035 - Cliente vende no balcão

- O cliente vende um assento livre na bilheteria
- O sistema do cliente avisa a plataforma (evento) e o assento aparece ocupado no app
- A venda de um assento reservado pela plataforma é recusada

**Situação:** ✅
**Cobertura:** Fluxo `DemoFlowTest`, `SimulatorFlowTest` · Bruno 14, 20.
**Antes:** SP4, PA5.

### UC-0036 - Cliente libera uma reserva

- O cliente libera uma reserva no back-office
- O evento chega à plataforma e o pedido é cancelado
- Evento de liberação atrasado para pedido já pago é aceito e ignorado

**Situação:** ✅
**Cobertura:** Fluxo `PartnerEventFlowTest`, `InternalOrderFlowTest`, `DemoFlowTest` · Bruno 14, 19.
**Antes:** PA2, SP4, FP10.

### UC-0037 - Cliente cancela uma sessão

- O cliente cancela a sessão no sistema dele
- A plataforma cancela os pedidos da sessão
  - Pedido pago: a plataforma pede o estorno ao cliente (reenviado pela reconciliação até o `REFUNDED`)
  - O cliente cancela a nota (`INVOICE_CANCELED`)
- O usuário recebe o e-mail do cancelamento

**Situação:** ✅ (specs 003 e 018).
**Cobertura:** Fluxo `InternalOrderFlowTest`, `OrderFlowTest`, `OrderReconciliationJobTest`, `ChargeServiceTest` ·
Bruno 14.
**Antes:** PA3.

### UC-0038 - Cliente decide uma cobrança e emite a nota

- O cliente aprova, recusa ou atrasa uma cobrança (demonstração)
- O cliente emite a nota depois do pagamento (`INVOICE_ISSUED`)
- A plataforma acompanha cada mudança pelos eventos `CHARGE_*`

**Situação:** ✅ (spec 034).
**Cobertura:** Fluxo `DemoFlowTest`, `ChargeServiceTest`, `charges.spec.ts` · Bruno 19, 20, 21 (03) · Tela 034/11–12.
**Antes:** SP4.

### UC-0039 - Cliente valida o ingresso na entrada (check-in)

- O usuário apresenta o QR do ingresso
- O cliente lê o QR (só o código, sem dado pessoal)
- O ingresso passa de emitido para usado; um ingresso já usado é recusado

**Situação:** 🕓 spec 028.
**Cobertura:** —

### UC-0040 - Cliente consulta os dados na plataforma pela API

- O sistema do cliente obtém o token de parceiro (`client_credentials`)
- O cliente consulta os próprios dados e as sessões
- O cliente não alcança outro cliente nem rotas fora do escopo (`50009`, `50010`)

**Situação:** ✅
**Cobertura:** Fluxo `AccessControlRouterFilterFlowTest` · Bruno 11.
**Antes:** PA1.

### UC-0041 - Cliente consulta as notas emitidas em nome dele (legado)

- O cliente consulta as notas que o INVOICE emitiu em nome dele, com o comprador mascarado
- Desde a spec 026, a nota é emitida pelo próprio cliente, e o INVOICE não recebe notas novas

**Situação:** ✅ legado.
**Cobertura:** Fluxo `PartnerInvoiceFlowTest` · Bruno 17 (`8012`).
**Antes:** PA4.

### UC-0042 - Cliente consulta relatórios de vendas e ocupação

- O cliente abre os relatórios no portal
- O cliente vê vendas, ocupação e desempenho por cinema, sala, filme e período
- Relatórios avançados são recurso de plano (UC-0063)

**Situação:** 🕓 spec 011 (portal na 032).
**Cobertura:** —

---

## 6. Operador

### UC-0043 - Operador consulta usuários e endereços

- O operador busca um usuário (cliente final) e vê os dados e os endereços
- O operador cadastra ou corrige um usuário e os endereços pela API

**Situação:** ⚠️ pela API (USERS e USER-ADDRESSES); console na spec 035.
**Cobertura:** Fluxo `UserFlowTest`, `UserAddressFlowTest` · Bruno 04, 05, 15.
**Antes:** NU5.

### UC-0044 - Operador acompanha pedidos, eventos e pendências

- O operador vê os pedidos e os eventos recebidos dos clientes
- O operador vê as pendências: nota atrasada, estorno pendente, e-mail que falhou

**Situação:** 🕓 spec 035. Hoje as pendências são tratadas pela reconciliação (UC-0052) e consultadas pela API.
**Cobertura:** —

### UC-0045 - Operador consulta os e-mails enviados

- O operador vê o histórico de e-mails, inclusive os que falharam (`FAILED`)

**Situação:** ⚠️ pela API do MAILER; console na spec 035.
**Cobertura:** Fluxo `MessageFlowTest` · Bruno 06.
**Antes:** NU6.

### UC-0046 - Operador gerencia os clientes

- O operador lista os clientes e os cinemas
- O operador suspende ou reativa um cliente (por exemplo, por inadimplência, UC-0065)

**Situação:** 🕓 specs 029, 031 e 035. Hoje o status do serviço e do Access-Code é alterado no banco do ROUTER.
**Cobertura:** —

---

## 7. Plataforma: integração, falhas e consistência

### UC-0047 - Sistema do cliente fora do ar ou lento

- A plataforma consulta as sessões e o cliente não responde: `502` (`8007`), nada em cache
- O cliente está lento, abaixo do timeout: a compra segue normalmente, só mais lenta
- O cliente está fora do ar no cancelamento: `502` (`5009`), o pedido fica como estava e uma nova tentativa cancela

**Situação:** ✅ (spec 022).
**Cobertura:** Fluxo `SimulatorConnectorTest`, `OrderServiceTest` · Bruno 19.
**Antes:** FP1, FP2, FP5.

### UC-0048 - Sistema do cliente recusa a reserva ou a cobrança

- O cliente recusa a reserva: `409` (`5006`), nenhum pedido é criado
- O cliente recusa a cobrança (reserva não cobrável): `409` (`5013`), o pedido é cancelado e nada é cobrado

**Situação:** ✅
**Cobertura:** Fluxo `OrderFlowTest` (`checkoutErrors`), `OrderServiceTest`, `PartnerIntegrationClientTest` · Bruno 19.
**Antes:** FP3, FP6.

### UC-0049 - Timeout na reserva ou na cobrança

- A reserva dá timeout (`5009`) e o cliente reserva depois: a nova tentativa com a mesma `Idempotency-Key` recupera a
  reserva
- O pedido de cobrança dá timeout: o pedido continua confirmado, e o `pay` repetido devolve a cobrança criada

**Situação:** ✅
**Cobertura:** Fluxo `SimulatorFlowTest`, `OrderServiceTest`, `ChargeServiceTest` · Bruno 08, 19.
**Antes:** CP1, FP4, FP7.

### UC-0050 - Eventos do cliente: assinatura e duplicidade

- Cada evento chega assinado (HMAC-SHA256, `X-Timestamp` + `X-Signature`)
  - Assinatura inválida: `401` (`8010`); fora da janela: `8011`
- Evento repetido (mesmo `eventId`) é processado uma vez (`DUPLICATE`)
- Falha no repasse interno é reenviada pelo PARTNER-INTEGRATION

**Situação:** ✅ (spec 003).
**Cobertura:** Fluxo `PartnerEventFlowTest`, `PartnerEventForwardJobTest` · Bruno 14, 19.
**Antes:** PA2, FP8, FP9.

### UC-0051 - Evento perdido

- O cliente não entrega o evento de uma cobrança
- A reconciliação do ORDER consulta a cobrança no cliente e aplica o status
  - Cobrança pendente ou desconhecida depois do prazo e da tolerância: o pedido expira

**Situação:** ✅ (não simulado na Bruno, porque exige esperar o job).
**Cobertura:** Fluxo `OrderReconciliationJobTest`.
**Antes:** FP11.

### UC-0052 - Pós-venda: e-mail, nota e estorno pendentes

- O e-mail de ingressos que falhou é reenviado pela reconciliação (até 10 tentativas)
- A nota que não chegou é buscada na cobrança; depois de 1 dia, o pedido fica com a nota em atraso
- O cancelamento da nota de pedido estornado é recuperado da cobrança
- O estorno pendente é pedido de novo até o cliente confirmar

**Situação:** ✅ (spec 018). A queda do MAILER e o evento perdido não são simulados na Bruno.
**Cobertura:** Fluxo `OrderReconciliationJobTest`, `OrderEntityTest`, `SimulatorConnectorTest` · Bruno 09 (parcial)
· Tela 014/10.
**Antes:** CP9.

### UC-0053 - Jobs rodam numa réplica por vez

- Cada rodada de job só executa com o `JobLock` do serviço (relógio do banco)
- Com várias réplicas, só uma executa a rodada

**Situação:** ✅ (spec 018), verificado localmente com uma réplica.
**Cobertura:** Fluxo `JobLockTest`, `OrderReconciliationJobTest`, `PartnerEventForwardJobTest`.
**Antes:** NU7.

### UC-0054 - Demonstração de falhas pelo Cine Demo

- O apresentador injeta falhas no sistema do cliente (lentidão, fora do ar, recusas), sem afetar o próprio back-office
- O apresentador muda o tempo de reserva, expira uma reserva agora e reenvia ou perturba eventos

**Situação:** ✅ (specs 022 e 034).
**Cobertura:** Fluxo `FaultTest`, `DemoFlowTest` · Bruno 19, 20 · Tela 034/13–14.
**Antes:** SP5.

### UC-0055 - Checkout e banco do cliente seguros

- O checkout de cartão valida o cartão (Luhn, validade, CVV; `9019`); os dados do cartão não são gravados nem registrados
- O banco PIX recusa o código de outra cobrança (`9021`), cartão em cobrança PIX (`9020`) e cobrança já paga ou
  expirada (`9016`/`9017`)
- O sistema do cliente só aceita chamadas do navegador vindas do Cine Demo (CORS)

**Situação:** ✅ (spec 034).
**Cobertura:** Fluxo `CheckoutFlowTest`, `CardPaymentTest`, `CorsFilterTest` · Bruno 21 (01–04, 06).
**Antes:** SP1, SP2, SP6.

### UC-0056 - Cliente com o modelo hospedado (`PLATFORM`)

- O cliente sem sistema próprio usa a bilheteria da plataforma
- A plataforma guarda as sessões e os assentos e cobra pela adquirente dela (PAYMENT), repassando ao cliente
- A plataforma emite a nota em nome do cliente (INVOICE)

**Situação:** 🕓 decisão na spec 008; PAYMENT e INVOICE ficam reservados a esse modo (BACKLOG).
**Cobertura:** —

---

## 8. Plataforma: segurança e serviços de apoio

### UC-0057 - Obtenção e renovação de token

- O client obtém o token (`password`, `client_credentials`)
- O token é renovado (`refresh_token`) e conferido (`check_token`)

**Situação:** ✅ OAuth2 legado, fora dos testes de fluxo (a troca vem na spec 006).
**Cobertura:** Bruno 01, 16.
**Antes:** NU1.

### UC-0058 - Controle de acesso no ROUTER

- O ROUTER recusa path inválido (`50008`) e rota não permitida para o Access-Code (`50009`)
- O ROUTER recusa os headers que só ele pode enviar (`X-Partner-Code`: `50010`; `X-Customer-Id`: `50012`)
- O ROUTER só aceita rotas `/internal/` com o Access-Code interno (`50011`)
- O ROUTER exige que o token seja do client do Access-Code (`50014`)
- O ROUTER confere o status do serviço antes de repassar

**Situação:** ✅
**Cobertura:** Fluxo `AccessControlRouterFilter*FlowTest` · Bruno 11, 14, 16.
**Antes:** NU2.

### UC-0059 - Consulta de CEP

- O app ou um serviço informa o CEP
- O POSTAL-CODE responde na mesma requisição (ViaCEP com cache)

**Situação:** ✅ (spec 023).
**Cobertura:** Fluxo `AddressFlowTest`, `AddressValidationFlowTest` · Bruno 02.
**Antes:** NU3.

### UC-0060 - Regras da plataforma

- Um serviço consulta as regras (`/check-rules`)

**Situação:** ✅ legado. O destino do RULES será decidido na spec 030.
**Cobertura:** Fluxo `RulesFlowTest` · Bruno 03.
**Antes:** NU4.

### UC-0061 - Envio de e-mails

- Um serviço pede o envio (validação de conta, ingressos, estorno, cancelamento)
- O MAILER envia por SMTP e guarda o histórico; toda falha fica como `FAILED`

**Situação:** ✅ (spec 018).
**Cobertura:** Fluxo `MessageFlowTest` · Bruno 06.
**Antes:** NU6.

### UC-0062 - Usuário usa o app no próprio idioma

- O usuário escolhe o idioma na conta
- O app, os e-mails, os termos, o ingresso e o comprovante seguem o idioma escolhido (padrão pt-BR)

**Situação:** 🕓 spec 027.
**Cobertura:** —

---

## 9. Negócio da plataforma

### UC-0063 - Cliente assina um plano

- O cliente escolhe o plano (mensalidade, taxa por ingresso e recursos premium)
- O cliente muda de plano; o novo vale no próximo ciclo

**Situação:** 🕓 specs 029 (etapa 2) e 030.
**Cobertura:** —

### UC-0064 - Plataforma fatura o cliente

- A plataforma mede as vendas do ciclo (ingressos vendidos, cupons pagos pela plataforma, premium)
- A plataforma fecha a fatura e emite a nota ao cliente

**Situação:** 🕓 spec 030.
**Cobertura:** —

### UC-0065 - Cliente paga a fatura (e inadimplência)

- A plataforma emite a cobrança da fatura, com vencimento
- O cliente paga, e a plataforma dá baixa
- Em atraso, a plataforma bloqueia os recursos premium e, depois, as vendas (UC-0046)

**Situação:** 🕓 spec 031.
**Cobertura:** —

### UC-0066 - Auditoria das ações sensíveis

- Ações sensíveis ficam registradas sem dado pessoal: exclusão de dados (UC-0013), acesso a dado pessoal
- O registro só recebe acréscimos (append-only)

**Situação:** 🕓 spec 024 (CINEGATE-AUDIT). Hoje os acessos ficam nos `personal_data_access_log` do USERS e do INVOICE.
**Cobertura:** —

### UC-0067 - Plataforma recomenda filmes ao usuário

- A plataforma sugere filmes pelo histórico e pela cidade do usuário

**Situação:** 🕓 BACKLOG (RF015, depois da 011).
**Cobertura:** —

---

## Resumo

| Grupo | ✅ | ⚠️ | 🕓 |
|---|---|---|---|
| 1. Cliente: cadastro e configuração | 1 | — | 4 |
| 2. Usuário: conta | 4 | 1 | 2 |
| 3. Usuário: vitrine | 6 | — | — |
| 4. Usuário: compra | 11 | 2 | 1 |
| 5. Cliente: operação do cinema | 8 | — | 2 |
| 6. Operador | — | 2 | 2 |
| 7. Plataforma: integração, falhas e consistência | 9 | — | 1 |
| 8. Plataforma: segurança e serviços de apoio | 5 | — | 1 |
| 9. Negócio da plataforma | — | — | 5 |
| **Total (67)** | **44** | **5** | **18** |

Os 🕓 seguem a ordem do `ROADMAP.md`. O cadastro do cliente (UC-0001, UC-0005) e o console do operador (UC-0043 a
UC-0046) são os próximos do bloco 1.
