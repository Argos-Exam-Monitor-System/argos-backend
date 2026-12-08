# T23 no Insomnia

Use contas fictícias do `argos-dev` e o JPEG sintético do repositório T22. O
upload é JPEG binário. Converta um PNG sintético para JPEG antes de usá-lo.

## Serviços no ambiente habitual

Na raiz do workspace, execute em terminais separados. O Compose usa o projeto,
a rede e o `.env` habituais.

```sh
cd argos-infra
docker compose -f compose.yaml -f compose.override.yaml --env-file .env up -d --build
docker compose ps -a
```

PostgreSQL em 5432, RabbitMQ em 5672 e console em 15672, MinIO em 9000 e console
em 9001, Keycloak em 8081. Os dois jobs de provisionamento devem sair com código 0.

No terminal do backend, a partir da raiz do workspace, use a branch
`feature/modulo-evidence`:

```bash
cd argos-backend
set -a
source ../argos-infra/.env
set +a
export DB_HOST=127.0.0.1 DB_PORT="$POSTGRES_PORT" DB_NAME="$POSTGRES_DB"
export DB_USERNAME="$POSTGRES_USER" DB_PASSWORD="$POSTGRES_PASSWORD"
export RABBITMQ_HOST=127.0.0.1
export KEYCLOAK_ISSUER_URI=http://localhost:8081/realms/argos-dev
export MINIO_ENDPOINT=http://127.0.0.1:9000
if [[ -z ${ARGOS_HMAC_SECRET:-} ]]; then
  export ARGOS_HMAC_SECRET="$(openssl rand -base64 48)"
fi
./mvnw -DskipTests package
java -jar application/target/application-0.0.1-SNAPSHOT.jar --spring.profiles.active=local
```

O `.env` deve fornecer as credenciais RabbitMQ da API, as credenciais MinIO
`MINIO_API_ACCESS_KEY` e `MINIO_API_SECRET_KEY` e `MINIO_EVIDENCE_BUCKET`.
Reinicie a API no mesmo terminal para manter a chave HMAC usada na assinatura
do lote. Preserve a chave de assinatura local, se configurada. Com assinatura
efêmera, emita um novo token da prova antes dos próximos uploads.
Confirme `GET http://127.0.0.1:8080/actuator/health` com `200`.

Para o serviço real, use a branch `feature/connection-id-evidence-receipt` do
`argos-evidence`, a partir da raiz do workspace, com Rust/Cargo disponível:

```bash
cd argos-evidence
set -a
source ../argos-infra/.env
set +a
export ARGOS_EVIDENCE_LISTEN=127.0.0.1:8082
export ARGOS_EVIDENCE_JWKS_URL=http://127.0.0.1:8080/.well-known/jwks.json
export ARGOS_EVIDENCE_STATE_DIR="$HOME/.local/state/argos-evidence"
export MINIO_ENDPOINT=http://127.0.0.1:9000 MINIO_BUCKET="$MINIO_EVIDENCE_BUCKET"
export MINIO_ACCESS_KEY="$MINIO_EVIDENCIAS_ACCESS_KEY" MINIO_SECRET_KEY="$MINIO_EVIDENCIAS_SECRET_KEY"
export RABBITMQ_HOST=127.0.0.1
export RABBITMQ_USER="$RABBITMQ_EVIDENCIAS_USER" RABBITMQ_PASSWORD="$RABBITMQ_EVIDENCIAS_PASSWORD"
install -d -m 700 "$ARGOS_EVIDENCE_STATE_DIR"
cargo run --locked -p argos-evidence
```

Se usar o Dockerfile existente da T22 em Linux, execute a mesma configuração
acima até `install -d`, e use estes comandos no lugar de `cargo run`. O processo
usa as portas do host, o Compose habitual e o mesmo diretório do journal.

```bash
docker build --network host --tag argos-evidence:t23-p02 .
docker run --rm --network host --user "$(id -u):$(id -g)" \
  --mount "type=bind,src=$ARGOS_EVIDENCE_STATE_DIR,dst=/var/lib/argos-evidence" \
  -e ARGOS_EVIDENCE_STATE_DIR=/var/lib/argos-evidence \
  -e ARGOS_EVIDENCE_LISTEN -e ARGOS_EVIDENCE_JWKS_URL \
  -e MINIO_ENDPOINT -e MINIO_BUCKET -e MINIO_ACCESS_KEY -e MINIO_SECRET_KEY \
  -e RABBITMQ_HOST -e RABBITMQ_PORT -e RABBITMQ_USER -e RABBITMQ_PASSWORD \
  "${ARGOS_T23_EVIDENCE_IMAGE:-argos-evidence:t23-p02}"
```

Confirme `GET http://127.0.0.1:8082/health` com `200`. Guarde o journal no
mesmo diretório durante todo o ensaio. Em outro terminal na raiz do workspace:

```sh
cd argos-dashboard
npm ci
VITE_DATA_SOURCE=api VITE_KEYCLOAK_URL=http://localhost:8081 \
  VITE_KEYCLOAK_REALM=argos-dev VITE_KEYCLOAK_CLIENT_ID=argos-dashboard \
  VITE_API_BASE_URL=http://127.0.0.1:8080 npm run dev
```

Abra `http://localhost:5173/login`.

## OAuth 2 no Insomnia

Configure OAuth 2.0 Authorization Code, PKCE S256, client público e scope
`openid`, com autorização em
`http://localhost:8081/realms/argos-dev/protocol/openid-connect/auth` e token
em `http://localhost:8081/realms/argos-dev/protocol/openid-connect/token`.
Ajuste cookies/local de login conforme o [roteiro OAuth da T35](020-insomnia.md).

| Identidade fictícia | Client ID | URL de redirecionamento |
| --- | --- | --- |
| `professor-a`, dono | `argos-dashboard` | `http://localhost:5173/sessoes` |
| `professor-b`, outra sessão | `argos-dashboard` | `http://localhost:5173/sessoes` |
| `coordenador` | `argos-dashboard` | `http://localhost:5173/sessoes` |
| `participante-1` | `argos-client` | `http://127.0.0.1/` |

Use a senha fictícia já configurada no realm local. Use tokens separados para
os quatro perfis e coloque o access token institucional em `Authorization:
Bearer` nas rotas da API. Apague os tokens ou chaves da coleção antes de
exportá-la. A T22 recebe somente o `proof_token` retornado pelo heartbeat.

## Sessão e credenciais da prova

Em todas as requisições com JSON, envie `Content-Type: application/json`. Para
`deadline`, use a saída de `date -u -d '+2 hours' +%Y-%m-%dT%H:%M:%SZ`. Para
`notice_accepted_at`, use `date -u +%Y-%m-%dT%H:%M:%SZ`. Use uma matrícula do
participante fictício registrada no token (claim `matricula`) em `windows_user`.
Gere um `computer_id_hash` sintético com `openssl rand -hex 32`.

1. Dono. **GET** `http://127.0.0.1:8080/api/v1/presets`. Espere `200` e use
   o `id` de um preset disponível como `preset_id`.
2. Dono. **POST** `http://127.0.0.1:8080/api/v1/sessions`, corpo abaixo.
   Espere `201` e anote `id` como `session_id` e `code` como código de ingresso.

   ```json
   {
     "title": "Ensaio T23 - JPEG sintético",
     "class_group": "T23-TESTE",
     "deadline": "{{ _.deadline }}",
     "preset_id": "{{ _.preset_id }}"
   }
   ```

3. Participante. **POST** `http://127.0.0.1:8080/api/v1/enrollments`. Espere
   `201` e anote `participation_id` e `connection_id`.

   ```json
   {
     "code": "{{ _.session_code }}",
     "notice_accepted_at": "{{ _.notice_accepted_at }}",
     "computer_id_hash": "{{ _.computer_id_hash }}",
     "hostname": "T23-FICTICIO",
     "windows_user": "{{ _.matricula }}",
     "os": "Windows 11",
     "initial_state": {
       "programs": [],
       "browser_extensions": [],
       "vscode_extensions": [],
       "monitors": [],
       "network": {"interfaces": []},
       "proxy": {"enabled": false}
     }
   }
   ```

4. Dono. **POST** `http://127.0.0.1:8080/api/v1/participations/{{ _.participation_id }}/approve`,
   sem body, `200`. Depois **POST**
   `http://127.0.0.1:8080/api/v1/sessions/{{ _.session_id }}/start`, sem body, `200`.
5. Participante. **POST**
   `http://127.0.0.1:8080/api/v1/connections/{{ _.connection_id }}/heartbeat`,
   corpo `{"last_sequence":0,"blacklist_version":1,"has_credentials":false}`.
   Espere `200`. Guarde o `proof_token`, o `hmac_key` em base64 e a versão
   de `blacklist.version` (em sessão nova, 1). Em sessões reutilizadas,
   `last_sequence` deve informar o último evento gerado na conexão. Cada nova
   entrega da chave abre a cadeia a partir de `last_sequence + 1`.

## Gerar evento com HMAC e enviar o JPEG

O arquivo de teste pode ser `argos-evidence/tests/fixtures/synthetic.jpg`, que
só contém a imagem sintética do projeto. Calcule o SHA-256 com
`sha256sum argos-evidence/tests/fixtures/synthetic.jpg`. Use o hexadecimal da
primeira coluna como `file_sha256`. Para montar o JSON conforme a T20, execute
este gerador local. Ele pede só a chave HMAC, sem exibi-la. As outras entradas
vêm do passo 5, da saída anterior e do hash do JPEG. Na primeira sequência da
nova chave, deixe o HMAC anterior em branco. Nas próximas, copie o `hmac` do
último evento gerado para a mesma chave.

```bash
python3 - <<'PY'
import base64, datetime, getpass, hashlib, hmac, json, sys, uuid

sys.stdin = open("/dev/tty", encoding="utf-8")

connection = str(uuid.UUID(input("connection_id: ").strip()))
sequence = int(input("sequence da conexão: "))
version = int(input("versão da blacklist: "))
key = base64.b64decode(getpass.getpass("hmac_key do heartbeat: "), validate=True)
previous = input("HMAC anterior (vazio após nova chave): ").strip() or "0" * 64
declared = input("SHA-256 declarado no evento: ").strip()
assert len(declared) == len(previous) == 64
int(declared, 16)
int(previous, 16)
at = datetime.datetime.now(datetime.UTC).strftime("%Y-%m-%dT%H:%M:%SZ")
event = {
    "id": str(uuid.uuid4()), "connection_id": connection,
    "sequence": sequence, "occurred_at": at,
    "type": "network_changed", "classification": "alert",
    "blacklist_version": version, "data": {},
    "evidence_id": str(uuid.uuid4()), "evidence_sha256": declared,
}
canonical = "\n".join((previous, event["id"], connection, str(sequence), at,
    "network_changed", "alert", "", str(version), "{}",
    event["evidence_id"], declared))
event["hmac"] = hmac.new(key, canonical.encode(), hashlib.sha256).hexdigest()
print(json.dumps({"events": [event]}, indent=2))
PY
```

Cole a saída como corpo JSON do **POST**
`http://127.0.0.1:8080/api/v1/connections/{{ _.connection_id }}/events`
com o access token do participante. Espere `202` com `accepted: 1` e
`received_at`. O `202` confirma a fila. Consulte o estado após o consumo.
Copie `events[0].id` e `events[0].evidence_id` da requisição para o ambiente
local como `event_id` e `evidence_id`.

Faça **POST** `http://127.0.0.1:8082/evidence/{{ _.evidence_id }}` no Insomnia,
corpo **Binary File** apontando para o JPEG e headers:

```http
Authorization: Bearer {{ _.proof_token }}
Content-Type: image/jpeg
X-Argos-Sha256: {{ _.file_sha256 }}
```

Espere `201 {"evidence_id":"…"}`. Reenvio do mesmo arquivo/ID retorna `200`.
O arquivo sintetizado deve ser o mesmo usado para calcular `file_sha256`.

| Consulta | Identidade | Resultado esperado |
| --- | --- | --- |
| **GET** `http://127.0.0.1:8080/api/v1/sessions/{{ _.session_id }}/events` | Dono ou coordenador | `200`. O evento de `event_id` contém `evidence.id`, `evidence.sha256` declarado e estado atual. |
| **GET** `http://127.0.0.1:8080/api/v1/evidence/{{ _.evidence_id }}/content` | Dono ou coordenador | `200 image/jpeg`, `Cache-Control: no-store`, hash do corpo igual a `file_sha256`. Salve a resposta no Insomnia e use `sha256sum` no arquivo. |
| Mesmo GET | Outro professor, participante ou usuário com papel sem acesso | `403 application/problem+json`, sem imagem. |
| Mesmo GET | Sem Bearer, token inválido/expirado ou token da prova | `401 application/problem+json`. |
| Mesmo GET, UUID novo sem evento | Dono ou coordenador | `404 application/problem+json`. |
| Mesmo GET, evidência `pending` ou `inconsistent` | Dono ou coordenador | `409 application/problem+json`. |

Para conferir o alerta em SSE, abra como dono o **GET**
`http://127.0.0.1:8080/api/v1/sessions/{{ _.session_id }}/stream` com Bearer
institucional e `Accept: text/event-stream`. A inconsistência chega em
`event: alerta`, com `type: evidence_inconsistent` no JSON.

Na dashboard, abra a sessão Ao vivo e o alerta correspondente. Recarregue o
snapshot ao reabrir a página se o stream já estava aberto quando o upload foi
confirmado. Um print `pending` há mais de dois minutos deve mostrar “Atrasada”.
O GET de eventos mantém `pending`.

## Variações e evidências

Use a próxima sequência na mesma conexão e UUIDs novos. Repetição intencional
reusa o mesmo JSON assinado e a mesma sequência.

| Ensaio | Procedimento | Resultado |
| --- | --- | --- |
| Ordem normal e duplicação | Publique o evento. Observe `pending`; envie o JPEG. Repita o lote e o upload com os mesmos dados. | Uma evidência `received`, um objeto e mesmo vínculo. A repetição do upload retorna `200`. |
| Ordem inversa e reinício | Gere o JSON, mas envie o JPEG primeiro. Confira o aviso no SQL. Reinicie somente o backend e, se necessário, renove credenciais. Envie o evento pela T20. | Uma linha de aviso antes do evento. Após reconciliação, uma evidência `received` e download igual. Para um evento já assinado com chave anterior a um reinício, preserve a configuração local de HMAC. |
| Inconsistência | Gere o evento com 64 zeros no SHA declarado e envie o mesmo JPEG com seu hash real no header. Reenvie o JPEG. | Upload `201` e reenvio `200`. API mostra `inconsistent`, um alerta `evidence_inconsistent` e GET `409`. |
| Conteúdo idêntico | Gere dois eventos com o mesmo hash real e IDs distintos. Envie o mesmo JPEG para cada ID. | Dois GETs `200` com o mesmo hash. Dois vínculos e duas chaves MinIO diferentes. |
| Recebimento tardio | Publique o evento antes de encerrar a sessão. Dono usa **POST** `http://127.0.0.1:8080/api/v1/sessions/{{ _.session_id }}/end`, sem body, `200`. Faça o upload logo depois, com o token emitido antes do fim. | Estado `received_late` e GET `200`. O fim efetivo é o `ended_at` da sessão. |
| Arquivo sem evento | Siga o roteiro da seção a seguir com a T22 atualizada. | Após 10 min da primeira persistência, no ciclo seguinte da varredura, um alerta de servidor por evidência. O evento posterior libera o JPEG e conserva o alerta. |
| MinIO fora | Com JPEG recebido, em `argos-infra` use `docker compose stop minio`. Consulte como dono. Consulte também a sessão e tente o GET como professor alheio. Em seguida use `docker compose start minio` e espere o health. | Download `503` e `Retry-After: 10`. Sessão continua `200` e professor alheio `403`. Após a janela do circuito, dono recebe `200`. |

### Alerta de arquivo recebido sem evento

1. Abra uma sessão sintética nova. Gere e guarde o lote assinado, sem enviá-lo.
   Use seu `evidence_id` no **POST** de JPEG à T22 com os headers da seção
   anterior. Espere `201`. A T22 extrai a conexão da claim do token da prova.
2. Use o SQL abaixo. Confirme que o aviso tem `conexao_id` igual à conexão da
   sessão e guarde `primeiro_aviso_em`. Antes de 10 min, confira que
   `alerta_sem_evento_id` está vazio e que ainda não há linha em `evidencias`.
   Repita o upload, espere `200` e confira que o horário é o mesmo. Para cobrir
   reinício, pare e inicie só a API com os comandos acima, mantendo a
   configuração de HMAC. Consulte o mesmo horário novamente.
3. Por volta do oitavo minuto, renove o access token do professor e abra no
   Insomnia uma requisição do tipo **Event Stream**, com **GET**
   `http://127.0.0.1:8080/api/v1/sessions/{{ _.session_id }}/stream`,
   `Authorization: Bearer {{ _.professor_token }}` e
   `Accept: text/event-stream`. Aguarde os 10 min reais contados do horário no
   PostgreSQL e o próximo ciclo de 30 s. Espere `event: alerta` com
   `type: evidence_event_missing` e `data.evidence_id` do upload. Confirme no
   SQL uma linha de alerta com `origem=servidor`, `classificacao=alerta` e a
   conexão autenticada. A diferença entre a detecção e o primeiro aviso deve
   ser de pelo menos 600 s.
4. Envie o lote original guardado à T20 com um access token vigente do
   participante. Espere `202`, depois `received` na consulta da sessão e
   `200 image/jpeg` no GET autorizado. Verifique que o mesmo
   `alerta_sem_evento_id` continua no PostgreSQL e que existe uma única
   ocorrência para a evidência. Em outra sessão sintética, repita com o evento
   publicado antes dos 10 min e confirme ausência de alerta mesmo após o prazo.

### Recuperar um recibo da versão anterior

Use uma sessão sintética ativa, sem outros ensaios em andamento. No
`argos-evidence`, prepare a imagem anterior a partir da revisão que foi
homologada. O comando só lê a revisão Git.

~~~sh
git archive 92eda3c7c659a09f41e4243faab99ca80575110b |
  docker build --network host --tag argos-evidence:t23-local -
~~~

1. Pare a T22 atual. No terminal da T22, use o comando `docker run` da
   seção inicial com `export ARGOS_T23_EVIDENCE_IMAGE=argos-evidence:t23-local`.
   Mantenha o mesmo diretório persistente. Confira o health antes de interromper
   o broker.
2. Em `argos-infra`, execute `docker compose stop rabbitmq`. Faça o **POST**
   de JPEG do roteiro para um novo `evidence_id`, com os mesmos headers.
   Espere `503` e confira que o aviso ainda está ausente no PostgreSQL.
3. Leia o SQLite com o comando abaixo no terminal da T22 e o UUID do ensaio.
   Espere `state=2`, o UUID autenticado em `connection_id` e o payload
   de cinco campos. Guarde `received_at` do payload para comparar.

   ~~~bash
   read -r -p 'evidence_id sintético: ' evidence_id
   python3 - "$ARGOS_EVIDENCE_STATE_DIR" "$evidence_id" <<'PY'
   from pathlib import Path
   from sqlite3 import connect
   from sys import argv
   from uuid import UUID

   journal = Path(argv[1], "receipts.sqlite3").resolve().as_uri()
   with connect(journal + "?mode=ro", uri=True) as db:
       print(db.execute(
           "SELECT state, connection_id, payload FROM receipts WHERE evidence_id = ?",
           (str(UUID(argv[2])),),
       ).fetchone())
   PY
   ~~~

4. Pare a T22 anterior. Em `argos-infra`, execute `docker compose start rabbitmq`.
   No terminal da T22, use `unset ARGOS_T23_EVIDENCE_IMAGE` e inicie a imagem
   nova com o mesmo diretório. Espere o health `200`. O aviso deve surgir
   automaticamente no PostgreSQL com a conexão e o `received_at` originais.
   No journal, espere `state=3` e payload igual. Reenvie o mesmo JPEG e espere
   `200`. Ao concluir, mantenha o RabbitMQ restaurado.

### Conferir PostgreSQL, RabbitMQ e MinIO

No terminal do `argos-infra`, configure as variáveis de shell com os valores
retornados na sessão de teste. `read` evita repetir IDs na linha de comando.

```bash
read -r -p 'session_id: ' session_id
read -r -p 'participation_id: ' participation_id
read -r -p 'evidence_id: ' evidence_id
docker compose exec -T postgres sh -c 'exec psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" "$@"' \
  sh -v "evidence_id=$evidence_id" <<'SQL'
SELECT evidencia_id, conexao_id, primeiro_aviso_em, recebida_em, reconciliado_em, rejeicao,
       origem_pendente, alerta_sem_evento_id
FROM avisos_evidencias WHERE evidencia_id = :'evidence_id';
SELECT ev.id, ev.evento_id, ev.status_evidencia, ev.sha256, ev.tamanho_bytes,
       ev.storage_key, c.id AS conexao, c.computador_id, p.id AS participacao,
       p.participante_id, p.sessao_id
FROM evidencias ev
JOIN eventos e ON e.id = ev.evento_id
JOIN conexoes c ON c.id = e.conexao_id
JOIN participacoes p ON p.id = c.participacao_id
WHERE ev.id = :'evidence_id';
SELECT e.id, e.tipo_evento, e.origem, e.classificacao, e.conexao_id, e.ocorrido_em,
       extract(epoch FROM (e.ocorrido_em - a.primeiro_aviso_em)) AS segundos_apos_aviso
FROM eventos e
JOIN avisos_evidencias a ON e.dados_evento->>'evidence_id' = a.evidencia_id::text
WHERE a.evidencia_id = :'evidence_id';
SQL

docker compose exec -T rabbitmq rabbitmqctl list_queues -p / \
  name type arguments messages_ready messages_unacknowledged consumers |
  awk '$1 ~ /^api\.evidencias\.recebidas/'

set -a
source .env
set +a
# O serviço minio-init disponibiliza a CLI mc na rede do Compose habitual.
MC_HOST_t23="http://$MINIO_API_ACCESS_KEY:$MINIO_API_SECRET_KEY@minio:9000" \
  docker compose run --rm --no-deps -e MC_HOST_t23 --entrypoint mc minio-init \
  stat "t23/$MINIO_EVIDENCE_BUCKET/sessoes/$session_id/$participation_id/$evidence_id.jpg"
```

Para ver a DLQ no Insomnia, use o usuário local de gerenciamento do RabbitMQ
do `.env` (`RABBITMQ_DEFAULT_USER` e `RABBITMQ_DEFAULT_PASS`) em Basic Auth.
Gere um UUID sintético com `python3 -c 'import uuid; print(uuid.uuid4())'`.
**POST** `http://127.0.0.1:15672/api/exchanges/%2F/argos.evidencias/publish` com:

```json
{
  "properties": {
    "content_type": "application/json",
    "message_id": "{{ _.uuid_sintetico_invalido }}",
    "delivery_mode": 2
  },
  "routing_key": "api.evidencias.recebidas",
  "payload": "{\"evidence_id\":",
  "payload_encoding": "string"
}
```

Espere `200 {"routed":true}`. A mensagem vai à DLQ imediatamente. Inspecione
com **POST** `http://127.0.0.1:15672/api/queues/%2F/api.evidencias.recebidas.dlq/get`,
corpo `{"count":20,"ackmode":"ack_requeue_true","encoding":"auto","truncate":5000}`.
A resposta inclui `message_id` e motivo `rejected`. Esse modo repõe as mensagens
na DLQ.

Para medir falhas recuperáveis no ambiente habitual, escolha um UUID novo com
`python3 -c 'import uuid; print(uuid.uuid4())'` e mantenha uma sessão sintética
em andamento. Use o terminal do `argos-infra` e crie uma falha limitada a esse
UUID. Use somente o nome de fixture abaixo.

```bash
read -r -p 'UUID sintético exclusivo do retry: ' retry_id
docker compose exec -T postgres sh -c 'exec psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -v ON_ERROR_STOP=1 "$@"' \
  sh -v "retry_id=$retry_id" <<'SQL'
BEGIN;
CREATE FUNCTION t23_retry_fixture() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
  RAISE EXCEPTION 'Falha transitória sintética da T23' USING ERRCODE = '40001';
END
$$;
CREATE TRIGGER t23_retry_fixture BEFORE INSERT ON avisos_evidencias
  FOR EACH ROW WHEN (NEW.evidencia_id = :'retry_id'::uuid)
  EXECUTE FUNCTION t23_retry_fixture();
COMMIT;
SQL
```

Copie esse UUID para `evidence_id`, mantenha o hash real e o token da prova
da sessão sintética e faça o mesmo **POST**
`http://127.0.0.1:8082/evidence/{{ _.evidence_id }}` com JPEG binário. O
esperado é `201` na T22, que confirma a publicação. No log do backend, os
avisos “entrega 1”, “entrega 2” e “entrega 3” devem estar separados por pelo
menos 5 s e 15 s. Após a terceira, consulte a DLQ na API de gerenciamento com o mesmo `POST …/get` acima. O UUID da fixture deve aparecer
com motivo `delivery_limit`, sem quarta entrega. Use o SQL da seção anterior
com esse UUID e confirme que o aviso não foi persistido.

Ao terminar, remova apenas o gatilho e a função de teste que acabou de criar:

```bash
docker compose exec -T postgres sh -c 'exec psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -v ON_ERROR_STOP=1' <<'SQL'
BEGIN;
DROP TRIGGER t23_retry_fixture ON avisos_evidencias;
DROP FUNCTION t23_retry_fixture();
COMMIT;
SQL
```

Envie um novo JPEG com outro UUID para conferir que a fila principal continua
processando. A integração automatizada oferece a mesma prova de intervalos
em PostgreSQL descartável e RabbitMQ real:


```sh
./mvnw -pl application -am test \
  '-Dtest=EvidenceIntegrationTest#rabbitWaitsFiveAndFifteenSecondsAndDeadLettersWithoutFourthDelivery' \
  -Dsurefire.failIfNoSpecifiedTests=false
```

A integração força falha numa inserção do PostgreSQL descartável, recebe as
entregas 0, 1 e 2 no RabbitMQ real e confere `delivery_limit` na DLQ sem quarta
entrega. Depois dos testes, restaure MinIO se o parou, deixe o Compose habitual
em execução e preserve o journal, dados, filas, objetos e volumes. O ensaio de
captura e upload pelo Cliente ARGOS é registrado separadamente quando a T25
estiver disponível.

## Validação de TLS

O roteiro acima cobre HTTP em loopback. Para completar NFR-13 em um ambiente
de teste TLS já autorizado, com uma sessão e um JPEG sintéticos desse próprio
ambiente, configure no Insomnia a URL HTTPS da API e valide o certificado do
servidor. Use Bearer da identidade fictícia autorizada no mesmo ambiente e
repita o GET de conteúdo. Espere `200 image/jpeg`, `Cache-Control: no-store`
e o SHA-256 esperado. Repita sem Bearer e espere `401`. Registre a validação
da cadeia e do nome do servidor separadamente dos resultados HTTP locais.
