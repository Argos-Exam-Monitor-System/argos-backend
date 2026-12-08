# SPEC-019 — T29 · Rotinas agendadas

## Metadados

| Campo | Valor |
| --- | --- |
| Identificador da spec | 019 |
| Issue | #19 — T29 · Rotinas agendadas |
| Link da issue | [argos-backend#19](https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/19) |
| Status | APROVADA |
| Versão da especificação | 0.1.0 |
| Responsável | @vix-git, conforme o planejamento da issue |
| Dependências | #15 (T23), obrigatória e integrada. T06, T08, T13, T15, T20, T22, T27, T35-backend, T48 e T52 fornecem comportamento ou infraestrutura já consultados. T25 condiciona a homologação com captura nativa. |
| Fontes documentais | [Fonte de verdade](https://github.com/Argos-Exam-Monitor-System/argos-infra/tree/5d86f1ae746a115881bcaf7141b15826d7cda406/docs/project), [Plano de Testes 5.6](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/5d86f1ae746a115881bcaf7141b15826d7cda406/docs/project/testes/plano-de-testes.md) e [Estratégia de Testes vigente](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/5d86f1ae746a115881bcaf7141b15826d7cda406/docs/project/testes/estrategia-de-testes.md). Em 08/12/2026, o original versionado da Estratégia ainda se identifica como 5.5. Os casos, prioridades e resultados esperados vêm do Plano 5.6. |

## 1. Contexto

A T23 fecha a associação entre evento e recibo AMQP, inclusive quando chegam fora de ordem. Uma evidência fica pendente indefinidamente quando a API nunca recebe o aviso. O banco também ainda acumula eventos, evidências e relatórios vencidos, enquanto a T08 provisiona a expiração dos objetos de forma independente.

### 1.1 Repositórios verificados em 08/12/2026

| Repositório | Branch e SHA no checkout local | SHA de `develop` no GitHub |
| --- | --- | --- |
| argos-backend | `feature/rotinas-agendadas` e `develop` em `9286fe37e8c3aa2f838c44b51a08ada1335c0ec8` | `9286fe37e8c3aa2f838c44b51a08ada1335c0ec8` |
| argos-infra | `develop` em `5d86f1ae746a115881bcaf7141b15826d7cda406` | `5d86f1ae746a115881bcaf7141b15826d7cda406` |
| argos-evidence | `develop` em `ccb8fa7df9034111866e526a6e65bff53a788431` | `ccb8fa7df9034111866e526a6e65bff53a788431` |
| argos-report | `develop` em `6a57a370582dc753041f670d780ecd50da11a9cc` | `6a57a370582dc753041f670d780ecd50da11a9cc` |
| argos-dashboard | `develop` em `0fe8b727a332da5e7f7c6f169c4d92b6d20730ce` | `0fe8b727a332da5e7f7c6f169c4d92b6d20730ce` |
| argos-client | `develop` em `906dcb4d3126dbe11c9d3252f0fa58c3d87e2f71` | `5da8cfff68d2b540467358fc8fbc373d0a1f5612` |

A #19 está aberta. Foram lidos corpo, comentários e linha do tempo das issues #19 e #15. Ambas tinham zero comentários na consulta. As decisões posteriores sobre a dependência aparecem nos PRs e em `docs/project/decisoes.md`. O identificador `019` está livre no checkout e na listagem remota de `develop`. A SPEC da T23 ainda está em [015 (T23/#15)](015-modulo-evidence.md). A numeração `029` continua proposta naquela spec, sem renumeração definitiva publicada na base consultada. O registro local da T23 ainda descreve a integração como pendente. Os merges desta auditoria atualizam o diagnóstico de dependência para a T29. A [015 da T20](015-eventos-recepcao-fila-e-alertas.md) é outro documento.

### 1.2 Dependências e comportamento disponível

| Peça | Diagnóstico e impacto |
| --- | --- |
| T23 e P-01/P-02 | #15 fechada. O merge [backend#54](https://github.com/Argos-Exam-Monitor-System/argos-backend/pull/54) está no HEAD da branch de trabalho. O código tem `ReconcileEvidence`, `EvidenceReceipt`, `EvidenceStore`, `JdbcEvidenceStore`, `EvidenceFiles`, `S3EvidenceFiles`, V7 e recuperação de publicações. `EvidenceRecovery` verifica a cada 30 s avisos sem evento. P-01 fixa 10 min desde a primeira persistência do aviso na API e alerta único quando a origem é comprovável. P-02 acrescenta a conexão autenticada e admite legado de cinco campos com vínculo inequívoco. [infra#61](https://github.com/Argos-Exam-Monitor-System/argos-infra/pull/61) integrado e decisões `0812-T23-P01` e `0812-T23-P02` publicadas. |
| T22 | [evidence#1](https://github.com/Argos-Exam-Monitor-System/argos-evidence/issues/1) fechada. [evidence#10](https://github.com/Argos-Exam-Monitor-System/argos-evidence/pull/10) integrado ao `develop`. `publisher.rs` inclui o `connection_id` autenticado recuperado do journal inclusive ao republicar. A API confere a chave e, quando há evento, a conexão original. `storage.rs` e `journal.rs` têm garantias diferentes, detalhadas em 7.2. |
| T20, T13 e T15 | T20 integrada pelo [backend#47](https://github.com/Argos-Exam-Monitor-System/argos-backend/pull/47). A V4 guarda a declaração de evidência, e `PrintRegistrado` dá o vínculo original à T23. A T13 persiste o fim efetivo. A T15 emite o token da prova a partir do horário-limite. [SPEC da T20](015-eventos-recepcao-fila-e-alertas.md), [SPEC-011](011-sessoes-ciclo-de-vida.md), [SPEC-014](014-heartbeat-blacklist-assinada-e-token-da-prova.md). |
| T25 e dashboard | [client#13](https://github.com/Argos-Exam-Monitor-System/argos-client/issues/13) aberta. O remoto contém a [T24 (PR #25)](https://github.com/Argos-Exam-Monitor-System/argos-client/pull/25) e a [T11 (PR #26)](https://github.com/Argos-Exam-Monitor-System/argos-client/pull/26). A comparação dos commits mostra decisões de quando pedir print e eventos de monitoramento, sem entrega do JPEG, fila de prints ou integração de upload da T25. Nenhuma branch ou PR da T25 apareceu na consulta. A dashboard já renderiza `not_received`, `received_late` e `inconsistent`. O rótulo `Atrasada` é calculado com `pending` há mais de 2 min. JPEG sintético e T22 real permitem validar o fluxo de backend sem esperar a captura nativa. |
| T27 e T48 | [backend#22](https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/22) fechada, [backend#51](https://github.com/Argos-Exam-Monitor-System/argos-backend/pull/51) e [infra#56](https://github.com/Argos-Exam-Monitor-System/argos-infra/pull/56) integrados. A [SPEC-022](022-relatorios-na-api.md) usa publicação persistente, estados monotônicos e conclusão com recibo da V5. [report#1](https://github.com/Argos-Exam-Monitor-System/argos-report/issues/1) fechada, e o código do [PR #10](https://github.com/Argos-Exam-Monitor-System/argos-report/pull/10) está no `develop` consultado. O [PR #14](https://github.com/Argos-Exam-Monitor-System/argos-report/pull/14), sincronizado pelo PR #18, corrige o caso de `pending` após falha anterior à reserva ([report#13](https://github.com/Argos-Exam-Monitor-System/argos-report/issues/13)). A recuperação da geração também depende das rotas da reserva e do bucket temporário. |
| T06, T52 e T35-backend | V2 da [SPEC-009](009-migracao-v2-modelo-relacional.md) e [backend#34](https://github.com/Argos-Exam-Monitor-System/argos-backend/pull/34) presentes. T52 integrada pelo [backend#46](https://github.com/Argos-Exam-Monitor-System/argos-backend/pull/46), com V6 e auditoria append-only da [SPEC-027](027-modulo-auditoria.md). T35-backend integrada pelo [backend#52](https://github.com/Argos-Exam-Monitor-System/argos-backend/pull/52), com Retry e CircuitBreaker da [SPEC-020](020-metricas-resiliencia-api.md), usados no adaptador de evidência. |
| T08 | A [SPEC-011 da infra](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/5d86f1ae746a115881bcaf7141b15826d7cda406/docs/specs/011-filas-dlq-object-lock-retencao.md), `minio/provision.sh`, `minio/policies/` e `rabbitmq/provision.sh` confirmam a política da API, o lifecycle dos buckets definitivos e a topologia quorum da T23. O [DBML rev. 3](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/5d86f1ae746a115881bcaf7141b15826d7cda406/docs/project/modelo-de-dados/der-rev3.dbml) tem V4/V5. Para o schema efetivo, complementar com Flyway V1–V7, inclusive V6 da auditoria e V7 dos avisos. |

## 2. Objetivo

Executar automaticamente a conferência das evidências pendentes a partir de dez minutos do fim efetivo da sessão e o expurgo diário dos registros vencidos de eventos, evidências e relatórios. A decisão de ausência exige prova de que o objeto falta. O recebimento confirmado preserva origem, integridade e janela autorizada.

## 3. Escopo

- Seleção persistente das evidências elegíveis, conferência do objeto, reaproveitamento da reconciliação da T23 e transição para `not_received` por ausência comprovada.
- Aplicação de RN-18 aos avisos processados depois da conferência. Preservação e reavaliação de falhas recuperáveis.
- Expurgo relacional em lotes, com ordem referencial, recuperação após falha, controle de concorrência e contagens estruturadas.
- Validação automatizada com relógio controlado e serviços descartáveis. Homologação manual no ambiente habitual e evidências rastreáveis para T42.

## 4. Fora do escopo

- Rotas administrativas para disparar rotinas, novos estados públicos, novas mensagens AMQP e notificações SSE específicas de atualização da evidência. A T23 já registra a limitação de atualização espontânea do print em um SSE aberto. Validar a projeção em uma consulta nova.
- Captura nativa e fila de prints da T25, mudanças visuais na dashboard, alterações nas políticas de uso do token e nova infraestrutura de agendamento.
- Remoção de objetos e versões pela API, limpeza do bucket temporário da T48, do journal SQLite da T22, de DLQs e do registro global de publicações Modulith.
- Nesta etapa SDD, código funcional, migrations, alterações em repositórios auxiliares, produção e operações de publicação ou integração Git.

## 5. Rastreabilidade

| Tipo | Identificadores aplicáveis | Fonte e observação |
| --- | --- | --- |
| Requisitos funcionais | RF-15, RF-36, RF-40 | Encerramento, vínculo de print e fluxo de recebimento. [Requisitos vigentes](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/5d86f1ae746a115881bcaf7141b15826d7cda406/docs/project/requisitos/requisitos.md). |
| Requisitos não funcionais | RNF-07, RNF-10, RNF-13 a RNF-15, RNF-17, RNF-22, RNF-23, RNF-25, RNF-28, RNF-32 | Idempotência, histórico, autorização, vínculo, armazenamento, integridade, estados, proteção, limites e retenção. |
| Regras e decisões | RN-18, PT-PD-02, PT-PD-04, PT-PD-07, 0312-Q8, API-Q-09, 0812-T23-P01/P02, 0612-bucket-temporario, 0612-reservas, 022-P-02/P-03, INF-I6 | [Registro vigente](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/5d86f1ae746a115881bcaf7141b15826d7cda406/docs/project/decisoes.md). |
| Casos de uso | Encerrar sessão e consultar evento/evidência da sessão | Fluxos identificados pelas rotas existentes e RF-15, RF-40 e RNF-23. |
| Casos de teste obrigatórios | EVD-015, NFR-23, NFR-32, TRN-18 | [Plano 5.6](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/5d86f1ae746a115881bcaf7141b15826d7cda406/docs/project/testes/plano-de-testes.md). Matriz individual em 9.1. EVD-016, EVD-017, EVD-020 e DER-012 orientam regressões complementares. |

## 6. Regras de negócio

### 6.1 Três prazos com marcos próprios

- `T_fim` é `sessoes_avaliacao.finalizado_em` da sessão finalizada. No fim manual é o instante gravado pela T13. No automático é o horário-limite gravado como fim, inclusive se o agendador rodar depois. Encerramento da conexão, troca de máquina e horário de consumo de `SessaoEncerrada` têm outros significados.
- Seleção da T29 a partir de `T_fim + PT10M`, inclusive, com consulta persistente da sessão e do estado. Aplicar RN-18 ao recebimento. O evento da captura pós-encerramento deve ter ocorrido antes de `T_fim` para que seu envio tardio seja aceito.
- `evidence_event_missing` é o caso inverso, com arquivo avisado e evento ausente. O prazo da P-01 parte de `avisos_evidencias.primeiro_aviso_em`. O rótulo `Atrasada` usa 2 min de `pending` na dashboard. Nenhum dos dois aciona a conferência da T29.

### 6.2 Fim efetivo, token, armazenamento e aviso (proposta P-01)

A T15 emite `proof_token.exp = horario_limite vigente na emissão + PT10M`. A T22 valida antes do recebimento do corpo, com tolerância de expiração zero e rejeição quando `now >= exp` em segundos. Um token emitido antes do encerramento manual antecipado pode passar na T22 depois de `T_fim + PT10M`. Um token anterior a uma alteração do horário-limite conserva o `exp` original. A operação iniciada com token válido também pode concluir o multipart após o fim da janela. A T22 não consulta o fim efetivo nem a lista de pendências na API. A T23 faz a última verificação temporal, hoje com `receipt.receivedAt()`.

A RN-18 e a P-03 da T23 aprovada em 08/12 limitam a aceitação a dez minutos após o fim efetivo. A #19 também pede print armazenado depois da conferência dentro da folga do token. No encerramento antecipado a folga residual existe no JWT, mas conflita com RN-18. No automático o `exp` usual coincide com o limite, com autenticação estritamente anterior ao `exp`. Proposta para aprovação: manter RN-18 e a validade do JWT, interpretar o recebimento posterior permitido como **processamento tardio de armazenamento elegível** e alinhar a redação da issue antes de implementar. A equipe precisa confirmar que a fronteira de negócio se refere à gravação concluída. O horário de autenticação, a hora inicial do journal, a conclusão no MinIO e a entrega AMQP podem divergir. Para armazenamento realmente posterior ao prazo, manter ou registrar `not_received` somente se a evidência ainda for elegível e estiver comprovado que aquele objeto não estava disponível no prazo. A recusa do aviso pela T23 preserva o diagnóstico e o estado. O objeto segue o lifecycle.

| Situação comprovada | Estado a aplicar a `pending` ou corrigir após conferência |
| --- | --- |
| JPEG íntegro e gravação até `T_fim`, inclusive | `received` (`recebida`), ainda que o aviso chegue depois do prazo. |
| JPEG íntegro e gravação depois de `T_fim` até `T_fim + PT10M`, inclusive, para captura de evento anterior ao fim | `received_late` (`recebida_com_atraso`), pelo horário da gravação. Um aviso entregue depois dos dez minutos permanece conciliável. |
| Objeto verificável com SHA-256 diferente do declarado no evento, dentro da janela aplicável | `inconsistent` (`inconsistente`) e um alerta `evidence_inconsistent` pelos mecanismos da T23. |
| Ausência comprovada de objeto na chave prevista, a partir de `T_fim + PT10M`, sem recebimento válido já comprovado | `pending → not_received` (`pendente → nao_recebida`). |
| Erro técnico, acesso negado, relógio/precisão insuficiente, origem ambígua ou outro resultado inconclusivo | Preservar o estado e repetir a conferência quando recuperável. |
| Já `received`, `received_late` ou `inconsistent` | Preservar. O recebimento de um aviso genuíno posterior deve seguir as regras de identidade e duplicidade da T23. |

Hoje `ReconcileEvidence.reconcile` encerra o tratamento de qualquer estado diferente de `pendente`, marcando o aviso reconciliado. A mudança necessária para corrigir `not_received` é permitir somente a transição comprovada para `received`, `received_late` ou `inconsistent`. Se o aviso tardio for rejeitado, a evidência continua `not_received`. A varredura normal busca `pending`. Uma finalização multipart pode competir com a consulta de ausência no limite inclusivo. A proposta contempla uma reverificação limitada e persistente de `not_received` recém-marcadas, com a mesma prova e sem depender de aviso, para esse caso de fronteira. A duração dessa recuperação exige aprovação em P-01. Avisos válidos podem corrigir o estado mesmo após essa reverificação. Um `PrintRegistrado` processado tardiamente cria uma pendência que entra na próxima busca, a partir do fim já gravado.

### 6.3 Idade de retenção (proposta P-03)

RNF-32 fixa 180 dias e o Plano 5.6 exige remover registros com mais de 180 dias. O instante de referência é capturado uma vez por ciclo diário. Calcular `corte = agora - Duration.ofDays(180)`, em UTC (180 × 24 h). Usar `referência < corte` em `TIMESTAMPTZ`. No limite exato, preservar. Testar a precisão de microssegundo do PostgreSQL.

| Entidade | Campo ou expressão proposta | Justificativa |
| --- | --- | --- |
| `eventos` | `recebido_em` | Reflete o registro na API e preserva 180 dias mesmo para evento do cliente recebido depois de sua ocorrência, como permite RNF-24. `ocorrido_em` registra a atividade. |
| `evidencias` | `GREATEST(criado_em, COALESCE(recebida_em, criado_em))` | `criado_em` cobre evidência sem recebimento. `recebida_em` protege evidência recebida após o registro. Se o evento chegar depois do arquivo, vale a criação do registro, que é posterior. |
| `relatorios` | `GREATEST(solicitado_em, COALESCE(gerado_em, processamento_iniciado_em, solicitado_em))` para estados terminais | `solicitado_em` existe em todos os estados. `gerado_em` protege um PDF gerado após pedido antigo. Para `failed`, usar também o início do processamento quando preenchido. O schema carece de uma data geral de falha. Se houver dependência ativa na reserva ou na publicação, preservá-la conforme 7.4. A regra para falha recém-aplicada sem data precisa de aceite em P-03. |

As fontes vigentes não fixam âncoras explícitas para cada estado de evidência e relatório. Validar essas expressões com a equipe, inclusive o tratamento de relatório ativo ou falha sem data. Para este rascunho, `pending` e `processing` de relatórios ficam protegidos até estado terminal ou decisão operacional própria. Uma evidência pendente cuja conferência esteja em curso ou inconclusiva fica protegida enquanto houver recuperação justificável, com casos antigos diagnosticados (P-03). O expurgo nunca retrodata registros para coincidir com o lifecycle dos objetos.

## 7. Requisitos técnicos

### 7.1 Contratos e módulos

- [OpenAPI](../openapi/openapi.json), [contrato AMQP](../contracts/messaging.md), [eventos internos](../contracts/application-events.md), [módulos](../architecture/modules.md) e [dependências](../architecture/dependencies.md) descrevem as fronteiras em uso. `GET /api/v1/sessions/{id}/events` expõe os estados já existentes, e `GET /api/v1/evidence/{id}/content` continua autorizado a professor dono e coordenador. O conteúdo fica disponível somente em `received` ou `received_late` e passa pela checagem de integridade da T23.
- `api.evidencias.recebidas` mantém `evidence_id`, `storage_key`, `sha256`, `size_bytes`, `received_at` e `connection_id` nos recibos novos, além da compatibilidade de cinco campos. As três tentativas AMQP, com 5 s e 15 s antes do `nack` e DLQ na última falha, são independentes das retentativas da conferência. [Contrato de evidências](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/5d86f1ae746a115881bcaf7141b15826d7cda406/docs/project/contratos/evidencias.md), [eventos e integridade](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/5d86f1ae746a115881bcaf7141b15826d7cda406/docs/project/contratos/eventos-e-integridade.md).
- `evidence` mantém a regra de estados e integra a conferência a `ReconcileEvidence`. Estender `EvidenceFiles` e `S3EvidenceFiles` com inspeção tipada. `EvidenceStore` e `JdbcEvidenceStore` selecionam, leem e atualizam candidatos. A origem e o fim são consultados pelo contrato `EvidenceEventDirectory` de `monitoring :: api`, que já usa `SessionMonitoring`. A composição em `application` coordena o expurgo transversal, com operações dos donos das tabelas por `:: api` e transação comum aos passos dependentes. Preservar a matriz do Modulith e a validação arquitetural.
- O recibo AMQP e a prova obtida do armazenamento têm origens distintas. Reutilizar a regra transacional de reconciliação, comparação de hash, alertas e idempotência. Modelar a observação do S3 como entrada interna com sua própria proveniência. Guardar `avisos_evidencias` para avisos reais, com seus campos e igualdade de reentrega originais. Um AMQP posterior a uma recuperação via S3 pode ter `received_at` diferente da hora observada no objeto. Validar chave, hash, tamanho e vínculo sem exigir igualdade entre relógios semanticamente distintos. Aplicar `sameUpload` entre recibos genuínos e conservar `primeiro_aviso_em`, rejeição e marcador de alerta quando aplicáveis. Aplicar a regra temporal comum às entradas por aviso, por `PrintRegistrado` e pela recuperação de publicações. Se um aviso precisar de prova S3 adicional, conservar o aviso genuíno de forma durável e deixar a conclusão disponível para reprocessamento, com o ack somente após persistência e sem I/O de rede sob a trava da evidência.

### 7.2 Constatação no MinIO e integridade (proposta P-02)

O Java usa AWS SDK v2 em path-style. O `read` atual destina-se ao download e converte a maior parte dos erros S3 em `CORRUPT`. A conferência precisa preservar informações de ausência e falha. Usar `MINIO_ENDPOINT`, `MINIO_API_ACCESS_KEY`, `MINIO_API_SECRET_KEY`, `MINIO_EVIDENCE_BUCKET` e chave exata `sessoes/{session_id}/{participation_id}/{evidence_id}.jpg`. A política `argos-api-read` dá `GetBucketLocation` e `ListBucket` para ambos os buckets definitivos, mais `GetObject` e `GetObjectVersion` nesses objetos. O escritor da T22 tem `PutObject` no prefixo de evidências e `GetBucketLocation`. Nenhuma credencial extra é necessária para a sondagem proposta.

| Resultado da sondagem | Tratamento proposto |
| --- | --- |
| `HEAD` bem-sucedido | Validar os metadados e o vínculo e verificar os bytes conforme abaixo. |
| `HEAD 404` genérico | Confirmar por `GET` limitado que retorne `NoSuchKey` identificável, ou por listagem autenticada bem-sucedida no bucket esperado com prefixo da chave completa, sem correspondência exata. Se a listagem indicar presença ou se o GET não distinguir a causa, manter inconclusivo. Bucket incorreto/ausente, endpoint incorreto, resposta de proxy e delete marker inesperado exigem diagnóstico. Delete marker ou expiração confirmada prova ausência da versão corrente naquele instante. Em recuperação muito antiga, exigir prova histórica antes de marcar. |
| `403`, `401`, acesso negado, resposta incompleta, redirect inesperado ou bucket ausente | Preservar estado e diagnosticar configuração/autorização. A falta de `ListBucket` pode levar S3 a devolver 403 para chave inexistente. |
| Timeout, indisponibilidade, `429`, `500/502/503/504`, circuito aberto | Preservar estado e reagendar. A prova e a decisão persistente só seguem após resposta conclusiva. |

Conferir o mapeamento na release MinIO fixada pela infra, com a política real da API e outra identidade de teste sem autorização. Em S3, HEAD pode expor apenas o status genérico, sem o erro específico. [AWS HeadObject](https://docs.aws.amazon.com/AmazonS3/latest/API/API_HeadObject.html), [AWS GetObject](https://docs.aws.amazon.com/AmazonS3/latest/API/API_GetObject.html), [política versionada](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/5d86f1ae746a115881bcaf7141b15826d7cda406/minio/policies/api-read.json).

A T22 grava `x-amz-meta-sha256` e `Content-Type: image/jpeg` ao iniciar o multipart. A versão criada condicionalmente ao concluir o multipart tem `Content-Length`, `Last-Modified` e, com versionamento, identificador de versão do S3. `Content-MD5` protege a parte. O ETag retornado serve à finalização do multipart. A T22 valida o SHA-256 do corpo e grava tamanho e `received_at` no journal **antes** do upload. O JPEG não tem metadados `received_at` ou `connection_id`. `Last-Modified` pode demonstrar a gravação do objeto dentro da resolução do servidor, sujeito a teste de interoperabilidade e ao intervalo de incerteza do relógio. Nunca usar ETag como SHA-256, nem usar a leitura atual como horário da gravação.

Verificar chave prevista, versão do HEAD no GET, tipo de conteúdo, bytes JPEG e tamanho entre 1 e 2.000.000 bytes, com limite aplicado também ao stream. Usar a mesma versão para conferir tamanho e recalcular SHA-256 dos bytes. Se a versão não puder ser fixada, o GET deve comprovar que ainda se refere à mesma representação e aos mesmos metadados. O ETag pode ser usado como condição de leitura, sem função de hash. Confirmação exige consistência entre bytes e SHA-256 do produtor e comparação com o declarado pelo evento da T20. Se os bytes confirmarem o hash do objeto mas ele divergir do evento, usar o alerta da T23. Se os próprios metadados não forem comprováveis, estiverem ausentes ou divergirem dos bytes, preservar o estado e diagnosticar a inconsistência. Um download que desaparece ou muda após HEAD positivo gera nova verificação.

A chave comprova sessão, participação e id da evidência no prefixo controlado, e o evento inequívoco dá a conexão que declarou o print. Para objetos sem aviso, a chave sozinha não distingue conexões em uma participação com troca de computador. Aprovar o reaproveitamento do nível de prova da T23 para legado somente quando os dados existentes tornarem o vínculo inequívoco e a origem puder ser verificada, por exemplo uma única conexão elegível compatível com a chave e o evento. Com múltiplas origens plausíveis, exigir um recibo autenticado coerente ou uma fonte de proveniência aprovada antes de conciliar. Se a precisão de `Last-Modified` e o desvio admissível não situarem a gravação de um lado da fronteira, aguardar fonte mais precisa. O horário do journal identifica quando a T22 reservou o recebimento. A prova da conclusão do multipart depende de uma observação do armazenamento. A validação da regra proposta para avisos no pós-fim, inclusive para um multipart concluído fora da janela, precisa de prova adicional de gravação quando ela não estiver demonstrada pelos fatos existentes. Aprovar em P-02 o armazenamento da observação necessária para auditoria e correção sem alterar o significado de `received_at` no AMQP.

### 7.3 Concorrência, recuperação e agendamento (proposta P-04)

O backend já usa `@Scheduled` para fim de sessões (10 s), presença (`PresenceScheduler`, 1 s após atraso inicial de 15 s), lacunas de sequência (10 s), manutenção de SSE (15 s), reenvio de relatórios (30 s) e recuperação da T23 (30 s). Há bloqueio pessimista em sessão/conexão/relatório, `pg_advisory_xact_lock` por conexão no `monitoring`, por evidência no `JdbcEvidenceStore`, unicidade de vínculos, inserções idempotentes e reenvio Modulith por ouvinte. `SessionClock`, `MonitoringClock`, `ParticipationClock` e `ReportClock` usam relógio real. A T23 usa `clock_timestamp()` e `CURRENT_TIMESTAMP`. A suíte existente controla instantes passados a casos de uso e prepara datas de fixtures no banco isolado, por exemplo em `EvidenceIntegrationTest`. A V5 usa o relógio do PostgreSQL para concessões. Propõe-se injetar `java.time.Clock` nas decisões temporais da T29, passar instantes como parâmetros das consultas e substituir o bean por `Clock.fixed` ou relógio de teste ajustável. Preservar a autoridade do banco para as concessões existentes.

| Rotina | Proposta inicial configurável |
| --- | --- |
| Conferência | Disparo e primeira busca a cada 30 s. `argos.evidence.pending-check.interval`, `batch-size=50`, `run-budget=20s`, `retry-delay=60s` e `enabled`. Selecionar por estado, sessão finalizada, prazo devido e próxima tentativa, em ordem estável. Retentar com intervalo e distribuir o trabalho de modo que falhas antigas não bloqueiem novas evidências. Ao reiniciar, buscar vencidas inclusive se a API estava desligada no instante do prazo. |
| Expurgo | Uma janela diária às 03:00 em `America/Fortaleza`, com supervisão a cada minuto e na subida para recuperar janelas perdidas. `argos.retention.schedule`, `zone`, `batch-size=500`, `max-batches=10` por execução, `run-budget=60s` e `enabled`. Registrar no PostgreSQL a data local e o corte do último ciclo e sua situação. Retomar ciclo interrompido com o corte registrado. Quando houver vários dias perdidos, a janela mais recente cobre os cortes anteriores. Se o teto for atingido, registrar backlog e programar o próximo processamento dentro do regime diário aprovado. |
| Relógios e execução | Zona usada para o disparo diário. Comparações de domínio em `Instant`, com limites 10 min e 180 dias fixos. Usar agendamento Spring existente e executor limitado para a T29, sem ocupar a execução de presença ou sessão durante I/O externo. Nenhum timer de sessão em memória é necessário. |

Uma transação curta reivindica o candidato e grava prazo de próxima tentativa ou concessão recuperável. Fazer S3 fora da transação, limitado ao orçamento. Aplicar a decisão em nova transação usando o mesmo lock de evidência da T23, recarregando vínculo, recibo real, estado, fim efetivo e versão da reivindicação. Dar precedência ao recebimento válido já registrado, ignorar resultado obsoleto e emitir o alerta de inconsistência na mesma unidade transacional. A reivindicação expira após falha ou reinício. Se o circuito estiver aberto, limitar chamadas nessa rodada. Reusar `minio` nos registries Resilience4j, com os timeouts já configurados (conexão 2 s, leitura 3 s), até duas tentativas totais para falha transitória e pausa de 200 ms. Erros de autorização preservam o estado e não abrem o circuito como indisponibilidade transitória. Retentativa programada e Retry por chamada são mecanismos distintos.

No expurgo, impedir dois trabalhadores de processar o mesmo ciclo usando o PostgreSQL, com trava transacional própria na seleção/commit do lote e estado diário persistente. Ordenar por âncora e id, usar limites de linha e duração e impedir espera indefinida por bloqueio. Cada lote confirma apenas os grupos completos. Se cair, o banco reverte o lote em andamento e o próximo disparo reencontra os restantes. Se o ciclo drenar elegíveis, registrar conclusão na mesma transação do fechamento. Travas de domínio devem seguir a ordem dos escritores atuais. Validar conflitos e repetir com transações novas. Os contadores devem distinguir elegíveis, verificados por resultado, transições confirmadas, removidos por tabela, preservados por vínculo, falhas, trabalho adiado, idade do mais antigo e duração. Registrar em logs estruturados com rotina, janela/corte, lote e categoria, sem conteúdo das imagens, tokens, chaves de armazenamento completas, credenciais ou dados pessoais. A observabilidade usa logs existentes e funciona sem Prometheus e Grafana.

### 7.4 Expurgo referencial e trabalho em andamento

A migration mais recente é `V7__evidence_receipts.sql`. O PostgreSQL não cria automaticamente índice nas colunas que referenciam FKs. A ordem abaixo usa o estado verificado nas migrations e confirma, na implementação, o catálogo do PostgreSQL e as dependências lógicas no application-event registry. O DER-012 e o RNF-10 exigem preservar o histórico protegido.

1. **Eventos e evidências.** V2 dá FK obrigatória e `UNIQUE` em `evidencias.evento_id → eventos.id`. `eventos.evidencia_id` da V4 é declaração lógica, sem FK reversa. Quando ambos estiverem vencidos e liberados, excluir evidência antes do evento na mesma transação. Preservar evento referenciado por evidência recente. Também preservar o par quando o evento ficar por retenção ou dependência, evitando que a projeção da T21 volte a apresentar `pending` pelo fallback do evento. Evento sem evidência pode sair se estiver vencido e livre de dependências. Usar o lock de evidência para disputar com `onPrint`/`onReceipt`, e o da T20 para candidatos cuja remoção interfira na cadeia da conexão. Preservar predecessores/âncoras HMAC e registros necessários a eventos retidos ou processamento ainda em curso, inclusive `hmac_key_reissued`. Testar que a expiração preserva a continuidade da cadeia e a deduplicação. O reenvio de lote da T20 após o expurgo pode reapresentar ids já excluídos. A recomendação para P-05 é tratar explicitamente o replay conhecido usando metadados duráveis mínimos ou um limite aprovado de reprocessamento. Manter a aceitação de eventos anteriores ao fim enviados depois, conforme RNF-24.
2. **Avisos e alertas.** A V7 tem PK `evidencia_id` e FK de `conexao_id` para `conexoes`, mas nenhuma FK para `evidencias` ou para `alerta_sem_evento_id`. O marcador de P-01 foi concebido para sobreviver ao expurgo do evento-alerta. `evidence_inconsistent` tem `evidence_id` e `event_id` em JSON. `evidence_event_missing` tem `evidence_id` em JSON. Preservar alertas pelo próprio `eventos.recebido_em`. Se um alerta retido requer o par original, adiar a remoção desse par. Preservar avisos não resolvidos e marcadores necessários a reentrega, reconciliação posterior e idempotência. A exclusão eventual de aviso resolvido vinculado, no mesmo lote do par, depende de horizonte de replay aprovado e de uma prova de que ele não é mais requerido. Enquanto esse horizonte não for decidido, conservar o aviso como registro de deduplicação e diagnosticar volume. A retenção do legado sem origem comprovável permanece uma decisão própria (P-06). A T29 não emite `evidence_event_missing` para evidência com evento e objeto ausente.
3. **Relatórios e T48.** V5 tem `reservas_geracao_relatorio.report_id → relatorios.id`, como PK/FK. Excluir a reserva de um relatório elegível antes do pai, na mesma transação e com bloqueio da linha do relatório usado pela reserva e pela T27. Preservar fila de trabalho válida, autorização vigente, finalização incompleta e dados ainda exigidos pela conclusão autorizada. Um pedido válido em geração pode precisar de eventos/evidências da sessão ou participação pela T51. Proteger o conjunto ainda necessário à geração ativa e reavaliá-lo após a conclusão do pedido. PDF definitivo já gerado é um objeto independente. Os relatórios consultam eventos e evidências pela sessão ou participação. Uma conclusão posterior para um id expurgado vai à DLQ pelo contrato atual de relatório inexistente. Qualquer política de reconhecimento especial de reentrega pós-expurgo precisa de decisão em P-05.
4. **Spring Modulith e histórico.** `event_publication` (V2, modo UPDATE) guarda payload serializado, tipo, listener, estado e data de conclusão, sem FK. Antes de excluir pais, conferir publicações incompletas pertinentes por tipo/identificador de ouvinte e conteúdo interpretado do evento, incluindo `PrintRegistrado`, `RelatorioSolicitado` (publisher e audit) e publicações que ainda alimentam projeções protegidas. Tratar formatos desconhecidos que possam referir o candidato como impedimento verificável. Revalidar essa condição junto da exclusão usando os locks de domínio. Adiar a exclusão quando a liberação das dependências permanecer inconclusiva. Preservar publicações e trilha append-only `auditoria`. `auditoria.entidade_id` é uma referência histórica, sem FK genérica ao relatório. `eventos` referencia conexão e usuário revisor. `relatorios` referencia sessão, participação opcional e solicitante. Preservar esses pais e seus vínculos, além de usuários, computadores, sessões, participações, conexões, presets e versões de blacklist. Nenhum `ON DELETE CASCADE` é necessário.

### 7.5 Índices e custo das consultas

A revisão da T06 indicada no pedido lista os quatro pontos abaixo. A issue #9 está fechada e o PR #34 integrado. O comentário histórico sobre índices não apareceu nos comentários da issue, do PR nem no commit da V2 consultados. As quatro sugestões foram verificadas diretamente no schema.

| Ponto da revisão | Existência em V1–V7 e proposta |
| --- | --- |
| `conexoes.participacao_id` | FK em V2, sem índice iniciado por ela. A conferência parte de evidência/evento e usa PK da conexão e da participação. Medir o plano antes de propor índice que beneficiaria principalmente consultas de participação. |
| `relatorios.sessao_id` | FK em V2, sem índice dedicado. O expurgo começa por elegibilidade temporal/estado e encontra a reserva pela PK. Avaliar o índice de sessão apenas se a consulta de proteção de geração ativa demonstrar necessidade real para a T29. |
| `eventos.recebido_em` | Sem índice temporal. A unicidade `(conexao_id, numero_sequencia)` dá acesso por conexão. Candidato a B-tree `(recebido_em, id)` para corte e paginação do expurgo. |
| `evidencias.status` | Na V2 a coluna chama-se `status_evidencia`. Sem índice. Candidato a índice parcial de pendentes disposto conforme a consulta aprovada de seleção, ordenação e retry. Comparar com a estratégia de começar pela sessão finalizada quando sua seletividade for melhor. |

As PKs de `eventos`, `evidencias`, `relatorios` e `avisos_evidencias`, o índice implícito de `UNIQUE(evidencias.evento_id)`, a PK/FK da reserva, o índice parcial `ix_eventos_evidencia_id` e `ix_avisos_evidencias_prazo` já atendem a lookups e correlação específicos. O índice do prazo V7 atende à varredura P-01, com predicado próprio. Os índices V6 servem às consultas da auditoria. Testar `EXPLAIN (ANALYZE, BUFFERS)` com registros sintéticos, backlog e predicados reais do expurgo e da conferência. Considerar índices de retenção de evidências e relatórios pela expressão aprovada, somente se o plano medido mostrar necessidade. Usar migration nova após V7, se necessária, com os índices demonstrados para esta tarefa.

### 7.6 Retenção de objetos (T08)

Os buckets privados `argos-evidence` e `argos-relatorios` têm versionamento, Object Lock em Governance por 180 dias e lifecycle para versão atual com 180 dias, versão não atual com um dia e remoção de delete markers expirados. A expiração da atual pode tornar a versão inacessível por GET comum antes da remoção física. A remoção assíncrona de uma versão depende da elegibilidade do lifecycle e do fim do Object Lock. O provisionamento verifica as três regras, recusa ativá-las silenciosamente em bucket povoado com histórico não conferido e preserva os objetos existentes. O bucket privado versionado `argos-relatorios-temporarios` tem política e retenção separadas, com limpeza ligada à reserva ainda pendente. A T29 opera no PostgreSQL e o lifecycle da T08 é a autoridade para remover objetos definitivos, em cadência própria. [SPEC-011 T08, §§ 7, 12 e 15](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/5d86f1ae746a115881bcaf7141b15826d7cda406/docs/specs/011-filas-dlq-object-lock-retencao.md), [provisionamento](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/5d86f1ae746a115881bcaf7141b15826d7cda406/minio/provision.sh), [semântica S3](https://docs.aws.amazon.com/AmazonS3/latest/userguide/lifecycle-expire-general-considerations.html).

## 8. Critérios de aceitação

- **CA-01 — Limite inclusivo de conferência.** Dada sessão manual ou automaticamente finalizada, somente a partir do fim efetivo mais 10 min candidatar pendências, inclusive as registradas após o prazo e as encontradas depois de reinicializar a API.
- **CA-02 — Objeto íntegro sem aviso.** Dado objeto cuja gravação, vínculo, tamanho e SHA-256 são verificáveis, aplicar `received` ou `received_late` e habilitar consulta autorizada do JPEG. Nenhum recibo AMQP é criado pelo job.
- **CA-03 — Ausência comprovada.** Dada pendência vencida e ausência comprovada, marcar `not_received` e expor o estado na consulta da sessão. Reexecução não regrava estado nem produz alertas extras.
- **CA-04 — Resultado inconclusivo.** Dados timeout, circuito aberto, falta de autorização, 404 genérico, conflito de versão ou precisão insuficiente, preservar estado e diagnosticar. Ao recuperar prova suficiente, processar em execução posterior.
- **CA-05 — Divergência de hash.** Dado JPEG com hash próprio comprovado e divergente do evento, em janela válida, aplicar `inconsistent` e registrar um único `evidence_inconsistent`. A consulta de conteúdo permanece indisponível.
- **CA-06 — Corridas e estados preservados.** Dado processamento concorrente com a T23, outra instância ou a conclusão multipart no limite, confirmar somente decisões válidas após revalidação. Preservar estados finalizados e recuperar `not_received` apenas com prova suficiente conforme P-01/P-02.
- **CA-07 — Janela e reentrega.** Dado evento anterior ao fim e gravação autorizada até o limite, reconciliar inclusive quando o aviso ultrapassa o prazo e preservar a classificação pelo horário comprovado. Exercitar JWT expirado, token com validade residual após fim manual e gravação posterior ao prazo com o comportamento aprovado.
- **CA-08 — Retenção e integridade.** Dadas fixtures com âncoras distintas, remover elegíveis com mais de 180 dias, preservando as de idade igual ou menor e os vínculos recentes, protegidos ou em processamento. Demonstrar ordem das FKs, preservação da auditoria e publicações pendentes, e recuperação/reexecução de lote.
- **CA-09 — Operação e lifecycle.** Dadas janela perdida, concorrência ou fila grande, aplicar limites, retomar automaticamente e emitir contagens coerentes com os commits. Demonstrar que a API usa apenas leitura no MinIO e que a T08 continua a expirar as versões definitivas.

## 9. Estratégia de testes

### 9.1 Matriz oficial para T42

| Caso oficial | Precondições | Procedimento | Resultado esperado | Teste previsto | Evidência para T42 | Estado |
| --- | --- | --- | --- | --- | --- | --- |
| EVD-015 — Não recebida | Sessão com fim persistido, professor dono, evento de print pendente, bucket provisionado e chave ausente | Conferir em `fim+10 min−1 µs` e em `fim+10 min`. Consultar eventos e conferir a exibição ao professor | Antes do limite `pending`. Confirmada a ausência no limite `not_received`, exibida como “Não recebida” | PostgreSQL e MinIO em Testcontainers, relógio controlado e confirmação HTTP/visual no Compose habitual | Instantes, prova S3 tipada com identidade de leitura, estado SQL, resposta HTTP e registro visual com dados fictícios | A EXECUTAR |
| NFR-23 — Estado da evidência | Pendências com objeto íntegro, hash divergente, chave ausente e falha de acesso, mais estados já finais | Processar ciclo, repetir e consultar os casos. Recuperar acesso e reprocessar. Testar registro com atraso válido | `pending` antes da prova ou em falha, `received`/`received_late` quando comprovado, `inconsistent` com alerta único por divergência e `not_received` por ausência | Integração de reconciliação T23/T29 com PostgreSQL, RabbitMQ e MinIO, com contrato HTTP e consulta de conteúdo | Matriz de status antes/depois, respostas autorizadas e contagem de alertas após reentrega/reexecução | A EXECUTAR |
| NFR-32 — Retenção | Fixtures descartáveis de eventos/evidências/relatórios vencidos, exatamente no corte, recentes e protegidos por vínculos, com lifecycle T08 configurado | Avançar o Clock, disparar ciclo automático, interromper/reexecutar um lote e consultar o banco. Validar regras T08 e observar expiração de versões em fixture descartável | Remoção automática dos registros elegíveis, preservação de recentes/limite/vínculos e trilha, expiração dos objetos pela T08 | PostgreSQL Testcontainers com Flyway e MinIO Testcontainers para política de 180 dias e ensaio separado de lifecycle análogo em bucket descartável com retenção curta | IDs sintéticos e âncoras antes/depois, corte, contagens, rollback, regras e versões observadas. Distinguir ensaio reduzido de expiração efetiva em 180 dias. O histórico da T08 comprova configuração/proteção, não a expiração real após 180 dias | A EXECUTAR |
| TRN-18 — Evidência após o encerramento | Sessão encerrada, evento anterior ao fim, token da conexão e JPEG sintético. Abranger fim manual e automático | Enviar com token válido após o fim e dentro dos 10 min, reter e entregar o aviso após a conferência. Exercitar limite inclusivo na regra de negócio, `now=exp` na T22 e tentativa realmente posterior com token residual | A evidência armazenada no prazo é associada ao evento original como `received_late`. Aviso tardio mantém o vínculo. JWT vencido é recusado, e o armazenamento fora da janela segue P-01 mesmo com JWT ainda válido | Teste temporal e de concorrência com Clock/MinIO/RabbitMQ em Testcontainers e upload da T22 real pelo Insomnia. Ensaio com captura nativa depende da T25 | Fim efetivo, `exp` sem o token inteiro, instante de gravação comprovado, horário de entrega, códigos HTTP e estado final | A EXECUTAR |

### 9.2 Cobertura técnica complementar

| Camada/tipo | Cenário | Caso oficial | Prioridade | Estado |
| --- | --- | --- | --- | --- |
| Unitário | Fim manual/automático, corte de 10 min e 180 dias antes/no/depois, zona, reinicialização e janela perdida | EVD-015, NFR-32, TRN-18 | Essencial | A EXECUTAR |
| Integração S3 | JPEG presente sem aviso, metadados reais da T22, versão trocada entre HEAD/GET, JPEG sem metadado, tamanho inválido, hash divergente e horário junto à fronteira | NFR-23, TRN-18, EVD-020 | Essencial | A EXECUTAR |
| Negativo/resiliência | Chave ausente na política real, credencial sem GetObject ou ListBucket, bucket ausente, 404 intermediário, MinIO indisponível, timeout, circuito aberto e recuperação | EVD-015, NFR-23 | Essencial | A EXECUTAR |
| Integração AMQP | Corrida T23/T29 com ambas as ordens, duas APIs, reentrega genuína sobre recuperação S3, conclusão no limite, armazenamento anterior com aviso tardio, preservação de estados finais e P-01 da T23 | NFR-23, TRN-18 | Essencial | A EXECUTAR |
| Integração PostgreSQL | Reexecução sem alterações, lotes limitados com rollback antes do commit, retomada após restart, publicações incompletas, FKs e vínculos lógicos, relatório ativo, reserva terminal, histórico da T52 e registros recentes | NFR-32, DER-012 | Essencial | A EXECUTAR |
| Regressão | Consulta de evidência/alerta autorizada, T51/T48 após expurgo, reentrega T20 e T27 e continuidade da cadeia em conexões protegidas | NFR-23, NFR-32 | Importante | A EXECUTAR |
| Desempenho | Plano de consulta com volume representativo, lotes e backlog, concorrência, logs de contagem e isolamento das agendas de presença e encerramento | NFR-32, EVD-015 | Importante | A EXECUTAR |

### 9.3 Ambientes e evidências

- **Manual.** Compose habitual do `argos-infra`, com seu `.env` já utilizado, PostgreSQL, RabbitMQ e MinIO locais. Keycloak em 8081 no realm `argos-dev`, backend em 8080, Evidências em 8082 conforme T22 e dashboard em 5173. Iniciar a T22 pelo procedimento local dela com diretório de journal persistente, usando as dependências desse Compose. No Insomnia, usar contas fictícias, obter token normalmente, criar sessão/participação de teste, enviar evento e JPEG sintéticos pelas rotas existentes e consultar os estados autorizados. Para passar o limite no ambiente habitual, esperar o prazo normal. Testes manuais usam os mesmos arquivos, portas, rede e realm.
- **Automatizado.** JUnit com Clock injetado, PostgreSQL/Flyway e MinIO em Testcontainers, com RabbitMQ para corridas e reentregas. Usar a versão MinIO da T08 e instalar a política `argos-api-read` com usuário de teste dedicado para a API. Usar fixtures em banco descartável para datas antigas e testes de lifecycle em recursos descartáveis. Preservar relógio do SO, datas e dados existentes no ambiente habitual. Prometheus, Grafana e branch T35-infra são dispensáveis.
- Para T42, registrar SHA, perfil, versão da imagem, instantes, caso, comando, resultado e limitações. Anexar respostas do Insomnia redigidas e relatório de testes. A verificação de configuração dos 180 dias e o ensaio acelerado e isolado da remoção são evidências diferentes. A SPEC-011 da T08 registrou a expiração temporal efetiva como não observada. A equipe deve aprovar os critérios para encerrar a parcela MinIO de NFR-32.

## 10. Plano de implementação

- [ ] Aprovar P-01 a P-07, atualizar as fontes nos repositórios responsáveis quando autorizado e registrar a revisão da SPEC.
- [ ] Separar a prova interna S3 do recibo AMQP, adicionar inspeção tipada e estender a regra transacional da T23. Exercitar classificação, correções e concorrência.
- [ ] Adicionar seleção, reivindicação e agenda persistente das pendências. Integrar Clock controlável, orçamentos e logs com os adaptadores existentes.
- [ ] Implementar o ciclo diário e as exclusões limitadas com locks e verificações referenciais. Medir consultas e decidir se a próxima migration precisa de índices adicionais.
- [ ] Executar testes automatizados, homologação no Compose habitual e validação do CI. Registrar matriz e evidências na SPEC e para T42.

| Arquivos previstos após aprovação | Responsabilidade |
| --- | --- |
| `evidence/.../usecases/ReconcileEvidence.java`, `domain/`, `ports/EvidenceFiles.java`, `ports/EvidenceStore.java`, `storage/S3EvidenceFiles.java`, `persistence/JdbcEvidenceStore.java` e agendamento no módulo | Prova do objeto, estado e transações com o fluxo existente da T23 |
| `monitoring/.../api/EvidenceEventDirectory.java` e adaptador, conforme necessidade demonstrada | Consulta do fim efetivo e do vínculo original pelos contratos existentes |
| `application/.../config/` ou pacote de composição da retenção e APIs de persistência dos módulos responsáveis | Coordenação do expurgo, agenda e registro de execução |
| `application/src/main/resources/application.yml` e eventual migration seguinte a V7 | Propriedades externas e persistência ou índices justificados |
| `application/src/test/java/br/edu/argos/evidence/` e testes de integração de retenção em `application/src/test/java/br/edu/argos/` | Cenários automatizados, regressão modular e verificação das políticas no MinIO |
| `docs/specs/019-rotinas-agendadas.md` e `docs/specs/README.md` | Progresso e resultados. Revisões de contrato em outros repositórios dependem de aprovação própria. |

## 11. Dependências e decisões pendentes

Os identificadores P-01 a P-07 abaixo pertencem à T29. P-01/P-02 da T23 já foram aprovadas e integradas.

| Item | Tipo | Efeito e decisão solicitada | Estado |
| --- | --- | --- | --- |
| P-01 — RN-18 × #19 | Produto/contrato | Aprovar o alinhamento da issue com o fim efetivo e a gravação tempestiva, sem extensão do JWT, e a correção de `not_received` com prova. Confirmar quanto tempo a rotina deve reverificar ausências recém-marcadas por corrida de fronteira. Se gravação realmente posterior for requisito de produto, revisar a fonte oficial e os contratos da T15/T22/T23 antes de alterar o fluxo. | PENDENTE |
| P-02 — Prova sem AMQP | Integridade/contrato | Aprovar fontes confiáveis de timestamp e vínculo para recuperação por objeto, limitação de precisão e desvio admitido, registro da observação sem alterar o recibo e comportamento quando houver mais de uma conexão possível. Se a prova existente não bastar, especificar uma fonte adicional com a T22 antes de habilitar a transição afetada. | PENDENTE |
| P-03 — Retenção relacional | Produto/dados | Aprovar as três âncoras de 6.3, tratamento de `failed` sem data de transição e política para trabalhos antigos inconclusivos ou em geração. Validar adiamentos por vínculos, inclusive alertas recentes e relatórios em geração. | PENDENTE |
| P-04 — Agenda e operação | Configuração | Aprovar fuso, horário, frequência, limites, canal de diagnóstico e faixa para retentativas e recuperação diária. Os valores de 7.3 são propostas iniciais. | PENDENTE |
| P-05 — Reentrega e histórico referencial | Dados/contrato | Definir horizonte de reentrega e proteção de idempotência depois do expurgo, critérios para liberar avisos resolvidos e eventos necessários à cadeia, e comportamento de conclusão AMQP de relatório expurgado. Publicações ou dependências não comprovadamente liberadas bloqueiam a exclusão do grupo. | PENDENTE |
| P-06 — Avisos legados sem origem | Dados | Política de retenção em aberto em `0812-T23-P02`. Preservar a pendência e seu diagnóstico até decisão própria, sem fabricar origem ou expurgar pelo mero decurso de 180 dias. | PENDENTE |
| P-07 — Evidência temporal da T08 | Validação | Aprovar como registrar, para NFR-32/T42, configuração dos 180 dias, ensaio descartável de expiração e limite da demonstração temporal do ambiente habitual. | PENDENTE |
| #15 e T25 | Dependências | O código e os contratos da #15 estão nos SHAs auditados. A captura nativa da T25 continua pendente. A T22 real com JPEG sintético está disponível para a rodada da T29. | #15 integrada. T25 aberta. |

## 12. Registro de implementação e validação

| Campo | Registro |
| --- | --- |
| Arquivos modificados | Criação desta SPEC e atualização do [índice](README.md). |
| Comandos executados | `git status`, `git log`, `git merge-base --is-ancestor`, `git ls-tree`, `gh api` para issues/comentários/linhas do tempo, PRs/revisões, branches, comparação do cliente e listagem remota de specs. Leitura de docs, fontes e migrations com `cat`, `sed` e `rg`. |
| Testes executados | Nenhum teste funcional nesta etapa de diagnóstico. |
| Resultados observados | Divergência de RN-18 com a #19, `received_at` da T22 anterior ao upload, cobertura de leitura da política MinIO, dependências integradas e T25 aberta. Casos oficiais da T29 aguardam execução. |
| Evidências disponíveis | Links de issues/PRs, SHAs, contratos e arquivos versionados referenciados nesta SPEC. Os testes citados por outras tarefas são histórico delas. |
| Defeitos encontrados | A condição atual de reconciliação ignora a correção de `not_received`. O adaptador de download atual colapsa respostas S3 que a conferência precisa distinguir. O uso exclusivo do horário do journal não comprova o fim da gravação. |
| Limitações | Comentário histórico de índices não localizado na consulta do GitHub. Políticas e schema auditados pelas fontes versionadas. Comportamento efetivo dos códigos S3, relógios e planos SQL requer validação no ambiente descartável. |

## 13. Definition of Done

- [ ] SPEC aprovada e decisões de contrato registradas pelas equipes responsáveis.
- [ ] Conferência e expurgo implementados no escopo aprovado, sem mudanças funcionais fora da issue.
- [ ] CA-01 a CA-09 demonstrados, com integridade referencial, compatibilidade e privacidade revisadas.
- [ ] Quatro casos oficiais executados e rastreados no relatório T42, com limitações explícitas.
- [ ] Testes e análise estática verdes em CI e PR revisado e integrado ao `develop` na etapa autorizada.
