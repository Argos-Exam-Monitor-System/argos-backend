# SPEC-019 — T29 · Rotinas agendadas

## Metadados

| Campo | Valor |
| --- | --- |
| Identificador da spec | 019 |
| Issue | #19 — T29 · Rotinas agendadas |
| Link da issue | [argos-backend#19](https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/19) |
| Status | EM TESTES |
| Versão da especificação | 0.3.0 |
| Responsável | @vix-git, conforme o planejamento da issue |
| Dependências | #15 (T23), obrigatória e integrada. T06, T08, T13, T15, T20, T22, T27, T35-backend, T48 e T52 fornecem comportamento ou infraestrutura já consultados. T25 condiciona a homologação com captura nativa. |
| Fontes documentais | [Fonte de verdade](https://github.com/Argos-Exam-Monitor-System/argos-infra/tree/5d86f1ae746a115881bcaf7141b15826d7cda406/docs/project), [Plano de Testes 5.6](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/5d86f1ae746a115881bcaf7141b15826d7cda406/docs/project/testes/plano-de-testes.md) e [Estratégia de Testes vigente](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/5d86f1ae746a115881bcaf7141b15826d7cda406/docs/project/testes/estrategia-de-testes.md). Em 08/12/2026, o original versionado da Estratégia ainda se identifica como 5.5. Os casos, prioridades e resultados esperados vêm do Plano 5.6. |

A revisão de 08/12/2026 aceitou a estrutura, a cobertura da issue e a estratégia de testes da SPEC. As aprovações são as registradas na seção 11. A implementação foi autorizada em 08/12/2026, com as regras de reverificação e preservação de reentrega registradas na seção 11.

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
- Reconciliação de avisos processados depois da conferência conforme a RN-18. Preservação e reavaliação de falhas recuperáveis.
- Expurgo relacional em lotes, com ordem referencial, recuperação após falha, controle de concorrência e contagens estruturadas.
- Validação automatizada com relógio controlado e serviços descartáveis. Homologação manual no ambiente habitual e evidências rastreáveis para T42.

## 4. Fora do escopo

- Rotas administrativas para disparar rotinas, novos estados públicos, novas mensagens AMQP e notificações SSE específicas de atualização da evidência. A T23 já registra a limitação de atualização espontânea do print em um SSE aberto. Validar a projeção em uma consulta nova.
- Captura nativa e fila de prints da T25, mudanças visuais na dashboard, ampliação da validade do token e refatoração geral do backend.
- Quartz, ShedLock, Redis, microsserviço adicional e fluxo paralelo de reconciliação. A tarefa de 2 SP concentra-se nas duas rotinas e no reaproveitamento da T23. Persistência, índices e mecanismos de recuperação novos dependem de necessidade demonstrada.
- Remoção de objetos e versões pela API, limpeza do bucket temporário da T48, do journal SQLite da T22, de DLQs e do registro global de publicações Modulith.
- Alterações em repositórios auxiliares, produção e operações de publicação ou integração Git.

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

### 6.2 Fim efetivo, token, armazenamento e aviso (P-01)

A T15 emite `proof_token.exp = horario_limite vigente na emissão + PT10M`. A T22 valida antes do recebimento do corpo, com tolerância de expiração zero e rejeição quando `now >= exp` em segundos. Um token emitido antes do encerramento manual antecipado pode passar na T22 depois de `T_fim + PT10M`. Um token anterior a uma alteração do horário-limite conserva o `exp` original. A operação iniciada com token válido também pode concluir o multipart após o fim da janela. A T22 não consulta o fim efetivo nem a lista de pendências na API. A T23 faz a última verificação temporal, hoje com `receipt.receivedAt()`.

A RN-18 e a P-03 da T23 limitam a aceitação a dez minutos após o fim efetivo. Para a T29, vale a confirmação de preservar RN-18 e a validade do JWT. Um aviso entregue depois do prazo pode comprovar uma gravação tempestiva. Encerramento manual antecipado pode deixar validade residual no token. A T22 continua validando o token pelo próprio contrato, e o backend aplica a janela de negócio à reconciliação. O alinhamento da redação da #19 com essa janela permanece externo ao patch.

| Situação comprovada | Estado a aplicar a `pending` ou corrigir após conferência |
| --- | --- |
| JPEG íntegro e gravação até `T_fim`, inclusive | `received` (`recebida`), ainda que o aviso chegue depois do prazo. |
| JPEG íntegro e gravação depois de `T_fim` até `T_fim + PT10M`, inclusive, para captura de evento anterior ao fim | `received_late` (`recebida_com_atraso`), pelo horário da gravação. Um aviso entregue depois dos dez minutos permanece conciliável. |
| Objeto verificável com SHA-256 diferente do declarado no evento, dentro da janela aplicável | `inconsistent` (`inconsistente`) e um alerta `evidence_inconsistent` pelos mecanismos da T23. |
| Ausência comprovada de objeto na chave prevista, a partir de `T_fim + PT10M`, sem recebimento válido já comprovado | `pending → not_received` (`pendente → nao_recebida`). |
| Erro técnico, acesso negado, relógio/precisão insuficiente, origem ambígua ou outro resultado inconclusivo | Preservar o estado e repetir a conferência quando recuperável. |
| Já `received`, `received_late` ou `inconsistent` | Preservar. O recebimento de um aviso genuíno posterior deve seguir as regras de identidade e duplicidade da T23. |

A busca de pendências sem aviso começa no prazo de dez minutos. Uma evidência já marcada `not_received` volta à busca somente quando houver recibo AMQP genuíno e durável ainda por reconciliar. A prova deve corresponder ao JPEG, ao evento, à conexão e ao horário permitido. Um recebimento já comprovado mantém o estado final. Se a precisão do armazenamento deixar a janela inconclusiva, conservar o estado. Um `PrintRegistrado` processado tardiamente cria uma pendência elegível a partir do fim gravado.

A T23 mantém o caminho direto quando consome o aviso antes do fim efetivo e do horário-limite, sob trava da sessão. Nesse caso, o próprio consumo de um aviso da T22 comprova que a gravação já terminou antes do encerramento. O horário original do journal continua como metadado do recibo. Após o fim da sessão, todo aviso por reconciliar passa pela inspeção S3, inclusive se o consumo ocorrer dentro dos dez minutos. Se o horário-limite já passou e o fim automático ainda vai ser gravado, o aviso aguarda a finalização. A regra usa a conclusão do multipart e preserva o estado se o segundo inteiro informado por `Last-Modified` atravessar uma fronteira. A próxima varredura pode confirmar um aviso após o fim sem aguardar dez minutos. A varredura periódica de pendências sem aviso e a marcação de ausência continuam sujeitas ao prazo de dez minutos. A capacidade da T22 de recusar o armazenamento com token residual pertence a um eventual ajuste de contrato da T22.

### 6.3 Idade de retenção (P-03)

RNF-32 fixa 180 dias e o Plano 5.6 exige remover registros com mais de 180 dias. O instante de referência é a janela diária das 03:00 no fuso configurado. Calcular `corte = janela - Duration.ofDays(180)`, em UTC (180 × 24 h). Usar `referência < corte` em `TIMESTAMPTZ`. No limite exato, preservar. Testar a precisão de microssegundo do PostgreSQL.

| Entidade | Campo ou expressão proposta | Justificativa |
| --- | --- | --- |
| `eventos` | `recebido_em` | Reflete o registro na API e preserva 180 dias mesmo para evento do cliente recebido depois de sua ocorrência, como permite RNF-24. `ocorrido_em` registra a atividade. |
| `evidencias` | `GREATEST(criado_em, COALESCE(recebida_em, criado_em))` | `criado_em` cobre evidência sem recebimento. `recebida_em` protege evidência recebida após o registro. Se o evento chegar depois do arquivo, vale a criação do registro, que é posterior. |
| `relatorios` | `GREATEST(solicitado_em, COALESCE(gerado_em, processamento_iniciado_em, solicitado_em))` para estados terminais | `solicitado_em` existe em todos os estados e `gerado_em` protege um PDF gerado após pedido antigo. Em `failed`, a referência disponível indica idade do pedido ou início do trabalho. Relatórios `failed` sem prova de data de conclusão permanecem protegidos e são diagnosticados. |

As âncoras da tabela guiam a seleção dos grupos autorizados. A regra para idade exatamente igual a 180 dias é a preservação. Os casos adiados seguem os critérios abaixo.

| Impedimento | Tratamento |
| --- | --- |
| Dependência válida | Preservar apenas o registro e os vínculos de que a dependência precisa. Revalidar a restrição em cada ciclo diário e liberar o grupo quando passar o impedimento e os demais critérios forem atendidos. |
| Relatório antigo `pending` ou `processing` | Verificar publicação, reserva e finalização pela T27/T48. Proteger enquanto houver trabalho ativo. Relatório antigo sem prova de conclusão nem de trabalho em curso deve aparecer no diagnóstico para resolução pelo fluxo da T27/T48. Idade do pedido e expiração da concessão por si sós não encerram a geração. |
| Relatório `failed` sem data de conclusão | Verificar se existe instante de conclusão confiável nas fontes existentes. A data do pedido ou do início do processamento não comprova a idade da falha. Se a data de conclusão continuar desconhecida, diagnosticar o caso e adiar a exclusão até aprovação de um critério para esse grupo. |
| Evidência inconclusiva | Preservar o estado e reavaliar pela conferência aprovada, com retentativa para falha recuperável. O expurgo informa a categoria e a idade da pendência. Casos persistentes de integridade ou origem exigem encaminhamento registrado para decisão, sem presumir recebimento ou ausência. |

Registrar por motivo a contagem de itens adiados e a idade do mais antigo. Reavaliar impedimentos temporários e identificar no diagnóstico os casos recorrentes que aguardam resolução de domínio. Nenhum desses adiamentos estabelece retenção permanente.

## 7. Requisitos técnicos

### 7.1 Contratos e módulos

- [OpenAPI](../openapi/openapi.json), [contrato AMQP](../contracts/messaging.md), [eventos internos](../contracts/application-events.md), [módulos](../architecture/modules.md) e [dependências](../architecture/dependencies.md) descrevem as fronteiras em uso. `GET /api/v1/sessions/{id}/events` expõe os estados já existentes, e `GET /api/v1/evidence/{id}/content` continua autorizado a professor dono e coordenador. O conteúdo fica disponível somente em `received` ou `received_late` e passa pela checagem de integridade da T23.
- `api.evidencias.recebidas` mantém `evidence_id`, `storage_key`, `sha256`, `size_bytes`, `received_at` e `connection_id` nos recibos novos, além da compatibilidade de cinco campos. As três tentativas AMQP, com 5 s e 15 s antes do `nack` e DLQ na última falha, são independentes das retentativas da conferência. [Contrato de evidências](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/5d86f1ae746a115881bcaf7141b15826d7cda406/docs/project/contratos/evidencias.md), [eventos e integridade](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/5d86f1ae746a115881bcaf7141b15826d7cda406/docs/project/contratos/eventos-e-integridade.md).
- `evidence` mantém a regra de estados e integra a conferência a `ReconcileEvidence`. `EvidenceFiles` e `S3EvidenceFiles` oferecem inspeção tipada. `EvidenceStore` e `JdbcEvidenceStore` selecionam, leem e atualizam candidatos. O vínculo do evento e o fim efetivo passam por `EvidenceEventDirectory` de `monitoring :: api`. O adaptador JDBC em `application` coordena a transação transversal de expurgo e usa as travas existentes. A solução preserva a matriz do Modulith.
- O recibo AMQP e a prova obtida do armazenamento têm origens distintas. Reutilizar a regra transacional de reconciliação, comparação de hash, alertas e idempotência. Modelar a observação do S3 como entrada interna com sua própria proveniência. Guardar `avisos_evidencias` para avisos reais, com seus campos e igualdade de reentrega originais. Um AMQP posterior a uma recuperação via S3 pode ter `received_at` diferente da hora observada no objeto. Validar chave, hash, tamanho e vínculo sem exigir igualdade entre relógios semanticamente distintos. Aplicar `sameUpload` entre recibos genuínos e conservar `primeiro_aviso_em`, rejeição e marcador de alerta quando aplicáveis. Aplicar a regra temporal comum às entradas por aviso, por `PrintRegistrado` e pela recuperação de publicações. Se um aviso precisar de prova S3 adicional, conservar o aviso genuíno de forma durável e deixar a conclusão disponível para reprocessamento, com o ack somente após persistência e sem I/O de rede sob a trava da evidência.

### 7.2 Constatação no MinIO e integridade (P-02)

O Java usa AWS SDK v2 em path-style. O `read` atual destina-se ao download e converte a maior parte dos erros S3 em `CORRUPT`. A conferência usa HEAD, validação de metadados, tamanho, SHA-256 e versão, com a reconciliação da T23. A conferência preserva informações de ausência e falha. Usar `MINIO_ENDPOINT`, `MINIO_API_ACCESS_KEY`, `MINIO_API_SECRET_KEY`, `MINIO_EVIDENCE_BUCKET` e chave exata `sessoes/{session_id}/{participation_id}/{evidence_id}.jpg`. A política `argos-api-read` dá `GetBucketLocation` e `ListBucket` para ambos os buckets definitivos, mais `GetObject` e `GetObjectVersion` nesses objetos. O escritor da T22 tem `PutObject` no prefixo de evidências e `GetBucketLocation`. Nenhuma credencial extra é necessária para a sondagem proposta.

| Resultado da sondagem | Tratamento |
| --- | --- |
| `HEAD` bem-sucedido | Validar os metadados e o vínculo e verificar os bytes conforme abaixo. |
| `HEAD 404` genérico | Confirmar por `GET` limitado com range de um byte que retorne `NoSuchKey` identificável. Se o GET encontrar objeto ou não distinguir a causa, manter o resultado inconclusivo. Bucket incorreto/ausente, endpoint incorreto, resposta de proxy e delete marker inesperado exigem diagnóstico. Delete marker ou expiração confirmada prova ausência da versão corrente naquele instante. Em recuperação muito antiga, exigir prova histórica antes de marcar. |
| `403`, `401`, acesso negado, resposta incompleta, redirect inesperado ou bucket ausente | Preservar estado e diagnosticar configuração/autorização. A falta de `ListBucket` pode levar S3 a devolver 403 para chave inexistente. |
| Timeout, indisponibilidade, `429`, `500/502/503/504`, circuito aberto | Preservar estado e reagendar. A prova e a decisão persistente só seguem após resposta conclusiva. |

Conferir o mapeamento na release MinIO fixada pela infra, com a política real da API e outra identidade de teste sem autorização. Em S3, HEAD pode expor apenas o status genérico, sem o erro específico. [AWS HeadObject](https://docs.aws.amazon.com/AmazonS3/latest/API/API_HeadObject.html), [AWS GetObject](https://docs.aws.amazon.com/AmazonS3/latest/API/API_GetObject.html), [política versionada](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/5d86f1ae746a115881bcaf7141b15826d7cda406/minio/policies/api-read.json).

A T22 grava `x-amz-meta-sha256` e `Content-Type: image/jpeg` ao iniciar o multipart. A versão criada condicionalmente ao concluir o multipart tem `Content-Length`, `Last-Modified` e, com versionamento, identificador de versão do S3. `Content-MD5` protege a parte. O ETag retornado serve à finalização do multipart. A T22 valida o SHA-256 do corpo e grava tamanho e `received_at` no journal **antes** do upload. O JPEG não tem metadados `received_at` ou `connection_id`. `Last-Modified` pode demonstrar a gravação do objeto dentro da resolução do servidor, sujeito a teste de interoperabilidade e ao intervalo de incerteza do relógio. Nunca usar ETag como SHA-256, nem usar a leitura atual como horário da gravação.

Verificar chave prevista, versão do HEAD no GET, tipo de conteúdo, bytes JPEG e tamanho entre 1 e 2.000.000 bytes, com limite aplicado também ao stream. Usar a mesma versão para conferir tamanho e recalcular SHA-256 dos bytes. Se a versão não puder ser fixada, o GET deve comprovar que ainda se refere à mesma representação e aos mesmos metadados. O ETag pode ser usado como condição de leitura, sem função de hash. Confirmação exige consistência entre bytes e SHA-256 do produtor e comparação com o declarado pelo evento da T20. Se os bytes confirmarem o hash do objeto mas ele divergir do evento, usar o alerta da T23. Se os próprios metadados não forem comprováveis, estiverem ausentes ou divergirem dos bytes, preservar o estado e diagnosticar a inconsistência. Um download que desaparece ou muda após HEAD positivo gera nova verificação.

A chave comprova sessão, participação e id da evidência no prefixo controlado. O evento identifica a conexão que declarou o print. Quando houver mais de uma origem plausível, a recuperação exige recibo genuíno autenticado compatível ou outra fonte de prova aprovada. Usar apenas vínculos verificáveis e manter a observação S3 como entrada interna da T23, sem criar recibo AMQP ou atribuir uma conexão por inferência.

Usar `Last-Modified` como prova temporal somente após comprovar sua semântica e precisão na versão real do MinIO usada pelo projeto. Em Testcontainers, variar o intervalo entre início, envio da parte e conclusão do multipart. Capturar a referência temporal da conclusão e a versão retornada, confrontar o HEAD/GET dessa versão com a referência e repetir nos dois lados da fronteira. Registrar resolução, arredondamento e desvio observado em relação ao relógio da API. Se a incerteza alcançar a fronteira, conservar o estado e diagnosticar a prova insuficiente. `received_at` do journal indica a reserva do recebimento, anterior ao upload, e isoladamente é insuficiente para comprovar a conclusão do armazenamento.

Quando a origem ou o horário de conclusão continuarem sem prova suficiente, descrever a menor alteração que resolva a lacuna, com arquivos, impacto no contrato e justificativa. Apresentar a proposta e aguardar autorização antes de modificar a T22 ou qualquer repositório auxiliar.

### 7.3 Concorrência, recuperação e agendamento (P-04 aprovada)

O backend já usa `@Scheduled` para fim de sessões (10 s), presença (`PresenceScheduler`, 1 s após atraso inicial de 15 s), lacunas de sequência (10 s), manutenção de SSE (15 s), reenvio de relatórios (30 s) e recuperação da T23 (30 s). Há bloqueio pessimista em sessão/conexão/relatório, `pg_advisory_xact_lock` por conexão no `monitoring`, por evidência no `JdbcEvidenceStore`, unicidade de vínculos, inserções idempotentes e reenvio Modulith por ouvinte. `SessionClock`, `MonitoringClock`, `ParticipationClock` e `ReportClock` usam relógio real. A T23 usa `clock_timestamp()` e `CURRENT_TIMESTAMP`. A suíte existente controla instantes passados a casos de uso e prepara datas de fixtures no banco isolado, por exemplo em `EvidenceIntegrationTest`. A V5 usa o relógio do PostgreSQL para concessões. Propõe-se injetar `java.time.Clock` nas decisões temporais da T29, passar instantes como parâmetros das consultas e substituir o bean por `Clock.fixed` ou relógio de teste ajustável. Preservar a autoridade do banco para as concessões existentes.

| Rotina | Configuração inicial aprovada |
| --- | --- |
| Conferência | Conferência a cada 30 s, retentativa programada de 60 s e lote de até 50 evidências. Propriedades previstas `argos.evidence.pending-check.interval`, `batch-size`, `run-budget`, `retry-delay` e `enabled`. Validar o orçamento inicial de 20 s. Selecionar por estado, sessão finalizada, prazo devido e próxima tentativa, em ordem estável. Retentar com intervalo e distribuir o trabalho de modo que falhas antigas não bloqueiem novas evidências. Ao reiniciar, buscar vencidas inclusive se a API estava desligada no instante do prazo. |
| Expurgo | Expurgo diário às 03:00 em `America/Fortaleza`, em lotes de até 500 registros. Propriedades previstas `argos.retention.schedule`, `zone`, `batch-size`, `max-batches`, `run-budget` e `enabled`. Validar os limites iniciais configuráveis de 10 lotes e 60 s por execução. O disparo a cada minuto usa a janela vencida mais recente, inclusive na primeira verificação após reinício. Ao atingir o teto no mesmo processo, registrar o backlog e retomá-lo no próximo ciclo diário. |
| Relógios e execução | Zona usada para o disparo diário. Comparações de domínio em `Instant`, com limites 10 min e 180 dias fixos. Usar agendamento Spring existente e executor limitado para a T29, sem ocupar a execução de presença ou sessão durante I/O externo. Nenhum timer de sessão em memória é necessário. |

Na conferência, buscar lotes limitados e fazer a consulta S3 fora da transação. Revalidar vínculo, estado, recibo e fim efetivo em transação curta com o lock de evidência da T23. Dar precedência ao recebimento válido já registrado e manter atualização e alerta na mesma unidade transacional. A busca por pendências recupera o trabalho após reinício. O cursor avança após examinar o candidato, inclusive em erro técnico. Enquanto a falha aguarda o retry de 60 s, novas pendências continuam elegíveis. Ao fim da lista, a próxima rodada recomeça a busca. A posição da seleção e o intervalo de retry ficam na instância. O reinício reencontra as pendências no PostgreSQL. Reusar `minio` nos registries Resilience4j, com os timeouts configurados (conexão 2 s, leitura 3 s), até duas tentativas totais para falha transitória e pausa de 200 ms. Erros de autorização preservam o estado. Se o circuito estiver aberto, limitar chamadas nessa rodada.

No expurgo, usar locks PostgreSQL existentes ou o mesmo padrão de trava transacional para evitar que dois trabalhadores excluam o mesmo grupo. Ordenar por âncora e id e limitar tamanho do lote, duração e espera por lock. Cada lote confirma os grupos completos. Em falha, a transação reverte aquele lote e o próximo disparo pode reencontrar os restantes. Validar primeiro se agendamento Spring, busca por elegibilidade, bloqueios e reexecução idempotente bastam para recuperar o ciclo. O corte é derivado da janela, e os lotes já confirmados ficam fora da próxima seleção. A rotina deve respeitar a ordem dos locks dos escritores atuais. Validar os orçamentos com dependências lentas ou indisponíveis e conferir se presença e encerramento continuam nos respectivos prazos. Usar logs estruturados para duração, trabalho processado, remoções confirmadas, tentativas, falhas, adiamentos por categoria e idade do mais antigo. Omitir imagens, credenciais, tokens, chaves de armazenamento completas e dados pessoais.

### 7.4 Expurgo referencial e trabalho em andamento

A migration mais recente é `V7__evidence_receipts.sql`. O PostgreSQL não cria automaticamente índice nas colunas que referenciam FKs. A ordem abaixo usa o estado verificado nas migrations e confirma, na implementação, o catálogo do PostgreSQL e as dependências lógicas no application-event registry. O DER-012 e o RNF-10 exigem preservar o histórico protegido.

1. **Eventos e evidências.** V2 dá FK obrigatória e `UNIQUE` em `evidencias.evento_id → eventos.id`. `eventos.evidencia_id` da V4 é declaração lógica, sem FK reversa. Quando ambos estiverem vencidos e liberados pela política de origem, excluir evidência antes do evento na mesma transação. Preservar evento referenciado por evidência recente. Também preservar o par quando o evento ficar por retenção ou dependência, evitando que a projeção da T21 volte a apresentar `pending` pelo fallback do evento. Evento sem evidência pode sair se estiver vencido e livre de dependências. Usar o lock de evidência para disputar com `onPrint`/`onReceipt`, e o da T20 para candidatos cuja remoção interfira na cadeia da conexão. Preservar predecessores/âncoras HMAC e registros necessários a eventos retidos ou processamento ainda em curso, inclusive `hmac_key_reissued`. Testar que a expiração preserva a continuidade da cadeia e a deduplicação. A decisão para esta entrega é preservar os eventos do cliente (T20), seus registros de integridade de servidor e as evidências vinculadas. Preservar também `hmac_key_reissued` para continuidade da cadeia. O expurgo de dados da T20 aguarda política explícita de reentrega. Manter a aceitação de eventos anteriores ao fim enviados depois, conforme RNF-24.
2. **Avisos e alertas.** A V7 tem PK `evidencia_id` e FK de `conexao_id` para `conexoes`, mas nenhuma FK para `evidencias` ou para `alerta_sem_evento_id`. O marcador de P-01 foi concebido para sobreviver ao expurgo do evento-alerta. `evidence_inconsistent` tem `evidence_id` e `event_id` em JSON. `evidence_event_missing` tem `evidence_id` em JSON. Preservar alertas pelo próprio `eventos.recebido_em`. Se um alerta retido requer o par original, adiar a remoção desse par. Preservar avisos não resolvidos e marcadores necessários a reentrega, reconciliação posterior e idempotência. Avaliar em P-05 se algum aviso resolvido vinculado pode ser removido com segurança no mesmo lote do par. Até decisão, preservar os avisos que sustentam a deduplicação existente e diagnosticar volume. P-06 aprova a preservação provisória dos avisos legados sem origem comprovável, com diagnóstico. Sua política de retenção e exclusão automática continua pendente. A T29 não emite `evidence_event_missing` para evidência com evento e objeto ausente.
3. **Relatórios e T48.** V5 tem `reservas_geracao_relatorio.report_id → relatorios.id`, como PK/FK. Excluir a reserva de um relatório elegível antes do pai, na mesma transação e com bloqueio da linha do relatório usado pela reserva e pela T27. Preservar fila de trabalho válida, autorização vigente, finalização incompleta e dados ainda exigidos pela conclusão autorizada. Um pedido válido em geração pode precisar de eventos/evidências da sessão ou participação pela T51. Proteger o conjunto ainda necessário à geração ativa e reavaliá-lo após a conclusão do pedido. PDF definitivo já gerado é um objeto independente. Os relatórios consultam eventos e evidências pela sessão ou participação. Uma conclusão posterior para um id expurgado vai à DLQ pelo contrato atual de relatório inexistente. Qualquer política de reconhecimento especial de reentrega pós-expurgo precisa de decisão em P-05.
4. **Spring Modulith e histórico.** `event_publication` (V2, modo UPDATE) guarda payload serializado, tipo, listener, estado e data de conclusão, sem FK. Antes de excluir pais, conferir publicações incompletas pertinentes por tipo/identificador de ouvinte e conteúdo interpretado do evento, incluindo `PrintRegistrado`, `RelatorioSolicitado` (publisher e audit) e publicações que ainda alimentam projeções protegidas. Tratar formatos desconhecidos que possam referir o candidato como impedimento verificável. Revalidar essa condição junto da exclusão usando os locks de domínio. Adiar a exclusão quando a liberação das dependências permanecer inconclusiva. Preservar publicações e trilha append-only `auditoria`. `auditoria.entidade_id` é uma referência histórica, sem FK genérica ao relatório. `eventos` referencia conexão e usuário revisor. `relatorios` referencia sessão, participação opcional e solicitante. Preservar esses pais e seus vínculos, além de usuários, computadores, sessões, participações, conexões, presets e versões de blacklist. Nenhum `ON DELETE CASCADE` é necessário.

#### P-05 — Alternativas mínimas a validar

A PK de `eventos.id` e a unicidade por conexão/sequência deduplicam enquanto a linha existe. O `ultimo_numero_sequencia` informado pelo heartbeat pode avançar antes da persistência de um lote e é insuficiente para diferenciar uma retransmissão de uma entrega nova fora de ordem.

A menor opção, se a equipe aprovar um horizonte finito, é vedar novas admissões para conexões definitivamente encerradas após esse horizonte e aplicar a mesma regra no consumidor, inclusive para lotes já publicados. Depois de drenar ou resolver os lotes anteriormente aceitos e de liberar as publicações e vínculos ativos, o expurgo pode processar cada conexão liberada sob a trava da T20. A regra precisa proteger predecessores e âncoras HMAC necessários para eventos que continuem em uso. Isso reaproveita o encerramento persistido e evita nova tabela. Se a equipe decidir manter a recepção tardia sem horizonte, será necessário conservar pelo menos os identificadores de deduplicação e a prova mínima da cadeia para distinguir eventos novos de retransmissões.

O horizonte, o tratamento de lotes anteriormente admitidos e a solução de persistência aguardam aprovação. O expurgo integral dos eventos da T20 e das evidências vinculadas continua indisponível.

### 7.5 Índices e custo das consultas

A entrega usa as migrations V1–V7. A medição inicial comparou as consultas em
100.000 eventos e 30.000 evidências sintéticas. Os tempos da configuração
existente ficaram dentro dos orçamentos na amostra. O expurgo em lotes e as
travas não exigiram nova tabela. [Planos e limites da amostra](../testing/019-validacao.md#avaliação-dos-índices-candidatos).

A revisão da T06 indicada no pedido lista os quatro pontos abaixo. A issue #9 está fechada e o PR #34 integrado. O comentário histórico sobre índices não apareceu nos comentários da issue, do PR nem no commit da V2 consultados. As quatro sugestões foram verificadas diretamente no schema.

| Ponto da revisão | Existência em V1–V7 e proposta |
| --- | --- |
| `conexoes.participacao_id` | FK em V2, sem índice iniciado por ela. A conferência parte de evidência/evento e usa PK da conexão e da participação. Medir o plano antes de propor índice que beneficiaria principalmente consultas de participação. |
| `relatorios.sessao_id` | FK em V2, sem índice dedicado. O expurgo começa por elegibilidade temporal/estado e encontra a reserva pela PK. Avaliar o índice de sessão apenas se a consulta de proteção de geração ativa demonstrar necessidade real para a T29. |
| `eventos.recebido_em` | Sem índice temporal. A unicidade `(conexao_id, numero_sequencia)` dá acesso por conexão. Candidato a B-tree `(recebido_em, id)` para corte e paginação do expurgo. |
| `evidencias.status_evidencia` | Sem índice em V1–V7. Candidato a índice parcial de pendentes disposto conforme a consulta aprovada de seleção, ordenação e retry. Comparar com a estratégia de começar pela sessão finalizada quando sua seletividade for melhor. |

As PKs de `eventos`, `evidencias`, `relatorios` e `avisos_evidencias`, o índice implícito de `UNIQUE(evidencias.evento_id)`, a PK/FK da reserva, o índice parcial `ix_eventos_evidencia_id` e `ix_avisos_evidencias_prazo` já atendem a lookups e correlação específicos. O índice do prazo V7 atende à varredura P-01, com predicado próprio. Os índices V6 servem às consultas da auditoria. Testar `EXPLAIN (ANALYZE, BUFFERS)` com registros sintéticos, backlog e predicados reais do expurgo e da conferência. Priorizar os planos de `eventos.recebido_em` e `evidencias.status_evidencia`. Avaliar `conexoes.participacao_id`, `relatorios.sessao_id` ou outra expressão somente com benefício comprovado para uma consulta da T29. Caso um índice ou outra persistência seja justificada, usar a próxima migration livre e preservar as migrations já aplicadas.

### 7.6 Retenção de objetos (T08)

Os buckets privados `argos-evidence` e `argos-relatorios` têm versionamento, Object Lock em Governance por 180 dias e lifecycle para versão atual com 180 dias, versão não atual com um dia e remoção de delete markers expirados. A expiração da atual pode tornar a versão inacessível por GET comum antes da remoção física. A remoção assíncrona de uma versão depende da elegibilidade do lifecycle e do fim do Object Lock. O provisionamento verifica as três regras, recusa ativá-las silenciosamente em bucket povoado com histórico não conferido e preserva os objetos existentes. O bucket privado versionado `argos-relatorios-temporarios` tem política e retenção separadas, com limpeza ligada à reserva ainda pendente. A T29 opera no PostgreSQL e o lifecycle da T08 é a autoridade para remover objetos definitivos, em cadência própria. [SPEC-011 T08, §§ 7, 12 e 15](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/5d86f1ae746a115881bcaf7141b15826d7cda406/docs/specs/011-filas-dlq-object-lock-retencao.md), [provisionamento](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/5d86f1ae746a115881bcaf7141b15826d7cda406/minio/provision.sh), [semântica S3](https://docs.aws.amazon.com/AmazonS3/latest/userguide/lifecycle-expire-general-considerations.html).

## 8. Critérios de aceitação

A correção na fronteira exige aviso genuíno. Os critérios de expurgo abaixo se aplicam aos grupos autorizados pela política de reentrega.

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

| Caso oficial | Automação e evidência registrada | Homologação manual | Estado integral |
| --- | --- | --- | --- |
| EVD-015 — Não recebida | Conferência antes e no limite de dez minutos, ausência comprovada, nova instância do agendador lendo a mesma base e consulta autorizada do estado. Sessão ativa preservada. | Conferência visual e roteiro no Insomnia a executar. | A EXECUTAR |
| NFR-23 — Estado da evidência | Entrega das transições, metadados S3, hash, acesso negado, indisponibilidade e corrida com aviso. O histórico recebido é preservado quando um marcador oculta o JPEG. | Exibição e acesso no Compose habitual a executar. | A EXECUTAR |
| NFR-32 — Retenção | Expurgo do subconjunto autorizado, corte estrito inclusive para evidências, reexecução, rollback, janela perdida e travas concorrentes. Configuração de 180 dias e expiração acelerada da versão corrente registradas separadamente. | Conferir configuração da T08 no habitual sem manipular datas ou dados. Expurgo integral depende da política de reentrega da T20. Expiração efetiva após 180 dias segue sem observação. | BLOCKED |
| TRN-18 — Evidência após o encerramento | Multipart real atravessando o fim da sessão, aviso genuíno depois da conferência, limites inconclusivos e encerramento automático pendente. | Upload com binário da T22 a executar. Captura nativa depende da T25. | A EXECUTAR |

Os resultados de cada cenário e as parcelas de NFR-32 estão no [registro T42](../testing/019-validacao.md).

### 9.2 Cobertura técnica complementar

TRN-18 distingue armazenamento tempestivo, recebimento tardio do aviso e prova temporal inconclusiva. Para NFR-32, avaliar as parcelas de P-07 separadamente e verificar os adiamentos descritos em P-03 e P-05.

| Verificação | Cobertura automatizada | Limite da evidência |
| --- | --- | --- |
| Agendamento da conferência | Seleção por fim persistido, nova instância do job, avanço do cursor sob falha antiga, lote e orçamento de início de trabalho. | A cadência é por instância. Pode haver leitura S3 duplicada, com revalidação e aplicação sob o lock da evidência. |
| Expurgo | Ciclo recuperado após o horário diário, corte da janela original, limites de lote, rollback, trava concorrente e reexecução. | Os testes usam fixtures de PostgreSQL e relógio controlado. |
| Integridade e resiliência | JPEG versionado, divergência com o evento, ausência tipada, acesso negado, indisponibilidade e correção por aviso. | A data S3 informa um segundo. Se esse intervalo atravessar uma fronteira, a decisão permanece inconclusiva. |
| Retenção de objetos | Verificação da configuração da T08 e expiração acelerada de versão corrente em bucket descartável. | O HTTP 500 com JPEG oculto demonstra o contrato de leitura na ausência do objeto. A remoção física após 180 dias requer observação própria. |

### 9.3 Ambientes e evidências

- **Manual.** Compose habitual do `argos-infra`, com seu `.env` já utilizado, PostgreSQL, RabbitMQ e MinIO locais. Keycloak em 8081 no realm `argos-dev`, backend em 8080, Evidências em 8082 conforme T22 e dashboard em 5173. Iniciar a T22 pelo procedimento local dela com diretório de journal persistente, usando as dependências desse Compose. No Insomnia, usar contas fictícias, obter token normalmente, criar sessão/participação de teste, enviar evento e JPEG sintéticos pelas rotas existentes e consultar os estados autorizados. Para passar o limite no ambiente habitual, esperar o prazo normal. Testes manuais usam os mesmos arquivos, portas, rede e realm.
- **Automatizado.** JUnit com Clock injetado, PostgreSQL/Flyway e MinIO em Testcontainers, com RabbitMQ para corridas e reentregas. Usar a versão MinIO da T08 e instalar a política `argos-api-read` com usuário de teste dedicado para a API. Usar fixtures em banco descartável para datas antigas e testes de lifecycle em recursos descartáveis. Preservar relógio do SO, datas e dados existentes no ambiente habitual. Prometheus, Grafana e branch T35-infra são dispensáveis.
- Para T42, registrar SHA, perfil, versão da imagem, instantes, caso, comando, resultado e limitações. Anexar respostas do Insomnia redigidas e relatório de testes. P-07 aprova quatro registros distintos para NFR-32/T42. Registrar o expurgo relacional com Clock controlado, a configuração de lifecycle e retenção de 180 dias, o teste acelerado de expiração em bucket descartável e a expiração efetiva após 180 dias. A última continua não observada. Os demais resultados não a substituem.

## 10. Plano de implementação

- [x] Registrar autorização de implementação, reverificação por aviso genuíno e preservação dos registros da T20 nesta entrega.
- [x] Adicionar inspeção S3 tipada e estender a reconciliação transacional da T23.
- [x] Integrar seleção e reavaliação de pendências ao agendamento Spring, reusando os locks e injetando Clock.
- [x] Implementar o ciclo diário e as exclusões limitadas dos grupos autorizados com locks e verificações referenciais.
- [x] Executar a suíte automatizada e registrar as parcelas demonstradas para T42.
- [ ] Executar a homologação no Compose habitual e validar o CI remoto.

| Arquivos previstos após aprovação | Responsabilidade |
| --- | --- |
| `evidence/.../usecases/ReconcileEvidence.java`, `domain/`, `ports/EvidenceFiles.java`, `ports/EvidenceStore.java`, `storage/S3EvidenceFiles.java`, `persistence/JdbcEvidenceStore.java` e agendamento no módulo | Prova do objeto, estado e transações com o fluxo existente da T23 |
| `monitoring/.../api/EvidenceEventDirectory.java` e adaptador, conforme necessidade demonstrada | Consulta do fim efetivo e do vínculo original pelos contratos existentes |
| `application/.../config/` ou pacote de composição da retenção e APIs de persistência dos módulos responsáveis | Coordenação do expurgo, agenda e diagnóstico de execução |
| `application/src/main/resources/application.yml` e eventual migration seguinte a V7 | Propriedades externas e persistência ou índices justificados |
| `application/src/test/java/br/edu/argos/evidence/` e testes de integração de retenção em `application/src/test/java/br/edu/argos/` | Cenários automatizados, regressão modular e verificação das políticas no MinIO |
| `docs/specs/019-rotinas-agendadas.md` e `docs/specs/README.md` | Progresso e resultados. Revisões de contrato em outros repositórios dependem de aprovação própria. |

## 11. Dependências e decisões pendentes

Os identificadores P-01 a P-07 abaixo pertencem à T29. P-01/P-02 da T23 já foram aprovadas e integradas.

| Item | Tipo | Efeito e decisão solicitada | Estado |
| --- | --- | --- | --- |
| P-01 — RN-18 × #19 | Produto/contrato | Preservar RN-18 e validade do JWT. Reavaliar `not_received` somente por aviso AMQP genuíno. Pendência externa de alinhamento formal da issue com a fonte de verdade. | APROVADA PARA ESTA ENTREGA |
| P-02 — Prova sem AMQP | Integridade/contrato | Conferir HEAD, metadados, tamanho, SHA-256 e versão pela T23. A prova usa `Last-Modified` com resolução de segundo na release auditada, e mantém inconclusivos os intervalos que cruzam as fronteiras. | ESTRATÉGIA TÉCNICA APROVADA |
| P-03 — Retenção relacional | Produto/dados | Aplicar as âncoras aprovadas para os elegíveis. Preservar exatamente 180 dias. Diagnosticar relatórios antigos em curso, `failed` sem data confiável e evidências inconclusivas. O critério para remoção desses grupos protegidos continua pendente. | APROVADA COM ADIAMENTOS |
| P-04 — Agenda e operação | Configuração | Conferir a cada 30 s, retentar após 60 s e usar lote inicial de 50 evidências. Expurgar às 03:00 em `America/Fortaleza`, com lote inicial de 500 registros. Reutilizar Spring, transações e locks existentes. | APROVADA |
| P-05 — Reentrega e histórico referencial | Dados/contrato | Preservar eventos da T20 e evidências vinculadas nesta entrega. Expurgo desses registros, arquivamento e horizonte de replay aguardam política explícita da equipe. | PRESERVAÇÃO APROVADA |
| P-06 — Avisos legados sem origem | Dados | Preservar provisoriamente e diagnosticar. Vínculos exigem prova. A política de retenção e qualquer exclusão automática seguem em aberto em `0812-T23-P02`. | PRESERVAÇÃO PROVISÓRIA APROVADA |
| P-07 — Evidência temporal da T08 | Validação | Registrar separadamente expurgo relacional com Clock, configuração do lifecycle e retenção de 180 dias, expiração acelerada em bucket descartável e expiração efetiva em 180 dias. A expiração efetiva ainda não foi observada. | ESTRATÉGIA DE TESTES APROVADA |
| #15 e T25 | Dependências | O código e os contratos da #15 estão nos SHAs auditados. A captura nativa da T25 continua pendente. A T22 real com JPEG sintético está disponível para a rodada da T29. | #15 integrada. T25 aberta. |

## 12. Registro de implementação e validação

| Campo | Registro |
| --- | --- |
| Arquivos modificados | Conferência no módulo `evidence`, expurgo e agendamento na composição `application`, propriedades, testes, README e índice. |
| Comandos executados | `git status`, `git log`, `git merge-base --is-ancestor`, `git ls-tree`, `gh api` para issues/comentários/linhas do tempo, PRs/revisões, branches, comparação do cliente e listagem remota de specs. Leitura de docs, fontes e migrations com `cat`, `sed` e `rg`. |
| Testes executados | `./mvnw -B -ntp verify` em cópia temporária do reator, com 999 testes aprovados. Spotless, Checkstyle e SpotBugs passaram e JaCoCo gerou o relatório agregado. [Registro da T42](../testing/019-validacao.md). |
| Resultados observados | Divergência de RN-18 com a #19, `received_at` da T22 anterior ao upload, cobertura de leitura da política MinIO, dependências integradas e T25 aberta. A implementação foi autorizada com preservação dos eventos da T20 e reverificação somente mediante aviso. |
| Evidências disponíveis | Links de issues/PRs, SHAs, contratos e arquivos versionados referenciados nesta SPEC. Os testes citados por outras tarefas são histórico delas. |
| Pontos tratados | A correção de `not_received` depende de aviso genuíno e prova S3. A inspeção distingue ausência de erro técnico ou autorização. A hora inicial do journal não comprova a conclusão da gravação. |
| Limitações | Comentário histórico de índices não localizado na consulta do GitHub. Políticas e schema auditados pelas fontes versionadas. A precisão de `Last-Modified` limita a decisão na fronteira. A homologação no Insomnia, a expiração real após 180 dias e a política de expurgo da T20 dependem das parcelas registradas em `019-validacao.md`. |

## 13. Definition of Done

- [x] Autorização de implementação e decisões desta entrega registradas.
- [ ] Conferência e expurgo implementados no escopo aprovado, sem mudanças funcionais fora da issue.
- [ ] CA-01 a CA-09 demonstrados, com integridade referencial, compatibilidade e privacidade revisadas.
- [ ] Quatro casos oficiais executados e rastreados no relatório T42, com limitações explícitas.
- [ ] Testes e análise estática verdes em CI e PR revisado e integrado ao `develop` na etapa autorizada.
