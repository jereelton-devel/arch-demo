# Arquitetura de dados — CineGate

Documento vivo de planejamento: como os bancos estão hoje, como acessá-los e para onde vão em um ambiente
distribuído/clusterizado. Complementa [`requisitos-de-hardware.md`](requisitos-de-hardware.md) (tamanho das máquinas)
e as specs do [`ROADMAP.md`](../specs/ROADMAP.md). Origem: conversa com o usuário em 2026-12-04 (conexão ao banco,
opções para microsserviços distribuídos e ambiente clusterizado). Atualize ao mudar banco, usuários, pools ou jobs.

## Estado atual (2026-12-04)

- **Banco por serviço (lógico):** 12 bancos `cinegate_*` em um único MySQL 8 (container `cinegate-mysql`, porta
  3708). O CINEGATE-DISCOVERY não tem banco. Criação em `resources/support/docker/mysql/init/00-cinegate.sh`; DDL e
  seeds no `database.sql` de cada serviço.
- **Sem acesso cruzado:** nenhuma consulta entre bancos, nenhuma chave estrangeira entre serviços (verificado em
  2026-12-04). Dado de outro serviço só pela API, via ROUTER.
- **Usuário por serviço (spec 016, R13):** cada serviço conecta com o próprio usuário MySQL (`cinegate_<serviço>`,
  senha de demonstração `cinegate_<serviço>_pwd`, `mysql_native_password`), com `GRANT ALL` **só** no próprio banco;
  ler outro banco dá `SELECT command denied`. Criação em `resources/support/docker/mysql/init/01-cinegate-users.sh`
  (idempotente). O `root` (`DB_ROOT_PASSWORD` no compose) fica só para administração.
- **Compartilhado:** o servidor (ponto único de falha).
- **Configuração por ambiente:** `DB_HOST`, `DB_PORT`, `DB_USERNAME`, `DB_PASSWORD` em todos os
  `application.properties`. Distribuir os bancos é configuração, não código.
- **Pool de conexões (Hikari):** `maximum-pool-size=3` em todos os serviços com banco.
- **Jobs agendados (`@Scheduled`):** `OrderReconciliationJob` (ORDER), `PixExpirationJob` e `SimulatedPixSettler`
  (PAYMENT), `PartnerEventForwardJob` (PARTNER-INTEGRATION), `ReservationExpirationJob` (PARTNER-SIMULATOR). Todos
  idempotentes (`@Version`, estados), mas **sem bloqueio entre réplicas**.

## Como conectar (ambiente local)

| Campo | Valor (demonstração) |
|---|---|
| Host / porta | `localhost` / **`3708`** |
| Administração | `root` / `root123` (ou `DB_ROOT_PASSWORD` no compose) |
| Serviço | `cinegate_<serviço>` / `cinegate_<serviço>_pwd` (ex.: `cinegate_order` / `cinegate_order_pwd`), só o próprio banco |

Volume criado antes da spec 016 (sem os usuários dos serviços): rode uma vez, sem perder dados,
`docker exec cinegate-mysql bash /docker-entrypoint-initdb.d/01-cinegate-users.sh`.

```bash
docker exec -it cinegate-mysql mysql -uroot -proot123                    # cliente dentro do container
docker exec -it cinegate-mysql mysql -uroot -proot123 cinegate_order -e "SELECT id, status, total FROM orders;"
docker exec -it cinegate-mysql mysql -ucinegate_order -pcinegate_order_pwd cinegate_order   # como o serviço vê
```

Interface gráfica (IntelliJ *Database*, DBeaver, Workbench): mesmos dados; se pedir, use `allowPublicKeyRetrieval=true`
e `useSSL=false` (as mesmas opções dos serviços). Base limpa: `docker compose -f
resources/support/docker/docker-compose.yml down -v && ... up -d` (**apaga todos os dados**).

## Opções para microsserviços distribuídos

| Opção | Isolamento | Custo/operação | Uso |
|---|---|---|---|
| 1. Servidor único, bancos separados, mesmo usuário (até a spec 016) | convenção | mínimo | desenvolvimento local |
| 2. Servidor único, bancos separados, **usuário por serviço** (**hoje**, spec 016) | lógico com permissão | mínimo | dev, homologação, produção pequena |
| 3. **Grupos de instâncias por domínio**, schema + usuário por serviço | físico entre domínios | médio (3–4 instâncias) | **produção distribuída (recomendado)** |
| 4. Uma instância por serviço | total | alto (12 instâncias, backups, upgrades) | escala grande ou exigência própria |

## Recomendação para o ambiente clusterizado

Dois clusters distintos:

1. **Aplicação (Kubernetes):** serviços como pods sem estado, com réplicas e autoescala; o Eureka/Ribbon tira da rota
   a instância que cai. **Banco fora do cluster da aplicação.**
2. **Banco (por grupo):** primário + réplica(s) em outra zona com failover automático (Multi-AZ do RDS, HA do Cloud
   SQL, ou MySQL InnoDB Cluster/Group Replication fora de nuvem). Réplica de leitura opcional para relatórios (011).
   Banco **gerenciado** em produção; StatefulSet só se não houver opção gerenciada.

| Grupo (instância) | Serviços | Motivo |
|---|---|---|
| Acesso | ROUTER, AUTHORIZATOR | tudo passa por eles; isolados do resto |
| Clientes (dados pessoais) | USERS, USER-ADDRESSES | CPF/LGPD: acesso, cifra e auditoria mais rígidos (spec 016) |
| Vendas | ORDER, PAYMENT, INVOICE, PARTNER-INTEGRATION | maior escrita em pico; retenção fiscal das notas |
| Apoio | RULES, POSTAL-CODE, MAILER | baixo risco; cache de CEP pode virar Redis no futuro |

```
Kubernetes (3–4 nós, zonas diferentes)          Bancos gerenciados (fora do cluster)
  ROUTER ×3, AUTHORIZATOR ×2  ───────────────▶  Acesso    [primário + réplica]
  USERS ×2, USER-ADDRESSES ×2 ───────────────▶  Clientes  [primário + réplica]
  ORDER ×2, PAYMENT ×2, INVOICE ×2, P-INT ×2 ─▶  Vendas    [primário + réplica]
  RULES ×2, POSTAL-CODE ×2, MAILER ×2 ────────▶  Apoio     [primário + réplica]
  DISCOVERY ×2 (peers)                           (cada serviço com seu schema e seu usuário)
```

- Em todas as instâncias: **usuário por serviço** com `GRANT` só no próprio schema.
- Promover a instância própria quando justificar: PAYMENT (cartão real → PCI), ORDER (carga).
- PARTNER-SIMULATOR não vai para homologação/produção (é o sistema do parceiro).

## O que o cluster exige do código

1. **Jobs agendados com várias réplicas:** sem bloqueio, cada réplica executa o job: chamadas duplicadas (parceiro,
   adquirente, MAILER) e conflitos 409. Não corrompe dados (idempotência), mas precisa de **bloqueio distribuído**
   (só uma réplica executa): ShedLock **4.x** (compatível com Java 8; a 5.x exige Java 17) ou um bloqueio próprio por
   tabela no banco do serviço (sem dependência nova). Decidir na spec 018.
2. **Conexões:** dimensionar réplicas × pool por instância de banco (ex.: 8 pods de vendas × 10 = 80 conexões no grupo
   Vendas) contra o `max_connections` do MySQL. Hoje o pool é 3; rever na spec 012 com teste de carga.
3. **Nada mais:** a separação física não quebra o código (sem consulta cruzada, sem FK entre serviços; consistência
   por API com idempotência, callbacks e reconciliação da spec 003; mensageria no BACKLOG).

## Onde cada item entra (ordem do ROADMAP: negócio primeiro)

| Item | Spec | Bloco |
|---|---|---|
| Usuário MySQL por serviço (opção 2) | **016 (D4 do usuário; feito)** | negócio |
| Bloqueio distribuído dos jobs agendados | 018 (proposta) ou 012 | negócio (018) |
| Grupos de instâncias, banco gerenciado com réplica/failover, pools | 012 | técnico |
| Réplica de leitura para relatórios | 011 (se a carga pedir) ou 012 | negócio / técnico |

O ambiente **local continua com um servidor só** enquanto o bloco de negócio estiver em andamento.

## Histórico

| Data | O que mudou |
|---|---|
| 2026-12-04 | Primeira versão: estado atual (12 bancos lógicos, 1 servidor, usuário `root`, pool 3, 5 jobs sem bloqueio), conexão local, opções e recomendação para cluster |
| 2026-12-04 | Spec 016 (R13): usuário MySQL por serviço com `GRANT` só no próprio banco (opção 2); `root` só para administração (`DB_ROOT_PASSWORD`); tabelas `personal_data_access_log` no USERS e no INVOICE e CPF do comprador cifrado no INVOICE |
