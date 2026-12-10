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
- **Como testar** (casos ✅ e ⚠️): o roteiro manual, passo a passo, e o **Esperado**. Prepare o ambiente antes
  (seção abaixo).

## Preparação para os testes

1. Suba a plataforma e os frontends (detalhes na skill `run-local`):
   ```bash
   docker compose -f resources/support/docker/docker-compose.yml up -d   # MySQL + Mailpit
   resources/support/scripts/start-all.sh                                # serviços + simulador do cinema
   resources/support/scripts/start-app.sh                                # app :4200 e Cine Demo :4300
   resources/support/scripts/status.sh                                   # confere que tudo está UP
   ```
2. Endereços:

   | O quê | Onde |
   |---|---|
   | App CineGate (usuário) | `http://localhost:4200` |
   | Cine Demo: site e checkout do cartão | `http://localhost:4300`, `/checkout/<id>` |
   | Banco Demo: banco do usuário, paga o PIX (agência `0001`, conta `12345-6` ou `65432-1`, senha `123456`) | `http://localhost:4400` |
   | Cine Demo: back-office do cinema | `http://localhost:4300/admin/login` |
   | Mailpit (todos os e-mails enviados) | `http://localhost:8025` |
   | ROUTER (API) | `http://localhost:33001` |
   | Spring Boot Admin (saúde dos serviços; usuário do operador `cinegate-admin` / `cinegate-admin-demo-0001`) | `http://localhost:33001/admin` ou `http://localhost:33000/admin` |

3. Chaves do back-office, uma por cinema:

   | Chave (`X-Api-Key`) | Cinema | Cidade | Endereço | Código na plataforma |
   |---|---|---|---|---|
   | `cine-demo-api-key-0001` | Cine Demo (`CINE-DEMO`) | São Paulo – SP | Bela Vista | `PTN-CINE-DEMO` |
   | `cine-centro-api-key-0001` | Cine Demo Centro (`CINE-CENTRO`) | Rio de Janeiro – RJ | Centro | `PTN-CINE-CENTRO` |

   O back-office mostra o cinema da chave em uso e onde ele fica, no alto à direita: "Cinema: Cine Demo Centro ·
   Centro, Rio de Janeiro – RJ".
4. Cartões de teste no checkout: `4111 1111 1111 1111` aprovado; `4000 0000 0000 0002` recusado;
   `4000 0000 0000 0010` aprovado sem nota (a nota é emitida depois pelo back-office). Validade futura e qualquer CVV.
5. Conta de usuário: crie a sua pelo app (UC-0003) com um e-mail fictício (`@example.com`); o link de validação chega
   no Mailpit. Para testes com duas pessoas, use uma janela anônima e uma segunda conta.
6. Sessões novas: no back-office do Cine Demo, **Sessões** → **Nova sessão** (início, duração, preço, filas). Use uma
   sessão nova quando o teste vender ou bloquear assentos.
7. **Controles de demonstração** (back-office → Demonstração): falhas injetadas, tempo de reserva e "Expirar agora".
   Remova as falhas e volte o tempo de reserva ao padrão ao terminar cada teste.
8. Bruno: abra `resources/support/bruno/cinegate` no app Bruno, escolha o ambiente `local` e rode a pasta indicada
   (Run folder). As pastas criam os próprios dados e podem ser repetidas sem resetar o banco.

## Índice

| Grupo | Casos |
|---|---|
| [1. Cliente: cadastro e configuração](#1-cliente-cadastro-e-configuração) | UC-0001, UC-0002, UC-0005 a UC-0007 |
| [2. Usuário: conta](#2-usuário-conta) | UC-0003, UC-0008 a UC-0013 |
| [3. Usuário: vitrine](#3-usuário-vitrine) | UC-0014 a UC-0019 |
| [4. Usuário: compra](#4-usuário-compra) | UC-0004, UC-0020 a UC-0032, UC-0071 |
| [5. Cliente: operação do cinema](#5-cliente-operação-do-cinema) | UC-0033 a UC-0042 |
| [6. Operador](#6-operador) | UC-0043 a UC-0046, UC-0068, UC-0069 |
| [7. Plataforma: integração, falhas e consistência](#7-plataforma-integração-falhas-e-consistência) | UC-0047 a UC-0056 |
| [8. Plataforma: segurança e serviços de apoio](#8-plataforma-segurança-e-serviços-de-apoio) | UC-0057 a UC-0062, UC-0070 |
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
**Cobertura:** Fluxo `TenantIsolationTest`, `TenantsTest`, `PlatformNotifierTest`, `DemoFlowTest`,
`admin-layout.spec.ts`, `cinema.spec.ts` · Bruno 22 (03) · Tela 036/11, 034/15–16.
**Antes:** VT8.

**Como testar:**

Os dois cinemas da demonstração (mesma tabela da preparação):

| Chave (`X-Api-Key`) | Cinema | Cidade |
|---|---|---|
| `cine-demo-api-key-0001` | Cine Demo | São Paulo – SP (Bela Vista) |
| `cine-centro-api-key-0001` | Cine Demo Centro | Rio de Janeiro – RJ (Centro) |

1. No back-office do Cine Demo (`/admin/login`), entre com `cine-centro-api-key-0001` (Rio de Janeiro).
2. Confira o cabeçalho "Cinema: Cine Demo Centro · Centro, Rio de Janeiro – RJ" e anote os ids e filmes das sessões
   listadas.
3. No app, escolha a cidade **Rio de Janeiro – RJ** em Cidades: todos os horários mostrados são do Cine Demo Centro e
   estão na lista do passo 2 (o app mostra só as sessões ainda à venda; o back-office lista todas).
4. Saia do back-office e entre com `cine-demo-api-key-0001` (São Paulo): o cabeçalho muda para "Cinema: Cine Demo ·
   Bela Vista, São Paulo – SP" e nenhuma sessão do passo 2 aparece.
5. No app, troque a cidade para **São Paulo – SP**: só os horários do Cine Demo.
6. Reserve uma sessão do Cine Demo pelo app: a reserva aparece no back-office do Cine Demo, nunca no do Centro.
7. Bruno: pasta `22 Storefront/03 Second Cinema`.

**Esperado:** cada chave vê só o próprio cinema; sessão do outro cinema → 404; o evento do Centro é aceito pela
plataforma (`ACCEPTED`).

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
- O usuário valida o e-mail pelo link (um link curto da plataforma, `/s/{código}`, válido por 24 h; UC-0070)
- O usuário finaliza o cadastro e já pode entrar (UC-0008)
- Variação: o usuário cria a conta e desiste de comprar; a conta continua ativa

**Situação:** ✅ (spec 015; tela na 014; link curto no e-mail pela spec 041).
**Cobertura:** Fluxo `AccountFlowTest`, `TermsFlowTest`, `AccountServiceTest` (link curto e recuo para o longo) · Bruno 16, 18 (02, 07), 25 · Tela 014/02–04, 041/01.
**Antes:** UC1, UC1b.

**Como testar:**

1. No app, **Criar conta** (`/sign-up`). Use um e-mail fictício (`@example.com`): todo e-mail cai no Mailpit.
2. Preencha nome, CPF válido, CEP (o endereço se completa), número e senha; aceite os termos e crie a conta.
3. A tela "Confira seu e-mail" aparece. Abra o Mailpit (`:8025`) e clique no link de validação (link curto
   `http://localhost:33001/s/...`, que leva à tela de confirmação do app).
4. Entre com o e-mail e a senha (UC-0008).
5. Variação: crie a conta, valide e saia sem comprar; a conta continua funcionando.
6. Erros para provocar: e-mail já cadastrado, CPF inválido, senha fraca, termos não aceitos, entrar antes de validar
   (o app oferece o reenvio do e-mail).
7. Bruno: `16 Customer Account` (Sign Up, Verify Email...) e `18 Journeys/02` e `/07`.

**Esperado:** conta criada só com o e-mail validado; o link usado de novo não valida outra vez.

### UC-0008 - Login do usuário

- O usuário informa o e-mail e a senha
  - Senha errada repetidas vezes bloqueia a conta por um tempo
  - E-mail não validado não entra
- A sessão é renovada sozinha enquanto o usuário usa o app
- O usuário sai da conta

**Situação:** ✅ (spec 015).
**Cobertura:** Fluxo `AccountFlowTest`; OAuth2 fora dos testes de fluxo (UC-0057) · Bruno 16, 18 (03) · Tela 014/06.
**Antes:** UC2.

**Como testar:**

1. Em `/login`, entre com a conta do UC-0003.
2. Erre a senha 5 vezes: a conta fica bloqueada por 15 min (`auth.customer.max-failed-attempts` e `lock-minutes` do
   AUTHORIZATOR).
3. Fique no app por mais tempo que a validade do token: a sessão se renova sem pedir login.
4. Saia pelo menu e confira que Meus pedidos volta a pedir login.
5. Bruno: `16 Customer Account` (Customer Login, Customer Refresh Token, Login Before Verification).

**Esperado:** senha errada não revela se o e-mail existe; bloqueio temporário depois de 5 erros.

### UC-0009 - Usuário vê e atualiza o perfil

- O usuário abre o perfil
- O usuário altera os dados pessoais e o endereço
- O CPF aparece mascarado

**Situação:** ✅ (spec 015).
**Cobertura:** Fluxo `AccountFlowTest` · Bruno 16 · Tela 014/14.
**Antes:** UC4.

**Como testar:**

1. Logado, abra **Perfil** (`/profile`).
2. Altere o nome, o celular e o endereço (troque o CEP) e salve; recarregue a página.
3. Bruno: `16 Customer Account` (My Account, Update My Account).

**Esperado:** os dados alterados ficam salvos; o CPF aparece mascarado (`***.982.247-**`) e não pode ser alterado.

### UC-0010 - Usuário aceita a nova versão dos termos de uso

- A plataforma publica uma nova versão dos termos
- No próximo acesso, o app pede o aceite antes de continuar
- O usuário lê e aceita; o aceite fica registrado com a versão e a data

**Situação:** ✅ (specs 015 e 016).
**Cobertura:** Fluxo `TermsAcceptanceFlowTest` · Bruno 16 · Tela: só no teste de widget.
**Antes:** UC4.

**Como testar:**

1. Pela API: Bruno `17 Buyer Data (LGPD)` (Terms 1.3, Accept Current Terms, Accept Old Terms → `2003`).
2. Na tela: crie a conta (aceita a versão vigente), publique uma versão nova (arquivo `terms/terms-<versão>.md` no USERS
   + `USERS_TERMS_VERSION`) e reinicie o USERS; entre de novo no app.

**Esperado:** o app mostra o aviso e o diálogo com a versão nova; só a versão vigente pode ser aceita. O passo 2
exige mudar configuração; sem isso, o aviso fica coberto pelo teste de widget.

### UC-0011 - Usuário recupera ou troca a senha e troca o e-mail

- O usuário pede a recuperação da senha ("Esqueci minha senha" no login)
  - A resposta é a mesma para qualquer e-mail (não revela quem tem conta)
  - A conta ativa recebe um link curto por e-mail, válido por 60 min, e o código para digitar
  - Define uma nova senha; as sessões dos outros aparelhos são encerradas e ele recebe um aviso
- O usuário logado troca a senha informando a atual
  - Senha atual errada conta para o bloqueio, como no login
  - As outras sessões são encerradas; o app entra de novo sozinho com a senha nova
- O usuário logado troca o e-mail informando a senha atual
  - O link de confirmação (24 h) vai para o e-mail novo; até a confirmação, o login continua o atual
  - Pode cancelar o pedido no perfil
  - Confirmado, o login passa a ser o e-mail novo e o antigo recebe um aviso, com o novo mascarado
  - O dono da conta (`userId`), os pedidos, os endereços e as sessões não mudam

**Situação:** ✅ spec 017 (etapa 1).
**Cobertura:** Fluxo `AccountSecurityFlowTest`, `InternalCustomerFlowTest`, `MessageFlowTest`; Bruno
`26 Account Self-Service`; telas `/account/forgot-password`, `/account/reset-password`, `/account/confirm-email` e as
seções "E-mail" e "Senha" de `/profile`.
**Antes:** lacuna do UC4.

**Como testar:**

1. Pela API: Bruno `26 Account Self-Service` (cria uma conta nova e lê os e-mails no Mailpit).
2. Na tela: em `http://localhost:4200/login`, "Esqueci minha senha"; abra o link do e-mail no Mailpit
   (`http://localhost:8025`) e crie a senha nova. Logado, em "Meu perfil", troque a senha e peça um e-mail novo;
   abra o link que chegou para o endereço novo.

**Esperado:** o link curto abre a tela certa do app; depois da troca de senha o refresh token antigo é recusado; depois
da troca de e-mail o login é o novo, o `userId` é o mesmo e o antigo recebe o aviso.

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

**Como testar:**

1. Só pela API, até a spec 017: Bruno `16 Customer Account` (Delete Customer, Login After Delete) e
   `17 Buyer Data (LGPD)/Delete Buyer`.

**Esperado:** depois da exclusão, o login da conta é recusado. Não há tela nem auditoria ainda.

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

**Como testar:**

1. Abra o app (`:4200`) no desktop: menu Em cartaz, Cinemas, Cidades e Preços; o item ativo fica destacado.
2. Reduza a janela para a largura de celular (ou use o modo dispositivo do navegador): o menu vai para a gaveta (☰).
3. Role até o rodapé e use os links (Termo de uso abre o diálogo).
4. Paginação: com mais de 20 itens aparecem os números de página; avance, volte pelo número e por "Anterior", e
   abra direto `/?page=2`. A página volta ao topo a cada troca.

**Esperado:** a navegação funciona igual no desktop e no celular; sem mais de 20 itens, não há paginação.

### UC-0015 - Visitante escolhe a cidade

- Na primeira visita, o app convida o visitante a escolher a cidade
- O visitante escolhe pelo seletor ou pela página Cidades
- A escolha fica no navegador e filtra Em cartaz, Cinemas e Preços
- O visitante pode trocar ou limpar a cidade a qualquer momento

**Situação:** ✅ (spec 036). Busca por proximidade (geolocalização): BACKLOG.
**Cobertura:** Fluxo `PartnerFlowTest` (`?city=&state=`, `8000`), `storefront_test`, `storefront_screens_test` ·
Bruno 22 (01) · Tela 036/02–03, 05.
**Antes:** VT2.

**Como testar:**

1. Abra o app numa janela anônima: aparece o convite para escolher a cidade.
2. Escolha **São Paulo – SP**: Em cartaz, Cinemas e Preços mostram só o Cine Demo.
3. Troque para **Rio de Janeiro – RJ** pela página Cidades: só o Cine Demo Centro.
4. Recarregue a página: a cidade continua escolhida. Limpe a cidade: tudo volta a aparecer.
5. Bruno: `22 Storefront/01 Cinemas And Cities` (inclui estado inválido → `8000`).

**Esperado:** a escolha vale em todas as telas e fica guardada no navegador.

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

**Como testar:**

1. Em Em cartaz, clique em **Microsserviços em Marte**.
2. Confira: banner em vídeo, título original, selo "10" azul, gêneros, duração, ano, países, descritores.
3. No desktop, a sinopse fica à direita; no celular, embaixo. Em **O Último Algoritmo** no celular, use "Ler mais".
4. Clique em **Trailer**: o vídeo abre num diálogo com play/pausa, barra e som.
5. Abra **Cache Inválido**: ficha parcial (só sinopse, "14" e gênero), sem blocos vazios.
6. Com a cidade escolhida, os cinemas dela vêm primeiro; os demais em "Outras cidades".
7. Bruno: `22 Storefront/05 Movie Sheet`.

**Esperado:** só aparece o que o cinema enviou; campo inválido nunca derruba a página.

### UC-0017 - Visitante vê os cinemas e como chegar

- O visitante abre Cinemas e vê cada cinema com o endereço
- O visitante abre o mapa externo ("Como chegar")
- O visitante abre a página do cinema e vê as sessões por filme

**Situação:** ✅ (spec 036).
**Cobertura:** Fluxo `CinemaAddressTest`, `PartnerFlowTest`, `storefront_screens_test` · Bruno 22 (01) · Tela 036/05.
**Antes:** VT4.

**Como testar:**

1. Abra **Cinemas**: cada cinema com o endereço.
2. Clique em **Como chegar**: abre o mapa externo numa nova aba.
3. Abra a página do cinema: as sessões agrupadas por filme.
4. Bruno: `22 Storefront/01 Cinemas And Cities` (Cinemas With The Address).

**Esperado:** endereço completo e sessões só daquele cinema.

### UC-0018 - Visitante consulta os preços

- O visitante abre Preços
- O app mostra a faixa de preço por cinema e tipo de ingresso (inteira, meia, PCD...)
- O app mostra o bloco VIP como "em breve" (UC-0029)

**Situação:** ✅ (spec 036). A regra do VIP fica para a spec 037.
**Cobertura:** Fluxo `storefront_test` (faixas), `storefront_screens_test` · Tela 036/06.
**Antes:** VT5.

**Como testar:**

1. Abra **Preços**: a faixa por tipo de ingresso em cada cinema.
2. Confira o bloco VIP marcado como "em breve".

**Esperado:** os preços batem com os da sessão (a partir de) no cartão do horário.

### UC-0019 - Mídia do filme enviada pelo cliente

- O cliente envia o cartaz (2:3) e o banner (16:9: imagem, GIF ou vídeo) com a sessão
- A plataforma repassa só a URL, sem baixar nem guardar
  - URL inválida é recusada pelo sistema do cliente (`9022`) ou descartada pela plataforma
- Sem mídia, o app mostra o cartaz e o banner padrão

**Situação:** ✅ (spec 036). Proxy e moderação da mídia: BACKLOG.
**Cobertura:** Fluxo `MediaUrlTest`, `DemoFlowTest`, `SimulatorConnectorTest`, `PartnerFlowTest`,
`storefront_screens_test`, `media.spec.ts` · Bruno 22 (02) · Tela 036/01, 04, 11.
**Antes:** VT6.

**Como testar:**

1. No back-office do Cine Demo, abra uma sessão e, em **Mídia no app CineGate**, troque o banner por um vídeo
   (`.webm`) ou GIF e salve.
2. Abra o filme no app: o novo banner aparece (o vídeo toca mudo, em loop).
3. Tente uma URL inválida (`javascript:...`): o Cine Demo recusa (`9022`).
4. Apague as duas URLs: o app mostra o cartaz e o banner padrão.
5. Bruno: `22 Storefront/02 Showtime Media`.

**Esperado:** o app mostra exatamente a mídia que o cinema enviou, ou o padrão.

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

**Como testar:**

1. Escolha a cidade, o filme, o cinema e clique em **Comprar** abaixo do horário.
2. Escolha 2 assentos no mapa e clique em reservar (sem login, ver UC-0020).
3. Escolha os tipos de ingresso (inteira, meia) e confira o total; acompanhe o cronômetro da reserva.
4. Finalize com **cartão**: o checkout do Cine Demo abre em outra aba. Use `4111 1111 1111 1111`, validade futura e
   qualquer CVV.
5. Volte ao app: em poucos segundos o pedido fica pago, com os ingressos.
6. No Mailpit (`:8025`), abra o e-mail dos ingressos: titular mascarado.
7. No back-office do Cine Demo (**Cobranças**), a cobrança aparece paga, sem nenhum dado pessoal; emita a nota
   (**Emitir nota**) e confira o número dela no pedido do app.
8. Bruno: `09 Purchase`, `16 Customer Account`, `18 Journeys/01` a `/03`, `21 Partner Checkout`.

**Esperado:** pedido `PAID`, assentos vendidos no mapa (para os outros usuários), e-mail recebido. Ainda não há QR nem
PDF (spec 028).

### UC-0020 - Visitante tenta comprar sem login

- O visitante escolhe os assentos e clica em reservar
- O app pede o login ("Entre para reservar")
- O visitante entra ou cria a conta (UC-0003)
- O app volta à sessão com os assentos escolhidos e a compra segue (UC-0004)

**Situação:** ✅ (specs 014 e 015; o ROUTER recusa a rota com `50013`).
**Cobertura:** Fluxo `AccessControlRouterFilterChecksFlowTest` · Bruno 16, 18 (01) · Tela 014/05–06b.
**Antes:** UC3.

**Como testar:**

1. Sem login, escolha os assentos e clique em reservar.
2. O app pede o login ("Entre para reservar"); entre (ou crie a conta).
3. O app volta à sessão com os mesmos assentos escolhidos.
4. Bruno: `16 Customer Account/Order Without Login` (`50013`), `18 Journeys/01`.

**Esperado:** nenhuma reserva é feita antes do login; os assentos escolhidos não se perdem.

### UC-0021 - Usuário paga com PIX

- O usuário escolhe PIX ao finalizar
- O app mostra o QR e o copia e cola do cliente, com o prazo
- O usuário paga no app do **banco dele** (Banco Demo, apartado da plataforma e do cliente, spec 042)
  - O banco mostra quem recebe (o cliente, isto é, o cinema) e o valor, consultados no cliente; o usuário confirma com
    a senha da conta
  - O banco debita e avisa o cliente (aviso assinado); o cliente paga a cobrança e avisa a plataforma (`CHARGE_PAID`)
  - O pedido pendente de PIX não pode ser cancelado pelo usuário
- O app consulta até o pagamento ser confirmado
- A nota do cliente pode chegar depois (`INVOICE_ISSUED`)
- Variações: código desconhecido, cobrança vencida ou já paga → o banco não paga; o cliente recusa o aviso (cobrança
  vencida entre a consulta e o pagamento) → o banco devolve o dinheiro; cliente fora do ar → o banco reenvia o aviso e
  devolve depois de 10 tentativas

**Situação:** ✅ (spec 026; banco do usuário separado na spec 042, verificado no navegador em 2026-12-09).
**Cobertura:** Fluxo `OrderFlowTest`, `InternalOrderFlowTest`, `OrderEventServiceTest`, `CheckoutFlowTest`
(liquidação pelo banco), `BankFlowTest`, `ReceiverClientTest`, `screens.spec.ts` do Banco Demo · Bruno 13, 18,
21 (04), 27 · Tela 014/09–10, 042/01–07.
**Antes:** CP5, SP2.

**Como testar:**

1. Faça a compra do UC-0004 escolhendo **PIX**.
2. Copie o "copia e cola" mostrado no app.
3. Abra o Banco Demo (`:4400`), entre (agência `0001`, conta `12345-6`, senha `123456`), **Pagar com Pix**, cole o
   código, confira o cinema e o valor e confirme com a senha.
4. Volte ao app: o pedido fica pago sozinho e os ingressos chegam por e-mail. Tente cancelar antes de pagar: o app
   não permite.
5. Variações: colar um código inválido (o banco não reconhece); pagar de novo o mesmo código (já paga); saldo baixo
   (adicione saldo de demonstração no início do banco).
6. Bruno: `13 PIX`, `21 Partner Checkout/04`, `27 Bank Simulator`.

**Esperado:** pago em poucos segundos; o extrato do banco mostra o Pix para o cinema; a nota pode chegar depois
(emitir pelo back-office).

### UC-0071 - Usuário paga com cartão de débito do banco dele

- O usuário escolhe **Cartão de débito** ao finalizar; o app abre o checkout do cliente (como no crédito)
- O usuário gera antes o cartão de débito virtual no app do **banco dele** (Banco Demo, spec 043)
  - Gerado com a senha da conta; número, validade e CVV aparecem uma única vez (o banco guarda só os hashes)
  - Pode bloquear, desbloquear e gerar outro (o anterior deixa de funcionar)
- No checkout do cliente, o usuário digita o cartão; o cliente acha o banco pelo início do número (BIN) e pede a
  autorização (chamada assinada como lojista)
  - O banco confere o cartão e o saldo e debita na hora; o código de autorização vira a transação da cobrança
  - O cliente paga a cobrança e avisa a plataforma (`CHARGE_PAID`), como no crédito
- Recusa (saldo insuficiente, CVV errado, cartão bloqueado, vencido ou de outro banco): o checkout mostra o motivo e
  a cobrança **continua pendente**; o usuário pode tentar de novo até o prazo
- Banco fora do ar: o checkout avisa (`9026`) e a cobrança continua pendente
- Cancelamento ou estorno (UC-0027): o cliente pede o estorno ao banco, que devolve o dinheiro à conta
- Nenhum dado do cartão passa pela plataforma

**Situação:** ✅ (spec 043, verificado no navegador em 2026-12-09).
**Cobertura:** Fluxo `OrderFlowTest` (débito), `SimulatorConnectorTest`, `DebitCheckoutFlowTest`, `CardFlowTest`,
`CardNumbersTest`, `checkout.spec.ts` do Cine Demo, `screens.spec.ts` do Banco Demo, `screens_test.dart` do app ·
Bruno 28 · Tela 043/01–12.
**Antes:** —

**Como testar:**

1. No Banco Demo (`:4400`), entre (agência `0001`, conta `12345-6`, senha `123456`), abra **Cartão** e gere o cartão
   virtual com a senha. Anote número, validade e CVV (aparecem uma vez só).
2. Faça a compra do UC-0004 escolhendo **Cartão de débito** e abra o checkout do cinema.
3. Digite o cartão com um CVV errado: o checkout mostra a recusa do banco e deixa tentar de novo.
4. Digite o CVV certo: pagamento aprovado; volte ao app, o pedido fica pago e os ingressos chegam por e-mail.
5. No extrato do banco: **Compra no débito · Cine Demo**. Cancele o pedido em até 15 min (UC-0027): o extrato mostra
   **Estorno no débito**.
6. Variações: bloqueie o cartão no banco e tente pagar (recusado); use `4111 1111 1111 1111` (cartão não aceito para
   débito).
7. Bruno: `28 Debit Card`.

**Esperado:** o débito e o estorno aparecem no extrato do banco na hora; a cobrança só termina paga, expirada ou
estornada, nunca por uma recusa do débito.

### UC-0022 - Usuário reserva e desiste (cancela antes de pagar)

- O usuário reserva os assentos
- O usuário cancela o pedido antes de pagar
- Os assentos voltam a ficar livres no sistema do cliente

**Situação:** ✅
**Cobertura:** Fluxo `OrderFlowTest` · Bruno 08, 18 (04) · Tela 014/18–19.
**Antes:** UC2b.

**Como testar:**

1. Reserve assentos e, antes de pagar, abra o pedido e clique em cancelar.
2. Abra a sessão de novo: os assentos estão livres.
3. Bruno: `08 Orders`, `18 Journeys/04`.

**Esperado:** pedido `CANCELED`, assentos livres no mapa e no back-office do Cine Demo.

### UC-0023 - Pagamento recusado

- O usuário paga com cartão de crédito ou PIX
- O cliente recusa o pagamento (`CHARGE_REFUSED`)
- No **débito** (UC-0071) a recusa do banco não encerra a cobrança: o checkout mostra o motivo e o usuário tenta de
  novo
- O pedido é cancelado e os assentos são liberados
- O app mostra o motivo no pedido cancelado

**Situação:** ✅ (o motivo na tela não foi visto no navegador).
**Cobertura:** Fluxo `OrderFlowTest`, `OrderEventServiceTest` · Bruno 10.
**Antes:** CP4.

**Como testar:**

1. Faça a compra com o cartão `4000 0000 0000 0002`. Com PIX, a recusa só existe pelo back-office (passo 3): no PIX
   real o banco do pagador não recusa uma cobrança, ou paga ou ela vence (spec 042).
2. Volte ao app e abra o pedido.
3. Alternativa: no back-office (**Cobranças**), clique em **Recusar** numa cobrança pendente.
4. Bruno: `10 Refused Payment`.

**Esperado:** pedido cancelado com o motivo, assentos liberados.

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

**Como testar:**

1. No back-office do Cine Demo (**Demonstração**), reduza o **Tempo de reserva** (por exemplo, 60 s).
2. No app, reserve e espere o cronômetro zerar sem pagar: o pedido é cancelado e a tela recarrega.
3. Ou reserve e use **Expirar agora** no back-office.
4. Para a cobrança: finalize com PIX e expire a reserva antes de pagar (`CHARGE_EXPIRED`).
5. Volte o tempo de reserva ao padrão no fim.
6. Bruno: `18 Journeys/05`, `20 Concurrency and Time`.

**Esperado:** pedido cancelado sem ação do usuário; assentos livres de novo.

### UC-0025 - Pagamento depois do prazo (estorno automático)

- O usuário paga depois do prazo ou com o pedido já cancelado
- Os assentos não são vendidos
- O pedido fica cancelado (`EXPIRED`), marcado com o pagamento tardio
- A plataforma pede o estorno ao cliente e a nota é cancelada pelo cliente (`INVOICE_CANCELED`)

**Situação:** ✅ (spec 018; o aviso no pedido não foi visto no navegador).
**Cobertura:** Fluxo `OrderEventServiceTest`, `OrderFlowTest` (`lateChargeIsRefundedByThePartner`),
`ChargeServiceTest` · Bruno 20 (06).
**Antes:** CP8.

**Como testar:**

1. Finalize com PIX e espere a reserva expirar (UC-0024) sem pagar.
2. Depois, no back-office (**Cobranças**), clique em **Aprovar atrasado**.
3. Abra o pedido no app.
4. Bruno: `20 Concurrency and Time/06 Late Payment Refunded`.

**Esperado:** assentos não vendidos, pedido cancelado com o aviso do pagamento tardio, cobrança estornada no
back-office, nota cancelada.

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

**Como testar:**

1. No back-office do Cine Demo (**Sessões** → **Nova sessão**), crie uma sessão com início 10 min atrás e duração de
   120 min.
2. No app, a sessão mostra "começou há 10 min" e pede o aceite da entrada atrasada antes de reservar.
3. Crie outra sessão que termina em menos de 40 min: aparece "vendas encerradas", sem o botão Comprar.
4. Bruno: `18 Journeys/08`, `08 Orders`.

**Esperado:** sem aceite, a reserva é recusada (`5026`); sala com menos de 60% livre recusa (`5027`).

### UC-0027 - Usuário cancela a compra paga (arrependimento)

- O usuário abre o pedido pago
- O usuário cancela em até 15 min depois da compra, informando o motivo
  - Sem motivo: `5000`; fora da janela: `5028`
- A plataforma pede o estorno ao cliente; o pedido fica `REFUNDED`
- O cliente cancela a nota; o usuário recebe o e-mail do estorno
- Pago no débito (UC-0071): o cliente pede o estorno ao banco do usuário, e o extrato mostra o estorno

**Situação:** ✅ (spec 033; estorno do débito no banco, spec 043).
**Cobertura:** Fluxo `OrderFlowTest`, `SalesRulesTest`, `OrderEntityTest` · Bruno 08, 18 (08) · Tela 014/10–12.
**Antes:** CP11.

**Como testar:**

1. Faça uma compra paga (UC-0004).
2. Em até 15 min, abra o pedido e cancele informando o motivo.
3. Confira o pedido `REFUNDED`, o estorno no back-office e o e-mail no Mailpit.
4. Tente cancelar sem motivo (`5000`); a janela vencida (`5028`) só nos testes, porque exige esperar 15 min.
5. Bruno: `18 Journeys/08`.

**Esperado:** o app mostra os minutos que faltam para cancelar; depois de cancelado, os assentos voltam a ficar livres.

### UC-0028 - Dois usuários disputam o mesmo assento

- Dois usuários escolhem o mesmo assento ao mesmo tempo
- Só um consegue a reserva; o outro recebe a mensagem e o mapa é recarregado
- Nunca há venda dupla

**Situação:** ✅ Teste de carga com requisições simultâneas de verdade: BACKLOG.
**Cobertura:** Fluxo `SimulatorFlowTest` (lock otimista, `9003`) · Bruno 20 · Tela: teste de widget.
**Antes:** CP7.

**Como testar:**

1. Abra a mesma sessão em duas janelas (uma anônima), com contas diferentes.
2. Escolha o mesmo assento nas duas e reserve quase ao mesmo tempo.
3. Bruno: `20 Concurrency and Time` (disputa de assento).

**Esperado:** só uma reserva vence; a outra recebe a mensagem e o mapa recarrega com o assento ocupado.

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

**Como testar:**

1. Logado, abra **Meus pedidos**: pedidos de todos os status, do mais novo para o mais antigo.
2. Abra um pedido: status, assentos, ingressos e número da nota.
3. Com mais de 20 pedidos, use a paginação.
4. Tente abrir o pedido de outra conta pelo endereço (`/orders/<id>`): não encontrado.
5. Bruno: `16 Customer Account` (List My Orders, Order Of Another Customer), `22 Storefront/04`.

**Esperado:** cada usuário vê só os próprios pedidos.

### UC-0031 - Usuário recebe e apresenta o ingresso

- O usuário recebe os ingressos por e-mail depois do pagamento
- O usuário abre o ingresso com QR (só o código) no app ou baixa o PDF
- O usuário apresenta o ingresso na entrada do cinema (UC-0039)

**Situação:** ⚠️ o e-mail de ingressos existe (spec 003); QR, PDF e check-in vêm na spec 028.
**Cobertura:** Fluxo `OrderFlowTest` (e-mail de ingressos) · Bruno 09.

**Como testar:**

1. Depois de uma compra paga, abra o e-mail dos ingressos no Mailpit (`:8025`).
2. Confira um código por assento, a sessão, o cinema e o titular mascarado.

**Esperado:** e-mail recebido logo após o pagamento. QR, PDF e check-in ainda não existem (spec 028).


### UC-0032 - Dados pessoais do usuário protegidos na compra (LGPD)

- O pedido de cobrança enviado ao cliente não leva nenhum dado pessoal
- O CPF da nota, se o usuário quiser, é informado por ele no checkout do cliente
- O titular aparece mascarado no e-mail; o CPF nunca vai inteiro a log

**Situação:** ✅ (specs 016 e 026).
**Cobertura:** Fluxo `OrderFlowTest` (`confirmIgnoresTheOldInvoiceChoice`,
`ticketsEmailMasksTheHolderAndWaitsForTheInvoice`), `SimulatorConnectorTest` · Bruno 17 · Tela 014/17.
**Antes:** UC5.

**Como testar:**

1. Faça uma compra paga e abra a cobrança no back-office do Cine Demo: nenhum nome, e-mail ou CPF.
2. No checkout do cartão, o CPF da nota é digitado pelo próprio usuário (opcional).
3. No e-mail dos ingressos, o titular aparece mascarado.
4. Bruno: `17 Buyer Data (LGPD)` (Partner Charge Without Personal Data, Partner Reaches Buyer Identity).

**Esperado:** o cinema só recebe sessão, assentos, códigos e valores.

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

**Como testar:**

1. No back-office do Cine Demo, **Nova sessão** com o título de um filme; abra a sessão criada.
2. Preencha **Mídia no app CineGate** e **Ficha do filme no app CineGate** e salve.
3. Abra o filme no app: a sessão, a mídia e a ficha aparecem.
4. Tente a classificação "15" pela API (`9023`); pela tela, só há as opções válidas.
5. Bruno: `22 Storefront/02` e `/05`.

**Esperado:** o que o cinema salva aparece no app na próxima consulta.

### UC-0034 - Cliente acompanha reservas e cobranças

- O cliente entra no back-office com a chave dele
- O cliente vê as sessões, o mapa da sala e as reservas
- O cliente vê as cobranças: status, nota, estorno e nota cancelada
- As consultas funcionam mesmo com os controles de demonstração desligados

**Situação:** ✅ (spec 034). Login de operador do cinema: portal real na spec 032.
**Cobertura:** Fluxo `BackOfficeFlowTest`, `charges.spec.ts`, `showtime-detail.spec.ts` · Bruno 21 (05) · Tela
034/09–12.
**Antes:** SP3.

**Como testar:**

1. Entre no back-office do Cine Demo com `cine-demo-api-key-0001`.
2. **Sessões** → abra uma sessão: mapa da sala e reservas (código, assentos, situação, prazo, cobranças).
3. **Cobranças**: status, nota, estorno e nota cancelada.
4. Bruno: `21 Partner Checkout/05`.

**Esperado:** as reservas e cobranças feitas pelo app aparecem aqui, sem dado pessoal.

### UC-0035 - Cliente vende no balcão

- O cliente vende um assento livre na bilheteria
- O sistema do cliente avisa a plataforma (evento) e o assento aparece ocupado no app
- A venda de um assento reservado pela plataforma é recusada

**Situação:** ✅
**Cobertura:** Fluxo `DemoFlowTest`, `SimulatorFlowTest` · Bruno 14, 20.
**Antes:** SP4, PA5.

**Como testar:**

1. No back-office, abra uma sessão, selecione assentos livres no mapa e clique em **Vender N no balcão**.
2. No app, os assentos aparecem ocupados.
3. Reserve um assento pelo app e tente vendê-lo no balcão: recusado.
4. Bruno: `14 Partner Events`, `20 Concurrency and Time`.

**Esperado:** a plataforma recebe `SEATS_CHANGED`; assento reservado pela plataforma não é vendido no balcão.

### UC-0036 - Cliente libera uma reserva

- O cliente libera uma reserva no back-office
- O evento chega à plataforma e o pedido é cancelado
- Evento de liberação atrasado para pedido já pago é aceito e ignorado

**Situação:** ✅
**Cobertura:** Fluxo `PartnerEventFlowTest`, `InternalOrderFlowTest`, `DemoFlowTest` · Bruno 14, 19.
**Antes:** PA2, SP4, FP10.

**Como testar:**

1. Reserve pelo app (sem pagar).
2. No back-office, em **Reservas da sessão**, clique em **Liberar no balcão**.
3. No app, o pedido fica cancelado e os assentos livres.
4. Bruno: `14 Partner Events`, `19 Partner Faults` (evento atrasado para pedido pago).

**Esperado:** pedido cancelado; um evento de liberação para pedido já pago é ignorado (continua pago).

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

**Como testar:**

1. Compre ingressos de uma sessão (pago).
2. No back-office, abra a sessão e clique em **Cancelar a sessão**.
3. No app, o pedido fica estornado; no Mailpit, o e-mail do cancelamento; no back-office, a cobrança estornada e a nota
   cancelada.
4. Bruno: `14 Partner Events`.

**Esperado:** todos os pedidos da sessão são cancelados; os pagos, estornados.

### UC-0038 - Cliente decide uma cobrança e emite a nota

- O cliente aprova, recusa ou atrasa uma cobrança (demonstração)
- O cliente emite a nota depois do pagamento (`INVOICE_ISSUED`)
- A plataforma acompanha cada mudança pelos eventos `CHARGE_*`

**Situação:** ✅ (spec 034).
**Cobertura:** Fluxo `DemoFlowTest`, `ChargeServiceTest`, `charges.spec.ts` · Bruno 19, 20, 21 (03) · Tela 034/11–12.
**Antes:** SP4.

**Como testar:**

1. Finalize uma compra com PIX e não pague.
2. No back-office (**Cobranças**), use **Aprovar**, **Recusar**, **Aprovar sem nota** ou **Aprovar atrasado**.
3. Numa cobrança aprovada sem nota, clique depois em **Emitir nota**.
4. Bruno: `19`, `20`, `21 Partner Checkout/03`.

**Esperado:** o pedido no app acompanha cada decisão (pago, cancelado, nota chegando depois).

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

**Como testar:**

1. Bruno: `11 Partner Access` (token de parceiro, sessões, rota de outro parceiro → `50009`, header forjado →
   `50010`).

**Esperado:** o parceiro só alcança os próprios dados. Sem tela: é a API usada pelo sistema do cinema.

### UC-0041 - Cliente consulta as notas emitidas em nome dele (legado)

- O cliente consulta as notas que o INVOICE emitiu em nome dele, com o comprador mascarado
- Desde a spec 026, a nota é emitida pelo próprio cliente, e o INVOICE não recebe notas novas

**Situação:** ✅ legado.
**Cobertura:** Fluxo `PartnerInvoiceFlowTest` · Bruno 17 (`8012`).
**Antes:** PA4.

**Como testar:**

1. Bruno: `17 Buyer Data (LGPD)` (Partner Reaches Internal Invoice, Partner Unknown Invoice → `8012`).

**Esperado:** comprador mascarado. Caso legado, só pela API.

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

**Como testar:**

1. Bruno: `04 Users`, `05 User Addresses` (com o token do operador), `15 Cleanup`.

**Esperado:** cadastro, consulta e correção pela API; tela só na spec 035.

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

**Como testar:**

1. Bruno: `06 Mailer` (envio e histórico).
2. Veja também os e-mails no Mailpit (`:8025`).

**Esperado:** todo envio fica no histórico; falha de envio como `FAILED`.

### UC-0046 - Operador gerencia os clientes

- O operador lista os clientes e os cinemas
- O operador suspende ou reativa um cliente (por exemplo, por inadimplência, UC-0065)

**Situação:** 🕓 specs 029, 031 e 035. Hoje o status do serviço e do Access-Code é alterado no banco do ROUTER.
**Cobertura:** —

### UC-0068 - Operador monitora a saúde dos serviços

- O operador abre o Spring Boot Admin e entra pela tela de login dele com o usuário do operador (`cinegate-admin`)
  - pelo ROUTER (`/admin`, sem Access-Code nem token, só da rede local ou privada) ou direto no discovery
    (`:33000/admin`, só na própria máquina)
- O usuário de máquina do Eureka não abre o painel (403); 5 senhas erradas bloqueiam o login por 15 min
- O operador vê todos os serviços registrados no Eureka, com o status de cada um
- O operador abre um serviço e vê a saúde com detalhes (banco, disco, Eureka), as informações e as métricas
- O link do serviço na lista abre o Swagger dele pelo ROUTER (sem Swagger: o health)

**Situação:** ✅ specs 038 e 039. O painel se atualiza ao vivo, pelo ROUTER ou direto. Abas de env, loggers e threads vazias: o actuator dos serviços expõe só `health,info,metrics,prometheus`.
**Cobertura:** Fluxo `AdminServerTest` (discovery), `AccessControlRouterFilterTest`/`FlowTest` (atalho `/admin`),
`EventStreamResponseFilterTest` (eventos ao vivo pelo ROUTER), `AdminLoginTest` (login e logout), `DocumentationLinkServiceInstanceConverterTest` (link do serviço), `LoginAttemptsTest`/`LoginLockTest` (bloqueio),
`AllowedNetworksTest` e `AccessControlRouterFilterFlowTest` (rede permitida, `50015`) ·
Bruno 23 · Tela `evidencias/038/` e `evidencias/039/`.

**Como testar:**

1. Abra `http://localhost:33001/admin`: a tela de login do Admin aparece; entre com `cinegate-admin` /
   `cinegate-admin-demo-0001`. Com o usuário do Eureka (`cinegate`), a tela volta com erro.
2. Confira a lista: 12 aplicações, todas UP, inclusive o CINEGATE-DISCOVERY.
3. Clique em CINEGATE-USERS → Details: Info e Health (db, diskSpace, discoveryComposite); depois Metrics.
   Clique no link abaixo do nome (lista de aplicações): abre o Swagger do USERS pelo ROUTER.
4. Com o painel aberto, pare um serviço
   (`kill $(cat resources/support/.run/cinegate-mailer.pid)`): o status muda sozinho em segundos. Suba-o de novo com
   `resources/support/scripts/start-all.sh`.
5. Menu do usuário (alto à direita) → **Logout**: volta para o login com "Logout successful". Abra
   `http://localhost:33001/admin` de novo: pede o login outra vez.
6. Bruno: `23 Admin`.

**Esperado:** painel com todos os serviços e detalhes; sem login, a tela de login (scripts: 401); usuário de máquina:
403 (no formulário, volta ao login com erro); o logout encerra a sessão; o CINEGATE-PARTNER-SIMULATOR não aparece
(sistema externo do cinema).

### UC-0069 - Operador rastreia uma transação pelo correlation-id

- Quem chamou a plataforma (usuário, cinema, frontend ou script) informa o `X-Correlation-Id` da resposta
  - toda resposta do ROUTER traz o id, inclusive as recusas (`401`, `403`, `500xx`) e os erros
  - um parceiro ou frontend pode enviar o próprio id (32 hexadecimais ou UUID) e encontrar a transação dos dois lados
- O operador procura o id nos logs e vê a transação em todos os serviços que participaram
  - ROUTER (linha de acesso: método, path, status, tempo e Access-Code), serviços, chamadas entre eles e o simulador
  - tarefas em segundo plano (avisos ao ORDER, repasse de eventos) levam o id de quem as criou; cada rodada de job
    tem um id próprio

**Situação:** ✅ spec 040. O id é próprio da plataforma, independente do Sleuth e do Zipkin. As telas dos frontends
ainda não mostram o id nos erros (BACKLOG).
**Cobertura:** `CorrelationIdTest` e `CorrelationIdFilterTest` (todos os serviços), `CorrelationIdEdgeFilterTest` e
`CorsFilterTest` (ROUTER) · Bruno 24.

**Como testar:**

1. Faça uma chamada com um id seu:
   `curl -s -D - -o /dev/null -H 'X-Correlation-Id: 0123456789abcdef0123456789abcdef' http://localhost:33001/huntercodexs/api/v1/cinegate/partners`
   → a resposta traz o mesmo `X-Correlation-Id`.
2. Procure o id nos logs: `grep -r 0123456789abcdef0123456789abcdef ~/logs/CINEGATE-*`.
3. Faça uma compra pelo app (`http://localhost:4200`), copie o `X-Correlation-Id` da chamada `POST .../orders` nas
   ferramentas do navegador (aba Rede) e procure-o nos logs: o ROUTER mostra uma linha de acesso para cada chamada da
   transação (inclusive as chamadas entre os serviços), e os serviços que registraram algo nela (ex.: ORDER e
   simulador) aparecem com o mesmo id.
4. Bruno: `24 Correlation Id`.

**Esperado:** o mesmo id na resposta e nos logs de todos os serviços da transação; id inválido trocado por um novo.

---

## 7. Plataforma: integração, falhas e consistência

### UC-0047 - Sistema do cliente fora do ar ou lento

- A plataforma consulta as sessões e o cliente não responde: `502` (`8007`), nada em cache
- O cliente está lento, abaixo do timeout: a compra segue normalmente, só mais lenta
- O cliente está fora do ar no cancelamento: `502` (`5009`), o pedido fica como estava e uma nova tentativa cancela

**Situação:** ✅ (spec 022).
**Cobertura:** Fluxo `SimulatorConnectorTest`, `OrderServiceTest` · Bruno 19.
**Antes:** FP1, FP2, FP5.

**Como testar:**

1. No back-office (**Demonstração**), injete a falha operação `SHOWTIMES`, modo `ERROR`: o app mostra o erro com
   "Tentar de novo".
2. Injete `RESERVE`, modo `DELAY`, com 2000 ms (abaixo do timeout): a compra funciona, só mais lenta.
3. Injete `RELEASE`, modo `ERROR`, e cancele um pedido pelo app: erro, o pedido continua; remova a falha e cancele de
   novo.
4. Remova todas as falhas no fim.
5. Bruno: `19 Partner Faults`.

**Esperado:** a plataforma nunca fica num estado inconsistente; nova tentativa resolve.

### UC-0048 - Sistema do cliente recusa a reserva ou a cobrança

- O cliente recusa a reserva: `409` (`5006`), nenhum pedido é criado
- O cliente recusa a cobrança (reserva não cobrável): `409` (`5013`), o pedido é cancelado e nada é cobrado

**Situação:** ✅
**Cobertura:** Fluxo `OrderFlowTest` (`checkoutErrors`), `OrderServiceTest`, `PartnerIntegrationClientTest` · Bruno 19.
**Antes:** FP3, FP6.

**Como testar:**

1. Injete `RESERVE`, modo `REJECT` (back-office → Demonstração) e tente reservar pelo app.
2. Injete `CHARGE`, modo `REJECT`, e finalize um pedido.
3. Bruno: `19 Partner Faults`.

**Esperado:** reserva recusada sem pedido criado (`5006`); cobrança recusada cancela o pedido sem cobrar (`5013`).

### UC-0049 - Timeout na reserva ou na cobrança

- A reserva dá timeout (`5009`) e o cliente reserva depois: a nova tentativa com a mesma `Idempotency-Key` recupera a
  reserva
- O pedido de cobrança dá timeout: o pedido continua confirmado, e o `pay` repetido devolve a cobrança criada

**Situação:** ✅
**Cobertura:** Fluxo `SimulatorFlowTest`, `OrderServiceTest`, `ChargeServiceTest` · Bruno 08, 19.
**Antes:** CP1, FP4, FP7.

**Como testar:**

1. Injete `RESERVE`, modo `DELAY`, com um atraso acima do timeout de leitura da plataforma (por exemplo, 15000 ms) e
   reserve pelo app: erro de comunicação.
2. Remova a falha e tente de novo: a reserva criada pelo cinema é recuperada (mesma `Idempotency-Key`).
3. Bruno: `19 Partner Faults` (timeout + nova tentativa), `08 Orders`.

**Esperado:** nenhuma reserva duplicada.

### UC-0050 - Eventos do cliente: assinatura e duplicidade

- Cada evento chega assinado (HMAC-SHA256, `X-Timestamp` + `X-Signature`)
  - Assinatura inválida: `401` (`8010`); fora da janela: `8011`
- Evento repetido (mesmo `eventId`) é processado uma vez (`DUPLICATE`)
- Falha no repasse interno é reenviada pelo PARTNER-INTEGRATION

**Situação:** ✅ (spec 003).
**Cobertura:** Fluxo `PartnerEventFlowTest`, `PartnerEventForwardJobTest` · Bruno 14, 19.
**Antes:** PA2, FP8, FP9.

**Como testar:**

1. No back-office (**Eventos** → **Enviar evento avulso**), envie um evento com assinatura inválida, e outro com o
   X-Timestamp deslocado.
2. Reenvie um evento já entregue (**Reenviar**).
3. Bruno: `14 Partner Events`, `19 Partner Faults`.

**Esperado:** assinatura inválida `401` (`8010`), fora da janela `8011`; reenviado → `DUPLICATE`, processado uma vez.

### UC-0051 - Evento perdido

- O cliente não entrega o evento de uma cobrança
- A reconciliação do ORDER consulta a cobrança no cliente e aplica o status
  - Cobrança pendente ou desconhecida depois do prazo e da tolerância: o pedido expira

**Situação:** ✅ (não simulado na Bruno, porque exige esperar o job).
**Cobertura:** Fluxo `OrderReconciliationJobTest`.
**Antes:** FP11.

**Como testar:**

1. Teste automático apenas (`OrderReconciliationJobTest`): na tela, exigiria perturbar a entrega do evento
   (back-office → Demonstração) e esperar o job de reconciliação.

**Esperado:** a cobrança perdida é consultada no cinema e o status aplicado.

### UC-0052 - Pós-venda: e-mail, nota e estorno pendentes

- O e-mail de ingressos que falhou é reenviado pela reconciliação (até 10 tentativas)
- A nota que não chegou é buscada na cobrança; depois de 1 dia, o pedido fica com a nota em atraso
- O cancelamento da nota de pedido estornado é recuperado da cobrança
- O estorno pendente é pedido de novo até o cliente confirmar

**Situação:** ✅ (spec 018). A queda do MAILER e o evento perdido não são simulados na Bruno.
**Cobertura:** Fluxo `OrderReconciliationJobTest`, `OrderEntityTest`, `SimulatorConnectorTest` · Bruno 09 (parcial)
· Tela 014/10.
**Antes:** CP9.

**Como testar:**

1. Compra paga com **Aprovar sem nota**: o pedido mostra a nota pendente; emita a nota depois e confira no app.
2. Bruno: `09 Purchase` (`invoiceOverdue=false`).
3. Queda do e-mail (parar o Mailpit) e nota em atraso de 1 dia: só nos testes automáticos.

**Esperado:** a nota chega ao pedido sem ação do usuário.

### UC-0053 - Jobs rodam numa réplica por vez

- Cada rodada de job só executa com o `JobLock` do serviço (relógio do banco)
- Com várias réplicas, só uma executa a rodada

**Situação:** ✅ (spec 018), verificado localmente com uma réplica.
**Cobertura:** Fluxo `JobLockTest`, `OrderReconciliationJobTest`, `PartnerEventForwardJobTest`.
**Antes:** NU7.

**Como testar:**

1. Teste automático apenas (`JobLockTest`); localmente há uma réplica de cada serviço. A tabela `scheduled_locks` de
   cada banco mostra a última rodada.

**Esperado:** uma rodada por vez.

### UC-0054 - Demonstração de falhas pelo Cine Demo

- O apresentador injeta falhas no sistema do cliente (lentidão, fora do ar, recusas), sem afetar o próprio back-office
- O apresentador muda o tempo de reserva, expira uma reserva agora e reenvia ou perturba eventos

**Situação:** ✅ (specs 022 e 034).
**Cobertura:** Fluxo `FaultTest`, `DemoFlowTest` · Bruno 19, 20 · Tela 034/13–14.
**Antes:** SP5.

**Como testar:**

1. No back-office (**Demonstração**): injete e remova falhas, mude o tempo de reserva, use
   **Expirar agora**; em **Eventos**, reenvie e perturbe eventos.
2. Confira que o próprio back-office continua funcionando com as falhas ativas.
3. Bruno: `19 Partner Faults`, `20 Concurrency and Time`.

**Esperado:** as falhas afetam só as chamadas da plataforma.

### UC-0055 - Checkout e banco do cliente seguros

- O checkout de cartão valida o cartão (Luhn, validade, CVV; `9019`); os dados do cartão não são gravados nem registrados
- O banco PIX recusa o código de outra cobrança (`9021`), cartão em cobrança PIX (`9020`) e cobrança já paga ou
  expirada (`9016`/`9017`)
- O sistema do cliente só aceita chamadas do navegador vindas do Cine Demo (CORS)

**Situação:** ✅ (spec 034).
**Cobertura:** Fluxo `CheckoutFlowTest`, `CardPaymentTest`, `CorsFilterTest` · Bruno 21 (01–04, 06).
**Antes:** SP1, SP2, SP6.

**Como testar:**

1. No checkout do cartão, teste número inválido, validade passada e CVV curto (`9019`).
2. No banco PIX, cole o código de outra cobrança (`9021`) ou de uma cobrança já paga (`9016`).
3. Bruno: `21 Partner Checkout` (01 a 04 e 06 para o CORS).

**Esperado:** erros claros na tela; nenhum dado do cartão gravado (confira o log do simulador).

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

**Como testar:**

1. Bruno: `01 OAuth2` (password, client_credentials, refresh, check_token) e `16 Customer Account` (token do app).

**Esperado:** tokens emitidos e renovados; token inválido recusado.

### UC-0058 - Controle de acesso no ROUTER

- O ROUTER recusa path inválido (`50008`) e rota não permitida para o Access-Code (`50009`)
- O ROUTER recusa os headers que só ele pode enviar (`X-Partner-Code`: `50010`; `X-Customer-Id`: `50012`)
- O ROUTER só aceita rotas `/internal/` com o Access-Code interno (`50011`)
- O ROUTER exige que o token seja do client do Access-Code (`50014`)
- O ROUTER confere o status do serviço antes de repassar

**Situação:** ✅
**Cobertura:** Fluxo `AccessControlRouterFilter*FlowTest` · Bruno 11, 14, 16.
**Antes:** NU2.

**Como testar:**

1. Bruno: `11 Partner Access`, `14 Partner Events`, `16 Customer Account` (Forged Customer Header → `50012`,
   Operator Token On App Access-Code → `50014`, Order Without Login → `50013`).

**Esperado:** cada código de erro do ROUTER aparece no cenário correspondente.

### UC-0059 - Consulta de CEP

- O app ou um serviço informa o CEP
- O POSTAL-CODE responde na mesma requisição (ViaCEP com cache)

**Situação:** ✅ (spec 023).
**Cobertura:** Fluxo `AddressFlowTest`, `AddressValidationFlowTest` · Bruno 02.
**Antes:** NU3.

**Como testar:**

1. No cadastro do app, digite um CEP: o endereço se completa.
2. Bruno: `02 CEP (CINEGATE-POSTAL-CODE)`.

**Esperado:** CEP válido completa a rua, o bairro, a cidade e o estado; CEP inexistente avisa.

### UC-0060 - Regras da plataforma

- Um serviço consulta as regras (`/check-rules`)

**Situação:** ✅ legado. O destino do RULES será decidido na spec 030.
**Cobertura:** Fluxo `RulesFlowTest` · Bruno 03.
**Antes:** NU4.

**Como testar:**

1. Bruno: `03 Rules (CINEGATE-RULES)`.

**Esperado:** as respostas do `/check-rules`.

### UC-0061 - Envio de e-mails

- Um serviço pede o envio (validação de conta, ingressos, estorno, cancelamento)
- O MAILER envia por SMTP e guarda o histórico; toda falha fica como `FAILED`

**Situação:** ✅ (spec 018).
**Cobertura:** Fluxo `MessageFlowTest` · Bruno 06.
**Antes:** NU6.

**Como testar:**

1. Faça qualquer ação que envie e-mail (cadastro, compra, cancelamento) e abra o Mailpit (`:8025`).
2. Bruno: `06 Mailer`.

**Esperado:** e-mail no Mailpit e registro no histórico do MAILER.

### UC-0062 - Usuário usa o app no próprio idioma

- O usuário escolhe o idioma na conta
- O app, os e-mails, os termos, o ingresso e o comprovante seguem o idioma escolhido (padrão pt-BR)

**Situação:** 🕓 spec 027.
**Cobertura:** —

### UC-0070 - Plataforma envia links curtos ao usuário

- Um serviço que manda um link ao usuário (hoje: o e-mail de confirmação do cadastro) pede um link curto ao
  CINEGATE-SHORTENER, com o destino e a validade
  - só destinos do app (origens permitidas): a plataforma não redireciona para outros sites
  - se o encurtador estiver fora, o e-mail sai com o link longo e o cadastro continua
- O usuário abre o link curto (`http://localhost:33001/s/<12 caracteres>`) e o ROUTER o leva ao destino (`302`), sem
  login nem Access-Code
  - o link vale várias vezes até vencer (os leitores de e-mail abrem os links antes do usuário)
  - vencido, desconhecido ou inválido: tela "Link expirado" do app, que leva ao login (reenvio do e-mail) ou ao início
- A plataforma conta os cliques, sem guardar quem clicou (LGPD), e apaga os links vencidos depois de 24 h

**Situação:** ✅ spec 041. Também nos links da recuperação de senha e da troca de e-mail (UC-0011, spec 017).
**Cobertura:** `ShortLinkFlowTest`, `ShortLinkServiceTest`, `ShortCodeTest`, `TargetUrlTest`,
`ExpiredLinkPurgeJobTest` (SHORTENER), `AccessControlRouterFilterFlowTest` (ROUTER), `AccountServiceTest` e
`AccountClientsTest` (USERS) · Bruno 25 e 16 · Tela 041/01–02.

**Como testar:**

1. Crie uma conta pelo app (UC-0003) e abra o e-mail no Mailpit (`:8025`): o link é curto
   (`http://localhost:33001/s/...`).
2. Clique no link: o navegador vai para `http://localhost:4200/account/verify?token=...` e a conta é confirmada.
3. Abra `http://localhost:33001/s/ZZZZZZZZZZZZ`: aparece a tela "Link expirado".
4. Bruno: `25 Short Links` (criação pela conta interna, abertura sem Access-Code, código desconhecido, destino de outra
   origem `13001`, validade fora do intervalo `13002`, criação sem Access-Code interno `50011`).

**Esperado:** o e-mail traz o link curto; o link leva ao app enquanto vale e à tela "Link expirado" depois; destinos
fora do app são recusados.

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
| 2. Usuário: conta | 5 | 1 | 1 |
| 3. Usuário: vitrine | 6 | — | — |
| 4. Usuário: compra | 12 | 2 | 1 |
| 5. Cliente: operação do cinema | 8 | — | 2 |
| 6. Operador | 2 | 2 | 2 |
| 7. Plataforma: integração, falhas e consistência | 9 | — | 1 |
| 8. Plataforma: segurança e serviços de apoio | 6 | — | 1 |
| 9. Negócio da plataforma | — | — | 5 |
| **Total (71)** | **49** | **5** | **17** |

Os 🕓 seguem a ordem do `ROADMAP.md`. O cadastro do cliente (UC-0001, UC-0005) e o console do operador (UC-0043 a
UC-0046) são os próximos do bloco 1.
