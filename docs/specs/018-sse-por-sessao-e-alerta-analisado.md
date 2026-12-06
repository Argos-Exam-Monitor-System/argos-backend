# SPEC-018 — T21 · SSE por sessão e alerta analisado

## Metadados

| Campo | Valor |
| --- | --- |
| Identificador da spec | 018 (número da issue, como a 027 e a 028) |
| Issue | #18 — T21 · SSE por sessão e alerta analisado |
| Link da issue | https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/18 |
| Status | EM REVISÃO (PR #49 aberto em 06/12; decisões no argos-infra pelo PR #46; implementação concluída em 06/12; `clean verify` com 891 testes e teste manual atrás do Nginx da T34 com 43/43; PD P-01 a P-05 decididas pela opção (a) e Propostas Q-01 a Q-14 aprovadas em 06/12) |
| Versão da especificação | 1.0.0 (aprovada em 06/12) |
| Responsável | @Nathan1227n |
| Sprint | Sprint 7 · 04/12 |
| Estimativa | 3 SP · Média · Backend |
| Dependências | #17 (T20, integrada: lote de eventos, fila, alertas e `AlertaGerado`); #13 (T14, integrada: `IngressoSolicitado`, `ParticipanteAprovado`, `ParticipanteRecusado`, `ParticipanteSaiu`); #14 (T15, integrada: `ParticipanteDesconectado`, `ParticipanteReconectado`); #11 (T13, integrada: `SessaoEncerrada`); #7 (T07: rotas 23, 24 e 25 já na matriz de acesso); #6 (T05: exemplos das rotas e das mensagens); #28 (T54, PR #48 aberto: eventos da troca de computador, ver 7.3) |
| Branch | `feat/sse-alerta-analisado`, criada a partir de `origin/develop` (`4a0860d`) em 06/12, sem upstream |
| Fontes documentais | [`argos-infra/docs/project`](https://github.com/Argos-Exam-Monitor-System/argos-infra/tree/develop/docs/project) no commit `de20753`: `decisoes.md`, `contratos/` (README, eventos e integridade, identidade), `glossario.md`, `modelo-de-dados/der-rev3.dbml` (DER rev. 3), `requisitos/requisitos.md` e `testes/plano-de-testes.md` (seções 5.6, 9 e 15). Infra: `nginx/templates/default.conf.template` (T34, rota do SSE). Locais: SPEC-006 (rotas 23 a 25, seções 7.9 e 7.10), SPEC-007 (matriz e `SessionOwnerLookup`), SPEC-013, SPEC-014, SPEC-015 (seção 7.12) e `docs/architecture/dependencies.md` |

Tudo o que não está na issue, no registro de decisões ou nos documentos oficiais está marcado
como **Proposta** (Q-xx) ou **PD** (P-xx) e listado na seção 11. Em conflito, vale o
`decisoes.md`.

**Aprovação.** Em 06/12/2026 o responsável decidiu as PD P-01 a P-05 pela opção (a) recomendada
e aprovou as Propostas Q-01 a Q-14. As Propostas continuam marcadas no texto porque ainda não
entraram no registro de decisões do argos-infra; valem para esta implementação.

## 1. Contexto

A dashboard acompanha a sessão em tempo real: participantes, eventos e alertas, com destaque e
som para alertas (RF-41, RF-42), e o professor marca alertas como analisados (RF-44). O
coordenador acompanha em modo consulta as sessões em andamento de outros professores, sem
conduzi-las (RF-49, RN-11, RN-12, `PT-PD-11`). A latência aceitável é de até 2 s (p95) entre o
evento aceito pela API e a exibição, com 50 participantes (`PT-PD-15` / `0312-Q11`).

Decisões já tomadas que valem aqui:

- `API-R-01`: no stream o token vai só no header `Authorization: Bearer`; a dashboard usa
  `fetch` (`@microsoft/fetch-event-source`).
- `0312-Q9`: a saída voluntária chega pelo evento SSE `participante` com `kind: left`.
- `INF-I3`: o Nginx tem `proxy_buffering off` e `proxy_read_timeout` longo na rota do SSE; o
  template da T34 já tem `location ~ ^/api/v1/sessions/[^/]+/stream$` com `proxy_read_timeout 1h`.
- `PT-PD-01` e `015-P-06`: alertas do cliente e do servidor ficam em `eventos`; um evento conta
  como alerta quando `classificacao = alerta` **ou** há divergência de classificação.
- `015-Q-11`: ordem dos eventos por `sequence` na conexão; entre conexões e para eventos do
  servidor, horário de recebimento e depois de ocorrência.
- Em aberto no `decisoes.md`: nomes dos eventos SSE em português (`API-Q-06`), proposta em uso.

Estado atual do código (`origin/develop`, `4a0860d`):

- `GET /sessions/{id}/stream`, `GET /sessions/{id}/events` e `POST /events/{id}/reviewed` são
  exemplos fixos da T05 em `application/.../contract/stream/StreamController` e
  `application/.../contract/event/EventController`. A matriz da T07 já os protege: `stream` e
  `events` com `SESSION_READ` (recurso sessão) e `reviewed` com `SESSION_CONDUCT` (recurso
  **evento**).
- Não há `SessionOwnerLookup` para `SessionResource.EVENT`; por isso `reviewed` nega a todos
  (falha fechado, SPEC-007). `monitoring` não pode implementá-la porque não depende de `auth`, e
  `dependencies.md` deixa a escolha para a T21.
- Eventos internos já publicados e que a T21 vai ouvir: `IngressoSolicitado`,
  `ParticipanteAprovado`, `ParticipanteRecusado`, `ParticipanteDesconectado`,
  `ParticipanteReconectado`, `ParticipanteSaiu` (`participation :: api`), `SessaoEncerrada`
  (`sessions :: api`) e `AlertaGerado` (`monitoring :: api`).
- Faltam eventos internos para: registro gravado (só o alerta é publicado), troca de
  horário-limite, troca de código e alerta analisado.
- O módulo `realtime` existe, vazio, com `allowedDependencies` para `auth`, `sessions`,
  `participation`, `monitoring` e `evidence` (todos `:: api`), sem dependências Maven.
- `eventos.analisado_em` e `eventos.analisado_por_id` (FK para `usuarios`) existem desde a V2;
  não há migration nesta tarefa.

## 2. Objetivo

A dashboard recebe participantes, eventos e alertas da sessão na hora, por um stream SSE
autenticado aberto pelo professor dono ou pelo coordenador, e o professor dono marca alertas como
analisados, com o registro de quem e quando e o alerta atualizado enviado pelo stream.

## 3. Escopo

- `GET /api/v1/sessions/{id}/stream` com `SseEmitter`, autenticado pelo Bearer; professor dono e
  coordenador (modo consulta).
- Mensagens `participante` (`requested`, `approved`, `connected`, `disconnected`, `left`),
  `evento`, `alerta` e `sessao` (`deadline_changed`, `code_changed`, `ended`), conforme a
  SPEC-006, seção 7.10, e a tabela da seção 7.3. A mensagem `relatorio` depende da P-05.
- Comentário `: keep-alive` a cada 15 s.
- `POST /api/v1/events/{id}/reviewed`: só alertas; só o professor dono; registra quem e quando;
  envia o alerta atualizado pelo stream.
- `SessionOwnerLookup` do recurso evento (falha fechado deixa de valer para `reviewed`).
- `GET /api/v1/sessions/{id}/events` com filtros e paginação (**PD P-02**).
- Eventos internos novos nos contratos `api` dos módulos donos (seção 7.8).
- Medição do tempo entre o evento aceito e a mensagem SSE, com 50 participantes (NFR-09,
  `PT-PD-15`).
- Testes de integração com PostgreSQL e RabbitMQ em Testcontainers consumindo o stream por HTTP
  real, para CT-059, CT-060, CT-062, CT-093, CT-111 e NFR-09.
- Troca dos exemplos da T05 pelas rotas reais e atualização de `docs/openapi/openapi.json`.

## 4. Fora do escopo

- Tela da dashboard (T26), sala de espera (T17) e som/destaque na interface (T26). Do CT-060 a
  T21 cobre a parte de dados: o alerta chega como `event: alerta`, separado do registro.
- Mensagem `relatorio`: o estado do relatório é da T27 (P-05).
- Auditoria da marcação (T52): a T21 só publica o evento interno `AlertaAnalisado`.
- Atualização do estado da evidência pelo stream quando o print chega (T23).
- Métricas no Prometheus (T35); aqui a medição é feita no teste (Q-12).
- Distribuição entre várias instâncias da API (Q-06).
- Configuração do Nginx (T34, argos-infra); a T21 só confere o comportamento atrás dele no teste
  manual contra o Compose.
- Desmarcar um alerta analisado (não pedido pela issue nem pelos requisitos).

## 5. Rastreabilidade

| Tipo | Identificadores aplicáveis | Fonte/observação |
| --- | --- | --- |
| Requisitos funcionais | RF-41, RF-42, RF-44, RF-49; RF-39 (divergência conta como alerta) | `requisitos.md` |
| Requisitos não funcionais | RNF-02 (autorização), RNF-08 (ordem), RNF-09 (atualização do acompanhamento) | `requisitos.md` |
| Regras de negócio | RN-08 (evento não é conclusão de fraude), RN-11, RN-12 | `requisitos.md` |
| Casos de uso | Acompanhar Eventos e Alertas da Sessão; Marcar Alerta como Analisado; Consultar Histórico de Todas as Sessões (coordenador) | Plano de Testes, tabela de casos de uso |
| Casos de teste | CT-059, CT-060, CT-062, CT-093, CT-111, NFR-09 | Issue #18; Plano de Testes, seções 5.6 e 9 |
| Relacionados | TRN-12 (consulta não altera nem conduz), LOAD-001 (latência com 50 clientes, carga completa fora desta tarefa), MQ-002 (alerta pela fila) | Plano de Testes |
| Decisões | `API-R-01`, `0312-Q9`, `PT-PD-05`, `PT-PD-11`, `PT-PD-15`/`0312-Q11`, `PT-PD-01`, `015-P-06`, `015-Q-11`, `INF-I3`; em aberto `API-Q-06` | `decisoes.md` |

## 6. Regras de negócio

| Regra | Fonte |
| --- | --- |
| O stream de uma sessão é aberto pelo professor dono ou por qualquer coordenador; professor que não é dono recebe `403`. | Issue #18; RN-11; SPEC-007 (rota 25) |
| O coordenador recebe as mesmas mensagens que o dono, em modo consulta; não conduz a sessão nem marca alerta de sessão de outro professor. | RF-49; RN-12; `PT-PD-11`; CT-093, CT-111 |
| Só o professor dono marca alerta como analisado; o coordenador marca só nas próprias sessões. | Issue #18; RF-44; SPEC-007 (rota 24, `SESSION_CONDUCT`) |
| Só eventos que contam como alerta podem ser marcados: `classificacao = alerta` ou divergência de classificação, do cliente ou do servidor. | Issue #18; `015-P-06`; CT-062 (inclui alertas do sistema central) |
| A marcação registra quem (`analisado_por_id`) e quando (`analisado_em`) e envia o alerta atualizado pelo stream. | Issue #18; DER rev. 3 |
| A saída voluntária chega como `participante` com `kind: left` quando a T14 confirma a saída. | `PT-PD-05`, `0312-Q9` |
| Evento e alerta são insumo para análise humana, não conclusão de fraude. | RN-08 |
| O token só vai no header, nunca na URL. | `API-R-01` |
| Keep-alive por comentário a cada 15 s. | Issue #18 |
| Meta de latência: até 2 s (p95) do evento aceito até a mensagem SSE, com 50 participantes. | Issue #18; `PT-PD-15` |

## 7. Requisitos técnicos

### 7.1 Módulos e dependências (PD P-01)

**PD P-01, opção (a) recomendada:** o módulo `realtime` recebe as três rotas da T21 e a
`SessionOwnerLookup` do recurso evento, compondo os dados pelos contratos `api` dos donos, como
o `reports` faz na T51:

| Módulo | O que muda |
| --- | --- |
| `realtime` | `http`: stream, consulta de eventos e marcação; `usecases`: inscrições do stream, montagem das mensagens e do `Event`, marcação; `listeners`: ouvintes dos eventos internos; `config`: keep-alive e executor. Implementa `SessionOwnerLookup` para `EVENT`. Arestas Maven novas, todas já permitidas pela matriz: `auth`, `sessions`, `participation`, `monitoring`, `evidence`. |
| `monitoring` | Consulta e marcação de eventos em `monitoring :: api` (`SessionEvents`, Q-09) e eventos internos `RegistroGravado` e `AlertaAnalisado` (Q-08). Continua sem depender de `auth`. |
| `sessions` | Eventos internos `HorarioLimiteAlterado` e `CodigoRegenerado` (Q-08). |
| `participation` | Nada novo: `EventSourceDirectory` (conexão → sessão) e `ReportParticipationReader` (conexões da sessão) já existem em `participation :: api`. |
| `evidence` | Nada novo: `ReportEvidenceReader` já dá o estado das evidências por evento. |
| `application` | Saem os exemplos `contract/stream` e `contract/event`. A cadeia da API não mudou (ver 7.2 e a seção 12). |

Opções descartadas na recomendação: (b) `monitoring → auth :: api`, que muda a matriz (ADR) e
ainda não daria o estado da evidência, porque `monitoring` não pode depender de `evidence`; (c)
adaptador e rotas em `application`, que é composição e não deveria guardar regra de negócio.

Dependências de bibliotecas em `realtime` (sem starters, como nos outros módulos):
`spring-webmvc` (`SseEmitter`), `spring-web`, `spring-tx`, `jakarta.validation-api`,
`jackson-annotations`, `jackson-databind`, `swagger-annotations-jakarta` e `slf4j-api`.

### 7.2 Rota do stream — `GET /api/v1/sessions/{id}/stream`

- Autorização pela matriz da SPEC-007 (`SESSION_READ`, recurso sessão), sem mudança: dono ou
  coordenador; sem token `401`; professor que não é dono `403`.
- Sessão inexistente: `404` em ProblemDetail (`application/problem+json`), mesmo com
  `Accept: text/event-stream`, antes de abrir o stream.
- **Proposta Q-03:** o stream abre em qualquer estado da sessão: criada (sala de espera recebe os
  pedidos antes do início), em andamento e finalizada (para mensagens posteriores, como os
  relatórios da T27). Depois de `sessao` com `kind: ended` o stream continua aberto.
- **Proposta Q-03:** ao abrir, a API envia o comentário `: connected`, para que os headers saiam
  na hora e o cliente saiba que a inscrição está ativa; depois, `: keep-alive` a cada 15 s
  (issue). Headers `Cache-Control: no-cache` e `X-Accel-Buffering: no` (desliga o buffer de
  qualquer Nginx no caminho, além do `INF-I3`).
- **Proposta Q-03:** cada mensagem tem `event:`, `id:` (UUID aleatório da mensagem, como no
  exemplo da SPEC-006) e `data:` em JSON. Não há reenvio: `Last-Event-ID` é ignorado; ao abrir ou
  reabrir o stream, a dashboard carrega o estado pelas rotas de consulta (`GET .../participations`
  e `GET .../events`) e passa a aplicar as mensagens.
- **PD P-03:** quando o stream termina. Opção (a) recomendada: a API encerra o stream no `exp` do
  access token usado para abri-lo, e a dashboard reabre com o token renovado; o acesso fica
  limitado à validade do token (no `argos-dev`, 5 min, padrão do Keycloak). Opção (b): o stream
  fica aberto até o cliente fechar ou o envio falhar, mesmo depois do `exp`. Nos dois casos não há
  tempo limite do servidor além disso; o envio que falha encerra a inscrição.
- O despacho assíncrono (`DispatcherType.ASYNC`) do `SseEmitter` passa pela cadeia de segurança
  sem mudança na configuração: a autorização é feita na abertura e o fim do stream (inclusive no
  `exp`) funciona com a cadeia atual, como mostram os testes de integração e o manual. A liberação
  explícita prevista na versão 1.0.0 não foi necessária; nenhuma rota muda.

### 7.3 Mensagens

**Proposta Q-01** — origem de cada mensagem (os campos de `data` são os da SPEC-006, seção 7.10):

| Evento interno | `event:` | `data` |
| --- | --- | --- |
| `IngressoSolicitado` | `participante` | `kind: requested`, `status: pending`, conexão do pedido |
| `ParticipanteAprovado` | `participante` | `kind: approved`, `status: approved` |
| `ParticipanteReconectado` | `participante` | `kind: connected`, `status: approved` |
| `ParticipanteDesconectado` | `participante` | `kind: disconnected`, `status: approved` (a participação continua aprovada; desconectado é estado da conexão, CT-059) |
| `ParticipanteSaiu` | `participante` | `kind: left`, `status: ended` (`0312-Q9`) |
| `ParticipanteRecusado` | `participante` | `kind: rejected`, `status: rejected` (**Proposta Q-02**, fora da lista da issue) |
| `TrocaDeComputadorSolicitada` (T54) | `participante` | `kind: requested`, `status: approved`, conexão que aguarda |
| `TrocaDeComputadorAutorizada` (T54) | `participante` | `kind: connected`, `status: approved`, conexão nova |
| `AlertaGerado` | `alerta` | `Event` completo (7.5) |
| `RegistroGravado` (novo) | `evento` | `Event` completo |
| `AlertaAnalisado` (novo) | `alerta` | `Event` completo, com `reviewed_at` e `reviewed_by` |
| `HorarioLimiteAlterado` (novo) | `sessao` | `kind: deadline_changed` |
| `CodigoRegenerado` (novo) | `sessao` | `kind: code_changed`, sem o código em texto (SPEC-006) |
| `SessaoEncerrada` | `sessao` | `kind: ended`, `status: finished` |
| `SessaoIniciada` (novo) | `sessao` | `kind: started`, `status: in_progress` (**Proposta Q-02**, fora da lista da issue) |

- O primeiro ingresso não gera `connected`: a conexão nasce `online` e o `approved` já indica que
  o participante está em prova. `connected` é a volta depois de `disconnected` e a conexão nova
  da troca de computador.
- `participant` `{ id, registration, name }` vem de `auth :: api` (`UserDirectory`).
- As mensagens dos eventos da T54 dependiam do PR #48. Em 06/12 a branch recebeu o `develop` e a
  `feat/troca-de-computador` (#48) por merge, e o `DashboardEventListener` passou a ouvir
  `TrocaDeComputadorSolicitada` e `TrocaDeComputadorAutorizada` com o mapeamento acima (P-04, opção
  a). Por isso o #48 precisa ser integrado antes deste PR.
- A conexão simultânea (T54, `simultaneous_connection`) é alerta do servidor e chega como `alerta` pelo `AlertaGerado` que o
  `monitoring` já publica para os alertas do servidor.

### 7.4 Entrega das mensagens

**Proposta Q-05:**

- Os ouvintes do `realtime` são síncronos e só agendam o envio para depois do commit da transação
  que publicou o evento (`TransactionSynchronization.afterCommit`; sem transação, envio na hora).
  Não usam o registro de publicações do Spring Modulith: o stream é efêmero, e gravar uma
  publicação por registro dobraria as escritas do consumo da fila. Se a transação desfizer, nada
  é enviado.
- A montagem do `Event` (consulta ao banco) acontece uma vez por evento, depois do commit, e o
  mesmo texto vai para todas as inscrições da sessão.
- Cada inscrição tem uma fila própria, limitada (1.000 mensagens), drenada em ordem por uma
  thread virtual; o envio nunca bloqueia o consumidor da fila nem a requisição que publicou o
  evento. Fila cheia ou envio com erro encerram aquela inscrição; a dashboard reabre e recarrega
  (7.2).
- As inscrições ficam em memória, por sessão (Q-06).

### 7.5 Consulta de eventos — `GET /api/v1/sessions/{id}/events` (PD P-02)

**PD P-02, opção (a) recomendada:** a rota entra na T21. A SPEC-006 e a SPEC-007 a atribuem à
T21, nenhuma outra issue a cobre, o CT-062 exige que o alerta "saia dos pendentes" e a dashboard
precisa dela para carregar o estado ao abrir ou reabrir o stream (Q-03). Opção (b): fica para a
T26/T28, e o CT-062 é verificado só pelo banco e pelo stream.

**Proposta Q-07** (com a opção a):

- Autorização `SESSION_READ` (dono ou coordenador), já na matriz. Sessão inexistente: `404`.
- Filtros (SPEC-006, Proposta da T05): `classification` (`alert` devolve os que contam como
  alerta, inclusive divergência, `015-P-06`; `record`, os demais), `participation_id` (de outra
  sessão devolve página vazia) e `reviewed` (só alertas: `true` analisados, `false` pendentes).
- Paginação `page` (a partir de 0) e `size` (1 a 200, padrão 50), no formato `Page` já
  publicado; valores fora disso `400`.
- Ordem (`015-Q-11`, RNF-08): `recebido_em`, `ocorrido_em`, `numero_sequencia` e `id`,
  crescente. Os eventos de um lote têm o mesmo `recebido_em`, então dentro do lote valem a
  ocorrência e a sequência.
- O `Event` (SPEC-006, seção 7.9) sai de `eventos`; `evidence` vem de `evidence :: api` quando a
  evidência existe e, enquanto a T23 não a cria, do próprio evento (`evidencia_id`,
  `evidencia_sha256`) com `status: pending`; sem print, `evidence` ausente (**Proposta Q-10**).
  `classification` é a gravada (do cliente), e `classification_divergence` mostra a divergência.

### 7.6 Marcar alerta como analisado — `POST /api/v1/events/{id}/reviewed`

- Autorização `SESSION_CONDUCT`, recurso evento (já na matriz): dono da sessão do evento.
  Coordenador em sessão de outro professor e professor que não é dono: `403`, sem mudança no
  evento (CT-093). Sem token: `401`.
- Evento inexistente: `404`.
- Registra `analisado_em` (agora) e `analisado_por_id` (`Usuarios.id` do usuário atual, por
  `UserDirectory.findCurrentUser`).
- Responde `200` com o `Event` atualizado e publica `AlertaAnalisado`, que vira a mensagem
  `alerta` para todas as inscrições da sessão.

**Proposta Q-04:**

- Evento que não conta como alerta (registro sem divergência): `422`, com a mensagem "O evento
  não é um alerta." (SPEC-006, rota 24, Proposta da T05).
- Idempotente: repetir a marcação devolve `200` com a marcação original (quem e quando da
  primeira), sem nova mensagem SSE nem novo `AlertaAnalisado` (SPEC-006, rota 24, Proposta da
  T05). A gravação é condicional (`analisado_em IS NULL`), então duas marcações simultâneas
  gravam uma só.
- Vale em qualquer estado da sessão, inclusive finalizada: a análise costuma continuar depois do
  fim, e a RN-12 restringe o coordenador, não o dono.
- Não há desmarcação.

### 7.7 Dono do evento

`realtime` implementa `SessionOwnerLookup` para `SessionResource.EVENT`: evento → conexão
(`monitoring :: api`) → sessão (`participation :: api`, `EventSourceDirectory`) → professor
(`sessions :: api`, `SessionDirectory`) → `sub` (`auth :: api`, `UserDirectory.findSubject`).
Evento inexistente devolve vazio, e o handler responde `404` (SPEC-007, Q-04).

### 7.8 Eventos internos novos

**Proposta Q-08:**

| Evento | Contrato | Publicado | Campos |
| --- | --- | --- | --- |
| `RegistroGravado` | `monitoring :: api` | Para cada evento gravado que **não** conta como alerta: do cliente (consumo da fila) e do servidor (`participant_reconnected`, `participant_left`, `hmac_key_reissued` e, com a T54, `computer_switch_authorized`). Repetição descartada não publica. Simétrico ao `AlertaGerado`. | `eventId`, `sessionId`, `participationId`, `connectionId`, `origin`, `type`, `occurredAt`, `receivedAt` |
| `AlertaAnalisado` | `monitoring :: api` | Na transação da primeira marcação. Consumidores: T21 (SSE) e T52 (auditoria). | `eventId`, `sessionId`, `participationId`, `connectionId`, `reviewedBy`, `reviewedAt` |
| `HorarioLimiteAlterado` | `sessions :: api` | Na transação da troca do horário-limite. | `sessionId`, `deadline`, `changedAt` |
| `CodigoRegenerado` | `sessions :: api` | Na transação da troca do código; não leva o código nem o hash. | `sessionId`, `generatedAt` |
| `SessaoIniciada` | `sessions :: api` | Na transação do início (só com a Q-02). | `sessionId`, `startedAt`, `deadline` |

**Proposta Q-09** — consulta e marcação em `monitoring :: api` (`SessionEvents`):
`find(eventId)`, `list(connectionIds, filtros, página)` e
`markReviewed(eventId, reviewerId, now)` (resultado: marcado agora, já marcado ou não é alerta).
A sessão e as conexões vêm do `realtime`, como na T51, para o `monitoring` não ler tabelas de
outro módulo.

### 7.9 Contrato e OpenAPI

- As três rotas e os schemas `Event`, `EvidenceRef`, `ParticipantMessage`, `SessionMessage` e
  `ReportMessage` passam para `realtime/http`, com os mesmos nomes e exemplos; os exemplos da T05
  saem de `application/.../contract`.
- `docs/openapi/openapi.json` é regenerado. Mudanças esperadas: descrições reais (sem
  "Proposta" onde a spec for aprovada), `rejected` em `ParticipantChange` e `started` em
  `SessionChange` (só com a Q-02), `422` com ProblemDetail na marcação e a mensagem `participante`
  com `left` já publicada.

### 7.10 Persistência

- Sem migration: `analisado_em` e `analisado_por_id` existem desde a V2.
- A consulta por sessão usa `conexao_id IN (...)`, coberto pelo índice único
  `(conexao_id, numero_sequencia)`. Sem índice novo nesta tarefa.

### 7.11 Segurança e privacidade

- O token nunca é aceito na URL (`API-R-01`); só o header.
- O stream só leva dados da sessão autorizada; a inscrição é por sessão.
- Nada de token, nome ou matrícula vai para o log; o log registra só ids de sessão e de
  inscrição.
- `code_changed` não leva o código (SPEC-006, `API-Q-12`).

### 7.12 Medição da latência (NFR-09, `PT-PD-15`)

**Proposta Q-12:** um teste de integração com 50 participações sintéticas aprovadas numa sessão
em andamento, cada uma enviando um lote com um alerta, quase ao mesmo tempo, mede o tempo entre a
resposta `202` do lote e a chegada da mensagem `alerta` correspondente num stream aberto pelo
dono; o teste exige p95 ≤ 2 s e registra p50, p95 e máximo na seção 12. O teste manual contra o
Compose repete a medição atrás do Nginx da T34. Não há métrica no Prometheus nesta tarefa (T35).

## 8. Critérios de aceitação

- **CA-01 — Stream do dono:** dado um professor dono e uma sessão, quando ele abre o stream com o
  Bearer, então recebe `200`, `text/event-stream`, o comentário inicial e `: keep-alive` no
  intervalo configurado.
- **CA-02 — Acesso ao stream:** sem token `401`; professor que não é dono `403`; sessão
  inexistente `404`; coordenador de outra sessão `200` (CT-111).
- **CA-03 — Participantes (CT-059):** dado o stream aberto, quando um participante pede ingresso,
  é aprovado, fica 15 s sem heartbeat, volta e sai, então chegam `requested`, `approved`,
  `disconnected`, `connected` e `left`, com os `status` da Q-01, e `GET .../participations`
  mostra os estados pendente, aprovado com conexão `online`, aprovado com conexão `offline` e
  encerrado.
- **CA-04 — Alerta e registro (CT-060):** quando o cliente envia um lote com um alerta, um
  registro e um registro com divergência, então chegam `alerta` (com `classification: alert`),
  `evento` e `alerta` (com `classification_divergence: true`), cada um com o `Event` completo.
- **CA-05 — Alerta do servidor:** quando a API grava um alerta do servidor (por exemplo
  `participant_disconnected`), então chega `alerta` com `origin: server`.
- **CA-06 — Sessão:** quando o dono troca o horário-limite, gera outro código e encerra a sessão,
  então chegam `sessao` com `deadline_changed`, `code_changed` (sem código) e `ended`.
- **CA-07 — Marcar (CT-062):** dado um alerta pendente, quando o dono marca como analisado, então
  recebe `200` com `reviewed_at` e `reviewed_by`, o banco guarda quem e quando, chega `alerta`
  atualizado no stream e o alerta sai de `GET .../events?reviewed=false`; vale também para alerta
  do servidor.
- **CA-08 — Marcar registro:** quando o dono marca um registro, então `422` e nada muda.
- **CA-09 — Repetição:** quando o dono marca de novo, então `200` com a marcação original e
  nenhuma mensagem nova.
- **CA-10 — Coordenador não marca (CT-093):** dado um alerta pendente na sessão do professor A,
  quando o coordenador tenta marcar, então `403`, o alerta continua pendente e nenhuma mensagem é
  enviada.
- **CA-11 — Coordenador acompanha (CT-111):** dado o stream aberto pelo coordenador numa sessão
  em andamento do professor A, então ele recebe as mesmas mensagens que o dono; marcar alerta e
  aprovar participante respondem `403`.
- **CA-12 — Latência (NFR-09):** com 50 participantes, o p95 entre o `202` e a mensagem `alerta`
  é de no máximo 2 s.
- **CA-13 — Transação desfeita:** evento publicado numa transação desfeita não gera mensagem.
- **CA-14 — Isolamento:** mensagens de uma sessão não chegam ao stream de outra.
- **CA-15 — Fim do stream (P-03):** com a opção (a), o stream termina no `exp` do token.

## 9. Estratégia de testes

| Camada/tipo | Cenário | Caso oficial | Prioridade | Estado |
| --- | --- | --- | --- | --- |
| Unitário | Montagem das mensagens a partir dos eventos internos (Q-01); fila por inscrição: ordem, limite e encerramento; agendamento depois do commit e descarte no rollback | — | Essencial | PASS (montagem coberta pela integração) |
| Integração (PostgreSQL, RabbitMQ, HTTP real) | Estados das participações no stream e na consulta | CT-059 | Alta | PASS |
| Integração | Alerta, registro e divergência pelo stream | CT-060 | Alta | PASS |
| Integração | Marcar alerta do cliente e do servidor; `reviewed=false`; mensagem atualizada; `422`; repetição | CT-062 | Média | PASS |
| Negativo/segurança | Coordenador marca alerta de outro professor: `403`, banco e stream inalterados | CT-093 | Alta | PASS |
| Integração | Coordenador acompanha sessão em andamento do professor A | CT-111 | Alta | PASS |
| Desempenho | 50 participantes, p95 do `202` à mensagem `alerta` | NFR-09 | Média | PASS (p95 = 157 ms no `clean verify`; 214 ms na rodada isolada) |
| Negativo/segurança | `401`, `403` do professor B, `404`; token na URL não autentica; isolamento entre sessões; fim no `exp` (P-03) | TRN-12 (parcial) | Alta | PASS |
| Contrato | OpenAPI regenerado; `ContractNamingTest` e `OpenApiDocumentTest` | — | Essencial | PASS |
| Arquitetura | `ApplicationModulesTest` com as arestas novas do `realtime` | — | Essencial | PASS |
| Regressão | `./mvnw clean verify` completo | — | Essencial | PASS (891 testes) |
| Manual (Compose) | Stream atrás do Nginx da T34 sem buffer; alerta em menos de 2 s; Keycloak real | Critério de pronto da issue | Alta | PASS (43/43; ver seção 12) |

## 10. Plano de implementação

- [x] Eventos internos novos em `monitoring :: api` e `sessions :: api`, publicados pelos casos de
      uso donos, com testes (Q-08).
- [x] `SessionEvents` em `monitoring :: api`: consulta, filtros, ordem e marcação condicional
      (Q-07, Q-09).
- [x] `realtime`: POM, inscrições, fila por inscrição, keep-alive e fim do stream (Q-03, Q-05,
      P-03).
- [x] `realtime`: ouvintes e montagem das mensagens (Q-01, Q-10).
- [x] `realtime/http`: stream, consulta e marcação; `SessionOwnerLookup` de evento; remoção dos
      exemplos da T05; despacho assíncrono na cadeia de segurança (sem mudança necessária).
- [x] Testes de integração dos casos da issue e da latência; testes unitários.
- [x] OpenAPI regenerado, `dependencies.md`, `modules.md` e índice das specs.
- [x] `./mvnw spotless:apply` e `./mvnw clean verify`; seção 12.

## 11. Dependências e decisões pendentes

### Pendências que precisam de decisão

| Item | Pergunta | Opções | Recomendação | Estado |
| --- | --- | --- | --- | --- |
| P-01 | Onde ficam as rotas da T21 e o dono do evento (7.1) | (a) `realtime`, compondo pelos `api` dos donos, sem mudar a matriz; (b) `monitoring → auth :: api` com ADR; (c) adaptador e rotas em `application` | (a): segue a matriz e o padrão da T51; só o `realtime` pode juntar evento e estado da evidência | DECIDIDA (a) em 06/12 |
| P-02 | `GET /sessions/{id}/events` entra na T21? (7.5) | (a) sim; (b) não, fica para T26/T28 | (a): atribuída à T21 na SPEC-006/007; CT-062 e a recarga depois de reabrir o stream precisam dela | DECIDIDA (a) em 06/12 |
| P-03 | Quando o stream termina (7.2) | (a) no `exp` do token, e a dashboard reabre; (b) só quando o cliente fecha ou o envio falha | (a): limita o acesso à validade do token; custo: a T26 reabre a cada renovação (5 min no `argos-dev`) | DECIDIDA (a) em 06/12 |
| P-04 | Mensagens da T54 (troca de computador) (7.3) | (a) mapeamento da Q-01, incluído aqui se o PR #48 integrar antes do fim desta tarefa, senão na primeira tarefa depois dele; (b) empilhar esta branch na `feat/troca-de-computador` | (a): a instrução foi partir do `develop`; o #48 não bloqueia o resto | DECIDIDA (a) em 06/12 |
| P-05 | Mensagem `relatorio` (issue, escopo) | (a) fica para a T27, que cria o estado do relatório e escolhe a dependência (`realtime → reports :: api`, fora da matriz hoje); (b) a T21 amplia agora a matriz com ADR e ouve um evento que ainda não existe | (a): não há estado de relatório para anunciar; o formato já está no contrato | DECIDIDA (a) em 06/12 |

### Propostas

| ID | Proposta | Afeta | Estado |
| --- | --- | --- | --- |
| Q-01 | Origem e `status` de cada mensagem; `connected` só na volta e na troca (7.3) | Dashboard (T26) | APROVADA em 06/12 |
| Q-02 | `participante` com `kind: rejected` e `sessao` com `kind: started`, fora da lista da issue (7.3) | Dashboard (T17, T26); OpenAPI | APROVADA em 06/12 |
| Q-03 | Stream em qualquer estado; `: connected` inicial; headers; `id` aleatório; sem reenvio, recarga pela consulta (7.2) | Dashboard (T26) | APROVADA em 06/12 |
| Q-04 | Marcação: `422` para registro, idempotente com a marcação original, qualquer estado da sessão, sem desmarcar (7.6) | Dashboard (T26) | APROVADA em 06/12 |
| Q-05 | Envio depois do commit, sem registro de publicações; fila de 1.000 por inscrição em thread virtual; erro ou fila cheia encerram (7.4) | — | APROVADA em 06/12 |
| Q-06 | Inscrições em memória: vale para uma instância da API (`INF-I1`); várias instâncias precisariam de distribuição pelo broker | Infra (T34) | APROVADA em 06/12 |
| Q-07 | Filtros, paginação e ordem de `GET .../events` (7.5) | Dashboard (T26, T28) | APROVADA em 06/12 |
| Q-08 | Eventos internos `RegistroGravado`, `AlertaAnalisado`, `HorarioLimiteAlterado`, `CodigoRegenerado` (e `SessaoIniciada` com a Q-02) (7.8) | T52 (auditoria) | APROVADA em 06/12 |
| Q-09 | Porta `SessionEvents` em `monitoring :: api` (7.8) | — | APROVADA em 06/12 |
| Q-10 | `evidence` do `Event`: da `evidence :: api` ou, sem linha, do evento com `pending` (7.5) | T23, T26 | APROVADA em 06/12 |
| Q-11 | Mensagem do `422`: "O evento não é um alerta." (7.6) | Dashboard | APROVADA em 06/12 |
| Q-12 | Medição da latência no teste de integração e no manual; sem métrica nesta tarefa (7.12) | T35, T42 | APROVADA em 06/12 |
| Q-13 | `X-Accel-Buffering: no` na resposta do stream, além do `INF-I3` (7.2) | Infra (T34) | APROVADA em 06/12 |
| Q-14 | Rotas e schemas passam para `realtime/http`; os exemplos da T05 saem (7.9) | — | APROVADA em 06/12 |

### Dependências e observações

| Item | Tipo | Efeito | Estado |
| --- | --- | --- | --- |
| #17 (T20) | Dependência | `AlertaGerado`, consumo da fila e regra de alerta (`015-P-06`) | Integrada |
| #28 (T54), PR #48 | Dependência | Eventos da troca de computador (P-04), incluídos nesta branch pelo merge de 06/12 | Integrar o #48 antes deste PR |
| T27 | Consumidor | Mensagem `relatorio` (P-05) | Registrado |
| T23 | Consumidor | Estado da evidência no `Event` e atualização pelo stream | Registrado |
| T26, T17 | Consumidores | Tela, som, destaque, reabertura do stream (P-03) | Registrado |
| T52 | Consumidor | `AlertaAnalisado` na auditoria | Registrado |
| `API-Q-06` | Decisão em aberto no `decisoes.md` | Nomes dos eventos SSE em português, em uso | Em aberto (proposta seguida) |
| argos-infra | Registro | Levar ao `decisoes.md` as PD e Propostas aprovadas | Depois da aprovação |

## 12. Registro de implementação e validação

| Campo | Registro |
| --- | --- |
| Arquivos modificados | **sessions:** `api/SessaoIniciada`, `api/HorarioLimiteAlterado` e `api/CodigoRegenerado` (novos); `StartSessionUseCase`, `ChangeDeadlineUseCase` e `RegenerateCodeUseCase` publicam na transação. **monitoring:** `api/RegistroGravado`, `api/AlertaAnalisado` e `api/SessionEvents` (novos); `ports/EventQueryStore`, `persistence/JdbcEventQueryStore` e `usecases/SessionEventsService` (novos); `MonitoringAlerts`, `ProcessEventBatchUseCase` e `listeners/ParticipationServerEvents` publicam `RegistroGravado`. **auth:** `AuthenticatedUser` ganhou `expiresAt` (construtores antigos mantidos); `SecurityContextCurrentUser` passa o `exp`. **realtime:** `pom.xml`, `package-info.java`, `domain/exceptions`, `usecases` (`EventView`, `EventViews`, `DashboardUpdate`, `DashboardUpdates`, `SessionLanes`, `ListSessionEventsUseCase`, `ReviewAlertUseCase`, `OpenStreamUseCase`, `EventOwners`), `ports/DashboardPublisher`, `listeners/DashboardEventListener`, `http` (`controllers/StreamController`, `EventController`, `RealtimeProblems`, `ContractDocs`; `dto/EventDtos`, `StreamDtos`, `SharedSchemas`, `Examples`; `mappers/RealtimeHttpMapper`; `stream/SessionStreamHub`, `Subscription`) e `config/RealtimeScheduler`. **application:** removidos `contract/stream` e `contract/event`. **Testes:** `realtime/RealtimeApiIntegrationTest`, `realtime/usecases/SessionLanesTest`, `realtime/http/stream/SubscriptionTest`, `realtime/listeners/DashboardEventListenerTest`, `support/SseStream` e `support/ExampleEvents` (novos); `ApiHttpTest` (não espera o fim de um stream aberto), `MonitoringApi` (pedido com outro usuário do Windows e novo pedido do mesmo participante), `WithoutDatabase`, `ExampleParticipations`, `ExampleSessionOwners`, `ApiAuthorizationMatrixTest`, `SecurityTestJwtTest` e `SessionOwnershipFailClosedTest` (dono do evento agora real). **Documentação:** `docs/openapi/openapi.json` (regenerado), `docs/architecture/dependencies.md`, `docs/architecture/modules.md`, esta spec e o índice. Sem migration. |
| Comandos executados | `./mvnw spotless:apply`; `./mvnw -pl application -am test -Dtest=OpenApiDocumentTest -Dsurefire.failIfNoSpecifiedTests=false -Dargos.openapi.update=true` (regeneração do contrato); execuções parciais com `-Dtest=...`; `./mvnw clean verify` (com `-o`, dependências em cache). Teste manual: `docker compose up -d` no argos-infra (`de20753`); API desta branch com `java -jar application/target/application-0.0.1-SNAPSHOT.jar --spring.profiles.active=local --server.address=172.17.0.1`; Nginx `1.28-alpine` com `nginx/templates/default.conf.template` do `develop` sem alteração (SHA-256 `a9208307…7e28`); roteiro Python com login PKCE real no Keycloak. |
| Testes executados | `clean verify` completo, com os testes novos: `RealtimeApiIntegrationTest` (10: CT-059, CT-060, CT-062, CT-093, CT-111 em dois cenários, CA-06/CA-14, P-03/CA-15, Q-07 e NFR-09), `SessionLanesTest` (3), `SubscriptionTest` (3) e `DashboardEventListenerTest` (4: só depois do commit, nada no rollback, sem inscritos não monta, fora de transação envia). Teste manual M-01 a M-39 e 4 pré-condições, todo tráfego da API por `https://localhost:8443` (Nginx). |
| Resultados observados | `clean verify`: **BUILD SUCCESS, 891 testes, 0 falhas, 0 erros, 0 ignorados** (4 min 03 s); Checkstyle e Spotless sem apontamentos. NFR-09 com 50 participantes: p50 = 129 ms, p95 = 157 ms, máximo = 158 ms no `clean verify` (rodada isolada: p50 = 203 ms, p95 = 214 ms, máximo = 217 ms). OpenAPI: só mudaram as descrições das três rotas, a do `422`, o exemplo `: connected` e os valores `rejected` e `started`. **Manual: 43/43 PASS** em 06/12: 401, 403, 404 e token na URL (401) pelo Nginx; `: connected` chega em 0 ms depois dos headers (sem buffer do proxy); mensagens de participante (`requested`, `rejected`, `approved`, `disconnected`, `connected`, `left`), de sessão (`started`, `deadline_changed`, `code_changed` sem o código, `ended`), `evento`, `alerta` (cliente, servidor e divergência) iguais no stream do dono e do coordenador; 20 alertas pelo Nginx com p50 = 13 ms, p95 = 19 ms e máximo = 29 ms do `202` à mensagem; marcação com quem e quando no banco, mensagem atualizada, repetição sem nova mensagem, `422` para registro e `403` para coordenador e professor B; `: keep-alive` a cada 15,0 s; isolamento entre sessões; o stream terminou 0,9 s depois do `exp` do token real (300 s). |
| Evidências disponíveis | Saída do `clean verify` e do roteiro manual guardadas fora do repositório (scratchpad da sessão); relatórios do Surefire em `application/target/surefire-reports`. O roteiro não imprime tokens nem senhas; o log da API do teste manual não tem tokens e só os três avisos de inicialização já existentes (open-in-view, chave e segredo efêmeros). |
| Defeitos encontrados | Corrigidos durante a implementação: (1) `SessionStreamHub` sem `@Autowired` no construtor com `@Value`, e o contexto não subia; (2) o cliente HTTP dos testes esperava o fim do corpo e travava no stream aberto da matriz de autorização; agora lê só status e headers quando a resposta é `text/event-stream`; (3) o `AlertaAnalisado` lia `reviewedAt` do evento relido, que vinha vazio no teste com mocks; passou a usar o instante gravado pelo próprio serviço; (4) espera errada no início do teste do NFR-09 (o próprio teste). Nenhum defeito encontrado no teste manual. |
| Limitações | **Nginx:** o template da T34 é o do `develop`, sem alteração, mas rodou num contêiner avulso com certificado autoassinado para `localhost` e com o upstream `api` como repassador TCP (outro Nginx em modo `stream`) para a API no host, porque o código desta branch não tem commit nem imagem para o `compose.prod.yaml`, que constrói pela tag do Git. O Keycloak foi o do `compose.override.yaml` (`argos-dev`), acessado direto em `localhost:8081`, porque o `iss` precisa ser o do profile `local`. **NFR-09 manual:** só há três participantes fictícios no `argos-dev`, então a latência pelo Nginx foi medida com um participante e 20 alertas; os 50 participantes estão só no teste de integração. **Uma instância da API** (Q-06). **CA-13** (rollback) está coberto pelo teste de unidade do ouvinte, não pela integração. **Fora desta tarefa:** `relatorio` (P-05, T27). O banco de desenvolvimento `argos` recebeu no teste manual a V5, que já está no `develop`. O log de acesso do Nginx grava a query string, então o token do M-04 (conta fictícia, 5 min) ficou no log do contêiner de teste, já removido: é o motivo da regra API-R-01. **Pendentes:** CI e revisão do PR #49 e do PR #46 do argos-infra (registro das PD e Propostas no `decisoes.md`). |

## 13. Definition of Done

- [ ] Escopo implementado sem alterações fora da issue.
- [ ] Todos os CA verificáveis atendidos.
- [ ] Testes aplicáveis executados e registrados com evidência.
- [ ] Rastreabilidade, documentação e decisões pendentes atualizadas.
- [ ] Compatibilidade, segurança e privacidade revisadas.
- [ ] Revisão e aprovação da equipe registradas.
