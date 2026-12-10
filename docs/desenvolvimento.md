# Guia de desenvolvimento da API

Detalhes para rodar, configurar e testar a API do ARGOS. A visão geral e o passo a passo de
primeira execução estão no [README](../README.md). Requisitos, decisões e contratos comuns estão em
[argos-infra/docs/project](https://github.com/Argos-Exam-Monitor-System/argos-infra/tree/develop/docs/project),
que prevalece sobre este guia.

## Sumário

- [Perfis](#perfis)
- [Variáveis de ambiente](#variáveis-de-ambiente)
- [Contrato da API (Swagger)](#contrato-da-api-swagger)
- [Segurança](#segurança)
- [Integrações](#integrações)
- [Rotinas agendadas](#rotinas-agendadas)
- [Testes e qualidade](#testes-e-qualidade)
- [Imagem Docker](#imagem-docker)
- [Módulos e migrations](#módulos-e-migrations)
- [Limitações conhecidas](#limitações-conhecidas)

## Perfis

| Perfil | Uso | O que muda |
| --- | --- | --- |
| padrão (nenhum) | Produção, pelo Compose do `argos-infra` | Datasource por `SPRING_DATASOURCE_*`; `KEYCLOAK_ISSUER_URI`, `ARGOS_SIGNING_KEY` e `ARGOS_HMAC_SECRET` obrigatórias (a API não sobe sem elas); springdoc desligado; scrape do Prometheus só com `ARGOS_METRICS_API_KEY`. |
| `local` | Desenvolvimento na máquina | Escuta em `127.0.0.1:8080`; datasource por `DB_*`; emissor padrão `http://localhost:8081/realms/argos-dev`; Swagger ligado; chave de assinatura e segredo HMAC efêmeros quando faltam; scrape por loopback. |
| `test` | Testes automatizados | Loopback e porta aleatória; sem datasource, Flyway, registro de publicações nem RabbitMQ (os testes de integração recebem os seus pelo Testcontainers); emissor inalcançável; rotinas agendadas desligadas e chaves efêmeras. |

`application.yml` guarda o que é comum: descoberta explícita dos módulos do Modulith, registro de
publicações, Flyway, Actuator mínimo (`health` e `prometheus`), Resilience4j e os limites
`argos.*` de cada módulo. Nenhum perfil contém credenciais reais.

## Variáveis de ambiente

O [`.env.example`](../.env.example) traz só as `DB_*`, as únicas obrigatórias no perfil `local`. Para
usar eventos, relatórios ou downloads, acrescente no `.env` as variáveis da tabela abaixo. Copie para `.env` (ignorado pelo Git) e exporte com `set -a; source .env; set +a`.

| Variável | Obrigatória | Uso |
| --- | --- | --- |
| `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD` | No `local` | Datasource do perfil `local`. Fora dele, use `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME` e `SPRING_DATASOURCE_PASSWORD`. |
| `KEYCLOAK_ISSUER_URI` | Fora do `local` | Emissor dos access tokens. Deve ser igual ao `iss` do token. |
| `KEYCLOAK_JWK_SET_URI` | Não | Endereço do JWKS do Keycloak; vazio usa o endpoint de certs do realm do emissor. |
| `ARGOS_SIGNING_KEY` | Fora do `local`/`test` | Chave privada EC P-256 em PEM PKCS#8 que assina o token da prova e a blacklist ([ADR 0006](adr/0006-token-da-prova.md)). |
| `ARGOS_HMAC_SECRET` | Fora do `local`/`test` | Segredo em base64 (32 bytes ou mais) do qual derivam as chaves HMAC dos clientes. |
| `RABBITMQ_HOST`, `RABBITMQ_PORT` | Não (`127.0.0.1`, `5672`) | Broker do `argos-infra`. |
| `RABBITMQ_API_USER`, `RABBITMQ_API_PASSWORD` | Para eventos e relatórios | Usuário da API criado pelo `provision.sh` do `argos-infra`, sem permissão de `configure`. |
| `MINIO_ENDPOINT` | Para downloads | API S3 do MinIO, por exemplo `http://127.0.0.1:9000`. |
| `MINIO_API_ACCESS_KEY`, `MINIO_API_SECRET_KEY` | Para downloads | Usuário só de leitura da API (política `argos-api-read`). |
| `MINIO_EVIDENCE_BUCKET`, `MINIO_REPORTS_BUCKET` | Não (`argos-evidence`, `argos-relatorios`) | Buckets das evidências e dos PDFs. |
| `ARGOS_REPORT_DATA_API_KEY` | Para o Serviço de Relatórios | Chave das rotas internas de dados (T51). |
| `ARGOS_REPORT_RESERVATION_API_KEY` | Para o Serviço de Relatórios | Chave das rotas internas de reserva (T48), diferente da anterior. |
| `ARGOS_METRICS_API_KEY` | Fora do `local` | Chave do scrape de `/actuator/prometheus`. |

Gere a chave de assinatura com `openssl genpkey -algorithm EC -pkeyopt ec_paramgen_curve:P-256` e o
segredo HMAC com `openssl rand -base64 32`. Nunca versione chaves, senhas ou tokens, nem os coloque
em issue, log ou documentação. Qualquer propriedade do Spring também pode ser trocada por argumento
(`--argos.retention.enabled=false`) ou variável de ambiente.

## Contrato da API (Swagger)

O contrato v1 ([SPEC-006](specs/006-contrato-da-api-no-swagger.md)) é code-first: os
controllers e DTOs geram o OpenAPI pelo springdoc. Todas as rotas ficam sob `/api/v1`, em inglês,
com JSON em snake_case e erros em ProblemDetail.

| O quê | Onde |
| --- | --- |
| Swagger UI (só no perfil `local`) | `http://127.0.0.1:8080/swagger-ui/index.html` |
| OpenAPI em JSON (só no perfil `local`) | `http://127.0.0.1:8080/v3/api-docs` |
| Cópia versionada para o cliente e a dashboard | [docs/openapi/openapi.json](openapi/openapi.json) |
| Mensagens das filas | [docs/contracts/messaging.md](contracts/messaging.md) |
| Eventos entre módulos | [docs/contracts/application-events.md](contracts/application-events.md) |

Fora do perfil `local` o springdoc fica desligado. O `OpenApiDocumentTest` falha se o JSON gerado
divergir da cópia versionada. Depois de uma mudança aprovada no contrato, regenere a cópia e revise
o diff:

```bash
./mvnw -pl application -am test -Dtest=OpenApiDocumentTest \
  -Dsurefire.failIfNoSpecifiedTests=false -Dargos.openapi.update=true
```

## Segurança

A política completa está na [SPEC-007](specs/007-seguranca-jwt-papeis-e-erros.md).

- `/api/**` exige o access token do Keycloak em `Authorization: Bearer`. A API confere emissor,
  assinatura, validade, `sub`, `typ = Bearer` e o client que pediu o token (`azp` igual a
  `argos-dashboard` ou `argos-client`). Os papéis `professor`, `coordenador` e `participante` vêm de
  `realm_access.roles`.
- O professor opera só as próprias sessões. O coordenador acumula as funções de professor e consulta
  todas as sessões, mas não conduz a de outro professor. O dono da sessão vem da porta
  `SessionOwnerLookup` (`auth :: api`), e cada operação tem uma regra na matriz da seção 7.5 da spec.
- As rotas internas `/api/v1/internal/**` do Serviço de Relatórios usam `X-API-Key` e ignoram o JWT
  ([ADR 0005](adr/0005-api-key-do-servico-de-relatorios.md)); as que não têm chave respondem
  `403`.
- `GET /.well-known/jwks.json` é público e publica a chave do token da prova. `/actuator/health` é
  anônimo; `/actuator/prometheus` exige chave fora do perfil `local`. O resto fora de `/api/**` é
  negado com `403`.
- Erros em ProblemDetail: `401` com `WWW-Authenticate`, `403`, `400` e `422` com `errors[]`, `404`,
  `409`, `500` sem detalhes internos e `503` quando uma dependência não responde.

A API sobe com o Keycloak fora do ar: não faz discovery e só consulta o JWKS quando precisa de uma
chave, com Retry e Circuit Breaker. O `iss` do token segue o endereço usado no login: no
desenvolvimento, faça o login por `localhost`, não por `127.0.0.1`, ou ajuste `KEYCLOAK_ISSUER_URI`
para o mesmo valor. O realm não permite login por senha direto na API; o token vem do login da
dashboard ou do cliente. Não há formulário de login, HTTP Basic nem usuário gerado.

## Integrações

### RabbitMQ

A topologia (exchanges, filas, DLQs e bindings) vem do `rabbitmq/definitions.json` do
`argos-infra`; a API não declara filas, só as confere (`INF-I5`).

| Fila | Papel da API | Desde |
| --- | --- | --- |
| `api.eventos.processar` | Publica o lote de eventos aceito com `202` e o consome | T20 ([SPEC-015](specs/015-eventos-recepcao-fila-e-alertas.md)) |
| `api.evidencias.recebidas` | Consome o aviso do Serviço de Evidências | T23 ([SPEC-015 da T23](specs/015-modulo-evidence.md)) |
| `api.relatorios.gerar` | Publica o pedido de relatório pelo registro de publicações | T27 ([SPEC-022](specs/022-relatorios-na-api.md)) |
| `api.relatorios.concluidos` | Consome o andamento do relatório | T27 |

Com o broker fora, a API responde normalmente: o lote de eventos recebe `503` com `Retry-After`, o
pedido de relatório continua `202` e é reenviado quando o broker volta, e os consumidores reconectam
sozinhos. As esperas e os limites ficam em `argos.monitoring.*` e `argos.reports.*`.

### MinIO

A API só lê do MinIO, com o usuário de leitura: o PDF em `GET /api/v1/reports/{id}/download` e o
JPEG em `GET /api/v1/evidence/{id}/content`, conferindo tamanho e hash antes de devolver. Sem
endpoint ou credenciais, só esses downloads respondem `503`. Quem grava são o Serviço de Evidências e o
Serviço de Relatórios; o cliente nunca acessa o MinIO nem o RabbitMQ.

### Serviço de Evidências e Serviço de Relatórios

- O cliente envia os prints ao Serviço de Evidências com o token da prova que recebe no heartbeat
  ([ADR 0006](adr/0006-token-da-prova.md)). A API reconcilia o evento `PrintRegistrado` com o
  aviso de `api.evidencias.recebidas`; o [roteiro da T23](testing/015-insomnia.md) mostra o
  fluxo com o serviço real.
- O Serviço de Relatórios consome `api.relatorios.gerar`, busca os dados nas rotas internas e reserva
  a geração por `report_id` ([contrato da reserva](specs/reserva-geracao-relatorio.md)).

### Observabilidade

O Actuator expõe só `health` e `prometheus`, sem detalhes de componentes. Métricas, circuitos e o
scrape estão em [docs/observability.md](observability.md) e no
[roteiro da T35](testing/020-insomnia.md).

## Rotinas agendadas

Duas rotinas rodam na API ([SPEC-019](specs/019-rotinas-agendadas.md)):

- **Conferência de evidências pendentes.** A partir de 10 min depois do fim efetivo da sessão,
  verifica no MinIO o JPEG das evidências pendentes. A ausência comprovada vira `not_received`;
  falha técnica ou prova inconclusiva deixam a pendência para a próxima rodada.
- **Expurgo diário.** Remove, em transações curtas, os grupos relacionais com mais de 180 dias. Os
  eventos ainda protegidos pela decisão de reentrega e as publicações incompletas ficam. Os objetos
  do MinIO expiram pelo lifecycle do `argos-infra` (T08).

| Propriedade | Padrão |
| --- | --- |
| `argos.evidence.pending-check.enabled` | `true` |
| `argos.evidence.pending-check.interval` / `retry-delay` | `PT30S` / `PT60S` |
| `argos.evidence.pending-check.batch-size` / `run-budget` | `50` / `PT20S` |
| `argos.retention.enabled` | `true` |
| `argos.retention.schedule` / `zone` | `03:00` / `America/Fortaleza` |
| `argos.retention.batch-size` / `max-batches` / `run-budget` | `500` / `10` / `PT60S` |

O perfil `test` desliga as duas. A homologação manual está em
[docs/testing/019-insomnia.md](testing/019-insomnia.md).

## Testes e qualidade

```bash
./mvnw spotless:apply        # formata o Java; revise o diff antes de manter
./mvnw spotless:check        # só verifica a formatação
./mvnw -pl application -am test
./mvnw clean verify          # validação completa: estilo, compilação, testes, cobertura e SpotBugs
./mvnw -B test-compile org.pitest:pitest-maven:mutationCoverage   # teste de mutação
```

Os testes de integração usam Testcontainers e precisam do Docker. Nenhum comando ignora testes; não
desligue validações para fazer o build passar.

### O que roda no `clean verify`

| Etapa | O que faz |
| --- | --- |
| Spotless e Checkstyle (`validate`) | Google Java Format, imports, nomes, chaves e modificadores; reprovam o build. |
| Testes (Surefire) | Unidade e integração, todos no módulo `application`. Relatórios em `application/target/surefire-reports/`. |
| JaCoCo (`verify`) | Cobertura agregada de todos os módulos em `application/target/site/jacoco-aggregate/index.html`, sem mínimo. |
| SpotBugs (`verify`) | `effort=Max`, `threshold=Low`, zero violações aceitas, só sobre o código de produção. |

### Tipos de teste

| Tipo | Exemplos |
| --- | --- |
| Arquitetura | `ApplicationModulesTest`: `ApplicationModules.verify()` e a matriz de [dependencies.md](architecture/dependencies.md). |
| Contrato | `OpenApiDocumentTest` (JSON versionado), `ContractNamingTest` e `ContractValidationTest` (snake_case e `@Valid`), `ContractCollectionSnapshotsTest`. |
| Segurança | `ApiAuthorizationMatrixTest` percorre todas as operações do `openapi.json` com tokens inválidos e cada papel, usando um emissor OIDC falso (`FakeIssuer`); `SessionOwnershipFailClosedTest`, `IdentityProviderUnavailableTest`, `SigningSecretsRequiredTest`, `OutsideLocalProfileTest`. |
| Domínio (unidade) | `SessionTest`, `ParticipationTest`, `PresenceTest`, `BlacklistTest`, `EventChainHmacTest`, `EventHmacVectorTest` (vetor HMAC comum ao cliente), `ReportTest`, entre outros. |
| Integração por módulo | `*IntegrationTest` com PostgreSQL, RabbitMQ e, nos relatórios e evidências, MinIO reais, servidor HTTP em porta aleatória e o emissor falso. Cada classe cita os casos do Plano de Testes (CT, MQ, EVD, RPT, DER, NFR, TRN) da sua spec. |
| Migrations | `PostgreSQLMigrationIntegrationTest` e `PostgreSQLDerConstraintsTest` aplicam as migrations e conferem as restrições do DER. |

O PostgreSQL e o RabbitMQ dos testes são compartilhados pela JVM (`support/TestDatabase` e
`support/TestBroker`): cada classe recebe um banco ou vhost novo, apagado no fim. O MinIO é
construído a partir de uma cópia do `minio/Dockerfile` do `argos-infra`, e o primeiro build leva
alguns minutos.

### Teste de mutação

O PIT ([SPEC-024](specs/024-teste-de-mutacao-pit.md)) muta as classes de `sessions`,
`participation`, `monitoring` e `evidence` e roda só os testes de unidade; os que sobem Spring ou
contêiner ficam em `pit.excludedTestClasses`, e uma classe nova desse tipo deve se chamar
`*IntegrationTest` ou entrar nessa lista. O `test-compile` precisa estar na mesma invocação. O
relatório fica em `application/target/pit-reports/` e o resumo para a T42 em
[docs/quality/mutation](quality/mutation/). Não há mínimo de *mutation score*.

| Propriedade | Padrão | Uso |
| --- | --- | --- |
| `pit.targetClasses` | os quatro módulos de negócio | Restringir, por exemplo `-Dpit.targetClasses='br.edu.argos.sessions.domain.*'` |
| `pit.excludedTestClasses` | classes com Spring ou contêiner | `br.edu.argos.Nenhum` mede também com integração (leva horas) |
| `pit.threads` | `2` | Processos em paralelo |
| `pit.timeoutConstant` | `3000` (ms) | Com integração, use `120000` |

### CI

O workflow [CI](../.github/workflows/ci.yml) roda `./mvnw -B clean verify` em push e pull request, com
Java 21 e cache do Maven, publica a cobertura no artefato **jacoco-coverage-report** (mesmo depois de
uma falha) e roda o PIT, publicado em **pit-mutation-report** (**Actions → CI → execução →
Artifacts**). O workflow [Docker](../.github/workflows/docker.yml) constrói a imagem. O procedimento que
comprova que o SpotBugs reprova o build está em
[docs/quality/spotbugs-teste-negativo.md](quality/spotbugs-teste-negativo.md).

### Testes manuais

Os roteiros do Insomnia e os registros de validação de cada tarefa ficam em
[docs/testing](testing/). Use só dados sintéticos.

## Imagem Docker

O [Dockerfile](../Dockerfile) é multi-stage: compila o JAR com o Wrapper e gera uma imagem JRE 21 em
camadas, com usuário sem privilégio. O Compose de produção do `argos-infra` constrói a imagem pela
tag do deploy; o workflow [Docker](../.github/workflows/docker.yml) confere o build em cada PR.

```bash
docker build -t argos-api:local .
```

## Módulos e migrations

O POM raiz é pai e agregador (`packaging=pom`) de dez projetos. Só `application` gera o JAR
executável; os nove módulos funcionais são JARs comuns no mesmo processo.

| Projeto | Responsabilidade |
| --- | --- |
| `application` | Bootstrap `br.edu.argos.ArgosApplication`, composição, cadeias de segurança HTTP, tratamento de erros, OpenAPI, perfis, migrations, rotina de retenção e todos os testes. |
| `auth` | Validação do token do Keycloak, usuário atual e papéis, dono da sessão (`SessionOwnerLookup`), chave ES256 da API, token da prova e JWKS. |
| `presets` | Catálogo de itens de blacklist e presets compartilhados, com cópia ao editar o preset de outro autor e exclusão lógica (T12, [SPEC-010](specs/010-catalogo-e-presets.md)). |
| `sessions` | Ciclo de vida da sessão, código de ingresso, horário-limite, versões da blacklist (T13, [SPEC-011](specs/011-sessoes-ciclo-de-vida.md)), histórico e visão da coordenação (T28, [SPEC-023](specs/023-historico-e-coordenacao.md)). |
| `participation` | Ingresso, aprovação, recusa, ingresso tardio e saída (T14, [SPEC-013](specs/013-participacao-ingresso.md)); heartbeat, chave HMAC e presença (T15, [SPEC-014](specs/014-heartbeat-blacklist-assinada-e-token-da-prova.md)); troca de computador e conexão simultânea (T54, [SPEC-028](specs/028-troca-de-computador-reconexao-e-conexao-simultanea.md)). |
| `monitoring` | Lote de eventos do cliente, fila `api.eventos.processar`, gravação idempotente, cadeia de HMAC, reaplicação da blacklist, eventos do servidor e alertas (T20, [SPEC-015](specs/015-eventos-recepcao-fila-e-alertas.md)). Era `events` até a T20. |
| `evidence` | Evidência pendente, reconciliação com o Serviço de Evidências, conferência das pendentes e download do JPEG (T23, [SPEC-015 da T23](specs/015-modulo-evidence.md)). |
| `realtime` | Stream SSE por sessão, consulta de eventos e alerta analisado (T21, [SPEC-018](specs/018-sse-por-sessao-e-alerta-analisado.md)). |
| `reports` | Rotas internas de dados (T51, [SPEC-016](specs/016-rotas-internas-dados-relatorio.md)); pedido, situação, reserva e download dos relatórios (T27, [SPEC-022](specs/022-relatorios-na-api.md)). |
| `audit` | Ouvintes transacionais, tabela `auditoria` e `GET /api/v1/audit` do coordenador (T52, [SPEC-027](specs/027-modulo-auditoria.md)). |

Cada módulo expõe só `<modulo>.api`, marcado com `@NamedInterface("api")`; o pacote raiz tem
`@ApplicationModule` fechado com `allowedDependencies` limitado a `outroModulo :: api`. Consultas
entre módulos são chamadas a essa `api`, efeitos colaterais são eventos do Modulith e cada módulo é
dono das próprias tabelas ([ADR 0003](adr/0003-comunicacao-entre-modulos.md)). Dentro de um
módulo, as camadas que têm uso real ficam em `usecases`, `domain`, `ports`, `http`, `persistence`,
`events` e `config`. A convenção completa está em
[modules.md](architecture/modules.md) e a matriz de dependências em
[dependencies.md](architecture/dependencies.md).

As migrations ficam em `application/src/main/resources/db/migration/`, no formato
`V<versão>__<descrição>.sql`. Uma migration aplicada não é alterada: a mudança entra numa nova.

## Limitações conhecidas

- A audience do access token ainda não é verificada (pendência da SPEC-007), e a federação com o
  SUAP é da T33.
- A API não configura CORS: o Dashboard a chama pela mesma origem (Nginx na produção, proxy do Vite
  no desenvolvimento).
- O stream SSE fica em memória e vale para uma instância da API (`INF-I1`,
  [ADR 0004](adr/0004-sse-com-sseemitter.md)).
- As publicações concluídas do registro de eventos não são apagadas
  ([ADR 0003](adr/0003-comunicacao-entre-modulos.md)).
- O texto do aviso de monitoramento ainda é provisório (`0312-aviso`).
