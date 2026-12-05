# SPEC-013 — T14 · Participação: pedido, aprovar, recusar e ingresso tardio

## Metadados

| Campo | Valor |
| --- | --- |
| Identificador da spec | 013 |
| Issue | #13 — T14 · Participação: pedido, aprovar, recusar e ingresso tardio |
| Link da issue | https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/13 |
| Status | EM TESTES (implementado; testes automatizados e teste manual aprovados; PR, CI e revisão pendentes) |
| Versão da especificação | 1.1.0 (refinamentos da implementação nas seções 7.1 e 7.3) |
| Responsável | @Nathan1227n |
| Sprint | Sprint 6 · 03/12 |
| Estimativa | 5 SP · Alta · Backend |
| Dependências | #11 (T13, PR #38 aberto: `SessionAccessCodes`, `SessionOwnerLookup` de sessão, `UserDirectory.findCurrentUser`, `ExampleSessions`); #7 (T07, papéis e porta `SessionOwnerLookup`); #9 (T06, tabelas `participacoes`, `conexoes`, `computadores` e `eventos`) |
| Branch | `feat/participacao-ingresso`, empilhada em `origin/feat/sessoes-ciclo-de-vida` (`a1893b6`). Quando o PR #38 for integrado: `git rebase --onto origin/develop a1893b6` (ou a ponta mais recente da T13) |
| Fontes documentais | [`argos-infra/docs/project`](https://github.com/Argos-Exam-Monitor-System/argos-infra/tree/develop/docs/project) no commit `2aa412b`: registro de decisões, glossário, contratos (`README`, `identidade`, `eventos-e-integridade`), Documento de Requisitos (01/12), Plano de Testes 5.6 e DBML do DER rev. 3. Locais: SPEC-006, SPEC-007, SPEC-009, SPEC-010 e SPEC-011 |

Tudo o que não está na issue, no registro de decisões ou nos documentos oficiais está marcado
como **Proposta** e listado na seção 11, junto com as pendências (**P-xx**).

**Aprovação.** Em 04/12/2026 o responsável aprovou as Propostas Q-01 a Q-16 e a P-02
(ouvinte síncrono) e decidiu a P-01: o encerramento das participações e conexões no fim da sessão
entra nesta tarefa (seção 7.9). As Propostas continuam marcadas no texto porque não entraram no
registro de decisões do argos-infra; valem para esta implementação.

## 1. Contexto

O participante autenticado pelo SUAP pede ingresso numa sessão com o código entregue pelo
professor, enviando o aceite do aviso, o computador, o usuário do Windows e a situação inicial do
ambiente (RF-02, RF-04 a RF-06, RF-17 a RF-19). O professor confere presencialmente e aprova ou
recusa cada pedido, inclusive depois do início (RF-20, RF-21, RN-04, RN-22). O participante pode
sair antes do fim (`PT-PD-05`).

Estado atual: a T05 publicou `POST /enrollments`, `GET /sessions/{id}/participations`,
`POST /participations/{id}/approve`, `/reject` e `/leave` com exemplos fixos em
`br.edu.argos.contract.enrollment` e `br.edu.argos.contract.participation`. A T07 colocou as
rotas na matriz de papéis, e as rotas de participação respondem 403 a todos porque não há
`SessionOwnerLookup` para `SessionResource.PARTICIPATION`. A T06 criou as tabelas e as entidades
JPA de `participation` e de `events`, sem repositórios. A T13 (PR #38) entregou
`SessionAccessCodes.findOpenSessionByCode`, a porta de dono da sessão e `SessaoEncerrada`.

## 2. Objetivo

Entregar na API o pedido de ingresso, a listagem dos pedidos e participantes com a situação
inicial, a aprovação, a recusa (com novo pedido depois da recusa), o ingresso tardio e a saída
voluntária, registrando os eventos do servidor `windows_user_mismatch` e `participant_left` e
publicando os eventos internos que a auditoria (T52), o heartbeat (T15) e o SSE (T21) vão
consumir.

## 3. Escopo

- Rotas no módulo `participation`, no lugar do exemplo da T05 (SPEC-006, seção 7.2):
  `POST /enrollments`, `GET /sessions/{id}/participations`, `POST /participations/{id}/approve`,
  `POST /participations/{id}/reject` e `POST /participations/{id}/leave`.
- `POST /enrollments`: participante do token, código, aceite com data e hora, hash do computador,
  usuário do Windows e situação inicial; cria a participação pendente e a conexão (issue #13).
- Código inexistente ou de sessão finalizada: 422 com a mesma mensagem nos dois casos
  (`API-Q-05`).
- Usuário do Windows diferente da matrícula do SUAP: `conta_so_divergente` na conexão e evento do
  servidor `windows_user_mismatch`, classificado como alerta (RF-05, RN-05A, `PT-PD-01`).
- Aprovação e recusa só pelo professor dono (RF-21, RN-11, RN-12); ingresso depois do início
  marcado como tardio e aprovado pelo professor (RN-22).
- Novo pedido depois da recusa: a mesma participação volta a pendente (`PT-PD-09`).
- Saída voluntária: encerra a participação e a conexão sem alerta de desconexão e registra o
  evento do servidor `participant_left` (`PT-PD-05`, `0312-Q9`).
- Fim da sessão (`SessaoEncerrada`, pelo professor ou no horário-limite): participações e
  conexões abertas encerradas (P-01, seção 7.9).
- Eventos internos em `participation :: api`: pedido, aprovação (`ParticipanteAprovado`, nome da
  issue), recusa e saída, publicados na transação da operação.
- `SessionOwnerLookup` para `SessionResource.PARTICIPATION` (SPEC-007, seção 7.6).
- Testes de integração com PostgreSQL via Testcontainers para os casos da issue.

## 4. Fora do escopo

- Troca de computador de participação aprovada, reconexão sem código, conexão simultânea e a rota
  `.../connections/{connectionId}/authorize` (T54, `API-Q-04`).
- Heartbeat, início e fim do monitoramento no cliente, token da prova e chave HMAC entregues na
  aprovação (T15). "Monitoramento inicia" (CT-027, CT-029) e "recusa informada no cliente"
  (CT-028) chegam ao cliente pelo heartbeat da T15; aqui fica a parte da API.
- Mensagem SSE `participante` (`requested`, `approved`, `left`) para a dashboard (T21). Esta
  tarefa publica os eventos internos que a T21 vai transformar em mensagens SSE (SPEC-006,
  seção 7.10; `0312-Q9`).
- Gravação na tabela `auditoria` (T52). Esta tarefa publica os eventos que a T52 vai ouvir; por
  isso a parte "a recusa anterior fica na auditoria" do CT-108 é verificada pelo evento
  publicado, e a gravação na trilha, na T52.
- Recepção de eventos do cliente e cadeia HMAC (T20).
- Tela da sala de espera (T17) e cliente (T24).

## 5. Rastreabilidade

| Tipo | Identificadores | Fonte/observação |
| --- | --- | --- |
| Requisitos funcionais | RF-02, RF-04, RF-05, RF-06, RF-17 (registro do aceite), RF-18, RF-19, RF-20, RF-21, RF-24 (parte: fim da participação), RF-41 (parte: estados) | Documento de Requisitos (01/12) |
| Regras de negócio | RN-02, RN-03, RN-04, RN-05, RN-05A, RN-11, RN-12, RN-21, RN-22 | Documento de Requisitos (01/12) |
| Decisões | `API-Q-05`, `PT-PD-09`, `PT-PD-05`, `0312-Q9`, `PT-PD-01`, `API-Q-04` (limite com a T54), `API-Q-10` (catálogo de `type`) | Registro de decisões |
| Casos de uso | Ingressar em uma Sessão; Conferir e Aprovar Participantes; Sair de uma Sessão | Plano de Testes 5.6 |
| Casos de teste | CT-004, CT-005, CT-006, CT-007, CT-024, CT-025, CT-026, CT-027, CT-028, CT-029, CT-092 (parte), CT-108, CT-079 (lado da API), DER-002, DER-004, TRN-02, TRN-03, TRN-04 | Issue #13; Plano de Testes 5.6 |
| Casos relacionados | CT-014 e CT-015 pelo `POST /enrollments` (completando a T13) | SPEC-011, seção 9 |

## 6. Regras de negócio

| Regra | Origem |
| --- | --- |
| O pedido de ingresso exige token válido de participante; sem token, 401; com outro papel, 403. | RF-02; RN-02; RN-05; SPEC-007 |
| O participante é o usuário do token, nunca um campo do corpo. | RF-04; SPEC-006 |
| O código identifica a sessão e não substitui a identidade. | RN-02; TRN-02 |
| Código inexistente, substituído ou de sessão finalizada: ingresso negado com 422 e a mesma mensagem. | RF-18; `API-Q-05`; CT-025 |
| O pedido cria a participação `pendente` e a conexão do computador; o computador é identificado pelo hash, separado da identidade. | RF-06; RN-03; CT-007; TRN-03 |
| `identificador_hash` é único entre computadores. | DER-002 |
| Uma participação por participante e sessão; o recusado que pede de novo volta a `pendente` na mesma linha, e a recusa anterior fica na auditoria. | DER-004; `PT-PD-09`; CT-108 |
| Divergência entre o usuário do Windows e a identidade do SUAP é alerta, registrado como evento do servidor, sem sequência nem HMAC. | RF-05; RN-05A; `PT-PD-01`; catálogo `windows_user_mismatch` |
| O professor vê participante, computador e situação inicial antes de aprovar. | RF-20; CT-026 |
| Só o professor dono aprova ou recusa; o coordenador não conduz sessão de outro professor. | RF-21; RN-04; RN-11; RN-12; CT-092 |
| O ingresso depois do início depende de autorização do professor. | RN-22; CT-029 |
| A saída voluntária encerra a participação e a conexão sem alerta de desconexão, registra `participant_left` e avisa a dashboard; para voltar, o aluno pede ingresso de novo. | `PT-PD-05`; `0312-Q9`; CT-079 |
| Estados da participação: `pendente`, `confirmado`, `rejeitado`, `encerrado` no banco; `pending`, `approved`, `rejected`, `ended` na API. | DER rev. 3; glossário; SPEC-006 |

## 7. Requisitos técnicos

### 7.1 Módulos e dependências

- `participation` passa a ter `api`, `domain`, `ports`, `usecases`, `persistence`, `http` e
  `config` quando usados, como `sessions` na T13. As entidades `Participacao`, `Conexao` e
  `Computador` já existem (T06) e não mudam de mapeamento; ganham construtores e métodos de
  alteração.
- A aresta `participation → auth :: api, sessions :: api` já está na matriz; esta tarefa só a
  torna real no POM de `participation` (`auth`, `sessions`, `spring-data-jpa`, `spring-web`,
  `jakarta.validation-api`, `jackson-annotations`, `swagger-annotations-jakarta`, `slf4j-api`,
  sem starters, como a T13).
- **Proposta (Q-01):** novo contrato em `sessions :: api`, para não alterar o
  `SessionAccessCodes` que está em revisão:
  - `SessionDirectory.findSession(UUID sessionId)` → `Optional<SessionView>`;
  - `SessionView(UUID id, UUID teacherId, SessionState state)`, com
    `SessionState { CREATED, IN_PROGRESS, FINISHED }`.
  Usado para o ingresso tardio, para recusar operações em sessão finalizada e para resolver o
  dono da participação.
- **Proposta (Q-02):** em `auth :: api`, `UserDirectory.findProfilesByIds(Collection<UUID>)` →
  `Map<UUID, UserProfile>`, com `UserProfile(UUID id, String registration, String name)`. O
  `ParticipantRef` do contrato tem `registration`, e o `UserSummary` atual não tem. Um record novo
  evita mudar o construtor de `UserSummary`, usado por `presets` e `sessions`.
- **Proposta (Q-03):** eventos internos em `participation :: api`, publicados pelo
  `ApplicationEventPublisher` na transação da operação (registro de publicações do Spring
  Modulith para os ouvintes transacionais futuros):
  - `IngressoSolicitado(participationId, sessionId, participantId, connectionId, computerId,
    windowsUserMismatch, lateEntry, reopened, requestedAt)`: `reopened` indica que a
    participação voltou a `pendente` depois de recusa ou saída. Consumidores: T21
    (`kind: requested`) e T52.
  - `ParticipanteAprovado(participationId, sessionId, participantId, connectionId, lateEntry,
    approvedBy, approvedAt)`: nome da issue. Consumidores: T15 (token da prova e chave HMAC),
    T21 (`kind: approved`) e T52.
  - `ParticipanteRecusado(participationId, sessionId, participantId, connectionId, rejectedBy,
    rejectedAt)`: T52 e T21.
  - `ParticipanteSaiu(participationId, sessionId, participantId, connectionId, leftAt)`: T21
    (`kind: left`) e T52.
  - `UsuarioWindowsDivergente(participationId, sessionId, connectionId, windowsUser,
    detectedAt)`: refinamento na implementação. Publicado uma vez por conexão que passa a ser
    divergente, só para o ouvinte síncrono de `events` gravar `windows_user_mismatch` com o
    usuário do Windows (Q-16), sem que esse dado vá no `IngressoSolicitado` ouvido pela T21 e
    pela T52.
  Os ids de usuário são `Usuarios.id`. Fora o `UsuarioWindowsDivergente`, nenhum evento leva
  código, matrícula, nome, usuário do Windows ou situação inicial.
- `SessionOwnerLookup` para `SessionResource.PARTICIPATION`, em `participation`: participação →
  `sessao_id` → `SessionDirectory` → `UserDirectory.findSubject(teacherId)`.
- **Proposta (Q-04):** os eventos do servidor `windows_user_mismatch` e `participant_left` são
  gravados em `eventos` pelo módulo `events`, dono da tabela, ouvindo `IngressoSolicitado` e
  `ParticipanteSaiu` de `participation :: api` (aresta `events → participation :: api` já
  permitida na matriz; passa a ser real no POM de `events`, com `spring-data-jpa`). O ouvinte é
  **síncrono, na mesma transação** (`@EventListener`): se a gravação do evento falhar, o pedido ou
  a saída falha inteiro, e o alerta não se perde. A alternativa é `@ApplicationModuleListener`
  (assíncrono, depois do commit, com nova tentativa pelo registro de publicações); ver P-02.
- **Proposta (Q-13):** `participation` declara `tools.jackson.core:jackson-databind` (Jackson 3,
  o do Boot 4) para gravar e ler `situacao_inicial` como JSON a partir do DTO `InitialState`.
- Os controllers e DTOs de exemplo `br.edu.argos.contract.enrollment` e
  `br.edu.argos.contract.participation` saem do `application`, menos o que a T54 usa
  (`authorize` e o exemplo da conexão), que fica até a T54. Os DTOs compartilhados com outros
  exemplos (`ParticipantRef`, `ConnectionStatus`) são copiados para o módulo, sem mudar nome de
  schema no OpenAPI.

### 7.2 Rotas

| Operação | Regra (SPEC-007) | Sucesso | Erros |
| --- | --- | --- | --- |
| `POST /enrollments` | `PARTICIPANT` | 201, `EnrollmentResponse` | 400; 401; 403 (outro papel ou sem matrícula, Q-12); 409 (participação já aprovada); 422 (código) |
| `GET /sessions/{id}/participations` | `SESSION_READ` (sessão) | 200, lista de `Participation` | 403; 404 |
| `POST /participations/{id}/approve` | `SESSION_CONDUCT` (participação) | 200, `Participation` | 403; 404; 409 (não pendente, sessão finalizada ou sem conexão aberta) |
| `POST /participations/{id}/reject` | `SESSION_CONDUCT` (participação) | 200, `Participation` | 403; 404; 409 (não pendente, sessão finalizada ou sem conexão aberta) |
| `POST /participations/{id}/leave` | `PARTICIPANT` + dono da participação | 200, `Participation` em `ended` | 403 (de outro participante); 404; 409 (não aprovada, já encerrada, sessão finalizada ou sem conexão aberta) |

- Escritas registram o usuário com `UserDirectory.registerCurrentUser()`, como na T12 e na T13,
  porque `participante_id` e `verificado_por_id` são FK para `usuarios`.
- **Proposta (Q-14):** a mensagem única do 422 é `"Código de ingresso inválido."`, no formato de
  erro de campo (`errors: [{ field: "code", message }]`), como o 422 de `preset_id` da T13. O
  código digitado nunca vai para o log nem para a resposta.
- **Proposta (Q-15):** as descrições do OpenAPI que ainda dizem "Proposta" para o 409 e o 422 de
  `POST /enrollments` passam a citar `API-Q-05` e esta spec. O `openapi.json` é regenerado e a
  diferença fica registrada na seção 12; nenhum campo, rota ou status muda.

### 7.3 Pedido de ingresso

Fluxo de `POST /enrollments`, numa transação:

1. Usuário do token registrado em `usuarios` (Q-12: sem matrícula válida, 403, como na T13).
2. Sessão pelo código (`SessionAccessCodes`); não encontrada: 422.
3. Computador pelo `computer_id_hash`: criado se não existir. **Proposta (Q-11):** o `nome_host`
   é atualizado para o último informado. Pedidos simultâneos do mesmo computador não falham: a
   gravação é `INSERT … ON CONFLICT (identificador_hash) DO NOTHING` seguida da busca pelo hash
   (refinamento na implementação; o índice `uq_computadores_identificador_hash` continua sendo a
   garantia). O primeiro pedido do par (sessão, participante) usa o mesmo recurso com
   `uq_participacoes_sessao_participante`, seguido da busca com bloqueio.
4. Participação do par (sessão, participante), conforme o estado atual (**Proposta Q-06**):

   | Estado atual | Resultado |
   | --- | --- |
   | Nenhuma | Cria a participação `pendente` e a conexão. |
   | `pendente`, mesmo computador | Repetição do pedido (por exemplo, o cliente reenviou depois de falha de rede): atualiza aceite, usuário do Windows, sistema e situação inicial na mesma conexão aberta e devolve os mesmos ids. |
   | `pendente`, outro computador | O aluno trocou de lugar antes da aprovação: encerra a conexão pendente e cria outra. Não é a troca da T54, que é de participação aprovada. |
   | `rejeitado` ou `encerrado` | Volta a `pendente` na mesma linha (`PT-PD-09`, `PT-PD-05`), limpa `verificado_por_id`, `verificado_em` e `encerrado_em` e cria uma conexão nova. |
   | `confirmado` | 409. A T54 trata a troca de computador e a reconexão (`API-Q-04`). |

   Todos os casos de sucesso respondem 201, como no contrato.
5. `aviso_aceito_em` = `notice_accepted_at` do pedido mais recente.
6. **Proposta (Q-08):** `ingresso_tardio` = a sessão estava `em_andamento` no momento do pedido;
   recalculado a cada novo pedido.
7. **Proposta (Q-07):** a conexão nasce `online`, com `ingressado_em` e `visto_por_ultimo_em`
   iguais ao instante do pedido e `ultimo_numero_sequencia = 0`. A T15 passa para `offline`
   depois de 15 s sem heartbeat.
8. Divergência do usuário do Windows (seção 7.4) gravada em `conta_so_divergente`.
9. Publica `IngressoSolicitado`; com divergência, o módulo `events` grava `windows_user_mismatch`
   na conexão.

### 7.4 Divergência do usuário do Windows

- Comparação com a matrícula do token (claim `matricula`, a mesma gravada em
  `usuarios.matricula`).
- **Proposta (Q-05):** antes de comparar, o usuário do Windows perde espaços nas pontas, o prefixo
  de domínio (`LAB\20231234` → `20231234`) e o sufixo de UPN (`20231234@lab.local` → `20231234`);
  a comparação ignora maiúsculas e minúsculas. Qualquer outra diferença é divergência.
- **Proposta (Q-16):** um evento `windows_user_mismatch` por conexão com divergência: a repetição
  do pedido na mesma conexão já divergente não grava outro. Campos: `origem = servidor`,
  `classificacao = alerta`, sem sequência, HMAC, item ou versão da blacklist;
  `ocorrido_em = recebido_em` = instante do pedido; `dados_evento = {"windows_user": "<valor
  recebido>"}`. A matrícula não entra no evento porque já está na participação.

### 7.5 Aprovar e recusar

- Só em participação `pendente` e sessão não finalizada; senão 409 (**Proposta Q-09** para a
  sessão finalizada). Aprovar com a sessão `criada` é permitido (conferência antes do início).
- Aprovar: `confirmado`, `verificado_por_id` = professor, `verificado_em` = agora; publica
  `ParticipanteAprovado` com `lateEntry`. O início do monitoramento no cliente é da T15.
- Recusar: `rejeitado`, `verificado_por_id`, `verificado_em`; **Proposta (Q-07):** a conexão
  passa a `encerrada` com `encerrado_em`; publica `ParticipanteRecusado`.
- Sem conexão aberta (quando a T15 ou a T54 passarem a encerrar conexões), 409 e nada é gravado:
  os eventos da transição exigem a conexão (revisão do PR #40, R-01).
- Concorrência: a participação é carregada com bloqueio pessimista (`SELECT … FOR UPDATE`), como
  a sessão na T13, para que aprovação, recusa, novo pedido e saída simultâneos não se atropelem.

### 7.6 Saída voluntária

- Só o participante dono da participação (403 para outro participante), com a participação
  `confirmado` e a sessão não finalizada; senão 409.
- Participação `encerrado` com `encerrado_em`; conexões abertas `encerrada` com `encerrado_em`.
- Sem conexão aberta, 409 e nada é gravado: `participant_left` precisa de `conexao_id`
  (`eventos.conexao_id NOT NULL`; revisão do PR #40, R-01).
- **Pendente (P-04):** a participação `pendente` não sai (409). A `PT-PD-05` não cobre o caso;
  aguarda decisão do time (seção 11).
- Nenhum `participant_disconnected` é gerado (é da T15 e não se aplica a conexão encerrada).
- Publica `ParticipanteSaiu`; o módulo `events` grava `participant_left` (**Proposta Q-16:**
  `classificacao = registro`, `dados_evento = {}`).
- O aviso à dashboard pelo SSE `participante` com `kind: left` é da T21, que ouve
  `ParticipanteSaiu`.

### 7.7 Listagem

- **Proposta (Q-10):** participações em ordem de `criado_em` crescente; conexões de cada uma em
  ordem de `ingressado_em`, incluindo as encerradas (histórico); `requested_at` = `ingressado_em`
  da conexão mais recente, que é o pedido mais recente (o DER não tem coluna própria, e
  `criado_em` não muda quando a participação volta a `pendente`).
- `participant` com `id`, `registration` e `name` de `usuarios` (Q-02); `initial_state` lido de
  `situacao_inicial`.
- O coordenador lê a lista da sessão de outro professor (`SESSION_READ`); professor que não é
  dono recebe 403; sessão inexistente, 404.

### 7.8 Testes HTTP sem banco

- A porta de persistência de `participation` entra na anotação `WithoutDatabase` (SPEC-010,
  seção 7.7).
- `SessionOwnershipFailClosedTest` deixa de esperar 403 nas rotas de participação, que agora têm
  porta; continua verificando evento, relatório e evidência.
- A matriz de papéis (`ApiAuthorizationMatrixTest`) passa a usar uma participação de exemplo do
  professor A, como `ExampleSessions` faz para a sessão.
- `ContractValidationTest` inclui o pacote `br.edu.argos.participation.http`.

### 7.9 Fim da sessão (P-01)

- Ouvinte de `SessaoEncerrada` (`sessions :: api`) em `participation`, nos dois encerramentos
  (professor e horário-limite). **Proposta aprovada:** `@ApplicationModuleListener`, que roda
  depois do commit do encerramento, numa transação própria, com a entrega guardada no registro de
  publicações do Spring Modulith (`event_publication`) e repetida se falhar; o encerramento da
  sessão não depende da participação.
- Participações `confirmado` e `pendente` da sessão passam a `encerrado`, com
  `encerrado_em = endedAt` do evento (no automático, o próprio horário-limite). `rejeitado` e
  `encerrado` ficam como estão.
- Conexões abertas (`encerrado_em` vazio) dessas participações passam a `encerrada`, com o mesmo
  `encerrado_em`.
- Não grava `participant_left` (só da saída voluntária) nem publica `ParticipanteSaiu`. Repetir a
  entrega não muda nada (idempotente).

## 8. Critérios de aceitação

- **CA-01 — Sem autenticação (CT-004, TRN-02):** sem token, `POST /enrollments` dá 401; com token
  de professor, 403; nada é gravado.
- **CA-02 — Pedido válido (CT-024, CT-005, CT-007):** com código válido, 201 com
  `participation_id`, `connection_id` e `pending`; no banco, a participação aponta para o usuário
  do token, a conexão para o computador do hash, e `aviso_aceito_em` é o aceite enviado.
- **CA-03 — Código inválido (CT-025):** código inexistente e código de sessão finalizada dão 422
  com corpos iguais; nada é gravado.
- **CA-04 — Divergência (CT-006):** usuário do Windows diferente da matrícula: conexão com
  `windows_user_mismatch: true` e um evento `windows_user_mismatch` do servidor, classificado como
  alerta; igual (inclusive com domínio ou maiúsculas, Q-05): sem evento.
- **CA-05 — Situação inicial (CT-026):** o professor dono vê na lista o participante, o computador
  e os programas e extensões enviados, inclusive extensão de IA e programa da blacklist.
- **CA-06 — Aprovar (CT-027, TRN-04):** pedido pendente aprovado pelo dono: 200, `approved`,
  `verified_by` e `verified_at`; `ParticipanteAprovado` publicado uma vez; aprovar de novo, 409.
- **CA-07 — Recusar (CT-028, TRN-04):** 200, `rejected`; conexão encerrada;
  `ParticipanteRecusado` publicado.
- **CA-08 — Ingresso tardio (CT-029):** pedido com a sessão em andamento: `late_entry: true`;
  aprovado pelo dono, `ParticipanteAprovado` com `lateEntry`.
- **CA-09 — Novo pedido após recusa (CT-108, DER-004):** mesmo `participation_id`, de volta a
  `pending`, com conexão nova; continua havendo uma linha por participante e sessão; o
  `ParticipanteRecusado` anterior continua publicado para a T52.
- **CA-10 — Propriedade (CT-092, parte):** coordenador e professor B recebem 403 ao aprovar ou
  recusar participação da sessão do professor A; a participação continua `pending`.
- **CA-11 — Saída (CT-079, lado da API):** participante aprovado chama `leave`: 200, `ended`;
  conexão encerrada; um `participant_left` do servidor e nenhum `participant_disconnected`;
  `ParticipanteSaiu` publicado; outro participante recebe 403; novo pedido volta a `pending`.
- **CA-12 — Unicidade (DER-002, DER-004, TRN-03):** dois participantes no mesmo computador
  (em sessões diferentes ou um depois do outro) usam o mesmo registro de computador; inserir o
  mesmo `identificador_hash` duas vezes ou a mesma (sessão, participante) duas vezes é recusado
  pelo banco.
- **CA-14 — Fim da sessão (P-01):** encerrada a sessão pelo professor ou pelo horário-limite,
  participações aprovadas e pendentes ficam `ended`, com `encerrado_em` igual ao fim, conexões
  abertas ficam `closed`, a recusada continua `rejected`, e nenhum `participant_left` é gravado.
- **CA-13 — Arquitetura e contrato:** Modulith verde com as arestas reais
  `participation → auth, sessions` e `events → participation`; `openapi.json` igual ao versionado
  salvo a diferença da Q-15; matriz de papéis verde.

## 9. Estratégia de testes

| Camada | Cenário | Caso oficial | Prioridade | Estado |
| --- | --- | --- | --- | --- |
| Integração (HTTP + PostgreSQL) | Sem token e com papel errado | CT-004, TRN-02 | Alta | PASS |
| Integração | Pedido válido; participação ligada ao usuário do token | CT-024, CT-005 | Alta | PASS |
| Integração | Computador identificado pelo hash e reutilizado | CT-007, DER-002, TRN-03 | Alta | PASS |
| Integração | Código inexistente e de sessão finalizada, mesma resposta | CT-025 | Alta | PASS |
| Integração | Divergência do usuário do Windows grava alerta do servidor | CT-006 | Média | PASS |
| Integração | Lista com situação inicial; coordenador lê; professor B 403 | CT-026 | Alta | PASS |
| Integração | Aprovar e recusar; eventos internos publicados | CT-027, CT-028, TRN-04 | Alta | PASS |
| Integração | Ingresso depois do início | CT-029 | Alta | PASS |
| Integração | Coordenador e professor B não aprovam nem recusam | CT-092 (parte) | Alta | PASS |
| Integração | Novo pedido após recusa na mesma participação | CT-108, DER-004 | Média | PASS |
| Integração | Saída voluntária e novo pedido | CT-079 (API) | Alta | PASS |
| Integração (banco) | Duplicidade de `identificador_hash` e de (sessão, participante) | DER-002, DER-004 | — | PASS |
| Integração | Fim da sessão pelo professor e pelo horário-limite encerra participações e conexões | TRN-07 (parte) | — | PASS |
| Integração | CT-014 e CT-015 pelo `POST /enrollments` | CT-014, CT-015 | Alta | PASS |
| Unitário | Máquina de estados da participação; normalização do usuário do Windows | — | — | PASS |
| Regressão | Matriz de papéis, OpenAPI, erros, Modulith, migrações, sessões, presets | — | — | PASS |
| Manual | Swagger no profile `local` com o Keycloak real (`participante-1` a `3`, `professor-a`, `professor-b`, `coordenador`) | — | — | PASS |

Os eventos internos são observados por um ouvinte de teste, como `SessaoEncerrada` na T13.

### Registro para T42

Em 04/12/2026, PostgreSQL 16.6-alpine via Testcontainers, Flyway V1 a V3, servidor HTTP em porta
aleatória e tokens RS256 do emissor OIDC falso, no formato do Keycloak. Dados sintéticos:
participantes com `sub` aleatório e matrículas `91000001` em diante, hashes de computador aleatórios
e situação inicial inventada. Relatório:
`application/target/surefire-reports/TEST-br.edu.argos.participation.ParticipationApiIntegrationTest.xml`.

| Caso | Verificação | Resultado |
| --- | --- | --- |
| CT-004, TRN-02 | Sem token: 401; token de professor: 403; nenhuma participação gravada | PASS |
| CT-005 | `participante_id` é o `usuarios.id` do `sub` do token; matrícula do token registrada | PASS |
| CT-006 | `LAB\outro.aluno` × matrícula: `conta_so_divergente`, um `windows_user_mismatch` do servidor, alerta, sem sequência nem HMAC, `dados_evento = {"windows_user": …}`; repetição do pedido não repete o alerta; `LAB\<matrícula>@LAB.LOCAL` não diverge; a lista mostra `windows_user_mismatch: true` | PASS |
| CT-007 | Conexão `online` ligada ao computador do hash e à participação | PASS |
| CT-014, CT-015 | Código digitado em minúsculas e com espaços aceito no ingresso; depois da troca, o antigo dá 422 e o novo 201 | PASS |
| CT-024 | 201 com `participation_id`, `connection_id` e `pending`; `aviso_aceito_em` igual ao aceite enviado; `IngressoSolicitado` publicado | PASS |
| CT-025 | Código inexistente e de sessão finalizada: 422 com corpos iguais (`errors[0].field = code`, "Código de ingresso inválido."); o código não aparece na resposta; nada gravado | PASS |
| CT-026 | Lista do dono com matrícula, nome, computador e situação inicial (programa `ChatGPT.exe`, extensão de IA, extensão do VS Code, monitor, proxy); coordenador 200; professor B 403; sessão inexistente 404 | PASS |
| CT-027, TRN-04 | `approve` 200, `approved`, `verified_by` do professor A; `ParticipanteAprovado` uma vez, com a conexão do pedido; segundo `approve` 409. "Monitoramento inicia" é da T15 | PASS (parte da API) |
| CT-028, TRN-04 | `reject` 200, `rejected`, conexão `encerrada`; `ParticipanteRecusado`; segundo `reject` 409. "Recusa informada no cliente" é da T15 | PASS (parte da API) |
| CT-029 | Sessão em andamento: `ingresso_tardio`, `late_entry: true` e `ParticipanteAprovado` com `lateEntry` | PASS |
| CT-092 | Coordenador e professor B: 403 em `approve` e `reject`; participação continua pendente; participação inexistente 404 | PASS (parte da T14) |
| CT-108, DER-004 | Recusado pede de novo: mesmo id, `pending`, `verificado_*` vazios, conexão nova; uma linha por (sessão, participante); `ParticipanteRecusado` anterior mantido e `IngressoSolicitado` com `reopened`; a lista mostra a conexão recusada `closed` e a nova `online`. A gravação na trilha é da T52 | PASS (parte da T14) |
| CT-079 | Pendente não sai (409); outro participante 403; saída 200, `ended`, conexão `encerrada` no mesmo instante, um `participant_left` do servidor (registro), nenhum `participant_disconnected`, `ParticipanteSaiu`; nova saída 409; novo pedido volta a `pending` na mesma participação. O SSE é da T21 | PASS (lado da API) |
| TRN-03, DER-002 | Dois participantes no mesmo computador: um registro em `computadores`, duas participações; inserir o mesmo `identificador_hash`: `uq_computadores_identificador_hash` | PASS |
| DER-004 (banco) | Inserir a mesma (sessão, participante): `uq_participacoes_sessao_participante` | PASS |
| P-01 | `end` pelo professor: pendente e aprovada `encerrado` e conexões `encerrada` com o `ended_at` da sessão; recusada continua `rejeitado`; nenhum `participant_left`; `approve` depois, 409. Horário-limite vencido: `encerrado_em` igual ao horário-limite | PASS |
| Q-06 | Pendente em outro computador: conexão anterior `encerrada` e nova criada; aprovado pedindo de novo: 409 | PASS |

## 10. Plano de implementação

- [x] Ler AGENTS.md, a issue #13, as fontes de `argos-infra/docs/project` e as specs 006, 007,
      009, 010 e 011.
- [x] Escrever esta spec em RASCUNHO e atualizar o índice.
- [x] Aprovação das Propostas e de P-01 a P-03 (seção 11), em 04/12/2026.
- [x] `sessions :: api` (`SessionDirectory`) e `auth :: api` (`findProfilesByIds`).
- [x] Domínio da participação (estados, regras do novo pedido, divergência), com testes
      unitários.
- [x] Portas, adaptadores JPA e repositórios com bloqueio pessimista.
- [x] Casos de uso das cinco rotas; eventos internos em `participation :: api`.
- [x] `SessionOwnerLookup` de participação.
- [x] Ouvinte de `SessaoEncerrada` em `participation` (seção 7.9).
- [x] Ouvinte em `events` que grava `windows_user_mismatch` e `participant_left`.
- [x] Controllers e DTOs no módulo; remover o exemplo da T05 (menos o da T54).
- [x] `WithoutDatabase`, apoio de teste da participação, matriz de papéis e
      `SessionOwnershipFailClosedTest`.
- [x] `ParticipationApiIntegrationTest` com os casos da seção 9.
- [x] Atualizar AGENTS.md, README e `docs/architecture/`.
- [x] `./mvnw spotless:apply` e `./mvnw clean verify`.
- [x] Teste manual no profile `local` com o Keycloak real.
- [x] Registrar resultados na seção 12.
- [ ] PR, CI e revisão.

## 11. Dependências e decisões pendentes

### Pendências que precisam de decisão

| Item | Pergunta | Recomendação | Estado |
| --- | --- | --- | --- |
| P-01 · Fim da sessão | Ao receber `SessaoEncerrada`, quem encerra as participações e conexões abertas? A issue não cita; a SPEC-011 deixou para "T14/T15". | Decidido em 04/12: nesta tarefa (seção 7.9). | APROVADA |
| P-02 · Ouvinte dos eventos do servidor | Síncrono na mesma transação (Q-04) ou `@ApplicationModuleListener` assíncrono? | Síncrono, aprovado em 04/12. Os ouvintes da T15, T21 e T52 podem ser assíncronos. | APROVADA |
| P-03 · Branch empilhada | A T14 depende do PR #38 (T13). | Aprovado em 04/12: branch a partir de `origin/feat/sessoes-ciclo-de-vida`, rebase `--onto origin/develop` depois da integração do #38. | APROVADA |
| P-04 · Pendente sai? | O participante com pedido `pendente` pode chamar `leave`? Hoje recebe 409 e o pedido abandonado fica pendente na Sala de espera (T17) até o professor recusar; afeta a bandeja (T24). A `PT-PD-05` só fala de quem participa. Apontado na revisão do PR #40 (R-02). | Decisão do time, a registrar no `decisoes.md` do argos-infra. Até lá, mantém o 409. | PENDENTE |

### Propostas

| Item | Decisão proposta | Efeito | Estado |
| --- | --- | --- | --- |
| Q-01 | `SessionDirectory`, `SessionView` e `SessionState` em `sessions :: api` (7.1) | Contrato novo, sem alterar o da T13 | Proposta aprovada em 04/12 |
| Q-02 | `UserDirectory.findProfilesByIds` e `UserProfile` em `auth :: api` (7.1) | Matrícula no `ParticipantRef` | Proposta aprovada em 04/12 |
| Q-03 | Nomes e campos de `IngressoSolicitado`, `ParticipanteAprovado`, `ParticipanteRecusado` e `ParticipanteSaiu` (7.1) | Contrato para T15, T21 e T52 | Proposta aprovada em 04/12 |
| Q-04 | Eventos do servidor gravados pelo módulo `events`; aresta Maven `events → participation` (7.1) | Matriz já permite | Proposta aprovada em 04/12 |
| Q-05 | Normalização do usuário do Windows: sem domínio, sem UPN, sem diferenciar maiúsculas (7.4) | Quando gerar o alerta | Proposta aprovada em 04/12 |
| Q-06 | Resultado do novo pedido para cada estado da participação, inclusive pendente em outro computador (7.3) | Cliente (T24) e T54 | Proposta aprovada em 04/12 |
| Q-07 | Conexão nasce `online`; recusa e saída encerram a conexão; novo pedido cria conexão nova (7.3, 7.5) | Histórico de conexões | Proposta aprovada em 04/12 |
| Q-08 | `ingresso_tardio` = sessão em andamento no momento do pedido (7.3) | Dashboard | Proposta aprovada em 04/12 |
| Q-09 | Aprovar, recusar e sair em sessão finalizada: 409 (7.5, 7.6) | — | Proposta aprovada em 04/12 |
| Q-10 | Ordem da lista, conexões encerradas incluídas e `requested_at` da conexão mais recente (7.7) | Dashboard (T17) | Proposta aprovada em 04/12 |
| Q-11 | `nome_host` atualizado para o último; corrida no cadastro do computador (7.3) | — | Proposta aprovada em 04/12 |
| Q-12 | Participante sem matrícula válida no token: 403, como na T13 | — | Proposta aprovada em 04/12 |
| Q-13 | `jackson-databind` (Jackson 3) em `participation` para `situacao_inicial` (7.1) | Dependência nova no módulo | Proposta aprovada em 04/12 |
| Q-14 | Mensagem e formato do 422 (7.2) | Cliente (T24) | Proposta aprovada em 04/12 |
| Q-15 | Descrições do 409 e 422 do OpenAPI sem "Proposta"; `openapi.json` regenerado (7.2) | Contrato, sem mudança de forma | Proposta aprovada em 04/12 |
| Q-16 | Classificação e `dados_evento` de `windows_user_mismatch` (alerta, `{windows_user}`, um por conexão) e `participant_left` (registro, `{}`) (7.4, 7.6) | Dashboard e relatórios | Proposta aprovada em 04/12 |

### Dependências

| Item | Tipo | Efeito | Estado |
| --- | --- | --- | --- |
| #11 (T13), PR #38 | Dependência | `SessionAccessCodes`, porta de dono da sessão, `ExampleSessions` | Em revisão; branch empilhada (P-03) |
| T15, T21, T52, T54 | Consumidores | Ouvem os eventos da Q-03; a T54 muda o 409 de participação aprovada | Registrado |
| Registro no argos-infra | Documentação | Q-05, Q-06, Q-14 e Q-16 afetam o cliente e a dashboard; convém registrá-las em `decisoes.md` depois de aprovadas | PENDENTE |

## 12. Registro de implementação e validação

| Campo | Registro |
| --- | --- |
| Arquivos modificados | `participation/`: POM; `api` (`IngressoSolicitado`, `ParticipanteAprovado`, `ParticipanteRecusado`, `ParticipanteSaiu`, `UsuarioWindowsDivergente`); `domain` (`Participation`, `Connection`, `Computer`, `EnvironmentReport`, `WindowsUser`, estados e exceções); `ports` (`ParticipationStore`); `persistence` (entidades com acessores, repositórios com `ON CONFLICT` e bloqueio, mapper e `JpaParticipationStore`); `usecases` (ingresso, lista, aprovar, recusar, sair, fim da sessão, dono da participação, carregador de detalhes); `http` (controllers, DTOs, mapper, problemas); `listeners` (`SessionEndedListener`); `.gitkeep` das pastas com código removidos. `events/`: POM; `domain` (`ServerEvent`, `EventClassification`, `JsonString`); `ports` (`ServerEventStore`); `persistence` (`EventoRepository`, `JpaServerEventStore`); `listeners` (`ParticipationServerEvents`). `sessions/`: `api` (`SessionDirectory`, `SessionView`, `SessionState`) e `SessionDirectoryService`. `auth/`: `UserProfile`, `UserDirectory.findProfilesByIds`, `RegisteredUserDirectory` e `Usuario.getMatricula`. `application/`: remoção de `contract/enrollment/EnrollmentController`; `EnrollmentDtos` e `ParticipationDtos` reduzidos ao que o exemplo da T54 usa; `ParticipationController` renomeado para `ComputerSwitchController` (só `authorize`). `docs/openapi/openapi.json` (Q-15). Testes: `ParticipationApiIntegrationTest`, `ParticipationTest`, `WindowsUserTest`, `ExampleParticipations` e ajustes em `ApiAuthorizationMatrixTest`, `SecurityTestJwtTest`, `SessionOwnershipFailClosedTest`, `ContractValidationTest`, `ExampleRequests`, `ExampleSessionOwners` e `WithoutDatabase`. Docs: AGENTS.md, README, `docs/architecture/dependencies.md` e `modules.md`, esta spec e o índice |
| Comandos executados | `./mvnw spotless:apply`; `./mvnw -B clean verify`; execuções isoladas de `ParticipationApiIntegrationTest`, `ParticipationTest`, `WindowsUserTest` e dos testes de segurança e contrato; `OpenApiDocumentTest` com `-Dargos.openapi.update=true` para regenerar o `openapi.json` |
| Ambiente | OpenJDK 21, Maven Wrapper 3.9.11, Docker local, PostgreSQL 16.6-alpine (Testcontainers) |
| Testes executados | 04/12/2026: `BUILD SUCCESS` nos nove projetos do reactor. 700 testes, 0 falhas, 0 erros, 0 ignorados. Checkstyle sem violações nos nove projetos; Spotless aprovado |
| Resultados observados | `ParticipationApiIntegrationTest` 16, `ParticipationTest` 6, `WindowsUserTest` 9, `ApiAuthorizationMatrixTest` 510 (ingresso 201, `approve`/`reject`/`leave` 200 com as portas reais sobre mocks), `SecurityTestJwtTest` 17, `SessionOwnershipFailClosedTest` 9 (sessão e participação com porta; 4 rotas fechadas), `SessionsApiIntegrationTest` 15 (com o novo ouvinte de `SessaoEncerrada`), `OpenApiDocumentTest` 10, `ApplicationModulesTest` 2 (arestas reais `participation → auth, sessions` e `events → participation`), `PostgreSQLMigrationIntegrationTest` 7. Diferença do `openapi.json`: só as descrições do 409 e do 422 de `POST /enrollments` (Q-15). **Mutações**: sem a publicação de `UsuarioWindowsDivergente`, o CT-006 falhou; sem a chamada do ouvinte de `SessaoEncerrada`, os dois casos da P-01 falharam; restaurados, passaram |
| Revisão do PR #40 (05/12/2026) | R-01: aprovar, recusar e sair sem conexão aberta davam 500 (`IllegalStateException` em `ParticipationTransitions.openConnection`); agora 409 (`ParticipationConflictException`) e a transição é desfeita. Novo teste `transicoesSemConexaoAberta` falhou antes da correção (500) e passou depois; `ParticipationApiIntegrationTest` 17. `./mvnw -B clean verify`: `BUILD SUCCESS`, 701 testes, 0 falhas, 0 erros. R-02: saída de participação pendente registrada como P-04 (seção 11) e na seção "Em aberto" do `decisoes.md` do argos-infra; o comportamento (409) não mudou |
| Evidências disponíveis | `application/target/surefire-reports/`, em especial `TEST-br.edu.argos.participation.ParticipationApiIntegrationTest.xml` |
| Defeitos encontrados | Na primeira execução dos testes sem banco, o contexto não subiu: o exemplo da T05 que ficou com o `authorize` tinha o mesmo nome de bean do controller novo (`participationController`); o exemplo foi renomeado para `ComputerSwitchController` |
| Teste manual | 04/12/2026, profile `local`, banco novo `argos_t14_manual` (V1 a V3; o banco de desenvolvimento tem a V3 antiga, de antes do commit `5beb0eb` da T12, e o Flyway recusa o checksum), Keycloak `argos-dev` com tokens reais (authorization code + PKCE) de `professor-a`, `professor-b`, `coordenador` e `participante-1` a `3`. Roteiro com 34 verificações, todas PASS: ingresso sem token 401 e com token de professor 403; código inexistente 422 com `errors[0].field = code`; código digitado em minúsculas e com espaços 201 `pending`; repetição no mesmo computador mantém a conexão; lista do dono com matrícula do token, computador e situação inicial (`ChatGPT.exe`); divergência do usuário do Windows só no `participante-2` (`LAB\\<matrícula>@lab.local` não diverge); coordenador lista 200 e professor B 403; `approve`/`reject` por professor B e coordenador 403; aprovar 200 e de novo 409; aprovado pedindo de novo 409; recusar 200 com conexão `closed`; recusado pede de novo: mesma participação `pending`; ingresso depois do início com `late_entry: true` na aprovação; outro participante não sai pela participação alheia (403); saída 200 `ended` e de novo 409; encerramento da sessão: as três participações `ended` e todas as conexões encerradas; `approve` depois do fim 409; código da sessão finalizada 422. No banco: um `windows_user_mismatch` (servidor, alerta, sem sequência e sem HMAC, `{"windows_user":"LAB\\\\outro.aluno"}`) e um `participant_left` (servidor, registro); `event_publication` sem entrega pendente. Swagger UI 200 e `/v3/api-docs` igual ao `openapi.json`. O log não contém o código de ingresso, matrícula, usuário do Windows nem token. **Achado:** a primeira execução leu a lista logo depois do `end` e viu as participações ainda abertas: no runtime real o Modulith liga `@EnableAsync` e o ouvinte de `SessaoEncerrada` roda em outra thread (no registro, `COMPLETED` 73 ms depois). Não é defeito: as transições e o ingresso recusam sessão finalizada (409 e 422), e a entrega fica no registro de publicações. O roteiro passou a esperar o ouvinte |
| Limitações | Aprovação pela Sala de espera (T17) e com o cliente real (T24), pedida em "Como testar" da issue, ainda não é possível (verificado em 04/12/2026): no `develop` da argos-dashboard a rota `/sessoes/espera` só mostra o título, sem chamada à API, e não há PR aberto; no `develop` do argos-client o binário só lista processos no Windows, sem login, ingresso ou HTTP para o backend, e também não há PR aberto. Fica para quando a T17 e a T24 existirem; o teste manual acima usa os mesmos clients do Keycloak (`argos-dashboard` para professores e `argos-client` para participantes). A gravação da recusa na trilha (CT-108) é da T52; o SSE (`requested`, `approved`, `left`) é da T21; "monitoramento inicia" e "recusa informada no cliente" chegam ao cliente pelo heartbeat da T15. O ouvinte de `SessaoEncerrada` é assíncrono no runtime (`@ApplicationModuleListener`; o Modulith liga `@EnableAsync`): entre o fim da sessão e o encerramento das participações há uma janela curta (73 ms no teste manual) em que a lista ainda mostra participações abertas, sem permitir transições. No profile `test`, sem o registro de publicações, ele roda na mesma thread; o teste de integração espera com Awaitility e passa nos dois modos. A branch está empilhada no PR #38 (T13) e precisa de rebase quando ele for integrado |

## 13. Definition of Done

- [x] Escopo implementado sem alterações fora da issue, salvo o fim das participações com a sessão
      (P-01, decidido em 04/12) e os contratos novos de `sessions :: api` e `auth :: api` (Q-01, Q-02).
- [x] CA-01 a CA-14 verificados por testes automatizados.
- [x] Casos da issue executados e registrados para a T42.
- [x] Rastreabilidade, documentação e decisões pendentes atualizadas.
- [x] Dados sintéticos; nenhum código, token, senha ou dado pessoal em arquivo versionado ou log.
- [x] Propostas e pendências aprovadas.
- [x] Teste manual no profile `local` com o Keycloak real.
- [ ] CI verde, PR revisado por outra pessoa e integrado ao `develop`.
- [ ] Casos marcados na issue #13.

## 14. Referências

- Issue #13 — T14 · Participação: pedido, aprovar, recusar e ingresso tardio.
- [Registro de decisões](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/develop/docs/project/decisoes.md):
  `API-Q-04`, `API-Q-05`, `API-Q-10`, `PT-PD-01`, `PT-PD-05`, `PT-PD-09`, `0312-Q9`.
- [Documento de Requisitos](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/develop/docs/project/requisitos/requisitos.md):
  RF-02, RF-04 a RF-06, RF-17 a RF-21, RF-24, RF-41, RN-02 a RN-05A, RN-11, RN-12, RN-21, RN-22.
- [Plano de Testes 5.6](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/develop/docs/project/testes/plano-de-testes.md):
  CT-004 a CT-007, CT-024 a CT-029, CT-079, CT-092, CT-108, DER-002, DER-004, TRN-02 a TRN-04.
- [Eventos e integridade](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/develop/docs/project/contratos/eventos-e-integridade.md):
  eventos do servidor `windows_user_mismatch` e `participant_left`.
- [DER rev. 3](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/develop/docs/project/modelo-de-dados/der-rev3.dbml).
- [SPEC-006](006-contrato-da-api-no-swagger.md), [SPEC-007](007-seguranca-jwt-papeis-e-erros.md),
  [SPEC-009](009-migracao-v2-modelo-relacional.md), [SPEC-010](010-catalogo-e-presets.md) e
  [SPEC-011](011-sessoes-ciclo-de-vida.md).
