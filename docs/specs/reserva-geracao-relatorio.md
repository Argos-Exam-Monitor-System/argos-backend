# Reserva e finalização de geração por `report_id`

O núcleo transacional desta especificação foi autorizado para implementação.
A etapa HTTP interna também foi autorizada. A T27 continua dona do estado
público do pedido e do consumo da conclusão.
A T51 mantém seu cronograma.

## Regras transacionais

- O PostgreSQL serializa as operações pelo bloqueio da linha em `relatorios`.
  O relógio é lido com `clock_timestamp()` depois do bloqueio. A reserva é
  válida enquanto o horário do banco for anterior à expiração. Aquisição
  repetida pela tentativa vigente devolve a mesma concessão sem renovar.
- Após expirar ou ser liberada, a reserva pode ser assumida com novo token e
  versão crescente. Qualquer finalização iniciada permanece disponível para
  a nova titular.
- A titular registra o identificador da finalização, a referência versionada
  ao PDF temporário e os metadados esperados antes do PUT definitivo.
  A referência e os metadados ficam imutáveis para aquele pedido.
- A conclusão `ready` exige que a titular atual apresente a versão do objeto
  definitivo e os metadados que correspondem à finalização. A verificação
  do objeto e dos bytes cabe ao Report durante a integração com o MinIO.
- A conclusão `failed` exige uma falha de geração na última entrega e
  ausência de finalização iniciada. Iniciar a finalização e autorizar
  `failed` são decisões mutuamente exclusivas sob o mesmo bloqueio.
- Uma autorização idêntica pode recuperar o recibo original com a concessão
  que o emitiu, inclusive após expirar. Outra concessão não pode autorizar
  um novo resultado. Uma aquisição após a conclusão devolve o resultado
  autorizado para reconciliação.

## Integração pendente

O Report deve recuperar os mesmos bytes pela referência versionada e usar
criação condicional para o PUT definitivo. A T27 deve validar o recibo e o
conteúdo antes de aplicar a conclusão. A configuração do MinIO, a publicação
RabbitMQ e o teste CA-03 completo são etapas de integração.
A recuperação automática de notificações `ready` e `failed` após esgotar
as entregas segue como decisão separada.

## Contrato HTTP para o Report

Base `/api/v1/internal/reports/{report_id}/generation-reservation`.
O Report envia `X-API-Key` em todas as chamadas, com o segredo injetado no
backend por `ARGOS_REPORT_RESERVATION_API_KEY` e distribuído externamente ao
Report. Use HTTPS na comunicação entre serviços. A chave autentica somente
as combinações de método e caminho da tabela. As rotas de dados da T51
continuam respondendo `403`, inclusive com essa chave. As rotas públicas
protegidas continuam exigindo Bearer JWT. O header `Authorization` é ignorado
nas rotas da reserva. O contrato entre serviços é documentado aqui e fica
fora do Swagger da API pública.

| Método e sufixo | Entrada JSON | Resposta de sucesso |
| --- | --- | --- |
| `POST /acquire` | `attempt_id` UUID, gerado por tentativa e reaproveitado se a resposta se perder | `200` com `state: granted`, `lease` e eventual `finalization`, ou `state: concluded` com `completion` |
| `POST /renew` | `token` e `version` | `200` com a concessão renovada |
| `POST /release` | `token` e `version` | `204`, sem corpo |
| `GET /finalization` | Sem corpo | `200` com `state: not_started`, `finalizing` ou `concluded`, e `finalization` e `completion` quando existentes |
| `POST /finalization` | `lease` com token e versão, `temporary_key`, `temporary_version` e `pdf` | `200` com a finalização registrada |
| `POST /ready` | `lease`, `finalization_id`, `definitive_version` e `pdf` | `200` com a conclusão autorizada e o recibo |
| `POST /failed` | `lease`, `delivery_count` (zero para a primeira entrega) e `error` | `200` com a conclusão autorizada e o recibo |

O servidor define concessões de 60 segundos. A expiração é ISO-8601 em UTC.
O Report deve renovar antes do prazo e retomar pela aquisição em caso de
perda. A consulta de finalização é somente leitura e aceita a chave de
serviço. Para continuar uma finalização pendente, adquira uma concessão
antes de produzir efeitos. Use `Content-Type: application/json` nos POSTs.
Campos ausentes são omitidos nas respostas.

| Retorno | Ação do Report |
| --- | --- |
| `409 reservation_occupied` | Aguardar pelo menos o intervalo em `Retry-After` (segundos) e tentar adquirir novamente sem contabilizar falha de geração. O problema inclui `expires_at`. |
| `409 reservation_lost` | Interromper os efeitos dependentes da concessão e adquirir novamente. Um PUT já em trânsito segue a regra de retomada da finalização. |
| `200 state: concluded` | Recuperar o resultado e recibo já autorizados. Para `ready`, usar o PDF existente e o mesmo recibo no fluxo de reentrega, sem gerar de novo. |
| `409 finalization_started` | `failed` foi rejeitado porque existe finalização registrada. Consultar e retomar a finalização. |
| `409 state_conflict`, `report_ineligible` ou `not_last_delivery` | A operação conflita com o estado persistido ou com as condições para autorizar `failed`. Consultar o estado se necessário. |
| `404 unknown_report` ou `400` | Pedido inexistente ou entrada inválida, respectivamente. |
| `401` | Chave ausente ou inválida. Resposta com `WWW-Authenticate: ApiKey`. |
| `503` | O segredo está ausente ou em branco no backend. As rotas da reserva permanecem fechadas até configurar o segredo. |

### Exemplos de requests e responses

Nos exemplos, `BASE` é o caminho acima com o UUID do relatório. Substitua
os campos entre `< >` pelos valores em memória e envie
`X-API-Key: <segredo-externo>`. `<pdf>` e `<lease>` representam os objetos
JSON mostrados abaixo.

```http
POST BASE/acquire
{"attempt_id":"<uuid-da-tentativa>"}

200 OK
{"state":"granted","lease":{"token":"<token-da-concessao>","version":1,"expires_at":"2026-12-05T17:01:00Z"}}

409 Conflict
Retry-After: 1
{"type":"urn:argos:problem:conflict","status":409,"code":"reservation_occupied","expires_at":"2026-12-05T17:01:00Z"}
```

```http
POST BASE/renew
{"token":"<token-da-concessao>","version":1}

200 OK
{"token":"<token-da-concessao>","version":1,"expires_at":"2026-12-05T17:01:30Z"}

POST BASE/release
{"token":"<token-da-concessao>","version":1}

204 No Content
```

O objeto `pdf` tem `storage_key` igual a
`relatorios/<session_id>/<report_id>.pdf`, `sha256` em 64 caracteres
hexadecimais minúsculos, `size` em bytes e `pages`. Use em `lease` apenas
`token` e `version`, como no corpo de `/renew`.

```json
{
  "storage_key": "relatorios/10000000-0000-4000-8000-000000000001/20000000-0000-4000-8000-000000000002.pdf",
  "sha256": "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
  "size": 4096,
  "pages": 2
}
```

```http
POST BASE/finalization
{"lease":<lease>,"temporary_key":"tmp/exemplo.pdf","temporary_version":"staged-v1","pdf":<pdf>}

200 OK
{"finalization_id":"<uuid-da-finalizacao>","temporary_key":"tmp/exemplo.pdf","temporary_version":"staged-v1","pdf":<pdf>}

GET BASE/finalization

200 OK
{"state":"finalizing","finalization":{"finalization_id":"<uuid-da-finalizacao>","temporary_key":"tmp/exemplo.pdf","temporary_version":"staged-v1","pdf":<pdf>}}
```

```http
POST BASE/ready
{"lease":<lease>,"finalization_id":"<uuid-da-finalizacao>","definitive_version":"stored-v1","pdf":<pdf>}

200 OK
{"receipt":"<recibo>","status":"ready","finalization_id":"<uuid-da-finalizacao>","definitive_version":"stored-v1","pdf":<pdf>}

409 Conflict
{"type":"urn:argos:problem:conflict","status":409,"code":"reservation_lost"}

POST BASE/failed
{"lease":<lease>,"delivery_count":2,"error":"Modelo inválido."}

200 OK
{"receipt":"<recibo>","status":"failed","error":"Modelo inválido."}
```

Repetir a autorização com o mesmo conteúdo e a concessão que originou o
recibo devolve o mesmo resultado. Após uma autorização de `failed`, por
exemplo, uma nova aquisição recebe

```json
{
  "state": "concluded",
  "completion": {"receipt": "<recibo>", "status": "failed", "error": "Modelo inválido."}
}
```

## Registro de implementação e validação

- Migration Flyway V4 e adaptador JDBC no pacote de persistência de relatórios
  da aplicação.
- Testes PostgreSQL de aquisição concorrente, relógio após bloqueio,
  retomada, substituição de titular, imutabilidade e disputa com `failed`.
- `./mvnw.cmd -B -ntp -pl application spotless:apply` saiu com código
  `0` e formatou os dois arquivos Java novos.
- `./mvnw.cmd -B -ntp clean verify` saiu com código `0` em 3 min 34 s.
  Foram 764 testes, sem falhas, erros ou ignorados. O PostgreSQL 16.6 via
  Testcontainers executou os 8 testes dedicados à reserva, os 8 do conjunto
  de migrations e os 13 de restrições relacionais.
- Evidências em `application/target/surefire-reports` e
  `target/reserva-verify.log`.

### Etapa HTTP

- `./mvnw.cmd -B -ntp -pl application spotless:apply` saiu com código `0`.
- A primeira execução de `./mvnw.cmd -B -ntp clean verify` saiu com código
  `1`. Os seis testes novos passaram. Três asserções existentes ainda
  esperavam o número anterior de cadeias e corpos validados e a ausência
  de controllers reais no pacote de contratos. As verificações foram
  atualizadas para incluir a cadeia, os corpos e o controller da reserva.
- A execução final de `./mvnw.cmd -B -ntp clean verify` saiu com código `0`
  em 3 min 28 s. Foram 770 testes, sem falhas, erros ou ignorados.
- Cinco testes HTTP usaram PostgreSQL 16.6 em Testcontainers para verificar
  escopo da chave, disputa entre duas conexões, retomada, rejeição do token
  antigo, reuso dos recibos de `ready` e `failed`, e validação de entradas.
  Um teste HTTP adicional confirmou o `503` com segredo não configurado.
- Evidências em `application/target/surefire-reports` e
  `target/report-reservation-http-final.log`.
