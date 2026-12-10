# SPEC-028 — T54 · Participação: troca de computador, reconexão e conexão simultânea

## Metadados

| Campo | Valor |
| --- | --- |
| Identificador da spec | 028 (número da issue, como a 027 do PR #46) |
| Issue | #28 — T54 · Participação: troca de computador, reconexão e conexão simultânea |
| Link da issue | https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/28 |
| Status | EM TESTES (implementado em 06/12, sem commit; `./mvnw clean verify` local verde com 886 testes; PD P-01 a P-03 decididas pela opção (a) e Propostas Q-01 a Q-12 aprovadas em 06/12; commit, PR, CI e revisão pendentes) |
| Versão da especificação | 1.1.0 (1.0.0 aprovada em 06/12; a 1.1.0 registra a implementação e a regra de conexão substituída) |
| Responsável | @Nathan1227n |
| Sprint | Sprint 8 · 05/12 |
| Estimativa | 3 SP · Média · Backend |
| Dependências | #13 (T14, integrada: participação, conexão, ingresso e a tabela `013-Q-06`); #14 (T15, integrada: heartbeat, presença, `participant_disconnected`/`participant_reconnected`, chave HMAC por entrega); #17 (T20, integrada: lote de eventos, cadeia por entrega de chave, `client_restarted_offline`); #7 (T07: rota `authorize` já na matriz com `SESSION_CONDUCT`); #6 (T05: exemplo da rota `authorize`) |
| Branch | `feat/troca-de-computador`, criada a partir de `origin/develop` (`4a0860d`) em 06/12, sem upstream |
| Fontes documentais | [`argos-infra/docs/project`](https://github.com/Argos-Exam-Monitor-System/argos-infra/tree/develop/docs/project) no commit `de20753`: `decisoes.md`, `contratos/` (README, eventos e integridade, identidade), `glossario.md`, `modelo-de-dados/der-rev3.dbml` (DER rev. 3), `requisitos/requisitos.md` e `testes/plano-de-testes.md` (5.6, seções 5.6 e 10). Locais: SPEC-006 (rota 22 e `API-Q-04`), SPEC-007 (matriz), SPEC-013, SPEC-014 e SPEC-015 |

Tudo o que não está na issue, no registro de decisões ou nos documentos oficiais está marcado
como **Proposta** (Q-xx) ou **PD** (P-xx) e listado na seção 11. Em conflito, vale o
`decisoes.md`.

**Aprovação.** Em 06/12/2026 o responsável decidiu as PD P-01, P-02 e P-03 pela opção (a)
recomendada e aprovou as Propostas Q-01 a Q-12. As Propostas continuam marcadas no texto porque
ainda não entraram no registro de decisões do argos-infra; valem para esta implementação.

## 1. Contexto

A participação é uma por participante e sessão (DER-004), e a conexão liga a participação a um
computador; a troca de computador cria uma conexão nova na mesma participação (glossário,
DER-005). O fluxo da troca foi decidido em 03/12 (`API-Q-04`): na máquina nova o aluno faz login
e chama `POST /enrollments` com o código; a API encontra a participação existente e cria uma
conexão nova aguardando autorização; o professor autoriza em
`POST /participations/{id}/connections/{connectionId}/authorize`; a conexão antiga é encerrada e
fica o evento do servidor `computer_switch_authorized`.

Estado atual:

- `POST /enrollments` responde `409` para participação aprovada, "até a T54 implementar a troca
  de computador" (`013-Q-06`, SPEC-013, seção 7.3).
- A rota `authorize` é um exemplo fixo da T05 em
  `application/.../contract/participation/ComputerSwitchController`, já protegida pela matriz da
  SPEC-007 (`SESSION_CONDUCT`, recurso participação).
- A T15 já grava o intervalo de interrupção: `participant_disconnected` (alerta) depois de 15 s
  sem heartbeat e `participant_reconnected` (registro) no heartbeat seguinte, na mesma conexão
  (SPEC-014, seção 7.6, Q-10). A cada heartbeat sem credenciais a API entrega uma chave HMAC
  nova, que abre uma cadeia nova a partir de `last_sequence + 1` (`PT-PD-06`, `015-P-01`), então
  o reinício do cliente não gera falso alerta de lacuna.
- `simultaneous_connection` e `computer_switch_authorized` estão no catálogo de `type` como
  eventos da API da T54, mas nada os gera.

## 2. Objetivo

Cobrir os casos de borda da participação: troca de computador autorizada pelo professor, com uma
conexão nova na mesma participação e histórico único; volta depois de queda de rede ou reinício
sem código e sem nova aprovação, com o intervalo registrado; e o alerta de conexão simultânea
quando o mesmo participante está em dois clientes.

## 3. Escopo

- `POST /enrollments` de participação aprovada (substitui o `409` de `013-Q-06`): no mesmo
  computador, volta à mesma conexão; em outro computador, cria a conexão aguardando autorização
  (`API-Q-04`).
- `POST /api/v1/participations/{id}/connections/{connectionId}/authorize` no módulo
  `participation`, no lugar do exemplo da T05: encerra a conexão antiga, marca o professor em
  `troca_autorizada_por_id` e grava `computer_switch_authorized`.
- Conexão aguardando autorização sem monitoramento: heartbeat sem credenciais, lote de eventos
  recusado, fora da detecção de presença (RN-06, RN-22).
- Alerta `simultaneous_connection` (evento do servidor, `PT-PD-01`) quando duas conexões abertas
  da mesma participação aprovada dão sinal ao mesmo tempo.
- Testes de integração (Testcontainers) para CT-030, CT-031, CT-032, CT-052, DER-005 e TRN-22.

## 4. Fora do escopo

- Aviso à dashboard pelo SSE (troca pedida, troca autorizada, conexão simultânea): T21. O
  contrato do SSE `participante` não tem `kind` para a troca pedida (seção 11).
- Tela da dashboard para autorizar a troca: T26.
- Persistência do `connection_id` no cliente para voltar sem código depois de reinício e o
  próprio reinício do cliente real: T24/T32 (seção 7.9).
- Auditoria da autorização da troca: T52 (PR #46), que pode ouvir o evento novo da seção 7.8.
- Recusa da troca pelo professor: não há rota no contrato nem decisão; a conexão aguardando fica
  aberta até outro pedido, a saída ou o fim da sessão (seção 11).
- "Cliente real reiniciado e em dois computadores" (Como testar da issue): depende do cliente
  (T24); aqui o teste faz o papel do cliente, como na T15 e na T20.

## 5. Rastreabilidade

| Tipo | Identificadores | Fonte/observação |
| --- | --- | --- |
| Requisitos funcionais | RF-22 (volta sem código e sem nova aprovação, intervalo registrado), RF-23 (troca autorizada, histórico único), RF-34 (conexão simultânea) | Requisitos (01/12) |
| Requisitos não funcionais | RNF-31 (presença, já da T15) | Requisitos (01/12) |
| Regras de negócio | RN-03 (participante ≠ computador), RN-06, RN-08, RN-10, RN-19 (conexão simultânea é sinal geral), RN-22 (troca depende do professor) | Requisitos (01/12) |
| Decisões | `API-Q-04`, `013-Q-06`, `013-Q-16`, `PT-PD-01`, `PT-PD-05`, `PT-PD-06` (rede), `015-P-01`, `015-Q-01`, `API-Q-10` | `decisoes.md` (`de20753`) |
| Contratos | Eventos e integridade (catálogo: `simultaneous_connection`, `computer_switch_authorized`, `participant_disconnected`/`participant_reconnected`); OpenAPI (rotas 22 e `POST /enrollments`) | `contratos/`; `docs/openapi/openapi.json` |
| Casos de uso | Ingressar em uma Sessão (CT-030, CT-031); Conferir e Aprovar Participantes (CT-032); Acompanhar Eventos e Alertas da Sessão (CT-052) | Plano de Testes 5.6 |
| Casos de teste | CT-030, CT-031, CT-032, CT-052, DER-005, TRN-22 | Issue #28; Plano 5.6 |
| Casos relacionados | CT-092 (coordenador não autoriza troca de outro professor), CT-087 (relatório com os computadores usados, T48) | Plano 5.6 |

## 6. Regras de negócio

| Regra | Origem |
| --- | --- |
| A troca de computador depende de autorização do professor. | RN-22; RF-23; TRN-22 |
| A troca cria uma conexão nova na mesma participação, sem outra participação; o histórico do participante é único e abrange os computadores usados. | `API-Q-04`; RF-23; DER-005; glossário |
| Na máquina nova o aluno faz login e chama `POST /enrollments` com o código; a conexão nova aguarda autorização. | `API-Q-04` |
| Ao autorizar, a conexão antiga é encerrada e fica o evento do servidor `computer_switch_authorized`. | `API-Q-04`; catálogo de `type` |
| Só o professor dono autoriza; o coordenador não conduz sessão de outro professor. | RN-12; CT-092; SPEC-007 (rota 22) |
| Depois de queda de rede ou reinício, o cliente volta à mesma sessão sem novo código e sem nova aprovação, e o intervalo fica registrado como dois eventos do servidor, desconexão e volta. | RF-22; `PT-PD-01`; CT-030; CT-031 |
| Depois de reinício, a sequência continua e a chave nova abre outra cadeia: sem falso alerta de lacuna. | CT-031; `PT-PD-06` (rede); `015-P-01` |
| O mesmo participante em dois clientes gera alerta de conexão simultânea, gravado como evento do servidor. | RF-34; RN-19; CT-052; `PT-PD-01` |
| Eventos do servidor não têm sequência nem HMAC. | `PT-PD-01` |
| Alertas são sinais para análise humana, não conclusão de fraude. | RN-08; RN-10 |
| O monitoramento só ocorre em sessão iniciada e participação aprovada. | RN-06 |

## 7. Requisitos técnicos

### 7.1 Módulos e dependências

Sem nova aresta na matriz de `docs/architecture/dependencies.md`:

- **`participation`**: ingresso, autorização da troca, heartbeat, presença e detecção da conexão
  simultânea (as conexões são dele).
- **`monitoring`**: grava `computer_switch_authorized` e `simultaneous_connection` ao ouvir os
  eventos novos de `participation :: api`, como já faz com `participant_left` e
  `participant_disconnected` (ouvinte síncrono, na transação da operação; SPEC-013, P-02).
- **`application`**: sai o exemplo `contract/participation/ComputerSwitchController` e os DTOs de
  exemplo que só ele usa (`contract/participation/ParticipationDtos`,
  `contract/enrollment/EnrollmentDtos`), se nenhum outro exemplo depender deles.

### 7.2 Conexão ativa e conexão aguardando autorização (P-01)

Numa participação aprovada, a **conexão ativa** é a monitorada; a **conexão aguardando
autorização** é a de outro computador, criada pelo pedido de troca. O DER rev. 3 não tem estado
para a segunda (`tipo_status_conexao`: `online`, `offline`, `encerrada`).

- **PD P-01 (representação):**
  - **(a) Recomendada — derivada, sem migration:** numa participação `confirmado`, a conexão
    aberta mais antiga (`ingressado_em`) é a ativa e qualquer outra aberta aguarda autorização.
    Vale porque a aprovação exige uma única conexão aberta (o pedido pendente em outro
    computador encerra a anterior, `013-Q-06`), a autorização encerra a ativa e o novo pedido de
    troca encerra a aguardando anterior (seção 7.3); assim há no máximo duas abertas. A regra
    fica num método de domínio só. `status_conexao` continua `online`/`offline`.
  - **(b) Estado novo:** `tipo_status_conexao` ganha `aguardando_autorizacao` (migration nova,
    V7, porque o PR #46 já usa a V6), mudança no `der-rev3.dbml` e no registro de decisões do
    argos-infra (revisão do Murilo).

### 7.3 Pedido de ingresso de participação aprovada (`API-Q-04`; substitui o 409 de `013-Q-06`)

**Proposta Q-01** — resultado de `POST /enrollments` quando a participação do par (sessão,
participante) está `confirmado`, numa transação com a participação bloqueada (como hoje):

| Computador do pedido | Resultado | `connection_id` devolvido |
| --- | --- | --- |
| O da conexão ativa | Volta à sessão sem nova aprovação (RF-22): a conexão ativa não muda (ver abaixo). Se houver conexão aguardando, ela é encerrada (o aluno desistiu da troca). | o da ativa |
| O da conexão aguardando | Repetição do pedido de troca (cliente reenviou): atualiza aceite, sistema, usuário do Windows e situação inicial na mesma conexão, como a repetição do pendente (`013-Q-06`). | o da aguardando |
| Outro | Pedido de troca: encerra a conexão aguardando anterior, se houver, e cria a conexão nova aguardando autorização, `online`, com `ingressado_em = visto_por_ultimo_em = agora` e `ultimo_numero_sequencia = 0`. A ativa continua monitorada até a autorização. | o da nova |

- Todos respondem `201`, como os outros casos de sucesso. O `409` de `POST /enrollments` deixa de
  existir (Q-11).
- **Proposta Q-01 (volta no mesmo computador):** a conexão ativa não é regravada: a situação
  inicial é a do ingresso (RF-19), e o estado `online`/`offline` e o par desconexão/volta
  continuam com o heartbeat (T15); voltar a `online` aqui apagaria o `participant_reconnected`.
  Só a divergência do usuário do Windows é conferida: se o usuário agora diverge e a conexão
  ainda não estava marcada, grava `conta_so` e `conta_so_divergente` e gera
  `windows_user_mismatch` (um por conexão, `013-Q-16`).
- **Proposta Q-02:** `aviso_aceito_em` passa a ser o do pedido mais recente (como a SPEC-013,
  seção 7.3, item 5); `ingresso_tardio`, `verificado_por_id` e `verificado_em` não mudam.
- Divergência do usuário do Windows na conexão nova: como em qualquer conexão nova
  (`013-Q-16`).
- Conexão simultânea na criação da conexão nova: seção 7.7.

### 7.4 O que o cliente da máquina nova vê (P-02)

O cliente só sabe da conexão dele. Enquanto ela aguarda, não há monitoramento nem credenciais
(RN-22), e ele precisa mostrar "aguardando o professor".

- **PD P-02:**
  - **(a) Recomendada — `pending` do ponto de vista da conexão:** para a conexão aguardando,
    `EnrollmentResponse.status` e `HeartbeatResponse.participation_status` valem `pending`; o
    cliente já trata `pending` como sala de espera (T14/T15) e passa a monitorar quando vier
    `approved` com credenciais. Sem campo novo; as descrições do OpenAPI dizem que o estado é o
    visto pela conexão. A listagem da dashboard continua mostrando a participação `approved`.
  - **(b) Campo novo:** `approved` nos dois e um campo novo (por exemplo `connection_status`) na
    resposta do ingresso e do heartbeat. Muda o contrato do cliente (T24).

### 7.5 Autorização da troca

`POST /api/v1/participations/{id}/connections/{connectionId}/authorize`, regra
`SESSION_CONDUCT` (participação) já na matriz da SPEC-007. **Proposta Q-03:**

| Situação | Resposta |
| --- | --- |
| Participação inexistente, ou conexão inexistente ou de outra participação | 404 |
| Professor que não é dono; coordenador em sessão de outro professor | 403 (matriz; CT-092) |
| Sessão finalizada | 409 (como aprovar e recusar, `SPEC-013`, Q-09) |
| Participação não `confirmado` (pendente, recusada ou encerrada) | 409 |
| Conexão encerrada ou que é a ativa (não aguarda autorização) | 409 |
| Conexão aguardando, sessão criada ou em andamento | 200, `Connection` da conexão nova |

Efeitos, numa transação, com a participação bloqueada (`SELECT … FOR UPDATE`, como aprovar e
recusar):

1. A conexão ativa passa a `encerrada`, com `encerrado_em = agora`; nenhum
   `participant_disconnected` nem `participant_left` (não é interrupção nem saída).
2. A conexão nova grava `troca_autorizada_por_id` = professor (registrado em `usuarios` com
   `UserDirectory.registerCurrentUser()`, como na aprovação) e passa a ser a ativa; o estado
   `online`/`offline` não muda.
3. Publica `TrocaDeComputadorAutorizada` (seção 7.8); o `monitoring` grava
   `computer_switch_authorized`.

- **Proposta Q-04 (`computer_switch_authorized`):** na conexão nova; `classificacao = registro`
  (a troca foi autorizada; não é sinal de irregularidade); `ocorrido_em = recebido_em` = instante
  da autorização; `dados_evento = {"previous_connection_id": "<uuid>"}`. O professor fica em
  `conexoes.troca_autorizada_por_id`, e o computador, na própria conexão. Sem sequência, HMAC,
  item nem versão da blacklist (`PT-PD-01`).
- Depois da autorização: o heartbeat da conexão nova recebe blacklist, token da prova e chave
  HMAC (cadeia nova a partir de `last_sequence + 1`, `015-P-01`); o heartbeat e o lote da conexão
  antiga recebem `409` "conexão substituída" (SPEC-014, Q-05; `015-Q-01`), porque ela não é mais
  a mais recente. Eventos da conexão antiga ainda não enviados não são mais aceitos (limitação
  herdada da `015-Q-01`).
- **Proposta Q-09:** a presença da conexão nova conta do último sinal dela (SPEC-014, Q-14). Se
  o cliente novo parou de mandar heartbeat antes da autorização, o `participant_disconnected`
  sai na detecção seguinte, porque o DER não guarda o instante da autorização (fica no
  `ocorrido_em` do `computer_switch_authorized`).

### 7.6 Conexão aguardando autorização: sem monitoramento (RN-06, RN-22)

**Proposta Q-05:**

- Heartbeat: atualiza `visto_por_ultimo_em` (para a seção 7.7) e responde o estado, sem
  `blacklist`, `proof_token` nem `hmac_key`; `participation_status` conforme a P-02.
- Detecção de presença: fica de fora; não gera `participant_disconnected` nem
  `participant_reconnected` (ainda não é monitorada).
- Lote de eventos (`POST /connections/{id}/events`): `403`, como a participação não aprovada
  (`015-Q-01`), e nada é publicado.
- Saída voluntária (`leave`) com conexão aguardando: encerra as duas conexões, como hoje, e grava
  `participant_left` na conexão ativa (**Proposta Q-08**; hoje usaria a mais recente).
- Fim da sessão: encerra as duas, como hoje (SPEC-013, seção 7.9).

### 7.7 Conexão simultânea (CT-052; RF-34; RN-19)

- **PD P-03 (alcance):**
  - **(a) Recomendada — mesma participação:** duas conexões abertas da mesma participação
    aprovada (a ativa e a aguardando) dando sinal ao mesmo tempo. Cobre o caso do aluno (ou de
    alguém com a credencial dele) que abre o cliente em outro computador com o código da mesma
    sessão: é o único jeito de obter uma segunda conexão.
  - **(b) Também entre sessões:** o mesmo participante com conexões vivas em duas sessões em
    andamento. Grava o alerta nas duas sessões e expõe a um professor a participação em sessão de
    outro.
- **Proposta Q-06 (detecção, com a P-03 a):**
  - "Dar sinal" = último sinal da conexão (heartbeat, ou o pedido de ingresso) há no máximo 15 s
    (o mesmo limite da presença, RNF-31).
  - O alerta sai quando uma conexão **passa a dar sinal** enquanto a outra conexão aberta da
    participação dá sinal: (1) na criação da conexão aguardando (seção 7.3) com a ativa dando
    sinal; (2) num heartbeat que chega mais de 15 s depois do sinal anterior da mesma conexão
    (voltou) com a outra dando sinal. Um alerta por episódio: dois clientes que continuam
    mandando heartbeat não geram outro; se um some e volta, gera de novo.
  - Gravado na conexão que passou a dar sinal: `classificacao = alerta`, `ocorrido_em =
    recebido_em` = instante da detecção, `dados_evento = {"other_connection_id": "<uuid>"}`; sem
    sequência nem HMAC (`PT-PD-01`). Nenhuma ação automática: a troca continua dependendo do
    professor (RN-08, RN-10).
  - Participação pendente: o pedido em outro computador encerra a conexão anterior
    (`013-Q-06`) e não há monitoramento (RN-06), então não há alerta.
  - Limitação: dois heartbeats que voltam ao mesmo tempo nas duas conexões podem não gerar o
    alerta (cada um bloqueia só a própria conexão; bloquear a participação no heartbeat criaria
    ordem de bloqueio inversa à do ingresso). O caso (1) é feito com a participação bloqueada.

### 7.8 Eventos internos

**Proposta Q-07** — em `participation :: api`, consumidos pelo `monitoring` (eventos do servidor)
e, depois, pela T21 (SSE) e pela T52 (auditoria):

- `TrocaDeComputadorSolicitada(participationId, sessionId, participantId, connectionId,
  computerId, requestedAt)`: pedido de troca (seção 7.3, terceira linha e repetição).
- `TrocaDeComputadorAutorizada(participationId, sessionId, participantId,
  previousConnectionId, connectionId, authorizedBy, authorizedAt)`.
- `ConexaoSimultanea(participationId, sessionId, participantId, connectionId,
  otherConnectionId, detectedAt)`.
- `IngressoSolicitado` continua só para participação que fica ou volta a `pendente` (como diz o
  Javadoc dele; o PR #46 o usa na auditoria); o pedido de participação aprovada não o publica.

### 7.9 Volta depois de queda de rede ou reinício (CT-030, CT-031; RF-22)

O comportamento já existe desde a T15 e a T20; esta tarefa o cobre com testes e o completa no
ingresso:

- Queda de rede (CT-030): o cliente continua mandando heartbeat na mesma conexão; depois de 15 s
  sem sinal, `participant_disconnected`; na volta, `participant_reconnected`. Mesma participação,
  mesma conexão, sem código e sem aprovação.
- Reinício (CT-031): o cliente reabre, o aluno faz login de novo e o cliente volta a mandar
  heartbeat na conexão guardada, com `has_credentials = false` e a `last_sequence` da fila
  local; a API entrega chave nova (`hmac_key_reissued` com `from_sequence = last_sequence + 1`),
  e os eventos seguintes, assinados com ela a partir de 64 zeros, não geram `event_chain_broken`.
  Os eventos feitos sem rede antes da chave seguem sem HMAC e geram `client_restarted_offline`
  (`PT-PD-06`).
- **Proposta Q-12:** "sem código" pressupõe que o cliente guarde o `connection_id` (e o
  `participation_id`) entre reinícios, fora da memória (dependência da T24/T32). Se ele não
  tiver guardado e pedir ingresso de novo no mesmo computador com o código, a seção 7.3 devolve a
  mesma conexão, também sem nova aprovação.

### 7.10 Contrato (OpenAPI)

**Proposta Q-10** — `Connection` ganha `awaiting_authorization` (booleano, obrigatório): a
dashboard precisa saber qual conexão autorizar. Mudança aditiva; o `ConnectionStatus` continua
`online`/`offline`/`closed`.

**Proposta Q-11** — descrições e respostas:

- `POST /enrollments`: descrição cobre a volta no mesmo computador e o pedido de troca
  (`API-Q-04`); sai a resposta `409` (nenhum caso a produz mais).
- Rota 22: deixa de dizer "Rota Proposta" e "em aberto (Q-04)"; cita `API-Q-04`; `404`, `409` e
  `200` conforme a seção 7.5.
- `EnrollmentResponse.status` e `HeartbeatResponse.participation_status`: conforme a P-02.
- Heartbeat e lote: a conexão aguardando não recebe credenciais e o lote responde `403`.
- `docs/openapi/openapi.json` regenerado; a diferença fica na seção 12.

### 7.11 Segurança e privacidade

- A rota 22 já está na matriz (`SESSION_CONDUCT`, participação; CT-092). Nada muda em
  `ApiAccessRules`.
- Nenhum dado pessoal novo: os eventos levam só ids. O código digitado continua fora do log.
- Testes só com dados sintéticos (`TestUsers`, hashes e hosts fictícios).

## 8. Critérios de aceitação

- **CA-01 — Pedido de troca (CT-032, DER-005):** dada participação aprovada com conexão ativa no
  computador A, quando o mesmo participante pede ingresso com o código no computador B, então a
  resposta é `201` com o mesmo `participation_id`, um `connection_id` novo e `status` conforme a
  P-02; continua uma única linha em `participacoes`; a conexão nova está aberta e aguardando; a
  ativa continua aberta.
- **CA-02 — Autorização (CT-032, DER-005):** quando o professor dono autoriza a conexão nova,
  então `200` com a conexão; a antiga fica `encerrada` com `encerrado_em`; a nova tem
  `troca_autorizada_por_id` = professor; há um `computer_switch_authorized` (servidor, registro,
  `{"previous_connection_id"}`) na conexão nova; a listagem mostra as duas conexões na mesma
  participação.
- **CA-03 — Só com autorização (TRN-22):** antes da autorização, o heartbeat da conexão nova não
  traz `blacklist`, `proof_token` nem `hmac_key` e o lote dela responde `403`; depois, traz
  credenciais e o lote é aceito; o heartbeat da antiga responde `409`.
- **CA-04 — Erros da autorização (CT-092):** coordenador e outro professor `403`; participação
  ou conexão inexistente, ou conexão de outra participação, `404`; conexão ativa, já encerrada,
  participação não aprovada ou sessão finalizada, `409`; nada é gravado.
- **CA-05 — Queda de rede (CT-030):** com a sessão em andamento e a participação aprovada,
  quando o heartbeat para por mais de 15 s e volta na mesma conexão, então há
  `participant_disconnected` e `participant_reconnected` nessa conexão, a participação continua
  aprovada e nenhum código ou aprovação foi pedido.
- **CA-06 — Reinício (CT-031):** com eventos 1..n assinados com a primeira chave, quando o
  cliente reinicia e manda heartbeat com `has_credentials = false` e `last_sequence = n`, então
  recebe chave nova, os eventos n+1.. assinados com ela são aceitos sem `event_chain_broken`, e
  não há nova aprovação. Pedido de ingresso no mesmo computador devolve os mesmos ids.
- **CA-07 — Conexão simultânea (CT-052):** quando o pedido de troca chega com a conexão ativa
  dando sinal, então há um `simultaneous_connection` (servidor, alerta,
  `{"other_connection_id"}`) na conexão nova; heartbeats seguintes das duas não repetem o alerta;
  com a ativa sem sinal há mais de 15 s, o pedido não gera alerta, e a volta dela com a nova
  dando sinal gera.
- **CA-08 — Sem efeitos colaterais:** a conexão aguardando não gera `participant_disconnected`;
  pendente em outro computador continua como na T14; `leave` com conexão aguardando grava
  `participant_left` na ativa e encerra as duas.
- **CA-09 — Contrato e módulos:** exemplo da T05 removido; Modulith e matriz de papéis verdes;
  `openapi.json` regenerado com as mudanças da seção 7.10.

## 9. Estratégia de testes

| Camada/tipo | Cenário | Caso oficial | Prioridade | Estado |
| --- | --- | --- | --- | --- |
| Unitário | Regra da conexão ativa/aguardando (P-01) e transições da conexão (`OpenConnectionsTest`, `ParticipationTest`) | DER-005 | Importante | PASS (06/12) |
| Integração (Testcontainers) | Pedido de troca, autorização, histórico único; sessão finalizada e participação pendente (409) | CT-032, DER-005 | Média | PASS (06/12) |
| Integração (Testcontainers) | Sem credenciais nem eventos antes da autorização; 409 na antiga depois | TRN-22 | — | PASS (06/12) |
| Integração (Testcontainers) | Queda de rede: desconexão e volta na mesma conexão | CT-030 | Média | PASS (06/12) |
| Integração (Testcontainers + RabbitMQ) | Reinício: chave nova, cadeia nova, sem lacuna falsa; reingresso no mesmo computador | CT-031 | Média | PASS (06/12) |
| Integração (Testcontainers) | Conexão simultânea no pedido e na volta; sem repetição; sem alerta com o cliente antigo sem sinal e na participação pendente | CT-052 | Alta | PASS (06/12) |
| Negativo/segurança | 403/404/409 da autorização; coordenador; matriz de papéis com a conexão de exemplo que aguarda | CT-092 | Alta | PASS (06/12) |
| Regressão | Testes da T14, T15 e T20; matriz de papéis; Modulith; contrato | — | — | PASS (06/12) |

Os casos foram verificados contra a API real com PostgreSQL e RabbitMQ (Testcontainers); o teste
faz o papel dos dois clientes. O "cliente real reiniciado e em dois computadores" da issue
depende da T24 e não foi executado (seção 12). Marcar os casos na issue #28 fica para depois da
revisão, com autorização do responsável.

### Registro para T42

| Caso | Resultado | Evidência |
| --- | --- | --- |
| CT-030 | PASS (06/12) | `ComputerSwitchIntegrationTest`.`ct030RetornoAposQuedaDeRede` |
| CT-031 | PASS (06/12) | `ComputerSwitchIntegrationTest`.`ct031RetornoAposReinicio` (com RabbitMQ) |
| CT-032 | PASS (06/12) | `ComputerSwitchIntegrationTest`.`ct032Der005Trn22TrocaDeComputador` e `autorizacaoForaDeEstado` |
| CT-052 | PASS (06/12) | `ComputerSwitchIntegrationTest`.`ct052ConexaoSimultanea` e `ct052ClienteAntigoSemSinal` |
| DER-005 | PASS (06/12) | `ComputerSwitchIntegrationTest`.`ct032Der005Trn22TrocaDeComputador`; `OpenConnectionsTest` |
| TRN-22 | PASS (06/12) | `ComputerSwitchIntegrationTest`.`ct032Der005Trn22TrocaDeComputador` |

## 10. Plano de implementação

- [x] Branch `feat/troca-de-computador` a partir de `origin/develop`.
- [x] Domínio: regra ativa/aguardando (P-01), `Participation.requestAgain` para aprovada,
      `Connection.authorizeSwap`, detecção de sinal (Q-06).
- [x] `EnrollUseCase`: tabela da seção 7.3, alerta de conexão simultânea e eventos da seção 7.8.
- [x] `AuthorizeConnectionUseCase` e rota no `ParticipationController`; remover o exemplo da T05.
- [x] Heartbeat, presença, lote e `leave` com a conexão aguardando (seção 7.6) e volta com sinal
      (Q-06).
- [x] `monitoring`: `ServerEvent.computerSwitchAuthorized` e `simultaneousConnection`; ouvintes.
- [x] DTO `Connection.awaiting_authorization`; descrições do OpenAPI; regenerar `openapi.json`.
- [x] Testes de integração dos casos da seção 9 e ajustes nos testes existentes.
- [x] `docs/architecture/modules.md` e índice das specs.
- [x] `./mvnw spotless:apply` e `./mvnw clean verify`; preencher a seção 12.

## 11. Dependências e decisões pendentes

### Pendências que precisam de decisão

| Item | Pergunta | Opções | Recomendação | Estado |
| --- | --- | --- | --- | --- |
| P-01 | Como representar a conexão aguardando autorização (7.2) | (a) derivada: a aberta mais antiga é a ativa, sem migration; (b) estado `aguardando_autorizacao` com migration V7 e mudança no DER | (a): não muda o DER nem depende do argos-infra; o PR #46 já ocupa a V6 | DECIDIDA (a) em 06/12 |
| P-02 | Estado que o cliente da máquina nova vê enquanto aguarda (7.4) | (a) `pending` no ingresso e no heartbeat da conexão aguardando; (b) `approved` e campo novo | (a): o cliente já trata `pending` como espera; sem mudança de contrato para a T24 | DECIDIDA (a) em 06/12 |
| P-03 | Alcance da conexão simultânea (7.7) | (a) mesma participação; (b) também entre sessões | (a): única forma de obter segunda conexão na sessão; não expõe outra sessão | DECIDIDA (a) em 06/12 |

### Propostas

| ID | Proposta | Afeta | Estado |
| --- | --- | --- | --- |
| Q-01 | Tabela do ingresso de participação aprovada; volta no mesmo computador sem regravar a conexão (7.3) | Cliente (T24) | APROVADA em 06/12 |
| Q-02 | `aviso_aceito_em` do pedido mais recente; ingresso tardio e verificação não mudam (7.3) | Relatórios | APROVADA em 06/12 |
| Q-03 | Respostas e efeitos da rota `authorize`, inclusive em sessão criada (7.5) | Dashboard (T26) | APROVADA em 06/12 |
| Q-04 | `computer_switch_authorized`: registro, na conexão nova, `{"previous_connection_id"}` (7.5) | Dashboard, relatórios (T48) | APROVADA em 06/12 |
| Q-05 | Conexão aguardando: heartbeat sem credenciais, fora da presença, lote `403` (7.6) | Cliente (T24) | APROVADA em 06/12 |
| Q-06 | Definição e momentos do `simultaneous_connection`, alerta, `{"other_connection_id"}` (7.7) | Dashboard, relatórios | APROVADA em 06/12 |
| Q-07 | Eventos internos novos; `IngressoSolicitado` só para pendente (7.8) | T21, T52 | APROVADA em 06/12 |
| Q-08 | `participant_left` na conexão ativa quando há aguardando (7.6) | Relatórios | APROVADA em 06/12 |
| Q-09 | Presença da conexão nova conta do último sinal dela (7.5) | Dashboard | APROVADA em 06/12 |
| Q-10 | `Connection.awaiting_authorization` no OpenAPI (7.10) | Dashboard (T26) | APROVADA em 06/12 |
| Q-11 | Descrições do OpenAPI; sai o `409` de `POST /enrollments` (7.10) | Cliente, dashboard | APROVADA em 06/12 |
| Q-12 | Cliente guarda `connection_id` entre reinícios; reingresso no mesmo computador como alternativa (7.9) | Cliente (T24/T32) | APROVADA em 06/12 |

### Dependências e observações

| Item | Tipo | Efeito | Estado |
| --- | --- | --- | --- |
| T21 (SSE) | Dependência futura | O SSE `participante` não tem `kind` para troca pedida; a T21 decide como avisar a dashboard, ouvindo os eventos da seção 7.8 | REGISTRADO |
| Recusa da troca | Lacuna | Sem rota nem decisão; a conexão aguardando fica aberta até outro pedido, saída ou fim da sessão | REGISTRADO |
| Eventos pendentes da conexão antiga | Limitação herdada | Depois da autorização, o lote da antiga recebe `409` (`015-Q-01`); eventos dela ainda na fila local não entram | REGISTRADO |
| PR #46 (auditoria) | Coordenação | Usa a V6 e ouve `IngressoSolicitado`; esta spec não muda esse evento | REGISTRADO |
| Registro no argos-infra | Documentação | Q-03, Q-04, Q-06, Q-10 e as PD afetam cliente, dashboard e relatórios; levar ao `decisoes.md` e ao contrato de eventos depois de aprovadas | PENDENTE |

## 12. Registro de implementação e validação

| Campo | Registro |
| --- | --- |
| Arquivos modificados | `participation/`: `api` (novos `TrocaDeComputadorSolicitada`, `TrocaDeComputadorAutorizada`, `ConexaoSimultanea`; mensagem do `FORBIDDEN` em `EventSourceRejected`); `domain` (novo `OpenConnections`; `Connection.authorizeSwap`, `markWindowsUserMismatch`, `givesSignal`; `Participation.requestAgain` aceita a aprovada); `usecases` (novos `AuthorizeConnectionUseCase` e `SimultaneousConnections`; `EnrollUseCase`, `HeartbeatUseCase`, `DetectDisconnectionsUseCase`, `ConnectionDisconnector`, `EventSourceService`, `ConnectionHistory` (`isReplaced`), `ParticipationTransitions`, `ParticipationDetailsLoader`, `ConnectionDetails`); `http` (rota `authorize` no `ParticipationController`, `awaiting_authorization` no DTO, mapper e descrições do ingresso e do heartbeat); `ports`/`persistence` (sai `findOnlineConnections`, sem uso). `monitoring/`: `ServerEvent.computerSwitchAuthorized` e `simultaneousConnection`, ouvintes em `ParticipationServerEvents`, descrição do 403 do lote. `application/`: removidos `contract/participation/ComputerSwitchController`, `contract/participation/ParticipationDtos` e `contract/enrollment/EnrollmentDtos`. Testes: novos `ComputerSwitchIntegrationTest` e `OpenConnectionsTest`; ajustes em `ParticipationTest`, `ParticipationApiIntegrationTest` (o `409` de aprovada virou pedido de troca), `OpenApiDocumentTest` (import), `ExampleParticipations`, `ExampleRequests` e `MonitoringApi`. Docs: `docs/openapi/openapi.json`, `docs/architecture/modules.md`, `AGENTS.md`, esta spec e o índice. Sem migration. |
| Comandos executados | `./mvnw -pl application -am test -Dtest=ComputerSwitchIntegrationTest`; `./mvnw -pl application -am test -Dtest=OpenApiDocumentTest -Dsurefire.failIfNoSpecifiedTests=false -Dargos.openapi.update=true` (regeneração do contrato); `./mvnw spotless:apply`; `./mvnw clean verify`. |
| Testes executados | `./mvnw clean verify` em 06/12: BUILD SUCCESS, 886 testes, 0 falhas, 0 erros, 0 ignorados; Checkstyle com 0 violações em todos os módulos. Destaques: `ComputerSwitchIntegrationTest` 7/7, `OpenConnectionsTest` 6/6, `ParticipationTest` 6/6, `ParticipationApiIntegrationTest` 17/17, `HeartbeatApiIntegrationTest` 10/10, `EventBatchApiIntegrationTest` 13/13, `ApiAuthorizationMatrixTest` 510/510, `OpenApiDocumentTest` 10/10, `ApplicationModulesTest` 2/2. O primeiro `clean verify` falhou em 2 casos da matriz de papéis (`authorize` respondia 404 ao dono porque os mocks não tinham conexão aguardando); corrigido com a participação de exemplo `SWITCH`. |
| Resultados observados | **CA-01/CA-02 (CT-032, DER-005):** PASS — pedido em outro computador: `201`, mesmo `participation_id`, conexão nova, `pending`; uma linha em `participacoes`; listagem com as duas conexões e `awaiting_authorization` só na nova; autorização `200`, antiga `encerrada` com `encerrado_em`, `troca_autorizada_por_id` = professor, um `computer_switch_authorized` (servidor, registro, sem sequência nem assinatura, `{"previous_connection_id"}`), sem `participant_disconnected` nem `participant_left`; duas conexões em computadores diferentes na mesma participação. **CA-03 (TRN-22):** PASS — antes: heartbeat `pending` sem `hmac_key`, `proof_token` nem `blacklist`, lote `403`, a ativa continua com credenciais; depois: heartbeat e lote da antiga `409`, a nova recebe credenciais e o lote assinado é gravado. **CA-04 (CT-092):** PASS — outro professor e coordenador `403`; conexão inexistente ou de outra participação `404`; conexão ativa, já autorizada, participação pendente e sessão finalizada `409`, sem gravar nada. **CA-05 (CT-030):** PASS — `offline` e `participant_disconnected` (alerta) depois de 15 s; o heartbeat seguinte volta a `online` com `participant_reconnected` (registro), ocorrido depois; mesma conexão, participação `confirmado`. **CA-06 (CT-031):** PASS — eventos 1–3 assinados; depois do reinício, evento 4 sem HMAC, chave nova com `from_sequence` 5 e eventos 5–6 assinados a partir de 64 zeros: 6 eventos gravados, nenhum `event_chain_broken` (conferido por 2 s com prazo de lacuna de 1 s), um `client_restarted_offline`; o reingresso no mesmo computador devolve a mesma conexão e `approved`. **CA-07 (CT-052):** PASS — pedido com a ativa dando sinal gera um `simultaneous_connection` (servidor, alerta, `{"other_connection_id"}`) na nova; heartbeats seguintes não repetem; a volta da antiga depois de 15 s com a nova dando sinal gera outro, na antiga; com a antiga sem sinal, o pedido não alerta e a volta dela alerta; pendente em dois computadores não alerta. **CA-08:** PASS — a conexão que aguarda não gera `participant_disconnected`; terceiro computador encerra a que aguardava (heartbeat dela `409`); volta ao computador em uso devolve a mesma conexão e encerra a que aguardava, com um só `windows_user_mismatch`; `leave` grava `participant_left` na ativa e encerra as duas. **CA-09:** PASS — exemplo da T05 removido, Modulith e matriz verdes, `openapi.json` regenerado. Uma mutação manual (desligar a detecção da volta no heartbeat) fez os dois testes do CT-052 falharem, e o código foi restaurado. |
| Evidências disponíveis | Saída local de `./mvnw clean verify` e relatórios em `application/target/surefire-reports` (não versionados). Diferença do `openapi.json`: `Connection.awaiting_authorization` (booleano, obrigatório); sai o `409` de `POST /enrollments`; descrições do ingresso (aprovada no mesmo computador e pedido de troca; `201` com o estado visto pela conexão), do heartbeat (conexão que aguarda recebe `pending` sem credenciais; `409` também na troca autorizada), da rota `authorize` (sem "Proposta"; `404` e `409` da seção 7.5), de `swap_authorized_by` e do `403` do lote. Nenhuma rota, enum ou schema saiu. |
| Defeitos encontrados | Nenhum defeito aberto. Na implementação apareceu que a regra antiga de "conexão substituída" (encerrada e não a mais recente) deixaria a conexão que aguardava, encerrada pela volta ao computador em uso, ainda respondendo `200`; a regra passou a ser "encerrada e há outra aberta ou mais recente" (`ConnectionHistory.isReplaced`), que mantém o comportamento da T15 para recusa, saída e fim. |
| Limitações | Sem cliente real (T24): "cliente real reiniciado e em dois computadores" não foi verificado; o teste faz o papel dos clientes. A volta "sem código" depende de o cliente guardar o `connection_id` (Q-12, T24/T32). Dois heartbeats que voltam ao mesmo tempo nas duas conexões podem não gerar o `simultaneous_connection` (seção 7.7); não há teste de concorrência. `requested_at` da listagem passa a ser o ingresso da conexão mais recente, inclusive a do pedido de troca (regra da SPEC-013, Q-10). Sem teste manual contra o Compose. SSE da troca (T21), tela da dashboard (T26) e recusa da troca seguem fora do escopo. As PD e as Propostas ainda precisam entrar no `decisoes.md` e no contrato de eventos do argos-infra. Commit, PR, CI e revisão pendentes. |

## 13. Definition of Done

- [x] Escopo implementado sem alterações fora da issue.
- [x] Todos os CA verificáveis atendidos.
- [x] Testes aplicáveis executados e registrados com evidência.
- [x] Rastreabilidade, documentação e decisões pendentes atualizadas.
- [x] Compatibilidade, segurança e privacidade revisadas.
- [ ] Revisão e aprovação da equipe registradas.

## 14. Referências

- Issue #28 (T54).
- `argos-infra/docs/project` (`de20753`): `decisoes.md` (`API-Q-04`, `013-Q-06`, `013-Q-16`,
  `PT-PD-01`, `PT-PD-05`, `PT-PD-06`, `015-P-01`, `015-Q-01`, `API-Q-10`),
  `contratos/eventos-e-integridade.md`, `glossario.md`, `modelo-de-dados/der-rev3.dbml`,
  `requisitos/requisitos.md` (RF-22, RF-23, RF-34, RN-19, RN-22), `testes/plano-de-testes.md`
  (5.6).
- SPEC-006 (rota 22, Q-04), SPEC-007 (matriz), SPEC-013 (seção 7.3, Q-06), SPEC-014 (seções 7.2 e
  7.6, Q-05, Q-10, Q-14), SPEC-015 (`015-Q-01`, `015-P-01`).
