# SPEC-015 — T23 · Módulo evidence

## Metadados

| Campo | Valor |
| --- | --- |
| Identificador da spec | 015 (T23, issue #15). A T20, issue #17, já usa 015. O índice qualifica as duas entradas pela tarefa e preserva as referências existentes da T20. A identificação definitiva proposta é 029 (§11). |
| Issue | #15 — T23 · Módulo evidence |
| Link da issue | [argos-backend#15](https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/15) |
| Status | EM TESTES (P-01 e P-02 aprovadas em 08/12/2026) |
| Versão da especificação | 0.3.0 |
| Responsável | @vix-git |
| Branch | `feature/modulo-evidence`, base `develop` |
| Dependência obrigatória | [argos-evidence#1 (T22)](https://github.com/Argos-Exam-Monitor-System/argos-evidence/issues/1), integrada ao `develop` |
| Fontes documentais | [Fonte de verdade em argos-infra](https://github.com/Argos-Exam-Monitor-System/argos-infra/tree/409128db43957503b9b6c737915dbba547a8cfe3/docs/project), [Plano de Testes v5.6](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/409128db43957503b9b6c737915dbba547a8cfe3/docs/project/testes/plano-de-testes.md), contratos e código dos SHAs da §1. |

## 1. Contexto

A T20 já grava eventos de monitoramento com a declaração do print. A T22 já recebe o JPEG,
valida o SHA-256 do envio, grava no MinIO e publica o recibo. Os dois fluxos são independentes
e podem chegar à API em qualquer ordem. A consulta da T21 já projeta metadados de evidências
e usa o evento como fonte provisória de `pending` se a linha em `evidencias` ainda estiver
ausente. Na revisão base, a consulta HTTP usava a rota de exemplo da T05, com um JPEG
de 1 × 1. A T23 passou a resolver a propriedade EVIDENCE e ler os bytes do MinIO. O PR da T28 deixou a entrega
do conteúdo e os casos EVD-008/EVD-009 para a T23. [T21](018-sse-por-sessao-e-alerta-analisado.md),
[T28](023-historico-e-coordenacao.md), [PR #53](https://github.com/Argos-Exam-Monitor-System/argos-backend/pull/53).

### 1.1 Revisões verificadas em 08/12/2026

Na preparação da implementação, o backend, o produtor T22, o cliente e a
dashboard mantinham os SHAs abaixo. O `develop` remoto de argos-infra avançou
para `3d5364d0ca422274a8d3ba0630f60366fc71af9a` pelos PRs #59 e #60, com
observabilidade e decisões de histórico da T28. A conferência do Compose habitual
usou o checkout local indicado abaixo.

Os SHAs de `develop` abaixo vieram da API do GitHub. Os quatro checkouts coincidentes
forneceram o código auditado. A revisão remota do cliente foi lida em snapshot temporário,
pois o checkout estava atrás do remoto.

| Repositório | `develop` remoto e código consultado | Revisões relacionadas |
| --- | --- | --- |
| argos-backend | [`052572a69d66ebf7bd5c857e23d82ca9dcd203cf`](https://github.com/Argos-Exam-Monitor-System/argos-backend/commit/052572a69d66ebf7bd5c857e23d82ca9dcd203cf), base de referência da T23 | [T06/PR #34](https://github.com/Argos-Exam-Monitor-System/argos-backend/pull/34), [T20/PR #47](https://github.com/Argos-Exam-Monitor-System/argos-backend/pull/47), [T21/PR #49](https://github.com/Argos-Exam-Monitor-System/argos-backend/pull/49), [T27/PR #51](https://github.com/Argos-Exam-Monitor-System/argos-backend/pull/51), [T35/PR #52](https://github.com/Argos-Exam-Monitor-System/argos-backend/pull/52), [T28/PR #53](https://github.com/Argos-Exam-Monitor-System/argos-backend/pull/53). |
| argos-infra | [`409128db43957503b9b6c737915dbba547a8cfe3`](https://github.com/Argos-Exam-Monitor-System/argos-infra/commit/409128db43957503b9b6c737915dbba547a8cfe3) | [T08/PR #28](https://github.com/Argos-Exam-Monitor-System/argos-infra/pull/28), [PR #44 (decisões T20)](https://github.com/Argos-Exam-Monitor-System/argos-infra/pull/44), [PR #46 (decisões T21)](https://github.com/Argos-Exam-Monitor-System/argos-infra/pull/46), [PR #56 (MinIO na API)](https://github.com/Argos-Exam-Monitor-System/argos-infra/pull/56). |
| argos-evidence | [`92eda3c7c659a09f41e4243faab99ca80575110b`](https://github.com/Argos-Exam-Monitor-System/argos-evidence/commit/92eda3c7c659a09f41e4243faab99ca80575110b) | [T22/PR #8](https://github.com/Argos-Exam-Monitor-System/argos-evidence/pull/8) integrado ao `develop`. [PR #9](https://github.com/Argos-Exam-Monitor-System/argos-evidence/pull/9) levou a mesma entrega ao `main`, `318f8fdb19f890c54fce3d55e6b87252dccae09d`. |
| argos-client | [`b96d0c846aa6fbc1ea2b36a905ba45df97a693c9`](https://github.com/Argos-Exam-Monitor-System/argos-client/commit/b96d0c846aa6fbc1ea2b36a905ba45df97a693c9). Checkout local em `906dcb4d3126dbe11c9d3252f0fa58c3d87e2f71`. | [T16/T24/PR #25](https://github.com/Argos-Exam-Monitor-System/argos-client/pull/25), [T24/#12](https://github.com/Argos-Exam-Monitor-System/argos-client/issues/12), [T25/#13](https://github.com/Argos-Exam-Monitor-System/argos-client/issues/13). |
| argos-dashboard | [`0fe8b727a332da5e7f7c6f169c4d92b6d20730ce`](https://github.com/Argos-Exam-Monitor-System/argos-dashboard/commit/0fe8b727a332da5e7f7c6f169c4d92b6d20730ce) | [T26/#12](https://github.com/Argos-Exam-Monitor-System/argos-dashboard/issues/12), [PR #29](https://github.com/Argos-Exam-Monitor-System/argos-dashboard/pull/29). |

A issue #15 está aberta. A issue #1 de Evidências está fechada. Ambas tinham zero comentários
na consulta. A linha do tempo da #15 remete à T29 e ao PR #53. A da #1 remete à T23, à T25 e
ao PR #8. A auditoria conferiu também as revisões dos PRs relacionados, a ausência de PR
dedicado à T23 no backlog consultado e a ausência de branch remota `feature/modulo-evidence`.
O fechamento da T22 e a integração de seus arquivos confirmam a disponibilidade do produtor.
O addendum aprovado da T22 foi exercitado com a API e a infraestrutura reais no Compose habitual (§12).
[Issue da T23](https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/15),
[issue da T22](https://github.com/Argos-Exam-Monitor-System/argos-evidence/issues/1).

### 1.2 Diagnóstico por componente

| Componente | O que existe | O que a T23 precisa ou depende |
| --- | --- | --- |
| T20 / `monitoring` | `PrintRegistrado` em `monitoring :: api`, publicado por `ProcessEventBatchUseCase` após inserir cada evento novo com print, ainda dentro da transação de consumo do lote. Repetição descartada não republica. Contrato Q-09 aprovado em 05/12 na SPEC da T20, com Nathan como responsável. O PR #47 integrou o produtor. A V4 guarda `evidencia_id` e `evidencia_sha256` no evento. | Consumir o evento real, confirmar a referência ao Q-09 com Nathan na revisão da T23 e acrescentar a gravação dos alertas de evidência pelo módulo dono de `eventos`. [SPEC da T20, §7.12](015-eventos-recepcao-fila-e-alertas.md#712-eventos-internos). |
| T22 / Serviço de Evidências | Rust/Axum, `POST /evidence/{evidence_id}`, token da prova ES256 via JWKS, JPEG de até 2.000.000 bytes, SHA-256 no header, cota de 30 pedidos por minuto por conexão. Gravação condicional, journal SQLite, recuperação de avisos que ficaram pendentes depois da gravação, publisher com confirmação. | Consumir o recibo com a extensão P-02 e manter a leitura dos avisos legados. O PR #8 diz `PUT` no resumo do recebimento, mas issue, README, SPEC e rota Axum definem `POST`. A SPEC-001 documenta o limite de um escritor por diretório e recuperação administrativa quando há incerteza entre a gravação S3 e a confirmação no journal. Um objeto sem aviso publicado nesse caso fica fora do alcance do reconciliador da T23. [SPEC-001](https://github.com/Argos-Exam-Monitor-System/argos-evidence/blob/92eda3c7c659a09f41e4243faab99ca80575110b/docs/specs/001-servico-evidencias.md). |
| T24/T25 / Cliente | O SHA remoto do PR #25 contém ingresso, heartbeat, tipos de protocolo, campos opcionais de evidência, HMAC, fila SQLite e envio dos lotes em `agent/api.rs` e `agent/engine.rs`. | A captura de JPEG, geração dos metadados a partir da captura, fila de prints e chamada de upload da T25 não aparecem no snapshot remoto de `develop`, e a auditoria não encontrou branch ou PR ativo da T25. O ensaio real do PR #25 registra a lacuna. A homologação da T23 pode usar JPEG e declaração sintéticos pelos serviços reais. O caso com print produzido pelo cliente fica condicionado à T25. [T24/T16](https://github.com/Argos-Exam-Monitor-System/argos-client/pull/25), [T25](https://github.com/Argos-Exam-Monitor-System/argos-client/issues/13). |
| T06 / `evidence` | Entidade `Evidencia`, enum `StatusEvidencia` e `JdbcReportEvidenceReader` em uso pela T21/T51. A V2 e o DER rev. 3 mantêm PK `id`, `evento_id NOT NULL UNIQUE` com FK para `eventos`, `sha256 CHAR(64) NOT NULL` sem `UNIQUE`, e campos de chave, status, tamanho e horários. V1 é técnica, V3 carrega o catálogo, V4 estende os eventos, V5 reserva geração de relatórios e V6 acrescenta índices da auditoria. | Reaproveitar a tabela, entidade, enum e projeção. Acrescentar escrita, armazenamento durável do aviso ainda sem vínculo e consulta autorizada. Qualquer evolução usa uma nova migration na próxima versão livre. [SPEC-009](009-migracao-v2-modelo-relacional.md), [DER rev. 3](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/409128db43957503b9b6c737915dbba547a8cfe3/docs/project/modelo-de-dados/der-rev3.dbml). |
| `sessions`, `participation` e `auth` | Sessões mantêm o encerramento efetivo. Participações vinculam sessão, participante e conexões com seus computadores. `EventSourceDirectory` resolve a conexão nas APIs do módulo, mas `EventSource` traz o fim da conexão, que pode anteceder o fim da sessão. `auth` oferece `SessionOwnerLookup`, recurso EVIDENCE, identidade JWT e JWKS para a T22. A composição HTTP já usa `SESSION_READ` no GET da evidência. | Resolver a propriedade via evento, conexão, participação e sessão. A classificação do recebimento usa o fim efetivo da sessão. O contexto deve chegar a `evidence` pelas interfaces permitidas. [Arquitetura](../architecture/dependencies.md), [T07](007-seguranca-jwt-papeis-e-erros.md), [T15](014-heartbeat-blacklist-assinada-e-token-da-prova.md). |
| T21/T26 / `realtime` e dashboard | `EventViews` lê `ReportEvidenceReader`. O SSE existente entrega alertas de servidor após commit. O código da dashboard consulta o GET da API com Bearer, exibe o blob e calcula o rótulo “Atrasada” quando `pending` ultrapassa dois minutos a partir de `Event.received_at`. | Conferir as projeções existentes com estados reais e a sinalização de inconsistência pela mensagem SSE `alerta`. O estado do print original fica disponível na consulta imediatamente após commit. Atualização do print original com stream já aberto consta da §11. [T21](018-sse-por-sessao-e-alerta-analisado.md), [dashboard no SHA auditado](https://github.com/Argos-Exam-Monitor-System/argos-dashboard/tree/0fe8b727a332da5e7f7c6f169c4d92b6d20730ce/src/features/live). |
| T35/T27 / MinIO | A T35 deixou `CircuitBreakerRegistry`, `RetryRegistry` e métricas para a instância `minio`. O diagnóstico histórico da SPEC-020 sobre ausência de adapter antecede a T27. Hoje há `reports.storage.S3ReportFiles`: lê PDF via AWS SDK v2, chave da API, endpoint S3 path-style, timeouts e uma tentativa do SDK. Esse adapter é interno de `reports`, configurado para PDF, e não usa o registry MinIO da T35. | Criar leitura de JPEG no módulo `evidence`, com o SDK gerenciado e o padrão técnico já adotado, sem dependência de `reports`. Integrar a resiliência compatível. [SPEC-020](020-metricas-resiliencia-api.md), [SPEC-022](022-relatorios-na-api.md). |
| T08 / argos-infra | RabbitMQ 3.13.7-management-alpine, quatro filas principais quorum duráveis e DLQs classic. `api.evidencias.recebidas` usa `x-delivery-limit: 2`. O MinIO tem bucket privado `argos-evidence` com Governance e retenção de 180 dias. A política da API permite leitura e a do serviço limita a escrita a `sessoes/*`. | Reutilizar topologia e credenciais provisionadas. O estado do serviço Rust precisa de diretório persistente. O par Compose local provê as dependências e o serviço pode rodar no host em 8082. O Compose de produção ainda omite `ARGOS_EVIDENCE_STATE_DIR` e seu volume, lacuna já registrada no PR #8 e fora desta etapa. [SPEC-011 da infra](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/409128db43957503b9b6c737915dbba547a8cfe3/docs/specs/011-filas-dlq-object-lock-retencao.md), [políticas MinIO](https://github.com/Argos-Exam-Monitor-System/argos-infra/tree/409128db43957503b9b6c737915dbba547a8cfe3/minio/policies). |

## 2. Objetivo

Controlar o ciclo do print declarado, associar seu arquivo ao evento original de modo
durável e idempotente, sinalizar problemas de integridade ao professor e entregar o JPEG
pela API ao professor dono da sessão ou ao coordenador.

## 3. Escopo

- Consumir `PrintRegistrado` da T20 e criar a evidência com o UUID declarado, hash declarado,
  chave esperada e estado `pending`. Testes de componente podem emitir o mesmo record após
  gravar a fixture do evento. O teste integrado usa o produtor real.
- Consumir `api.evidencias.recebidas`, reconciliar as duas ordens de chegada, aplicar a
  comparação de SHA-256 e registrar `received`, `received_late` ou `inconsistent`.
- Gerar `evidence_inconsistent` e `evidence_event_missing`. Registrar o alerta de arquivo sem evento no catálogo de tipos da T20 e documentar P-01 e P-02 na fonte de verdade da infra.
- Fazer `GET /api/v1/evidence/{id}/content` entregar o JPEG lido pela API no MinIO e
  preservar as projeções de metadados usadas por `realtime` e `reports`.

## 4. Fora do escopo

- T29, inclusive o agendamento que marca `not_received` dez minutos após o encerramento.
- Captura, fila e upload no cliente (T25), alteração visual da dashboard e expansão do
  monitoramento ou da coleta. A T23 só consome o recibo publicado pela T22.
- Varredura do bucket para achar objetos sem aviso, recuperação administrativa do journal
  da T22, limpeza de objetos, mudança de retenção, topologia, versões de bibliotecas ou
  configuração de produção.

## 5. Rastreabilidade

| Tipo | Identificadores aplicáveis | Fonte/observação |
| --- | --- | --- |
| Requisitos funcionais | RF-36, RF-40, RF-43, RF-49 | Captura por alerta como contexto, vínculo, visualização e consulta da coordenação. |
| Requisitos não funcionais | RNF-02, RNF-07, RNF-13, RNF-14, RNF-15, RNF-17, RNF-22, RNF-23, RNF-25, RNF-28, RNF-32 | Segurança, idempotência, vínculo, objetos, integridade, estados, limite de arquivo e retenção. A T29 cobre a marcação de ausência do arquivo. |
| Regras de negócio | RN-11, RN-14, RN-17, RN-18, PT-PD-01, PT-PD-02, PT-PD-04, PT-PD-07, 0312-Q2, 0312-Q8, API-Q-09, API-R-01, MQ-RT-17, MQ-RT-18, 0412-espera | [Registro de decisões](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/409128db43957503b9b6c737915dbba547a8cfe3/docs/project/decisoes.md). O registro posterior resolve PD-04, ainda descrita como proposta em trechos do plano e de `messaging.md`. |
| Casos de uso | Acompanhar Eventos e Alertas da Sessão, Consultar Histórico das Próprias Sessões, Consultar Histórico de Todas as Sessões | [Plano de Testes v5.6, §§4, 18–19](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/409128db43957503b9b6c737915dbba547a8cfe3/docs/project/testes/plano-de-testes.md). |
| Casos oficiais | CT-058, CT-061, EVD-003, EVD-004, EVD-008, EVD-009, EVD-014, EVD-020, MQ-008, NFR-13, NFR-15, NFR-17, NFR-22B, DER-008, EVD-022 | Matriz individual e artefatos para a [T42](https://github.com/Argos-Exam-Monitor-System/argos-infra/issues/21) na §9. |

## 6. Regras de negócio

- A evidência nasce do evento persistido. O vínculo completo segue `evidencias.evento_id →
  eventos.conexao_id → conexoes`, com o computador da conexão original e a participação
  que determina a sessão e o participante. Mudança de computador posterior preserva esse
  vínculo. Dois eventos podem ter JPEGs byte a byte iguais, cada um com seu UUID e sua
  chave. Regra definida no DER rev. 3, na V2, em PT-PD-07 e em EVD-022.
- O SHA-256 guardado em `evidencias.sha256` é o declarado. A T22 valida os bytes contra
  `X-Argos-Sha256` e a T23 compara o hash do recibo com o declarado no evento. Divergência
  produz um único alerta de servidor `evidence_inconsistent`. Conteúdo inconsistente fica
  indisponível pela API. Os alertas apoiam análise humana. A regra vem de PT-PD-04/0312-Q7 e RN-14.
- O tempo relevante para `received_late` é `received_at` do recibo T22, comparado ao
  encerramento efetivo da sessão. O serviço fixa esse horário na primeira reserva do
  recebimento no journal e o preserva nas republicações. A janela extra é de 10 min
  (RN-18, PT-PD-02 e SPEC-014 Q-08). A validade do token por si só não substitui o teste
  do prazo após encerramento antecipado. Tratar os limites como proposto na §7.3.
- “Atrasada” é somente o rótulo da dashboard após mais de 2 min em `pending` (0312-Q8).
  Ele independe do prazo de arquivo sem evento (0312-Q2), da janela pós-encerramento
  de RN-18 e do intervalo de captura da T25.

## 7. Requisitos técnicos

### 7.1 Contratos de entrada

| Entrada | Formato e origem |
| --- | --- |
| Evento do cliente | `POST /api/v1/connections/{id}/events`, campos `evidence_id` e `evidence_sha256` juntos quando o evento declara um print. A T20 valida e persiste os eventos elegíveis. Formato e HMAC vêm do [OpenAPI](../openapi/openapi.json) e de [Eventos e integridade](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/409128db43957503b9b6c737915dbba547a8cfe3/docs/project/contratos/eventos-e-integridade.md). |
| `monitoring.api.PrintRegistrado` | Record Java com `UUID eventId, UUID sessionId, UUID participationId, UUID connectionId, UUID evidenceId, String evidenceSha256, Instant occurredAt`. É um evento de aplicação do Modulith. [Contrato da T20, §7.12 e Q-09](015-eventos-recepcao-fila-e-alertas.md#712-eventos-internos). |
| `api.evidencias.recebidas` | JSON com `evidence_id` (UUID), `storage_key` (texto), `sha256` (hex minúsculo de 64 caracteres emitido pela T22), `size_bytes` (inteiro positivo até 2.000.000), `received_at` (data-hora RFC 3339 UTC, emitida com milissegundos). O produtor também inclui `connection_id` (UUID da claim assinada, recuperado do journal). A API aceita o aviso legado com os cinco campos para reconciliação com o evento original inequívoco. O produtor usa `content_type=application/json`, `message_id=evidence_id`, mensagem persistente, `mandatory` e publisher confirms em até 5 s. [Contrato AMQP](../contracts/messaging.md#apievidenciasrecebidas), [Receipt](https://github.com/Argos-Exam-Monitor-System/argos-evidence/blob/92eda3c7c659a09f41e4243faab99ca80575110b/crates/argos-evidence/src/journal.rs), [publisher](https://github.com/Argos-Exam-Monitor-System/argos-evidence/blob/92eda3c7c659a09f41e4243faab99ca80575110b/crates/argos-evidence/src/publisher.rs). |
| Chave S3 | Bucket `argos-evidence`, chave `sessoes/{session_id}/{participation_id}/{evidence_id}.jpg`. A T22 usa os IDs das claims do token da prova. Na API, derivar a chave do evento e conferir a igualdade com o aviso antes de associá-lo. [Evidências de tela, API-Q-09](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/409128db43957503b9b6c737915dbba547a8cfe3/docs/project/contratos/evidencias.md). |

### 7.2 Persistência, transações e recuperação

Estratégia implementada com a V7 e a transação da T23.

1. O ouvinte de `PrintRegistrado` usa `@ApplicationModuleListener` após o commit da T20,
   com transação própria e identificação estável no registro de publicações do Modulith.
   Reusar o mecanismo já exercitado por `audit` e `reports`. Recuperar publicações
   incompletas dessa entrega após falha ou reinício, com reenvio filtrado pelo ouvinte
   e recuperação de publicações interrompidas conforme o ciclo de vida do registry.
   Um rollback do produtor deixa a publicação sem efeito. Reenviar o lote duplicado
   da T20 continua insuficiente para recuperar esse listener por si só.
2. Persistir os avisos recebidos em uma tabela própria do módulo, em nova migration
   Flyway no próximo número livre. Usar `evidence_id` como identidade, guardar o recibo
   original, o instante da primeira persistência no banco, a situação da reconciliação
   e, quando aplicável, a referência ao alerta emitido. Uma linha aguardando o evento
   pode existir sem FK para `eventos`, enquanto `evidencias` mantém a FK obrigatória.
   Indexar a busca de avisos vencidos. Limitar os dados a metadados operacionais.
3. Serializar as duas entradas e a varredura pelo UUID da evidência na mesma transação
   PostgreSQL, com lock transacional por chave em namespace próprio, seguindo o
   padrão de serialização da T20. Adquirir o lock antes de ler o recibo e a evidência,
   inclusive quando nenhuma linha existe. As restrições de ID e `evento_id` da V2
   continuam sendo a última garantia do vínculo. O ouvinte cria a evidência pendente
   com a chave derivada, SHA declarado e `criado_em`. O consumo do recibo faz a mesma
   reconciliação olhando as duas entradas persistidas. Os dois lados podem concluir a
   associação na transação em que o segundo lado fica disponível.
4. Em aplicação do recibo, registrar `recebida_em` e `tamanho_bytes` pelo aviso aceito.
   Persistir a transição, eventual alerta de servidor e a situação do recibo no mesmo
   commit. `monitoring :: api` expõe apenas as consultas de contexto e uma operação
   específica para alertas de evidência, delegando internamente ao gravador de eventos
   de servidor e à publicação do `AlertaGerado`. A operação participa da transação de
   `evidence`. Usar a mesma convenção do pipeline de alertas da T20/T21, com
   `origem = servidor`, classificação de alerta, horário de detecção e sequência/HMAC
   nulos. Emitir a projeção SSE após o commit. Tratar o evento de servidor e o recibo
   como uma única unidade de idempotência.
5. Confirmar o AMQP após commit, também quando o aviso precisa aguardar o evento.
   Reentrega do mesmo conteúdo, após perda de ack ou restart, mantém a primeira
   observação e a transição já registrada. Repetição do mesmo `PrintRegistrado`
   conserva os dados originais. UUID reaproveitado para outro evento, segunda evidência
   para o mesmo evento, recibo divergente para o mesmo ID e chave fora do escopo são
   conflitos permanentes. Dar diagnóstico sanitizado, preservar o vínculo original e
   registrar a falha pelo canal de entrada aplicável (AMQP ou recuperação interna).
   Uma mensagem conflitante com a primeira entrega pode ir para DLQ conforme a §7.4.
   Um conflito só descoberto depois de um ack fica registrado no recibo para revisão.
6. Usar o contexto original de sessão, participação e conexão por `monitoring :: api`.
   Esse módulo já acessa `sessions :: api` e `participation :: api`. Para eventos
   anteriores à instalação do listener ou com publicação pendente, propor consulta
   pelo `evidence_id` persistido na T20, com chave derivada e escopo conferidos.
   Aproveitar um evento original inequívoco para convergir pela mesma operação de
   registro, tanto ao aplicar aviso quanto ao verificar prazo. Colisões de evento
   persistido com o mesmo identificador vão para diagnóstico, sem escolher um
   candidato pelo horário. A proposta cobre reconciliação sob demanda dos eventos
   existentes. Eventual retroatividade sem aviso exige decisão na §11.
7. Manter `evidence → monitoring :: api` e `evidence → auth :: api`. `realtime` e
   `reports` continuam consumindo a projeção de `evidence :: api`. Verificar as
   arestas e a ausência de ciclos com o teste de arquitetura do Modulith.

### 7.3 Fluxo de estados e avisos fora de ordem

| Condição | Efeito na API e persistência |
| --- | --- |
| Evento original registrado, sem aviso aplicável | `pending` / `pendente`. Se um aviso já estiver persistido, o vínculo pode avançar na mesma transação em que é criado. |
| Aviso chega primeiro | Salvar o recibo e confirmar a mensagem após commit. A evidência passa a existir quando há evento original. |
| Chave e hash coincidem, com recibo até o encerramento efetivo ou sessão ainda aberta | `received` / `recebida`. |
| Chave e hash coincidem, com recibo após o encerramento e dentro dos 10 min de RN-18 | `received_late` / `recebida_com_atraso`. |
| Chave coincide, aviso elegível e hash diverge | `inconsistent` / `inconsistente` e alerta `evidence_inconsistent`, inclusive na janela extra. |
| Aviso de sessão encerrada excede o prazo de RN-18 | P-03. Registrar recusa do recibo, preservar o estado e impedir o acesso ao JPEG por esse aviso. |
| Ausência do arquivo após a sessão | `not_received` / `nao_recebida` já existe no esquema. A transição e sua rotina pertencem à T29. |
| Recibo persistido sem evento após o prazo de 0312-Q2 | P-01 e P-02 aprovadas. Checar novamente o evento original e, com conexão comprovada, emitir alerta de servidor uma vez. O recibo permanece reconciliável se o evento chegar depois. |

Para RN-18, propor que o horário exatamente igual ao encerramento ainda seja
`received` e exatamente em `finalizado_em + 10 min` ainda seja elegível para
`received_late`. Usar o timestamp original do aviso em cada ordem de chegada, inclusive
se o consumo for feito após a janela e quando a sessão terminar durante a reconciliação.
Testar o fechamento concorrente e a troca de computador, usando o relógio central para as
massas e consultando o fim efetivo da sessão no ponto de aplicação. Para recebimento
após o encerramento, verificar também que `occurredAt` do evento original é anterior
ao fim efetivo, conforme RN-18. O fim de uma conexão por troca de computador não
inicia a janela extra. Confirmar a fronteira
e os efeitos do aviso fora do prazo com P-03. Não promover ou rebaixar estados concluídos por
mera repetição ou por avanço do relógio.

A 0312-Q2 define a emissão de alerta, e delega o prazo e o `type` à T23.
O registro de decisões, os dois contratos comuns, a issue e os PRs auditados não fixam
esses valores. A **decisão P-01** determina `evidence_event_missing` após 10 min da primeira
persistência do aviso pela API. Esse relógio próprio oferece uma janela completa de
reconciliação mesmo após atraso do broker e não reinicia com duplicatas. Uma varredura dos
avisos vencidos usa o relógio do PostgreSQL e o lock por evidência. Verifica se o evento
original já está visível em `monitoring` antes de considerar o aviso órfão. Se o evento
chegar após o alerta, reconciliar o JPEG sob a regra normal, conservar o alerta histórico
como registro do que foi observado no prazo e impedir nova emissão pelo mesmo aviso.

A P-02 acrescenta ao recibo AMQP o `connection_id` da claim autenticada já
persistido no SQLite da T22. A API confere se a conexão pertence à sessão e à
participação da chave. Se houver evento original, o UUID da conexão também precisa
coincidir com o do evento. Uma cópia enriquecida de recibo legado pode registrar
a origem após essas verificações e com os cinco campos iguais aos da primeira
entrega. A API conserva a primeira persistência e recusa a troca de origem já
comprovada. Para aviso legado sem evento nem conexão demonstrável, registra a
pendência operacional e aguarda o vínculo original. A política de retenção desse
diagnóstico continua sujeita à governança do projeto. A ausência do evento
registra um fato operacional e exige análise humana.

### 7.4 Mensageria e falhas

- Exchange direto `argos.evidencias`, chave e fila `api.evidencias.recebidas`, vhost `/`.
  Dead-letter exchange `argos.dlx`, chave e fila `api.evidencias.recebidas.dlq`. As definições
  importadas pela T08 são a fonte da topologia. O consumidor usa a identidade AMQP da API
  e verifica a fila passivamente.
- Ack manual e `prefetch` 1 conforme a configuração atual da API. Após rollback por
  falha recuperável, interpretar `x-delivery-count` ausente como 0 e aplicar a política
  abaixo. As esperas ocorrem fora da transação e sem manter locks. O `nack` atinge só
  a mensagem entregue. Queda do canal permite reentrega pelo broker.
- A proposta P-04 segue a T20 e a T27. Mensagem ilegível, formato inválido ou conflito
  permanente já conhecido no consumo vai diretamente à DLQ por
  `basicNack(requeue=false)`. Uma divergência legítima de hash é um evento de negócio
  persistido e confirmado, assim como o aviso válido que ainda aguarda o evento.
  Ausência do evento e falha de persistência têm tratamentos distintos.

| `x-delivery-count` | Entrega | Ação após falha recuperável |
| --- | --- | --- |
| Ausente ou 0 | 1ª | Esperar 5 s e enviar `basicNack(requeue=true)`. |
| 1 | 2ª | Esperar 15 s e enviar `basicNack(requeue=true)`. |
| 2 | 3ª | Enviar `basicNack(requeue=true)` imediatamente. O limite quorum encaminha à DLQ. |

A T08 validou para RabbitMQ 3.13.7 os contadores 0, 1 e 2 com
`x-delivery-limit=2`. Com limite 3 houve quatro entregas. Preservar `2`, sem
republicação de atraso e com RabbitMQ como único dono da contagem deste consumidor.
[Resultados T08 / PR #28](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/409128db43957503b9b6c737915dbba547a8cfe3/tests/t08/RESULTADOS-PR28.md).

### 7.5 Conteúdo, autorização e resiliência

- `GET /api/v1/evidence/{id}/content`, `id` UUID da evidência. Retornar `200 image/jpeg`
  com o conteúdo original para `received` e `received_late`, consumido como blob pela
  dashboard. O access token institucional vai em `Authorization: Bearer` (API-R-01).
  A rota T22 é separada e usa o token da prova. Seguir a T05/T07 e substituir o controller
  de exemplo sem duplicar o mapping.
- Implementar a porta `SessionOwnerLookup` para EVIDENCE. Resolver pelo vínculo persistido
  com o evento e a sessão. Professor proprietário e coordenador podem ler em sessão
  ativa ou encerrada. Professor de outra sessão, aluno e papel inválido recebem `403`. A autenticação ausente, expirada ou inválida recebe `401`. Para papel elegível, evidência
  inexistente resulta em `404` conforme a convenção de propriedade da T07. Bloquear
  acesso antes de abrir o objeto e falhar fechado se a propriedade de um recurso existente
  não puder ser comprovada. Manter a matriz HTTP aplicada em todos os profiles.
- Usar `application/problem+json` para erros. A **decisão P-05** consolida o `409`
  que hoje é proposta no OpenAPI para estados que não permitem download, inclusive
  `pending`, `inconsistent` e `not_received` existente. Adotar `503` com
  `Retry-After: 10` para MinIO indisponível ou circuito aberto, e `500` quando uma
  evidência liberada aponta para objeto ausente ou corrompido, seguindo o precedente
  da T27. O GET verifica tamanho e SHA-256 antes de entregar bytes,
  com limite de 2.000.000 e fechamento do stream. Essa proteção não modifica estado
  nem abre um alerta novo. Resposta de erro sem chave de armazenamento, detalhes S3
  ou conteúdo parcial. Usar `Cache-Control: no-store` para o JPEG.
- Ler por `GetObject` com endpoint e bucket configurados, credencial de leitura
  `MINIO_API_ACCESS_KEY` / `MINIO_API_SECRET_KEY` e bucket `MINIO_EVIDENCE_BUCKET`.
  Não usar root, credencial de escrita, URL pública ou pré-assinada. A autorização
  usa metadados do banco. O GET lê a chave derivada e já validada vinculada à evidência.
- Para transporte HTTP de leitura, integrar o circuito e o retry de `minio` da T35 quando
  compatíveis, usando o AWS SDK v2 já gerenciado e desativando o retry do SDK.
  O predicado atual de `ResilienceConfiguration` trata exceções de HTTP do Spring.
  Classificar ou traduzir as falhas transitórias do SDK/MinIO no adapter e testar
  o registro no circuito. A configuração da T35 prevê duas tentativas totais no retry
  e timeouts de conexão e leitura. Liberar os recursos da leitura em todas as saídas.
  Erros permanentes do objeto ficam fora do retry. O consumidor AMQP e a reconciliação
  usam apenas metadados do recibo, portanto continuam operacionais durante falhas do
  MinIO. Nenhuma camada de retry da T35 vai para o consumidor.

## 8. Critérios de aceitação

1. **CA-01 — Contrato do produtor.** Dado um evento novo aceito pela T20 com o par
   de campos de evidência, quando o produtor o gravar, então o consumidor usará o
   `PrintRegistrado` integrado e gravará uma evidência `pending` com UUID, hash,
   chave e vínculo originais. Evento sem print e transação revertida não criam evidência.
2. **CA-02 — Cardinalidade.** Dado um evento persistido, quando houver duplicação ou
   tentativa de segundo vínculo, então a primeira associação permanecerá única. Dois
   eventos distintos com o mesmo hash poderão possuir suas próprias evidências.
3. **CA-03 — Aviso válido.** Dado um JPEG aceito pela T22 e um evento correspondente,
   quando a API consumir o recibo real, então a coincidência de chave e hash registrará
   `received` ou `received_late`, tamanho e horário do recibo pela regra de RN-18,
   inclusive em reentregas que cruzem o fim da sessão.
4. **CA-04 — Integridade.** Dado um JPEG válido no upload cuja declaração no evento
   difira, quando o aviso for aplicado, então a API persistirá `inconsistent` e exatamente
   um `evidence_inconsistent` na conexão original, sinalizará o professor pelo fluxo
   de alertas e impedirá a entrega do conteúdo.
5. **CA-05 — Fora de ordem e recuperação.** Dado um aviso anterior ao evento, quando o
   consumidor confirmar após commit e a API reiniciar, então o recibo durável será
   reconciliado com o evento posterior, sem perda do vínculo, do horário ou da chave.
   Vale também para chegadas concorrentes e reenvio da publicação do Modulith.
6. **CA-06 — Retry AMQP.** Dadas falhas recuperáveis no processamento do aviso, quando
   houver redelivery, então as três entregas terão contadores 0, 1 e 2, com esperas
   de 5 s e 15 s antes dos dois primeiros nacks. O terceiro envia à DLQ pela política
   quorum. O sucesso numa reentrega encerra o ciclo sem efeitos duplicados.
7. **CA-07 — Arquivo sem evento.** Dado um aviso que continua sem evento após o prazo
   aprovado de 0312-Q2 e tem origem comprovada, quando a rotina examinar a pendência,
   então registrará uma única vez o alerta de servidor aprovado para essa conexão.
   Se o evento original chegar depois, ele poderá completar o vínculo sem apagar o
   alerta histórico. Prazo, tipo, atribuição e legados seguem P-01 e P-02.
8. **CA-08 — Atraso na interface.** Dada uma evidência `pending`, quando a pendência
   exceder 2 min, então o contrato HTTP conservará `pending` e a dashboard apresentará
   “Atrasada”. O relógio de exibição não cria transição persistida.
9. **CA-09 — Conteúdo autorizado.** Dada uma evidência liberada, quando o professor
   dono ou coordenador requisitar o conteúdo com Bearer institucional, então o GET
   devolverá o JPEG original lido com a credencial da API. A consulta de professor de
   outra sessão e demais papéis será recusada antes de acessar o MinIO.
10. **CA-10 — Indisponibilidade de objeto.** Dado que o MinIO falhou, quando houver um
    download permitido, então somente as operações que dependem da leitura do objeto
    sofrerão a falha. Confirmar o ProblemDetail, a recuperação do circuito e a
    independência do consumo AMQP, conforme P-05.
11. **CA-11 — Compatibilidade e governança.** Dados os consumidores da T21/T51 e as
    restrições da T06, quando as mudanças forem aplicadas, então projeções e invariantes
    existentes continuarão cobertas. Os novos tipos de servidor constarão do catálogo
    da T20 e da fonte de verdade aprovada. O catálogo de eventos aceitos do cliente
    continuará rejeitando os tipos de servidor.

## 9. Estratégia de testes

A matriz usa os resultados esperados do Plano v5.6 e a divisão de responsabilidade
aprovada em PT-PD-04/0312-Q7. Os resultados da execução estão no [registro para T42](../testing/015-validacao.md). Para a T42, registrar
ID, data, executor, revisões dos componentes, ambiente, entradas sintéticas,
resultado esperado e obtido, status, evidência sanitizada e defeito associado quando
houver. Relatos anteriores de T06, T08, T20, T22 e T26 são referências de dependência.

### 9.1 Matriz individual para a T42

| Caso | Requisito e CA | Precondições | Procedimento | Resultado esperado | Teste previsto | Evidência para a T42 |
| --- | --- | --- | --- | --- | --- | --- |
| CT-058 | RF-40, RNF-15 · CA-01–03 | Participação aprovada, conexão a um computador fictício e evento com print. | Processar evento e upload. Consultar os vínculos do UUID da evidência até evento, sessão, participante e computador. | Todos apontam para os identificadores originais. | Essencial. Integração T20/T22 com PostgreSQL real e consulta da API. | IDs correlacionados, resposta da consulta e resultado SQL com chaves da fixture. |
| CT-061 | RF-43 · CA-09 | Alerta com print `received` e professor dono autenticado. | Fazer o GET no Insomnia e abrir o print na dashboard no modo API. | `200 image/jpeg`, bytes iguais aos enviados e imagem exibida. | Essencial. Contrato HTTP e homologação manual com a dashboard. | Resposta com headers, hashes de entrada e saída e imagem sintética exibida. |
| EVD-003 | RF-40, RNF-15 · CA-01–03, CA-05 | Dois participantes e conexões distintas na mesma sessão, uma evidência armazenada. | Buscar a referência por evento e conferir os vínculos por conexão, inclusive após trocar de computador. | Vínculo inequívoco com evento, sessão, participante e computador originais. | Essencial. Integração PostgreSQL e consulta T21/T51. | Projeção sanitizada e IDs do evento, da conexão e do computador original. |
| EVD-004 | RF-43 · CA-09 | Evidência disponível na sessão do professor A. | Autenticar A no Keycloak, fazer GET e conferir a visualização. Repetir com sessão encerrada e evidência `received_late`. | A acessa a imagem nos dois estados elegíveis. | Essencial. Teste HTTP autorizado com leitura S3 e cenário manual. | Dois GETs com status, tipo de mídia, hashes e visualização sintética. |
| EVD-008 | RF-43, RF-49, RN-11 · CA-09 | Coordenador e evidência recebida em sessão que pertence ao professor A. | Abrir a evidência como coordenador via GET e dashboard. | A imagem da sessão alheia está disponível em modo de consulta. | Essencial. Integração HTTP com papéis reais e homologação pelo Keycloak local. | Identidade fictícia com papel e sessão distintos, resposta `200` e hash do JPEG. |
| EVD-009 | RNF-02, RNF-13, RN-11 · CA-09 | Professor B autenticado e evidência existente do professor A. | Requisitar diretamente o mesmo UUID. Comparar opcionalmente com o GET permitido de A. | `403`, sem bytes de imagem e sem chamada S3 de B. | Essencial. Integração HTTP negativa e inspeção da chamada ao adapter. | ProblemDetail sanitizado, contagem de chamadas e controle positivo do dono. |
| EVD-014 | RNF-15 · CA-05 | JPEG e recibo válidos, evento original ainda ausente. | Enviar primeiro à T22, confirmar persistência do recibo, reiniciar a API e enviar o evento. | Aviso preservado após ack. Ao persistir o evento há uma evidência com seus metadados e vínculo originais. | Essencial. Integração com broker e banco reais, nas duas ordens e com restart. | Sequência temporal de upload, ack, restart, criação do evento e estado SQL final. |
| EVD-020 | RNF-22, RNF-23, RN-17 · CA-04 | JPEG íntegro com hash correto no header e outro hash protegido no evento. | Enviar o evento pela T20 e o arquivo pela T22. Consultar persistência, SSE do professor e GET. | T22 aceita o arquivo. API marca inconsistência, sinaliza o professor uma vez e impede o download. | Essencial. Integração T20/T22/API com consulta e stream reais. | Hashes sintéticos diferentes, status do upload, alerta, estado e resposta da API. |
| MQ-008 | RF-40, RNF-23 · CA-03 | Produtor T22, MinIO, RabbitMQ e API reais. Evidência inicialmente pendente. | Fazer o POST de JPEG à T22, correlacionar o aviso pela identidade e inspecionar a atualização na API. | Aviso confirmado em `api.evidencias.recebidas` após a gravação. API avança o estado após commit. | Essencial. Integração ponta a ponta do aviso, com homologação no Compose habitual. | Status `201`, metadados do aviso, chave do objeto sintético e estado atualizado. |
| NFR-13 | RNF-13 · CA-09–10 | Bucket privado, identidades fictícias, rota real e desenho TLS/proxy de implantação. | Verificar ausência de credencial/token em URL, negar GET sem autenticação, ao aluno e ao não proprietário. Verificar política de acesso ao bucket e as fronteiras de TLS pela configuração aprovada ou em homologação autorizada com TLS. | Conteúdo protegido nas fronteiras de transporte, armazenamento e consulta. | Essencial. Segurança HTTP, política S3 e verificação de TLS. Loopback HTTP cobre só a parcela local. | Respostas `401`/`403`, negativas S3, configuração TLS ou evidência sanitizada de conexão autorizada. |
| NFR-15 | RNF-15 · CA-02, CA-05 | Evento, recibo e computador de origem conhecidos. | Reprocessar e repetir as duas mensagens sob concorrência e após reinício. | Associação inalterada, sem segundo vínculo, transição revertida ou segundo alerta. | Essencial. Integração com duas transações, perda de ack e reenvio interno. | Estado e cardinalidade antes/depois, IDs originais, contagem de alertas. |
| NFR-17 | RNF-17 · CA-03, CA-09 | Objeto sintético gravado pela T22, metadados associados no banco, credencial de leitura da API. | Conferir origem e tamanho do objeto e da linha. Ler o JPEG pelo GET autenticado. | Bytes no MinIO, metadados no PostgreSQL e download pela API. | Importante. Integração S3/SQL e leitura real em Insomnia. | Chave sintética, resultado SQL, hash do objeto e hash da resposta. |
| NFR-22B | RNF-22 · CA-04 | Arquivo íntegro e evento com SHA diferente. Professor inscrito no stream. | Aplicar o recibo e repetir a entrega após commit. Consultar eventos e evidência pela API e pelo stream. | Estado inconsistente e um alerta de servidor ao professor, sem tratar a evidência como fraude. | Essencial. Integração de integridade, idempotência e SSE. | Comparação dos hashes, evento persistido, payload SSE e contagem após repetição. |
| DER-008 | PT-PD-07, DER rev. 3 · CA-02 | Banco migrado com as migrations vigentes e fixtures de eventos. | Tentar inserir linha sem evento, usar FK inexistente e tentar segunda evidência para o mesmo evento. Inserir o mesmo hash para eventos distintos. | Obrigatoriedade/FK e unicidade de evento rejeitam dados inválidos. Mesmo hash em eventos distintos é aceito. | Essencial. Teste de integridade em PostgreSQL/Testcontainers com Flyway. | DDL consultado, violações por constraint e linhas aceitas com hashes repetidos. |
| EVD-022 | RF-36, RF-40, PT-PD-07 · CA-02 | Dois alertas no mesmo instante com UUIDs distintos e um JPEG sintético idêntico. | Enviar os eventos e os dois uploads com IDs próprios, preferencialmente em paralelo. | Duas evidências, dois eventos e duas chaves, com SHA-256 idêntico. | Essencial. Integração concorrente T20/T22/MinIO e PostgreSQL. | Pares evento/evidência, hashes iguais e duas chaves de objeto. |

### 9.2 Verificações complementares

| Camada/tipo | Cenário | Caso oficial relacionado | Prioridade | Estado |
| --- | --- | --- | --- | --- |
| Unitário | Parser do aviso com o recibo do produtor, campo ausente, UUID e chave inválidos, hash inválido, timestamp fora do formato e tamanhos de fronteira. | MQ-008 | Essencial | Exercitado por `ReceiptMessageTest` e pelo aviso da T22 real. |
| Unitário e integração | Sessão aberta, instante do fim, logo após o fim, limite de 10 min, depois do limite e fechamento concorrente. Reentregar fora da janela um recibo recebido antes do prazo. Cobrir troca de computador e encerramento antecipado com token ainda válido. | RN-18, EVD-016 (parcela T23) | Essencial | Fronteiras e fechamento concorrente na automação. Upload tardio real no Compose. |
| Integração AMQP | Falha transitória com sucesso na 2ª ou 3ª entrega, falha persistente com relógio medido e DLQ, e mensagem inválida com rejeição imediata. Conferir continuidade da fila, `x-delivery-count` e encaminhamento real. | MQ-008, MQ-009 | Essencial | Três entregas, esperas e DLQ verificadas. Sucesso na segunda ou terceira como variação do ensaio. |
| Integração transacional | Chegadas simultâneas, duplicatas, ack perdido após commit, rollback do alerta junto do vínculo e reinício com publicação Modulith interrompida. Exercitar recuperação de print gravado antes da instalação do listener. | EVD-014, NFR-15, EVD-020 | Essencial | Ordens, duplicação, reinício e recuperação do Modulith verificados. Perda de ACK como variação do ensaio. |
| Integração temporal | Prazo do recibo órfão, evento na fronteira e depois do alerta, duas instâncias varrendo, duplicação e reinício. Aviso legado sem conexão e caso com duas conexões, sem atribuição por inferência. | 0312-Q2, EVD-014 | Essencial | Prazo real no Compose. Concorrência e legado com origem ausente ou divergente na automação. |
| Segurança/API | Dono e coordenador, professor alheio, aluno, token ausente/expirado/da prova, UUID inexistente, chave divergente e estados indisponíveis. Verificar que não há acesso S3 antes da autorização. | CT-061, EVD-004, EVD-008, EVD-009, NFR-13 | Essencial | Papéis e estados verificados na automação e por HTTP. TLS acompanhado em NFR-13. |
| Resiliência/S3 | MinIO desligado ou falha transitória controlada no teste, tempo de resposta, circuito aberto e recuperação. Cobrir objeto ausente, truncado ou com hash diferente. Consumo AMQP permanece independente e outros endpoints respondem. | NFR-17, CA-10 | Essencial | Indisponibilidade e recovery no Compose. Artefatos ausentes ou corrompidos na automação. |
| Regressão | `ReportEvidenceReader`, `EventViews`, OpenAPI gerado, política HTTP, limites Spring Modulith e rótulo “Atrasada” nos instantes 120.000/120.001 ms. Testar efeito no stream aberto se P-06 for aprovada. | CT-058, CT-061, NFR-15, 0312-Q8 | Importante | Projeções, OpenAPI, segurança, arquitetura e limiar verificados. P-06 mantém a semântica vigente. |

### 9.3 Homologação no ambiente habitual

1. Em `argos-infra`, utilizar `docker compose -f compose.yaml -f compose.override.yaml
   --env-file .env` no projeto existente. Usar a infraestrutura já em execução ou
   subir os serviços habituais com `up -d` quando iniciar a homologação. A resolução
   dos arquivos lista `postgres`, `keycloak`, `minio`, `minio-init`, `rabbitmq` e
   `rabbitmq-init`. Usar as portas em loopback do PostgreSQL (5432), RabbitMQ (5672/15672),
   MinIO (9000/9001) e Keycloak (8081) (`http://localhost:8081/realms/argos-dev`).
   Conferir saúde, definições e políticas sem recriar filas, buckets, objetos ou volumes.
2. Executar o backend no host em 8080 com profile `local`, pelo roteiro do
   [README](../../README.md#compilar-e-executar-localmente). Usar os valores já
   disponíveis no `.env` para `DB_*`, a identidade RabbitMQ da API, o endpoint local
   e as variáveis de leitura do MinIO. Usar as chaves locais existentes quando
   precisar preservar tokens e HMAC em um reinício. Se a configuração habitual for
   efêmera, emitir um token novo antes de retomar chamadas dependentes.
3. Executar o argos-evidence no host com `cargo run --locked -p argos-evidence`.
   A porta confirmada é `127.0.0.1:8082`. Definir
   `ARGOS_EVIDENCE_JWKS_URL=http://127.0.0.1:8080/.well-known/jwks.json`,
   `ARGOS_EVIDENCE_STATE_DIR` privado e persistente, `MINIO_ENDPOINT` em 9000
   e `MINIO_BUCKET=argos-evidence`. Mapear as identidades de Evidências que já
   existem no `.env` (`MINIO_EVIDENCIAS_*` e `RABBITMQ_EVIDENCIAS_*`) para as
   variáveis `MINIO_ACCESS_KEY`, `MINIO_SECRET_KEY`, `RABBITMQ_USER` e
   `RABBITMQ_PASSWORD` do serviço. Reutilizar esse diretório ao reiniciar. Conferir
   `GET /health` e `GET /metrics` do serviço.
4. Iniciar a dashboard com `npm run dev` em `http://localhost:5173` e
   `VITE_DATA_SOURCE=api`. Usar o realm `argos-dev` e o cliente
   `argos-dashboard`. No Insomnia, usar os access tokens de contas fictícias pela
   autenticação vigente do Keycloak. Criar uma sessão de teste, aprovar um
   participante e obter token da prova e chave HMAC pelo heartbeat da T15.
5. Usar UUIDs exclusivos e JPEG sintético. No Insomnia, enviar um lote pela T20 com
   os campos de evidência e o HMAC do contrato, calculado com o vetor/gerador de teste.
   Enviar os bytes via `POST http://127.0.0.1:8082/evidence/{evidence_id}` com token
   da prova, `Content-Type: image/jpeg` e `X-Argos-Sha256`. Observar estado, alertas
   e GET no backend usando token institucional. Repetir nas duas ordens e para os
   papéis previstos. Confirmar que o arquivo abre na dashboard. Para print produzido
   pelo cliente em ambiente de teste, executar a etapa com a T25 quando disponível e
   registrar a eventual dependência na T42.
6. Executar falhas destrutivas de teste, conflito concorrente e indisponibilidade
   controlada em Testcontainers, com as versões e definições do projeto. O roteiro
   manual usa o Compose habitual, o mesmo banco/realm e as portas acima, com dados
   fictícios e sem coletar telas de alunos. O runner isolado da T22 não faz parte da
   homologação manual T23. Guardar somente artefatos sanitizados, sem tokens, segredos
   ou imagens de pessoas reais.

## 10. Plano de implementação

- [ ] Validar o contrato Q-09 com Nathan e resolver as decisões da §11.
- [x] Implementar a persistência do recibo e a reconciliação transacional. Cobrir
      invariantes da V2, fluxo de estados e dados anteriores em PostgreSQL.
- [x] Integrar o listener `PrintRegistrado` com recuperação do Modulith, e o consumidor
      AMQP com ack após commit, retry e DLQ. Exercitar o produtor real e duplicação.
- [x] Aplicar tratamento fora de ordem, alertas de servidor e rotina de recibos vencidos
      com P-01 e P-02. Cobrir reinício e concorrência.
- [x] Substituir a rota de exemplo pelo GET autorizado com leitura e resiliência MinIO.
      Cobrir identidade, regressão T21/T51 e disponibilidade.
- [x] Atualizar catálogo interno, OpenAPI, contrato de mensageria e documentação
      da T22. Registrar P-01 e P-02 nos três documentos da infra para revisão coordenada.
- [ ] Executar os testes planejados, o `./mvnw clean verify` e a homologação manual.
      Registrar evidências pela T42 e submeter os resultados para revisão.

### Arquivos previstos para a etapa de implementação

| Área | Arquivos ou pontos de alteração |
| --- | --- |
| Backend `evidence` | `evidence/pom.xml` e packages do módulo para listener, caso de uso, persistência de avisos e evidências, consulta de propriedade, controller HTTP e adapter S3. Reuso de `Evidencia`, `StatusEvidencia` e `JdbcReportEvidenceReader`. |
| Backend `monitoring` | `monitoring/src/main/java/br/edu/argos/monitoring/api/` para contexto e registro de alerta de evidência. Gravador de eventos de servidor e emissão de `AlertaGerado` existentes. Preservar `PrintRegistrado.java` e testes do produtor. |
| Backend `application` | Nova migration em `application/src/main/resources/db/migration/`. Composição da leitura MinIO e eventual adaptação de `ResilienceConfiguration.java` mantendo o Keycloak. Retirada do controller de exemplo em `application/src/main/java/br/edu/argos/contract/evidence/`. |
| Backend `realtime` | Regressão de `EventViews` e da projeção de alertas. Ouvinte da atualização do print original somente se P-06 for aprovada. |
| Contratos e testes | `docs/contracts/messaging.md`, `docs/openapi/openapi.json`, documentação de arquitetura e testes de contrato, segurança, integração e Modulith em `application/src/test/`. |
| Fonte de verdade compartilhada | `argos-infra/docs/project/contratos/eventos-e-integridade.md`, `docs/project/contratos/evidencias.md` e `docs/project/decisoes.md`. O produtor e sua documentação foram atualizados no argos-evidence. |

## 11. Dependências e decisões pendentes

As decisões aprovadas em 08/12/2026 e as pendências de alinhamento estão abaixo. O registro de decisões da infra
governa os contratos compartilhados (0312-Q15, 0312-Q17).

| Item | Tipo | Efeito | Estado |
| --- | --- | --- | --- |
| T22 / argos-evidence#1 | Dependência obrigatória | O produtor integrado em `develop` usa o contrato legado. A T22 com a extensão P-02 foi testada no Compose habitual. | T22 integrada. Addendum local, com PR e integração pendentes. |
| T20 Q-09 / Nathan | Contrato intermodular | A T23 consome o record aprovado em 05/12 e entregue no `develop`. | INTEGRADO |
| P-01 / 0312-Q2 | Prazo e tipo do alerta de arquivo sem evento | A equipe aprovou `evidence_event_missing` aos 10 min da primeira persistência do aviso pela API, com varredura a cada 30 s, sem reiniciar o prazo em reentregas. Classificar como alerta de servidor, com `evidence_id` para correlação e ocorrência na detecção. Conservar o alerta se houver reconciliação posterior. | APROVADA em 08/12 (0812-T23-P01), implementada e exercitada com a T22 real |
| P-02 / 0312-Q2 | Origem do aviso órfão e legado | A equipe aprovou a extensão aditiva com o `connection_id` da claim assinada, recuperado do journal. A API valida sessão, participação e conexão original. Recibos legados seguem conciliáveis e podem ser enriquecidos com origem comprovada. A retenção das pendências legadas ainda precisa de decisão. | APROVADA em 08/12 (0812-T23-P02), implementada e exercitada localmente. PRs e integração pendentes. |
| P-03 / RN-18 | Fronteira e recibo depois do prazo | Propõe-se `received` até o fim efetivo, `received_late` depois do fim até o limite inclusivo de 10 min, recusa persistida após o limite, sem mudar o estado da evidência. A [issue da T29](https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/19) menciona uma folga do token posterior aos 10 min. RN-18 e SPEC-014 Q-08 mandam conferir o prazo efetivo na API. A equipe precisa alinhar o texto da T29 com a fonte de verdade antes de usar essa folga como regra. | APROVADA em 08/12 conforme RN-18. Permanece a divergência documental da T29. |
| P-04 / DLQ | Falhas permanentes | Propõe-se a rejeição direta de recibo ilegível, inválido ou com conflito permanente conhecido, como em T20/T27. As falhas recuperáveis mantêm as três entregas da T08. Conflito descoberto depois de ack fica registrado no banco. | APROVADA em 08/12 |
| P-05 / HTTP e carga do alerta de integridade | Erros do conteúdo e dados do evento | Propõe-se `409` para conteúdo indisponível pelo estado, `503` para indisponibilidade do MinIO e `500` para objeto ausente/corrompido em evidência liberada, conforme §7.5. Para `evidence_inconsistent`, propor `data` com `evidence_id` e `event_id` do evento original, sem chave S3 ou bytes. O tipo do evento já está aprovado em PT-PD-04. | APROVADA em 08/12 |
| P-06 / atualização no stream | Projeção do print original com o stream aberto | A consulta atualiza imediatamente após commit e a dashboard recarrega ao reconectar. Propõe-se notificar `realtime` da mudança confirmada e reenviar o `Event` original, com o mesmo ID, no envelope existente (`alerta` ou `evento` conforme sua projeção). O mecanismo preserva o alerta de integridade separado e evita contar o original como novo alerta. Confirmar com T21/T26 antes de mudar a semântica de emissão. | VERIFICADA. REST e reconexão preservados. Atualização espontânea do original em stream aberto exige decisão específica. |
| P-07 / retroatividade | Eventos da T20 gravados antes do listener | Reconciliar sob demanda com aviso e evento inequívoco, conforme §7.2. Eventos históricos sem aviso conservam a projeção provisória da T21. | APROVADA sob demanda. Preenchimento geral sem aviso fora da entrega. |
| T25 / argos-client#13 | Homologação com print produzido pelo cliente | A T24 entrega eventos/HMAC, mas captura e upload não estão no SHA remoto auditado. Fluxo T20/T22 com JPEG sintético foi executado com as peças reais. | T25 ABERTA |
| Identificador 015 | Governança do índice | Preservar os links e decisões `015-*` da T20. Referenciar esta SPEC por `015 (T23/#15)` até a equipe confirmar a numeração definitiva. | PROPOSTA. Alocar SPEC-029 à T23, livre no checkout e no `develop` remoto consultado em 08/12, seguindo a convenção numérica do template. Manter o caminho e a entrada atuais até a revisão da equipe. |

A indisponibilidade do produtor ou um journal em gravação incerta pode deixar um objeto
sem recibo publicado. A T23 detecta ausência do evento para recibos efetivamente
recebidos. O risco operacional da T22 continua registrado no PR #8. Outro risco é o
ambiente habitual ter topologia ou permissões anteriores à T08. Verificar configuração
e saúde antes do ensaio manual. Eventual correção operacional depende de avaliação
própria, com preservação dos recursos existentes.

### Addendum P-02 com a T22

| Arquivo no argos-evidence | Mudança aplicada |
| --- | --- |
| `crates/argos-evidence/src/journal.rs` | Recupera o UUID da claim ES256 persistido na coluna SQLite, inclusive para linhas pendentes com JSON legado. Preserva o journal e o timestamp. |
| `crates/argos-evidence/src/publisher.rs` e `crates/argos-evidence/src/main.rs` | Serializa os seis campos no envio imediato e na recuperação, com o mesmo exchange, routing key, `message_id`, publisher confirms e política de reenvio. |
| `tests/runtime.py` | Verifica os seis campos, a ligação com a participação e recuperação após reinício a partir do payload de cinco campos. |
| `README.md` e `docs/specs/001-servico-evidencias.md` | Documentam o contrato e a recuperação de avisos anteriores. |

O campo é aditivo e obrigatório para o produtor atualizado. A API aceita ambas as
versões e valida a nova origem, inclusive quando o aviso legado já foi reconciliado.
A publicação do produtor atualizado deve ocorrer após a integração do consumidor
compatível. Cada repositório segue com seu próprio PR. Revisores de integrações
com leitores estritos devem conferir a aceitação do campo adicional.

Em P-06, a consulta de eventos entrega o estado após o commit e o Dashboard recarrega
o snapshot na reconexão. Um stream já aberto pode exibir o estado anterior do print
até a atualização do snapshot. A inconsistência gera o alerta existente em SSE.
Atualização espontânea do original exigiria um gatilho após commit com o mesmo ID,
mudança da semântica de emissão e regressão do som, contagem e filtros da T26.

## 12. Registro de implementação e validação

| Campo | Registro |
| --- | --- |
| Arquivos modificados | Backend: `evidence`, `monitoring`, bloqueio de leitura do fim efetivo em `sessions`, controller HTTP, configuração, V7, testes, OpenAPI e documentação. T22: journal, publicação, fixtures e documentação. Infra: três documentos da fonte de verdade para P-01 e P-02. |
| Comandos executados | Consultas GitHub de issues, PRs e SHAs. `./mvnw clean verify`, testes direcionados e regeneração do OpenAPI. Compose habitual, imagem T22 pelo Dockerfile versionado, API local 8080 e Vite 5173. |
| Testes executados | `./mvnw clean verify` com 991 testes, incluindo 11 de integração da T23, e suíte Rust com 19 testes, formatação e Clippy. Integração com PostgreSQL, RabbitMQ e MinIO e fluxo real T20/T22/API no Compose habitual. Conferir o [registro para T42](../testing/015-validacao.md). |
| Resultados observados | No fluxo real, ordem normal e invertida, reinício da API, igualdade e divergência de hash, autorização, recebimento tardio e recuperação do MinIO. Com a T22 real atualizada, a API recebeu a origem autenticada, a nova T22 recuperou o journal legado e o alerta de órfão foi publicado por SSE aos 613,971 s no ensaio completo. A reconciliação posterior preservou o alerta. |
| Evidências disponíveis | [Roteiro do Insomnia](../testing/015-insomnia.md), [matriz T42](../testing/015-validacao.md), JSON OpenAPI gerado, resultados da suíte Maven e SHAs da §1. |
| Divergências e limitações | Retenção das pendências legadas, folga mencionada pela T29 e revisão dos PRs permanecem abertas. TLS e print gerado pelo Cliente ARGOS são acompanhados separadamente. O GET autorizado foi repetido no Insomnia. A repetição integral do roteiro no Insomnia e a visualização na dashboard ficam para a homologação do responsável. |

## 13. Definition of Done

- [ ] SPEC aprovada e decisões compartilhadas registradas pela equipe.
- [x] Escopo da T23 implementado em conformidade com o grafo de módulos, a V2 e as políticas de acesso.
- [ ] Critérios de aceitação verificados, incluindo recibo da T22 real e homologação no ambiente habitual sem mocks das peças.
- [ ] Casos oficiais executados e registrados individualmente, com evidências para T42 e pendências externas documentadas.
- [ ] Contratos, catálogo, OpenAPI e análise estática revisados. CI e revisão humana registrados antes de encerrar a issue.
