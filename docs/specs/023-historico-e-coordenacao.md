# SPEC-023 — T28 · Histórico e coordenação

## Metadados

| Campo | Valor |
| --- | --- |
| Identificador da spec | 023 (número da issue, como a 027 e a 028) |
| Issue | #23 — T28 · Histórico e coordenação |
| Link da issue | https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/23 |
| Status | EM REVISÃO (PR #53 para `develop`, aberto em 07/12; `./mvnw clean verify` local verde com 978 testes; teste manual 118/118; PD P-01 a P-04 pela opção (a) e Propostas Q-01 a Q-14 aprovadas em 07/12; CI e revisão pendentes) |
| Versão da especificação | 1.1.0 (1.0.0 aprovada em 07/12; a 1.1.0 registra a implementação) |
| Responsável | @Nathan1227n |
| Sprint | Sprint 8 · 05/12 |
| Estimativa | 3 SP · Média · Backend |
| Dependências | #7 (T07, integrada: papéis, matriz de rotas `SESSION_READ`/`SESSION_CONDUCT`/`COORDINATION` e a porta `SessionOwnerLookup`); usadas e já integradas: #11 (T13, sessões e `GET /sessions`), #13 (T14, participações), #18 (T21, `GET /sessions/{id}/events`, stream e alerta analisado), #22 (T27, relatórios); #15 (T23, evidências) **aberta** (P-03) |
| Branch | `feat/historico-e-coordenacao`, criada a partir de `origin/develop` (`0507084`) em 07/12, sem upstream |
| Fontes documentais | [`argos-infra/docs/project`](https://github.com/Argos-Exam-Monitor-System/argos-infra/tree/develop/docs/project) no commit `adfb3f2`: `decisoes.md`, `contratos/` (README, identidade), `glossario.md`, `modelo-de-dados/der-rev3.dbml` (DER rev. 3), `requisitos/requisitos.md`, `requisitos/escopo.md` e `testes/plano-de-testes.md` (5.6: tabelas da seção 7, 10, 11 e 13). Locais: SPEC-006 (rota 31, filtros da seção 7.3), SPEC-007 (matriz da seção 7.5), SPEC-011, SPEC-018, SPEC-022 e SPEC-027 (NFR-10 no escopo da auditoria) |

Tudo o que não está na issue, no registro de decisões ou nos documentos oficiais está marcado
como **Proposta** (Q-xx) ou **PD** (P-xx) e listado na seção 11. Em conflito, vale o
`decisoes.md`.

**Aprovação.** Em 07/12/2026 o responsável decidiu as PD P-01 a P-04 pela opção (a) recomendada
e aprovou as Propostas Q-01 a Q-14. As Propostas continuam marcadas no texto porque ainda não
entraram no registro de decisões do argos-infra; valem para esta implementação.

## 1. Contexto

O coordenador é um professor com papel de supervisão, atribuído pelo administrador; consulta
todas as sessões sem conduzi-las (glossário, RN-23). O professor acessa somente as próprias
sessões, inclusive no histórico (RN-11, RF-48); o coordenador acompanha em modo consulta as
sessões em andamento e consulta o histórico, os relatórios e as evidências de todas as sessões,
sem conduzi-las nem alterar os registros históricos (RF-49, RN-12, `PT-PD-11`).

Estado do `develop` (`0507084`):

- **Matriz de acesso (T07, SPEC-007, seção 7.5).** As leituras de recurso de sessão
  (`GET /sessions/{id}`, `/participations`, `/events`, `/stream`, `/reports`, `GET /reports/{id}`,
  download e `GET /evidence/{id}/content`) usam `SESSION_READ`: professor dono ou qualquer
  coordenador. As operações de condução (preset, código, início, fim, horário-limite, aprovar,
  recusar, autorizar troca, marcar alerta) usam `SESSION_CONDUCT`: só o professor dono, também
  para o coordenador. Operação sem linha na matriz cai em `denyAll`.
- **Portas de dono.** Existem para sessão (T13), participação (T14), evento (T21) e relatório
  (T27). **Não existe para evidência** (T23, issue #15 aberta): `GET /evidence/{id}/content` é o
  exemplo fixo da T05 e responde `403` a todos (fail-closed da SPEC-007).
- **Histórico do professor.** `GET /sessions?status=finished` já devolve as sessões finalizadas do
  usuário do token, das mais recentes para as mais antigas (T13). Os dados da sessão já são
  lidos por `GET /sessions/{id}/participations` (T14), `GET /sessions/{id}/events` (T21, com
  `evidence` de cada evento: metadados da `evidence :: api` ou, sem linha em `evidencias`, o
  print declarado como `pending`, `018-Q-10`) e `GET /sessions/{id}/reports` (T27).
- **Visão institucional.** `GET /api/v1/coordination/sessions` é o exemplo fixo da T05 em
  `application/.../contract/coordination/CoordinationController` (`@ExampleContract`, só nos
  profiles `local` e `test`), com a regra `COORDINATION` (papel `coordenador`) e os filtros
  `teacher_id`, `class_group`, `from`, `to` e `status` já publicados no OpenAPI (SPEC-006, seção
  7.3; `from`/`to` como "data de criação da sessão, Proposta").
- **Testes existentes.** Já cobrem a regra de rota com sessões de exemplo ou dados reais:
  `ApiAuthorizationMatrixTest` e `SecurityTestJwtTest` (CT-069, CT-092, CT-093, TRN-11, TRN-12),
  `SessionsApiIntegrationTest` (dono real da sessão), `ParticipationApiIntegrationTest` e
  `ComputerSwitchIntegrationTest` (CT-092), `RealtimeApiIntegrationTest` (CT-093, CT-111) e
  `ReportsApiIntegrationTest` (RPT-006, RPT-007). O NFR-10 tem PASS só no escopo da trilha de
  auditoria (SPEC-027, seção 9); "integral: A EXECUTAR".

## 2. Objetivo

Professor consulta as sessões passadas; coordenação vê todas, sem mudar nada. Concretamente:
trocar o exemplo de `GET /coordination/sessions` pela consulta real, com os filtros por
professor, turma, período e estado, e comprovar com testes de integração (Testcontainers),
com professor A, professor B e coordenador, que o histórico de uma sessão finalizada fica
disponível ao dono e ao coordenador, negado a outro professor, e que nenhuma tentativa de
escrita fora da permissão altera o histórico ou a condução.

## 3. Escopo

- `GET /api/v1/coordination/sessions` real, no módulo `sessions` (P-01), no lugar do exemplo da
  T05: todas as sessões de todos os professores, inclusive em andamento, com filtros
  `teacher_id`, `class_group`, `from`/`to` (P-02) e `status`, paginação e ordem (Q-01 a Q-07).
- Histórico do professor pelas rotas existentes, sem rota nova (Q-08), validado de ponta a ponta.
- Modo consulta do coordenador: leitura de todas as sessões, inclusive ao vivo; nenhuma escrita
  aceita em sessão de outro professor além do pedido de relatório já decidido (Q-09, Q-10).
- Integridade histórica (NFR-10) do histórico da sessão pela API, no escopo da P-04.
- Testes de integração para CT-066, CT-067, CT-068, CT-069, NFR-10, TRN-11 e TRN-12.
- OpenAPI regenerado (só descrições), documentação de módulos e índice das specs.

## 4. Fora do escopo

- Trilha de auditoria (T52, SPEC-027) e tela da dashboard (T30), conforme a issue.
- Conteúdo da evidência (`GET /evidence/{id}/content`), porta de dono da evidência, EVD-008 e
  EVD-009: T23 (P-03).
- Download do PDF no teste do histórico: já coberto pela T27 (CT-064, CT-065); aqui o relatório
  entra pela lista e pelo estado (Q-12).
- Acompanhamento ao vivo pelo stream (CT-111): entregue e testado pela T21; aqui só a listagem
  das sessões em andamento pela coordenação (Q-07).
- Filtros novos em `GET /sessions` (do professor): a issue não pede (Q-08).
- Papel de coordenador atribuído e retirado no Keycloak (CT-070): não está na lista da issue; a
  regra de rota já é testada (professor recebe `403`).
- Proteção contra acesso administrativo direto ao banco (SQL) e a imutabilidade no MinIO
  (NFR-25, EVD-017, `INF-I6`): P-04.

## 5. Rastreabilidade

| Tipo | Identificadores | Fonte/observação |
| --- | --- | --- |
| Requisitos funcionais | RF-48 (histórico do professor), RF-49 (coordenador: todas as sessões, modo consulta), RF-43 e RF-45/RF-46 (evidências e relatórios no histórico, já entregues pelas tarefas donas) | `requisitos.md` |
| Requisitos não funcionais | RNF-02 (acesso por perfil), RNF-10 (registros históricos protegidos contra alteração não autorizada e disponíveis para auditoria) | `requisitos.md` |
| Regras de negócio | RN-11, RN-12, RN-23 | `requisitos.md` |
| Decisões | `PT-PD-11`, `018-P-02`/`018-Q-07` (eventos para o dono e o coordenador; afeta T28), `018-Q-04`/`018-Q-11`, `022-Q-01`/`022-Q-02`, `022-Q-04`/`022-Q-05`, `028-Q-03`, `018-Q-10` | `decisoes.md` (`adfb3f2`) |
| Contratos | Identidade (papéis; coordenador herda o professor); OpenAPI (rota 31 da SPEC-006 e o esquema `Session`) | `contratos/identidade.md`; `docs/openapi/openapi.json` |
| Casos de uso | Consultar Histórico das Próprias Sessões; Consultar Histórico de Todas as Sessões | Plano 5.6, tabela da seção 4 |
| Casos de teste | CT-066, CT-067, CT-068, CT-069, NFR-10, TRN-11, TRN-12 | Issue #23; Plano 5.6 |
| Casos relacionados | CT-092, CT-093, CT-111 (regressão, já cobertos), RPT-006, RPT-007, EVD-008, EVD-009 (T23), DER-012 (FK sem cascata, já coberto) | Plano 5.6 |

Casos oficiais (Plano 5.6):

| Caso | Cenário | Resultado esperado |
| --- | --- | --- |
| CT-066 | Professor consulta sessão própria finalizada | Eventos, alertas, evidências e relatórios disponíveis. |
| CT-067 | Coordenador consulta sessão do professor A | Acesso permitido em modo consulta. |
| CT-068 | Coordenador tenta alterar registro histórico | Operação indisponível ou recusada. |
| CT-069 | Professor B acessa sessão, evidência ou relatório de A | Acesso negado. |
| NFR-10 | Tentativa de alteração não autorizada | Alteração impedida e consulta preservada. (Prioridade Alta\*: depende de decisão da equipe.) |
| TRN-11 | Professor e coordenador consultam sessão de outro professor | Professor recebe acesso negado; coordenador acessa em modo consulta. |
| TRN-12 | Coordenador tenta alterar registro ou conduzir sessão de outro professor | Registros inalterados e operações de condução negadas (CT-092, CT-093). |

## 6. Regras de negócio

| Regra | Origem |
| --- | --- |
| O professor acessa somente as sessões sob sua responsabilidade, inclusive no histórico. | RN-11; RF-48; escopo 5.2 |
| O coordenador mantém todas as funções do professor (nas próprias sessões). | RN-23; contrato de identidade |
| O coordenador acompanha em modo consulta as sessões em andamento e consulta sessões, eventos, alertas, evidências e relatórios de todas as sessões. | RF-49; RN-11; `PT-PD-11` |
| A consulta do coordenador não altera a responsabilidade do professor nem autoriza a modificação dos registros históricos. | RN-12; RF-49 |
| O coordenador não conduz sessão de outro professor: aprovar, recusar, autorizar troca, código, horário-limite, início, fim e marcação de alerta negados. | RN-12; CT-092; CT-093; `018-Q-04`; `028-Q-03` |
| O coordenador pode pedir relatório de qualquer sessão. | RF-45; RF-46; `022-Q-01` |
| O sistema mantém o histórico das sessões finalizadas com eventos, alertas, evidências e relatórios. | RF-48 |
| Registros históricos ficam protegidos contra alteração não autorizada e disponíveis para consulta conforme as permissões. | RNF-10 |
| Registros históricos não são excluídos em cascata. | DER-012 |

## 7. Requisitos técnicos

### 7.1 Módulo da rota (P-01)

- **PD P-01 (onde fica `GET /coordination/sessions`):**
  - **(a) Recomendada — módulo `sessions`:** a consulta é sobre sessões, e `sessions` já tem o
    `Session` do contrato, a página, o carregamento do professor (`SessionDetailsLoader`) e o
    repositório. Controller novo `CoordinationController` em `sessions/http/controllers`, caso
    de uso `ListAllSessionsUseCase` e um método novo em `SessionStore`. Sem aresta nova na
    matriz e sem módulo novo.
  - (b) Módulo novo `coordination`: AGENTS.md proíbe módulo sem necessidade autorizada, e ele
    só repassaria a consulta a `sessions :: api`.
- Em `application` saem o exemplo `contract/coordination/CoordinationController` e o DTO de
  exemplo `contract/session/SessionDtos`, que só ele usa. A regra `COORDINATION` da matriz não
  muda.

### 7.2 `GET /api/v1/coordination/sessions`

Só o papel `coordenador` (regra `COORDINATION`, SPEC-007): professor e participante recebem
`403`; sem token, `401`. Resposta `200` com a página do esquema `Session`, o mesmo de
`GET /sessions` (com `teacher` `{id, name}`), sem o código em texto.

| Item | Regra | Estado |
| --- | --- | --- |
| Conjunto | Todas as sessões, de todos os professores, inclusive as do próprio coordenador e as em andamento. | Issue; RF-49 |
| `teacher_id` | Id do usuário professor (`Usuarios.id`, o `teacher.id` da resposta). Id que não é professor de nenhuma sessão: página vazia, sem `404`/`422`. UUID inválido: `400`. | **Proposta Q-01** |
| `class_group` | Igualdade sem diferenciar maiúsculas e minúsculas, depois de tirar os espaços das pontas dos dois lados; não é busca por trecho. Vazio ou só espaços: sem filtro. Mais de 100 caracteres: `400` (já publicado, SPEC-007). | **Proposta Q-02** |
| `from`, `to` | Data-hora ISO-8601 (já publicado). Sentido do período: P-02. Intervalo semiaberto: `from` ≤ data < `to`; cada um opcional. | **PD P-02**; **Proposta Q-03** |
| `from` > `to` | `400`, com erro no campo `to`. `from` = `to` devolve página vazia. | **Proposta Q-04** |
| `status` | `created`, `in_progress` ou `finished`; outro valor: `400`. | Issue; enum já publicado |
| Combinação | Os filtros se somam (E). | **Proposta Q-05** |
| Paginação | `page` ≥ 0 (padrão 0), `size` de 1 a 200 (padrão 50); fora disso, `400`; página além do fim: `items` vazio com `total_items` real. Igual a `GET /sessions` (SPEC-006, seção 7.3). | **Proposta Q-06** (a paginação da SPEC-006 ainda é Proposta) |
| Ordem | Da mais recente para a mais antiga por `created_at`, desempate por `id` decrescente, como `GET /sessions`. | **Proposta Q-07** |

O coordenador acompanha as sessões em andamento com `status=in_progress` e abre cada uma pelas
rotas de leitura e pelo stream (T21, CT-111), que já o aceitam.

**PD P-02 (sentido de "período"):** a issue pede o filtro por período sem dizer de qual data.

- **(a) Recomendada — data de criação (`criado_em`):** é o que o OpenAPI já publica (como
  Proposta), existe em toda sessão, inclusive a que nunca começou, e não muda depois.
- (b) Intervalo de realização (`iniciado_em` a `finalizado_em`, ou agora se em andamento) que
  cruza `[from, to)`: mais fiel a "quando a prova aconteceu", mas exclui a sessão que nunca
  começou e muda a descrição publicada.

### 7.3 Histórico do professor (Q-08)

**Proposta Q-08:** sem rota nova. O histórico do professor é `GET /sessions?status=finished`
(sessões finalizadas do usuário do token), e cada sessão é lida por `GET /sessions/{id}`,
`GET /sessions/{id}/participations`, `GET /sessions/{id}/events` (eventos e alertas, com o filtro
`classification`, e os metadados da evidência de cada evento) e `GET /sessions/{id}/reports` /
`GET /reports/{id}` / download. Todas já existem com a regra `SESSION_READ`. A T28 só as valida
juntas numa sessão finalizada (CT-066). `GET /sessions` continua só com o filtro `status`.

### 7.4 Modo consulta e escrita (Q-09, Q-10)

**Proposta Q-09 (o que é "nenhuma escrita é aceita"):** numa sessão de outro professor, o
coordenador só lê. Todas as rotas `SESSION_CONDUCT` respondem `403` a ele, sem alterar nada:
`PATCH /sessions/{id}`, `POST /sessions/{id}/code`, `/start`, `/end`,
`PATCH /sessions/{id}/deadline`, `POST /participations/{id}/approve`, `/reject`,
`POST /participations/{id}/connections/{connectionId}/authorize` e `POST /events/{id}/reviewed`.
A única operação que ele faz numa sessão de outro professor é **pedir relatório**
(`POST /sessions/{id}/reports`), já decidida (`022-Q-01`, RF-45, RF-46): cria um relatório novo e
não altera registro existente. Nas próprias sessões o coordenador age como professor (RN-23).
Nada disso muda a matriz; a T28 só testa com dados reais.

**Proposta Q-10 (alteração de registro histórico, CT-068):** não há rota de alteração nem de
exclusão de sessão, participação, conexão, evento ou relatório. `PUT`, `PATCH` e `DELETE` nesses
recursos (sem linha na matriz) caem no `denyAll` e respondem `403` a qualquer usuário autenticado,
inclusive o coordenador. Para o CT-068 valem as duas formas: "indisponível" (sem rota) e
"recusada" (condução negada, Q-09).

### 7.5 Integridade histórica (NFR-10, P-04)

**PD P-04 (alcance do NFR-10 nesta tarefa):**

- **(a) Recomendada — pela API, sem migration:** numa sessão finalizada do professor A com
  participações, conexões, eventos (registros e alertas, do cliente e do servidor), evidência e
  relatório, o teste guarda o JSON de `GET /sessions/{id}`, `/participations`, `/events` e
  `/reports` (como dono e como coordenador) e uma impressão das linhas da sessão no banco; tenta
  as alterações não autorizadas (Q-09, Q-10) como coordenador, professor B e participante, e as
  operações de condução do próprio dono na sessão finalizada (`409`, regra da T13/T14/T54);
  depois compara os JSON e a impressão do banco, que devem ser iguais. A exclusão em cascata já
  é recusada pelo banco (DER-012, `PostgreSQLDerConstraintsTest`). Fica registrado que o acesso
  administrativo direto ao banco e a retenção do MinIO (NFR-25, `INF-I6`) estão fora.
- (b) (a) mais uma migration V7 com gatilhos no PostgreSQL que recusem `DELETE` e `UPDATE` de
  colunas imutáveis em `eventos`, `participacoes`, `conexoes` e `sessoes_avaliacao` de sessões
  finalizadas. Defesa em profundidade, mas exige listar as atualizações legítimas que continuam
  depois do fim (alerta analisado, `018-Q-11`; estado da evidência, T23; relatório, T27; tarefas
  agendadas, T29), com risco de quebrar tarefas em andamento; não está na issue.

**Proposta Q-11 (impressão do banco):** contagem e `md5` das linhas, em ordem de `id`, de
`sessoes_avaliacao`, `participacoes`, `conexoes`, `eventos`, `evidencias` e `relatorios` da
sessão, lidas por SQL no teste. Só dados sintéticos.

Ressalva de leitura: marcar um alerta como analisado continua valendo depois do fim, só para o
professor dono (`018-Q-11`); é alteração autorizada e não entra nas tentativas do NFR-10.

### 7.6 Evidências no histórico (P-03)

A T23 (issue #15) está aberta: não há porta de dono para evidência, e o conteúdo
(`GET /evidence/{id}/content`) é exemplo e responde `403` a todos.

- **PD P-03:**
  - **(a) Recomendada — metadados agora, conteúdo na T23:** no CT-066 e no CT-067 a evidência é
    comprovada pelos metadados no `evidence` do evento (`id`, `status`, `sha256`), com uma linha
    sintética em `evidencias` gravada por SQL no teste (como o `TestStorage`/fixtures da T27); no
    CT-069 o professor B recebe `403` em `/events` (que traz a evidência) e em
    `GET /evidence/{id}/content`. O registro da spec e o relatório para a T42 dizem que o
    conteúdo da evidência e EVD-008/EVD-009 dependem da T23, e o `403` do conteúdo hoje vem do
    fail-closed, não da regra de dono.
  - (b) A T28 implementa a porta `SessionOwnerLookup(EVIDENCE)` no módulo `evidence`: sobrepõe a
    T23, que é de outro responsável e ainda não tem spec aqui.
  - (c) Não marcar CT-066 e CT-069 até a T23 integrar.

### 7.7 Relatórios no histórico (Q-12)

**Proposta Q-12:** no CT-066 o relatório entra por `POST /sessions/{id}/reports` do dono
(depois do fim, como permite a `022-Q-01`), com o publicador do broker substituído por mock no
teste (o ouvinte `reports.request-publisher`, como nos testes sem broker da T27); o estado
`ready` é gravado por SQL com chave, SHA-256 e páginas sintéticos. O histórico confere a lista e
`GET /reports/{id}`; o download (MinIO) não é repetido.

### 7.8 Persistência e consulta (Q-13)

**Proposta Q-13:** sem migration. A consulta usa critérios opcionais do JPA (Specification ou
Criteria) sobre `sessoes_avaliacao`, para não depender da inferência de tipo do PostgreSQL em
parâmetros nulos; sem índice novo, porque o volume da entrega é pequeno (sessões de laboratório).

### 7.9 Contrato e compatibilidade (Q-14)

- O caminho, os parâmetros e o esquema de `GET /coordination/sessions` não mudam. Muda o
  comportamento fora dos profiles `local` e `test`: a rota passa a existir (antes, `404`, por ser
  exemplo).
- **Proposta Q-14:** as descrições do OpenAPI passam a dizer o que foi decidido (período pela
  data de criação, igualdade da turma, intervalo semiaberto) e a de `GET /sessions` deixa de
  chamar a coordenação de "(Proposta)". `openapi.json` regenerado e conferido com `jq`: só
  descrições.
- Os testes que tratam a rota como exemplo (`OutsideLocalProfileTest`,
  `ApiAuthorizationMatrixTest`, `ContractCollectionSnapshotsTest`, se aplicável) passam a usar
  a rota real.

### 7.10 Segurança e privacidade

- Nenhuma rota nova de escrita; a matriz da SPEC-007 não muda.
- A resposta não traz o código em texto (o `Session` não tem o campo) nem dados do participante.
- Testes só com usuários e dados sintéticos (`professor-a`, `professor-b`, `coordenador`,
  participantes fictícios, matrículas e hashes inventados).

## 8. Critérios de aceitação

- **CA-01 — Coordenação lista tudo:** dado sessões dos professores A e B e do coordenador, em
  estados diferentes, quando o coordenador chama `GET /coordination/sessions` sem filtros, então
  recebe `200` com todas, na ordem da Q-07.
- **CA-02 — Filtros:** dado o mesmo conjunto, quando o coordenador filtra por `teacher_id`,
  `class_group`, `from`/`to`, `status` e combinações, então recebe só as sessões que atendem a
  todos (Q-01 a Q-05).
- **CA-03 — Parâmetros inválidos:** `size` fora de 1..200, `page` negativo, `status`
  desconhecido, UUID inválido, `class_group` acima de 100 e `from` > `to` respondem `400`
  (Q-04, Q-06).
- **CA-04 — Só coordenador:** professor A, professor B e participante recebem `403`; sem token,
  `401` (TRN-11).
- **CA-05 — Histórico do professor (CT-066):** dado uma sessão do professor A finalizada com
  participação, eventos (registro e alerta), evidência e relatório, quando A lista
  `GET /sessions?status=finished` e lê a sessão, as participações, os eventos (filtro `alert`) e os
  relatórios, então todos respondem `200` com os dados gravados.
- **CA-06 — Coordenador consulta (CT-067, TRN-11):** o coordenador encontra a sessão de A em
  `GET /coordination/sessions` e lê as mesmas rotas com `200` e o mesmo conteúdo do dono; também
  uma sessão de A em andamento.
- **CA-07 — Professor B negado (CT-069, TRN-11):** B recebe `403` em `GET /sessions/{id}`,
  `/participations`, `/events`, `/reports`, `GET /reports/{id}`, download e
  `GET /evidence/{id}/content` da sessão de A, e a sessão de A não aparece em `GET /sessions`
  de B.
- **CA-08 — Sem escrita do coordenador (CT-068, TRN-12):** nas sessões de A (finalizada e em
  andamento), as operações da Q-09 respondem `403` ao coordenador e as da Q-10, `403`; o estado
  da sessão, das participações, das conexões e dos alertas não muda.
- **CA-09 — Integridade histórica (NFR-10):** depois das tentativas da P-04, os JSON das
  consultas e a impressão do banco (Q-11) são iguais aos de antes.

## 9. Estratégia de testes

| Camada/tipo | Cenário | Caso oficial | Prioridade | Estado |
| --- | --- | --- | --- | --- |
| Integração (PostgreSQL, Testcontainers) | Listagem da coordenação: conjunto, filtros, combinação, ordem, paginação | CT-067 (parte), TRN-11 | Essencial | PASS |
| Integração | Parâmetros inválidos e acesso por papel em `/coordination/sessions` | TRN-11 | Essencial | PASS |
| Integração | Histórico completo de sessão finalizada do professor A | CT-066 | Essencial | PASS |
| Integração | Coordenador lê sessão finalizada e em andamento de A | CT-067, TRN-11 | Essencial | PASS |
| Negativo/segurança | Professor B em todas as leituras da sessão de A | CT-069, TRN-11 | Essencial | PASS |
| Negativo/segurança | Coordenador tenta alterar e conduzir a sessão de A | CT-068, TRN-12 | Essencial | PASS |
| Integração | Fotografia antes/depois das consultas e do banco | NFR-10 | Essencial | PASS |
| Contrato | `openapi.json` regenerado: só descrições | — | Importante | PASS |
| Regressão | `./mvnw clean verify` (CT-092, CT-093, CT-111, RPT-006, RPT-007 e a matriz continuam verdes) | — | Essencial | PASS |

Arquivo de teste proposto: `application/src/test/java/br/edu/argos/sessions/HistoryAndCoordinationIntegrationTest.java`,
no padrão de `SessionsApiIntegrationTest` e `RealtimeApiIntegrationTest` (PostgreSQL real, tokens
de teste de `professor-a`, `professor-b`, `coordenador` e participante). Os eventos do cliente
entram pelo fluxo real quando o broker de teste já estiver disponível na classe, ou por SQL
sintético, a decidir na implementação conforme o custo (sem afetar o que se verifica: leitura e
imutabilidade).

## 10. Plano de implementação

- [x] `SessionStore.findAll(filtro, page, size)` e implementação JPA com critérios opcionais (Q-13).
- [x] `ListAllSessionsUseCase` e `CoordinationController` em `sessions` (P-01), com validação de
      `from`/`to` (Q-04) e descrições do contrato (Q-14).
- [x] Remover o exemplo `contract/coordination/CoordinationController` e `contract/session/SessionDtos`.
- [x] Ajustar testes que tratam a rota como exemplo.
- [x] `HistoryAndCoordinationIntegrationTest` com CA-01 a CA-09.
- [x] Regenerar e conferir `docs/openapi/openapi.json`.
- [x] Atualizar `docs/architecture/modules.md`, AGENTS.md (responsabilidade de `sessions`), SPEC-006
      (dono do grupo `coordination`) e o índice.
- [x] `./mvnw spotless:apply` e `./mvnw clean verify`; preencher a seção 12.

## 11. Dependências e decisões pendentes

| Item | Tipo | Efeito | Estado |
| --- | --- | --- | --- |
| P-01 | PD | Módulo da rota da coordenação ((a) `sessions`) | PENDENTE |
| P-02 | PD | Sentido do filtro de período ((a) data de criação) | PENDENTE |
| P-03 | PD | Evidências no CT-066/CT-069 com a T23 aberta ((a) metadados agora, conteúdo na T23) | PENDENTE |
| P-04 | PD | Alcance do NFR-10 ((a) pela API, sem migration) | PENDENTE |
| Q-01 a Q-14 | Propostas | Filtros, validação, paginação, ordem, histórico sem rota nova, modo consulta, CT-068, impressão do banco, relatório no teste, consulta sem migration e descrições do OpenAPI | PENDENTE |
| #15 (T23) | Dependência | Conteúdo da evidência e regra de dono da evidência (EVD-008, EVD-009, parte do CT-066 e do CT-069) | ABERTA |
| Marcação dos casos na issue #23 | Ação remota | Só depois de PASS e com autorização | PENDENTE |
| Registro no `decisoes.md` do argos-infra | Documentação | P-02 e Q-01 a Q-07 afetam a T30 (dashboard) | PENDENTE |

## 12. Registro de implementação e validação

| Campo | Registro |
| --- | --- |
| Arquivos modificados | `sessions/`: `ports/SessionFilter` (novo), `ports/SessionStore.findAll`, `usecases/ListAllSessionsUseCase` (novo), `http/controllers/CoordinationController` (novo), `SessionProblems` (`to` antes de `from`), `ContractDocs` (papel `coordenador`), `SessionController` (descrição), `persistence/JpaSessionStore` (critérios opcionais) e `SessaoAvaliacaoRepository` (`JpaSpecificationExecutor`). `application/`: removidos `contract/coordination/CoordinationController` e `contract/session/SessionDtos`. Testes: `HistoryAndCoordinationIntegrationTest` (novo), `ExampleSessions` (mock de `findAll`) e `OutsideLocalProfileTest` (saem os dois casos da rota de exemplo, que deixou de existir; fica `runsWithoutAnyExampleController`). Docs: `openapi.json`, AGENTS.md, README, `docs/architecture/modules.md`, SPEC-006 (seção 7.2), esta spec e o índice |
| Comandos executados | `./mvnw -pl application -am test -Dtest=HistoryAndCoordinationIntegrationTest -Dsurefire.failIfNoSpecifiedTests=false`; `./mvnw -pl application -am test -Dtest=OpenApiDocumentTest -Dsurefire.failIfNoSpecifiedTests=false -Dargos.openapi.update=true`; `jq` comparando o `openapi.json` antes e depois sem `description`/`summary`; `./mvnw spotless:apply`; `./mvnw -B clean verify` |
| Testes executados | `clean verify` em 07/12 (17:14): BUILD SUCCESS em 06:56 min, **978 testes, 0 falhas, 0 erros, 0 ignorados**; Checkstyle 0 violações; SpotBugs 0 ocorrências nos 10 módulos. `HistoryAndCoordinationIntegrationTest`: 5/5; `ApiAuthorizationMatrixTest` 510/510; `SecurityTestJwtTest` 17/17; `OpenApiDocumentTest` 10/10; `ApiErrorHandlingTest` 10/10; `OutsideLocalProfileTest` 1/1 |
| Resultados observados | CT-066 PASS (metadados da evidência; conteúdo na T23, P-03); CT-067 PASS (sessão finalizada e em andamento, mesmo JSON do dono); CT-068 PASS (14 alterações/exclusões sem rota → `403` para coordenador, professor B e dono); CT-069 PASS (professor B `403` em 9 leituras, inclusive stream, download e conteúdo da evidência; a evidência pelo fail-closed, P-03); NFR-10 PASS no escopo da P-04 (respostas do dono e do coordenador e `count`/`md5` de 7 tabelas iguais antes e depois); TRN-11 PASS; TRN-12 PASS (9 operações de condução `403` para coordenador, professor B e participante na sessão finalizada e na em andamento; o dono recebe `409` nas 8 operações de condução da sessão finalizada, sem a marcação de alerta, que vale depois do fim por `018-Q-11`). `openapi.json`: só descrições mudaram |
| Teste manual | 07/12 (17h20): **118/118 PASS** contra a API no profile `local` (jar do `clean verify`, banco `argos` do Compose, Keycloak `argos-dev` e RabbitMQ do argos-infra), com tokens reais por login PKCE de `professor-a`, `professor-b`, `coordenador` (client `argos-dashboard`) e `participante-1` (client `argos-client`). Roteiro em Python no scratchpad, não versionado: sessão do professor A com participação aprovada (usuário do Windows divergente), alerta assinado com print e registro pelo lote real, evidência sintética por SQL (P-03), fim da sessão e relatório pedido (fica `pending`, sem Serviço de Relatórios); sessão em andamento do professor B; sessão do coordenador. Verificado: listagem e filtros da coordenação (Q-01 a Q-07), `400`/`401`/`403`; CT-066 (histórico, alertas do cliente e do servidor, metadados da evidência, registro, relatório); CT-067 (mesmo JSON do dono nas 6 leituras; sessão ao vivo de B e stream `: connected`); CT-069 (9 leituras `403` para o professor B); TRN-12/CT-068 (9 condutas × 3 usuários `403`; 8 escritas sem rota × 3 usuários `403`; 8 condutas do dono `409`; 5 condutas do coordenador na sessão ao vivo `403`); NFR-10 (consultas e `count`/`md5` de 7 tabelas iguais antes e depois). Dados sintéticos ficaram no banco `argos` (grupo `T28M-DF73EF`) |
| Evidências disponíveis | Log local do `clean verify` no scratchpad da sessão (não versionado); relatórios do Surefire em `application/target/surefire-reports` |
| Defeitos encontrados | Nenhum no código. No teste, um usuário do Windows com `\` quebrava o JSON montado pelo apoio `MonitoringApi`; trocado por valor sem barra |
| Limitações | Conteúdo e regra de dono da evidência, EVD-008 e EVD-009: T23 (P-03). NFR-10 só pela API: acesso SQL administrativo e retenção do MinIO fora (P-04). Relatório `ready` gravado por SQL e download não repetido (Q-12). Casos ainda não marcados na issue #23; Propostas a registrar no `decisoes.md` do argos-infra |

### Filtro por nome do professor

`teacher_name` busca por trecho literal do nome cadastrado, sem diferenciar maiúsculas e minúsculas. O limite é de 150 caracteres. Um valor em branco é tratado como filtro ausente. O filtro é combinado com os demais antes da paginação e mantém o parâmetro `teacher_id` disponível.

Validação dos filtros por texto. O comando `mvnw.cmd -pl application -am test -Dtest=OpenApiDocumentTest,AuditIntegrationTest,HistoryAndCoordinationIntegrationTest -Dsurefire.failIfNoSpecifiedTests=false -Dargos.openapi.update=true` regenerou o OpenAPI e passou com 44 testes, incluindo consultas paginadas no PostgreSQL. Em `mvnw.cmd -B clean verify`, os testes de auditoria, coordenação e OpenAPI passaram novamente. A suíte completa executou 994 testes e terminou com duas falhas de hash em arquivos do checkout com finais CRLF e um erro de provisionamento do leitor S3 no Docker Desktop.

## 13. Definition of Done

- [x] Escopo implementado sem alterações fora da issue.
- [x] Todos os CA verificáveis atendidos.
- [x] Testes aplicáveis executados e registrados com evidência.
- [x] Rastreabilidade, documentação e decisões pendentes atualizadas.
- [x] Compatibilidade, segurança e privacidade revisadas.
- [ ] Revisão e aprovação da equipe registradas.
