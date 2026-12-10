# Contrato das filas do ARGOS

- **Origem:** [SPEC-006](../specs/006-contrato-da-api-no-swagger.md), issue #6 (T05).
- **Situação:** contrato v1 aprovado pelo responsável em 01/12/2026. A revisão do Ayrton
  (Serviço de Relatórios) e a do responsável pelo Serviço de Evidências continuam
  pendentes. Itens marcados como **Proposta** podem mudar nessa revisão.
- **Regras de operação:** Plano de Testes v5.6, seção 8. As filas são duráveis, com
  confirmação de publicação, ack manual depois da persistência, até três tentativas e DLQ.

Os clientes Windows e a dashboard nunca acessam o RabbitMQ diretamente. As mensagens
usam JSON em snake_case, ids UUID e datas ISO-8601 em UTC, como a API HTTP.

## Visão geral

| Fila | Publica | Consome | Chave de idempotência | Tarefas |
| --- | --- | --- | --- | --- |
| `api.eventos.processar` | API, depois de aceitar o lote do cliente | API | `id` de cada evento e o par (`connection_id`, `sequence`) | T20 |
| `api.evidencias.recebidas` | Serviço de Evidências, depois de gravar no MinIO | API | `evidence_id` | T22, T23 |
| `api.relatorios.gerar` | API, por externalização de evento do Modulith | Serviço de Relatórios | `report_id` | T27, T48 |
| `api.relatorios.concluidos` | Serviço de Relatórios | API | `report_id` mais `status` | T27, T48 |

## Regras de operação

- Filas duráveis e mensagens persistentes.
- O publicador usa confirmação de publicação (publisher confirms). Em
  `api.eventos.processar`, a API só responde `202` ao cliente depois da confirmação do
  broker. Sem confirmação, responde `503` com `Retry-After`, e o cliente mantém os eventos
  na fila local (MQ-001, MQ-007, MQ-010).
- O consumidor faz ack manual, só depois de persistir o resultado.
- Cada mensagem tem até três tentativas. Na terceira falha, vai para a DLQ sem bloquear a
  fila principal (MQ-009, RPT-008). As quatro filas principais são quorum, com
  `x-delivery-limit: 2`; as DLQs são classic (`MQ-RT-17`).
- O consumo é idempotente pela chave da tabela acima. Uma reentrega não gera registro
  duplicado (MQ-004, MQ-013).
- **Proposta:** a DLQ de cada fila se chama `<fila>.dlq`. As propriedades AMQP são
  `content_type = application/json`, `delivery_mode = 2` (persistente) e
  `message_id` igual à chave natural: `evidence_id`, `report_id` ou, no lote de eventos,
  o `id` do primeiro evento.
- A topologia (exchanges, filas e bindings) é carregada pelo `rabbitmq/definitions.json` do
  argos-infra (T08, `INF-I5`); os serviços não declaram filas, só conferem que existem.
- A contagem das tentativas é do broker: o consumidor lê o header `x-delivery-count` da
  mensagem (ausente vale 0) e sabe que está na última tentativa quando o valor é 2
  (`MQ-RT-18`).
- Antes do `nack`, o consumidor espera 5 s na primeira falha e 15 s na segunda
  (`0412-espera`). Na terceira falha o broker manda a mensagem para `<fila>.dlq`. A mensagem
  nunca é republicada na fila de origem para atrasar a tentativa: quem espera é o consumidor,
  antes de devolver a mensagem.
- Na última tentativa, o Serviço de Relatórios publica `failed` em
  `api.relatorios.concluidos` antes de a mensagem ir para a DLQ (`MQ-RT-18`).

## `api.eventos.processar`

É o lote aceito em `POST /api/v1/connections/{id}/events`. Os campos do evento são os mesmos
da API HTTP (schema `ClientEvent`). A forma canônica do HMAC encadeado é da T16.

| Campo | Tipo | Observação |
| --- | --- | --- |
| `connection_id` | UUID | Conexão da rota. |
| `received_at` | data-hora | Horário de recebimento na API. A ordem usa a sequência e esse horário (RNF-08). |
| `events` | array | Eventos do lote, como o cliente enviou. |

```json
{
  "connection_id": "7b1d3c5e-2f4a-4b6c-9d8e-0a1b2c3d4e5f",
  "received_at": "2026-12-03T13:05:04Z",
  "events": [
    {
      "id": "1a2b3c4d-5e6f-4a7b-8c9d-0e1f2a3b4c5d",
      "connection_id": "7b1d3c5e-2f4a-4b6c-9d8e-0a1b2c3d4e5f",
      "sequence": 42,
      "occurred_at": "2026-12-03T13:05:03Z",
      "type": "process_started",
      "classification": "alert",
      "blacklist_item": "Programa de IA Exemplo",
      "blacklist_version": 2,
      "data": { "name": "iaexemplo.exe" },
      "hmac": "9b8a7f6e5d4c3b2a19087f6e5d4c3b2a19087f6e5d4c3b2a19087f6e5d4c3b2a",
      "evidence_id": "6c5b4a39-2817-4f06-9e5d-4c3b2a190807",
      "evidence_sha256": "a3f1c9e7b5d3f1a9c7e5b3d1f9a7c5e3b1d9f7a5c3e1b9d7f5a3c1e9b7d5f3a1"
    }
  ]
}
```

Implementação na T20 ([SPEC-015](../specs/015-eventos-recepcao-fila-e-alertas.md)):

- O `hmac` pode faltar só nos eventos gerados sem a chave depois de reinício sem rede
  (`PT-PD-06`); a mensagem leva os eventos como o cliente enviou, sem o campo.
- A API publica com `mandatory` e confirmação correlacionada; mensagem sem rota volta e conta
  como falha (`503`). A conexão usa o usuário da API do `provision.sh`, sem `configure`.
- O consumo é uma transação por mensagem, com trava por conexão
  (`pg_advisory_xact_lock`) e ack depois do commit. A mensagem ilegível (JSON inválido ou sem
  campo obrigatório) não tem como dar certo e vai direto para a DLQ, com `nack` sem `requeue`.
- Os horários de espera e os limites ficam em `argos.monitoring.*` (`application.yml`).

## `api.evidencias.recebidas`

O Serviço de Evidências publica esta mensagem depois de gravar o JPEG no MinIO. A chave
é `sessoes/{session_id}/{participation_id}/{evidence_id}.jpg`: `session_id` e
`participation_id` vêm das claims do token da prova (schema `ProofTokenClaims` no Swagger),
e `evidence_id` é o do evento de print.
A API compara o `sha256` com o informado no evento: se for igual, a evidência fica
`received` (ou `received_late`); se for diferente, fica `inconsistent` e gera alerta. A
divisão dessa verificação foi aprovada em `PT-PD-04` / `0312-Q7`. Um aviso que chega antes
do evento é guardado e completado depois (EVD-014).

| Campo | Tipo | Observação |
| --- | --- | --- |
| `evidence_id` | UUID | Igual ao `evidence_id` do evento de print. |
| `storage_key` | texto | Chave do objeto no MinIO. |
| `sha256` | hex de 64 caracteres | Resumo do arquivo gravado. |
| `size_bytes` | inteiro | Tamanho do arquivo (até 2 MB, RNF-28). |
| `received_at` | data-hora | Horário de recebimento no Serviço de Evidências. |
| `connection_id` | UUID | Obrigatório nos avisos publicados pela nova T22. Origem autenticada da claim do token da prova, recuperada do journal SQLite. Avisos legados podem omitir o campo. |

```json
{
  "evidence_id": "6c5b4a39-2817-4f06-9e5d-4c3b2a190807",
  "storage_key": "sessoes/9d8c7b6a-5f4e-4d3c-8b2a-1f0e9d8c7b6a/5a8f0c2e-1b3d-4e5f-8a9b-0c1d2e3f4a5b/6c5b4a39-2817-4f06-9e5d-4c3b2a190807.jpg",
  "sha256": "a3f1c9e7b5d3f1a9c7e5b3d1f9a7c5e3b1d9f7a5c3e1b9d7f5a3c1e9b7d5f3a1",
  "size_bytes": 482133,
  "received_at": "2026-12-03T13:05:09Z",
  "connection_id": "7b1989f1-af68-4198-a275-7949a664b3a3"
}
```

A T22 publica mensagem persistente com `content_type=application/json`,
`message_id=evidence_id`, `mandatory` e confirmação do broker. O exchange direto é
`argos.evidencias` e a routing key é `api.evidencias.recebidas`. A API confirma o consumo
só depois do commit, inclusive quando o aviso precisa aguardar o evento. Mensagem inválida
vai à DLQ diretamente. Falhas recuperáveis seguem `0412-espera`: 5 s e 15 s antes dos
dois primeiros nacks e DLQ na terceira entrega. Hash divergente é resultado persistido.

A P-02 da T23 (`0812-T23-P02`) aprova `connection_id`. A API confere
a conexão contra a sessão e a participação da chave e contra o evento, caso
ele exista. Avisos legados podem reconciliar um evento inequívoco com os cinco
campos originais. Se um aviso idêntico chegar enriquecido, a API registra a
origem comprovada sem reiniciar o prazo nem substituir conexão já validada.
O alerta `evidence_event_missing` depende de origem comprovada e ausência de
evento após 10 min da primeira persistência na API.

## `api.relatorios.gerar`

O pedido nasce do evento interno `RelatorioSolicitado` de `reports :: api` (issue #22,
[eventos de aplicação](application-events.md)), publicado na mesma transação que grava
`Relatorios`.

A API publica esta mensagem quando registra o pedido de `POST /api/v1/sessions/{id}/reports`
([SPEC-022](../specs/022-relatorios-na-api.md), seção 7.6, P-03):

- Depois do commit, fora da requisição, por um `@ApplicationModuleListener` com id
  `reports.request-publisher` no registro de publicações do Spring Modulith. A resposta `202`
  não espera o broker (RNF-16).
- Exchange `argos.api`, chave `api.relatorios.gerar`, `mandatory`, persistente,
  `content_type = application/json` e `message_id` igual ao `report_id`.
- O listener espera a confirmação do broker por até 5 s. Sem confirmação, com a mensagem
  devolvida ou com o broker fora, a publicação fica incompleta no registro e é reenviada a cada
  30 s, quando tem mais de 30 s (Q-13). Um reenvio depois de uma confirmação perdida pode
  duplicar a mensagem; o Serviço de Relatórios é idempotente por `report_id`.

O Serviço de Relatórios busca os dados nas rotas internas da API com a API key (T51) e lê
os prints no MinIO pela `storage_key` que essas rotas devolvem.

| Campo | Tipo | Observação |
| --- | --- | --- |
| `report_id` | UUID | Id do relatório. |
| `session_id` | UUID | Sessão. Usar em `GET /api/v1/internal/sessions/{id}/report-data`. |
| `participation_id` | UUID | Só no relatório individual. Usar em `GET /api/v1/internal/sessions/{id}/participations/{participationId}/report-data`. |
| `type` | `general` ou `individual` | Tipo do relatório. |
| `requested_by` | UUID | Usuário que pediu. |
| `requested_at` | data-hora | Horário do pedido. |

```json
{
  "report_id": "4e3d2c1b-0a99-4887-b766-554433221100",
  "session_id": "9d8c7b6a-5f4e-4d3c-8b2a-1f0e9d8c7b6a",
  "participation_id": "5a8f0c2e-1b3d-4e5f-8a9b-0c1d2e3f4a5b",
  "type": "individual",
  "requested_by": "3c2b1a09-8f7e-4d6c-9b5a-493827160504",
  "requested_at": "2026-12-03T15:10:00Z"
}
```

## `api.relatorios.concluidos`

O Serviço de Relatórios informa o andamento do relatório. O `processing` foi incluído na
revisão de 01/12/2026 (Q-03), porque CT-065 e RPT-005 exigem esse estado.

| `status` | Quando | Campos adicionais |
| --- | --- | --- |
| `processing` | Ao começar a gerar. | — |
| `ready` | PDF gravado em `relatorios/{sessao}/{relatorio}.pdf`, a chave exigida pela reserva de geração (`0612-reservas`). | `storage_key`, `sha256`, `pages` |
| `failed` | Na última das três tentativas, antes de a mensagem ir para a DLQ. | `error` |

A API atualiza o relatório e avisa a dashboard pela mensagem SSE `relatorio` (MQ-012).

**Recibo da reserva** ([SPEC-022](../specs/022-relatorios-na-api.md), seção 7.7, P-02): o
`ready` e o `failed` autorizados pela reserva de geração (`0612-reservas`) trazem o recibo da
conclusão no header AMQP `receipt` (UUID). A API confere o recibo com
`reservas_geracao_relatorio` antes de aplicar a mensagem:

- `ready` exige o recibo de uma conclusão `ready` e `storage_key`, `sha256` e `pages` iguais
  aos da finalização registrada.
- `failed` com recibo exige o de uma conclusão `failed`.
- `failed` sem recibo só vale enquanto a reserva não começou a finalizar nem concluiu (por
  exemplo, a mensagem recusada pelo Serviço de Relatórios antes de reservar).
- `processing` não tem recibo.

**Consumo pela API** (Q-08, Q-09): dois consumidores, `prefetch` 1, ack manual depois do
commit e o relatório travado (`FOR UPDATE`) durante a transação. `processing` grava
`processamento_iniciado_em`; `ready` grava `gerado_em`, `storage_key`, `sha256` e `paginas`;
`failed` grava `mensagem_erro` (até 500 caracteres; sem `error`, "Não foi possível gerar o
relatório."). Campos desconhecidos são ignorados. Mensagem ilegível, de relatório
inexistente, com `storage_key` diferente da esperada ou com recibo que não confere vai direto
para `api.relatorios.concluidos.dlq` (`nack` sem `requeue`). Falha transitória espera 5 s e
15 s antes do `nack` com `requeue`.

**O status só anda para frente** (revisão de 02/12/2026): `pending` → `processing` →
`ready` ou `failed`. Uma mensagem que levaria o relatório para trás é ignorada e confirmada
(ack), sem erro. Exemplo: o `processing` falha no consumo e volta para a fila, o `ready` é
processado e depois o `processing` é reentregue; sem a regra, a dashboard mostraria
“gerando” para sempre. A chave de idempotência é `report_id` mais `status`: só com o
`report_id`, o `ready` seria descartado como repetição do `processing`.

```json
{
  "report_id": "4e3d2c1b-0a99-4887-b766-554433221100",
  "status": "processing"
}
```

```json
{
  "report_id": "4e3d2c1b-0a99-4887-b766-554433221100",
  "status": "ready",
  "storage_key": "relatorios/9d8c7b6a-5f4e-4d3c-8b2a-1f0e9d8c7b6a/4e3d2c1b-0a99-4887-b766-554433221100.pdf",
  "sha256": "b4e2d0f8a6c4e2b0d8f6a4c2e0b8d6f4a2c0e8b6d4f2a0c8e6b4d2f0a8c6e4b2",
  "pages": 7
}
```

```json
{
  "report_id": "4e3d2c1b-0a99-4887-b766-554433221100",
  "status": "failed",
  "error": "Modelo do relatório inválido."
}
```
