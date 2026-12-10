# T35 — Roteiro local com Compose e Insomnia

**Estado: A EXECUTAR pelo responsável.** Os testes automatizados não equivalem a
esta execução manual. Usar somente o Compose de desenvolvimento e contas fictícias.
Não interromper o servidor publicado, apagar volumes ou executar prune.

## 1. Infraestrutura e API

Na raiz de `argos-infra`, com `.env` local já configurado conforme seu README:

```bash
docker compose -f compose.yaml -f compose.override.yaml up -d
docker compose -f compose.yaml -f compose.override.yaml ps
cd ../argos-backend
set -a
source ../argos-infra/.env
set +a
export DB_HOST=127.0.0.1 DB_PORT="$POSTGRES_PORT" DB_NAME="$POSTGRES_DB"
export DB_USERNAME="$POSTGRES_USER" DB_PASSWORD="$POSTGRES_PASSWORD"
export RABBITMQ_HOST=127.0.0.1
export KEYCLOAK_ISSUER_URI="http://localhost:${KEYCLOAK_PORT}/realms/argos-dev"
./mvnw clean package
java -jar application/target/application-0.0.1-SNAPSHOT.jar \
  --spring.profiles.active=local \
  --argos.participation.presence-initial-delay=PT1H
```

O atraso de presença é exclusivo deste ensaio para não gerar alertas de desconexão
enquanto se preenchem requisições à mão; não altera o default de produção de 15 s.
Não é evidência do comportamento completo do cliente durante indisponibilidade.
O profile local permite segredos efêmeros de assinatura/HMAC. Não reinicie a API
entre obter a chave HMAC e enviar o lote; o teste de cache frio vem ao final.

No Insomnia, criar um environment privado. `base_url=http://127.0.0.1:8080`;
`issuer=http://localhost:8081/realms/argos-dev` (ajustar à `KEYCLOAK_PORT` real).
Campos vazios a preencher: `professor_token`, `participante_token`,
`participante_matricula`, `session_id`, `session_code`, `participation_id`,
`connection_id`, `deadline`, `notice_accepted_at`. Datas em UTC ISO-8601.
Não exportar environment com tokens/chaves nem anexá-lo às evidências.

## 2. Obter tokens antes de interromper Keycloak

O realm desabilita Direct Access Grants: não usar usuário/senha no token endpoint.
No Auth do Insomnia escolher OAuth 2.0, Authorization Code, PKCE S256,
client público sem secret. Reaproveitar o procedimento já validado no
[roteiro T52, seções 3 a 5](027-auditoria-insomnia.md#4-obter-o-token-do-professor).

| Campo | Professor | Participante |
| --- | --- | --- |
| Authorization URL | `{{ issuer }}/protocol/openid-connect/auth?prompt=login&login_hint=professor-a` | Mesmo endereço com `login_hint=participante-1` |
| Access Token URL | `{{ issuer }}/protocol/openid-connect/token` | Igual |
| Client ID | `argos-dashboard` | `argos-client` |
| Redirect URL | `http://localhost:5173/sessoes` | `http://127.0.0.1/` (permitido por `http://127.0.0.1/*`) |
| Scope | `openid profile` | `openid profile` |
| PKCE / Credentials | SHA-256 / In Request Body | Igual |
| Use Default Browser | Desligado: janela interna captura o callback | Desligado |

Usar as contas fictícias e a senha **local** configurada em `ARGOS_DEV_PASSWORD`.
Guardar apenas o **Access Token** nas variáveis privadas correspondentes. Alternativa
compatível com os dois `azp` autorizados: obter ambos pela configuração de login
`argos-dashboard` do roteiro T52, selecionando as contas dos dois papéis.
Papéis continuam validados no realm. Não usar ID Token ou Refresh Token como Bearer.
Preencher `participante_matricula` a partir da claim da conta fictícia local.

## 3. Saúde, scrape e linha de base

Requisições no Insomnia com Auth **None**, sem corpo:

| Método e URL | Headers | Esperado |
| --- | --- | --- |
| `GET {{ base_url }}/actuator/health` | Nenhum | 200, `status=UP`, grupos liveness/readiness |
| `GET {{ base_url }}/actuator/health/liveness` | Nenhum | 200, UP |
| `GET {{ base_url }}/actuator/health/readiness` | Nenhum | 200 com banco disponível |
| `GET {{ base_url }}/actuator/prometheus` | Nenhum, no loopback local | 200, texto Prometheus |

Anotar `E0=argos_events_accepted_total`, `A0=argos_alerts_generated_total` e
`B0=argos_batches_rejected_total`. Registrar só linhas de métricas, sem headers
ou tokens. Conferir os dois `name="minio"` e `name="keycloak"` nas famílias
`resilience4j_circuitbreaker_*` e `resilience4j_retry_calls_total`.

Para ensaiar a política de produção em outra execução local, iniciar com
`--argos.metrics.allow-loopback=false`, fornecer uma chave própria via
`ARGOS_METRICS_API_KEY` e adicionar `X-API-Key: <chave local privada>` no Insomnia.
Com a chave, 200; ausente/incorreta, 403. Bearer de professor não substitui a chave.
Não copiar segredos para a linha de comando, repositório ou relatório.
`GET /actuator/env`, `/configprops`, `/heapdump`, `/shutdown` e `/beans` continuam
negados, inclusive com chave de métricas. Somente o prefixo `/actuator` em cada URL.

## 4. Criar sessão, participação e chave

Todas as requisições com JSON usam `Content-Type: application/json`.
Para professor: `Authorization: Bearer {{ professor_token }}`;
para participante: `Authorization: Bearer {{ participante_token }}`.
Datas abaixo são variáveis preenchidas com o horário **atual**, não literais antigas.

1. **Professor — POST `{{ base_url }}/api/v1/sessions`**:

   ```json
   {
     "title": "Prova sintetica T35",
     "class_group": "INF3A",
     "deadline": "{{ deadline }}",
     "preset_id": "ca7a1060-0000-4000-8000-000000000901"
   }
   ```

   `deadline`: agora + 2 h, até 4 h conforme contrato. Esperado 201. Guardar `id`
   em `session_id` e `code` em `session_code`. O preset é o seed usado pelos testes;
   pode-se confirmar sua existência via `GET /api/v1/presets` com professor.

2. **Professor — POST `{{ base_url }}/api/v1/sessions/{{ session_id }}/start`**,
   sem corpo. Esperado 200.

3. **Participante — POST `{{ base_url }}/api/v1/enrollments`**:

   ```json
   {
     "code": "{{ session_code }}",
     "notice_accepted_at": "{{ notice_accepted_at }}",
     "computer_id_hash": "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
     "hostname": "LAB-SINTETICO-T35",
     "windows_user": "{{ participante_matricula }}",
     "os": "Windows 11 Pro",
     "initial_state": {
       "programs": [], "browser_extensions": [], "vscode_extensions": [],
       "monitors": [], "network": {"interfaces": []}, "proxy": {"enabled": false}
     }
   }
   ```

   `notice_accepted_at`: agora em UTC. Esperado 201. Guardar `participation_id` e
   `connection_id`. Usar a matrícula da conta local como windows_user evita um
   alerta adicional de divergência de usuário. Usar participação/conexão novas,
   com sequência inicial 1, para reproduzir exatamente as diferenças abaixo.

4. **Professor — POST `{{ base_url }}/api/v1/participations/{{ participation_id }}/approve`**,
   sem corpo. Esperado 200.

5. **Participante — POST `{{ base_url }}/api/v1/connections/{{ connection_id }}/heartbeat`**:

   ```json
   {"last_sequence": 0, "blacklist_version": 1, "has_credentials": false}
   ```

   Esperado 200 com `hmac_key`, `blacklist`, `proof_token` e `server_time`.
   Usar `blacklist.version` efetiva. Manter a chave privada somente em memória.
   Esse heartbeat gera `hmac_key_reissued`, um registro do servidor; não incrementa
   eventos aceitos do cliente nem alertas.

## 5. Lote válido com dois eventos e um alerta real

O helper produz o JSON real e o HMAC exigido pelo contrato T16. Na raiz do backend:

```bash
python3 docs/testing/t35-event-batch.py <connection_id> --blacklist-version 1
```

Informar `hmac_key` na entrada oculta; o programa imprime somente o corpo do lote.
Copiar o JSON e enviar **logo depois**, dentro da sessão em andamento. Não reutilizar
a saída após uma nova entrega de chave ou com outra conexão. Ajustar versão conforme
o heartbeat. Requisição:

- **POST** `{{ base_url }}/api/v1/connections/{{ connection_id }}/events`.
- Auth Bearer **participante**; `Content-Type: application/json`.
- Body JSON: saída do helper, contendo `window_focus_changed` (record, sequência 1)
  e `network_changed` (alert, sequência 2), com ids/HMACs novos.
- Esperado: **202**, `{"accepted":2,"received_at":"<UTC>"}` após confirmação do broker.
- Aguardar consumo/commit e coletar métricas novamente: **E0+2, A0+1, B0**.
  `network_changed` é sinal geral e produz alerta mesmo sem item da blacklist.
  Nenhuma evidência é declarada por esse lote sintético.

Reenviar **exatamente o mesmo body**: 202, `accepted=2` continua sendo o tamanho
recebido; depois do consumo os contadores ficam **E0+2, A0+1, B0**.
Não gerar ids ou HMACs diferentes no reenvio.

Pode-se conferir o evento em **GET**
`{{ base_url }}/api/v1/sessions/{{ session_id }}/events`, com professor dono.
A consulta não incrementa os contadores. Não marcar o alerta como fraude.

## 6. Lote recusado

**POST** na mesma rota de eventos, Bearer participante, JSON:

```json
{"events": []}
```

Esperado **400**, ProblemDetail com `errors[]`, incremento **B0+1**, eventos/alertas
inalterados. Uma segunda chamada é outro lote recusado e soma outro 1.
Para múltiplos erros em um único lote, duplicar um evento no mesmo body: 400 com
erros de id/sequence e incremento único por requisição.
Para 422, usar os dois eventos originais com `occurred_at` fora da janela, por exemplo
`1970-01-01T00:00:00Z`; o HMAC não chega a ser conferido porque a rota recusa antes
da publicação. Incremento único em lotes recusados, zero em aceitos/alertas.

Sem Bearer nessa rota: 401 e contador de lotes inalterado (recusa de autenticação).
Com token de professor: 403 dos filtros, também sem incremento de lotes.

## 7. MinIO fora e retorno

Em `argos-infra`, somente no desenvolvimento:

```bash
docker compose -f compose.yaml -f compose.override.yaml stop minio
```

No Insomnia:

| Requisição | Token | Esperado com MinIO fora |
| --- | --- | --- |
| `GET {{ base_url }}/api/v1/catalog` | Professor | 200 |
| `GET {{ base_url }}/api/v1/sessions/{{ session_id }}/events` | Professor dono | 200 |
| `GET {{ base_url }}/actuator/prometheus` | Loopback/chave própria | 200 |
| `GET {{ base_url }}/actuator/health/liveness` | Nenhum | 200 |

**Rota efetivamente dependente de rede MinIO e seu 503: BLOCKED.** A API não
possui tal integração. As rotas de conteúdo/download existentes como contrato
não podem ser usadas como comprovação de resiliência implementada. Não fabricar
upload, HEAD ou alteração de estado para demonstrar 503. A instância `minio`
continua sem chamadas; `keycloak` não abre por causa do MinIO.

Restaurar e repetir as consultas independentes, esperando 200:

```bash
docker compose -f compose.yaml -f compose.override.yaml start minio
```

## 8. Keycloak fora com chave no cache

Antes de parar, confirmar que os access tokens ainda não expiraram e fazer
**GET `{{ base_url }}/api/v1/catalog`** com professor: 200, carrega a chave.
Anotar as métricas de chamadas do circuito keycloak.

Em `argos-infra`:

```bash
docker compose -f compose.yaml -f compose.override.yaml stop keycloak
```

No Insomnia, sem reiniciar a API:

| Requisição | Auth | Esperado |
| --- | --- | --- |
| `GET /api/v1/catalog` | Token professor já validado, ainda válido | 200 enquanto a chave estiver no cache padrão |
| `GET /api/v1/catalog` | Sem token | 401, WWW-Authenticate Bearer |
| `GET /api/v1/catalog` | `Bearer malformado` | 401 |
| `GET /api/v1/catalog` | Token participante válido, chave em cache | 403 |
| `GET /actuator/prometheus` | Loopback/chave própria | 200 |
| `GET /actuator/health/liveness` | Nenhum | 200 |

Prefixar cada caminho com `{{ base_url }}`. Erros 401/403 não abrem o circuito.
Não alterar o TTL real para acelerar expiração. Um token sintético expirado é
verificado nos testes automatizados; token real expirado e verificável deve ser
401, nunca aceito para manter disponibilidade.

## 9. Chave ausente/cache frio em processo local isolado

Com Keycloak ainda parado e o token professor obtido anteriormente ainda válido,
iniciar uma **segunda API**, no mesmo terminal com ambiente local já exportado,
em outra porta e sem consumidor nem tarefas de presença (não é um serviço novo):

```bash
java -jar application/target/application-0.0.1-SNAPSHOT.jar \
  --spring.profiles.active=local --server.port=8083 \
  --spring.rabbitmq.listener.simple.auto-startup=false \
  --argos.sessions.deadline-check-interval=PT1H \
  --argos.participation.presence-initial-delay=PT1H \
  --argos.monitoring.gap-check-interval=PT1H
```

Não criar ou alterar sessões nesse processo. A segunda API sobe com o Keycloak
parado, sem precisar de discovery. No Insomnia:

1. **GET `http://127.0.0.1:8083/api/v1/catalog`**, Bearer professor ainda válido:
   **503** em ProblemDetail, sem detalhes internos e sem WWW-Authenticate.
2. Repetir cinco chamadas lógicas: cada uma faz no máximo três tentativas de JWKS;
   depois das cinco falhas o estado `keycloak/open` vale 1.
3. A sexta chamada é 503 sem nova consulta remota. Scrape de
   `http://127.0.0.1:8083/actuator/prometheus` continua 200. Os contadores de
   eventos/alertas/lotes nesse processo permanecem zero.
4. `minio` permanece closed, sem chamadas. Saúde liveness continua 200.

Este procedimento isola o cache, mas compartilha o banco **local**. Os testes
automatizados usam emissores sintéticos e containers próprios, e cobrem também
rotação real de `kid` e as duas operações de half-open sem sleeps longos.

## 10. Recuperação e limpeza

Restaurar Keycloak em `argos-infra`:

```bash
docker compose -f compose.yaml -f compose.override.yaml start keycloak
docker compose -f compose.yaml -f compose.override.yaml ps keycloak
```

Esperar o healthcheck do serviço e ao menos 10 s de circuito aberto. Repetir
GET catalog em 8083 com token ainda válido: 200. Uma segunda **consulta externa
necessária** bem-sucedida fecha o circuito. Repetir token com chave em cache não
faz HTTP nem consome a segunda permissão half-open; não exigir fechamento por
duas requisições HTTP da API. Rotação do kid e fechamento são demonstrados pela
suíte automatizada, sem mexer nas chaves do realm compartilhado.

Se o token expirou, obter novo token pelo login após retorno do Keycloak. Não
alterar expiração, cache ou validadores. Não reiniciar a API como mecanismo de
recuperação do circuito.

Encerrar a segunda API (Ctrl+C). Na API original, encerrar a sessão sintética:
**POST `{{ base_url }}/api/v1/sessions/{{ session_id }}/end`**, professor dono,
sem corpo: 200. Encerrar API original com Ctrl+C. Se estes serviços foram
iniciados exclusivamente para o ensaio, pará-los sem excluir dados:

```bash
docker compose -f compose.yaml -f compose.override.yaml stop keycloak minio rabbitmq postgres
```

Limpar tokens/chave HMAC do environment privado do Insomnia. Guardar somente
horários, status, diferenças dos contadores e estados dos circuitos para T42.
Não executar `down -v`, remoção de volumes ou prune global.
