# T35 — Métricas e resiliência da API

Implementação da [SPEC-020](specs/020-metricas-resiliencia-api.md).
Operação manual: [Insomnia](testing/020-insomnia.md).
Resultados e limites: [registro de validação](testing/020-validacao.md).

## Stack e dependências

Java 21, Boot 4.1.2, Security 7.1.2, Modulith 2.1.2 e Micrometer 1.17.2
preservados. Adicionados `micrometer-registry-prometheus` 1.17.2 (parent Boot)
e Resilience4j `circuitbreaker`, `retry`, `micrometer` 2.4.0 (versões explícitas
no dependencyManagement). `resilience4j-core` é transitivo. Bulkhead, RateLimiter e TimeLimiter transitivos
do módulo Micrometer foram excluídos, pois não são usados. Sem starter/AOP,
sem servidor Prometheus ou novo serviço. Não existe MinIO SDK na API.

A resolução real foi conferida com `dependency:tree`. A ausência do artefato
Boot 4 no BOM 2.4.0 está documentada nas issues
[2421](https://github.com/resilience4j/resilience4j/issues/2421) e
[2427](https://github.com/resilience4j/resilience4j/issues/2427); a implementação
usa diretamente as bibliotecas core e não depende desse gerenciamento.

## Scrape e entrega à T35-infra

`GET /actuator/prometheus`, mesma porta da API: **8080** por padrão.
Local: `http://127.0.0.1:8080/actuator/prometheus`.
Produção, na rede Compose `argos`: `http://api:8080/actuator/prometheus`.
O Nginx atual não encaminha `/actuator` à API; coletar pela rede interna.

| Ambiente | Acesso |
| --- | --- |
| Local | `argos.metrics.allow-loopback=true`; aceita endereço remoto de loopback real, sem confiar em `Forwarded`/`X-Forwarded-For` |
| Produção/padrão | `X-API-Key: <ARGOS_METRICS_API_KEY>`; chave própria, independente de Keycloak e das chaves de relatório |
| Chave ausente, vazia ou incorreta | 403 em ProblemDetail; JWT de professor/coordenador não libera o scrape |
| Método diferente de GET | Negado |

A T35-infra precisa injetar `ARGOS_METRICS_API_KEY` na API **e** no coletor,
proteger o segredo e configurar o header de scrape. O Compose atual ainda não
repassa essa variável: isso permanece tarefa da infraestrutura, sem edição aqui.
O header não é exportado nas métricas. Não habilitar acesso público no proxy.
Não habilitar loopback em produção atrás de um proxy no mesmo host: o proxy pode
aparecer como conexão local. A configuração padrão de produção permanece fechada.

Só `health` e `prometheus` estão expostos. `env`, `configprops`, `heapdump`,
`shutdown` e `beans` continuam fechados. O scrape não lê Bearer nem consulta JWKS.

## Contadores de negócio

| Micrometer | Prometheus | Ponto de incremento |
| --- | --- | --- |
| `argos.events.accepted` | `argos_events_accepted_total` | Depois do commit de um novo evento **do cliente**, comunicado por `RegistroGravado` ou `AlertaGerado` |
| `argos.alerts.generated` | `argos_alerts_generated_total` | Depois do commit de `AlertaGerado`, cliente ou servidor, incluindo divergência de classificação |
| `argos.batches.rejected` | `argos_batches_rejected_total` | Uma conclusão MVC da rota implementada de ingestão com status de recusa conhecido |

Os três são registrados na construção de `BusinessMetrics`, sem tags, incluindo
valor zero antes da primeira operação. São contadores operacionais por processo,
reiniciados com a JVM; não são auditoria persistente. Nenhum armazenamento novo.
Uma queda entre commit e callback pode perder incremento operacional.

O consumidor publica os eventos internos somente quando `INSERT ... ON CONFLICT
DO NOTHING` inseriu uma linha nova; isso preserva idempotência por id e sequência.
Não há incremento na chegada ao controller, no 202, em consulta, notificação SSE,
reprocessamento descartado ou rollback. O ack do consumidor vem depois do commit.

O 202 continua dependendo da confirmação do broker. Uma publicação recusada ou
sem confirmação não incrementa no recebimento. Se a confirmação se perder mas a
mensagem tiver chegado ao broker e for posteriormente consumida, o evento novo
conta **somente após sua persistência confirmada**, uma vez; o contrato permite
esse consumo e exige reenvio idempotente, não desfaz um evento já persistido.

Recusas contadas: corpo/DTO/identificadores inválidos (400), fonte/participação
proibida no domínio (403), conexão inexistente (404), conexão substituída/sessão
não iniciada (409), janela de ocorrência (422), sobrecarga (429), broker fora/sem
confirmação (503). Múltiplos eventos ou erros de campo não multiplicam o lote.
O interceptor observa somente o handler real `EventBatchController`, portanto
não conta 401/403/503 dos filtros JWT, outras rotas, erros 500 ou métodos sem handler.
Os códigos, motivos, `errors[]` e `Retry-After` originais são preservados.

## Limites de integração

| Dependência | Módulo e chamada real | Rotas afetadas |
| --- | --- | --- |
| Keycloak | `auth.security.oidc`: GET de JWKS por RestTemplate do Nimbus | Rotas Bearer `/api/**` quando a chave requerida não está no cache |
| MinIO | **Nenhuma chamada/cliente/SDK/presign implementado na API** | Nenhuma rota implementada depende de rede MinIO |
| Metadados de evidências/relatórios | Consultas JDBC/JPA pelos módulos donos | Não consultam MinIO |

Não há chamada administrativa ao Keycloak nem consulta remota por token com chave
em cache. A rota de conteúdo de evidência prevista no contrato não tem adapter
implementado; não foi inventada nesta tarefa. Não foram criados probes de MinIO,
acesso HEAD artificial, sucesso fictício ou alterações de estado dos arquivos.
Instância `minio` está registrada para métricas e teste de isolamento, mas sem
operações. CA-05 e a recuperação HTTP de armazenamento permanecem BLOCKED até
a integração real, conforme orientação do responsável em 07/12/2026.

## JWT, retries e circuitos

Instâncias `minio` e `keycloak` distintas, configuradas nos registries core.
Somente `keycloak` é usado no transporte existente. Composição efetiva:
`CircuitBreaker(Retry(HTTP GET JWKS))`. A janela conta **operações lógicas**:
se a terceira tentativa funciona, a operação é sucesso; se todas falham, uma
falha. Circuito aberto rejeita antes do Retry e não produz HTTP adicional.

| Propriedade Spring | Padrão | Variável de ambiente equivalente |
| --- | --- | --- |
| `argos.resilience.sliding-window-size` | 10, COUNT_BASED | `ARGOS_RESILIENCE_SLIDING_WINDOW_SIZE` |
| `argos.resilience.minimum-number-of-calls` | 5 | `ARGOS_RESILIENCE_MINIMUM_NUMBER_OF_CALLS` |
| `argos.resilience.failure-rate-threshold` | 50% | `ARGOS_RESILIENCE_FAILURE_RATE_THRESHOLD` |
| `argos.resilience.wait-duration-in-open-state` | PT10S | `ARGOS_RESILIENCE_WAIT_DURATION_IN_OPEN_STATE` |
| `argos.resilience.permitted-calls-in-half-open-state` | 2 | `ARGOS_RESILIENCE_PERMITTED_CALLS_IN_HALF_OPEN_STATE` |
| `argos.resilience.max-attempts` | 3 totais | `ARGOS_RESILIENCE_MAX_ATTEMPTS` |
| `argos.resilience.retry-wait-duration` | PT0.2S | `ARGOS_RESILIENCE_RETRY_WAIT_DURATION` |
| `argos.resilience.connect-timeout` | PT2S, positivo | `ARGOS_RESILIENCE_CONNECT_TIMEOUT` |
| `argos.resilience.read-timeout` | PT3S, positivo | `ARGOS_RESILIENCE_READ_TIMEOUT` |
| `argos.metrics.api-key` | vazio: nega acesso remoto | `ARGOS_METRICS_API_KEY` |
| `argos.metrics.allow-loopback` | false; true no local | `ARGOS_METRICS_ALLOW_LOOPBACK` |
| `spring.security.oauth2.resourceserver.jwt.issuer-uri` | obrigatório fora de local | `KEYCLOAK_ISSUER_URI` via placeholder existente |
| `spring.security.oauth2.resourceserver.jwt.jwk-set-uri` | vazio: issuer sem barra final + `/protocol/openid-connect/certs` | `KEYCLOAK_JWK_SET_URI` |

Os limites compartilhados acima são externalizados; os estados e estatísticas das
instâncias são independentes. Depois de 10 s aberto, a **próxima consulta necessária**
entra em half-open; duas operações bem-sucedidas fecham. Token com chave no cache
não faz chamada e não altera o circuito. Nenhum restart é necessário para recuperação.

Repetem-se somente falhas de I/O e HTTP 429/500/502/503/504 da consulta GET segura.
404/403/400 e demais erros permanentes não são repetidos nem abrem o circuito.
Erros de programação e de validação de token também não entram na janela de falhas.
Não há SDK MinIO/retries de SDK para multiplicar; o teste HTTP comprova três
requisições de JWKS para uma operação que esgota retries, sem duplicação pelo Nimbus.

Com defaults, o orçamento nominal é 3 × (2 s conectar + 3 s leitura) + 2 × 200 ms
= **15,4 s** por consulta, mais DNS/TLS/escalonamento e overhead de transporte.
É orçamento dos timeouts de conexão/leitura, não um deadline absoluto da requisição
inteira. Não há retry de toda a requisição HTTP da API, RabbitMQ ou escrita de negócio.

Issuer público confirmado: `https://argos.murlok.dev/auth/realms/argos`.
JWKS público: `https://argos.murlok.dev/auth/realms/argos/protocol/openid-connect/certs`.
São valores de **configuração do ambiente**, não constantes no código. Em produção
pode-se configurar explicitamente o endereço interno autorizado
`http://keycloak:8080/auth/realms/argos/protocol/openid-connect/certs`, mantendo o
issuer público. A infraestrutura deve escolher e fornecer a URI adequada.
Nunca é usada URI trazida por `jku`, `iss` ou outro campo de token não confiável.

Nimbus mantém cache padrão, seleção/rotação de chaves e validação de assinatura.
Continuam os validadores de issuer, exp/nbf, sub, `typ=Bearer` e
`azp ∈ {argos-client, argos-dashboard}`; audience permanece a pendência anterior
da SPEC-007. Papéis, matrícula e tokens da prova não mudaram. Não foi ampliada
a validade dos tokens da T55 nem o tempo do cache.

| Situação | HTTP |
| --- | --- |
| Token válido com chave disponível | Resposta normal, mesmo com Keycloak fora |
| Token inválido/expirado verificável localmente, ou token ausente | 401 |
| Usuário validado sem permissão | 403 |
| Consulta necessária de JWKS falha, inclusive circuito aberto | 503, ProblemDetail existente, sem WWW-Authenticate |

O fluxo existente `BearerTokenAuthenticationFilter` → `ProblemResponses`
(`AuthenticationFailureHandler`) → `HandlerExceptionResolver` →
`ApiExceptionHandler` trata o 503 antes do controller. Não é um advice isolado
tentando capturar exceção que escapou dos filtros. Nenhum token é aceito sem assinatura.

## Saúde

Global mantém seus indicadores existentes, incluindo banco; Rabbit já estava
desligado por decisão MQ-007, não foi desligado nesta tarefa. Não existiam indicadores
MinIO/Keycloak para ocultar. Liveness inclui somente `livenessState`;
readiness inclui `readinessState,db`. Falha parcial no JWKS não retira rotas
independentes de circulação. `/actuator/health/{liveness,readiness}` é público,
sem detalhes de dependências; o root passa a listar também os nomes dos dois grupos.
No profile de testes sem DataSource, readiness usa apenas `readinessState`.

## Métricas reais de resiliência

Binders registrados uma vez pelo Actuator, a partir dos dois registries:

- `resilience4j_circuitbreaker_state`: gauge por `name` e `state`;
- `resilience4j_circuitbreaker_calls_seconds_count`, `_sum`, `_max`: chamadas por `name` e `kind`;
- `resilience4j_circuitbreaker_not_permitted_calls_total`: rejeições de circuito;
- `resilience4j_circuitbreaker_buffered_calls`: janela por `kind`;
- `resilience4j_circuitbreaker_failure_rate` e `resilience4j_circuitbreaker_slow_call_rate`;
- `resilience4j_circuitbreaker_slow_calls`;
- `resilience4j_retry_calls_total`: operações de Retry por `name` e `kind`, incluindo sucesso após retry e esgotamento.

`name` tem valores `minio`/`keycloak`; `kind` e `state` vêm de conjuntos fechados
da biblioteca. Sem matrículas, UUIDs, e-mails, tokens ou caminhos de objetos como
labels. `failure_rate=-1` antes do mínimo de chamadas é comportamento da biblioteca.
Nenhuma métrica Resilience4j foi reimplementada manualmente. A instância MinIO
sem adapter permanece sem chamadas; isso não comprova integração com armazenamento.
