# Dependências e verificação de limites

## Matriz máxima autorizada

| Consumidor | Dependências permitidas | `allowedDependencies` |
| --- | --- | --- |
| `auth` | Nenhuma | `{}` explícito |
| `sessions` | `auth`, `presets` | `auth :: api`, `presets :: api` |
| `presets` | `auth` | `auth :: api` |
| `participation` | `auth`, `sessions` | `auth :: api`, `sessions :: api` |
| `monitoring` | `sessions`, `participation` | `sessions :: api`, `participation :: api` |
| `evidence` | `monitoring`, `auth` | `monitoring :: api`, `auth :: api` |
| `realtime` | APIs dos módulos necessários | `auth :: api`, `sessions :: api`, `participation :: api`, `monitoring :: api`, `evidence :: api`, `reports :: api` |
| `reports` | `auth`, `sessions`, `participation`, `monitoring`, `evidence` | `auth :: api`, `sessions :: api`, `participation :: api`, `monitoring :: api`, `evidence :: api` |
| `audit` | `auth`, `sessions`, `participation`, `reports` | `auth :: api`, `sessions :: api`, `participation :: api`, `reports :: api` |
| `application` | Todos os módulos funcionais | Composição/boot, fora dos módulos funcionais |

O módulo `monitoring` se chamava `events` até a T20 (B3, [SPEC-015](../specs/015-eventos-recepcao-fila-e-alertas.md)); a renomeação não mudou a matriz. A lista de `realtime` é um teto; não autoriza dependências reversas dos módulos de negócio para ele. Em `auth`, a lista vazia é intencional: omitir `allowedDependencies` usaria o padrão permissivo do Modulith.

## Grafo permitido

Setas significam **consumidor → fornecedor**. As arestas tracejadas são permissões arquiteturais, não dependências Maven já adicionadas. As arestas contínuas correspondem às dependências Maven efetivamente implementadas: as de `application`, desde a T12 `presets → auth`, desde a T13 `sessions → auth` e `sessions → presets`, desde a T14 `participation → auth`, `participation → sessions` e `monitoring → participation`, e desde a T15 `monitoring → sessions`. A T20 não acrescentou aresta (P-05). A T27 acrescentou `realtime → reports` (SPEC-022, P-04). A T23 usa `evidence → monitoring` e `evidence → auth`.

```mermaid
flowchart TD
    application --> audit
    audit --> auth
    audit --> reports
    audit --> sessions
    audit --> participation
    application --> auth
    application --> sessions
    application --> presets
    application --> participation
    application --> monitoring
    application --> evidence
    application --> realtime
    application --> reports
    reports -- "api usada (T51)" --> auth
    reports -- "api usada (T51)" --> sessions
    reports -- "api usada (T51)" --> participation
    reports -- "api usada (T51)" --> monitoring
    reports -- "api usada (T51)" --> evidence
    sessions -- "api usada (T13)" --> auth
    sessions -- "api usada (T13)" --> presets
    presets -- "api usada (T12)" --> auth
    participation -- "api usada (T14)" --> auth
    participation -- "api usada (T14)" --> sessions
    monitoring -- "api usada (T15, T20)" --> sessions
    monitoring -- "api usada (T14, T20)" --> participation
    evidence -- "api usada (T23)" --> monitoring
    evidence -- "api usada (T23)" --> auth
    realtime -- "api usada (T21)" --> auth
    realtime -- "api usada (T21)" --> sessions
    realtime -- "api usada (T21)" --> participation
    realtime -- "api usada (T21)" --> monitoring
    realtime -- "api usada (T21)" --> evidence
    realtime -- "api usada (T27)" --> reports
```

O grafo é acíclico. `reports` compõe as consultas da T51 pelas interfaces nomeadas dos donos e, desde a T27, o pedido, o estado e o download dos relatórios, com os eventos `RelatorioSolicitado` (consumido pela T52 e pelo `realtime`) e `RelatorioAtualizado` (consumido pelo `realtime`). Não há dependências bidirecionais nem módulo compartilhado genérico.

## Dependências Maven nesta entrega

- O pai importa o BOM do Modulith e herda o gerenciamento do Boot. `dependencyManagement` fixa versões; não adiciona automaticamente dependências aos filhos.
- Cada JAR funcional declara `spring-modulith-api` para suas anotações. Não há starters de banco, web ou segurança espalhados pelos módulos.
- Exceção da [SPEC-010](../specs/010-catalogo-e-presets.md): `presets` declara `auth` (para `auth :: api`: `UserDirectory`), `spring-data-jpa`, `spring-web`, `jakarta.validation-api`, `jackson-annotations` e `swagger-annotations-jakarta`, sem starters, porque é o primeiro módulo com rotas e repositórios reais. `auth` declara `spring-data-jpa` para registrar o usuário em `Usuarios`.
- Exceção da [SPEC-011](../specs/011-sessoes-ciclo-de-vida.md): `sessions` declara `auth` (`UserDirectory`, `SessionOwnerLookup`), `presets` (`PresetBlacklistSource`, para montar a blacklist da sessão), `spring-data-jpa`, `spring-web`, `jakarta.validation-api`, `jackson-annotations`, `swagger-annotations-jakarta` e `slf4j-api`, sem starters.
- Exceção da [SPEC-013](../specs/013-participacao-ingresso.md): `participation` declara `auth` (`UserDirectory`, `CurrentUser`, `SessionOwnerLookup`), `sessions` (`SessionAccessCodes`, `SessionDirectory`, `SessaoEncerrada`), `spring-modulith-events-api` (`@ApplicationModuleListener`), `spring-data-jpa`, `spring-web`, `jakarta.validation-api`, `jackson-annotations`, `jackson-databind` (situação inicial em JSON) e `swagger-annotations-jakarta`, sem starters. `events` (hoje `monitoring`) declara `participation` (eventos de `participation :: api`) e `spring-data-jpa`, para gravar os eventos do servidor.
- Exceção da [SPEC-014](../specs/014-heartbeat-blacklist-assinada-e-token-da-prova.md): `auth` declara `spring-web` e `swagger-annotations-jakarta` para a rota pública `GET /.well-known/jwks.json` e usa o `nimbus-jose-jwt` que já vem de `spring-security-oauth2-jose` (sem versão gerenciada pelo Boot 4) para o token da prova em ES256; o contrato `auth :: api` (`ApiSigner`, `ApiSignature`, `ProofTokenIssuer`, `ProofTokenRequest`) continua sem tipos do Spring ou do nimbus. `sessions` declara `jackson-databind` para ler e canonicalizar o conteúdo da versão da blacklist. `events` (hoje `monitoring`) declara `sessions` porque o JSON canônico (`CanonicalJson`, RFC 8785) passou de `events.domain.integrity` para `sessions :: api` (P-02): a blacklist e a cadeia de HMAC usam a mesma canonicalização, e `events → sessions` já era permitido. `participation` consome `auth :: api` (assinatura e token) e `sessions :: api` (`SessionMonitoring`).
- Exceção da [SPEC-015](../specs/015-eventos-recepcao-fila-e-alertas.md): `monitoring` declara `spring-rabbit` (publicação e consumo de `api.eventos.processar`), `spring-jdbc` (gravação com `ON CONFLICT DO NOTHING` e `pg_advisory_xact_lock`), `spring-web`, `jakarta.validation-api`, `jackson-annotations`, `jackson-databind`, `swagger-annotations-jakarta` e `slf4j-api`, sem starters, para a rota do lote. Consome `participation :: api` (`EventSourceAuthorization`, `EventSourceDirectory`, `ConnectionHmacKeys`, `SequenciaRegredida`) e `sessions :: api` (`SessionMonitoring.findBlacklistVersion`); o dono da conexão é conferido em `participation`, então `monitoring` continua sem `auth` (P-05). `application` declara `spring-boot-starter-amqp` e, nos testes, `testcontainers-rabbitmq`.
- Exceção da [SPEC-018](../specs/018-sse-por-sessao-e-alerta-analisado.md): `realtime` declara `auth` (`CurrentUser`, `AuthenticatedUser` com o `exp` do token, `UserDirectory`, `SessionOwnerLookup` do recurso EVENT), `sessions` (`SessionDirectory`, `SessionMonitoring` e os eventos `SessaoIniciada`, `HorarioLimiteAlterado`, `CodigoRegenerado` e `SessaoEncerrada`), `participation` (`EventSourceDirectory`, `ReportParticipationReader` e os eventos da participação), `monitoring` (`SessionEvents` e os eventos `AlertaGerado`, `RegistroGravado` e `AlertaAnalisado`) e `evidence` (`ReportEvidenceReader`), além de `spring-webmvc` (`SseEmitter`), `spring-tx` (entrega depois do commit), `jakarta.validation-api`, `jackson-annotations`, `jackson-databind`, `swagger-annotations-jakarta` e `slf4j-api`, sem starters. A porta de dono do evento fica em `realtime` (P-01): `monitoring` não pode depender de `auth`. Os ouvintes usam `@EventListener` com `afterCommit` e não o registro de publicações do Modulith (Q-05), porque uma mensagem de stream perdida é recuperada pela consulta.
- Exceção da [SPEC-007](../specs/007-seguranca-jwt-papeis-e-erros.md): `auth` declara também `spring-security-oauth2-resource-server` e `spring-security-oauth2-jose`, sem starter, para validar o token do Keycloak e converter os papéis em `auth.security.oidc`. O contrato `auth :: api` continua sem tipos do Spring.
- Exceção da [SPEC-022](../specs/022-relatorios-na-api.md): `reports` declara `spring-modulith-events-api` (`@ApplicationModuleListener`) e `spring-modulith-events-core` (filtro do reenvio por ouvinte), `spring-data-jpa`, `hibernate-core` e `jakarta.persistence-api` (entidade `Relatorio`, movida de `application`), `spring-jdbc` (leitura da reserva de geração da V5), `spring-rabbit` (publicação em `api.relatorios.gerar` e consumo de `api.relatorios.concluidos`), `spring-web`, `jakarta.validation-api`, `jackson-annotations`, `jackson-databind`, `swagger-annotations-jakarta`, `slf4j-api` e o cliente `s3` do AWS SDK v2 com `url-connection-client` (leitura do PDF no MinIO, Q-07), sem starters. `realtime` passa a declarar `reports` e consome só `reports :: api` (`RelatorioSolicitado`, `RelatorioAtualizado`; P-04), sem ADR, porque a lista de `realtime` já era um teto das APIs necessárias. A porta `SessionOwnerLookup` do recurso REPORT fica em `reports` (Q-12).
- A [SPEC da T23](../specs/015-modulo-evidence.md) liga `evidence` a `monitoring :: api`
  (`PrintRegistrado`, `EvidenceEventDirectory`, `EvidenceAlerts`) e `auth :: api`
  (`SessionOwnerLookup` do recurso EVIDENCE e `UserDirectory`). Usa Spring AMQP para
  os recibos, Modulith para a recuperação do ouvinte, JDBC/JPA e AWS SDK S3 com os
  registries da T35 para leitura do JPEG. A consulta da propriedade e do encerramento
  usa as APIs de participação e sessão que `monitoring` já consome.
- A [SPEC-027](../specs/027-modulo-auditoria.md) usa `audit → auth`, `audit → sessions`, `audit → participation` e `audit → reports`, exclusivamente `:: api`. Os filtros textuais usam `UserDirectory` e `SessionDirectory` para resolver os IDs. `audit` declara JPA/Hibernate, `spring-modulith-events-api`, Spring Web, Validation, Jackson e Swagger, sem starters.
- `application` declara os JARs funcionais, Web MVC, Validation, Security, OAuth2 Resource Server e Actuator. O controller e os DTOs da T51 ficam na composição HTTP em `application`.
- Somente os testes de `application` recebem `spring-boot-starter-test` e `spring-modulith-core` (incluindo ArchUnit).
- Somente `application` aplica `spring-boot-maven-plugin`. O pai não executa repackage nos filhos funcionais.

Adicione uma aresta Maven apenas quando um contrato real for utilizado. Não introduza todas as permissões da matriz no POM por antecipação.

## Como o Spring Modulith verifica

1. `ArgosApplication` fornece o package base `br.edu.argos`. Os nove JARs funcionais estão no classpath de testes de `application`.
2. `spring.modulith.detection-strategy: explicitly-annotated`, no `application.yml`, seleciona os packages com `@ApplicationModule`; a versão escolhida também carrega esse arquivo na análise estática sem iniciar um contexto. `br.edu.argos.config` não é um módulo funcional.
3. Cada módulo é fechado. `@NamedInterface("api")` torna o subpackage `api` um contrato reconhecido.
4. As declarações `allowedDependencies = "<modulo> :: api"` restringem o fornecedor e a interface acessível. Acesso ao package raiz do fornecedor também não é liberado por essa declaração.
5. `ApplicationModulesTest` exige exatamente os nove nomes esperados e as nove interfaces `api`, preserva a matriz nas anotações e executa `ApplicationModules.of(ArgosApplication.class).verify()`.
6. A API oficial analisa dependências no bytecode, rejeita ciclos, acesso a internos e relações fora de `allowedDependencies`. Exceções da verificação falham o teste e o CI; nenhuma violação é filtrada ou ignorada.

O package raiz de um módulo é público por convenção padrão do Modulith, mas os consumidores nesta arquitetura ficam limitados a `:: api`. Novos contratos devem ser criados dentro de `api`; não se deve usar a raiz como alternativa para expor implementação.

## Limites e regras de evolução

Maven garante disponibilidade no classpath e detecta ciclos entre projetos. Modulith garante os limites lógicos entre packages. Ambos são necessários: a existência de uma dependência Maven não libera acesso aos detalhes internos do fornecedor.

`application` é a composição, não um módulo de negócio verificado por `allowedDependencies`. Sua responsabilidade deve continuar limitada a bootstrap e configurações transversais. A verificação não implementa autorização de usuário, validação temporal de sessões nem regras de negócio: essas garantias precisarão ser construídas e testadas nos casos de uso.

A porta `SessionOwnerLookup` de `auth :: api` (SPEC-007) é implementada pelo módulo dono de cada recurso; a da sessão está em `sessions` desde a T13 (SPEC-011) e a da participação em `participation` desde a T14 (SPEC-013). `sessions`, `participation` e `evidence` podem implementá-la pela matriz atual. `monitoring` não pode, porque não depende de `auth`: a T21 decide entre um adaptador em `application`, que usa `monitoring :: api`, e ampliar a matriz com uma ADR. Em `reports`, a T51 usa `auth :: api` para projetar usuários, e a T27 implementa a porta do recurso REPORT (SPEC-022, Q-12).

Use APIs públicas ou eventos internos conforme o fluxo; coloque eventos consumidos por outros módulos no contrato `api` do publicador. Não publique entidades de persistência ou DTOs HTTP como contratos intermodulares. Nenhum broker externo é necessário para a comunicação interna do monólito.

### Instrumentação T35 (SPEC-020)

`monitoring` acrescenta `micrometer-core`, `spring-webmvc` e `jakarta.servlet-api`
(provided) para contadores pós-commit e interceptor de recusas. `auth` acrescenta
Resilience4j core (`circuitbreaker`, `retry`) exclusivamente no transporte de JWKS.
`application` compõe os registries, binders e o acesso ao scrape; declara
`micrometer-registry-prometheus` e `resilience4j-micrometer`. Nenhuma aresta entre
módulos foi adicionada pela T35. A T27 ligou a leitura dos PDFs e a T23 integra a leitura do JPEG aos registries da T35.
