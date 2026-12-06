# 021 — Tradução geral para o inglês do português restante

- **Status:** concluida
- **Data:** 2026-12-06
- **Origem:** melhoria técnica (regra "Idioma do projeto" do AGENTS, decisão do usuário de 2026-12-05; item do
  BACKLOG "Traduzir para o inglês o que resta em português no projeto"). Pedido do usuário em 2026-12-06: fazer a
  tradução geral agora, sem esperar cada arquivo ser tocado.
- **Serviços afetados:** comentários e textos de projeto em AUTHORIZATOR, INVOICE, MAILER, ORDER, PARTNER-INTEGRATION,
  PARTNER-SIMULATOR, PAYMENT, POSTAL-CODE (testes), ROUTER, USER-ADDRESSES, USERS; scripts, docker, CI, POM raiz e
  collection Bruno/Postman. **Nenhuma mudança de comportamento.**
- **Depende de:** nenhuma (019 e 020 concluídas)

## Contexto

Desde 2026-12-05 tudo o que é do projeto fica em inglês (código, comentários, logs, `.properties`, banco, SQL,
scripts, testes, collection), e só a documentação fica em pt-br. Os `<description>` dos POMs já foram traduzidos. O
levantamento de 2026-12-06 (busca por acentos e palavras do português, fora de `target/`, `trash/` e da documentação)
mostra que o código Java já está quase todo em inglês. O português restante está em:

| Grupo | Arquivos | Exemplos |
|---|---|---|
| Comentários de configuração | `application.properties` de 9 serviços (o do ROUTER é **CRLF**) | `# DATABASE SETTINGS (banco exclusivo do servico)`, `# CONTA DE SERVICO INTERNA ...` |
| Comentários SQL | `database.sql` de 10 serviços | `-- Carregado pelo support/docker/mysql/init ...` |
| Infra e scripts | `docker-compose.yml`, `mysql/init/00-cinegate.sh`, `01-cinegate-users.sh`, `env.sh`, `build-all.sh`, `start-all.sh`, `stop-all.sh`, `generate-collections.py`, `.github/workflows/ci.yml`, `pom.xml` (raiz, comentário), `.gitignore` | comentários, `echo "ERRO: java nao encontrado ..."`, `sys.exit("padrao de teste nao suportado ...")`, descrição da collection gerada |
| Collection Bruno | ~75 `.bru` (blocos `docs` e nomes dos `test(...)`) | `Confirma o pedido: tipos e total travados ...`, `test("sem o CPF completo", ...)` |
| Collection Postman | `cinegate.postman_collection.json` | **gerada**: só se regenera, não se edita |
| Dados de teste | `OrderServiceTest` | `"chave com espaço"` (chave de idempotência inválida) |

## Escopo

- Dentro: traduzir para o inglês comentários, mensagens de log/erro dos scripts, descrições e textos de teste da
  collection Bruno, e textos de teste que não são dado brasileiro (grupos da tabela acima); regenerar a Postman.
- Fora (decisões D1–D4 abaixo):
  - **conteúdo do cliente** (e-mails do ORDER e do USERS, `terms-1.0.md`/`terms-1.1.md`, descrição padrão da nota
    `"Ingressos de cinema - pedido {orderId}"`, assunto/corpo dos e-mails conferidos nos testes): continua em pt-BR;
    passa para recursos por idioma no item "Idioma do cliente" do BACKLOG;
  - **dados brasileiros de exemplo** (nomes, endereços, cidades: `Taubaté`, `Rua São Caetano`, `Jardim das Nações`,
    CPFs de teste): são dados realistas, não texto do projeto;
  - **identificadores de contrato em português**: campos do ViaCEP (`cep`, `logradouro`, `bairro`, `localidade`, `uf`
    etc.) e códigos de tipo de ingresso do parceiro (`INTEIRA`, `MEIA_ESTUDANTE`, `MEIA_IDOSO`): estão nas respostas
    HTTP e no contrato com o parceiro; renomear exige spec própria (BACKLOG);
  - nomes de pasta da Bruno com termos brasileiros (`02 CEP (...)`, `17 Buyer Data (LGPD)`): CEP e LGPD são nomes
    próprios do domínio;
  - documentação (README, AGENTS, CLAUDE, specs, planning, checkpoints, skills, README dos serviços) e registros
    históricos (mensagens de commit antigas).

## Requisitos

- [x] R1 — Comentários dos `application.properties` em inglês, preservando o final de linha (ROUTER em CRLF); nenhuma
  chave nem valor alterado.
- [x] R2 — Comentários dos `database.sql` em inglês; DDL e seeds iguais.
- [x] R3 — Comentários e mensagens (`echo`, `sys.exit`, descrição da collection) dos scripts, do compose, do CI, do POM
  raiz e do `.gitignore` em inglês; mesma lógica, mesmos códigos de saída.
- [x] R4 — Blocos `docs` e nomes dos `test(...)` da collection Bruno em inglês; requisições, scripts e asserts
  (valores conferidos) iguais.
- [x] R5 — Postman regenerada com `generate-collections.py` (sem edição manual).
- [x] R6 — Textos de teste que não são dado brasileiro nem conteúdo do cliente em inglês (`"chave com espaço"` →
  `"key with space"`), sem mudar o que o teste confere.
- [x] R7 — Nova varredura sem português fora das exceções D1–D4; o item do BACKLOG passa a apontar só o que ficou para
  outras specs (conteúdo do cliente, colunas do ViaCEP, códigos de tipo de ingresso).

## Contratos

Nenhum contrato muda: endpoints, headers, corpos, códigos de erro, rotas Zuul, Access-Codes, tabelas, colunas, seeds e
propriedades ficam iguais. Só mudam comentários, textos de documentação da collection e mensagens dos scripts.

## Plano

1. Configuração: comentários dos `application.properties` (ROUTER com substituição que preserva o CRLF; conferir
   `grep -c $'\r'` antes e depois e `git diff --stat`).
2. SQL: comentários dos `database.sql` e do `00-cinegate.sh`/`01-cinegate-users.sh`.
3. Scripts e infra: `env.sh`, `build-all.sh`, `start-all.sh`, `stop-all.sh`, `generate-collections.py`, compose, CI,
   POM raiz, `.gitignore`.
4. Testes Java: `OrderServiceTest` (R6). `./mvnw -pl platform/cinegate-order test`.
5. Bruno: `docs` e nomes de `test(...)` de cada pasta; `generate-collections.py` (o gerador também valida o formato dos
   testes e scripts).
6. Varredura final (acentos + palavras frequentes do português) e atualização do BACKLOG, ESTADO-ATUAL e desta spec.

## Critérios de aceite

- [x] `./mvnw clean package` verde com os mesmos **631 testes** (nenhum teste novo ou removido; nenhum comportamento
  muda, então não há teste novo a escrever).
- [x] `git diff` sem alteração fora de comentários, textos de `docs`/nomes de teste da Bruno, mensagens dos scripts e o
  dado de teste de R6; finais de linha preservados (`git diff --stat` pequeno no `application.properties` do ROUTER).
- [x] `bash -n` nos scripts `.sh` e `python3 -m py_compile` no gerador.
- [x] Postman regenerada sem erro.
- [x] Collection Bruno completa (01–17) com a plataforma no ar, com o mesmo número de requisições e asserts e 0 falhas
  (135/247), para garantir que a edição dos `.bru` não quebrou nenhum script. Exige recriar os bancos (`down -v`), por
  causa da pasta 14 (ver D5).

## Riscos e decisões

| Data | Decisão / risco | Motivo |
|---|---|---|
| 2026-12-06 | D1 (aprovada pelo usuário) — conteúdo do cliente fica em pt-BR e onde está; sai do Java no item "Idioma do cliente" | regra de 2026-12-05 (conteúdo do cliente segue o idioma do usuário, pt-BR por padrão); o usuário ainda não decidiu a spec do i18n |
| 2026-12-06 | D2 (aprovada pelo usuário) — dados brasileiros de exemplo (nomes, endereços, CPFs) ficam como estão | são dados, não texto do projeto; a plataforma atende o Brasil (CEP, CPF) |
| 2026-12-06 | D3 (aprovada pelo usuário) — campos do ViaCEP e códigos `INTEIRA`/`MEIA_*` ficam; vão para o BACKLOG como renomeação de contrato | mudam respostas HTTP e o contrato com o parceiro (fora de uma tradução sem mudança de comportamento) |
| 2026-12-06 | D4 (aprovada pelo usuário) — pastas `02 CEP` e `17 Buyer Data (LGPD)` mantêm os termos CEP e LGPD | nomes próprios do domínio |
| 2026-12-06 | D5 (autorizada pelo usuário) — autorização para `docker compose ... down -v` na verificação pela Bruno | a pasta 14 cancela uma sessão do simulador; sem recriar os bancos a collection não roda completa |
| 2026-12-06 | Risco: perder o CRLF do `application.properties` do ROUTER | substituição em bytes e conferência por `git diff --stat` (regra do AGENTS) |
| 2026-12-06 | Execução: a descrição de "Partner Route Forbidden" citava `/cinegate-partner-integration/` (nome anterior à spec 020); traduzida já com o recurso atual (`/partners`) | só texto de documentação |
| 2026-12-06 | Execução: a descrição da collection gerada (`generate-collections.py`) passou a citar as pastas 16 e 17, que faltavam | só texto de documentação |
| 2026-12-06 | Execução: textos de exemplo que simulam e-mail ao cliente (`MessageFlowTest`, `06 Mailer/Send Message.bru`) e asserts sobre o termo/e-mail de ingressos ficam em pt-BR | D1 (conteúdo do cliente) |
| 2026-12-06 | Risco: quebrar um script da Bruno ao editar os `.bru` | só textos dentro de `docs { }` e o primeiro argumento de `test(...)`; gerador da Postman + execução completa da collection |

## Registro de execução

| Data | O que foi feito | Verificação |
|---|---|---|
| 2026-12-06 | Spec escrita (rascunho), com levantamento dos arquivos | `./mvnw clean package` antes da mudança: 631 testes, 0 falhas |
| 2026-12-06 | Aprovada pelo usuário com D1–D4 (D5 não autorizada) | — |
| 2026-12-06 | Passos 1–3: comentários de 10 `application.properties`, 10 `database.sql`, `00-cinegate.sh`, `01-cinegate-users.sh`, compose, CI, POM raiz, `.gitignore`; comentários e mensagens de `env.sh`, `build-all.sh`, `start-all.sh`, `status.sh`, `stop-all.sh`, `generate-collections.py` | CRLF do ROUTER: 270 linhas antes e depois; `bash -n` em todos os `.sh`; `py_compile` no gerador |
| 2026-12-06 | Passo 4: `OrderServiceTest` (`"key with space"`, ainda inválida para `[A-Za-z0-9-]{1,64}`) | `./mvnw -pl platform/cinegate-order test`: 130 testes, 0 falhas |
| 2026-12-06 | Passo 5: `docs` de 135 `.bru` e nomes de teste em português (25 distintos); Postman regenerada | diff da Bruno só em linhas de `docs`/`test(...)`; gerador: 16 pastas, 135 requisições |
| 2026-12-06 | Passo 6: varredura final (acentos + palavras frequentes) fora da documentação | sobram só D1 (e-mails, termo, nota, exemplos de e-mail) e D2 (nomes, endereços, `Sao Paulo` de exemplo); BACKLOG: item de tradução trocado por "Renomear identificadores de contrato em português"; ESTADO-ATUAL atualizado |
| 2026-12-06 | Verificação final | `./mvnw clean package`: BUILD SUCCESS, **631 testes, 0 falhas** (os mesmos de antes). Pendente: Bruno completa com a plataforma no ar (D5) |
| 2026-12-06 | Bruno completa (D5 autorizada): `down -v`, `up -d`, `start-all.sh` (11 apps UP no Eureka), pastas 01–17 em ordem | **135 requisições / 247 asserts / 0 falhas** (iguais à spec 020); mensagens traduzidas dos scripts de init e do `start-all.sh`/`status.sh` conferidas na execução. Executor: `run.mjs` próprio no scratchpad (fora do repositório), na imagem `node:20-alpine` |
