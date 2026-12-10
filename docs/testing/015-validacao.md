# Validação da T23 para a T42

Branch `feature/modulo-evidence`. Revisão base do backend
`052572a69d66ebf7bd5c857e23d82ca9dcd203cf` e produtor T22
`92eda3c7c659a09f41e4243faab99ca80575110b`. O roteiro para reproduzir no
ambiente de desenvolvimento está no [Insomnia da T23](015-insomnia.md).
A matriz de precondições, passos e evidências está na
[SPEC da T23, §9](../specs/015-modulo-evidence.md#9-estratégia-de-testes).
Use só dados fictícios e resultados sanitizados.

## Cobertura por item da issue #15

| Item | Implementação e pendência |
| --- | --- |
| Formato `PrintRegistrado` | Ouvinte usa o record publicado pela T20 integrada, com recuperação pelo registry do Modulith. |
| Uma evidência por evento e hash não único | A V2 continua sendo a garantia de cardinalidade. A V7 acrescenta apenas recibos e índices de consulta. |
| Criação em `pending` | O UUID do evento determina o vínculo. A evidência preserva o ID, o hash declarado e a chave calculada. |
| Consumo, comparação do hash, `received` e `received_late` | Listener AMQP com ack após commit. A API usa o horário recebido no aviso e o fim efetivo da sessão conforme RN-18. |
| `inconsistent` e `evidence_inconsistent` | Transição e alerta de servidor no mesmo commit. O fluxo existente entrega o alerta por SSE. |
| Três entregas, 5 s e 15 s | O broker quorum conta as entregas pelo `x-delivery-count`. A terceira falha vai à DLQ pela topologia. Mensagem inválida vai diretamente à DLQ. |
| Aviso antes do evento e idempotência | Recibo durável e lock por evidência. O original pode completar um recibo legado mesmo após reinicialização. |
| Rótulo “Atrasada” | O contrato HTTP conserva `pending`. A dashboard continua calculando o rótulo após dois minutos. |
| Arquivo recebido sem evento | P-01 e P-02 aprovadas. A T22 publica a conexão autenticada. A API reconsulta o evento e pode emitir um único `evidence_event_missing` após dez minutos, na varredura de 30 s. Recibos de cinco campos sem vínculo ficam com diagnóstico operacional. A reconciliação tardia conserva o alerta. |
| Rota HTTP e MinIO | `GET /api/v1/evidence/{id}/content`, credencial própria da API, verificação de tamanho e SHA-256 e resiliência da T35. |
| Autorização | Matriz HTTP existente consulta o dono pelo evento, conexão, participação, sessão e identidade. Professor dono e coordenador podem ler. |

## Registros de execução em 08/12/2026

- **Unitário e contrato.** O parser cobre os cinco campos legados, o UUID no
  recibo novo e valores inválidos. A matriz HTTP da aplicação distinguiu papéis,
  propriedade e autenticação. O OpenAPI foi regenerado pelo teste
  `OpenApiDocumentTest` com `-Dargos.openapi.update=true`.
- **Integração automatizada.** A primeira rodada de `EvidenceIntegrationTest`
  passou 7 cenários com PostgreSQL, RabbitMQ quorum e MinIO reais em Testcontainers. A rodada seguinte aprovou também a recuperação da publicação interrompida do Modulith.
  Os recibos desta camada foram publicados pelo teste. O cenário de retry observou
  entregas 0, 1 e 2, intervalos de pelo menos 5 s e 15 s, DLQ com `delivery_limit`
  e nenhuma quarta entrega. O recibo ilegível chegou à DLQ com `rejected`.
- **Fluxo completo de serviços, por HTTP no ambiente habitual.** A API com profile
  `local`, a T22 real em 8082, o PostgreSQL habitual, RabbitMQ, MinIO e o Keycloak
  `argos-dev` processaram as requisições com JPEG sintético e PKCE. O cliente
  HTTP do ensaio executou os passos do roteiro e preservou o journal e os dados
  do Compose. A porta 5173 foi disponibilizada pelo Vite. A regressão da dashboard
  `npm test -- src/features/live/watch.test.ts` teve 5 testes aprovados, incluindo
  o limiar de 120.000/120.001 ms. A visualização no navegador fica para a
  homologação do responsável.
- **Cliente Windows/T25.** A captura e o upload gerados pelo Cliente ARGOS continuam
  bloqueados pela entrega da T25. O fluxo HTTP na linha anterior usou o Serviço
  de Evidências real para o upload.
- **Linha de base do backend.** Antes da extensão, `./mvnw clean verify` teve `BUILD SUCCESS` às 14h03
  de 08/12/2026 no horário de Fortaleza. Foram 989 testes, com zero falhas,
  erros ou ignorados. Os nove cenários de `EvidenceIntegrationTest` incluem a
  recuperação de uma publicação do Modulith e a leitura do fim efetivo com
  a sessão já carregada na transação. Spotless, Checkstyle, SpotBugs e a
  verificação Spring Modulith passaram. O JaCoCo gerou o relatório agregado
  em `application/target/site/jacoco-aggregate/`. Cobertura agregada de
  linhas de 6.968/7.298 e de decisões de 1.626/2.005. Em `evidence`, foram
  395/459 linhas e 121/184 decisões.
- **Backend com P-02.** `./mvnw clean verify` terminou às 14:51:10 em
  Fortaleza com `BUILD SUCCESS`. Os 68 relatórios Surefire somam 991 testes,
  com zero falhas, erros ou ignorados. Incluem 11 de
  `EvidenceIntegrationTest` e dois de `ReceiptMessageTest`.
  A primeira execução com P-02 encontrou três falhas em verificações
  assíncronas ou sensíveis à carga. A segunda passou com a espera por linha
  persistida, prazos de verificação maiores na DLQ e timeouts equivalentes
  aos padrões de produção no teste de MinIO.
- **Suíte Rust do addendum.** `cargo fmt --all -- --check`, `cargo clippy
  --workspace --all-targets --locked -- -D warnings` e `cargo test --workspace
  --locked` passaram em contêiner de toolchain. Foram 19 testes Rust. A suíte
  cobre o JSON de seis campos, novos registros, o journal legado e a exclusão
  de avisos confirmados da recuperação. A integração com RabbitMQ e MinIO
  abaixo usou o Compose habitual.
- **Ajustes de regressão.** A execução intermediária detectou fixtures que
  tratavam EVIDENCE como rota de exemplo ou sem lookup, que contavam as
  tabelas e FKs antes da V7 e que inseriam evidência na T28 em concorrência com
  o novo produtor. O teste de segurança simula explicitamente lookup ausente.
  A fixture do histórico usa um recibo AMQP do formato T22 e a suite da T06
  verifica a V7 sem relaxar as restrições existentes.


### Evidência do fluxo completo

Sessão sintética `23e29edb-4f9c-4f6b-b810-1103a451fac4`. SHA-256 do JPEG
`68f74f4179d1563e899f52aaea3716961db8c9f5dc67a2c2e37b5084a4319059`.

| Ensaio HTTP no próprio Compose | Resultado observado |
| --- | --- |
| T20 → T22 → API e papéis | Evidência `6214b881-45cd-42bf-bda9-9bc70d4ff914`. T20 `202`, upload `201`, reenvio `200` e um único recibo reconciliado no PostgreSQL. Dono e coordenador receberam `200 image/jpeg` com `no-store` e bytes idênticos. Professor alheio e participante receberam `403`. Sem token ou com token da prova, `401`. |
| Aviso primeiro, reinício da API e imagens iguais | Aviso de `2622de90-937c-4576-a6b6-26377270c313` persistido antes da existência da evidência. A API reiniciou e reconciliou o evento após a volta. Os dois IDs retornaram o JPEG de mesmo SHA-256. |
| Hash declarado divergente | Evidência `7e5bb1a1-1326-4aae-ac00-9c121a244063`. Upload `201`, repetição `200`, estado `inconsistent`, um alerta `evidence_inconsistent` persistido e GET `409`. |
| Retry desde o upload T22 | Evidência `701464da-6349-4617-8487-d0a966999474`. Upload `201`, três entregas, intervalos de 5,015 s e 15,015 s, DLQ com `delivery_limit` e recibo ausente no banco. A função e o gatilho de ensaio foram retirados após o teste. |
| Pós-encerramento | Evidência `51c9b71f-8250-4b0e-b394-1ec5802538f6`. Upload após o encerramento efetivo, dentro da janela. Estado `received_late` e JPEG entregue. |
| Indisponibilidade do MinIO | Com o serviço parado, GET autorizado `503`, `Retry-After: 10`, GET de sessão `200` e leitura por professor alheio `403`. Após reiniciar o MinIO, GET do dono voltou a `200`. |

O JAR gerado pela suíte de linha de base também foi executado na porta 8080. O dono e o
coordenador recuperaram o mesmo JPEG sintético já gravado no Compose habitual,
com `Cache-Control: no-store`.

### Addendum com a T22 atualizada

| Ensaio no Compose habitual | Resultado observado |
| --- | --- |
| Upload com origem autenticada antes do evento | Evidências `9cf64cdf-5bcf-40a5-a60b-0c6f27b02dba` e `c057afba-f840-4b57-b9e4-f0c8117fba2c`. Mesmo UUID na claim e no recibo persistido. Antes do evento, só aviso. Após a T20, estado `received`, bytes iguais e acesso restrito ao dono e coordenador. A segunda evidência continuou sem alerta de órfão após o prazo de dez minutos. |
| Recuperação a partir da versão anterior | Evidência `6a9fcd1d-5a2d-4a27-b577-7cba9f56e975`. Com RabbitMQ parado, a T22 anterior respondeu `503` e gravou o payload de cinco campos como `STORED`. Com o broker restaurado e o mesmo SQLite aberto pela nova versão, a API persistiu o UUID da claim e os dados originais, inclusive `received_at`. O payload continuou igual no journal, o estado avançou para confirmado e o upload repetido respondeu `200`. |
| Prazo real após reinício | Evidência `b203520b-366e-4122-a94c-58f0ba1039ce`. Primeiro aviso às 14:22:32,191 e alerta `591694de-62c8-4052-a564-9b89b6a2cbd1` às 14:32:43,532 em Fortaleza, após 611,341 s. Reenvio e reinício da API conservaram o horário inicial. O PostgreSQL registrou um alerta de servidor com a conexão correta. |
| Prazo real, SSE e reconciliação posterior | Evidência `7ffe69dd-2e49-477c-bf9d-ac3271de35e1`. Primeiro aviso às 14:38:16,887 em Fortaleza. Após reinício e reenvio, o horário permaneceu igual. Aos 360,510 s ainda não havia alerta nem linha em `evidencias`. Aos 613,971 s chegou o alerta `8c49e2d8-37ad-42d8-99aa-803eea4bec0a` pelo SSE existente. A T20 aceitou depois o evento original, o estado passou a `received`, o GET devolveu o JPEG e o mesmo alerta permaneceu. Nenhum horário foi ajustado neste ensaio. |
| JAR da suíte final e Insomnia | A API compilada por `clean verify` conciliou o upload real `f3b9d2ce-076c-4103-a763-468796f15c29`. O coordenador consultou o JPEG do ensaio do alerta. No Scratch Pad local do Insomnia 12.5.0, o GET do JPEG de `c057afba-f840-4b57-b9e4-f0c8117fba2c` retornou `200 OK` ao professor dono com token do Keycloak habitual. As demais requisições integradas desta etapa foram executadas pelo roteiro HTTP automatizado no mesmo ambiente. |

## Matriz de resultados T42

A automação abaixo se refere ao backend, com peças reais e massa sintética.
A última coluna registra etapas adicionais ainda abertas, quando aplicáveis.

| Caso | Automação do backend | Compose habitual por HTTP | Validação restante ou evidência |
| --- | --- | --- | --- |
| CT-058 | PASS | Reconciliado e consultado | Vínculo com evento, participação e conexão conferido por SQL na integração. |
| CT-061 | PASS na API | PASS na API | Abrir na dashboard no roteiro manual. |
| EVD-003 | PASS | Parcela de estado e vínculo verificada | Vínculos SQL com IDs originais exercitados no teste. |
| EVD-004 | PASS na API | PASS na API | Visualização pelo professor no navegador. |
| EVD-008 | PASS na API | PASS na API | Visualização pelo coordenador na dashboard. |
| EVD-009 | PASS | PASS | GET de outra sessão negado, inclusive com MinIO parado no ensaio local. |
| EVD-014 | PASS | PASS | Recibo durável e reconciliação após reinício real. |
| EVD-020 | PASS | PASS | Estado, alerta de servidor, SSE na automação e GET 409. |
| MQ-008 | Processo do consumidor verificado | PASS T20/T22/API | Upload real, UUID da claim, persistência e consulta. Recuperação do journal com a T22 anterior e a atual. |
| NFR-13 | Parcela HTTP/S3 executada | Parcela local executada | A EXECUTAR para evidência de TLS fora do loopback e validação completa da proteção em trânsito. |
| NFR-15 | PASS | PASS | IDs e metadados após duplicação, ordem invertida e reinício. |
| NFR-17 | PASS | PASS | Objeto recuperado da T22 e metadados no PostgreSQL. |
| NFR-22B | PASS | PASS na persistência e API | Um alerta de servidor por evidência. SSE verificado pela automação. |
| DER-008 | PASS | Coberto pela automação | FK, unicidade do evento e SHA-256 repetido aceito. |
| EVD-022 | PASS | PASS | Dois IDs de evidência e duas chaves para o mesmo JPEG. |

A execução de Retry/DLQ manual no console pode ser repetida pelo roteiro.
O ensaio do alerta de órfão usa a T22 real, a primeira persistência e o ciclo
do servidor. A divergência documental da T29, a retenção de avisos legados sem
origem comprovável e a atualização espontânea do evento original em um SSE já
aberto permanecem registradas na SPEC.

### Repetir as suítes

Em `argos-backend`, com Docker disponível para os Testcontainers:

~~~sh
./mvnw clean verify
./mvnw -pl application -am test \
  -Dtest=EvidenceIntegrationTest,ReceiptMessageTest \
  -Dsurefire.failIfNoSpecifiedTests=false
~~~

A suíte integral também verifica migrações da T06, topologia e DLQ da T08,
recepção da T20, projeções e SSE da T21, relatórios da T27, histórico da T28
e resiliência e métricas da T35-backend. Os testes dirigidos usam mensagens
controladas do RabbitMQ para distinguir cinco e seis campos, origem ausente
ou divergente, alerta único em duas varreduras concorrentes e entrega após
falha recuperável. Para esses cenários controlados, a suíte usa seu PostgreSQL
descartável. O roteiro do Compose usa o relógio e os horários reais.

Em `argos-evidence`, com o toolchain Rust do projeto:

~~~sh
cargo fmt --all -- --check
cargo clippy --workspace --all-targets --locked -- -D warnings
cargo test --workspace --locked
~~~

Em `argos-infra`, as alterações são documentais. A configuração habitual
foi validada com:

~~~sh
docker compose -f compose.yaml -f compose.override.yaml --env-file .env config --quiet
~~~

## Arquivos da entrega

### argos-backend

| Alteração | Caminho |
| --- | --- |
| Atualizado | `README.md` |
| Atualizado | `application/src/main/java/br/edu/argos/contract/evidence/EvidenceController.java` |
| Atualizado | `application/src/main/resources/application.yml` |
| Novo | `application/src/main/resources/db/migration/V7__evidence_receipts.sql` |
| Atualizado | `application/src/test/java/br/edu/argos/contract/OpenApiDocumentTest.java` |
| Novo | `application/src/test/java/br/edu/argos/evidence/messaging/EvidenceIntegrationTest.java` |
| Novo | `application/src/test/java/br/edu/argos/evidence/messaging/ReceiptMessageTest.java` |
| Atualizado | `application/src/test/java/br/edu/argos/persistence/PostgreSQLDerConstraintsTest.java` |
| Atualizado | `application/src/test/java/br/edu/argos/persistence/PostgreSQLMigrationIntegrationTest.java` |
| Atualizado | `application/src/test/java/br/edu/argos/security/ApiAuthorizationMatrixTest.java` |
| Atualizado | `application/src/test/java/br/edu/argos/security/CurrentUserTest.java` |
| Atualizado | `application/src/test/java/br/edu/argos/security/OutsideLocalProfileTest.java` |
| Atualizado | `application/src/test/java/br/edu/argos/security/SecurityTestJwtTest.java` |
| Atualizado | `application/src/test/java/br/edu/argos/security/SessionOwnershipFailClosedTest.java` |
| Atualizado | `application/src/test/java/br/edu/argos/sessions/HistoryAndCoordinationIntegrationTest.java` |
| Novo | `application/src/test/java/br/edu/argos/support/ExampleEvidence.java` |
| Removido | `application/src/test/java/br/edu/argos/support/ExampleSessionOwners.java` |
| Atualizado | `application/src/test/java/br/edu/argos/support/TestStorage.java` |
| Atualizado | `application/src/test/java/br/edu/argos/support/WithoutDatabase.java` |
| Atualizado | `docs/architecture/dependencies.md` |
| Atualizado | `docs/architecture/modules.md` |
| Atualizado | `docs/contracts/messaging.md` |
| Atualizado | `docs/openapi/openapi.json` |
| Atualizado | `docs/specs/015-modulo-evidence.md` |
| Atualizado | `docs/specs/README.md` |
| Novo | `docs/testing/015-insomnia.md` |
| Novo | `docs/testing/015-validacao.md` |
| Atualizado | `evidence/pom.xml` |
| Novo | `evidence/src/main/java/br/edu/argos/evidence/api/EvidenceContent.java` |
| Novo | `evidence/src/main/java/br/edu/argos/evidence/domain/EvidenceReceipt.java` |
| Novo | `evidence/src/main/java/br/edu/argos/evidence/domain/InvalidEvidenceReceipt.java` |
| Novo | `evidence/src/main/java/br/edu/argos/evidence/messaging/EvidenceReceiptListener.java` |
| Novo | `evidence/src/main/java/br/edu/argos/evidence/messaging/EvidenceRecovery.java` |
| Novo | `evidence/src/main/java/br/edu/argos/evidence/messaging/PrintListener.java` |
| Novo | `evidence/src/main/java/br/edu/argos/evidence/messaging/ReceiptMessage.java` |
| Novo | `evidence/src/main/java/br/edu/argos/evidence/persistence/JdbcEvidenceStore.java` |
| Atualizado | `evidence/src/main/java/br/edu/argos/evidence/persistence/entities/Evidencia.java` |
| Novo | `evidence/src/main/java/br/edu/argos/evidence/ports/EvidenceFiles.java` |
| Novo | `evidence/src/main/java/br/edu/argos/evidence/ports/EvidenceStore.java` |
| Novo | `evidence/src/main/java/br/edu/argos/evidence/storage/S3EvidenceFiles.java` |
| Novo | `evidence/src/main/java/br/edu/argos/evidence/usecases/EvidenceOwners.java` |
| Novo | `evidence/src/main/java/br/edu/argos/evidence/usecases/ReadEvidenceContent.java` |
| Novo | `evidence/src/main/java/br/edu/argos/evidence/usecases/ReconcileEvidence.java` |
| Novo | `monitoring/src/main/java/br/edu/argos/monitoring/api/EvidenceAlerts.java` |
| Novo | `monitoring/src/main/java/br/edu/argos/monitoring/api/EvidenceEventDirectory.java` |
| Atualizado | `monitoring/src/main/java/br/edu/argos/monitoring/domain/ServerEvent.java` |
| Novo | `monitoring/src/main/java/br/edu/argos/monitoring/persistence/JdbcEvidenceEventDirectory.java` |
| Novo | `monitoring/src/main/java/br/edu/argos/monitoring/usecases/PublishEvidenceAlerts.java` |
| Atualizado | `sessions/pom.xml` |
| Atualizado | `sessions/src/main/java/br/edu/argos/sessions/api/SessionMonitoring.java` |
| Atualizado | `sessions/src/main/java/br/edu/argos/sessions/persistence/JpaSessionStore.java` |
| Atualizado | `sessions/src/main/java/br/edu/argos/sessions/ports/SessionStore.java` |
| Atualizado | `sessions/src/main/java/br/edu/argos/sessions/usecases/SessionMonitoringService.java` |

### argos-evidence

| Alteração | Caminho |
| --- | --- |
| Atualizado | `crates/argos-evidence/src/journal.rs`, `publisher.rs` e `main.rs` |
| Atualizado | `tests/runtime.py` |
| Atualizado | `README.md` e `docs/specs/001-servico-evidencias.md` |

### argos-infra

| Alteração | Caminho |
| --- | --- |
| Atualizado | `docs/project/contratos/eventos-e-integridade.md` |
| Atualizado | `docs/project/contratos/evidencias.md` |
| Atualizado | `docs/project/decisoes.md` |

## Commits, PRs e ordem proposta

| Repositório e branch | Commit sugerido | Título do PR | Descrição sugerida |
| --- | --- | --- | --- |
| `argos-infra` · `docs/t23-contrato-recibo-evidencia` | `docs: registrar decisões P-01 e P-02 da T23` | **[Docs] Registrar contrato de recibo e alerta de evidência órfã** | Registra os 10 min desde a primeira persistência, o ciclo de 30 s e o UUID autenticado da T22. Descreve a compatibilidade legada e a retenção ainda em decisão. Refs argos-backend#15. |
| `argos-backend` · `feature/modulo-evidence` | `feat(evidence): reconciliar recibos e servir evidências autorizadas` | **[Feature] Implementar reconciliação e consulta de evidências (T23)** | Vincula declarações da T20 e recibos da T22, valida a origem, grava os alertas de integridade, lê JPEG com autorização e documenta a validação. Aceita o recibo legado e a revisão aditiva. Refs #15. |
| `argos-evidence` · `feature/connection-id-evidence-receipt` | `feat: incluir conexão autenticada no recibo de evidência` | **[Feature] Publicar connection_id nos recibos AMQP da T22** | Acrescenta o UUID da claim persistida ao envio e à recuperação de pendências do journal original. Inclui teste do contrato e da recuperação. Refs #1 e argos-backend#15. |

Revisar primeiro o contrato compartilhado com Murilo e conferir a base do PR
documental com o `develop` atual do argos-infra. Integrar o backend compatível antes
de publicar a versão produtora da T22. A revisão do produtor deve incluir o
ensaio de recuperação do mesmo journal. Após a homologação e o CI, os responsáveis
podem marcar os casos na issue #15 e registrar os resultados na T42.
