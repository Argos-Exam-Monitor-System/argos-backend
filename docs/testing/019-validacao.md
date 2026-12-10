# Registro de validação da T29

Branch `feature/rotinas-agendadas`, base local `e8982cbd0e9d0e520cf47cda5b02b70e6531a009`
e alterações locais da T29. Validação em 08/12/2026 com Java 21 e Docker. Testes
automatizados usam PostgreSQL 16.6, RabbitMQ 3.13.7 quando necessário e MinIO
`RELEASE.2025-09-06T17-38-46Z`, em contêineres descartáveis.

## Cobertura da issue

| Item | Entrega | Limite registrado |
| --- | --- | --- |
| Expurgo diário após 180 dias | Agendamento às 03:00 em `America/Fortaleza`, corte estrito e exclusão dos grupos autorizados. PostgreSQL coordena os lotes, a concorrência e o rollback. | A preservação aprovada da T20 inclui eventos do cliente, seus registros de integridade, âncoras de HMAC e evidências vinculadas. Relatórios sem data confiável de conclusão e dependências válidas também ficam protegidos. |
| Conferência a partir do fim mais dez minutos | HEAD e GET com identidade de leitura. O GET confirma ausência específica ou valida metadados, versão, tamanho e SHA-256 do armazenamento. A T23 aplica o estado com o lock da evidência. Avisos genuínos de uma sessão já encerrada permitem inspecionar a versão na próxima rodada, mesmo antes do limite da ausência. | Erros técnicos, acesso negado, ausência histórica inconclusiva, origem ambígua e horário na fronteira mantêm o estado. |
| Recebimento depois da conferência | Aviso AMQP genuíno e pendente aciona a reverificação. Uma gravação tempestiva comprovada pode corrigir `not_received`. | O backend preserva a RN-18 e o prazo do JWT. A folga residual após fim antecipado pode permitir que a T22 escreva um objeto. A T29 recusa reconciliá-lo se comprovar conclusão fora do prazo. O lifecycle continua responsável pelo objeto. |
| Exclusão dos objetos | Lifecycle da T08, verificado com os scripts já versionados da infra. | Expiração real após 180 dias ainda não observada. Histórico protegido pode indicar `received` ou `received_late` mesmo com o JPEG indisponível pelo lifecycle. Nesse caso o download autorizado responde HTTP 500, sem enviar o JPEG e sem alterar o estado histórico. |

## Alcance efetivo do expurgo

| Grupo | Regra implementada |
| --- | --- |
| Eventos do servidor | Podem sair abaixo do corte estrito por `recebido_em`, exceto `hmac_key_reissued`, `event_chain_broken` e `client_restarted_offline`. Aplica-se aos eventos de participação, conexão e troca, e a alertas de evidência, se estiverem livres das dependências verificadas. A referência ao aviso órfão pode sobreviver ao alerta já expurgado. |
| Eventos do cliente e evidências vinculadas | Permanecem protegidos pela decisão de reentrega da T20. Isso mantém as chaves de deduplicação e os eventos necessários à cadeia HMAC. |
| Evidências de eventual evento de servidor elegível | Só saem junto do evento pai, antes dele na mesma transação, quando o estado é diferente de `pendente`, a data mais recente entre criação e recebimento fica abaixo do corte e inexiste aviso não resolvido ou outra referência ativa. O fluxo normal da T23 origina a evidência de um evento de cliente. |
| Relatórios e reservas | Só saem relatórios `pronto` com `gerado_em` presente e `GREATEST(solicitado_em, gerado_em)` abaixo do corte. A V5 é removida antes do relatório. Concessão ativa ou finalização por concluir sem recibo protegem o grupo. Relatórios `pendente`, `processando` ou `falhou` sem data de conclusão confiável permanecem. Um relatório ativo também protege dados da sua sessão ou da participação abrangida. |
| Publicações, histórico e avisos | Publicação incompleta do Modulith com referência ao candidato, alerta com referência à evidência ou aviso ainda em reconciliação impedem a exclusão do grupo correspondente. Usuários, sessões, participações, conexões, auditoria da T52, avisos da T23 e publicações do Modulith não são apagados pela rotina. |

O expurgo integral ainda não está disponível. A menor proposta para a T20
depende de uma janela de reentrega aprovada e aplicável na rota e no consumidor,
com liberação da conexão após drenar seu trabalho pendente e proteger os
predecessores HMAC ainda usados. Nenhuma regra de replay foi implementada.
[Detalhes e alternativa sem horizonte finito](../specs/019-rotinas-agendadas.md#p-05--alternativas-mínimas-a-validar).

## Comandos e evidências

```sh
./mvnw -B -ntp verify
./mvnw -B -ntp -pl application -am test \
  -Dtest=EvidenceIntegrationTest,RetentionSweepIntegrationTest,ApplicationModulesTest \
  -Dsurefire.failIfNoSpecifiedTests=false
```

O `verify` final rodou o reator inteiro em uma cópia temporária dos arquivos
do backend, para isolar a compilação do workspace aberto no IDE. Foram
**999 testes, zero falhas, zero erros e zero ignorados**, com 17 em
`EvidenceIntegrationTest`, dois em `RetentionSweepIntegrationTest` e dois
em `ApplicationModulesTest`. Spotless e Checkstyle passaram, SpotBugs
registrou zero alertas e JaCoCo gerou o relatório agregado com **95,21% das
linhas** e **79,56% dos ramos**. Os XMLs JUnit em
`application/target/surefire-reports/` registram os resultados por método.
O roteiro manual no Compose habitual está preparado e segue pendente.

### Casos da revisão temporal e operacional

| Cenário | Evidência automatizada |
| --- | --- |
| Multipart iniciado antes do fim e concluído depois | `classifiesTheCompletedMultipartWhenItCrossesTheEffectiveEnd` testa duas versões reais e reconcilia os avisos antes do prazo de dez minutos. Só o segundo JPEG recebe `received_late`. |
| Multipart iniciado dentro da janela e concluído fora dela | `rejectsAMultipartStartedInsideTheWindowButCompletedAfterIt` situa o limite entre o envio da parte e a conclusão observada. O aviso recebe `fora_da_janela` e a consulta do conteúdo responde 409. |
| Aviso consumido após a conferência | `repairsAnAbsenceOnlyAfterTheGenuineReceipt` verifica que o objeto dentro do prazo, por si só, não corrige `not_received`. O aviso genuíno permite comprovar o JPEG e corrigir para `received_late`. |
| JPEG tempestivo sem aviso | `reconcilesLostNoticeAndDivergentHashFromRealMultipart` verifica HEAD e leitura da versão, `received` com download e divergência de hash com alerta único. |
| Ausência observada em corrida com o aviso | `discardsAnAbsenceObservedBeforeTheReceiptCommitted` mostra que o resultado de ausência se torna obsoleto após o recebimento comprovado. |
| Resolução S3 cruza o fim ou o prazo | `keepsTheReceiptPendingWhenTheObjectSecondCrossesABoundary` exercita as duas fronteiras. O estado continua pendente, sem rejeitar ou conciliar o aviso. |
| Token residual após fim antecipado | `rejectsAnObjectStoredAfterTheWindowDespiteAnEarlierJournalTime` confirma `exp` ainda válido e rejeição da reconciliação com objeto tardio. O teste usa MinIO e aviso de fixture. O envio com esse token pela T22 real pertence à homologação manual. |
| Fim automático ainda não escrito | `waitsForTheAutomaticEndWhenTheDeadlineHasElapsed` preserva o aviso pendente e usa a conclusão do JPEG assim que o fim automático está persistido. |
| Reinício, falhas antigas e limites | `marksOnlyDueEvidenceWithProvenAbsence` recria o componente sobre a mesma base. `PendingEvidenceCheckTest` verifica avanço do cursor, limite de seleção e interrupção de novo trabalho após o orçamento. |
| Expurgo, janela perdida e concorrência | `RetentionSweepIntegrationTest` verifica corte exato para as três entidades, vínculos protegidos, exclusão em duas transações concorrentes, rollback, recuperação depois das 03:00 e limite de um lote. |
| JPEG indisponível após marcador de exclusão | `keepsTheHistoryWhenTheCurrentJpegIsHiddenAsAfterLifecycleExpiration` simula o efeito do lifecycle com marcador em MinIO descartável. Preserva o estado recebido, com HTTP 500 no download. |

| Parcela de NFR-32 | Evidência obtida | Resultado |
| --- | --- | --- |
| Expurgo relacional com relógio controlado | `RetentionSweepIntegrationTest` com Flyway em PostgreSQL descartável e relógio fixado na janela diária. Cobriu o corte, FKs, dependências, exclusão concorrente, rollback e reexecução. | PASS |
| Configuração de lifecycle e retenção de 180 dias | `argos-infra/minio/provision.sh` e `argos-infra/tests/t08/minio-validate.sh` executados contra MinIO descartável. Ambos os buckets definitivos tinham regras de 180 dias, versão não atual após um dia e remoção de marcadores expirados. Novas versões herdaram Governance. Os testes negaram exclusão pela API. | PASS |
| Ensaio acelerado | Em outro bucket descartável versionado, um objeto sintético foi criado e observado antes da importação de uma regra de expiração com data fixa já passada. A listagem de versões observou o delete marker criado pelo lifecycle. Nenhuma data do sistema foi alterada. | PASS para a expiração da versão corrente no ensaio |
| Expiração efetiva após 180 dias | A rodada não cobriu o transcurso integral dos 180 dias nem a remoção física de uma versão definitiva protegida após esse período. | BLOCKED |

Para reproduzir as duas verificações de lifecycle, use o Dockerfile da infra na
release acima com os alvos `server` e `client`. Execute o provisionamento e a
validação em um MinIO descartável, com credenciais sintéticas distintas e os JSONs
de `minio/policies` montados em `/policies` como somente leitura. Para a prova
acelerada, use outro bucket descartável com versionamento, carregue um objeto
sintético, aplique uma regra de expiração por data UTC já passada e observe a
listagem de versões até que o scanner acrescente um marcador. Confirme as quatro
parcelas separadamente.

## Matriz de entrega à T42

| Caso oficial | Cobertura automatizada | Validação restante | Estado integral |
| --- | --- | --- | --- |
| EVD-015 | Caso de limite em `EvidenceIntegrationTest`, com leitura HTTP dos eventos da sessão e estado `not_received`. | Conferência visual no ambiente habitual. | A EXECUTAR |
| NFR-23 | MinIO real com JPEG versionado sem aviso, divergência de hash, ausência comprovada, falhas técnicas e reentregas. | Roteiro integral de exibição e acesso no Insomnia/dashboard. | A EXECUTAR |
| NFR-32 | Expurgo do subconjunto autorizado, inclusive corte e rollback, além das parcelas do lifecycle acima. | Expiração real após 180 dias e decisão de reentrega para o expurgo da T20. | BLOCKED |
| TRN-18 | Multipart real e recusa do armazenamento tardio. Aviso genuíno após a conferência corrige somente uma gravação tempestiva comprovada. | Upload pelo binário T22 no Compose habitual e ensaio de captura nativa após T25. | A EXECUTAR |

No ensaio do timestamp, a conclusão do multipart foi atrasada em pelo menos
dois segundos em relação à gravação da parte. O `Last-Modified` da versão
concluída foi posterior à gravação da parte e compatível, na resolução de
segundo, com a requisição e a resposta da conclusão. O teste também preserva
o instante original do recibo AMQP. A prova depende da precisão disponível
e da sincronização de relógios entre a API e o MinIO.

## Avaliação dos índices candidatos

Um PostgreSQL descartável com 100.000 eventos e 30.000 evidências sintéticas
comparou os planos das duas consultas reais com `EXPLAIN (ANALYZE, BUFFERS)`.
Com V1–V7, a consulta de expurgo levou 40,2 ms e a conferência 21,7 ms. Com
índices parciais candidatos, as mesmas consultas levaram 29,8 ms e 19,7 ms
na primeira rodada. Após a revisão da consulta de evidências, a nova
execução mediu 31,5 ms e 16,3 ms com V1–V7, e 21,8 ms e 14,9 ms com os
índices candidatos. A massa concentrava os registros em uma sessão e uma
conexão e carecia de volume representativo de avisos, relatórios e
publicações pendentes. As medições não estimam latência sob concorrência
ou com outras distribuições de dados. A entrega preserva V1–V7.

## Arquivos e proposta de revisão

- Conferência e reconciliação em `evidence`, com os adaptadores JDBC e S3 existentes.
- Agendador, relógio, expurgo JDBC e configuração em `application`.
- Testes de integração em `application/src/test/` e documentação desta tarefa em `docs/` e no README.
- O schema usado continua em V7. A entrega reaproveita as chaves e os índices já existentes.

Commit sugerido: `feat: agendar conferência de evidências e expurgo de registros`.

Título de PR sugerido: **[Feature] Agendar conferência de evidências e expurgo — T29**

Descrição sugerida: implementar a conferência de pendências após o fim efetivo
da sessão com verificação S3 e reaproveitamento da reconciliação da T23. Executar
expurgo relacional diário dos grupos autorizados, com proteção da T20 e dos
vínculos ativos. Registrar a matriz T42, a validação do lifecycle e as parcelas
ainda pendentes. Referência à issue #19.
