# Eventos de aplicação consumidos pela auditoria

Implementação T52 / [SPEC-027](../specs/027-modulo-auditoria.md). Comunicação interna
Spring Modulith, sem fila nova. Os payloads são contratos Java em `:: api`; a
serialização persistida no registry é gerenciada pelo Modulith e não é o payload AMQP.

| Evento público | Fonte do contrato | Ação / entidade na auditoria | Autor | Momento | Identidade |
| --- | --- | --- | --- | --- | --- |
| `participation.api.IngressoSolicitado` | SPEC-013 §7.1, T14 | `participation.requested` / `participation` | `participantId` | `requestedAt` | `eventId` |
| `participation.api.ParticipanteAprovado` | SPEC-013 §7.5, T14; exemplo `AuditEntry` da T05 | `participation.approved` / `participation` | `approvedBy` | `approvedAt` | `eventId` |
| `participation.api.ParticipanteRecusado` | SPEC-013 §7.5, PT-PD-09 | `participation.rejected` / `participation` | `rejectedBy` | `rejectedAt` | `eventId` |
| `participation.api.ParticipanteSaiu` | SPEC-013 §7.6, PT-PD-05 | `participation.left` / `participation` | `participantId` | `leftAt` | `eventId` |
| `sessions.api.SessaoEncerrada` | SPEC-011 §7.5, 011-Q-07 | `session.ended` / `session` | `endedBy`, nulo no automático | `endedAt` | `eventId` |
| `reports.api.RelatorioSolicitado` | [Issue #22 (T27)](https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/22), [api.relatorios.gerar](messaging.md#apirelatoriosgerar) | `report.requested` / `report` | `requestedBy` | `requestedAt` | `reportId` |

A T52 consolida este catálogo de `action` (a coluna é VARCHAR, não enum). Não trata
`UsuarioWindowsDivergente` como ação institucional: esse evento já alimenta o histórico
de monitoramento em `events`. B3/B9 foram conferidas no planejamento do backend de
01/12/2026 (PDF disponibilizado em 05/12, páginas 6–8): B9 determina auditoria por ouvintes,
sem estabelecer um catálogo adicional de ações. Os eventos `SessaoIniciada`,
`ParticipanteDesconectado`, `AlertaGerado` e `PrintRegistrado`, listados no desenho geral de
B3, ainda não existem neste checkout e não são declarados por B9 como ações adicionais
obrigatórias da T52. Nenhum listener sem contrato implementado foi inventado.

## Autoria e transação

Todos os autores são `Usuarios.id`, nunca `identity_subject`, matrícula ou id enviado
livremente pelo cliente. Os produtores de participação já resolvem o usuário no contexto
autenticado. `EndSessionUseCase` agora usa `UserDirectory.registerCurrentUser()` antes
de publicar `endedBy`. A tarefa automática publica autor nulo e o horário-limite original.
`auditoria.usuario_id` é anulável desde a V2; não se cria usuário de sistema.

Cada evento é publicado na transação produtora. Os consumidores
`audit.listeners.AuditListeners.on(...)` usam `@ApplicationModuleListener`:
AFTER_COMMIT, assíncrono e REQUIRES_NEW. O registry JPA existente persiste a entrega na
transação de origem. Rollback elimina a publicação e impede a auditoria de ação concluída.
Falhas de gravação propagam; o registry mantém a publicação falha para recuperação.

## Identidade e compatibilidade

Os quatro eventos de participação e `SessaoEncerrada` passam a transportar `UUID eventId`
criado na origem. Os construtores públicos anteriores continuam disponíveis e geram esse
id uma única vez. O registry serializa o id com o evento; reprocessar significa usar o
mesmo payload e o mesmo id, não criar um novo evento pelo construtor de origem.
Duas ações distintas recebem ids distintos, inclusive com autor, entidade e horário iguais.

`auditoria.id` recebe `eventId` ou, para pedido de relatório, o `reportId` já previsto como
identidade do pedido. `INSERT ... ON CONFLICT (id) DO NOTHING` usa a PK da V2 para uma
inserção atômica inclusive concorrente, sem atualizar o original. Nenhuma outra violação
(FK, NOT NULL etc.) é suprimida. O teste de recuperação desserializa a publicação realmente
persistida e confirma id, autor e horário depois da nova tentativa.

Publicações legadas sem `eventId` permanecem desserializáveis, mas recebem um UUID novo
no consumo: não existe identidade confiável para deduplicá-las. Não se usa hash de
(autor, ação, entidade, horário), que poderia eliminar ações legítimas. Em sessão legada
sem `endedBy`, a autoria permanece desconhecida/nula; não se atribui o professor por suposição.
Não se promete processamento exatamente uma vez do registry. A publicação concorrente do
mesmo objeto duas vezes cria duas publicações e, no Modulith 2.1.2 observado, pode deixar
uma pendente, embora a auditoria fique única. Produtores publicam uma vez; a recuperação
usa o registry. A concorrência da PK é testada separadamente com transações reais.

## Pedido e estado do relatório

O módulo `reports` publica, em `reports :: api`:

```java
RelatorioSolicitado(UUID reportId, UUID sessionId, UUID participationId,
    Type type, UUID requestedBy, Instant requestedAt)
// Type.general ou Type.individual; participationId obrigatório no individual.

RelatorioAtualizado(UUID reportId, UUID sessionId, UUID participationId,
    RelatorioSolicitado.Type type, Status status, Instant occurredAt)
// Status.processing, Status.ready ou Status.failed.
```

`RelatorioSolicitado` é publicado por `POST /api/v1/sessions/{id}/reports` na mesma
transação que grava `Relatorios`, com `requestedBy` igual ao `Usuarios.id` de quem pediu e
um `reportId` novo por pedido ([SPEC-022](../specs/022-relatorios-na-api.md), seção 7.2).
Ouvintes: a auditoria (T52), a externalização em
[`api.relatorios.gerar`](messaging.md#apirelatoriosgerar) (`reports.request-publisher`, pelo
registro de publicações) e o stream SSE (`realtime`, mensagem `relatorio` com `pending`).

`RelatorioAtualizado` é publicado na transação que aplica uma mensagem de
[`api.relatorios.concluidos`](messaging.md#apirelatoriosconcluidos) e só quando o estado muda
(Q-10). Seu único ouvinte é o `realtime`, que envia a mensagem `relatorio` depois do commit.
A auditoria não o registra.

Os testes `reportListenerUsesTheOfficialContractAndDeduplicatesByReportId` da T52 cobrem o
ouvinte da auditoria. O fluxo ponta a ponta do pedido, da fila e do stream está em
`ReportsApiIntegrationTest` (SPEC-022).

## Dados persistidos

`id`, `usuario_id`, `sessao_id`, `acao`, `entidade`, `entidade_id`, `detalhes` e `ocorrido_em`
na tabela `auditoria` da T06. Relações entre módulos são UUIDs. Colunas, JSON, TIMESTAMPTZ,
FKs e PK da V2 permanecem intactos. A entidade `Auditoria` é imutável no Hibernate, sem
setters. A própria entidade é o modelo usado pelos ouvintes, consulta e persistência, como
pede B3. `AuditRepository` expõe somente `append` e `find`, sem porta de banco interno nem
modelo `AuditRecord` paralelo. DTOs de resposta permanecem exclusivamente na borda HTTP;
a paginação interna usa `Page<Auditoria>` e é convertida para o envelope HTTP vigente.

Detalhes permitidos: `connection_id`, `late_entry`, `reopened` para ingresso;
`connection_id`, `late_entry` para aprovação; `connection_id` para recusa/saída;
`closure` (`teacher`/`deadline`) para encerramento; `type` e `participation_id` opcional
para relatório. Não se copiam entidades, tokens, códigos de ingresso, situação inicial,
usuário do Windows, senhas, secrets nem requisições completas.
