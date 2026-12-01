# ARGOS Backend

Fundação do backend central do ARGOS, sistema de apoio ao monitoramento de sessões de avaliação presenciais em computadores. O backend será responsável por identidade institucional, sessões, participações, eventos, evidências e atualizações da dashboard.

Esta entrega contém infraestrutura de aplicação e limites arquiteturais verificáveis. Os módulos de negócio ainda não implementam funcionalidades. A coleta de eventos e a captura de tela pertencem ao cliente nativo. O monitoramento só poderá ocorrer em uma sessão iniciada e autorizada; eventos e evidências não constituem, automaticamente, comprovação de fraude.

## Stack e escolha de versões

| Tecnologia | Versão/configuração |
| --- | --- |
| Java | 21 LTS (`--release 21`; build exige JDK 21) |
| Maven | 3.9.11, via Wrapper oficial Apache |
| Maven Wrapper | 3.3.4, distribuição `only-script` |
| Spring Boot | 3.5.16 |
| Spring Modulith | 1.4.13 |
| Spring MVC, Validation, Security e Actuator | Gerenciados pelo parent Spring Boot |
| Spring JDBC, PostgreSQL JDBC e Flyway | Gerenciados pelo parent Spring Boot |
| Testcontainers PostgreSQL | Gerenciado pelo BOM do Spring Boot |
| JUnit Jupiter | 5.12.2, gerenciado pelo Spring Boot |
| Spotless / Google Java Format | 2.46.1 / 1.25.2 |
| Maven Checkstyle Plugin / Checkstyle | 3.6.0 / 10.21.4 |
| Maven Enforcer Plugin | 3.5.0 |

As referências iniciais **Boot 4.1.2 e Modulith 2.1.2 existem no Maven Central e são compatíveis entre si**, conforme seus metadados e POMs publicados. Contudo, Boot 4 utiliza Spring Framework 7, cujo `SpringExtension` exige **JUnit Jupiter 6 ou superior**. Para atender ao requisito de JUnit 5, esta fundação fixa Boot 3.5.16 e Modulith 1.4.13. O POM publicado do Modulith 1.4.13 referencia exatamente Boot 3.5.16. Essa combinação suporta Java 21. Não há override de Spring Framework ou JUnit para forçar uma combinação incompatível.

Para Boot 3.5, o starter MVC apropriado é `spring-boot-starter-web`. `spring-boot-starter-webmvc` deverá ser reavaliado em uma migração futura para Boot 4, junto da atualização para JUnit 6.

Fontes oficiais consultadas:

- [Metadados Maven do Spring Boot](https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot/maven-metadata.xml) e [do Spring Modulith](https://repo.maven.apache.org/maven2/org/springframework/modulith/spring-modulith-bom/maven-metadata.xml).
- [POM do Modulith 2.1.2](https://repo.maven.apache.org/maven2/org/springframework/modulith/spring-modulith-core/2.1.2/spring-modulith-core-2.1.2.pom) e [do Modulith 1.4.13](https://repo.maven.apache.org/maven2/org/springframework/modulith/spring-modulith-core/1.4.13/spring-modulith-core-1.4.13.pom).
- [Requisitos do Boot 3.5](https://docs.spring.io/spring-boot/3.5/system-requirements.html) e [requisito de JUnit do Spring Framework 7](https://docs.spring.io/spring-framework/reference/testing/testcontext-framework/support-classes.html).
- [Fundamentos do Modulith](https://docs.spring.io/spring-modulith/reference/fundamentals.html), [verificação oficial](https://docs.spring.io/spring-modulith/reference/verification.html) e [Maven Wrapper](https://maven.apache.org/wrapper/).

## Pré-requisitos

- JDK 21 e `JAVA_HOME` apontando para ele.
- Linux/macOS: shell POSIX, `curl` ou `wget` e `unzip` para o primeiro download do Wrapper. Windows: PowerShell e `mvnw.cmd`.
- Acesso ao Maven Central na primeira execução para obter o Maven e as dependências. Os downloads ficam no cache Maven do usuário.
- O repositório [`argos-infra`](../argos-infra) iniciado para executar a aplicação com o profile `local`.
- Docker Engine para o teste de integração PostgreSQL com Testcontainers.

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

Execute os comandos na raiz do projeto:

```bash
./mvnw clean package
java -jar application/target/application-0.0.1-SNAPSHOT.jar --spring.profiles.active=local
```

O profile `local` escuta em `127.0.0.1:8080`. A porta `8081` é usada pelo Keycloak da infraestrutura local; para alterar a porta do backend, escolha outra livre, por exemplo `--server.port=8082`. Encerre com `Ctrl+C`.

```bash
curl -i http://127.0.0.1:8080/actuator/health
```

Resposta saudável: HTTP 200 e `{"status":"UP"}`. Somente `health` está exposto pelo Actuator; detalhes e componentes ficam ocultos.

Os profiles são:

- `application.yml`: nome, descoberta explícita dos módulos, configuração compartilhada do Flyway e exposição mínima do Actuator.
- `application-local.yml`: endereço/porta de desenvolvimento e datasource PostgreSQL construído a partir de `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME` e `DB_PASSWORD`.
- `application-test.yml`: endereço de loopback, porta aleatória, banner desativado e exclusão do datasource para os testes que não precisam de infraestrutura. O teste de migração configura seu PostgreSQL isolado dinamicamente.

Nenhum profile contém credenciais reais. O Flyway executa automaticamente as migrations no profile
local e no contexto de integração que recebe um datasource. As migrations ficam em
`application/src/main/resources/db/migration/` e seguem `V<versão>__<descrição>.sql`; migrations
já aplicadas não devem ser alteradas.

## Segurança inicial

`/actuator/health` e seus subcaminhos permitem acesso anônimo, respeitando as demais proteções HTTP. Todo o restante é negado por `denyAll`, com HTTP 403, até a definição do fluxo IAM/SUAP e das autorizações de cada operação. A regra também bloqueia futuros controllers que sejam adicionados sem revisão da política de acesso.

Não há formulário de login, HTTP Basic configurado, JWT próprio nem usuário/senha gerados automaticamente. A autoconfiguração de `UserDetailsService` foi excluída para não criar uma identidade fictícia. CSRF e os headers de segurança do Spring permanecem ativos. A autenticação institucional obrigatória via SUAP será implementada em uma tarefa específica.

## Build, testes e qualidade

```bash
./mvnw spotless:apply
./mvnw spotless:check
./mvnw clean verify
./mvnw clean package
```

No Windows, substitua `./mvnw` por `mvnw.cmd`. Os comandos não ignoram testes. `verify` e `package` executam Spotless, Checkstyle, compilação e testes; apenas `application` passa pelo reempacotamento Spring Boot. As versões dos plugins padrão Maven vêm do parent Boot; versões adicionais são centralizadas no POM raiz.

O Spotless formata fontes Java de produção e testes com Google Java Format e remove imports não utilizados. O Checkstyle verifica regras simples de nomes, imports explícitos, chaves obrigatórias, modificadores, arquivos, statements e consistência de `equals`/`hashCode`. Ambos falham o build na fase `validate` se houver violações.

Testes em `application`:

- `ArgosApplicationTest`: contexto completo com profile `test`, Security e Bean Validation; ausência de usuário padrão; servidor HTTP real em porta aleatória; health saudável e headers de proteção; recusa de um endpoint real declarado apenas no teste; recusa de URLs ainda não implementadas e endpoints administrativos.
- `ApplicationModulesTest`: descoberta exata dos seis módulos no classpath do reactor, presença de `api`, verificação oficial `ApplicationModules.of(ArgosApplication.class).verify()` e proteção da matriz de dependências declarada nas anotações.
- `PostgreSQLMigrationIntegrationTest`: inicia PostgreSQL 16 isolado com Testcontainers, aplica a migration inicial, consulta o banco, confirma o histórico do Flyway e verifica que uma nova instância do Flyway não reaplica a migration.

Execute o teste de integração (e todos os módulos necessários do reactor) com Docker disponível:

```bash
./mvnw -pl application -am test
```

Relatórios: `application/target/surefire-reports/`. O controller de prova da segurança só existe em
`src/test` e não entra no JAR distribuído.

O workflow [CI](.github/workflows/ci.yml) executa `./mvnw -B clean verify` em push e pull request com Java 21 e cache Maven. Falhas de compilação, testes, arquitetura, formatação ou estilo reprovam o job.

## Organização do projeto

O POM raiz é pai/agregador (`packaging=pom`) e **não é um oitavo submódulo**. Há exatamente sete projetos filhos:

| Projeto | Responsabilidade |
| --- | --- |
| `application` | Bootstrap `br.edu.argos.ArgosApplication`, composição, segurança HTTP, profiles, Actuator e testes globais. Único JAR executável. |
| `auth` | Identidade institucional, usuário autenticado, perfis, permissões e contratos de identidade. |
| `sessions` | Ciclo de vida das sessões, códigos temporários e políticas de monitoramento/bloqueio. |
| `participation` | Ingresso, participantes, dispositivos, aprovação e estado de participação/conexão. |
| `events` | Recepção/validação de eventos autorizados, idempotência, histórico, regras e alertas. |
| `evidence` | Autorização de upload, metadados, referências, vínculo com eventos e acesso às evidências. |
| `realtime` | Distribuição futura de notificações e atualizações da dashboard, inicialmente via SSE. |

Os seis módulos funcionais são JARs comuns e contêm somente os packages anotados necessários à fundação. Não possuem dependências entre si neste momento: cada um depende apenas de `spring-modulith-api`. `application` depende dos seis e dos starters necessários. `spring-modulith-core` e ArchUnit ficam no classpath de testes, sem impor essa infraestrutura analítica ao runtime.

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

Ainda não foram implementados: autenticação SUAP, operações de sessão/participação, recepção de eventos, avaliação de regras, persistência de domínio, evidências, SSE ou relatórios. Esta entrega fornece somente a conexão PostgreSQL, a migration de bootstrap e sua validação isolada; não há JPA, entidades de domínio, RabbitMQ, Keycloak, MinIO, WebSocket, API Gateway ou microsserviços integrados ao backend.

Próximas etapas:

1. Revisar formalmente a [ADR proposta](docs/adr/0001-modular-monolith.md), mantendo os documentos oficiais de escopo sob seu processo de aprovação.
2. Definir o fluxo IAM/SUAP, identidade autenticada e autorização HTTP.
3. Implementar sessões e políticas com comandos e contratos públicos mínimos.
4. Implementar participação e dispositivos antes da validação de eventos e evidências.
5. Evoluir a persistência, o armazenamento e as migrations junto de casos de uso concretos.
6. Adicionar SSE com eventos internos. Avaliar relatórios e eventual extração apenas com requisitos e limites comprovados.

Documentos anteriores do ARGOS descrevem RabbitMQ e um microsserviço de relatórios. A implementação inicial segue um monólito multimódulo sem esses componentes. Esta entrega não afirma aprovação formal dessa mudança e não modifica documentos oficiais de escopo ou requisitos.
