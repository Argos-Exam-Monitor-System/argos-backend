# ARGOS Backend

Fundação do backend central do ARGOS, sistema de apoio ao monitoramento de sessões de avaliação presenciais em computadores. O backend será responsável por identidade institucional, sessões, participações, eventos, evidências e atualizações da dashboard.

A fonte de verdade do projeto (escopo, requisitos, registro de decisões, contratos comuns, arquitetura, modelo de dados e testes) está em [argos-infra/docs/project](https://github.com/Argos-Exam-Monitor-System/argos-infra/tree/develop/docs/project) e vale sobre qualquer documento deste repositório, issue ou cópia no Drive (`0312-Q15`, `0312-Q17`). Os documentos daqui descrevem o estado do código; em conflito, vale o `docs/project`.

Esta entrega contém infraestrutura de aplicação e limites arquiteturais verificáveis. Os módulos de negócio ainda não implementam funcionalidades. A coleta de eventos e a captura de tela pertencem ao cliente nativo. O monitoramento só poderá ocorrer em uma sessão iniciada e autorizada; eventos e evidências não constituem, automaticamente, comprovação de fraude.

## Stack e escolha de versões

| Tecnologia | Versão/configuração |
| --- | --- |
| Java | 21 LTS (`--release 21`; build exige JDK 21) |
| Maven | 3.9.11, via Wrapper oficial Apache |
| Maven Wrapper | 3.3.4, distribuição `only-script` |
| Spring Boot | 4.1.2 |
| Spring Modulith | 2.1.2 |
| Spring MVC, Validation, Security e Actuator | Gerenciados pelo parent Spring Boot |
| Spring Data JPA | 4.1.2, gerenciado pelo parent Spring Boot |
| PostgreSQL JDBC e Flyway | Gerenciados pelo parent Spring Boot |
| Testcontainers PostgreSQL | Gerenciado pelo BOM do Spring Boot |
| JUnit Jupiter | 6.0.3, gerenciado pelo Spring Boot |
| Spotless / Google Java Format | 2.46.1 / 1.25.2 |
| Maven Checkstyle Plugin / Checkstyle | 3.6.0 / 10.21.4 |
| Maven Enforcer Plugin | 3.5.0 |
| JaCoCo Maven Plugin | 0.8.16 |
| SpotBugs Maven Plugin / motor SpotBugs | 4.10.5.0 / 4.10.5 |
| PIT (pitest-maven) / plugin JUnit 5 | 1.30.2 / 1.2.3 |

A migração para Boot 4.1.2 e Modulith 2.1.2 adota JUnit 6 e Spring Data JPA, mantendo Java 21 e as fronteiras modulares. O starter MVC e o starter Flyway foram ajustados à modularização do Boot 4; a geração automática de schema está desativada. Detalhes e consequências estão na [ADR 0002](docs/adr/0002-spring-boot-4-jpa.md).

Fontes oficiais consultadas:

- [Metadados Maven do Spring Boot](https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot/maven-metadata.xml) e [do Spring Modulith](https://repo.maven.apache.org/maven2/org/springframework/modulith/spring-modulith-bom/maven-metadata.xml).
- [POM do Modulith 2.1.2](https://repo.maven.apache.org/maven2/org/springframework/modulith/spring-modulith-core/2.1.2/spring-modulith-core-2.1.2.pom) e [do Modulith 1.4.13](https://repo.maven.apache.org/maven2/org/springframework/modulith/spring-modulith-core/1.4.13/spring-modulith-core-1.4.13.pom).
- [Guia de migração do Boot 4](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide) e [requisito de JUnit do Spring Framework 7](https://docs.spring.io/spring-framework/reference/testing/testcontext-framework/support-classes.html).
- [Fundamentos do Modulith](https://docs.spring.io/spring-modulith/reference/fundamentals.html), [verificação oficial](https://docs.spring.io/spring-modulith/reference/verification.html) e [Maven Wrapper](https://maven.apache.org/wrapper/).

## Pré-requisitos

- JDK 21 e `JAVA_HOME` apontando para ele.
- Linux/macOS: shell POSIX, `curl` ou `wget` e `unzip` para o primeiro download do Wrapper. Windows: PowerShell e `mvnw.cmd`.
- Acesso ao Maven Central na primeira execução para obter o Maven e as dependências. Os downloads ficam no cache Maven do usuário.
- O repositório [`argos-infra`](../argos-infra) iniciado para executar a aplicação com o profile `local`.
- Docker Engine para os testes de integração com PostgreSQL e RabbitMQ (Testcontainers).

Não é necessário instalar Maven globalmente. O Enforcer aceita Maven 3.9.x e impede builds com outro major de Java/Maven.

## Compilar e executar localmente

Inicie primeiro o PostgreSQL do `argos-infra`:

```bash
cd ../argos-infra
cp .env.example .env
docker compose up -d
cd ../argos-backend
```

Exporte as mesmas credenciais configuradas no `.env` da infraestrutura. A senha não tem valor de
fallback e nunca deve ser versionada:

```bash
set -a
source ../argos-infra/.env
set +a

export DB_HOST=127.0.0.1
export DB_PORT="$POSTGRES_PORT"
export DB_NAME="$POSTGRES_DB"
export DB_USERNAME="$POSTGRES_USER"
export DB_PASSWORD="$POSTGRES_PASSWORD"
```

O `source` também exporta `RABBITMQ_PORT`, `RABBITMQ_API_USER` e `RABBITMQ_API_PASSWORD`, que a API
usa para o lote de eventos (veja [RabbitMQ](#rabbitmq)).

Execute os comandos na raiz do projeto:

```bash
./mvnw clean package
java -jar application/target/application-0.0.1-SNAPSHOT.jar --spring.profiles.active=local
```

O profile `local` escuta em `127.0.0.1:8080`. A porta `8081` é usada pelo Keycloak da infraestrutura local; para alterar a porta do backend, escolha outra livre, por exemplo `--server.port=8082`. Encerre com `Ctrl+C`.

```bash
curl -i http://127.0.0.1:8080/actuator/health
```

Resposta saudável: HTTP 200, `status=UP` e grupos `liveness`/`readiness`. O Actuator expõe
somente `health` e `prometheus`; detalhes e componentes ficam ocultos. O scrape exige chave
própria em produção e permite loopback no profile local. Veja [métricas e resiliência](docs/observability.md)
e o [roteiro do Insomnia da T35](docs/testing/020-insomnia.md).

Os profiles são:

- `application.yml`: nome, descoberta explícita dos módulos, configuração compartilhada do Flyway, exposição mínima do Actuator, as variáveis `ARGOS_SIGNING_KEY` e `ARGOS_HMAC_SECRET`, a conexão com o RabbitMQ e os limites do lote de eventos (`argos.monitoring.*`).
- `application-local.yml`: endereço/porta de desenvolvimento, datasource PostgreSQL construído a partir de `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME` e `DB_PASSWORD`, springdoc ligado para o Swagger e chave e segredo efêmeros permitidos.
- `application-test.yml`: endereço de loopback, porta aleatória, banner desativado e exclusão do datasource e do RabbitMQ para os testes que não precisam de infraestrutura. O teste de migração configura seu PostgreSQL isolado dinamicamente.

Nenhum profile contém credenciais reais. O Flyway executa automaticamente as migrations no profile
local e no contexto de integração que recebe um datasource. As migrations ficam em
`application/src/main/resources/db/migration/` e seguem `V<versão>__<descrição>.sql`; migrations
já aplicadas não devem ser alteradas.

## Rotinas agendadas (T29)

A conferência usa o fim efetivo da sessão. A partir de dez minutos após o
encerramento, verifica o JPEG das evidências pendentes com a credencial de
leitura da API. Uma ausência comprovada vira `not_received`. Falha técnica,
falta de autorização ou prova inconclusiva deixam a pendência para nova busca.
Avisos AMQP processados após o encerramento acionam a verificação do JPEG
já na próxima rodada. A classificação usa a conclusão do multipart. A
correção de `not_received` exige um aviso genuíno da T22 e prova válida da
gravação no prazo.

O expurgo diário usa o relógio da aplicação e corte estrito de 180 dias. Remove
grupos relacionais elegíveis em transações curtas. Eventos da T20 e evidências
vinculadas continuam protegidos pela decisão de reentrega da SPEC. O lifecycle
da T08 cuida dos objetos. Se o JPEG expirar e o registro continuar protegido,
o histórico conserva o estado recebido e o download responde HTTP 500,
sem devolver a imagem. Relatórios em curso ou sem data de conclusão confiável
aparecem no diagnóstico de retenção.

| Propriedade | Padrão |
| --- | --- |
| `argos.evidence.pending-check.enabled` | `true` |
| `argos.evidence.pending-check.interval` | `PT30S` |
| `argos.evidence.pending-check.retry-delay` | `PT60S` |
| `argos.evidence.pending-check.batch-size` | `50` |
| `argos.evidence.pending-check.run-budget` | `PT20S` |
| `argos.retention.enabled` | `true` |
| `argos.retention.schedule` | `03:00` |
| `argos.retention.zone` | `America/Fortaleza` |
| `argos.retention.batch-size` | `500` candidatos raiz |
| `argos.retention.max-batches` | `10` por janela e instância |
| `argos.retention.run-budget` | `PT60S` |

Sobrescreva pelo ambiente Spring Boot ou pelos argumentos da aplicação. Por
exemplo, `--argos.retention.enabled=false` desliga o expurgo na instância
local. Os orçamentos impedem iniciar novo trabalho após o limite. A operação
que já começou termina segundo os timeouts configurados. O profile `test`
desliga os dois disparos. Veja a [SPEC-019](docs/specs/019-rotinas-agendadas.md)
e a [homologação no Insomnia](docs/testing/019-insomnia.md).

## Contrato da API (Swagger)

O contrato v1 da API ([SPEC-006](docs/specs/006-contrato-da-api-no-swagger.md)) fica no Swagger UI
somente no profile `local`: `http://127.0.0.1:8080/swagger-ui/index.html`. O documento em JSON
fica em `http://127.0.0.1:8080/v3/api-docs`, e uma cópia versionada para o cliente e a dashboard
fica em [docs/openapi/openapi.json](docs/openapi/openapi.json). As mensagens das filas estão em
[docs/contracts/messaging.md](docs/contracts/messaging.md).

As rotas respondem exemplos fixos, e os controllers de exemplo só existem nos profiles `local` e
`test`. Fora deles, uma rota ainda não implementada responde 404. O acesso por papel e por dono da sessão segue a
[SPEC-007](docs/specs/007-seguranca-jwt-papeis-e-erros.md) (seção abaixo).
Fora do profile `local`, o springdoc fica desligado e a documentação não é exposta. Depois de
uma mudança aprovada no contrato, regenere o JSON versionado e revise o diff:

```bash
./mvnw -pl application -am test -Dtest=OpenApiDocumentTest \
  -Dsurefire.failIfNoSpecifiedTests=false -Dargos.openapi.update=true
```

## Segurança

A política está na [SPEC-007](docs/specs/007-seguranca-jwt-papeis-e-erros.md):

- `/api/**` exige o access token do Keycloak no header `Authorization: Bearer`. A API confere o
  emissor, a assinatura, a validade, a presença de `sub`, `typ = Bearer` e o client que pediu o
  token (`azp` igual a `argos-dashboard` ou `argos-client`). A audience ainda não é
  verificada (pendência registrada na spec). Os papéis `professor`, `coordenador` e `participante`
  vêm de `realm_access.roles`; o coordenador tem também as funções do professor.
- Cada operação tem uma regra na matriz da seção 7.5 da spec. Nas rotas de uma sessão, o dono é
  informado pela porta `SessionOwnerLookup` (`auth :: api`). Enquanto nenhum módulo a implementar,
  essas rotas respondem 403 a todos.
- Os dois GETs `report-data` da [T51](docs/specs/016-rotas-internas-dados-relatorio.md)
  usam `X-API-Key` com `ARGOS_REPORT_DATA_API_KEY` e ignoram o JWT.
  Distribua o segredo externamente ao Report em `REPORT_API_KEY`.
  As demais rotas de `/api/v1/internal/**`, fora as da reserva de geração da T48, continuam
  fechadas (403), com ou sem token. `GET /.well-known/jwks.json` é público desde a T15 e não lê o
  header `Authorization`; o resto de `/.well-known/**` continua fechado.
- `/actuator/health` é anônimo. Com o springdoc ligado (somente no profile `local`), `GET` em
  `/v3/api-docs/**` e `/swagger-ui/**` também. O restante fora de `/api/**` é negado com 403.
- Os erros seguem o ProblemDetail publicado: 401 com `WWW-Authenticate`, 403, 400 e 422 com
  `errors[]`, 404, 409, 500 sem detalhes internos e 503 quando o Keycloak não responde.

O emissor vem de `KEYCLOAK_ISSUER_URI`. No profile `local`, o padrão é
`http://localhost:8081/realms/argos-dev` (Keycloak do `argos-infra`). Fora dele a variável é
obrigatória, e a aplicação não sobe sem ela. A API sobe com o Keycloak fora do ar: não faz
discovery e só consulta o JWKS configurado quando precisa de uma chave. `KEYCLOAK_JWK_SET_URI`
permite configurar esse endereço; vazio usa o endpoint de certs do realm do emissor. A validação
do issuer permanece obrigatória. O transporte tem Retry/Circuit Breaker e o cache padrão é preservado. O `iss` do token segue o endereço usado no login. Faça o login da
dashboard por `localhost`, e não por `127.0.0.1`: um token emitido para
`http://127.0.0.1:8081/realms/argos-dev` é recusado com 401 pela configuração padrão. Se precisar
usar outro endereço, ajuste `KEYCLOAK_ISSUER_URI` para o mesmo valor do `iss`.

O realm não permite login por senha direto na API (Direct Access Grants desligado): o token vem do
login da dashboard ou do cliente. Não registre tokens em logs, issues ou documentação. CORS ainda
não está configurado, então a dashboard no navegador ainda não consegue chamar a API diretamente.

Não há formulário de login, HTTP Basic nem usuário gerado automaticamente. A federação com o SUAP é
da T33.

### Chave de assinatura e segredo HMAC

Desde a T15 ([SPEC-014](docs/specs/014-heartbeat-blacklist-assinada-e-token-da-prova.md)), a API
assina a blacklist e o token da prova em ES256 e entrega ao cliente chaves HMAC derivadas de um
segredo. Fora dos profiles `local` e `test`, as duas variáveis são obrigatórias, e a aplicação não
sobe sem elas:

- `ARGOS_SIGNING_KEY`: chave privada EC P-256 em PEM PKCS#8 com a chave pública embutida, como a
  gerada por `openssl genpkey -algorithm EC -pkeyopt ec_paramgen_curve:P-256`. A chave pública sai
  em `GET /.well-known/jwks.json`, com o `kid` igual ao thumbprint JWK (RFC 7638).
- `ARGOS_HMAC_SECRET`: segredo em base64 com pelo menos 32 bytes, por exemplo
  `openssl rand -base64 32`.

Nos profiles `local` e `test` (`argos.security.allow-ephemeral-secrets=true`), sem as variáveis a
API gera uma chave e um segredo efêmeros a cada subida e avisa no log, só com o `kid`. Assinaturas,
tokens e chaves entregues deixam de valer quando ela reinicia. Nunca versione a chave nem o
segredo, nem os coloque em `.env` compartilhado, issue ou documentação.

### RabbitMQ

Desde a T20 ([SPEC-015](docs/specs/015-eventos-recepcao-fila-e-alertas.md)), o lote de eventos
do cliente passa pela fila `api.eventos.processar` do RabbitMQ do `argos-infra`. A API não
declara exchanges, filas nem bindings: a topologia vem do `rabbitmq/definitions.json` e o usuário
da API do `rabbitmq/provision.sh`, sem permissão de `configure`.

| Variável | Padrão | Uso |
| --- | --- | --- |
| `RABBITMQ_HOST` | `127.0.0.1` | Endereço do broker. |
| `RABBITMQ_PORT` | `5672` | Porta AMQP. |
| `RABBITMQ_API_USER` | vazio | Usuário da API criado pelo `provision.sh`. |
| `RABBITMQ_API_PASSWORD` | vazio | Senha desse usuário; nunca versionada. |

Com o broker fora, a API sobe e responde normalmente; só o lote de eventos recebe `503` com
`Retry-After`, e o consumidor reconecta sozinho. O `health` não inclui o RabbitMQ. As esperas do
consumidor, os limites de publicação e o prazo das lacunas de sequência ficam em
`argos.monitoring.*` no `application.yml`.

Desde a T27 ([SPEC-022](docs/specs/022-relatorios-na-api.md)), a API também publica o pedido de
relatório em `api.relatorios.gerar` e consome `api.relatorios.concluidos`. Com o broker fora, o
`POST /sessions/{id}/reports` continua respondendo `202`: o pedido fica no registro de
publicações e é reenviado quando o broker volta. As esperas e o reenvio ficam em
`argos.reports.*`.

### MinIO

O download do relatório (`GET /api/v1/reports/{id}/download`) lê o PDF no bucket de relatórios
do MinIO do `argos-infra` com o usuário de leitura da API (política `argos-api-read`). Sem
endpoint ou credenciais, a API sobe e só o download responde `503` com `Retry-After`.

| Variável | Padrão | Uso |
| --- | --- | --- |
| `MINIO_ENDPOINT` | vazio | URL da API S3 do MinIO, por exemplo `http://127.0.0.1:9000`. |
| `MINIO_API_ACCESS_KEY` | vazio | Usuário de leitura da API no MinIO. |
| `MINIO_API_SECRET_KEY` | vazio | Senha desse usuário; nunca versionada. |
| `MINIO_REPORTS_BUCKET` | `argos-relatorios` | Bucket dos PDFs. |

### Evidências (T23)

O backend reconcilia `PrintRegistrado` com `api.evidencias.recebidas`.
A T22 publica `connection_id` da claim validada do token da prova. A API
recebe também a forma legada de cinco campos e mantém a primeira persistência
ao validar uma cópia enriquecida. Um recibo com origem verificada pode gerar
`evidence_event_missing` se o evento original continuar ausente após 10 min.
O download
`GET /api/v1/evidence/{id}/content` verifica o acesso do professor dono ou coordenador,
lê o JPEG do MinIO e confere tamanho e hash antes de devolver o conteúdo.

Para leitura, exporte `MINIO_ENDPOINT` (local: `http://127.0.0.1:9000`),
`MINIO_EVIDENCE_BUCKET` (padrão `argos-evidence`) e a identidade de leitura já
provisionada `MINIO_API_ACCESS_KEY` / `MINIO_API_SECRET_KEY`. As operações de
metadados continuam disponíveis durante falhas de leitura do MinIO. O [roteiro T23](docs/testing/015-insomnia.md)
explica o ambiente habitual, o processo real de Evidências e os testes no Insomnia.

## Build, testes e qualidade

```bash
./mvnw spotless:apply
./mvnw spotless:check
./mvnw clean verify
./mvnw clean package
```

No Windows, substitua `./mvnw` por `mvnw.cmd`. Os comandos não ignoram testes. `verify` executa Spotless, Checkstyle, compilação, testes, JaCoCo e SpotBugs; `package` executa as etapas até o empacotamento, sem as verificações da fase `verify`; apenas `application` passa pelo reempacotamento Spring Boot. As versões dos plugins padrão Maven vêm do parent Boot; versões adicionais são centralizadas no POM raiz.

O Spotless formata fontes Java de produção e testes com Google Java Format e remove imports não utilizados. O Checkstyle verifica regras simples de nomes, imports explícitos, chaves obrigatórias, modificadores, arquivos, statements e consistência de `equals`/`hashCode`. Ambos falham o build na fase `validate` se houver violações.

Testes em `application`:

- `ArgosApplicationTest`: contexto completo com profile `test`, Security e Bean Validation; ausência de usuário padrão; servidor HTTP real em porta aleatória; health saudável e headers de proteção; recusa de um endpoint real declarado apenas no teste; recusa de URLs ainda não implementadas e endpoints administrativos; 401 sem token em `/api/**`.
- `ApplicationModulesTest`: descoberta exata dos nove módulos no classpath do reactor, presença de `api`, verificação oficial `ApplicationModules.of(ArgosApplication.class).verify()` e proteção da matriz de dependências declarada nas anotações.
- `OpenApiDocumentTest`: com os profiles `local` e `test`, verifica o Swagger UI, compara `/v3/api-docs` com `docs/openapi/openapi.json`, confere as 35 operações da SPEC-006, os esquemas de segurança, os erros em ProblemDetail e snake_case.
- `ContractNamingTest`: confere snake_case nos componentes dos DTOs de contrato e nos valores dos enums, sem subir o contexto.
- `ApiAuthorizationMatrixTest`: percorre todas as operações de `docs/openapi/openapi.json` e falha se alguma não tiver regra. Para cada uma, chama sem token, com seis tokens inválidos, com token sem papel do ARGOS e como participante, professor dono, outro professor, coordenador e coordenador dono, e confere o status e o ProblemDetail publicado. Usa um emissor OIDC falso (`FakeIssuer`, sem Keycloak), as portas reais da sessão e da participação sobre mocks (`ExampleSessions` e `ExampleParticipations`) e portas falsas para os demais recursos, todos do professor A.
- `SecurityTestJwtTest`: os papéis da issue #7 com o `jwt()` do `spring-security-test` (sem assinatura) e as authorities do conversor real: CT-002, CT-069, CT-091, CT-092, CT-093, NFR-02, TRN-11 e TRN-12 em rotas de exemplo.
- `SessionOwnershipFailClosedTest`: só a sessão (T13), a participação (T14), o evento (T21) e o relatório (T27) têm `SessionOwnerLookup`; a rota da evidência nega a todos.
- `IdentityProviderUnavailableTest`: com o emissor fora do ar, a aplicação sobe, o health responde e o token recebe 503; quando o emissor volta, o token é aceito.
- `CurrentUserTest`: usuário autenticado de `auth :: api` (sub, matrícula e papéis efetivos).
- `ApiErrorHandlingTest`: 400 por validação (campos em snake_case e mensagens em português), corpo ilegível, parâmetros inválidos, e 404, 409, 422 e 500 de um controller de teste, comparados com os exemplos do `openapi.json`.
- `ContractValidationTest`: todo `@RequestBody` tem `@Valid`, e os nomes publicados são os nomes dos componentes em snake_case.
- `PostgreSQLMigrationIntegrationTest`: inicia PostgreSQL 16 isolado com Testcontainers, aplica as migrations V1 a V3, consulta o banco, confirma o histórico do Flyway e verifica que uma nova instância do Flyway não reaplica as migrations.
- `PresetsApiIntegrationTest`: casos da T12 (CT-008 a CT-011, CT-075, CT-076, CT-109, CT-110, DER-010 e TRN-20) com PostgreSQL via Testcontainers, servidor HTTP real e o emissor OIDC falso ([SPEC-010](docs/specs/010-catalogo-e-presets.md)). `PresetTest` e `FreeItemValueTest` cobrem o domínio e o formato dos itens livres.
- `SessionsApiIntegrationTest`: casos da T13 (CT-012 a CT-016, CT-018, CT-019, DER-003, DER-009, TRN-07 e TRN-19, além do dono real da sessão) com PostgreSQL via Testcontainers, servidor HTTP real e o emissor OIDC falso ([SPEC-011](docs/specs/011-sessoes-ciclo-de-vida.md)). `SessionTest` e `AccessCodeTest` cobrem os estados, o limite de 4 h e o código.
- `HistoryAndCoordinationIntegrationTest`: casos da T28 (CT-066 a CT-069, NFR-10 pela API, TRN-11 e TRN-12) com PostgreSQL e RabbitMQ via Testcontainers, com professor A, professor B e coordenador: a visão `GET /coordination/sessions` com filtros, o histórico de sessão finalizada, a negação ao professor B e as tentativas de alteração comparadas com uma fotografia das consultas e do banco ([SPEC-023](docs/specs/023-historico-e-coordenacao.md)).
- `ParticipationApiIntegrationTest`: casos da T14 (CT-004 a CT-007, CT-014, CT-015, CT-024 a CT-029, CT-079, CT-092, CT-108, DER-002, DER-004, TRN-02 a TRN-04 e o fim das participações com a sessão) com PostgreSQL via Testcontainers, servidor HTTP real e o emissor OIDC falso ([SPEC-013](docs/specs/013-participacao-ingresso.md)). `ParticipationTest` e `WindowsUserTest` cobrem os estados e a comparação do usuário do Windows.
- `ReportsApiIntegrationTest`: casos da T27 (CT-063 a CT-065, CT-085, MQ-006, MQ-012, RPT-005 a RPT-008 do lado da API, NFR-16 e DER-011 na borda, além do recibo da reserva, da DLQ e do download) com PostgreSQL, RabbitMQ e MinIO via Testcontainers; o teste faz o papel do Serviço de Relatórios ([SPEC-022](docs/specs/022-relatorios-na-api.md)). O MinIO é construído com o CLI do Docker a partir de uma cópia do `minio/Dockerfile` do argos-infra (`MinioDockerfileCopyTest`); o primeiro build compila o MinIO e leva alguns minutos. `ReportTest` cobre a tabela de transições.
- `WithoutDatabase` (suporte): nos contextos do profile `test`, que sobem sem banco, troca as portas que dependem do banco por mocks.

Execute o teste de integração (e todos os módulos necessários do reactor) com Docker disponível:

```bash
./mvnw -pl application -am test
```

Relatórios: `application/target/surefire-reports/`. Os controllers de prova da segurança e dos erros
só existem em `src/test` e não entram no JAR distribuído.

O workflow [CI](.github/workflows/ci.yml) executa `./mvnw -B clean verify` em push e pull request com Java 21 e cache Maven. Falhas de compilação, testes, arquitetura, formatação, estilo ou SpotBugs reprovam o job. A ausência do HTML ou XML obrigatório após um build bem-sucedido também reprova o job.

## Cobertura e análise estática (SPEC-021)

Execute `./mvnw clean verify` com JDK 21 e Docker disponível. Os testes são executados
uma vez por build. Surefire 3.5.6 executa tanto os testes unitários quanto os testes
`*IntegrationTest` atuais; Failsafe 3.5.6 é gerenciado pelo parent Boot, mas não está
ativado. Não foram alteradas as configurações do Testcontainers ou os testes Modulith.

JaCoCo 0.8.16 usa `prepare-agent` em `initialize`, a propriedade `jacocoArgLine` e
avaliação tardia em Surefire/Failsafe (`@{jacocoArgLine} @{argLine}`). Argumentos JVM
adicionais podem ser passados por `-DargLine=...`. O agente usa `append=true` em
`<modulo>/target/jacoco.exec`: fases e forks adicionais preservam os dados anteriores;
`clean` remove dados de builds antigos. A configuração de Failsafe está somente em
`pluginManagement`, para preservar o comportamento atual sem duplicar testes.

A agregação roda em `application` na fase `verify`, antes de SpotBugs, com
`report-aggregate` e `includeCurrentProject=true`. Usa as classes e fontes dos sete
módulos já declarados como dependências e as do próprio `application`, além dos dados
de execução de todos eles. Assim, testes em `application` que exercitam `auth`,
`presets` ou outros módulos contam para a cobertura desses módulos. Nenhum módulo
ou dependência funcional foi acrescentado. Todos os oito módulos são contemplados:
`auth`, `sessions`, `presets`, `participation`, `events`, `evidence`, `realtime` e
`application`; `realtime` contém apenas declarações de pacotes, sem código executável
para medir. Não há exclusões de classes nem porcentagem mínima.

Relatórios gerados (não versionar `target/`):

| Conteúdo | Caminho |
| --- | --- |
| HTML agregado e seus recursos | `application/target/site/jacoco-aggregate/index.html` |
| XML agregado | `application/target/site/jacoco-aggregate/jacoco.xml` |
| HTML/XML por módulo com dados locais | `<modulo>/target/site/jacoco/` |
| Dados brutos do agente | `<modulo>/target/jacoco.exec` |
| Análise SpotBugs por módulo Java | `<modulo>/target/spotbugsXml.xml` |
| Testes | `application/target/surefire-reports/` |

Abra o `index.html` agregado no navegador pelo gerenciador de arquivos. Instruções,
linhas, branches, métodos e classes são contados a partir do bytecode; cada percentual
é `cobertos / (cobertos + não cobertos)`, sem média entre módulos. Métricas sem itens
aplicáveis não têm percentual. Uma classe aparece coberta se ao menos uma de suas
instruções foi executada; isso não significa que todos os seus caminhos foram testados.

SpotBugs 4.10.5.0 executa `check` em `verify` por herança nos oito módulos Java, somente
sobre produção. `effort=Max` amplia a análise; `threshold=Low` inclui avisos de todas
as prioridades. `failOnError=true` e `maxAllowedViolations=0` reprovam qualquer
violação abrangida. Não substitui Checkstyle/Spotless e não define limite de cobertura.

No GitHub: **Actions → CI → execução → Artifacts → jacoco-coverage-report**.
O ZIP preserva os caminhos a partir da raiz comum: abra
`application/target/site/jacoco-aggregate/index.html`, mantendo os diretórios auxiliares.
O workflow mantém `CI`/`verify`, eventos, Java, cache, permissões e Docker existentes.
Publica o agregado completo (incluindo XML), relatórios locais disponíveis e arquivos
`.exec`, inclusive após uma falha, sem alterar o resultado do build. Se compilação,
estilo, testes ou SpotBugs em um módulo anterior interromperem o reactor, o agregado
pode não existir: somente os relatórios/dados já produzidos podem ser publicados.
Uma execução que falhe antes de produzir qualquer cobertura não terá esse artefato.
Execuções canceladas não garantem publicação. A publicação e o download remotos
precisam ser confirmados no GitHub; a validação local não comprova esses passos.

### Teste negativo controlado do SpotBugs

Use um checkout separado contendo a implementação da SPEC-021. Na raiz desse checkout,
crie temporariamente
`application/src/main/java/br/edu/argos/config/SpotBugsFailureProbe.java`:

```java
package br.edu.argos.config;

public final class SpotBugsFailureProbe {

  public int length() {
    String value = null;
    return value.length();
  }
}
```

Execute, com Docker disponível:

```bash
./mvnw clean verify > /tmp/argos-spotbugs-negative.log 2>&1
result=$?
printf 'Exit code: %s\n' "$result"
rg 'NP_ALWAYS_NULL|SpotBugsFailureProbe|BUILD FAILURE|Tests run:' /tmp/argos-spotbugs-negative.log
```

O esperado é compilação, Spotless, Checkstyle e testes aprovados; depois, SpotBugs
reprova `SpotBugsFailureProbe.length()` por `NP_ALWAYS_NULL` e
`NP_LOAD_OF_KNOWN_NULL_VALUE`, com código de saída 1.
A classe não é componente Spring, não é chamada pelos testes e fica em `application`,
para que a suíte existente termine antes da falha de análise. Confirme também que
HTML/XML agregados existem apesar da falha posterior. Remova **somente** esse arquivo
temporário e repita `./mvnw clean verify`; o build deve passar e não deve restar
`SpotBugsFailureProbe.class` em `target/` após o `clean`.

Para a comprovação remota, depois que a implementação válida estiver disponível,
prepare uma branch exclusiva `test/spotbugs-negative-21` em checkout separado, baseada
nessa implementação. Acrescente somente a fixture acima, execute a validação local e,
mediante ação explícita do responsável, faça commit/push dessa branch e abra um PR de
teste contra `develop`. Confira que o check `verify` falha em `spotbugs:check`, que os
testes/estilo passam e que o artefato contém HTML/XML. Registre URL da execução, SHA,
categoria e log para T42. Feche o PR sem merge e remova a branch de teste. O defeito
não deve ser incluído no PR da implementação. Nenhum commit, push ou PR de teste é
feito automaticamente por esse procedimento.

Sequência remota exata, a ser executada manualmente pelo responsável **depois que o
PR válido desta implementação estiver integrado à `develop`**:

```bash
git fetch origin
git worktree add ../argos-backend-spotbugs-negative \
  -b test/spotbugs-negative-21 origin/develop
cd ../argos-backend-spotbugs-negative
```

Crie o arquivo com o conteúdo acima, execute o build negativo e confira sua causa.
Somente para o PR de teste, execute manualmente:

```bash
git add application/src/main/java/br/edu/argos/config/SpotBugsFailureProbe.java
git commit -m "test: comprovar bloqueio do SpotBugs (nao integrar)"
git push -u origin test/spotbugs-negative-21
cat > /tmp/argos-spotbugs-negative-pr.md <<'EOF'
PR de teste da SPEC-021. NÃO INTEGRAR.

Esperado: compilação, estilo e testes passam; SpotBugs detecta NP_ALWAYS_NULL
em SpotBugsFailureProbe.length() e reprova verify. HTML/XML devem continuar
no artefato jacoco-coverage-report. Registrar execução, SHA e log para T42.
Fechar sem merge após a conferência.
EOF
gh pr create --base develop --head test/spotbugs-negative-21 \
  --title "test: comprovar falha do SpotBugs — nao integrar" \
  --body-file /tmp/argos-spotbugs-negative-pr.md
gh pr checks test/spotbugs-negative-21 --watch
```

No Actions, abra o log da etapa Maven e confirme `spotbugs:check`, `NP_ALWAYS_NULL`,
testes sem falhas e ausência de falha de estilo; baixe o artefato e abra o HTML/XML.
Guarde o link da execução e o SHA do commit de teste. Depois feche sem merge:

```bash
gh pr close test/spotbugs-negative-21 --delete-branch
```

Esses comandos remotos são instruções, não evidência de execução. O checkout
principal deve continuar sem a fixture; o worktree de teste pode ser removido pelo
responsável depois de guardar as evidências.

As evidências reais, limitações e pendências remotas ficam no
[registro da SPEC-021](docs/specs/021-jacoco-analise-estatica-ci.md#11-registro-de-implementação).
A issue só termina após CI remoto, download, teste negativo remoto, revisão e integração.

Teste manual da T52: [guia do Insomnia desde a obtenção dos tokens](docs/testing/027-auditoria-insomnia.md)
e [coleção pronta para importar](docs/testing/027-auditoria-insomnia.json).

## Teste de mutação (SPEC-024)

O PIT mede se os testes detectam alterações no código de negócio: ele gera mutantes (pequenas
alterações no bytecode, como trocar `>` por `>=` ou remover uma chamada) e roda os testes que
cobrem cada um. O mutante é **morto** se algum teste falha e **sobrevive** se todos passam.

```bash
./mvnw -B test-compile org.pitest:pitest-maven:mutationCoverage
```

O `test-compile` precisa estar na mesma invocação: o PIT não compila e, sem uma fase do ciclo
de vida, o reactor não resolve os módulos irmãos. A medição leva cerca de 2 minutos e não faz
parte do `clean verify`; o [CI](.github/workflows/ci.yml) a roda depois dele e publica o artefato
**pit-mutation-report** (**Actions → CI → execução → Artifacts**). Não há limite mínimo de
*mutation score* (SPEC-024, P-04).

Todos os testes ficam em `application`, então o PIT roda só nesse módulo, com `crossModule`,
mutando as classes de `sessions`, `participation`, `monitoring` e `evidence`; nos demais módulos o
goal é pulado. Usa **só os testes de unidade** (P-07): as classes que sobem contexto Spring ou
contêiner ficam de fora por `pit.excludedTestClasses`. Mutantes que só os testes de integração
alcançam aparecem como **sem cobertura**. Uma classe de teste nova que suba Spring ou contêiner
deve se chamar `*IntegrationTest` ou entrar nessa lista.

| Propriedade | Padrão | Uso |
| --- | --- | --- |
| `pit.targetClasses` | os quatro módulos de negócio | Restringir a medição, por exemplo `-Dpit.targetClasses='br.edu.argos.sessions.domain.*'` |
| `pit.excludedTestClasses` | classes com Spring ou contêiner | `br.edu.argos.Nenhum` mede também com integração (leva horas) |
| `pit.threads` | `2` | Processos do PIT em paralelo |
| `pit.timeoutConstant` | `3000` (ms) | Com integração, use `120000`: a subida do contexto no primeiro teste de cada processo vira `TIMED_OUT` falso |

O relatório fica em `application/target/pit-reports/` (`index.html` e `mutations.xml`). O resumo
guardado para a T42 está em [docs/quality/mutation](docs/quality/mutation/). O histórico
incremental do PIT (`withHistory`) não existe na versão aberta 1.30.2 (passou para o plugin
comercial da Arcmutate); para medir de novo só o que mudou, restrinja `pit.targetClasses`.

### Contêineres dos testes de integração

O PostgreSQL (`support/TestDatabase`) e o RabbitMQ (`support/TestBroker`) são compartilhados
pela JVM (SPEC-024, P-05), o que acelera o `clean verify` e torna viável a medição de mutação com
integração, que reexecuta a mesma classe para cada mutante: o contêiner sobe uma vez e cada execução de classe recebe um banco novo (ou
um vhost novo, com a topologia do `definitions.json` e o usuário de privilégio mínimo), apagado
no fim. O isolamento é o mesmo de quando cada classe subia o próprio contêiner. Exceções: a
`PostgreSQLMigrationIntegrationTest` mantém contêiner próprio (cria bancos de nome fixo) e o MinIO
(`TestStorage`) continua por classe.

## Organização do projeto

O POM raiz é pai/agregador (`packaging=pom`). Há dez projetos filhos:

| Projeto | Responsabilidade |
| --- | --- |
| `application` | Bootstrap `br.edu.argos.ArgosApplication`, composição, segurança HTTP, profiles, Actuator e testes globais. Único JAR executável. |
| `auth` | Identidade institucional, usuário autenticado, perfis, permissões e contratos de identidade. |
| `sessions` | Ciclo de vida das sessões: criação com código e versão 1 da blacklist, troca de código e de preset, início, horário-limite, encerramento pelo professor e automático, e o evento `SessaoEncerrada` (T13, [SPEC-011](docs/specs/011-sessoes-ciclo-de-vida.md)). |
| `presets` | Catálogo de itens de blacklist (carregado pela migração V3) e presets compartilhados, com cópia ao editar o preset de outro autor e exclusão lógica (T12, [SPEC-010](docs/specs/010-catalogo-e-presets.md)). |
| `participation` | Pedido de ingresso, participantes, computadores, aprovação e recusa, ingresso tardio, novo pedido após recusa, saída voluntária e fim das participações com a sessão, com os eventos `IngressoSolicitado`, `ParticipanteAprovado`, `ParticipanteRecusado`, `ParticipanteSaiu` e `UsuarioWindowsDivergente` (T14, [SPEC-013](docs/specs/013-participacao-ingresso.md)). |
| `monitoring` | Lote de eventos do cliente (`POST /api/v1/connections/{id}/events`), publicação confirmada e consumo de `api.eventos.processar`, gravação idempotente, cadeia de HMAC, lacunas de sequência, reaplicação da blacklist, eventos do servidor (`event_chain_broken`, `client_restarted_offline`) e os eventos internos `AlertaGerado` e `PrintRegistrado` (T20, [SPEC-015](docs/specs/015-eventos-recepcao-fila-e-alertas.md)). Grava também os eventos do servidor da participação e da presença (T14, T15). Era `events` até a T20 (B3). |
| `evidence` | Autorização de upload, metadados, referências, vínculo com eventos e acesso às evidências. |
| `realtime` | Atualizações da dashboard por SSE, consulta de eventos e alerta analisado (T21, [SPEC-018](docs/specs/018-sse-por-sessao-e-alerta-analisado.md)); mensagem `relatorio` desde a T27. |
| `audit` | Ouvintes transacionais, tabela `auditoria` e `GET /api/v1/audit` restrito ao coordenador ([SPEC-027](docs/specs/027-modulo-auditoria.md)). |
| `reports` | Dados internos dos relatórios (T51, [SPEC-016](docs/specs/016-rotas-internas-dados-relatorio.md)); pedido, estado e download, publicação em `api.relatorios.gerar`, consumo de `api.relatorios.concluidos` e leitura do PDF no MinIO (T27, [SPEC-022](docs/specs/022-relatorios-na-api.md)). |

Os nove módulos funcionais são JARs comuns. As dependências Maven entre eles são `presets → auth` (SPEC-010) e `sessions → auth` e `sessions → presets` (SPEC-011), `participation → auth`, `participation → sessions` e `monitoring → participation` (SPEC-013) e `monitoring → sessions` (SPEC-014), sempre pelo `api` do fornecedor. `reports` consome as APIs de `auth`, `sessions`, `participation`, `monitoring` e `evidence` (SPEC-016), `realtime` consome também `reports :: api` (SPEC-022), e `audit` consome `sessions :: api`, `participation :: api` e `reports :: api` (SPEC-027). `application` depende dos nove e dos starters necessários. `spring-modulith-core` e ArchUnit ficam no classpath de testes, sem impor essa infraestrutura analítica ao runtime.

O package base é `br.edu.argos`. Cada módulo expõe exclusivamente `<modulo>.api`, marcado com `@NamedInterface("api")`. Os packages raiz possuem `@ApplicationModule` fechado e `allowedDependencies` limitado a `outroModulo :: api`. A descoberta `explicitly-annotated`, configurada no YAML, evita que `br.edu.argos.config` seja considerado um sétimo módulo funcional.

Novos módulos, contratos e dependências exigem atualização dos testes e da documentação. Uma permissão arquitetural não cria uma dependência Maven. Adicione-a apenas quando houver um uso concreto. Consulte a [matriz e o diagrama](docs/architecture/dependencies.md).

## Packages e UseCases

A estrutura física mínima de cada módulo possui `package-info.java`, `api/package-info.java`, `src/main/resources` e `src/test/java`. As demais camadas serão criadas conforme a necessidade de funcionalidades reais:

```text
<modulo>/
├── api/
├── usecases/
├── domain/exceptions/
├── ports/
├── http/
│   ├── controllers/
│   ├── dto/request/
│   ├── dto/response/
│   └── mappers/
├── persistence/
│   ├── entities/
│   ├── repositories/
│   └── mappers/
├── events/listeners/
└── config/
```

Use nomes como `CreateSessionUseCase`, `StartSessionUseCase`, `FinishSessionUseCase`, `ApproveParticipationUseCase` e `ReceiveEventUseCase`. Prefira `usecases` a `service` ou `business`. Um UseCase coordena operações de aplicação e recebe comandos/objetos próprios, sem depender de DTOs HTTP, controllers, adapters ou detalhes internos de outro módulo. Adapters de persistência implementam interfaces em `ports`. DTO HTTP, comando e entidade persistida são representações distintas, convertidas por mappers quando necessário.

Não crie `GenericService`, `BaseService`, `CommonService`, `Helper` nem módulos `common`, `shared`, `utils` ou `annotations` sem uma necessidade concreta. `application` não recebe regras de negócio ou UseCases. `realtime` pode usar apenas `http`, `streaming`, `events/listeners` e `config`; `evidence` poderá adicionar `storage` no futuro. Veja os detalhes em [modules.md](docs/architecture/modules.md).

## Escopo futuro

Ainda não foram implementados: federação com o SUAP, operações de sessão/participação, recepção de eventos, avaliação de regras, persistência de domínio, evidências, SSE ou relatórios. O backend valida o token do Keycloak e aplica papéis e propriedade da sessão (T07), além da infraestrutura JPA, conexão PostgreSQL, migration de bootstrap e sua validação isolada; não há entidades de domínio, RabbitMQ, MinIO, WebSocket, API Gateway ou microsserviços integrados ao backend.

Próximas etapas:

1. Revisar formalmente a [ADR proposta](docs/adr/0001-modular-monolith.md), mantendo os documentos oficiais de escopo sob seu processo de aprovação.
2. Federar o Keycloak com o SUAP (T33) e validar a audience do token (pendência da SPEC-007).
3. Implementar sessões e políticas com comandos e contratos públicos mínimos.
4. Implementar participação e computadores antes da validação de eventos e evidências.
5. Evoluir a persistência, o armazenamento e as migrations junto de casos de uso concretos.
6. Adicionar SSE com eventos internos. Avaliar relatórios e eventual extração apenas com requisitos e limites comprovados.

Documentos anteriores do ARGOS descrevem RabbitMQ e um microsserviço de relatórios. A implementação inicial segue um monólito multimódulo sem esses componentes. Esta entrega não afirma aprovação formal dessa mudança e não modifica documentos oficiais de escopo ou requisitos.
