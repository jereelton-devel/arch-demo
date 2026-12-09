# Requisitos de hardware — CineGate

Documento vivo. Diz quanto de máquina a plataforma precisa para rodar sem problemas de heap, de memória ou de CPU:
**hoje** em ambiente local de máquina única (medido) e, **no futuro**, em ambientes distribuídos e Kubernetes
(previsão). Os números distribuídos são estimativas derivadas da medição local e devem ser revistos quando as specs
012 (containerização/K8s) e 007 (observabilidade) e os testes de carga (BACKLOG) acontecerem.

- **Última medição:** 2026-12-04 (13 JVMs, depois da spec 002; stack Java 8 + Boot 2.0.1).
- **Origem no planning:** IMPL016 (Docker em dev), IMPL027–030 (homologação, produção, Kubernetes) e IMPL036.

## Quando atualizar

Atualize este documento (nova medição + linha no histórico) sempre que:

1. Entrar ou sair um serviço/processo (cada JVM nova soma ~0,4 GB de RAM; ver "Regra de bolso").
2. Mudar o `JAVA_OPTS` de `resources/support/scripts/env.sh`, a versão do Java ou do Spring (spec 004: o Java 11 muda
   o GC padrão e passa a respeitar limites de container).
3. Entrar infraestrutura nova no `docker-compose` ou no cluster (Prometheus/Grafana/OTel na spec 007, mensageria,
   cache, gateway de parceiros, frontend da spec 014).
4. A spec 012 definir imagens/manifests (os números de Kubernetes deixam de ser previsão) ou houver teste de carga.

## Como medir (reproduzível)

Com a plataforma no ar (`start-all.sh`) e a infraestrutura do docker:

```bash
R=resources/support/.run; PIDS=$(cat $R/*.pid | paste -sd,)
ps -o rss=,nlwp=,args= -p $PIDS | awk '{printf "%5d MB %3s threads %s\n",$1/1024,$2,$NF}'   # memória real por JVM
ps -o rss= -p $PIDS | awk '{s+=$1} END{print s/1024, "MB no total"}'
for p in $(cat $R/*.pid); do ~/.jdk/jdk1.8.0_212/bin/jstat -gc $p | tail -1; done              # heap/metaspace usados
docker stats --no-stream cinegate-mysql cinegate-mailpit
top -bn2 -d3 -p $PIDS                                                                           # CPU
```

Sob uso, rode a collection Bruno (pastas 01–07 são repetíveis sem consumir assentos do simulador) e amostre o total a
cada segundo. O build é medido com a plataforma **parada** (o `clean package` reescreve os jars em uso).

## Medição atual (2026-12-04)

Máquina de referência: Intel i5-9300H (4 núcleos / 8 threads), 23 GB de RAM, SSD NVMe, Linux.
`JAVA_OPTS = -Xms64m -Xmx256m -XX:MaxMetaspaceSize=160m -XX:+UseSerialGC` em cada JVM.

| Processo | RAM real (RSS) em repouso | Threads |
|---|---|---|
| CINEGATE-MAILER | 397 MB | 42 |
| CINEGATE-POSTAL-CODE | 391 MB | 42 |
| CINEGATE-AUTHORIZATOR | 384 MB | 44 |
| CINEGATE-RULES | 382 MB | 42 |
| CINEGATE-INVOICE | 379 MB | 42 |
| CINEGATE-PARTNER-INTEGRATION | 373 MB | 43 |
| CINEGATE-PAYMENT | 365 MB | 43 |
| CINEGATE-ORDER | 365 MB | 43 |
| CINEGATE-USERS | 364 MB | 42 |
| CINEGATE-ROUTER | 363 MB | 46 |
| CINEGATE-USER-ADDRESSES | 359 MB | 42 |
| CINEGATE-DISCOVERY | 351 MB | 73 |
| CINEGATE-PARTNER-SIMULATOR | 299 MB | 34 |
| **13 JVMs** | **4,77 GB** (pico sob uso: **4,98 GB**) | |
| MySQL 8 (docker) | 0,45 GB | |
| Mailpit (docker) | 0,01 GB | |
| **Plataforma inteira** | **~5,4 GB** | |

**Spring Boot Admin no CINEGATE-DISCOVERY (spec 038, medido em 2026-12-08, plataforma no ar com a collection Bruno
rodando):** o discovery passou a **432 MB** de RSS (antes 351 MB, +~80 MB), **101 threads** (antes 73: WebFlux/Netty
do cliente que consulta o actuator dos serviços e os streams de eventos), heap usado 47 MB e metaspace 79 MB (limite
160 MB). Nenhuma JVM nova; os demais serviços não mudam (o Admin só lê o actuator deles). Total estimado da
plataforma: **~5,5 GB**, dentro dos perfis abaixo (mínimo de 8 GB, recomendado 16 GB).

**CINEGATE-SHORTENER (spec 041, medido em 2026-12-09, plataforma no ar depois da collection Bruno completa):**
a 14ª JVM, com os mesmos `JAVA_OPTS`, ocupa **345 MB** de RSS (sem Sleuth/Zipkin, um pouco abaixo dos demais
serviços, 396–405 MB na mesma medição). As 14 JVMs somam **5,6 GB**; com MySQL e Mailpit, a plataforma fica em
**~6,1 GB**, ainda dentro dos perfis abaixo (o mínimo de 8 GB fica mais apertado; recomendado continua 16 GB).

**BANK-SIMULATOR (spec 042, medido em 2026-12-09, plataforma no ar depois da jornada do PIX e das pastas Bruno 21 e
27):** a 15ª JVM (banco simulado do usuário, fora da plataforma), com os mesmos `JAVA_OPTS`, ocupa **333 MB** de RSS e
34 threads (sem Spring Cloud, como o simulador do cinema, 362 MB na mesma medição). As 15 JVMs somam **6,07 GB**; com
MySQL e Mailpit, **~6,5 GB**. O app Banco Demo (container nginx) ocupa ~8 MB, imagem de 49 MB e build estático de
344 KB. O mínimo de 8 GB fica no limite (só a plataforma, sem IDE nem navegador); recomendado continua 16 GB.

| Indicador | Valor | Leitura |
|---|---|---|
| Heap usado por JVM | 49–87 MB (máx. 256 MB) | folga de ~3×: **sem risco de `OutOfMemoryError`** no uso de demonstração |
| Metaspace por JVM | 59–74 MB (máx. 160 MB) | folga de ~2× |
| O que ocupa o RSS | heap comprometido (~100 MB) + metaspace + code cache + threads + memória nativa | o limite do heap não é o gargalo; o total de RAM da máquina é |
| Subida completa (`start-all.sh`) | 183 s | CPU no limite durante a subida (13 JVMs iniciando Spring) |
| CPU em repouso | ~0,05 núcleo (somado) | |
| CPU sob uso (Bruno 01–07, 5×, 105 requisições em 15 s) | média 2,6 núcleos, pico 4,5 | |
| Build `./mvnw clean package` (577 testes, plataforma parada) | 76 s; pico de ~1,6 GB de RAM (Maven + surefire) | |
| Disco | ~3 GB | imagem MySQL 0,8 GB, volume 0,2 GB, `~/.m2` 0,36 GB, `target/` ~0,75 GB, JDK |

## Ambiente local — máquina única (hoje)

| Perfil | RAM | CPU | Disco livre | Para quê |
|---|---|---|---|---|
| Mínimo | **8 GB** | 4 núcleos | 10 GB (SSD) | só a plataforma + terminal; sem IDE aberta e sem build com a plataforma no ar. No limite: ~6,5 GB do ambiente local (15 JVMs, spec 042) + ~1,5 GB do sistema |
| **Recomendado** | **16 GB** | 4 núcleos / 8 threads | 20 GB (SSD) | plataforma + IDE (2–4 GB) + navegador + Bruno; build com a plataforma parada |
| Confortável | 24–32 GB | 6–8 núcleos | 30 GB (SSD) | tudo acima + build com a plataforma no ar + observabilidade local (spec 007) ou Kubernetes local (kind/minikube, +2–4 GB) |

Cuidados:
- **Não remova o limite de heap** do `env.sh`: sem ele cada JVM reserva até 1/4 da RAM e o sistema mata processos
  (`Killed` na subida).
- Disco **SSD** importa mais que núcleos para a subida (13 JVMs lendo jars ao mesmo tempo).
- Com 8 GB, dá para reduzir para `-Xmx192m` (o maior heap usado foi 87 MB), mas meça antes de mudar o padrão.

### App do cliente (spec 014, medido em 2026-12-07)

| Processo | RAM | Outros |
|---|---|---|
| Container do app (`cinegate-app`, nginx 1.27 alpine, porta 4200; desde 2026-12-07) | ~7–8 MB | imagem de 73 MB; `build/web` com 24 MB (o `main.dart.js` tem 3 MB) |
| Build da imagem (`flutter build web --release` dentro da imagem `ghcr.io/cirruslabs/flutter:3.24.5`) | pico ~1,1 GB (medido no host, mesmo build) | ~50–60 s por build (sem cache do Flutter entre builds; as dependências ficam numa camada reutilizada). Imagem do Flutter: 2,8 GB de disco, baixada uma vez |
| Desenvolvimento e testes (`~/flutter` no host, `flutter run`/`flutter test`) | — | SDK em `~/flutter` (~2–3 GB de disco); não é preciso para só subir o app |
| Navegador com o app aberto | ~150–300 MB por aba (Chrome) | — |

O container do app quase não pesa; o que conta é o **build** (1,1 GB de pico) e o disco da imagem do Flutter (2,8 GB):
com 8 GB de RAM, compile o app com a plataforma parada ou use `start-app.sh --no-build`.

### Cine Demo, parceiro simulado (spec 034, medido em 2026-12-07)

| Processo | RAM | Outros |
|---|---|---|
| Container `cine-demo` (nginx 1.27 alpine, porta 4300) | ~7 MB | imagem de 49 MB; build estático de 740 KB (~100 kB transferidos com gzip) |
| Build da imagem (`npm ci` + `ng build` dentro de `node:26.14.0-alpine`) | pico ~0,5 GB (`ng build` medido no host) | ~4 s de `ng build`; ~12 s a imagem com as dependências em cache (camada do `package-lock.json`). Imagem do Node: 180 MB, baixada uma vez |
| Desenvolvimento e testes (`~/.node` no host, `npm test`/`ng serve`) | — | Node em `~/.node` (232 MB) + `node_modules` (337 MB); não é preciso para só subir o app |

Comparado ao app do cliente (Flutter), o Cine Demo é leve no build e no disco; não muda a recomendação.

### Regra de bolso para crescer

- **Cada serviço novo:** +0,4 GB de RAM, +60 MB de jar, +1 banco no MySQL (+~15 MB) e ~+15 s na subida.
- **A cada ~4 serviços novos**, reveja o perfil "Recomendado" (16 GB comportam até ~20 JVMs com IDE aberta).

## Previsão — ambientes distribuídos (futuro)

Estimativas, **não medidas**. Partem de ~0,4 GB por JVM em repouso, ~0,5 GB com margem, e da CPU alta só na subida.
Revisar na spec 012 e depois dos testes de carga. O CINEGATE-PARTNER-SIMULATOR não vai para homologação nem produção:
é o sistema do parceiro simulado.

### Docker Compose completo (spec 012, um host)

Os mesmos números do local, mais o overhead dos containers. Um host de **16 GB / 4 vCPU** roda tudo (12 serviços +
MySQL + Mailpit). Com Prometheus + Grafana (spec 007), some ~1–2 GB e use **24 GB**.

### Kubernetes

Por pod de serviço Spring (Java 8, mesmo `JAVA_OPTS`):

| Recurso | requests | limits | Motivo |
|---|---|---|---|
| Memória | 448 Mi | 640 Mi | RSS medido de 350–400 MB + margem; limit acima do pico para evitar `OOMKilled` |
| CPU | 100 m | 1000 m | quase nada em repouso; a subida do Spring precisa de CPU (sem limit alto, a subida passa de minutos e falha nas probes) |

Na spec 004 (Java 11) o heap pode passar a ser definido por `-XX:MaxRAMPercentage` em vez de `-Xmx`, já que o Java 11
reconhece o limite do container. Revisar estes valores nesse momento.

| Ambiente | Pods | RAM dos pods | Infra adicional | Cluster sugerido |
|---|---|---|---|---|
| Kubernetes local (kind/minikube) | 12 serviços × 1 | ~5,5 GB | MySQL ~0,5 GB, Mailpit, overhead do cluster 2–4 GB | máquina de **24–32 GB**, 8 threads |
| Homologação | 12 serviços × 1 | ~5,5–7,5 GB | MySQL (StatefulSet ou gerenciado) 1 GB; Prometheus/Grafana ~2 GB | **3 nós de 4 vCPU / 8 GB** |
| Produção (alta disponibilidade) | DISCOVERY × 2 (peers), ROUTER × 3, AUTHORIZATOR × 2, demais 9 × 2 = **25 pods** | ~11–16 GB | MySQL gerenciado (fora do cluster): 4 instâncias com réplica, ver `arquitetura-de-dados.md`, observabilidade ~3–4 GB, folga para *rolling update* (+1 pod por serviço) | **3–4 nós de 4 vCPU / 16 GB**, em zonas diferentes |

Pontos a decidir na spec 012 (não são hardware, mas mudam o tamanho):
- O Eureka continua no cluster (caminho A da spec 004) ou é substituído pelo DNS de serviços do Kubernetes: sem ele,
  menos 2 pods.
- Banco: recomendação registrada em [`arquitetura-de-dados.md`](arquitetura-de-dados.md): 4 grupos de instâncias
  gerenciadas (Acesso, Clientes, Vendas, Apoio), cada uma com primário + réplica, fora do cluster da aplicação.
- HPA (autoescala) no ROUTER e nos serviços de vendas, a partir do teste de carga.

## Histórico

| Data | O que mudou | RAM da plataforma (JVMs + infra) | Recomendado local |
|---|---|---|---|
| 2026-12-04 | Primeira medição: 13 JVMs (12 serviços + simulador), Java 8, `-Xmx256m`, MySQL + Mailpit; depois da spec 002 | 4,8 GB + 0,46 GB (pico 5,0 + 0,46) | 16 GB |
| 2026-12-07 | Spec 014: app do cliente (Flutter web) servido por `serve-web.py`; JVMs sem mudança (não medidas de novo) | + ~20 MB do servidor; build do app com pico de ~1,1 GB | 16 GB (sem mudança) |
| 2026-12-07 | App do cliente em container (nginx) no lugar do `serve-web.py`; build do Flutter dentro da imagem | + ~8 MB do container (−20 MB do servidor Python); + 2,8 GB de disco (imagem do Flutter) | 16 GB (sem mudança) |
| 2026-12-07 | Spec 034: Cine Demo (Angular) em container nginx; simulador com checkout público e CORS (JVM sem mudança de `JAVA_OPTS`, não medida de novo) | + ~7 MB do container; build com pico de ~0,5 GB; + 0,23 GB de disco (imagem do Node) | 16 GB (sem mudança) |
| 2026-12-09 | Spec 041: CINEGATE-SHORTENER, 14ª JVM (`-Xmx256m`, sem Sleuth) | + 345 MB; 14 JVMs = 5,6 GB, plataforma ~6,1 GB | 16 GB (sem mudança) |
| 2026-12-09 | Spec 042: BANK-SIMULATOR, 15ª JVM (banco simulado do usuário, `-Xmx256m`) + app Banco Demo (nginx) | + 333 MB e ~8 MB; 15 JVMs = 6,07 GB, ambiente local ~6,5 GB | 16 GB (sem mudança; 8 GB no limite) |
