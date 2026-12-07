# SPEC-022 — T27 · Relatórios na API

## Metadados

| Campo | Valor |
| --- | --- |
| Identificador da spec | 022 |
| Issue | #22 — T27 · Relatórios na API |
| Link da issue | https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/22 |
| Status | EM REVISÃO (implementado em 06/12; `./mvnw clean verify` verde, seção 12; teste manual contra o Compose executado em 06/12; PR #51 aberto para o `develop` e decisões no argos-infra PR #56, aguardando revisão. PD P-02 a P-04 decididas pela opção (a) e Propostas Q-01 a Q-16 aprovadas pelo responsável em 06/12; a P-01 deixou de existir com a integração do PR #49 em 06/12) |
| Versão da especificação | 1.0.0 (aprovada em 06/12; 0.1.0 sobre o `develop` `553db07`; a 0.2.0 passa para `01b0f3b`, com a T21 e a T54 integradas, o PR #10 do argos-report integrado e as decisões `0612-*` do argos-infra) |
| Responsável | @Nathan1227n |
| Sprint | Sprint 8 · 05/12 |
| Estimativa | 3 SP · Média · Backend |
| Dependências | #11 (T13, integrada: sessões); argos-infra#11 (T08, integrada: filas, DLQs e buckets); #16 (T51, integrada: `reports :: api` e rotas internas); #27 (T52, integrada: contrato `RelatorioSolicitado` e ouvinte da auditoria); reserva de geração por `report_id` (V5, integrada, [spec sem número](reserva-geracao-relatorio.md)); #18 (T21, PR #49 integrado em 06/12: stream SSE no `realtime`); #28 (T54, PR #48 integrado em 06/12); argos-report#1 (T48, PR #10 integrado no `main` do argos-report em 06/12: Serviço de Relatórios) |
| Branch | `feat/relatorios-na-api`, a partir de `origin/develop` (`01b0f3b`, depois do merge do #48 e do #49), sem upstream |
| Fontes documentais | [`argos-infra/docs/project`](https://github.com/Argos-Exam-Monitor-System/argos-infra/tree/develop/docs/project) no commit `e06fef7` (com os PRs #45 e #46 integrados): `decisoes.md` (Relatórios, Mensageria, Evidências, Dashboard; inclusive `0612-reservas`, `0612-chaves-internas`, `0612-bucket-temporario` e as `018-*`), `contratos/README.md` (regras comuns das filas), `glossario.md`, `modelo-de-dados/der-rev3.dbml` (tabela `Relatorios`, DER rev. 3), `requisitos/requisitos.md` (RF-45 a RF-49, RNF-02, RNF-16, RNF-35, RN-11), `arquitetura/README.md` e `testes/plano-de-testes.md` (5.6: seções 5.6, 8, 10 e 11). `argos-infra` no mesmo commit: `rabbitmq/definitions.json` (SHA-256 `ebef767a…ff1966b`, igual à cópia dos testes), `rabbitmq/provision.sh`, `minio/policies/api-read.json` e `compose.prod.yaml`. Dos PRs de documentação #45 (T54) e #46 (T21), já integrados, valem para a T27 as decisões `018-P-05`, `018-Q-03`, `018-Q-05` e `018-Q-06`. Locais: SPEC-006 (seções 7.3, 7.4, 7.10 a 7.12), SPEC-007 (seção 7.5), `docs/contracts/messaging.md`, `docs/contracts/application-events.md`, SPEC-016, SPEC-027, [reserva de geração](reserva-geracao-relatorio.md) e a SPEC-018. Lado do Serviço de Relatórios: argos-report `main` (PR #10, `d19a445`), `docs/specs/t48-report-spec.md` |

**Aprovação.** Em 06/12/2026 o responsável decidiu as PD P-02 a P-04 pela opção (a) recomendada e
aprovou as Propostas Q-01 a Q-16.

Tudo o que não está na issue, no registro de decisões ou nos documentos oficiais está marcado
como **Proposta** (Q-xx) ou **PD** (P-xx) e listado na seção 11. Em conflito, vale o
`decisoes.md`. A decisão `B3` (externalizar `RelatorioSolicitado` em `api.relatorios.gerar`) vem
do planejamento do backend e é citada pela issue; não está no `decisoes.md` porque só afeta este
repositório.

## 1. Contexto

O professor pede o relatório geral da sessão ou o individual de uma participação (RF-45, RF-46),
recebe a resposta na hora e acompanha o estado da geração até o PDF ficar pronto (RF-47,
RNF-16). A geração é do Serviço de Relatórios (argos-report, T48, `PL-D1`), que consome
`api.relatorios.gerar`, busca os dados nas rotas internas da API (T51, `BCK-B5`), grava o PDF no
MinIO e informa o andamento em `api.relatorios.concluidos` (`API-Q-03`). O status só anda para
frente e a chave de idempotência da conclusão é `report_id` mais `status` (`API-R-02`). O
coordenador pede e consulta relatórios de qualquer sessão (RF-49, RN-11, CT-085, RPT-006).

Estado atual no `develop` (`01b0f3b`):

- **Rotas:** `application/.../contract/report/ReportController` é o exemplo fixo da T05
  (`@ExampleContract`): devolve sempre o mesmo relatório e um PDF em branco. Os DTOs `ReportRequest`
  e `Report` estão em `ReportDtos`. A matriz da SPEC-007 (`ApiAccessRules`) já tem as quatro rotas
  com `SESSION_READ` (professor dono ou qualquer coordenador): `POST` e `GET
  /api/v1/sessions/{id}/reports` pelo recurso `SESSION`, `GET /api/v1/reports/{id}` e
  `.../download` pelo recurso `REPORT`. Não existe `SessionOwnerLookup` para `REPORT`, então as
  duas últimas respondem `403` a todos (falha fechado, SPEC-007).
- **Módulo `reports`:** tem as consultas da T51 (`ReportDataQueries`) e o contrato
  `RelatorioSolicitado` (`reportId`, `sessionId`, `participationId`, `type`, `requestedBy`,
  `requestedAt`), criado pela T52 só para o ouvinte da auditoria (`audit` grava
  `report.requested`). Não há produtor: o teste ponta a ponta da T52 está BLOCKED pela T27.
- **Banco:** a tabela `relatorios` é da V2 (DER rev. 3), com `ck_relatorios_individual_participacao`
  (DER-011, já testado em `PostgreSQLDerConstraintsTest`). A entidade
  `application/.../persistence/report/Relatorio` e os enums `TipoRelatorio` e
  `StatusGeracaoRelatorio` existem sem uso. A V5 criou `reservas_geracao_relatorio` e as rotas
  internas `/api/v1/internal/reports/{report_id}/generation-reservation/*`, que o Serviço de
  Relatórios usa para coordenar as instâncias. A reserva só aceita relatório `pendente` ou
  `processando` e confere a chave `relatorios/{session_id}/{report_id}.pdf`. A spec da reserva diz
  que "a T27 deve validar o recibo e o conteúdo antes de aplicar a conclusão". A reserva virou
  decisão oficial em 06/12 (`0612-reservas`, que mantém a T27 dona do estado público do pedido; a
  tabela entrou no DER), mas o recibo na mensagem de conclusão não está no registro nem no
  contrato das filas.
- **RabbitMQ (T08):** `argos.api` → `api.relatorios.gerar` e `argos.relatorios` →
  `api.relatorios.concluidos`, filas quorum com `x-delivery-limit: 2` e DLQ. O usuário da API
  escreve só em `argos.api` e lê `api.eventos.processar`, `api.evidencias.recebidas` e
  `api.relatorios.concluidos`. A T20 já configurou o Spring AMQP (confirmação correlacionada,
  `mandatory`, ack manual, `prefetch` 1) e o padrão de testes com o `definitions.json` real
  (`TestBroker`).
- **MinIO (T08):** a política `argos-api-read` dá à API `GetObject` em `argos-relatorios/*`. A API
  ainda não tem cliente S3 nem variáveis do MinIO. O serviço `api` do `compose.prod.yaml` já recebe
  as duas chaves internas (`0612-chaves-internas`), mas não as variáveis do MinIO.
- **SSE:** o stream da T21 está no `develop`, no módulo `realtime` (`DashboardEventListener`,
  `SessionLanes`, `DashboardPublisher`); o schema `ReportMessage` já está em `realtime/http/dto`,
  mas nenhum ouvinte gera a mensagem. A decisão `018-P-05` deixa a mensagem `relatorio` para a
  T27, com o formato da SPEC-006, seção 7.10:
  `{ report_id, session_id, participation_id, type, status, occurred_at }`. O stream continua
  aberto depois de `ended` (`018-Q-03`), então os relatórios pedidos depois do fim chegam à
  dashboard.
- **Serviço de Relatórios (argos-report `main`, PR #10 integrado em 06/12):** publica `processing` ao começar cada
  tentativa, `ready` com `storage_key`, `sha256` e `pages` depois de gravar o PDF em
  `relatorios/{session_id}/{report_id}.pdf`, e `failed` com `error` na última tentativa. As
  mensagens autorizadas pela reserva levam o UUID do recibo no header AMQP `receipt`, que **não
  está** no contrato `messaging.md`; num caminho de falha, o `failed` sai sem recibo.

## 2. Objetivo

Implementar o pedido, o estado e o download dos relatórios na API: `POST
/api/v1/sessions/{id}/reports` responde `202` com o relatório `pending` e publica o pedido em
`api.relatorios.gerar`; a API consome `api.relatorios.concluidos`, anda o estado só para frente
e avisa a dashboard; `GET /api/v1/reports/{id}` mostra o estado; `GET .../download` entrega o PDF
lido do MinIO. Professor dono e coordenador pedem, consultam e baixam; professor de outra sessão
recebe `403`; depois de uma falha, um novo pedido gera outro relatório.

## 3. Escopo

- Rotas reais no módulo `reports` (camadas `http`, `usecases`, `domain`, `persistence`,
  `messaging`, `storage`, `config`), substituindo o exemplo da T05 com os mesmos caminhos e
  schemas:
  - `POST /api/v1/sessions/{id}/reports` (issue);
  - `GET /api/v1/sessions/{id}/reports` (rota **Proposta** da SPEC-006; Q-04);
  - `GET /api/v1/reports/{id}` (issue);
  - `GET /api/v1/reports/{id}/download` (issue).
- `SessionOwnerLookup` do recurso `REPORT` (Q-12).
- Publicação do pedido em `api.relatorios.gerar` a partir de `RelatorioSolicitado`, depois do
  commit e sem bloquear a resposta (P-03).
- Consumo de `api.relatorios.concluidos` (`processing`, `ready`, `failed`), com o status só para
  frente e idempotência por `report_id` mais `status` (`API-R-02`), e conferência do recibo da
  reserva (P-02).
- Evento interno de mudança de estado e mensagem SSE `relatorio` (Q-10).
- Leitura do PDF no MinIO pela API, com o usuário de leitura da T08 (Q-06, Q-07).
- Testes de integração com PostgreSQL, RabbitMQ e MinIO em Testcontainers para os casos da issue,
  e teste manual contra o Compose com o Serviço de Relatórios real (T48).
- Atualização do contrato (`openapi.json`, `messaging.md`, `application-events.md`), da matriz de
  dependências e dos documentos de arquitetura.

## 4. Fora do escopo

- Geração e layout do PDF, conteúdo dos relatórios (CT-086, CT-087), escala do serviço (MQ-013,
  LOAD-007) e recuperação das notificações depois de esgotadas as entregas: T48.
- Tela de relatórios na dashboard: T30.
- Alterações na reserva de geração (V5) e nas rotas internas da T51.
- Leitura do print pela API (`GET /evidence/{id}/content`): T23.
- Variáveis do MinIO no serviço `api` do `compose.prod.yaml`: argos-infra (T34); registrado como
  dependência na seção 11.
- Excluir relatórios ou reprocessar o mesmo `report_id`: um novo pedido gera um relatório novo
  (Q-02). Retenção e Object Lock são do MinIO (`INF-I6`).

## 5. Rastreabilidade

| Tipo | Identificadores aplicáveis | Fonte/observação |
| --- | --- | --- |
| Requisitos funcionais | RF-45, RF-46, RF-47, RF-48, RF-49 | `requisitos.md`; RF-48/RF-49 só pelo acesso a relatórios no histórico |
| Requisitos não funcionais | RNF-02, RNF-16, RNF-17, RNF-35 | RNF-17 (armazenamento) pela referência no banco; RNF-35 pelo lado da API |
| Regras de negócio | RN-11 | Professor só nas próprias sessões; coordenador em todas |
| Decisões | `PL-D1`, `BCK-B5`, `API-Q-02`, `API-Q-03`, `API-R-01`, `API-R-02`, `0312-Q10`, `INF-I5`, `INF-I6`, `MQ-RT-17`, `MQ-RT-18`, `MQ-RT-22`, `0412-espera`, `015-Q-03` (variáveis do RabbitMQ), `018-P-05`, `018-Q-03`, `018-Q-05`, `018-Q-06` | `decisoes.md` (`018-*` no PR #46 do argos-infra) |
| Casos de uso | UC Relatórios ("Solicitar e Consultar Relatórios") | Plano de Testes, seção 5.6 |
| Casos de teste (issue) | CT-063, CT-064, CT-065, CT-085, MQ-006, MQ-012, RPT-005, RPT-006, RPT-007, RPT-008 (API), NFR-16, DER-011 | Plano de Testes 5.6 |
| Casos relacionados fora da issue | RPT-001, RPT-002 (equivalentes a CT-063/CT-064 na suíte de relatórios), RPT-003, RPT-004, RPT-009, MQ-013, CT-086, CT-087 | Ficam com a T48; a T27 registra o que observar no teste manual |

## 6. Regras de negócio

| ID | Regra | Fonte |
| --- | --- | --- |
| R-01 | O professor pede o relatório geral das suas sessões e o individual de cada participação; o coordenador pede os dois em qualquer sessão, ficando como solicitante. | RF-45, RF-46, RN-11, CT-085 |
| R-02 | O pedido responde na hora (`202`) com o id e o estado `pending`; a geração não bloqueia as operações interativas. | RF-47, RNF-16, MQ-006, NFR-16, issue |
| R-03 | O relatório individual exige a participação (`participation_id`), que pertence à sessão. | DER-011, SPEC-006 (`ReportRequest`); pertinência: Q-01 |
| R-04 | Estados `pending`, `processing`, `ready` e `failed`; o status só anda para frente (`pending` → `processing` → `ready` ou `failed`); mensagem que mandaria para trás é ignorada; idempotência por `report_id` mais `status`. | `API-R-02`, `API-Q-03`, CT-065, RPT-005 |
| R-05 | A API grava a referência do PDF (`storage_key`, `sha256`, `pages`) e entrega o arquivo à dashboard; a dashboard não acessa o MinIO. | RNF-17, `arquitetura/README.md`, SPEC-006 |
| R-06 | O token vai só no header `Authorization` também no download. | `API-R-01` |
| R-07 | Professor dono e coordenador consultam e baixam; professor de outra sessão recebe `403`. | RF-49, RNF-02, RN-11, RPT-006, RPT-007, issue |
| R-08 | Depois de uma falha, o relatório pode ser pedido de novo. | issue, RPT-008 ("reprocessamento possível") |
| R-09 | Cada mudança de estado é avisada à dashboard pelo SSE (`relatorio`). | issue, MQ-012, SPEC-006 (7.10), `018-P-05` |
| R-10 | O pedido identifica o participante pelo id da participação. | `API-Q-02` |

## 7. Requisitos técnicos

### 7.1 Módulos e dependências

| Módulo | O que muda |
| --- | --- |
| `reports` | Rotas, casos de uso, entidade e repositório de `relatorios` (Q-11), publicador de `api.relatorios.gerar` (P-03), consumidor de `api.relatorios.concluidos` (7.7), leitor do MinIO (Q-07), `SessionOwnerLookup` do `REPORT` (Q-12) e o evento novo `RelatorioAtualizado` em `reports :: api` (Q-10). Usa `auth :: api` (`UserDirectory`, `SessionOwnerLookup`), `sessions :: api` (`ReportSessionReader` ou `SessionDirectory`) e `participation :: api` (`ReportParticipationReader.findReportParticipation`), todas já permitidas e já declaradas no `pom.xml` pela T51. Bibliotecas novas no módulo, sem starters: `spring-web`, `spring-webmvc`, `spring-data-jpa`, `spring-rabbit`, `spring-jdbc`, `spring-modulith-events-api`, `jakarta.validation-api`, `jackson-annotations`, `jackson-databind`, `swagger-annotations-jakarta`, `slf4j-api` e o `s3` do AWS SDK v2 (Q-07). |
| `realtime` | Ouvintes de `RelatorioSolicitado` e `RelatorioAtualizado` em `DashboardEventListener`, que enviam `relatorio` (schema `ReportMessage` já existente) às inscrições da sessão, no padrão de entrega da T21 (`018-Q-05`). Aresta nova `realtime → reports :: api` (P-04). |
| `application` | Sai o exemplo `contract/report` (controller e DTOs migram para `reports/http`, com os mesmos nomes e exemplos); sai `persistence/report/Relatorio` e os dois enums (Q-11); a reserva (`ReportGenerationReservations`) fica onde está. Configuração do MinIO em `application.yml` (Q-07). Testes de integração. |
| `audit` | Nada: o ouvinte de `RelatorioSolicitado` da T52 passa a receber o evento real. |

O grafo continua acíclico: `reports` não depende de `realtime` nem de `audit`.

### 7.2 Pedido — `POST /api/v1/sessions/{id}/reports`

- Autorização pela matriz da SPEC-007, sem mudança: `SESSION_READ` no recurso `SESSION` (dono ou
  qualquer coordenador); sem token `401`; professor que não é dono `403`; sessão inexistente
  `404` (o handler responde depois que a regra deixa passar).
- Corpo `ReportRequest` (SPEC-006): `type` (`general` ou `individual`), `participation_id`.
- **Proposta Q-01 — validação:** `type` ausente ou inválido `400`; `individual` sem
  `participation_id` `400` com erro no campo `participation_id` (DER-011, na API e no banco);
  `general` com `participation_id` `400` ("não se aplica ao relatório geral"); participação
  inexistente ou de outra sessão `422` com erro no campo `participation_id` ("A participação não
  pertence à sessão.", **Proposta** da SPEC-006). Vale qualquer estado da sessão (criada, em
  andamento, finalizada) e qualquer estado da participação: o PDF retrata o momento da geração.
- **Proposta Q-02:** cada pedido cria um relatório novo, com `report_id` próprio, mesmo havendo
  outro do mesmo tipo pendente, em geração ou pronto. "Pedir de novo depois de falha" é um novo
  `POST`. O solicitante é o `Usuarios.id` do usuário autenticado
  (`UserDirectory.registerCurrentUser()`), também quando é o coordenador (CT-085).
- Na mesma transação: grava `relatorios` (`pendente`, `solicitado_em` = agora) e publica
  `RelatorioSolicitado` (registro de publicações do Modulith; auditoria da T52 e publicação na
  fila, 7.6). Rollback desfaz os dois.
- **Proposta Q-03 — resposta:** `202` com o `Report` (`status: pending`) e o header `Location:
  /api/v1/reports/{id}` (**Proposta** da SPEC-006). A resposta não espera o broker nem o Serviço
  de Relatórios.

### 7.3 Lista — `GET /api/v1/sessions/{id}/reports` (Proposta Q-04)

- Rota **Proposta** da SPEC-006, fora da lista da issue, para a tela da T30 carregar os
  relatórios de uma sessão (inclusive ao reabrir o stream, como em `018-Q-03`).
- `SESSION_READ` no recurso `SESSION`; sessão inexistente `404`.
- Array de `Report` (lista simples, SPEC-006), todos os relatórios da sessão, gerais e
  individuais, do mais novo para o mais antigo (`requested_at` decrescente, depois `id`).

### 7.4 Consulta — `GET /api/v1/reports/{id}`

- `SESSION_READ` no recurso `REPORT` (Q-12): dono e qualquer coordenador (RPT-006); professor de
  outra sessão `403` (RPT-007); relatório inexistente `404`.
- **Proposta Q-05:** corpo `Report` da SPEC-006, sem `storage_key`. Mapeamento dos estados do banco:
  `pendente` → `pending`, `processando` → `processing`, `pronto` → `ready`, `falhou` → `failed`;
  `geral` → `general`. Campos ausentes são omitidos (`non_null`): `processing_started_at` só depois
  de `processing`, `generated_at`, `pages` e `sha256` só em `ready`, `error` só em `failed`.

### 7.5 Download — `GET /api/v1/reports/{id}/download`

- `SESSION_READ` no recurso `REPORT`, como a consulta. Token só no header (`API-R-01`).
- **Proposta Q-06:**
  - relatório que não está `ready`: `409` ("O relatório não está pronto.", **Proposta** da
    SPEC-006);
  - a API lê o objeto `storage_key` no bucket de relatórios, confere o SHA-256 com o gravado no
    banco e só então responde `200` com `Content-Type: application/pdf`, `Content-Length`,
    `Content-Disposition: attachment; filename="relatorio-{id}.pdf"` (**Proposta** da SPEC-006) e
    `Cache-Control: no-store`. O arquivo é lido inteiro na memória, até 50 MB
    (`argos.reports.max-download-size`), para a conferência acontecer antes do primeiro byte;
  - MinIO fora do ar ou sem configuração: `503` com `Retry-After: 10`;
  - objeto ausente, maior que o limite ou com hash diferente: `500` genérico, com log de erro
    (com o `report_id`, sem a chave nem o conteúdo).

### 7.6 Publicação em `api.relatorios.gerar` (PD P-03)

**PD P-03, opção (a) recomendada:** um ouvinte do registro de publicações do Modulith no próprio
`reports` (`@ApplicationModuleListener` de `RelatorioSolicitado`: depois do commit, assíncrono)
publica a mensagem do contrato `messaging.md`:

- exchange `argos.api`, routing key `api.relatorios.gerar`, `mandatory`, confirmação
  correlacionada do broker em até 5 s (como a T20, `015-Q-03`);
- propriedades: `content_type = application/json`, `delivery_mode = 2`, `message_id =
  report_id` (**Proposta** do `messaging.md`);
- corpo em snake_case: `report_id`, `session_id`, `participation_id` (só no individual), `type`
  (`general`/`individual`), `requested_by`, `requested_at`;
- sem confirmação, mensagem devolvida (sem rota) ou broker fora: exceção; a publicação fica
  incompleta no registro e é reenviada (Q-13). O Serviço de Relatórios é idempotente por
  `report_id` (reserva), então um reenvio depois de uma confirmação perdida não gera dois PDFs.

Esse é o "externalizar" da `B3` feito pelo registro (outbox), com a confirmação que o contrato
exige ("publicação com confirmação do broker", `contratos/README.md`). Opção (b): o
externalizador do Modulith (`spring-modulith-events-amqp` com `@Externalized` e mapeamento para a
mensagem do contrato), literal na `B3`. No modo padrão (`module-listener`) da versão 2.1.2 ele
envia com `convertAndSend` e dá a publicação por concluída sem esperar a confirmação (o modo
`outbox`, que espera, exige Namastack ou JobRunr); também descarta os headers configurados, então
não há `message_id`; e troca o conversor do `RabbitTemplate` da aplicação por JSON. Conferido no
código-fonte de `RabbitEventExternalizerConfiguration` 2.1.2.

### 7.7 Consumo de `api.relatorios.concluidos`

**Proposta Q-08 — operação:** contêiner próprio na fila `api.relatorios.concluidos`, ack manual
depois do commit, `prefetch` 1, concorrência 2 (`argos.reports.consumer-concurrency`). Cada
mensagem é uma transação com a linha de `relatorios` travada (`SELECT … FOR UPDATE`), a mesma
trava que a reserva usa.

Mensagem válida: JSON com `report_id` (UUID) e `status` (`processing`, `ready` ou `failed`);
`ready` com `storage_key`, `sha256` (64 hex minúsculos) e `pages` (> 0); `storage_key` igual a
`relatorios/{session_id}/{report_id}.pdf` do relatório (a mesma regra da reserva); `failed` com
`error` opcional. Campos desconhecidos são ignorados.

Transições (`API-R-02`; "estado" é o do banco antes da mensagem):

| Estado \ mensagem | `processing` | `ready` | `failed` |
| --- | --- | --- | --- |
| `pendente` | → `processando` | → `pronto` | → `falhou` |
| `processando` | ignorada (repetição) | → `pronto` | → `falhou` |
| `pronto` | ignorada (para trás) | ignorada (repetição) | ignorada |
| `falhou` | ignorada (para trás) | ignorada | ignorada (repetição) |

- Mensagem ignorada: ack, sem gravar nem avisar a dashboard; log em `debug` com `report_id` e
  `status`. Isso cobre as três tentativas do Serviço de Relatórios, que publicam `processing` a cada
  uma, e a reentrega do `processing` depois do `ready`.
- `ready` e `failed` só são aplicados se passarem pela conferência do recibo (PD P-02).
- Mensagem ilegível, inválida, de `report_id` inexistente ou recusada pela conferência:
  `nack` sem `requeue` (vai direto para `api.relatorios.concluidos.dlq`, como a mensagem ilegível
  da T20), com log de aviso.
- Falha transitória (banco): espera 5 s na 1ª falha e 15 s na 2ª, pelo `x-delivery-count`, e
  `nack` com `requeue`; na 3ª, o broker manda para a DLQ (`0412-espera`, `MQ-RT-18`).

**Proposta Q-09 — o que é gravado:** `processing`: `processamento_iniciado_em` = instante em que a
API aplicou a mensagem. `ready`: `gerado_em` = instante da API, `storage_key`, `sha256` e
`paginas` da mensagem. `failed`: `mensagem_erro` = `error` (cortado em 500 caracteres; ausente vira
"Não foi possível gerar o relatório."). `ready` ou `failed` sem `processing` antes deixam
`processamento_iniciado_em` vazio. A mensagem não tem horário (`0312-Q10`); por isso os horários
são os da API.

**PD P-02 — conferência do recibo da reserva:** a spec da reserva (V5) pede que a T27 valide o
recibo antes de aplicar a conclusão, e o Serviço de Relatórios (PR #10) manda o recibo no header
AMQP `receipt`, que não está no contrato `messaging.md`. Opção (a) recomendada:

- `ready` só é aplicado se o header `receipt` for igual a `reservas_geracao_relatorio.recibo`, a
  conclusão da reserva for `ready` (tem `versao_definitiva`) e `storage_key`, `sha256` e `pages` da
  mensagem forem iguais aos da finalização registrada;
- `failed` com `receipt`: igual ao recibo de uma conclusão `failed` da reserva;
- `failed` sem `receipt`: aceito só se a reserva não tiver finalização nem conclusão (o serviço
  falhou antes de reservar, por exemplo com a T51 fora; é o `ReportStatus.failed(id)` do PR #10);
- o resto vai para a DLQ (7.7). A leitura de `reservas_geracao_relatorio` é só leitura, por JDBC,
  em `reports/persistence`; a tabela continua sendo escrita só pela reserva.
- O header `receipt` entra no `messaging.md` e no `decisoes.md` (revisão do Ayrton e do Murilo).

Opção (b): não conferir; vale só o contrato `messaging.md` e o header é ignorado. Mais simples,
mas um `ready` não autorizado pela reserva (erro do serviço, instância que perdeu a concessão)
seria aceito e passaria a ser o estado final. Opção (c): conferir só o `ready` e aceitar qualquer
`failed` enquanto o relatório não terminou.

### 7.8 Aviso à dashboard (Proposta Q-10, PD P-04)

- **Proposta Q-10:** `reports :: api` ganha `RelatorioAtualizado(reportId, sessionId,
  participationId, type, status, occurredAt)`, publicado na mesma transação de cada transição
  aplicada em 7.7 (`status` em inglês, como no contrato). A criação é avisada pelo próprio
  `RelatorioSolicitado` (`status: pending`). Mensagem ignorada não publica nada.
- O `realtime` envia a mensagem SSE `relatorio` com `data` `{ report_id, session_id,
  participation_id, type, status, occurred_at }` (SPEC-006, 7.10) às inscrições da sessão, depois
  do commit, no padrão da T21 (`018-Q-05`: ouvinte síncrono que agenda o envio para
  `afterCommit`, sem o registro de publicações). `occurred_at` = `requestedAt` na criação e
  `occurredAt` nas transições.
- A antiga PD P-01 (quando a mensagem entra, com o stream ainda no PR #49) deixou de existir: o
  #49 foi integrado em 06/12, e a branch já nasce com o `realtime`. O ouvinte entra nesta tarefa.
- **PD P-04 — aresta `realtime → reports :: api`:** opção (a) recomendada: acrescentar
  `reports :: api` à lista de `realtime` no `package-info` e em `dependencies.md`, sem ADR nova,
  porque a linha de `realtime` já é "APIs dos módulos necessários" e `reports` não depende de
  `realtime` (grafo acíclico). Opção (b): ADR 0003 registrando a ampliação, como a SPEC-018 (P-05,
  opção b) sugeria.

### 7.9 Persistência (Proposta Q-11)

- Sem migration: `relatorios` (V2) já tem as colunas e o check do DER-011; a V5 não muda.
- A entidade `Relatorio` e os enums `TipoRelatorio` e `StatusGeracaoRelatorio` passam de
  `application/.../persistence/report` para `reports/persistence` (hoje não são usados), com as
  transições do 7.7 em métodos da entidade ou do domínio. `ReportGenerationReservations` continua
  em `application`, com JDBC.
- `relatorios` só é escrita pelo `reports` (pedido e consumo) e travada pela reserva.

### 7.10 Configuração (Proposta Q-07)

- Cliente S3: `software.amazon.awssdk:s3` (o mesmo do Serviço de Relatórios), acesso por caminho
  (`path-style`), região fixa `us-east-1`, só `GetObject`.
- Variáveis (nomes do `.env` do argos-infra): `MINIO_ENDPOINT`, `MINIO_API_ACCESS_KEY`,
  `MINIO_API_SECRET_KEY` e `MINIO_REPORTS_BUCKET` (padrão `argos-relatorios`), lidas em
  `argos.reports.storage.*`. Sem elas, a API sobe e só o download responde `503`, como o lote de
  eventos com o broker fora. No profile `local`, os valores vêm do ambiente (o `.env` local),
  nunca de arquivo versionado.
- O serviço `api` do `compose.prod.yaml` precisa receber essas variáveis (argos-infra, T34),
  apontando para `http://minio:9000`.

### 7.11 Segurança e privacidade

- Nenhuma rota nova na matriz da SPEC-007; as quatro linhas já existem.
- O download nunca expõe `storage_key`, URL do MinIO nem URL pré-assinada; o PDF passa pela API
  (RNF-14, `arquitetura/README.md`).
- Logs só com ids e estados; sem token, sem conteúdo do PDF, sem `error` completo em nível acima de
  `debug`.
- Testes só com dados sintéticos: PDFs gerados no teste, usuários e sessões fictícios.

### 7.12 Contrato e OpenAPI

- Os schemas `ReportRequest` e `Report` e os quatro caminhos continuam os da SPEC-006. Mudam só as
  descrições: `422` e `409` deixam de ser Proposta se Q-01 e Q-06 forem aprovadas, `400` do geral
  com participação (Q-01), `503` do download (Q-06) e o header `Location` (Q-03).
- `docs/openapi/openapi.json` é regenerado pelo comando do README.
- `messaging.md`: header `receipt` (P-02), `message_id = report_id` e o comportamento do consumo
  (7.7). `application-events.md`: produtor real de `RelatorioSolicitado` e o evento
  `RelatorioAtualizado`.

## 8. Critérios de aceitação

- **CA-01 — Relatório geral (CT-063, MQ-006):** dado o professor dono de uma sessão, quando pede o
  relatório geral, então recebe `202` com `status: pending`, o relatório fica gravado e a mensagem
  do contrato chega a `api.relatorios.gerar` com `type: general` e sem `participation_id`.
- **CA-02 — Relatório individual (CT-064, MQ-006):** dado uma participação da sessão, quando o dono
  pede o individual, então recebe `202` e a mensagem leva `participation_id`.
- **CA-03 — Individual sem participação (DER-011):** pedido individual sem `participation_id`
  responde `400`; inserção direta no banco continua recusada pelo check.
- **CA-04 — Participação de outra sessão (Q-01):** responde `422` no campo `participation_id`, sem
  gravar nem publicar.
- **CA-05 — Coordenador pede (CT-085):** o coordenador pede geral e individual em sessão do
  professor A e recebe `202`; `requested_by` é o coordenador, no banco, na resposta, na mensagem e
  na auditoria.
- **CA-06 — Estados (CT-065, RPT-005):** com `processing`, `ready` e `failed` publicados em
  `api.relatorios.concluidos`, `GET /reports/{id}` mostra `pending`, `processing` e `ready` (ou
  `failed` com `error`), com os horários e os metadados do PDF.
- **CA-07 — Só para frente (`API-R-02`):** `processing` depois de `ready`, `processing` repetido e
  `ready` depois de `failed` são confirmados e ignorados; o estado não muda e nada é avisado.
- **CA-08 — Conclusão e aviso (MQ-012):** quando chega o `ready` válido, o estado fica `ready` e as
  inscrições do stream da sessão recebem `relatorio` com `status: ready`.
- **CA-09 — Download:** o dono baixa o PDF `ready` (bytes iguais aos do MinIO, `application/pdf`);
  relatório não pronto `409`; hash diferente `500` sem bytes.
- **CA-10 — Coordenador consulta (RPT-006):** o coordenador consulta e baixa relatório de sessão de
  outro professor (`200`).
- **CA-11 — Professor de outra sessão (RPT-007):** recebe `403` em consultar, baixar, listar e
  pedir.
- **CA-12 — Falha e novo pedido (RPT-008, API):** `failed` deixa o relatório `failed` com `error`; um
  novo `POST` cria outro relatório `pending` e outra mensagem.
- **CA-13 — Não bloqueante (NFR-16, Q-15):** com o RabbitMQ parado, o pedido continua respondendo
  `202` em menos de 1 s e as rotas da sessão continuam respondendo; quando o broker volta, o pedido
  chega a `api.relatorios.gerar`.
- **CA-14 — Mensagem inválida:** mensagem ilegível, de relatório inexistente, com `storage_key`
  diferente da esperada ou recusada pela conferência do recibo vai para
  `api.relatorios.concluidos.dlq` sem mudar o estado.
- **CA-15 — Rollback:** se a gravação do pedido falhar, nada é publicado (nem fila, nem auditoria,
  nem SSE).

## 9. Estratégia de testes

**Proposta Q-14:** o profile `test` continua sem broker e sem MinIO (portas como mock, padrão
`WithoutDatabase` da T12 e Q-13 da T20). Os testes de integração usam PostgreSQL, RabbitMQ
(`TestBroker`, cópia byte a byte do `definitions.json`, usuário da API sem `configure`) e MinIO
(`testcontainers-minio`, bucket `argos-relatorios` e usuário com a política `api-read` da T08) em
Testcontainers. O papel do Serviço de Relatórios é feito pelo teste: consome
`api.relatorios.gerar`, grava um PDF sintético no MinIO, registra a reserva pelas rotas internas
reais e publica `processing`, `ready` ou `failed` em `argos.relatorios`. O Serviço de Relatórios
real (`main` do argos-report) entra no teste manual contra o Compose.

| Camada/tipo | Cenário | Caso oficial | Prioridade | Estado |
| --- | --- | --- | --- | --- |
| Unitário | Tabela de transições do 7.7 (todas as combinações) | RPT-005, `API-R-02` | Essencial | PASS (`ReportTest`) |
| Unitário | Validação da mensagem de conclusão (campos, chave, hash) | — | Importante | PASS na integração (`rejectedCompletionsGoToTheDlq`); sem teste unitário separado |
| Integração (PostgreSQL + RabbitMQ) | Pedido geral: `202`, linha `pendente`, mensagem do contrato em `api.relatorios.gerar` | CT-063, MQ-006 | Média | PASS (`ReportsApiIntegrationTest`) |
| Integração | Pedido individual com `participation_id` na mensagem | CT-064, MQ-006 | Média | PASS (`ReportsApiIntegrationTest`) |
| Integração | Coordenador pede geral e individual em sessão de outro professor; solicitante gravado e auditado | CT-085 | Média | PASS (`ReportsApiIntegrationTest`) |
| Integração | `processing` → `ready` e `processing` → `failed`, consultando o estado a cada passo | CT-065, RPT-005 | Média | PASS (`ReportsApiIntegrationTest`) |
| Integração | Reentregas fora de ordem e repetidas ignoradas | `API-R-02` | Essencial | PASS (`ReportsApiIntegrationTest`) |
| Integração (+ MinIO) | `ready` válido: estado, metadados e download dos mesmos bytes | MQ-012 | Média | PASS (`ReportsApiIntegrationTest`) |
| Integração (+ SSE) | Inscrição no stream recebe `relatorio` na criação e em cada transição | MQ-012 | Média | PASS (`ReportsApiIntegrationTest`) |
| Integração | `failed` com `error`, novo pedido gera outro relatório e outra mensagem | RPT-008 (API) | Média | PASS (`ReportsApiIntegrationTest`) |
| Integração | Mensagens inválidas e recibo que não confere vão para a DLQ | — | Importante | PASS (`ReportsApiIntegrationTest`) |
| API/segurança | Dono e coordenador consultam e baixam | RPT-006 | Essencial | PASS (`ReportsApiIntegrationTest`) |
| API/segurança | Professor de outra sessão: `403` em pedir, listar, consultar e baixar; sem token `401` | RPT-007 | Essencial | PASS (`ReportsApiIntegrationTest`; `401` em `ApiAuthorizationMatrixTest`) |
| API/contrato | `400` individual sem participação; check do banco | DER-011 | Essencial | PASS (`ReportsApiIntegrationTest`, `ApiErrorHandlingTest`; check em `PostgreSQLDerConstraintsTest`) |
| API/contrato | `422` participação de outra sessão; `409` download não pronto; `404` inexistentes | — | Importante | PASS (`ReportsApiIntegrationTest`) |
| Resiliência | Broker parado: pedido `202` em menos de 1 s e reenvio depois | NFR-16 | Alta | PASS (`ReportsApiIntegrationTest`) |
| Regressão | `ApplicationModulesTest`, matriz da SPEC-007, auditoria da T52 (agora com produtor real), OpenAPI salvo | — | Essencial | PASS (`ApplicationModulesTest`, `ApiAuthorizationMatrixTest`, `AuditIntegrationTest`, `OpenApiDocumentTest`) |
| Manual (Compose) | Pedido real pela API com o Serviço de Relatórios do `main` do argos-report rodando: `pending` → `processing` → `ready`, download, coordenador, `403`, falha forçada (objeto ausente) e novo pedido | CT-063, CT-064, CT-065, CT-085, MQ-006, MQ-012, RPT-005 a RPT-008 | — | PASS em 06/12 (25/26 verificações; a que falhou é do argos-report, ver seção 12) |

## 10. Plano de implementação

- [x] Mover `Relatorio` e enums para `reports/persistence`; repositório e transições (Q-11).
- [x] `SessionOwnerLookup` do `REPORT` (Q-12).
- [x] Rotas e DTOs em `reports/http`, tirando o exemplo da T05; OpenAPI regenerado.
- [x] Publicador de `api.relatorios.gerar` (P-03) e reenvio das publicações incompletas (Q-13).
- [x] Consumidor de `api.relatorios.concluidos` com conferência do recibo (P-02) e `RelatorioAtualizado`.
- [x] Leitor do MinIO e download (Q-06, Q-07).
- [x] Ouvinte `relatorio` no `realtime` (P-04).
- [x] Testes unitários e de integração da seção 9.
- [x] Documentos: `messaging.md`, `application-events.md`, `dependencies.md`, `modules.md`, README (variáveis).
- [x] `./mvnw spotless:apply` e `./mvnw clean verify`; seção 12.
- [x] Teste manual contra o Compose com o argos-report do `main`.

## 11. Dependências e decisões pendentes

| Item | Tipo | Efeito | Estado |
| --- | --- | --- | --- |
| P-01 · Quando entra a mensagem SSE `relatorio` (7.8) | Decisão (branch; T21) | Dependia do PR #49, que foi integrado em 06/12; a branch nasce do `develop` com o `realtime` e o ouvinte entra nesta tarefa | RESOLVIDA em 06/12 (sem decisão necessária) |
| P-02 · Conferência do recibo da reserva no consumo (7.7) | Decisão (contrato com a T48) | (a) **Recomendada:** `ready` exige header `receipt` igual ao recibo e metadados iguais aos da finalização; `failed` com recibo confere, sem recibo só se a reserva não começou a finalizar; o resto vai para a DLQ; o header entra no `messaging.md`. (b) Não conferir (só o contrato atual). (c) Conferir só o `ready` | DECIDIDA (a) em 06/12 |
| P-03 · Mecanismo da publicação em `api.relatorios.gerar` (7.6) | Decisão (B3 × contrato) | (a) **Recomendada:** ouvinte do registro de publicações no `reports`, com confirmação do broker, `mandatory` e `message_id`. (b) Externalizador do Modulith (`spring-modulith-events-amqp`, `@Externalized`), sem confirmação no modo padrão | DECIDIDA (a) em 06/12 |
| P-04 · Aresta `realtime → reports :: api` (7.8) | Decisão (arquitetura) | (a) **Recomendada:** atualizar `package-info` e `dependencies.md`, sem ADR. (b) ADR 0003 | DECIDIDA (a) em 06/12 |
| Q-01 · Validação do pedido: `400` individual sem participação e geral com participação; `422` participação inexistente ou de outra sessão; qualquer estado da sessão e da participação (7.2) | Proposta | Erros visíveis à T30 | APROVADA em 06/12 |
| Q-02 · Cada `POST` cria um relatório novo, sem reaproveitar pendentes; solicitante = usuário autenticado (7.2) | Proposta | "Pedir de novo depois de falha" é um novo pedido | APROVADA em 06/12 |
| Q-03 · `202` com o `Report` `pending` e `Location: /api/v1/reports/{id}` (7.2) | Proposta | Contrato | APROVADA em 06/12 |
| Q-04 · `GET /sessions/{id}/reports` entra na T27, array do mais novo para o mais antigo (7.3) | Proposta | Tela da T30 | APROVADA em 06/12 |
| Q-05 · Corpo e mapeamento de `GET /reports/{id}` (7.4) | Proposta | Contrato | APROVADA em 06/12 |
| Q-06 · Download: `409` não pronto, conferência do SHA-256 antes de enviar, limite de 50 MB, `503` com MinIO fora, `500` sem bytes para objeto ausente ou hash diferente, headers (7.5) | Proposta | Integridade do PDF entregue | APROVADA em 06/12 |
| Q-07 · AWS SDK v2 `s3`; variáveis `MINIO_ENDPOINT`, `MINIO_API_ACCESS_KEY`, `MINIO_API_SECRET_KEY`, `MINIO_REPORTS_BUCKET`; sem elas a API sobe (7.10) | Proposta | Deploy (T34) precisa das variáveis | APROVADA em 06/12 |
| Q-08 · Consumidor: concorrência 2, `prefetch` 1, trava da linha, ignoradas com ack, inválidas direto para a DLQ, esperas de 5 s e 15 s (7.7) | Proposta | Operação da fila | APROVADA em 06/12 |
| Q-09 · Horários e campos gravados em cada transição (7.7) | Proposta | `processing_started_at`, `generated_at`, `error` | APROVADA em 06/12 |
| Q-10 · Evento `RelatorioAtualizado` em `reports :: api` e mensagem `relatorio` na criação e em cada transição aplicada (7.8) | Proposta | Dashboard (T30) | APROVADA em 06/12 |
| Q-11 · Sem migration; entidade e enums de `relatorios` passam para `reports/persistence`; a reserva fica em `application` (7.9) | Proposta | Organização | APROVADA em 06/12 |
| Q-12 · `SessionOwnerLookup` do `REPORT` no `reports`: relatório → sessão → professor → `identity_subject` | Proposta | Habilita `GET /reports/{id}` e o download | APROVADA em 06/12 |
| Q-13 · Tarefa a cada 30 s reenvia as publicações incompletas do publicador de `RelatorioSolicitado` com mais de 30 s, só dele (filtro por ouvinte), para o pedido não ficar parado se o broker estava fora (só com P-03 a) | Proposta | NFR-16 e RPT-009 | APROVADA em 06/12 |
| Q-14 · Testes: profile `test` sem broker e sem MinIO; integração com PostgreSQL, RabbitMQ e MinIO em Testcontainers, com o teste no papel do Serviço de Relatórios; o serviço real só no teste manual (seção 9) | Proposta | Cobertura dos casos da issue | APROVADA em 06/12 |
| Q-15 · NFR-16 medido assim: com o broker parado, `POST` em menos de 1 s (20 pedidos) e as rotas da sessão respondendo; o pedido sai quando o broker volta (CA-13) | Proposta | Critério objetivo para "não bloqueante" | APROVADA em 06/12 |
| Q-16 · Logs só com ids e estados; `error` completo só em `debug` (7.11) | Proposta | Privacidade | APROVADA em 06/12 |
| PR #49 (T21) e PR #48 (T54) | Dependência | Stream SSE e troca de computador | INTEGRADOS em 06/12 |
| argos-report PR #10 (T48) | Dependência | Serviço real para o teste manual e o "testado contra a peça real"; manda o header `receipt` (P-02) | INTEGRADO no `main` do argos-report em 06/12 |
| argos-infra (T34) | Dependência | Variáveis do MinIO no serviço `api` do `compose.prod.yaml` (Q-07); as chaves internas já estão lá (`0612-chaves-internas`) | ABERTO no argos-infra PR #56 |
| Registro no argos-infra | Documentação | Depois da aprovação: PD e Propostas no `decisoes.md` (prefixo `022`) e o header `receipt` no contrato das filas, com revisão do Murilo e do Ayrton | ABERTO no argos-infra PR #56 (decisões `022-*`; o header `receipt` está no `messaging.md` do backend, que é o contrato das filas); falha do argos-report com o MinIO fora em argos-report#13 |
| T30 (dashboard) | Consumidor | Tela de relatórios, `fetch` com blob no download (`API-R-01`) | Registrado |

## 12. Registro de implementação e validação

Implementado em 06/12/2026 na branch local `feat/relatorios-na-api`, criada do `origin/develop`
`01b0f3b`, sem commit, push nem PR.

| Campo | Registro |
| --- | --- |
| Arquivos modificados | **`reports` (novo código):** `api/RelatorioAtualizado`; `domain` (`Report`, `ReportStatus`, `ReportType`, `PdfFile`, `ReportCompletion` e `exceptions/*`); `ports` (`ReportStore`, `ReportQueue`, `ReportFiles`, `GenerationReceipts`); `persistence` (`entities/Relatorio`, `TipoRelatorio`, `StatusGeracaoRelatorio`, movidos de `application/persistence/report`; `repositories/RelatorioRepository`, `JpaReportStore`, `JdbcGenerationReceipts`); `usecases` (`RequestReportUseCase`, `ListReportsUseCase`, `GetReportUseCase`, `DownloadReportUseCase`, `ApplyReportCompletionUseCase`, `ReportOwners`, `ReportEvents`, `ReportClock`); `messaging` (`RabbitReportQueue`, `ReportRequestPublisher`, `ReportPublicationRetry`, `ReportCompletionListener`, `ReportMessages`, `RetryDelays` copiado de `monitoring`); `storage/S3ReportFiles`; `http` (`controllers/ReportController`, `ReportProblems`, `ContractDocs`; `dto/ReportDtos`, `ParticipationMatchesType`, `SharedSchemas`, `Examples`; `mappers/ReportHttpMapper`); `pom.xml`. **`realtime`:** `DashboardUpdate.ReportUpdate`, ouvintes de `RelatorioSolicitado` e `RelatorioAtualizado` em `DashboardEventListener`, caso `relatorio` em `RealtimeHttpMapper`, `package-info` (`reports :: api`) e `pom.xml`. **`application`:** removidos `contract/report/ReportController` e `ReportDtos`; `application.yml` (`argos.reports.*`). **Pai:** `pom.xml` (BOM do AWS SDK 2.59.16). **Testes:** novos `reports/ReportsApiIntegrationTest`, `reports/MinioDockerfileCopyTest`, `reports/domain/ReportTest`, `support/ExampleReports`, `support/TestStorage` e `resources/minio/Dockerfile` (cópia do argos-infra `efbc9af`); ajustados `ApplicationModulesTest`, `ApiAuthorizationMatrixTest`, `SecurityTestJwtTest`, `SessionOwnershipFailClosedTest`, `ApiErrorHandlingTest`, `ContractValidationTest`, `AuditIntegrationTest`, `ExampleSessionOwners`, `WithoutDatabase` e `TestBroker` (`take(fila, messageId)`). **Docs:** `openapi.json` (regenerado), `messaging.md`, `application-events.md`, `dependencies.md`, `modules.md`, `README.md`, esta spec e o índice. |
| Comandos executados | `./mvnw -B spotless:apply` → BUILD SUCCESS. `./mvnw -B clean verify` → BUILD SUCCESS em 06:36 min (terminou 22:35:16), todos os 11 projetos do reactor com SUCCESS, Spotless, Checkstyle, SpotBugs e JaCoCo incluídos. `./mvnw -pl application -am test -Dtest=OpenApiDocumentTest -Dsurefire.failIfNoSpecifiedTests=false -Dargos.openapi.update=true` para regenerar o `openapi.json`. Execuções parciais com `-Dtest=…` durante o desenvolvimento. |
| Testes executados | 964 testes no `clean verify`: 0 falhas, 0 erros, 0 ignorados. Novos: `ReportsApiIntegrationTest` (8, PostgreSQL 16.6, RabbitMQ 3.13.7 com o `definitions.json` e MinIO `RELEASE.2025-09-06T17-38-46Z` em Testcontainers, 57,5 s), `ReportTest` (16) e `MinioDockerfileCopyTest` (1). Regressão: `ApplicationModulesTest` (2), `ApiAuthorizationMatrixTest` (510), `SecurityTestJwtTest`, `SessionOwnershipFailClosedTest`, `ApiErrorHandlingTest`, `ContractValidationTest`, `AuditIntegrationTest` (29) e `OpenApiDocumentTest` (10). |
| Resultados observados | CA-01, CA-06, CA-08 e CA-09 (`generalReportOfAFinishedSessionGoesThroughEveryState`): `202` em menos de 1 s, `Location`, mensagem em `api.relatorios.gerar` com `message_id` = `report_id`, persistente e JSON do contrato; `pending` → `processing` → `ready` na consulta e no stream, nessa ordem; download com os mesmos bytes, `Content-Length`, `Cache-Control: no-store` e `Content-Disposition`. CA-07: `ready` repetido, `processing` e `failed` depois do `ready` confirmados sem efeito e sem nova mensagem no stream; as demais combinações em `ReportTest`. CA-02, CA-05 e CA-10 (`coordinatorRequestsAndReadsReportsOfAnotherTeachersSession`): `requested_by` = coordenador na resposta, no banco, na mensagem e na auditoria (`report.requested`); lista do mais novo para o mais antigo. CA-11 (`teacherOfAnotherSessionIsDenied`): `403` em pedir, listar, consultar e baixar, sem gravar. CA-12 (`failedReportShowsTheReasonAndCanBeRequestedAgain`): `failed` sem recibo e sem `error` grava o texto padrão; `processing` → `failed` com recibo grava o motivo; motivo de 600 caracteres truncado em 500; download `409`; novo pedido gera outro id e outra mensagem. CA-03 e CA-04 (`validatesTheRequest`): `400` nos dois sentidos do DER-011, `422` para participação de outra sessão ou inexistente, `404` para sessão e relatório inexistentes, nada gravado. CA-14 (`rejectedCompletionsGoToTheDlq`): `ready` sem recibo, com recibo errado, com chave de outra sessão e com `pages` diferente da finalização, `failed` sem recibo depois da finalização, relatório inexistente, JSON ilegível, `status` desconhecido e `pages` 0 vão para `api.relatorios.concluidos.dlq` sem mudar o estado; o `ready` autorizado é aplicado depois. Download (`downloadChecksTheStoredFile`): objeto ausente, adulterado e acima do limite respondem `500`; MinIO pausado responde `503` com `Retry-After: 10`. CA-13 (`requestsDoNotWaitForTheBroker`): com o RabbitMQ parado, 20 pedidos com `202` em menos de 1 s cada e `GET /sessions/{id}` em menos de 1 s; os 20 chegam a `api.relatorios.gerar` depois que o broker volta, pelo reenvio (Q-13). Logs: só ids, estados e textos fixos; o `error` das mensagens não aparece. |
| Teste manual (Compose) | 06/12/2026, 22:43–23:05. Compose local do argos-infra (PostgreSQL, RabbitMQ, MinIO e Keycloak; o `minio-init` precisou de `mc rb` num bucket antigo sem Object Lock e da imagem cliente reconstruída com `jq`). API desta branch em `127.0.0.1:8080` (profile `local`, MinIO com o usuário `argos-api`, chaves internas geradas na hora) e argos-report `main` `efc14d9` em `127.0.0.1:8090` com `ARGOS_REPORT_CONSUMER_ENABLED=true` e as credenciais de Relatórios. Tokens reais do Keycloak (code + PKCE) de `professor-a`, `professor-b`, `coordenador` e `participante-1`. Scripts fora do repositório. **Roteiro principal, 19/20 PASS:** CT-063/MQ-006 `202` `pending` em 56 ms com `Location`; CT-065/RPT-005 geral passou por `pending` → `processing` → `ready` (1 página), download `200` `application/pdf` de 35121 bytes com o SHA-256 gravado e `Content-Disposition` de anexo; MQ-012 SSE com `pending`, `processing`, `ready`; CT-064/CT-085/RPT-006 coordenador pediu individual e geral, ambos `ready`, baixou o individual, e `requested_by`, `relatorios.solicitado_por_id` e a auditoria `report.requested` apontam o coordenador; RPT-007 professor B `403` em pedir, listar, consultar e baixar; sem token `401`; DER-011 `400` sem `participation_id` e `422` com participação de fora; download de `failed`/não pronto `409`; download com o MinIO parado `503` com `Retry-After: 10`; NFR-16 com o RabbitMQ parado, cinco pedidos em até 19 ms e a sessão respondendo em 7 ms, e os cinco ficaram `ready` quando o broker voltou; lista do coordenador com os 10 relatórios; o stream recebeu `relatorio` para os 10. **A que falhou:** com o MinIO parado, o pedido ficou `pending`: o argos-report falha no `HEAD` do PDF antes de adquirir a reserva, esgota as três entregas (5 s/15 s) e manda a mensagem para `api.relatorios.gerar.dlq` sem publicar `failed` nem gravar reserva. A API se comporta como o contrato prevê (sem conclusão, o estado não muda), mas o relatório fica `pending` sem fim; registrado como observação para a T48. **RPT-008 com falha real, 6/6 PASS:** alerta sintético com print `recebida` cujo JPEG não existe no bucket; o argos-report falhou nas três entregas e publicou `failed` com o recibo da reserva em 20 s (`error` "Não foi possível gerar o relatório.", stream `pending`, `processing`, `failed`, download `409`); com o print marcado `nao_recebida`, o novo pedido teve outro id e chegou a `ready` com download `200`. Banco ao final: 9 `pronto` e 1 `pendente` (o do MinIO parado) na primeira sessão. |
| Evidências disponíveis | `application/target/surefire-reports/` (não versionado), em especial `TEST-br.edu.argos.reports.ReportsApiIntegrationTest.xml`; log do build do MinIO em `application/target/minio/build-server.log`. `git status` mostra o diff completo, sem commit. |
| Defeitos encontrados | Durante a implementação, corrigidos antes do `verify` final: (1) SpotBugs `THROWS_METHOD_THROWS_RUNTIMEEXCEPTION` no publicador (passou a relançar só `IllegalStateException`); (2) `ContractValidationTest` sem o pacote `reports.http`; (3) `AuditIntegrationTest`, sem broker, passou a ver a publicação do novo ouvinte da fila como pendente: o teste troca só a `ReportQueue` por mock; (4) `SessionOwnershipFailClosedTest` esperava o relatório sem dono; (5) a reserva limita o `error` a 500 caracteres, então o truncamento é testado no `failed` sem recibo; (6) o notebook não tem `buildx`, e o build do MinIO deixou de forçar o BuildKit. |
| Limitações | (a) **Desvio da Q-14:** não há imagem pública do MinIO acessível (Docker Hub e quay.io recusaram), então o teste constrói a imagem pelo CLI do Docker a partir da cópia do `minio/Dockerfile` do argos-infra, como a T48, com `--network host`; o primeiro build no CI compila o MinIO e leva alguns minutos. A API lê com o administrador do MinIO, e não com um usuário da política `argos-api-read`, que precisaria do `mc`: a política não é exercitada. (b) No teste manual, a API lê o MinIO com o usuário `argos-api` do `provision.sh` (política exercitada só na leitura do download); o alerta com print do RPT-008 foi inserido direto no banco, porque o Serviço de Evidências não estava no ar. (c) CA-15 (rollback) não tem teste explícito: o pedido grava antes de publicar, na mesma transação, e o registro de publicações é transacional. (d) A validação da mensagem de conclusão é coberta pela integração, sem teste unitário separado. (e) Com o broker fora, cada tentativa de publicação gera um log `ERROR` com stack trace do `SimpleAsyncUncaughtExceptionHandler` do Spring (o Modulith precisa da exceção para manter a publicação incompleta); o log não tem dados pessoais. (f) O aviso do Maven sobre `reports` duplicado no `dependencyManagement` do pom pai já existe no `develop` e não foi alterado. (g) `ContractEnums.ReportStatus` e `ReportType` em `application` ficaram sem uso e não foram removidos. (h) O `openapi.json` mudou só em descrições e no novo `503` do download; o contrato oficial do argos-infra e o `decisoes.md` (prefixo `022`) ainda precisam ser atualizados, e o `compose.prod.yaml` precisa das variáveis do MinIO no serviço `api` (T34). |

## 13. Definition of Done

- [x] Escopo implementado sem alterações fora da issue.
- [ ] Todos os CA verificáveis atendidos.
- [x] Testes aplicáveis executados e registrados com evidência (inclusive o teste manual contra o Compose).
- [ ] Rastreabilidade, documentação e decisões pendentes atualizadas (backend feito; falta o registro no argos-infra).
- [ ] Compatibilidade, segurança e privacidade revisadas.
- [ ] Revisão e aprovação da equipe registradas.
