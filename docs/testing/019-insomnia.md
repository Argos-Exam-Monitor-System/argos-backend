# T29 no Insomnia

Use somente contas fictícias do realm `argos-dev`, a sessão de teste criada abaixo e o
JPEG sintético de `argos-evidence/tests/fixtures/synthetic.jpg`. As rotinas estão
habilitadas por padrão no profile local. Confira a configuração descrita no [guia de desenvolvimento](../desenvolvimento.md#rotinas-agendadas).

## Inicialização

Use o Compose de desenvolvimento existente, com o `.env` habitual:

```sh
cd argos-infra
docker compose up -d
docker compose ps -a
```

Espere o provisionamento do RabbitMQ e do MinIO terminar. PostgreSQL em 5432,
RabbitMQ em 5672 (gestão 15672), MinIO em 9000 (console 9001) e Keycloak em 8081.

A partir da raiz do workspace, inicie o backend da T29 em um terminal Bash:

```bash
cd argos-backend
set -a
source ../argos-infra/.env
set +a
export DB_HOST=127.0.0.1 DB_PORT="$POSTGRES_PORT" DB_NAME="$POSTGRES_DB"
export DB_USERNAME="$POSTGRES_USER" DB_PASSWORD="$POSTGRES_PASSWORD"
export RABBITMQ_HOST=127.0.0.1 MINIO_ENDPOINT=http://127.0.0.1:9000
export KEYCLOAK_ISSUER_URI=http://localhost:8081/realms/argos-dev
export LOGGING_STRUCTURED_FORMAT_CONSOLE=ecs
if [[ -z ${ARGOS_HMAC_SECRET:-} ]]; then
  export ARGOS_HMAC_SECRET="$(openssl rand -base64 48)"
fi
./mvnw -DskipTests package
java -jar application/target/application-0.0.1-SNAPSHOT.jar --spring.profiles.active=local
```

Use o mesmo terminal se reiniciar o backend, para preservar o segredo local. A
API usa as credenciais `RABBITMQ_API_USER`, `RABBITMQ_API_PASSWORD`,
`MINIO_API_ACCESS_KEY`, `MINIO_API_SECRET_KEY` e `MINIO_EVIDENCE_BUCKET` do
`.env`. Espere `200` em GET `http://127.0.0.1:8080/actuator/health`.

Em outro terminal a partir da raiz do workspace, inicie o serviço da T22:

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

Espere `200` em GET `http://127.0.0.1:8082/health`. Use o
[Dockerfile existente da T22](015-insomnia.md#serviços-no-ambiente-habitual) se o
ensaio local normalmente inicia o binário no Docker.

Em outro terminal:

```sh
cd argos-dashboard
npm ci
VITE_DATA_SOURCE=api VITE_KEYCLOAK_URL=http://localhost:8081 \
  VITE_KEYCLOAK_REALM=argos-dev VITE_KEYCLOAK_CLIENT_ID=argos-dashboard \
  VITE_API_BASE_URL=http://127.0.0.1:8080 npm run dev
```

Abra `http://localhost:5173/login`.

## Sessão e evidência de teste

1. Configure no Insomnia OAuth 2 Authorization Code com PKCE S256 e scope
   `openid`. Use as URLs de autorização, token, clientes e contas fictícias
   do [roteiro OAuth da T23](015-insomnia.md#oauth-2-no-insomnia). Separe professor
   dono, coordenador, outro professor e participante. Para as rotas da API
   envie `Authorization: Bearer <access token institucional>`. Use
   `Content-Type: application/json` nas requisições com JSON.
2. Siga os cinco passos de [sessão e credenciais da T23](015-insomnia.md#sessão-e-credenciais-da-prova).
   Eles contêm os corpos completos de sessão, ingresso e heartbeat. Crie uma
   sessão separada por cenário com título `T29-TESTE`. Anote `session_id` e
   código do POST de sessões, `participation_id` e `connection_id` do ingresso,
   e `proof_token`, `hmac_key` e `blacklist.version` do heartbeat.
3. Gere o lote assinado pelo [gerador HMAC da T23](015-insomnia.md#gerar-evento-com-hmac-e-enviar-o-jpeg),
   usando a primeira coluna de `sha256sum argos-evidence/tests/fixtures/synthetic.jpg`
   como `file_sha256`. Envie o JSON da saída por POST
   `http://127.0.0.1:8080/api/v1/connections/{{ _.connection_id }}/events`
   com token institucional do participante. Espere `202`. Copie
   `events[0].id` e `events[0].evidence_id` para `event_id` e `evidence_id`.
4. Consulte GET `http://127.0.0.1:8080/api/v1/sessions/{{ _.session_id }}/events`
   como professor dono. Espere `200` com a evidência `pending` antes de
   encerrar. Para encerrar, envie POST
   `http://127.0.0.1:8080/api/v1/sessions/{{ _.session_id }}/end` sem body e
   com token de professor dono. Espere `200` e anote `ended_at` da sessão.
   Confirme o valor em `finalizado_em` pela consulta abaixo.

## Cenários

| Caso | Procedimento | Resultado esperado |
| --- | --- | --- |
| EVD-015 | Deixe o JPEG sem upload. Consulte os eventos antes de dez minutos de `ended_at`. Aguarde o prazo real e a próxima varredura. Reabra os eventos na dashboard. | `pending` antes do prazo, depois `not_received` e “Não recebida” para o professor. GET de conteúdo retorna `409`. |
| NFR-23 | Em sessões distintas, envie o JPEG normalmente e repita com o evento declarando outro SHA-256, mantendo no header do upload o SHA-256 verdadeiro. O experimento de aviso perdido e a concorrência usam o teste com serviços descartáveis. | `received` com download autorizado ou `inconsistent` com alerta único e conteúdo indisponível. A ausência comprovada segue EVD-015. |
| TRN-18 | Envie o JPEG após o encerramento, com intervalo suficiente para distinguir os horários e ainda dentro dos dez minutos. Emita o token antes do fim e consulte novamente após a próxima varredura. | Upload autorizado e `received_late` quando a conclusão é comprovada. Se a resolução do horário cruzar uma fronteira, a evidência permanece pendente. O fluxo de aviso genuíno após a conferência é reproduzido com relógio controlado no teste automatizado. |
| NFR-32 | Execute os testes de PostgreSQL descartável. No MinIO habitual, confira apenas a configuração de retenção e lifecycle pela interface existente com o operador autorizado. | Remoção de elegíveis e preservação do limite, vínculos, T20 e histórico. Configuração de 180 dias registrada separadamente da expiração. |

Para enviar o JPEG, faça POST
`http://127.0.0.1:8082/evidence/{{ _.evidence_id }}` no Insomnia, com body do
tipo **Binary File** apontando para o JPEG sintético. Use:

```http
Authorization: Bearer {{ _.proof_token }}
Content-Type: image/jpeg
X-Argos-Sha256: {{ _.file_sha256 }}
```

Espere `201` na primeira gravação válida e `200` no reenvio idempotente.
Consulte GET `http://127.0.0.1:8080/api/v1/evidence/{{ _.evidence_id }}/content`
como dono ou coordenador. Esperados `200 image/jpeg` para estados recebidos e
`409` quando o conteúdo ainda não está disponível. Outro professor recebe `403`.

Para ensaiar falha temporária, use o serviço MinIO exclusivamente local em uma
janela livre e somente se ele estiver saudável antes do teste. Com uma sessão
sintética fechada e pendente, execute `docker compose stop minio` na pasta
`argos-infra` próximo do prazo de dez minutos. Confirme que permanece
`pending` e que os logs registram a indisponibilidade. Execute
`docker compose start minio`, confira o serviço em `docker compose ps` e
revalide as pendências depois da retentativa. Restaure o MinIO mesmo se alguma
verificação falhar. O RabbitMQ pode ser conferido na porta 15672 pela contagem
das filas da T23, sem purgar fila nem consumir mensagens do ambiente habitual.

## Evidências e comandos

Conecte ao PostgreSQL local pelo `.env` habitual, da pasta `argos-infra`:

```sh
docker compose exec postgres sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB"'
```

Use os UUIDs anotados da sua
sessão e do evento no lugar dos valores de `example_session` e `example_event`
nos comandos do psql:

```sql
\set example_session 'UUID da sessão criada no passo 2'
\set example_event 'UUID do evento anotado no passo 3'
BEGIN READ ONLY;
SELECT status, finalizado_em
  FROM sessoes_avaliacao WHERE id = :'example_session'::uuid;
SELECT e.id, e.status_evidencia, e.tamanho_bytes, e.recebida_em,
       a.primeiro_aviso_em, a.reconciliado_em, a.rejeicao
  FROM evidencias e LEFT JOIN avisos_evidencias a ON a.evidencia_id = e.id
 WHERE e.evento_id = :'example_event'::uuid;
COMMIT;
```

Nos logs do backend, procure `evidence_pending_check` e `retention` e
registre duração, categorias e contagens. Para T42, anote SHA, versão do
MinIO, instantes, resposta HTTP redigida e estado visual. Exporte evidências
sem tokens, chaves e dados pessoais.

```sh
./mvnw -B -ntp -pl application -am test \
  -Dtest=EvidenceIntegrationTest,RetentionSweepIntegrationTest,ApplicationModulesTest \
  -Dsurefire.failIfNoSpecifiedTests=false
./mvnw -B -ntp clean verify
```

Use o [registro de validação](019-validacao.md) para resultados realmente executados.
