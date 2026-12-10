# SPEC-015 — T20 · Eventos: recepção, fila e alertas

## Metadados

| Campo | Valor |
| --- | --- |
| Identificador da spec | 015 |
| Issue | #17 — T20 · Eventos: recepção, fila e alertas |
| Link da issue | https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/17 |
| Status | EM REVISÃO (implementação concluída e commitada em 05/12, com `clean verify` verde e teste manual contra o Compose (29/29); PD P-01 a P-07 decididas pela opção (a) e Propostas Q-01 a Q-14 aprovadas pelo responsável em 05/12; decisões registradas no argos-infra pelo PR #44, à espera da revisão do Murilo; PR draft empilhado no PR #42) |
| Versão da especificação | 1.2.0 (1.0.0 aprovada em 05/12; a 1.1.0 corrige o texto condicional das PD já decididas, a contagem do catálogo de `type` e registra os ajustes da implementação: Q-10, nomes dos contratos e prazo das lacunas; a 1.2.0, de 09/12, troca a comparação da regra `urls` de começo do endereço para trecho contido nele, por decisão do Murilo de 08/12 registrada como D-03 na SPEC-009 do argos-client, e altera a P-03) |
| Responsável | @Nathan1227n |
| Sprint | Sprint 7 · 04/12 |
| Estimativa | 8 SP · Alta · Backend |
| Dependências | #14 (T15, PR #42 **aberto**, em revisão: heartbeat, chave HMAC derivada de `ARGOS_HMAC_SECRET` + conexão + id do `hmac_key_reissued`, `SessionMonitoring`, `CanonicalJson` em `sessions :: api`); #12 (T16, integrada: `EventChainHmac`, `EventHmacInput`); #13 (T14, integrada: participação, conexão, fim das participações com a sessão); #11 (T13, integrada: versões da blacklist); #6 (T05: contrato do lote e das filas); argos-infra T08 (integrada: topologia do RabbitMQ) |
| Branch | `feat/eventos-fila-alertas`, **empilhada** em `origin/feat/heartbeat-blacklist-assinada` (`11801a9`), porque a T15 ainda não foi integrada. Quando o PR #42 entrar no `develop`: `git rebase --onto origin/develop 11801a9`, `./mvnw clean verify` e troca da base do PR, se já houver PR |
| Fontes documentais | [`argos-infra/docs/project`](https://github.com/Argos-Exam-Monitor-System/argos-infra/tree/develop/docs/project) no commit `cf1fbe7`: `decisoes.md`, `contratos/` (README, eventos e integridade, blacklist, evidências), `glossario.md`, `modelo-de-dados/der-rev3.dbml` (DER rev. 3), `requisitos/requisitos.md` e `testes/plano-de-testes.md` (5.6, seções 5.6, 8, 10 e 11). `argos-infra/rabbitmq/definitions.json` no mesmo commit (SHA-256 `ebef767a…ff1966b`). Locais: SPEC-006 (seções 7.2, 7.8 e 7.11), `docs/contracts/messaging.md`, SPEC-012 (PD-02), SPEC-013 e SPEC-014 |

Tudo o que não está na issue, no registro de decisões ou nos documentos oficiais está marcado
como **Proposta** (Q-xx) ou **PD** (P-xx) e listado na seção 11. Em conflito, vale o
`decisoes.md`. As decisões `B3` (módulo `monitoring`) e `B8` (`ON CONFLICT DO NOTHING`) vêm do
planejamento do backend e são citadas pela issue; não estão no `decisoes.md` porque só afetam
este repositório.

## 1. Contexto

O cliente ARGOS envia os eventos observados em lotes para `POST /api/v1/connections/{id}/events`
(RF-37, RNF-20). A API aceita o lote, publica na fila `api.eventos.processar` com confirmação do
broker e responde `202`; o processamento é posterior e desacoplado (RNF-19). O consumidor da
própria API grava cada evento uma única vez (RNF-07), confere a cadeia de HMAC e a continuidade
da sequência (RNF-21), reaplica a blacklist da versão do evento (RF-39) e registra como eventos
do servidor os indícios de manipulação (`PT-PD-01`, RN-17).

Estado atual (branch da T15):

- A rota do lote é um exemplo fixo da T05 em `application`
  (`br.edu.argos.contract.connection.ConnectionController`), que devolve sempre `202`.
- O módulo `events` grava os eventos do servidor da T14 e da T15 (`ParticipationServerEvents`) e
  tem o cálculo do HMAC encadeado da T16 (`EventChainHmac`), sem conferência.
- Não há dependência de RabbitMQ no backend. A topologia (exchanges, filas quorum com
  `x-delivery-limit: 2`, DLQs classic, `argos.dlx`) é carregada pelo `definitions.json` do
  argos-infra; o usuário da API pode escrever só em `argos.api` e ler só
  `api.eventos.processar`, `api.evidencias.recebidas` e `api.relatorios.concluidos`, sem permissão
  de `configure` (`INF-I5`, `rabbitmq/provision.sh`).
- `conexoes.ultimo_numero_sequencia` existe e não é atualizado (SPEC-014, Q-13).
- A restrição `ck_eventos_campos_por_origem` (V2) exige `assinatura` em todo evento do cliente,
  o que impede gravar os eventos sem HMAC aceitos pelo `PT-PD-06` (rede).
- O `ClientEvent` do OpenAPI exige `hmac` (SPEC-012, observação para a T20).

## 2. Objetivo

Eventos do cliente aceitos com segurança, processados uma vez só e transformados em alertas
(issue #17): a rota real do lote, a publicação confirmada, o consumidor idempotente com as
tentativas e a DLQ, a conferência da cadeia e da sequência, a reaplicação da blacklist, os
eventos do servidor `event_chain_broken` e `client_restarted_offline`, e os eventos internos
`AlertaGerado` e `PrintRegistrado` para os outros módulos.

## 3. Escopo

- Renomear o módulo `events` para `monitoring` (B3): módulo Maven, pacote
  `br.edu.argos.monitoring`, `allowedDependencies` de quem aponta para `events :: api`
  (`evidence`, `realtime`), testes e documentação. Sem mudança de comportamento.
- `POST /api/v1/connections/{id}/events` em `monitoring.http`, no lugar do exemplo da T05: token
  do participante dono da conexão e participação aprovada; senão `401`/`403` e nada publicado.
- Publicação do lote em `api.eventos.processar` com confirmação do broker antes do `202`; broker
  fora ou sem confirmação: `503`; sobrecarga: `429` ou `503`, sempre com `Retry-After`.
- Consumidor idempotente: `id` do cliente e (`conexão`, `sequência`) com `ON CONFLICT DO NOTHING`
  (B8); três tentativas pelo `x-delivery-count`, com espera de 5 s antes da 2ª e de 15 s antes da
  3ª, feita antes do `nack` (`MQ-RT-18`, `0412-espera`); na 3ª falha, DLQ.
- Conferência do HMAC encadeado (forma canônica da T16 com `evidence_id` e `evidence_sha256`,
  `0412-HMAC`) e das lacunas de sequência; problema vira `event_chain_broken`.
- Eventos sem HMAC depois de reinício sem rede: aceitos se a sequência continua, com o evento do
  servidor `client_restarted_offline` e a quantidade de eventos sem assinatura (`PT-PD-06` rede);
  lacuna continua virando `event_chain_broken`.
- Alertas do servidor na tabela `eventos`, com origem servidor, sem sequência e sem HMAC; sem
  tabela de alertas (`PT-PD-01`).
- Reaplicação da blacklist da versão do evento e sinalização da divergência de classificação
  (RF-39).
- Evento ocorrido antes do fim e enviado depois aceito; ocorrido depois do fim recusado (RNF-24);
  ordem pela sequência e pelo horário do servidor (RNF-08).
- `type` validado contra o catálogo de eventos do cliente (`API-Q-10`); `classification` só
  `record` ou `alert` (`0412-classification`).
- `AlertaGerado` e `PrintRegistrado` em `monitoring :: api`.
- Heartbeat: grava a última sequência informada e sinaliza o recuo dela (CT-097; SPEC-014,
  Q-13 deixou para a T20).
- Testes de integração com PostgreSQL e RabbitMQ em Testcontainers para os casos da issue.

## 4. Fora do escopo

- SSE e consulta de eventos pela dashboard (`GET /sessions/{id}/events`, `reviewed`): T21. A T20
  só publica os eventos internos.
- Evidências: criação da evidência pendente, `api.evidencias.recebidas`, `evidence_inconsistent`
  e o alerta do print sem evento (T23). A T20 só publica `PrintRegistrado`.
- Troca de computador e `simultaneous_connection` (T54).
- Geração dos eventos e da cadeia no cliente (T24) e a fila local do cliente (T32).
- Auditoria (T52) e relatórios (T27, T48).
- Configuração das variáveis do RabbitMQ no deploy (T34); a spec só define os nomes.

## 5. Rastreabilidade

| Tipo | Identificadores | Fonte/observação |
| --- | --- | --- |
| Requisitos funcionais | RF-22 (intervalo e reinício), RF-35, RF-36 (print no alerta), RF-37, RF-38, RF-39 | Requisitos (01/12) |
| Requisitos não funcionais | RNF-06, RNF-07, RNF-08, RNF-19, RNF-20, RNF-21, RNF-24 | Requisitos (01/12) |
| Regras de negócio | RN-06, RN-08, RN-13, RN-17, RN-19 | Requisitos (01/12) |
| Decisões | `PT-PD-01`, `PT-PD-06` (rede e arquitetura), `PT-PD-12`, `API-Q-08` (proposta em uso), `API-Q-10`, `T16`, `0412-HMAC`, `0412-classification`, `0412-espera`, `MQ-RT-17`, `MQ-RT-18`, `INF-I5`, `013-Q-06`, `013-Q-16`; B3 e B8 (planejamento do backend, via issue) | `decisoes.md` (`cf1fbe7`) |
| Contratos | Eventos e integridade (classificação, origem, catálogo de `type`, forma canônica, chave HMAC, recepção); regras comuns das filas; `docs/contracts/messaging.md` | `contratos/` |
| Casos de uso | Acompanhar Eventos e Alertas da Sessão; Ingressar em uma Sessão (CT-097) | Plano de Testes 5.6 |
| Casos de teste | CT-053, CT-055, CT-057, CT-094, CT-095, CT-097, MQ-001, MQ-002, MQ-003, MQ-004, MQ-005, MQ-007, MQ-009, MQ-010, MQ-011, DER-006, DER-007, NFR-07, NFR-19, NFR-21, NFR-24, TRN-08, TRN-17 | Issue #17; Plano 5.6 |
| Casos relacionados | NFR-20 (envio só pela interface autenticada; coberto por CT-094) | Plano 5.6 |

## 6. Regras de negócio

| Regra | Origem |
| --- | --- |
| Todo evento é registro ou alerta. É alerta quando bate com a blacklist da sessão; os sinais gerais são sempre alerta. A classificação não depende do `type`. | RF-35, RN-13, RN-19; contrato de eventos |
| No JSON, `classification` vale `record` ou `alert`; o banco guarda `registro` e `alerta`. | `0412-classification` |
| O `type` é validado contra o catálogo; `type` novo entra por PR no contrato. | `API-Q-10` |
| A API reaplica a blacklist da versão do evento e sinaliza a divergência de classificação. | RF-39; MQ-011; CT-057 |
| Eventos do cliente têm `sequence` e HMAC; eventos da API ficam na mesma tabela, com origem servidor, sem sequência e sem HMAC. Não há tabela de alertas. | `PT-PD-01` |
| Forma canônica do HMAC: `hmac_anterior`, `id`, `connection_id`, `sequence`, `occurred_at`, `type`, `classification`, `blacklist_item`, `blacklist_version`, `data`, `evidence_id`, `evidence_sha256`, separados por `\n`; sequência começa em 1; no primeiro evento, `hmac_anterior` são 64 zeros. | `T16`, `0412-HMAC` |
| Cada entrega da chave HMAC gera uma chave nova e `hmac_key_reissued`. Depois de reinício sem rede, os eventos seguem sem HMAC com a sequência contínua; a API aceita e registra `client_restarted_offline` com a quantidade de eventos sem assinatura. Lacuna de sequência gera `event_chain_broken`. | `PT-PD-06` (rede) |
| Lacuna, assinatura inválida ou divergência é indício de manipulação para análise, não conclusão de fraude; nenhum evento é convertido em fraude. | RN-17, RN-08; TRN-08, TRN-17 |
| Idempotência pelo `id` gerado no cliente e pelo par (conexão, sequência). | RNF-07; contrato de eventos; B8 |
| Evento ocorrido antes do fim e enviado depois é aceito; ocorrido depois do encerramento é recusado. | RNF-24; contrato de eventos (recepção) |
| A ordem segue a sequência e o horário do sistema central. | RNF-08 |
| O cliente envia só pela interface autenticada e autorizada, nunca ao broker. | RNF-20 |
| Filas duráveis, mensagens persistentes, confirmação de publicação, ack manual depois de persistir; três tentativas; na 3ª falha, DLQ; o consumidor lê `x-delivery-count` (ausente vale zero) e espera 5 s na 1ª falha e 15 s na 2ª antes do `nack`; nunca republica para atrasar. | `MQ-RT-17`, `MQ-RT-18`, `0412-espera`; regras comuns das filas |
| Os serviços não declaram filas; só conferem que existem. | `INF-I5` |
| O `202` só sai depois da confirmação do broker; sem ela, `503` com `Retry-After`, e o cliente mantém os eventos. Sobrecarga: `429` ou `503` com `Retry-After`. | Issue #17; MQ-001, MQ-007, MQ-010; SPEC-006 |

## 7. Requisitos técnicos

### 7.1 Módulos, contratos e dependências

Sem aresta nova na matriz de `docs/architecture/dependencies.md` (P-05, opção a): `monitoring`
(antes `events`) continua dependendo só de `sessions :: api` e `participation :: api`.

- **Renomeação (B3):** `events/` → `monitoring/` (`git mv`), `artifactId` `monitoring`, pacote
  `br.edu.argos.monitoring`, `@ApplicationModule` com os mesmos `allowedDependencies`;
  `evidence` e `realtime` passam a citar `monitoring :: api`; `ApplicationModulesTest`, testes em
  `application/src/test/java/br/edu/argos/monitoring`, `AGENTS.md`, `modules.md`,
  `dependencies.md` e o índice de specs acompanham. Primeiro commit, só a renomeação.
- **`monitoring`** recebe o lote, publica, consome, confere e grava. Camadas: `http`
  (controller e DTOs movidos de `contract.connection`), `usecases`, `domain` (catálogo de `type`,
  reaplicação, cadeia), `ports`, `persistence`, `messaging` (publicador e ouvinte do RabbitMQ;
  **Proposta Q-12**: camada nova, porque é o primeiro uso real de mensageria), `listeners`
  (eventos do servidor da participação, já existente) e `config`.
- **`participation :: api`** (**P-05**, opção a):
  - `EventSourceAuthorization.authorize(UUID connectionId) → EventSource(connectionId,
    participationId, sessionId, sessionStartedAt, connectionEndedAt)`: confere o participante
    atual (o `CurrentUser` fica em `participation`, que já depende de `auth :: api`), o dono, o
    estado da participação, a substituição da conexão e o início da sessão (seção 7.2). Falha com
    `EventSourceRejected` e o motivo (`NOT_FOUND`, `FORBIDDEN`, `REPLACED`, `NOT_STARTED`),
    traduzido para `404`, `403`, `409` e `409` em `monitoring.http`. *Ajuste na implementação:*
    uma exceção com motivo no lugar das três previstas, e o início da sessão no contexto, porque
    a janela da seção 7.3 precisa dele.
  - `EventSourceDirectory.find(UUID connectionId) → Optional<EventSource>`: o mesmo contexto, sem
    usuário, para o consumidor.
  - `ConnectionHmacKeys.keyFor(UUID connectionId, UUID deliveryId) → String` (base64): a chave da
    entrega, derivada como na T15 (SPEC-014, P-01). A chave nunca vai para log nem para evento.
  - Evento novo `SequenciaRegredida(participationId, sessionId, connectionId, previousLastSequence,
    reportedLastSequence, detectedAt)` (**Proposta Q-10**).
- **`sessions :: api`** ganha `SessionMonitoring.findBlacklistVersion(UUID sessionId, int version)
  → Optional<SessionBlacklist(version, itemsJson)>`, para a reaplicação (as versões são imutáveis;
  o consumidor guarda em cache por sessão e versão). *Ajuste na implementação:* o record se chama
  `SessionBlacklist`, porque `BlacklistVersion` já é uma classe do domínio de `sessions`.
- **`monitoring :: api`** ganha `AlertaGerado` e `PrintRegistrado` (**Proposta Q-09**).
- **`application`**: remove `contract/connection/ConnectionController` e os DTOs do lote (o
  `ProofTokenClaims` e o `ProofTokenSchemaCustomizer` continuam); declara
  `spring-boot-starter-amqp` e `testcontainers-rabbitmq` (teste); configura a conexão com o
  RabbitMQ (seção 7.4); a regra `POST /api/v1/connections/{id}/events` → `PARTICIPANT` já existe
  em `ApiAccessRules`.
- **`monitoring/pom.xml`** declara `spring-rabbit`, `spring-jdbc` (gravação com `ON CONFLICT DO
  NOTHING` e trava por conexão, pelo `JdbcClient`), `spring-web`, `jakarta.validation-api`,
  `jackson-annotations`, `jackson-databind`, `swagger-annotations-jakarta` e `slf4j-api`, sem
  starters, como os outros módulos com rotas.

### 7.2 Rota do lote

`POST /api/v1/connections/{id}/events`, papel `PARTICIPANT`. Corpo `{ "events": [...] }`, de 1 a
100 eventos (`API-Q-08`, proposta em uso). Campos do evento como na SPEC-006 (seção 7.8), com
duas mudanças de contrato:

- `hmac` passa a ser **opcional** (`PT-PD-06` rede): ausente só nos eventos sem assinatura depois
  de reinício sem rede. Quando presente, continua com 64 caracteres hexadecimais minúsculos.
- `type` passa a ser validado contra o catálogo de eventos do cliente (`API-Q-10`, seção 7.6); a
  descrição deixa de dizer que o catálogo "não foi fechado".

| Situação | Resposta | Origem |
| --- | --- | --- |
| Sem token ou token inválido | `401`, nada publicado | CT-094 |
| Token sem papel `participante` | `403`, nada publicado | CT-094; SPEC-007 |
| Corpo inválido: lista vazia ou com mais de 100, campo obrigatório ausente, `connection_id` diferente do `{id}`, `type` fora do catálogo de eventos do cliente (inclusive os `type` do servidor), `classification` fora de `record`/`alert`, `hmac` ou `evidence_sha256` fora do formato, `evidence_id` sem `evidence_sha256` ou o contrário, `sequence` ou `id` repetidos no mesmo lote | `400` com `errors` por campo (`events[3].type`), nada publicado | SPEC-006; `API-Q-10`; **Proposta Q-01** (repetição no lote) |
| Conexão inexistente | `404` | SPEC-006 |
| Conexão de outro participante | `403` | CT-094 |
| Participação pendente ou recusada, ou encerrada sem ter sido aprovada | `403` | CT-094; **Proposta Q-01** (encerrada) |
| Conexão encerrada e substituída por outra da mesma participação (`013-Q-06`) | `409` | SPEC-006 ("Proposta" no contrato); **Proposta Q-01**, como o heartbeat (SPEC-014, Q-05) |
| Sessão ainda não iniciada (participação aprovada antes do início) | `409` | **Proposta Q-01** (RN-06: não há monitoramento) |
| Algum evento com `occurred_at` fora da janela da seção 7.3 | `422` com `errors` por evento (`events[i].occurred_at`), nada publicado | RNF-24, NFR-24; **Proposta Q-02** (código e formato) |
| Sobrecarga (seção 7.4) | `429` com `Retry-After` | Issue #17; **Proposta Q-03** (critério) |
| Broker fora, sem confirmação no prazo, ou mensagem devolvida por falta de rota | `503` com `Retry-After` | Issue #17; MQ-007, MQ-010 |
| Publicado e confirmado | `202` `{ "accepted": n, "received_at": "..." }` | SPEC-006 |

- "Participação aprovada" (**Proposta Q-01**): status `confirmado`, ou `encerrado` com
  `verificado_em` preenchido (aprovada e depois encerrada pelo fim da sessão ou pela saída). É o
  que permite o CT-095: o fim da sessão encerra a participação e a conexão (T14), e os eventos
  ocorridos antes do fim continuam aceitos. Conexão encerrada que ainda é a mais recente da
  participação é aceita, como no heartbeat.
- A autorização e a validação acontecem antes da publicação; qualquer `4xx` não publica nada.
- `accepted` é a quantidade de eventos do lote; as repetições só são descartadas no consumidor.

### 7.3 Janela de ocorrência (RNF-24)

**Proposta Q-02:** um evento é aceito quando

`início da sessão − tolerância ≤ occurred_at ≤ min(fim da conexão, recebido_em + tolerância)`,

com tolerância de 5 s (`argos.monitoring.clock-tolerance`, padrão `PT5S`), porque o
`occurred_at` é calculado pelo cliente a partir do `server_time` (RNF-08) e pode ter pequenas
diferenças. "Fim da conexão" é o `encerrado_em` da conexão, que é o fim da sessão (`011-Q-07`:
o próprio horário-limite no encerramento automático) ou o momento da saída (`PT-PD-05`);
conexão aberta não tem limite além do horário de recebimento. O consumidor confere a mesma
janela de novo (a sessão pode ter terminado entre a rota e o consumo) e descarta o evento
posterior ao fim, sem gravá-lo, com um aviso no log sem dados pessoais.

### 7.4 Publicação

- Conexão: `spring.rabbitmq.*` a partir de `RABBITMQ_HOST` (padrão `127.0.0.1`), `RABBITMQ_PORT`
  (padrão `5672`), `RABBITMQ_API_USER` e `RABBITMQ_API_PASSWORD` (**Proposta Q-03**; os dois
  últimos têm o nome do `.env` do argos-infra). Nenhum valor real em arquivo versionado.
- Exchange `argos.api`, routing key `api.eventos.processar` (`definitions.json`). A API não
  declara exchanges, filas nem bindings (`INF-I5`): sem `RabbitAdmin` e sem beans `Queue`.
- Mensagem como em `docs/contracts/messaging.md`: `{ connection_id, received_at, events }`, com os
  eventos como o cliente enviou (o `data` sem conversão, para a cadeia de HMAC); propriedades
  `content_type = application/json`, `delivery_mode = 2`, `message_id` = `id` do primeiro evento.
- **Proposta Q-03:** publicação com `mandatory = true` e confirmação correlacionada
  (`publisher-confirm-type: correlated`, `publisher-returns: true`). A rota espera a confirmação
  por até 5 s (`argos.monitoring.publish-confirm-timeout`). `nack`, devolução por falta de rota,
  tempo esgotado ou falha de conexão → `503` com `Retry-After: 10`.
- **Proposta Q-03 (sobrecarga):** no máximo 32 lotes esperando confirmação ao mesmo tempo
  (`argos.monitoring.max-in-flight-batches`). Acima disso, `429` com `Retry-After: 5`, sem
  publicar. Os valores dos dois `Retry-After` ficam em propriedades.
- Publicação de um lote é uma mensagem só; o tamanho máximo do lote (100) limita a mensagem.

### 7.5 Consumo

- `@RabbitListener` em `api.eventos.processar` com ack manual, `prefetch = 1` e concorrência 4
  (**Proposta Q-04**; `argos.monitoring.consumer-concurrency`). A fila é conferida pelo
  contêiner (declaração passiva) ao subir; com `missing-queues-fatal: false`, a API sobe mesmo
  com o broker fora e reconecta sozinha (MQ-003, MQ-007).
- Cada mensagem é processada numa transação; o ack só sai depois do commit.
- Serialização por conexão: `pg_advisory_xact_lock` sobre a conexão no início da transação
  (**Proposta Q-04**). Lotes de conexões diferentes rodam em paralelo; os da mesma conexão, um
  por vez, o que mantém a conferência da cadeia correta com várias instâncias.
- Falha no processamento (exceção): o consumidor lê `x-delivery-count` (ausente vale 0). Com 0,
  espera 5 s e faz `nack` com `requeue`; com 1, espera 15 s e faz `nack` com `requeue`; com 2, faz
  `nack` com `requeue`, e o broker manda a mensagem para `api.eventos.processar.dlq` pelo
  `x-delivery-limit: 2` (`MQ-RT-18`, `0412-espera`). A mensagem nunca é republicada. As esperas
  ficam em `argos.monitoring.retry-delays` (padrão `5s,15s`); os testes usam valores menores.
- **Proposta Q-04:** mensagem ilegível (JSON inválido ou sem os campos obrigatórios) não tem
  como dar certo: vai direto para a DLQ (`nack` sem `requeue`, pelo `x-dead-letter-exchange`).
- Conexão inexistente no consumo é falha comum: segue as três tentativas e vai para a DLQ.

### 7.6 Catálogo de `type` e validação

- Eventos do cliente aceitos na rota: os 20 `type` da tabela "Eventos do cliente" do contrato
  (`API-Q-10`, versão de 03/12; a versão 1.0.0 desta spec dizia 21 por erro de contagem). Constante única em `monitoring.domain`; `type` novo exige PR no
  contrato e atualização da constante.
- `type` do servidor (`participant_disconnected`, `event_chain_broken` etc.) enviado pelo cliente
  é `400`, como qualquer `type` fora do catálogo do cliente.

### 7.7 Gravação e idempotência

- `INSERT ... ON CONFLICT DO NOTHING` em `eventos` (B8), sem alvo: cobre a chave primária (`id`) e
  `uq_eventos_conexao_sequencia`. Linha não inserida:
  - mesmo `id` já gravado → retransmissão; ignorada em silêncio (MQ-002, MQ-004, DER-007, NFR-07);
  - mesmo (conexão, sequência) com outro `id` → **Proposta Q-05**: o evento novo não é gravado e a
    API grava `event_chain_broken` com `{"reason":"sequence_reused", ...}` (seção 7.9), porque dois
    eventos diferentes com a mesma sequência indicam fila local refeita (DER-006).
- Colunas: `origem = cliente`, `numero_sequencia`, `tipo_evento`, `classificacao` (seção 7.10),
  `item_blacklist`, `blacklist_versao`, `dados_evento` (o `data` recebido), `ocorrido_em` (o
  `occurred_at` com a precisão recebida, até microssegundos, a do `TIMESTAMPTZ`; o valor é
  truncado ao microssegundo antes de gravar, para o arredondamento do PostgreSQL não mudar o
  segundo usado pelo HMAC), `recebido_em` (o `received_at` da mensagem, horário da API na rota;
  RNF-08), `assinatura` (o `hmac`, ou vazia; P-02), `divergencia_classificacao`, `evidencia_id`
  e `evidencia_sha256` (P-07).
- `evidence_id` e `evidence_sha256` entram no HMAC (`0412-HMAC`), mas `eventos` não tinha colunas
  para eles (DER rev. 3). A V4 as acrescenta (P-07, opção a), porque a conferência adiada da seção
  7.8 precisa deles depois do consumo. Os dois também vão no `PrintRegistrado` para a T23 criar a
  evidência pendente.
- **Proposta Q-11 (ordem, MQ-005):** a ordem dos eventos de uma conexão é `numero_sequencia`; entre
  conexões e para os eventos do servidor, `recebido_em` e depois `ocorrido_em`. Nenhuma rota de
  consulta nesta tarefa (T21); o teste confere a ordenação no banco.

### 7.8 Conferência da cadeia de HMAC

- Chave de um evento de sequência `s`: a entrega `hmac_key_reissued` da conexão com o maior
  `from_sequence ≤ s` (em empate, a mais recente), derivada por
  `ConnectionHmacKeys.keyFor(conexão, id da entrega)` (SPEC-014, P-01).
- `hmac_anterior` (**P-01**, opção a): cada chave abre uma cadeia nova. O evento com `sequence`
  igual ao `from_sequence` da entrega usa 64 zeros; os seguintes usam o `hmac` do evento `s − 1`.
  Evento assinado cujo anterior não tem HMAC não confere (`invalid_hmac`).
- **Proposta Q-06 (momento da conferência):** um evento assinado é conferido quando ele e o
  anterior de que depende estão gravados: ao gravar `s`, a API confere `s` (se o anterior já
  existe) e `s + 1` (se já tinha chegado antes e não abre o período de uma chave). Assim a
  chegada fora de ordem (MQ-005, uma retentativa de 5 s ou 15 s) não gera alerta falso, e cada
  par é conferido uma vez. A mensagem canônica é remontada dos campos
  gravados (`dados_evento` canonicalizado pelo `CanonicalJson`, `ocorrido_em` truncado ao segundo,
  `classificacao` e `item_blacklist` como o cliente enviou, P-06) e dos campos do print guardados
  conforme a P-07.
- HMAC que não confere, ou evento assinado sem chave que o cubra → `event_chain_broken` com
  `{"reason":"invalid_hmac","sequence":s,"event_id":"..."}`. O evento fica gravado: é fato
  observado (RN-08) e a assinatura inválida é indício para análise (RN-17).

### 7.9 Lacunas, recuo e reuso de sequência

- **P-04 (lacuna), opção a:** tarefa agendada a cada 10 s (`argos.monitoring.gap-check-interval`).
  Lacuna é uma sequência que falta abaixo da maior gravada; vira um `event_chain_broken`
  (`sequence_gap`) quando continua aberta 60 s depois de aparecer (`argos.monitoring.gap-grace`).
  *Ajuste na implementação:* o prazo conta de quando a instância vê a lacuna pela primeira vez, e
  não do `recebido_em` do evento seguinte, porque, com a fila parada (MQ-003) ou numa
  retentativa, o `recebido_em` já é antigo quando o lote é gravado e daria alerta falso. São
  vigiadas as conexões com lote gravado pela instância nos últimos 15 min
  (`argos.monitoring.gap-watch-window`); na primeira rodada, também as conexões com evento
  recebido nesse intervalo (subida ou reinício da API). A gravação trava a conexão como o consumo
  e confere de novo; a lacuna que cruza outra já sinalizada não é sinalizada de novo (a parte que
  chega depois não repete o alerta, e várias instâncias não duplicam).
- **Proposta Q-10 (recuo, CT-097):** o heartbeat passa a gravar
  `conexoes.ultimo_numero_sequencia` com o `last_sequence` informado. Se ele vier menor que o
  gravado (o cliente perdeu o fim da fila local, por exemplo depois de reinício), a participação
  publica `SequenciaRegredida`, e o `monitoring` grava `event_chain_broken` com
  `{"reason":"sequence_regressed","previous_last_sequence":N,"reported_last_sequence":M}`. A
  conexão encerrada não é atualizada (o heartbeat dela não grava nada, SPEC-014). *Ajuste na
  implementação:* a versão 1.0.0 dizia `max(atual, last_sequence)`; com o máximo, o valor gravado
  nunca desceria e todo heartbeat seguinte ao recuo acusaria de novo. Gravando o valor
  informado, o recuo é acusado uma vez, pelo heartbeat que o traz.
- Reuso de sequência: seção 7.7 (Q-05).
- Dados de `event_chain_broken` por motivo (**Proposta Q-07**): `sequence_gap`
  (`missing_from`, `missing_to`), `invalid_hmac` (`sequence`, `event_id`), `sequence_reused`
  (`sequence`, `event_id` gravado, `rejected_event_id`), `sequence_regressed` (acima). Classificação
  `alerta` (indício, RN-17); `ocorrido_em` = horário da detecção; sem sequência, HMAC, item e versão
  (`PT-PD-01`).

### 7.10 Reaplicação da blacklist e divergência (RF-39)

- A API lê a versão `blacklist_version` do evento (`findBlacklistVersion`); versão ausente ou
  inexistente na sessão → usa a versão vigente (**Proposta Q-08**).
- Classificação do servidor:
  1. `type` de sinal geral (RN-19) é sempre `alert`: `window_hidden_from_capture`,
     `virtual_machine_detected`, `network_changed`, `proxy_changed`, `monitor_connected`,
     `client_tampering_detected`, `clock_changed`, `windows_session_locked`,
     `windows_session_switched` e `debugger_attached` (**Proposta Q-08**: a correspondência entre
     esses `type` e os itens de sinal geral do catálogo, que não têm regras).
  2. Os demais `type` são `alert` quando o `data` bate com as regras de algum item da versão, e
     `record` quando não bate. As regras são as de `rules` (SPEC-006, seção 7.8; V3 da T12); o
     formato de `data` por `type` não existe no contrato e segue os campos da P-03, opção a.
- **P-06, opção a:** o evento guarda a
  classificação e o item **do cliente** (o fato relatado, coberto pelo HMAC) e
  `divergencia_classificacao = true` quando o servidor discorda; como só há dois valores, a
  classificação do servidor é a oposta. O evento conta como alerta quando
  `classificacao = alerta` **ou** há divergência (RF-39: "sinalizar como alerta a divergência"), e
  publica `AlertaGerado`. Exemplos: item da blacklist enviado como registro → `registro` com
  divergência, conta como alerta (CT-057); alerta do cliente sem correspondência no servidor →
  `alerta` com divergência.

### 7.11 Eventos sem HMAC (`PT-PD-06` rede)

- Evento sem `hmac` é aceito e gravado com `assinatura` vazia (P-02, opção a: migration V4), desde
  que a sequência continue: lacuna continua sendo tratada pela seção 7.9.
- **Proposta Q-07 (`client_restarted_offline`):** um evento do servidor por trecho contínuo de
  eventos sem HMAC dentro do mesmo lote, classificação `alerta`, `ocorrido_em` = `occurred_at` do
  primeiro evento do trecho, `dados_evento`
  `{"unsigned_events": n, "from_sequence": a, "to_sequence": b}`. Um trecho que se estende por
  dois lotes gera dois eventos, cada um com a sua parte; somados, dão a quantidade total.
- Evento assinado cujo anterior não tem HMAC não confere (P-01, opção a). Depois do reinício, o
  cliente recebe uma chave nova no heartbeat (`has_credentials = false`), que abre uma cadeia
  nova a partir de `last_sequence + 1`.

### 7.12 Eventos internos

**Proposta Q-09:**

- `AlertaGerado(eventId, sessionId, participationId, connectionId, origin, type,
  classificationDivergence, blacklistItem, serverBlacklistItem, evidenceId, occurredAt,
  receivedAt)` em `monitoring :: api`, para
  todo evento gravado que conta como alerta (classificação `alerta` ou divergência, P-06): do
  cliente, da T20 (`event_chain_broken`,
  `client_restarted_offline`) e os já gravados pela T14 e pela T15 (`windows_user_mismatch`,
  `participant_disconnected`). Consumidor previsto: T21 (SSE). Repetição descartada não publica.
- `PrintRegistrado(eventId, sessionId, participationId, connectionId, evidenceId, evidenceSha256,
  occurredAt)`, para todo evento do cliente gravado com `evidence_id`. Consumidor previsto: T23.
- Publicados com o `ApplicationEventPublisher` dentro da transação do consumo (os ouvintes da T21
  e da T23 usarão `@ApplicationModuleListener`, com o registro de publicação do Modulith).

### 7.13 Migration V4

`V4__eventos_do_cliente.sql` (P-02 e P-07, opção a):

- acrescenta `evidencia_id UUID` e `evidencia_sha256 CHAR(64)`, opcionais, em `eventos` (P-07), e
  a restrição de que os dois existem juntos;
- troca `ck_eventos_campos_por_origem` por `(origem = 'cliente' AND numero_sequencia IS NOT
  NULL) OR (origem = 'servidor' AND numero_sequencia IS NULL AND assinatura IS NULL AND
  evidencia_id IS NULL)` (P-02).

O DER rev. 3 não exige assinatura no evento do cliente (só diz "vazio nos eventos do servidor"),
então a P-02 não muda o modelo; as colunas da P-07 mudam, e o `der-rev3.dbml` do argos-infra
precisa acompanhar. A V1 a V3 não são alteradas. `PostgreSQLDerConstraintsTest` passa a aceitar
cliente sem assinatura e a recusar print em evento do servidor.

### 7.14 Segurança e privacidade

- Nenhum token, chave HMAC, `data` de evento ou corpo de lote no log. Logs só com ids, contagens e
  motivos.
- O consumidor não confia na mensagem para autorizar: a autorização é da rota (CT-094), e a fila só
  recebe publicações da própria API (permissão de escrita só em `argos.api`).
- O cliente nunca fala com o broker (RNF-20).

### 7.15 Testes sem broker

O profile `test` (testes HTTP sem banco, `WithoutDatabase`) passa a excluir a autoconfiguração do
RabbitMQ; a porta de publicação vira mock como as portas com banco (**Proposta Q-13**). Os testes
de integração que sobem sem profile e não tratam do lote desligam o consumidor
(`spring.rabbitmq.listener.simple.auto-startup=false`), para não consumir do broker local da
máquina, se houver um.

## 8. Critérios de aceitação

- **CA-01 — Lote aceito (CT-055, MQ-001, NFR-19):** participante dono, participação aprovada,
  sessão em andamento: `202` com `accepted` e `received_at`; a mensagem está em
  `api.eventos.processar` antes do `202` (confirmação), é consumida e os eventos ficam em `eventos`
  com origem cliente, sequência, assinatura e `recebido_em`.
- **CA-02 — Sem autorização (CT-094, NFR-20):** sem token `401`; token inválido `401`; professor
  `403`; outro participante `403`; participação pendente `403`; recusada `403`: nenhuma mensagem
  publicada e nada gravado.
- **CA-03 — Validação:** `type` fora do catálogo, `type` do servidor, `classification` inválida,
  `connection_id` diferente, sequência repetida no lote, `hmac` fora do formato: `400` sem
  publicar.
- **CA-04 — Broker (MQ-007, MQ-010):** broker parado: `503` com `Retry-After`, nada gravado; broker
  sem confirmar (pausado): `503` com `Retry-After`; com o broker de volta, o mesmo lote é aceito.
- **CA-05 — Sobrecarga:** acima do limite de lotes em voo: `429` com `Retry-After`.
- **CA-06 — Uma vez só (MQ-002, MQ-004, DER-006, DER-007, NFR-07):** o mesmo lote enviado duas
  vezes e a mesma mensagem entregue duas vezes gravam cada evento uma vez; mesma sequência com
  outro `id` não grava o segundo e gera `event_chain_broken` (`sequence_reused`).
- **CA-07 — Consumidor parado (MQ-003, NFR-19):** com o consumidor parado, o lote recebe `202` e
  fica na fila; ao voltar, é gravado.
- **CA-08 — Três falhas (MQ-009):** mensagem que falha sempre é entregue três vezes, com as
  esperas antes do 2º e do 3º `nack`, e vai para `api.eventos.processar.dlq`; outra mensagem
  publicada depois é processada normalmente.
- **CA-09 — Ordem (MQ-005):** lotes consumidos fora de ordem ficam ordenáveis pela sequência e
  pelo `recebido_em`, e a cadeia de HMAC é conferida sem alerta falso.
- **CA-10 — Integridade (NFR-21, CT-097, TRN-17):** HMAC alterado → `event_chain_broken`
  (`invalid_hmac`); evento removido do meio → `event_chain_broken` (`sequence_gap`) depois do prazo
  da P-04; recuo da última sequência no heartbeat → `event_chain_broken` (`sequence_regressed`); a
  participação continua aprovada e nada mais muda.
- **CA-11 — Reinício sem rede (`PT-PD-06`):** eventos sem HMAC com a sequência contínua gravados
  e um `client_restarted_offline` com a quantidade; com uma lacuna no meio, também
  `event_chain_broken`.
- **CA-12 — Classificação (CT-053, CT-057, MQ-011, TRN-08):** evento que bate com a blacklist da
  versão é alerta; o que não bate é registro; sinal geral é sempre alerta; evento da blacklist
  enviado como registro fica `registro` com divergência e conta como alerta (P-06); a versão
  usada é a do evento, mesmo que a vigente seja outra; nenhuma ação automática.
- **CA-13 — Fim (CT-095, NFR-24):** depois do `end`, evento ocorrido antes do fim e enviado depois
  é aceito e gravado; evento ocorrido depois do fim é recusado (`422`) e não é gravado.
- **CA-14 — Eventos internos:** `AlertaGerado` publicado uma vez por alerta gravado e
  `PrintRegistrado` uma vez por evento com print; nenhum para repetições.
- **CA-15 — Arquitetura e contrato:** Modulith verde com o módulo `monitoring` e sem aresta nova
  (P-05 a); `openapi.json` regenerado (só descrições, `hmac` opcional e `422` no lote);
  `ApiAuthorizationMatrixTest` verde.

## 9. Estratégia de testes

| Camada | Cenário | Caso oficial | Prioridade | Estado |
| --- | --- | --- | --- | --- |
| Integração (HTTP + PostgreSQL + RabbitMQ) | Lote aceito, confirmado, consumido e gravado | CT-055, MQ-001, NFR-19 | Alta | PASS (`EventBatchApiIntegrationTest`, `ct055…`, `mq003…`) |
| Integração | Sem token, token inválido, professor, outro participante, pendente, recusado: nada publicado nem gravado | CT-094, NFR-20 | Alta | PASS (`ct094…`; também 404 e 409 sessão não iniciada; CA-03 em `loteInvalido…`) |
| Integração | Mesmo lote duas vezes; mesma mensagem duas vezes; mesma sequência com outro id | MQ-002, MQ-004, DER-006, DER-007, NFR-07 | Alta | PASS (`mq002…`, `der006…`; DER-006 também em `PostgreSQLDerConstraintsTest`) |
| Integração | Consumidor parado e retomado | MQ-003 | Alta | PASS (`mq003…`) |
| Integração | Lotes fora de ordem | MQ-005 | Média | PASS (`mq005…`) |
| Integração | Broker parado (contêiner próprio) e broker pausado sem confirmar | MQ-007, MQ-010 | Alta | PASS (`EventBrokerOutageIntegrationTest`; inclui o 429) |
| Integração | Três falhas: esperas e DLQ; fila principal não bloqueia | MQ-009 | Alta | PASS (`mq009…`) |
| Integração | Classificação, sinal geral e divergência | CT-053, CT-057, MQ-011, TRN-08 | Alta/Média | PASS (`ct053Ct057Mq011Trn08…`) |
| Integração | HMAC inválido, lacuna, recuo no heartbeat, reinício sem rede | NFR-21, CT-097, TRN-17 | Alta | PASS (`nfr21Trn17…`, `ct097…`, `eventosSemHmacDepoisDeReinicio`) |
| Integração | Evento antes do fim enviado depois; evento depois do fim | CT-095, NFR-24 | Alta | PASS (`ct095Nfr24…`) |
| Unitário | Catálogo de `type`, janela de ocorrência, escolha da chave e do `hmac_anterior`, reaplicação, espera pelo `x-delivery-count`, limite de lotes em voo | — | — | PASS (seção 12) |
| Regressão | Matriz de papéis, OpenAPI, Modulith, DER, heartbeat, participação, vetor HMAC | — | — | PASS (`clean verify`) |
| Manual | API no profile `local` contra o RabbitMQ, o PostgreSQL e o Keycloak do Compose do argos-infra (critério "testado contra a peça real") | CT-094, CT-055, CT-053, CT-057, CT-095, CT-097, MQ-001, MQ-002, MQ-004, MQ-005, MQ-007, MQ-009 (DLQ), NFR-07, NFR-19, NFR-21, NFR-24, TRN-17 | — | PASS (29/29, 05/12; seção 12) |

O RabbitMQ dos testes é `rabbitmq:3.13.7-management-alpine` (a versão do Compose) com uma cópia
byte a byte do `definitions.json` do argos-infra em `application/src/test/resources/rabbitmq/`
(**Proposta Q-12**; SHA-256 conferido no teste), e um usuário com as mesmas permissões do
`provision.sh` (sem `configure`), para provar que a API não declara nada. O cliente real (T24)
ainda não envia eventos: o teste faz o papel do cliente, com a cadeia calculada pelo
`EventChainHmac`.

## 10. Plano de implementação

- [x] Branch empilhada na T15.
- [x] Commit 1: renomear `events` → `monitoring` (sem comportamento novo); `clean verify` verde
      sozinho (784 testes, `4673eb5`).
- [x] V4 (P-02, P-07) e ajuste do `PostgreSQLDerConstraintsTest`.
- [x] `sessions :: api`: `findBlacklistVersion`.
- [x] `participation :: api`: `EventSourceAuthorization`, `EventSourceDirectory`,
      `ConnectionHmacKeys`, `SequenciaRegredida`; heartbeat grava `ultimo_numero_sequencia`.
- [x] `monitoring`: rota, DTOs (movidos do exemplo), validação, janela, publicador com
      confirmação e limite em voo.
- [x] `monitoring`: consumidor, tentativas, gravação idempotente, cadeia, lacunas, reaplicação,
      eventos do servidor, `AlertaGerado` e `PrintRegistrado`.
- [x] `application`: AMQP, propriedades, remover o exemplo, profile `test` sem broker.
- [x] Testes da seção 9; regenerar `openapi.json`.
- [x] `./mvnw spotless:apply` e `./mvnw clean verify`; registro na seção 12; docs (`README`
      com as variáveis do RabbitMQ, `modules.md`, `dependencies.md`, `messaging.md`, índice).
- [x] Teste manual contra o Compose (05/12, 29/29 PASS).

## 11. Dependências e decisões pendentes

| Item | Tipo | Efeito | Estado |
| --- | --- | --- | --- |
| P-01 · `hmac_anterior` depois de troca de chave e depois de eventos sem HMAC (SPEC-012, PD-02) | Decisão (T20, T24; contrato do argos-infra) | O contrato só diz que o primeiro evento usa 64 zeros. (a) **Recomendada:** cada chave abre uma cadeia nova: o evento com `sequence` igual ao `from_sequence` da entrega usa 64 zeros; os seguintes usam o `hmac` do evento `s − 1`. Evento assinado cujo anterior, no mesmo período de chave, não tem HMAC → `event_chain_broken`. O cliente não precisa guardar HMAC entre reinícios. (b) Cadeia contínua entre chaves: `hmac_anterior` = `hmac` do último evento assinado, pulando os sem HMAC; o cliente precisa persistir o último HMAC no disco. Qualquer opção precisa do Murilo e entra em `contratos/eventos-e-integridade.md` | DECIDIDA (a) em 05/12 |
| P-02 · Gravar evento do cliente sem HMAC | Decisão (schema) | `ck_eventos_campos_por_origem` exige assinatura no evento do cliente. (a) **Recomendada:** migration V4 que exige só a sequência no evento do cliente (seção 7.13); `hmac` opcional no OpenAPI. (b) Não gravar os eventos sem HMAC (contraria `PT-PD-06`, que manda aceitar) | DECIDIDA (a) em 05/12 |
| P-03 · Formato de `data` por `type` para a reaplicação | Decisão (T11, T18, T24; contrato do argos-infra) | Sem campos combinados, a API não consegue reaplicar as regras. (a) **Recomendada:** fixar no contrato os campos usados pela reaplicação: `process_started`/`process_ended`: `name`, `original_name`, `path`, `command_line`, `signer` (regras `process_names` e `original_names` por igualdade sem diferenciar maiúsculas; `signers` por igualdade; `command_line_contains` por trecho, sem diferenciar maiúsculas); `browser_url_changed`: `url` (regras `domains` pelo host igual ou subdomínio; `urls` por trecho contido no endereço, sem diferenciar maiúsculas e ignorando termo vazio; até a versão 1.1.0 era pelo prefixo, alterado na 1.2.0 pela D-03 da SPEC-009 do argos-client); `browser_extension_detected` e `vscode_extension_detected`: `extension_id` (`extension_ids` por igualdade); `window_focus_changed`: `window_title`, **sem** reaplicar `window_titles`, porque o título é registro (`PT-PD-03`); os demais `type` sem regra: o servidor classifica como registro, salvo os sinais gerais. Nomes iguais aos exemplos da SPEC-006 (`name`, `original_name`, `path`, `window_title`). (b) Reaplicar só pelo `blacklist_item`: alerta se o nome informado existe na versão; não pega o evento da blacklist enviado como registro sem item (CT-057) | DECIDIDA (a) em 05/12 |
| P-04 · Quando acusar lacuna de sequência | Decisão | (a) **Recomendada:** tarefa agendada a cada 10 s (`argos.monitoring.gap-check-interval`): lacuna é uma sequência que falta abaixo da maior recebida, quando o evento seguinte a ela foi recebido há mais de 60 s (`argos.monitoring.gap-grace`); um `event_chain_broken` (`sequence_gap`) por lacuna, sem repetir; só conexões com evento recebido nos últimos 15 min. Tolera a chegada fora de ordem das retentativas (até 20 s). (b) Na hora do consumo, quando `s − 1` não existe: simples, mas gera alerta falso em toda chegada fora de ordem (MQ-005) | DECIDIDA (a) em 05/12; na implementação, o prazo conta de quando a lacuna aparece, e não do `recebido_em` (seção 7.9) |
| P-05 · Autorização do lote sem `auth :: api` em `monitoring` | Decisão (arquitetura) | `monitoring` não pode depender de `auth`. (a) **Recomendada:** `participation :: api` oferece `EventSourceAuthorization` (dono, estado, substituição), como já faz no heartbeat; sem aresta nova. (b) Abrir `monitoring → auth :: api` (muda a matriz; ADR) | DECIDIDA (a) em 05/12 |
| P-06 · Como sinalizar a divergência de classificação (RF-39, CT-057, MQ-011) | Decisão (T21, T48) | O catálogo não tem `type` de divergência; o DER tem `divergencia_classificacao`. (a) **Recomendada:** no próprio evento (seção 7.10): `classificacao` e `item_blacklist` como o cliente enviou, `divergencia_classificacao = true` quando o servidor discorda; o evento conta como alerta se `classificacao = alerta` ou houver divergência, e publica `AlertaGerado`. A mensagem do HMAC continua remontável da linha gravada; a T21 e os relatórios aplicam a mesma regra de "conta como alerta". O item que o servidor encontrou vai só no `AlertaGerado` (`serverBlacklistItem`). (b) Gravar a classificação do servidor (ou "o alerta prevalece") em `classificacao`: a classificação do cliente deixa de estar na linha e precisaria de outra coluna para conferir o HMAC depois. (c) Além de (a), um evento do servidor `classification_divergence` (alerta), o que exige PR no catálogo de `type` | DECIDIDA (a) em 05/12 |
| P-07 · Onde guardar `evidence_id` e `evidence_sha256` do evento | Decisão (schema; T23) | Entram no HMAC (`0412-HMAC`), mas `eventos` não tem colunas para eles, e a conferência adiada (Q-06) precisa remontar a mensagem depois do consumo. (a) **Recomendada:** a V4 acrescenta `evidencia_id UUID` e `evidencia_sha256 CHAR(64)`, opcionais, em `eventos`; a T23 também ganha o hash declarado à mão para comparar com o recebido (`PT-PD-04`) e para o aviso que chega antes do evento (EVD-014). Muda o DER: precisa da revisão do Murilo e de atualizar o `der-rev3.dbml`. (b) Guardar os dois em `dados_evento` sob uma chave reservada: sem mudar o DER, mas mistura dado da API com o fato observado, e a T21 teria de esconder a chave. (c) Conferir só no consumo: evento que chega antes do anterior fica sem conferência, o que abre uma brecha no NFR-21 quando há retentativa | DECIDIDA (a) em 05/12 |
| Q-01 · Respostas da rota: repetição no lote `400`; encerrada sem aprovação `403`; substituída `409`; sessão não iniciada `409`; participação "aprovada" inclui a encerrada que foi aprovada (7.2) | Proposta | Permite o CT-095 e mantém o padrão do heartbeat | APROVADA em 05/12 |
| Q-02 · Janela de ocorrência com tolerância de 5 s, `422` por evento na rota e nova conferência no consumo (7.3) | Proposta | Recusa do evento posterior ao fim (RNF-24) visível ao cliente | APROVADA em 05/12 |
| Q-03 · Variáveis do RabbitMQ, `mandatory`, confirmação em até 5 s, `503` com `Retry-After: 10`, até 32 lotes em voo e `429` com `Retry-After: 5` (7.4) | Proposta | Deploy (T34) precisa das variáveis | APROVADA em 05/12 |
| Q-04 · Consumidor com `prefetch` 1, concorrência 4, trava por conexão, mensagem ilegível direto para a DLQ (7.5) | Proposta | Paralelismo entre conexões sem quebrar a cadeia | APROVADA em 05/12 |
| Q-05 · Mesma sequência com outro `id`: não grava e acusa `sequence_reused` (7.7) | Proposta | Fila local refeita vira indício | APROVADA em 05/12 |
| Q-06 · Conferência do HMAC quando o evento e o anterior estão gravados, remontando a mensagem da linha gravada (7.8) | Proposta | Tolera a chegada fora de ordem; depende da P-07 | APROVADA em 05/12 |
| Q-07 · `data` e classificação de `event_chain_broken` e `client_restarted_offline` (um por trecho sem HMAC em cada lote) (7.9, 7.11) | Proposta | Dashboard e relatórios | APROVADA em 05/12 |
| Q-08 · Versão ausente ou inexistente usa a vigente; tabela `type` → sinal geral (7.10) | Proposta | Reaplicação | APROVADA em 05/12 |
| Q-09 · Campos de `AlertaGerado` e `PrintRegistrado`, também para os alertas do servidor da T14 e da T15 (7.12) | Proposta | Consumidores T21 e T23 | APROVADA em 05/12 |
| Q-10 · Heartbeat grava `ultimo_numero_sequencia` e publica `SequenciaRegredida` no recuo (7.9) | Proposta | Detecção do CT-097 pela última sequência informada | APROVADA em 05/12; ajustada na implementação: grava o valor informado, e não o máximo, para o recuo ser acusado uma vez (7.9) |
| Q-11 · Ordem: sequência por conexão; `recebido_em` e `ocorrido_em` entre conexões (7.7) | Proposta | MQ-005; a consulta é da T21 | APROVADA em 05/12 |
| Q-12 · Camada `messaging` em `monitoring`; cópia do `definitions.json` nos testes com o usuário da API sem `configure` (7.1, 9) | Proposta | Testes iguais à topologia real | APROVADA em 05/12 |
| Q-13 · Profile `test` sem RabbitMQ, publicador como mock (7.15) | Proposta | Testes HTTP sem infraestrutura | APROVADA em 05/12 |
| Q-14 · `ocorrido_em` gravado com a precisão recebida; o HMAC usa o valor truncado ao segundo (SPEC-012, P-04) | Proposta | A ordem entre eventos do mesmo segundo fica pela sequência | APROVADA em 05/12 |
| Observação — fila local refeita no cliente | Para o Murilo (T24, T32) | Se o cliente tirar o contador da sequência da própria fila local, apagar o fim da fila e reiniciar sem rede faz a sequência voltar e reaproveitar números nunca enviados, o que a API não distingue de eventos legítimos se o primeiro heartbeat depois disso já informar um valor maior que o anterior. O recuo (Q-10) e o reuso (Q-05) cobrem os outros casos. O cliente deveria guardar o contador fora da fila | REGISTRADO |
| PR #42 (T15) | Dependência | Branch empilhada; rebase quando integrar | ABERTO |
| T24 (cliente real) e Compose | Dependência | "Testado contra a peça real" depende do cliente enviar eventos; a API foi testada contra o RabbitMQ, o PostgreSQL e o Keycloak reais do Compose (05/12) | API: FEITO; cliente real: PENDENTE |
| T21, T23, T34, argos-infra | Consumidores | SSE dos alertas, evidência pendente, variáveis no deploy; decisões registradas no `decisoes.md`, no contrato de eventos e no DER pelo PR #44 do argos-infra (revisão do Murilo) | Registrado |

## 12. Registro de implementação e validação

| Campo | Registro |
| --- | --- |
| Arquivos modificados | Branch `feat/eventos-fila-alertas`, empilhada em `origin/feat/heartbeat-blacklist-assinada` (`11801a9`), **commits `4673eb5` (renomeação), `dfce149` (contratos de `participation` e `sessions`), `d3dd79f` (`monitoring`, V4, `application`, OpenAPI), `3d78d66` (testes) e o de documentação**. **Renomeação (B3):** `events/` → `monitoring/` (módulo Maven, pacote `br.edu.argos.monitoring`, POM raiz e `application/pom.xml`, `package-info` de `evidence` e `realtime`, `ApplicationModulesTest`, javadocs que citavam `events`); feita com `mv`, então o Git só mostra a renomeação depois do `git add`. **`monitoring` (novo comportamento):** `api/AlertaGerado`, `PrintRegistrado`; `domain/ClientEvent`, `ClientEventTypes`, `EventBatch`, `OccurrenceWindow`, `Blacklist`, `SequenceGap`, `ServerEvent` (`receivedAt`, `isAlert`, fábricas de `event_chain_broken` e `client_restarted_offline`), `domain/exceptions/*`, `domain/integrity/ChainVerification`, `KeyDelivery`, `KeyPeriods`; `ports/ClientEventStore`, `EventBatchPublisher`; `persistence/JdbcClientEventStore` (novo), `JpaServerEventStore` (`saveAndFlush`, `recebido_em`), `entities/Evento` (colunas da V4); `usecases/ReceiveEventBatchUseCase`, `ProcessEventBatchUseCase`, `BlacklistVersions`, `DetectSequenceGapsUseCase`, `SequenceGapWatch`, `SequenceGapReporter`, `MonitoringAlerts`, `MonitoringClock`, `BatchReceipt`; `messaging/RabbitEventBatchPublisher`, `EventBatchListener`, `EventBatchMessages`, `RetryDelays`; `http/controllers/EventBatchController`, `MonitoringProblems`, `ContractDocs`, `http/dto/EventBatchDtos`, `Examples`, `SharedSchemas`, `http/mappers/EventBatchHttpMapper`; `listeners/ParticipationServerEvents` (`SequenciaRegredida` e `AlertaGerado`); `config/SequenceGapScheduler`; `pom.xml`. **`participation`:** `api/EventSource`, `EventSourceAuthorization`, `EventSourceDirectory`, `EventSourceRejected`, `ConnectionHmacKeys`, `SequenciaRegredida`; `usecases/EventSourceService`, `ConnectionHistory` (novos), `HeartbeatUseCase` (grava a última sequência informada e acusa o recuo); `domain/Connection`; `ports/ParticipationStore` e `persistence/JpaParticipationStore` (`findConnection`). **`sessions`:** `api/SessionBlacklist` (novo), `SessionMonitoring`, `usecases/SessionMonitoringService`. **`application`:** `V4__eventos_do_cliente.sql` (nova; V1 a V3 intactas); `contract/connection/ConnectionController` removido e `ConnectionDtos` só com `ProofTokenClaims`; `pom.xml` (`spring-boot-starter-amqp`, `testcontainers-rabbitmq`); `application.yml` (RabbitMQ, `argos.monitoring.*`, `management.health.rabbit.enabled: false`); `application-test.yml` (sem `RabbitAutoConfiguration`). **Testes:** novos `EventBatchApiIntegrationTest`, `EventBrokerOutageIntegrationTest`, `RabbitDefinitionsCopyTest`, `BlacklistTest`, `ClientEventTypesTest`, `OccurrenceWindowTest`, `ChainVerificationTest`, `EventBatchMessagesTest`, `RabbitEventBatchPublisherTest`, `RetryDelaysTest`, `SequenceGapWatchTest`, `support/TestBroker`, `MonitoringApi`, `SimulatedClient`, `src/test/resources/rabbitmq/definitions.json` (cópia byte a byte); movidos `EventChainHmacTest` e `EventHmacVectorTest`; ajustados `PostgreSQLDerConstraintsTest`, `PostgreSQLMigrationIntegrationTest`, `RelationalFixtures`, `WithoutDatabase`, `ExampleParticipations`, `ExampleRequests`, `ApiHttpTest`, `ApiErrorHandlingTest`, `ContractNamingTest`, `ContractValidationTest`, `OutsideLocalProfileTest` e os testes de integração que sobem sem profile (consumidor desligado). **Docs:** esta spec, `docs/specs/README.md`, `docs/openapi/openapi.json`, `docs/contracts/messaging.md`, `docs/architecture/modules.md`, `docs/architecture/dependencies.md`, `README.md` (variáveis do RabbitMQ, módulos), `AGENTS.md` (stack e módulos). |
| Comandos executados | `./mvnw spotless:apply` (05/12, BUILD SUCCESS; reformatou 30 arquivos Java, só formatação). `./mvnw clean verify` (05/12, terminou às 16:53:02 −03:00, **BUILD SUCCESS** em 2 min 35 s). Durante a implementação: `./mvnw -pl application -am test -Dtest=OpenApiDocumentTest -Dsurefire.failIfNoSpecifiedTests=false -Dargos.openapi.update=true` para regenerar o contrato, e rodadas parciais dos testes novos. `sha256sum` da cópia do `definitions.json`: `ebef767a162348726d7fe6ae13693be3e4eef4e10a136ca25f34bec84ff1966b`, igual ao do `argos-infra` em `cf1fbe7`. |
| Testes executados | `clean verify`: **851 testes, 0 falhas, 0 erros, 0 ignorados** (784 antes desta tarefa); Checkstyle com 0 violações e Spotless limpo em todos os módulos. Da T20, integração com PostgreSQL 16.6 e RabbitMQ 3.13.7 (Testcontainers): `EventBatchApiIntegrationTest` 13 e `EventBrokerOutageIntegrationTest` 2. Unitários: `BlacklistTest` 18, `ClientEventTypesTest` 12, `ChainVerificationTest` 6, `OccurrenceWindowTest` 3, `RabbitEventBatchPublisherTest` 3, `RetryDelaysTest` 3, `SequenceGapWatchTest` 3, `EventBatchMessagesTest` 2, `RabbitDefinitionsCopyTest` 2. Regressão: `ApiAuthorizationMatrixTest` 510, `ArgosApplicationTest` 17, `ParticipationApiIntegrationTest` 17, `SessionsApiIntegrationTest` 15, `PresetsApiIntegrationTest` 14, `PostgreSQLDerConstraintsTest` 13, `HeartbeatApiIntegrationTest` 10, `OpenApiDocumentTest` 10, `ApiErrorHandlingTest` 10, `PostgreSQLMigrationIntegrationTest` 7, `EventChainHmacTest` 19, `EventHmacVectorTest` 4, `ApplicationModulesTest` 2, `ContractValidationTest` 2, `ContractNamingTest` 2, `OutsideLocalProfileTest` 3. |
| Resultados observados | **CA-01 / CT-055, MQ-001, NFR-19:** PASS — `202` com `accepted: 2` e `received_at`; com o consumidor parado, a mensagem já está na fila no `202`; os eventos ficam em `eventos` com origem cliente, sequência, `assinatura` igual ao `hmac`, `recebido_em` igual ao `received_at` e `evidencia_id`/`evidencia_sha256` no print; um `AlertaGerado` e um `PrintRegistrado`. **CA-02 / CT-094, NFR-20:** PASS — sem token e token inválido `401`; professor, outro participante, pendente e recusado `403`; conexão inexistente `404`; sessão não iniciada `409`; fila vazia (consumidor parado) e nada gravado. **CA-03:** PASS — `type` fora do catálogo e `type` do servidor (`events[0].type`), `connection_id` diferente, `hmac` fora do formato, sequência repetida (`events[1].sequence`), `classification` inválida e lista vazia: `400`, nada publicado. **CA-04 / MQ-007, MQ-010:** PASS — `rabbitmqctl stop_app`: `503` com `Retry-After: 10`, `health` continua `200`; broker pausado (`docker pause`): `503` com `Retry-After: 10` depois de 2 s; com o broker de volta, o mesmo lote recebe `202` e é gravado uma vez. **CA-05:** PASS — com o limite de 1 lote em voo e o broker pausado, o segundo envio recebe `429` com `Retry-After: 5`. **CA-06 / MQ-002, MQ-004, DER-006, DER-007, NFR-07:** PASS — o mesmo lote duas vezes e a mesma mensagem publicada duas vezes gravam 2 eventos e 1 alerta; mesma sequência com outro `id`: não grava e gera um só `event_chain_broken` (`sequence_reused`, com `event_id` e `rejected_event_id`), também no reenvio. **CA-07 / MQ-003:** PASS. **CA-08 / MQ-009:** PASS — conexão inexistente: três entregas, com esperas de 500 ms e 1000 ms no teste (padrão 5 s e 15 s), e DLQ com `x-death` `delivery_limit` depois de ≥ 1,5 s; um lote publicado depois foi gravado antes; mensagem ilegível na DLQ sem espera (`rejected`). **CA-09 / MQ-005:** PASS — lote 3–4 antes do 1–2: ordem pela sequência e nenhum `event_chain_broken` depois do prazo. **CA-10 / NFR-21, CT-097, TRN-17:** PASS — HMAC alterado: `invalid_hmac` na sequência 2, o evento fica gravado e o seguinte confere; evento 4 removido: `sequence_gap` 4–4 depois do prazo, uma vez; recuo do heartbeat (5 → 3): um `sequence_regressed`, que não se repete com o mesmo valor; participação continua `confirmado`. **CA-11 (`PT-PD-06`):** PASS — eventos 3, 4 e 6 sem HMAC gravados com `assinatura` vazia; dois `client_restarted_offline` (`2, 3–4` e `1, 6–6`); `sequence_gap` 5–5; chave nova a partir de 7 abre cadeia nova sem `invalid_hmac`. **CA-12 / CT-053, CT-057, MQ-011, TRN-08:** PASS — ChatGPT como alerta: alerta sem divergência; editor como registro: registro; ChatGPT como registro: registro com divergência e `serverBlacklistItem`; alerta sem correspondência: alerta com divergência; `virtual_machine_detected` como registro: divergência (sinal geral); Discord com a versão 1 (sem comunicação): registro sem divergência, com a versão 2: divergência; 5 `AlertaGerado`; participação `confirmado`. **CA-13 / CT-095, NFR-24:** PASS — depois do `end`, evento anterior ao fim `202` e gravado; posterior ao fim e anterior ao início `422` com `events[0].occurred_at`, sem gravar. **CA-14:** PASS (contagens acima). **CA-15:** PASS — Modulith verde sem aresta nova; matriz de papéis verde; `openapi.json` regenerado. |
| Evidências disponíveis | Saída local de `./mvnw clean verify` (BUILD SUCCESS, 851 testes) e relatórios em `application/target/surefire-reports` (não versionados). O log do consumo mostra as três tentativas (`tentativa 1 de 3 … 500 ms`, `2 de 3 … 1000 ms`, `3 de 3 … 0 ms`) e a mensagem ilegível; nenhum `ACCESS_REFUSED`: a API conferiu a fila e publicou com o usuário sem `configure`. Diferença do `openapi.json`: só a rota do lote — descrições (operação, `400`, `403`, `409`, `connection_id`, `hmac`, `id`, `occurred_at`, `sequence`, `type`, `EventBatchAccepted`), `hmac` fora de `required` e a resposta `422`. |
| Teste manual (05/12) | Profile `local`, `java -jar` do `application`, banco novo `argos_t20_manual` (V1 a V4 aplicadas) no PostgreSQL 16.6, Keycloak (realm `argos-dev`) e RabbitMQ 3.13.7 do Compose do argos-infra, com a topologia e os usuários criados pelo `rabbitmq-init` real (`provision.sh`); a API conectada com o usuário `RABBITMQ_API_USER` (sem `configure`). Tokens reais por authorization code + PKCE: `professor-a` (`argos-dashboard`), `participante-1` e `participante-2` (`argos-client`). Roteiro HTTP próprio em Python, que faz o papel do cliente: a cadeia HMAC é calculada pela forma canônica do contrato, conferida antes contra o `vetor-hmac.json` (3/3), independente do `EventChainHmac`. **29/29 PASS:** CT-094 (`409` antes do início; `401` sem token; `403` para outro participante, professor e participação pendente; `404` para conexão inexistente; fila e banco sem nada); MQ-001/CT-055 (`202` com `accepted: 3`; 3 linhas com assinatura, fila vazia); MQ-004/NFR-07 (lote repetido, `202`, nada duplicado); MQ-005 (5 antes da 4, ambos gravados, sem lacuna); NFR-21/TRN-17 (HMAC adulterado → `event_chain_broken` `invalid_hmac`, servidor, alerta, sem sequência e sem HMAC; participação segue `confirmado`); CT-097/PD-06 (7 e 8 sem HMAC, nova chave a partir da 9 → `client_restarted_offline` `{"unsigned_events":2,"from_sequence":7,"to_sequence":8}` e segundo `hmac_key_reissued`, sem quebra extra); CT-057 (alerta sem item na blacklist → `divergencia_classificacao`); lacuna 11 → `event_chain_broken` `sequence_gap` pela **tarefa agendada real** (≤ 75 s); MQ-009 (mensagem ilegível publicada pelo admin em `argos.api` vai para `api.eventos.processar.dlq` com `x-death` `rejected`, retirada em seguida); MQ-007/NFR-19 (`docker stop` do RabbitMQ → `503` com `Retry-After: 10`, `/actuator/health` 200; `docker start` → os consumidores se reconectam e o reenvio entra uma vez); CT-095 (ocorrido antes do `end`, enviado depois → `202` e gravado); NFR-24 (ocorrido depois do fim → `422` em `events[0].occurred_at`); fila e DLQ vazias no fim; fila `quorum` com `x-delivery-limit` 2 e DLX `argos.dlx`. Log da API: 0 `ERROR`, 0 `ACCESS_REFUSED`, nenhum JWT, `Bearer` ou chave HMAC; os `WARN` são do broker parado (reconexão) e dos indícios esperados. Um `participant_disconnected` apareceu porque o roteiro não mandou heartbeat por mais de 15 s (comportamento da T15). Não cobertos à mão (só nos testes de integração): três falhas reais do consumidor com as esperas de 5 s e 15 s, MQ-010 (broker pausado sem confirmar) e o `429`, MQ-003, `PrintRegistrado` e alerta de blacklist reconhecido. |
| Defeitos encontrados | Durante a implementação: (1) `ContractValidationTest` contava os corpos validados só nos pacotes antigos — `monitoring.http` incluído; (2) `OpenApiDocumentTest` acusou o contrato desatualizado, como esperado — regenerado e revisado; (3) o ouvinte de teste dos eventos internos era um `record`, e o Modulith precisa de proxy CGLIB nos `@TransactionalEventListener` — trocado por classe. Achados de projeto, resolvidos antes dos testes e registrados nas seções 7.1, 7.7 e 7.9: Q-10 com `max` acusaria o recuo a cada heartbeat; o prazo das lacunas pelo `recebido_em` daria alerta falso com a fila parada; a leitura JDBC na mesma transação precisava do `saveAndFlush` dos eventos do servidor; o arredondamento do `TIMESTAMPTZ` poderia mudar o segundo do HMAC. Nenhum defeito em aberto. |
| Limitações | Teste manual contra o RabbitMQ, o PostgreSQL e o Keycloak do Compose executado em 05/12 (linha acima); o cliente real (T24) ainda não envia eventos, então o papel do cliente foi feito pelo roteiro manual e pelos testes, com a topologia e as permissões do `argos-infra`. A detecção das lacunas guarda em memória quando cada lacuna apareceu: depois de reinício da API, o prazo recomeça; várias instâncias não duplicam o alerta (trava e conferência das já sinalizadas), mas isso não tem teste com duas instâncias. A espera antes do `nack` ocupa um consumidor (4 por instância). P-01 a P-07 e as Q com efeito fora do backend foram levadas ao `decisoes.md` (prefixo `015`), a `contratos/eventos-e-integridade.md` e ao `der-rev3.dbml` pelo PR #44 do argos-infra, que aguarda a revisão do Murilo; a contagem do catálogo (20 `type`) foi conferida no contrato de 03/12. PR draft com base na branch da T15; CI e revisão pendentes. |
| Alteração 1.2.0 (09/12/2026) | **Regra `urls` por trecho contido** (decisão do Murilo de 08/12, D-03 da SPEC-009 do argos-client; altera a P-03). Arquivos: `monitoring/domain/Blacklist` (`matchesUrl` troca "começa por" por "contém" e ignora termo vazio) e `BlacklistTest` (termo no meio do endereço, termo em maiúsculas nos parâmetros, endereço da regra antiga dentro de outro endereço, trecho que não chega a ser o termo e termo vazio). Comandos, em contêiner `eclipse-temurin:21-jdk-noble` sobre o `git archive` da árvore de trabalho, porque a máquina usada não tem JDK 21: `./mvnw -B -q spotless:check`, sem violações; `./mvnw -B -pl application -am test -Dtest=BlacklistTest -Dsurefire.failIfNoSpecifiedTests=false`, **BUILD SUCCESS**, `BlacklistTest` com 23 testes (eram 18), 0 falhas. `./mvnw clean verify` não foi executado localmente: fica para o CI do PR. Limitações: o item livre de site do preset continua aceitando só domínio ou URL `http`/`https` (`FreeItemValue`, SPEC-010), então um termo solto só entra pelo catálogo; o cliente compara com o endereço como o navegador mostra, completando `https://`, então o termo com `http://` não bate, e o termo com `www.` não bate no Chrome, que o esconde (SPEC-009 do argos-client). O contrato em `argos-infra/docs/project` muda por PR próprio. **Complemento (09/12, revisão do PR #57):** (1) o domínio do endereço e o da regra `domains` são comparados sem o ponto final (`chatgpt.com.` é o mesmo site que `chatgpt.com`), igual ao cliente; (2) o item livre de site do preset vira regra como o navegador mostra o endereço: `PresetBlacklistService.siteTerm` tira o `http://`/`https://`, o `www.` do começo, o trecho depois de `#` e as barras do fim; o nome do item continua como foi digitado e o valor com `?` também vai para `urls`. Testes: `BlacklistTest` (domínio com ponto final no endereço e na regra; regra só com `.` não bate) e `SessionsApiIntegrationTest` (TRN-19 com `http://www.…/a/#b` e `https://WWW.…/`). Verificação pelo CI do PR. |

## 13. Definition of Done

- [x] Escopo implementado sem alterações fora da issue.
- [x] Todos os CA verificáveis atendidos.
- [x] Testes aplicáveis executados e registrados com evidência (automáticos: 851 PASS; manual
      contra o Compose: 29/29 PASS em 05/12; cliente real T24 ainda não envia eventos).
- [x] Rastreabilidade, documentação e decisões pendentes atualizadas (no argos-infra: PR #44, em revisão).
- [x] Compatibilidade, segurança e privacidade revisadas.
- [ ] Revisão e aprovação da equipe registradas.
