# SPEC-024 — T41-backend · Teste de mutação (PIT)

## Metadados

| Campo | Valor |
| --- | --- |
| Identificador da spec | 024 (número da issue, como a 023, a 027 e a 028) |
| Issue | #24 — T41-backend · Teste de mutação (PIT) |
| Link da issue | https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/24 |
| Status | EM REVISÃO (implementação concluída em 08/12; `develop` `9286fe3` mesclado na branch; PIT em 1 min 9 s; `clean verify` local com 980 de 981 testes, a falha é de ambiente e já existe no `develop` (seção 12.6); CI remoto e revisão pendentes) |
| Versão da especificação | 1.2.0 (1.0.0 aprovada em 08/12; 1.1.0 com P-05 e P-06; 1.2.0 com P-07 e a P-03 revista, decididas em 08/12) |
| Responsável | @Nathan1227n |
| Sprint | Sprint 9 · 06/12 |
| Estimativa | 2 SP · Média · Qualidade |
| Dependências | #21 (T40-backend, **integrada** pelo PR #41: JaCoCo agregado em `application`, SpotBugs em `verify`, artefato `jacoco-coverage-report` no CI); consumidora: argos-infra#21 (T42, relatório de incidentes e resumo de teste) |
| Branch | `feat/teste-de-mutacao-pit`, criada a partir de `origin/develop` (`052572a`) em 08/12, com `origin/develop` (`9286fe3`, T23) mesclado |
| Fontes documentais | [`argos-infra/docs/project`](https://github.com/Argos-Exam-Monitor-System/argos-infra/tree/develop/docs/project) no commit `3d5364d`: `decisoes.md`, `contratos/`, `glossario.md`, `modelo-de-dados/` (DER rev. 3), `testes/plano-de-testes.md` e `testes/estrategia-de-testes.md` (seções 6.9, 7 e 9). Local: SPEC-021 (T40) |

Tudo o que não está na issue, no registro de decisões ou nos documentos oficiais está marcado
como **Proposta** (Q-xx) ou **PD** (P-xx) e listado na seção 11. Em conflito, vale o
`decisoes.md`.

**Aprovações (todas em 08/12/2026, pelo responsável).** As Propostas continuam marcadas no texto
porque ainda não entraram no registro de decisões do argos-infra; valem para esta implementação.

1. **1.0.0:** PD P-01 a P-04 pela opção (a) e Propostas Q-01 a Q-07.
2. **1.1.0:** a primeira medição, com toda a suíte, não terminava em tempo útil (seção 12.2).
   Decididas a **P-05** (contêineres compartilhados por JVM) e a **P-06** (medição por módulo).
3. **1.2.0:** mesmo com a P-05, a medição com integração levaria ~10 h. Na revisão do Murilo
   Fontes ("teste de mutação de 3 h não tem cabimento") e por decisão do responsável:
   **P-07** (PIT só com testes de unidade, opção E) e **P-03 revista** (PIT como passo do `ci.yml`,
   opção a). A P-06 ficou superada e foi desfeita; a P-05 foi mantida porque acelera o
   `clean verify` e viabiliza a medição com integração sob pedido.

## 1. Contexto

A issue pede que a qualidade dos testes da API seja medida com teste de mutação (PIT) nos
módulos de negócio `sessions`, `participation`, `monitoring` e `evidence`, com um relatório
guardado para a T42 e um teste de regressão depois de alterar uma funcionalidade. O comando
de teste indicado é `./mvnw org.pitest:pitest-maven:mutationCoverage`.

O que as fontes oficiais dizem:

- O `decisoes.md`, os contratos, o glossário e o DER **não citam** teste de mutação, PIT,
  limite de *mutation score* nem limite de cobertura. A única decisão de qualidade relacionada
  é a `0312-Q12` (critérios de saída do Plano: casos Alta com PASS e ≥ 90% dos casos Média
  com PASS), que trata de casos de teste, não de mutantes.
- A Estratégia de Testes (5.5) lista para a API "JUnit 5 + Mockito + Spring Boot Test
  (propostos)" na seção 9; PIT não aparece. A seção 6.9 define regressão como "reexecutar os
  testes afetados por mudanças no código, requisitos, arquitetura ou integrações". A seção 7 pede
  maior volume em testes de unidade.
- O Plano de Testes não tem caso CT/NFR/TRN de mutação, e a issue não lista casos do Plano.

Estado do `develop` (`052572a`), verificado:

- **Todos os 978 testes ficam em `application/src/test`.** Os módulos de negócio não têm
  `src/test`; o PIT roda por módulo Maven, então precisa rodar em `application` e mutar classes
  de outros módulos (`crossModule`, disponível no `pitest-maven` 1.30.2).
- Nos módulos de negócio, o `domain` tem testes de unidade; `usecases`, `http` e `persistence`
  são verificados só por testes de integração (Spring + Testcontainers).
- Os testes de integração subiam um PostgreSQL/RabbitMQ por classe (`@Container` estático) e
  recriavam o contexto Spring (`@DirtiesContext(AFTER_CLASS)`).

## 2. Objetivo

Medir, com o PIT, a capacidade dos testes de detectar alterações no código de negócio da API,
de forma reproduzível por um comando Maven e a cada execução do CI, com um relatório guardado
para a T42 e um procedimento de regressão demonstrado, sem mudar o que os testes verificam.

## 3. Escopo

- `pitest-maven` com JUnit 5 em `application`, com `crossModule` sobre `sessions`,
  `participation`, `monitoring` e `evidence`, usando só os testes de unidade (P-07).
- Comando da issue funcionando a partir da raiz, com a pré-condição documentada (Q-05).
- Passo de PIT no `ci.yml`, depois do `clean verify`, com o artefato `pit-mutation-report` (P-03).
- Resumo guardado em `docs/quality/mutation/` para a T42 (P-02).
- Teste de regressão executado e registrado (P-01).
- PostgreSQL e RabbitMQ dos testes de integração compartilhados por JVM, com banco e vhost
  novos a cada execução de classe (P-05).
- Documentação no README e nesta spec.

## 4. Fora do escopo

- Limite mínimo de *mutation score* que falhe o build (P-04).
- Escrever testes novos para matar mutantes sobreviventes ou cobrir os `usecases` (opção D da
  análise de 08/12; sugerida como issue própria a partir do relatório).
- Mutar `auth`, `presets`, `realtime`, `reports`, `audit` e `application`.
- Alterar asserções, dados ou casos dos testes existentes; retirar `@DirtiesContext`;
  compartilhar o MinIO (só a `ReportsApiIntegrationTest` usa).
- Alterar JaCoCo, SpotBugs, Checkstyle ou Spotless.
- Ferramentas ou serviços externos (Arcmutate, Stryker, SonarQube).
- O relatório de resumo de teste em si, que é da T42 (argos-infra#21).

## 5. Rastreabilidade

| Tipo | Identificadores aplicáveis | Fonte/observação |
| --- | --- | --- |
| Requisitos funcionais | Nenhum | Tarefa de qualidade; não altera comportamento |
| Requisitos não funcionais | Nenhum específico | Nenhum RNF fala em qualidade de teste ou mutação |
| Regras de negócio | Nenhuma | A regressão usa a PT-PD-14 (horário-limite de 4 h) só como alvo da alteração temporária |
| Decisões | `0312-Q12` (contexto, critérios de saída) | Não define limite de mutação |
| Casos de teste | Nenhum caso oficial | A issue não lista casos do Plano. Os casos de validação usam o prefixo local **VM-** e não são casos oficiais |
| Estratégia | Seções 6.9 (regressão), 7 (pirâmide) e 9 (ferramentas propostas) | PIT não consta; é ferramenta proposta por esta spec |

## 6. Regras de negócio

Não aplicável: a tarefa não muda regras de negócio nem código de produção.

## 7. Requisitos técnicos

### 7.1 Plugin e versões (Q-01)

**Proposta.** `org.pitest:pitest-maven` **1.30.2** (última versão, de 05/11/2026) com a
dependência de plugin `org.pitest:pitest-junit5-plugin` **1.2.3**. Versões em propriedades no
`pom.xml` raiz, como as do JaCoCo e do SpotBugs; plugin em `pluginManagement` na raiz com
`skip=true`. O `pitest-maven` acrescenta sozinho o `junit-platform-launcher` 6.0.3 compatível com o
JUnit 6.0.3 do Spring Boot 4.

### 7.2 Onde roda (Q-02)

**Proposta.** Configuração efetiva em `application/pom.xml`, o único módulo com testes:

- `skip=false`, `crossModule=true`;
- `targetClasses` = `${pit.targetClasses}` (padrão: os quatro módulos de negócio);
- `targetTests` = `br.edu.argos.*`, menos `excludedTestClasses` = `${pit.excludedTestClasses}` (P-07);
- relatório em `application/target/pit-reports/`, sem subdiretório com data, HTML e XML.

Nos demais módulos o goal é pulado (`skip=true` herdado: "Execution of PIT should be skipped").

### 7.3 Mutadores e exclusões (Q-03)

**Proposta.** Conjunto padrão do PIT (`DEFAULTS`). Nenhuma classe alvo excluída. *Timeouts* e erros
de memória são registrados à parte (o PIT os conta como detectados).

### 7.4 Propriedades de execução (Q-04)

| Propriedade | Padrão | Uso |
| --- | --- | --- |
| `pit.targetClasses` | os quatro módulos de negócio | Restringir a medição (regressão, amostras) |
| `pit.excludedTestClasses` | classes com Spring ou contêiner (P-07) | `br.edu.argos.Nenhum` mede também com integração |
| `pit.threads` | `2` | Processos em paralelo |
| `pit.timeoutConstant` | `3000` (padrão do PIT) | `120000` na medição com integração (seção 7.10) |

O `withHistory` (histórico incremental) previsto na 1.0.0 não existe no PIT aberto (seção 7.10).

### 7.5 Comando (Q-05)

`./mvnw -B test-compile org.pitest:pitest-maven:mutationCoverage`. O PIT não compila e, sem uma
fase do ciclo de vida na mesma invocação, o reactor não resolve os módulos irmãos: o comando da
issue sozinho falha com "Could not find artifact br.edu.argos:auth:jar:0.0.1-SNAPSHOT".

### 7.6 Relatório guardado (P-02)

Resumo versionado em [`docs/quality/mutation/README.md`](../quality/mutation/README.md): data,
base, versões, comando, duração, resultado por módulo e por camada, achados, sobreviventes que
merecem atenção, regressão e como medir com integração. O HTML/XML completo sai a cada execução
do CI no artefato `pit-mutation-report` e pode ser refeito localmente.

### 7.7 CI (P-03 revista)

Passo **Teste de mutação (PIT)** no `ci.yml`, depois do `clean verify` e da publicação do JaCoCo,
com o comando da 7.5, e passo **Publicar relatório do PIT** (`actions/upload-artifact@v4`,
`pit-mutation-report`, só se o relatório existir). Sem limite de score (P-04): o passo só falha se
o PIT não rodar. `timeout-minutes` do job de 15 para 20, por folga (verify ~6 min + PIT ~1 min
no notebook). O workflow manual `mutation.yml` das versões 1.0.0/1.1.0 foi descartado: com o PIT
em ~1 min ele não se justifica, e `workflow_dispatch` só pode ser disparado depois de o arquivo
chegar à `main`, o branch padrão.

### 7.8 Só testes de unidade (P-07)

Critério: **teste de unidade é o que não sobe contexto Spring nem contêiner.** Ficam em
`pit.excludedTestClasses`: `br.edu.argos.*IntegrationTest*`, `ArgosApplicationTest`,
`ApplicationModulesTest`, `ApiErrorHandlingTest`, `OpenApiDocumentTest`,
`PostgreSQLDerConstraintsTest` e, em `security`, `ApiAuthorizationMatrixTest`, `CurrentUserTest`,
`IdentityProviderUnavailableTest`, `KeycloakResilienceHttpTest`, `OutsideLocalProfileTest`,
`ReportReservationWithoutSecretTest`, `SecurityTestJwtTest`, `SessionOwnershipFailClosedTest`,
`IssuerRequiredTest` e `SigningSecretsRequiredTest` (os dois últimos sobem a aplicação com
`SpringApplicationBuilder`). Uma classe nova que suba Spring ou contêiner deve se chamar
`*IntegrationTest` ou entrar na lista (README). Mutantes que só a integração alcança aparecem como
**sem cobertura**; o *test strength* mede a qualidade dos testes de unidade onde eles existem.

### 7.9 Contêineres compartilhados por JVM (P-05)

- `support/TestDatabase` (novo, `Startable`): um único `PostgreSQLContainer`
  (`postgres:16.6-alpine`) por JVM, encerrado pelo Ryuk no fim. Cada `start()` cria um **banco novo**
  de nome aleatório; cada `stop()` o apaga (`DROP DATABASE ... WITH (FORCE)`). Expõe `getJdbcUrl()`,
  `getUsername()` e `getPassword()`: as 15 classes trocaram só a declaração
  (`@Container static final TestDatabase POSTGRES = new TestDatabase();`).
- `support/TestBroker` (alterado): um único `RabbitMQContainer` por JVM. Cada `start()` cria um
  **vhost novo**, importa nele o `definitions.json` (a cópia byte a byte conferida pelo
  `RabbitDefinitionsCopyTest` não muda; só o campo `vhost` é trocado na cópia enviada ao contêiner)
  e cria o usuário da API com as permissões do `provision.sh` nesse vhost (`configure` vazio,
  INF-I5); `register` passa `spring.rabbitmq.virtual-host`. Cada `stop()` apaga o vhost e o
  usuário. `stopApp`/`startApp` e `pause`/`unpause` agem no broker inteiro; os testes que os usam
  já os desfazem em `finally`, e as classes de uma JVM rodam em sequência.
- O isolamento é o de antes: cada execução de classe começa com banco vazio migrado pelo Flyway e
  vhost só com a topologia; `@DirtiesContext(AFTER_CLASS)` continua.
- Exceções: a `PostgreSQLMigrationIntegrationTest` mantém contêiner próprio (cria o banco de nome
  fixo `upgrade_v1` e usa `getHost`/`getMappedPort`); o MinIO (`TestStorage`) continua por classe.

### 7.10 Ajustes registrados durante a implementação

- **`withHistory` indisponível.** No `pitest-maven` 1.30.2 a opção falha com "History has been
  enabled but no history plugin has been installed/activated": o histórico incremental passou para
  o plugin comercial da Arcmutate. A regressão reexecuta o PIT restrito à classe alterada.
- **Constante de *timeout* na medição com integração.** Com o padrão (3 000 ms), todo mutante do
  piloto de `evidence` virou `TIMED_OUT` falso (o primeiro teste de cada processo sobe o contexto
  Spring e os contêineres); com 120 000 ms, 3 mortos e 1 sobrevivente. Com só testes de unidade
  (P-07) o padrão volta a servir.
- **`parseSurefireArgLine=false`.** O `argLine` do Surefire usa `@{jacocoArgLine} @{argLine}`, que o
  PIT não resolve.
- **`dryRun`** é lido de `-Dpit.dryRun=true` (com `-DdryRun=true` o PIT roda de verdade).

### 7.11 Compatibilidade e segurança

- `./mvnw clean verify` não roda o PIT (o goal não fica ligado a nenhuma fase).
- Nenhuma alteração em código de produção, migration, dependência de produção ou módulo.
- O relatório contém só código-fonte e nomes de testes; varredura sem tokens, chaves privadas ou
  credenciais (VM-09). Os testes usam só dados sintéticos; senhas do broker e do banco continuam
  geradas por execução.

## 8. Critérios de aceitação

- **CA-01 — Medição reproduzível:** dado o repositório com Docker, quando rodo o comando da 7.5 na
  raiz, então o PIT executa só em `application`, pula os outros módulos e gera `index.html` e
  `mutations.xml` em `application/target/pit-reports/` só com classes dos quatro módulos.
- **CA-02 — Relatório guardado:** o resumo da 7.6 está em `docs/quality/mutation/` para a T42.
- **CA-03 — Regressão:** uma alteração temporária de regra é detectada pela suíte e, revertida, a
  medição da classe volta igual à linha de base.
- **CA-04 — Build preservado:** `./mvnw clean verify` verde com 978 testes, sem violações de
  Spotless, Checkstyle e SpotBugs, e com o JaCoCo publicado como antes.
- **CA-05 — CI:** o `ci.yml` roda o PIT depois do `clean verify` e publica `pit-mutation-report`.
- **CA-06 — Contêineres compartilhados:** cada JVM de teste sobe um PostgreSQL compartilhado (mais
  o da `PostgreSQLMigrationIntegrationTest`) e um RabbitMQ; os 978 testes passam sem mudança de
  asserção; o tempo de teste não piora; a mesma classe reexecutada (no PIT) dá os mesmos resultados.
- **CA-07 — Só unidade:** o PIT padrão não executa nenhuma classe da lista da 7.8.

## 9. Estratégia de testes

| Camada/tipo | Cenário | Caso | Prioridade | Estado |
| --- | --- | --- | --- | --- |
| Build | `clean verify` (978 testes, Spotless, Checkstyle, SpotBugs, JaCoCo) | VM-01 | Essencial | PASS |
| Mutação | Comando da 7.5 na raiz gera HTML e XML em `application/target/pit-reports` | VM-02 | Essencial | PASS |
| Mutação | XML só com classes de `sessions`, `participation`, `monitoring` e `evidence` | VM-03 | Essencial | PASS |
| Mutação | Módulos sem testes pulados sem erro | VM-04 | Essencial | PASS |
| Mutação | Resumo por módulo e por camada guardado (P-02) | VM-05 | Essencial | PASS |
| Regressão | Alteração da `DeadlinePolicy` detectada; medição igual após reverter (P-01) | VM-06 | Essencial | PASS |
| CI | `ci.yml` válido, com os passos do PIT (YAML conferido localmente) | VM-07 | Importante | PASS |
| CI | Execução remota e artefato `pit-mutation-report` baixável | VM-08 | Importante | A EXECUTAR (depende de push autorizado) |
| Segurança | Relatório sem credenciais nem dados pessoais | VM-09 | Essencial | PASS |
| Integração | `clean verify` com contêineres compartilhados: 2 PostgreSQL e 1 RabbitMQ na JVM | VM-10 | Essencial | PASS |
| Integração | Isolamento: mesma classe reexecutada pelo PIT com resultados idênticos | VM-11 | Essencial | PASS |
| Desempenho | Amostra `sessions.domain` com integração antes e depois da P-05 | VM-12 | Importante | PASS |
| Mutação | Só testes de unidade: nenhuma classe da 7.8 executada; duração | VM-13 | Essencial | PASS |

Não há casos do Plano de Testes listados na issue; portanto, não há testes de integração novos.

## 10. Plano de implementação

- [x] Propriedades de versão e `pluginManagement` do PIT na raiz; configuração em `application`.
- [x] Piloto com `evidence` (`crossModule`, JUnit 6, *timeout*).
- [x] Primeira medição completa com integração (interrompida: inviável, seção 12.2).
- [x] `TestDatabase` e `TestBroker` compartilhados (P-05) e troca da declaração nas classes.
- [x] Amostra antes/depois da P-05 e contagem de mutantes (`dryRun`).
- [x] Regressão (P-01).
- [x] PIT só com testes de unidade (P-07) e passo no `ci.yml` (P-03 revista); `mutation.yml` descartado.
- [x] Resumo em `docs/quality/mutation/` (P-02) e README.
- [x] `./mvnw spotless:apply`, `./mvnw clean verify` e PIT como no CI; seção 12.
- [ ] Commit, push, PR, CI remoto (VM-08) e revisão.

## 11. Dependências e decisões pendentes

### Decisões (PD)

| Item | Pergunta | Opções | Decisão |
| --- | --- | --- | --- |
| **P-01** | O que é o "teste de regressão depois de alterar uma funcionalidade"? | **(a)** Alterar temporariamente uma regra real, rodar a suíte e o PIT, registrar e reverter. (b) Também escrever testes para sobreviventes. (c) Só documentar. | **(a)**, 08/12. Sem histórico incremental (7.10): o PIT é reexecutado restrito à classe. |
| **P-02** | Onde fica o relatório para a T42? | **(a)** Resumo versionado + HTML/XML como artefato do CI. (b) Versionar o HTML. (c) Só o artefato. | **(a)**, 08/12. |
| **P-03** | Como o PIT entra no CI? | (a) Workflow manual separado. (b) Em todo PR. (c) Sem CI. | 1.0.0: (a). **Revista na 1.2.0: passo no `ci.yml` em todo push e PR**, possível porque o PIT de unidade leva ~1 min. |
| **P-04** | Limite mínimo de *mutation score*? | **(a)** Sem limite; linha de base para a T42. (b) Limite a definir. | **(a)**, 08/12. |
| **P-05** | Como deixar viável a medição com integração? | (A) Por módulo. **(B)** Contêineres por JVM com banco/vhost por execução. (C) Só `domain` e `usecases`. (D) Testes de unidade nos `usecases`. | **B (+ A)**, 08/12. D sugerida como issue própria. |
| **P-06** | Como executar e guardar a medição com integração? | (a) Por módulo, local e em matriz no CI. (b) Execução única. | (a), 08/12. **Superada pela P-07 na 1.2.0** e desfeita (sem `pit.reportsDirectory` nem matriz). |
| **P-07** | Quais testes o PIT usa? | **(E)** Só testes de unidade (sem Spring nem contêiner), minutos. (Com integração) toda a suíte, ~10 h. | **(E)**, 08/12, depois da revisão do Murilo Fontes. A medição com integração continua possível sob pedido (README). |

### Propostas (Q)

| Item | Proposta |
| --- | --- |
| Q-01 | `pitest-maven` 1.30.2 e `pitest-junit5-plugin` 1.2.3, versões em propriedades na raiz (7.1). |
| Q-02 | Configuração em `application` com `crossModule`, alvos dos quatro módulos, relatório em `application/target/pit-reports` sem data, HTML + XML (7.2). |
| Q-03 | Mutadores `DEFAULTS`; nenhuma exclusão de classe alvo; *timeouts* registrados à parte (7.3). |
| Q-04 | Propriedades `pit.targetClasses`, `pit.excludedTestClasses`, `pit.threads` (2) e `pit.timeoutConstant` (3000) (7.4). |
| Q-05 | Comando `./mvnw -B test-compile org.pitest:pitest-maven:mutationCoverage` (7.5). |
| Q-06 | Resumo em `docs/quality/mutation/` e artefato `pit-mutation-report` (7.6, 7.7). |
| Q-07 | Casos de validação locais VM-01..VM-13, sem criar casos oficiais (seção 9). |

### Dependências

| Item | Tipo | Efeito | Estado |
| --- | --- | --- | --- |
| #21 (T40) | Dependência | JaCoCo/SpotBugs e o CI que continuam verdes | Integrada (PR #41) |
| argos-infra#21 (T42) | Consumidora | Usa o resumo guardado | Aberta |
| #15 (T23) | Contexto | `evidence` tem só 4 mutantes até a T23 | Aberta |
| Issue a criar | Sugestão | Testes de unidade dos `usecases` (369 de 379 mutantes sem cobertura de unidade) | A decidir pela equipe |

## 12. Registro de implementação e validação

### 12.1 Resumo

| Campo | Registro |
| --- | --- |
| Arquivos modificados | `pom.xml` (versões, propriedades `pit.*`, `pluginManagement` com `skip`); `application/pom.xml` (configuração do PIT); `.github/workflows/ci.yml` (passos do PIT, *timeout* 20); `application/src/test/java/br/edu/argos/support/TestDatabase.java` (novo); `support/TestBroker.java` (broker compartilhado, vhost por execução); 15 classes de teste (só a declaração do PostgreSQL e o import): `AuditIntegrationTest`, `EventBatchApiIntegrationTest`, `EventBrokerOutageIntegrationTest`, `ComputerSwitchIntegrationTest`, `HeartbeatApiIntegrationTest`, `ParticipationApiIntegrationTest`, `PostgreSQLDerConstraintsTest`, `ReportDataApiIntegrationTest`, `ReportGenerationReservationsIntegrationTest`, `ReportReservationHttpIntegrationTest`, `PresetsApiIntegrationTest`, `RealtimeApiIntegrationTest`, `ReportsApiIntegrationTest`, `HistoryAndCoordinationIntegrationTest`, `SessionsApiIntegrationTest`; `README.md`; `docs/quality/mutation/README.md` (novo); esta spec e o índice. Nenhum código de produção alterado |
| Comandos executados | `./mvnw -B spotless:apply`; `./mvnw -B clean verify`; `./mvnw -B test-compile org.pitest:pitest-maven:mutationCoverage` (igual ao CI); amostras e regressão com `-Dpit.targetClasses`; contagem com `-Dpit.dryRun=true`; regressão com `./mvnw test` |
| Testes executados | `clean verify` completo (978); PIT completo só com unidade; PIT com integração em amostras; regressão |
| Resultados observados | Antes da mescla (base `052572a`): `clean verify` BUILD SUCCESS em 6 min 4 s, `Tests run: 978, Failures: 0, Errors: 0, Skipped: 0`, SpotBugs `BugInstance size is 0`; PIT 1 117 mutantes, 26,9% / 88,3%, 1 min 6 s. Depois da mescla com o `develop` `9286fe3` (linha de base oficial): PIT **1 306 mutantes, 322 detectados, 47 sobreviventes, 937 sem cobertura, *mutation score* 24,7%, *test strength* 87,3%, 1 min 9 s**; `clean verify` `Tests run: 981, Failures: 0, Errors: 1` (seção 12.6) |
| Evidências disponíveis | `docs/quality/mutation/README.md`; logs locais no scratchpad da sessão (não versionados): `final-verify.log`, `final-pit.log`, amostras, regressão e contagem |
| Defeitos encontrados | Nenhum defeito de produção. Pontos de atenção de qualidade de teste (sobreviventes em `HmacSecretConfiguration`, `ChainVerification`, `EventChainHmac`, `Blacklist`, `CanonicalJson`/`EcmaScriptNumber`) no resumo |
| Limitações | `EvidenceIntegrationTest` (T23) não roda neste notebook: falha de ambiente, igual no `develop` puro (seção 12.6). Medição sem os testes de integração (P-07): mutantes alcançados só por integração contam como sem cobertura. CI remoto e artefato (VM-08) pendentes de push. Aviso de dependência `reports` duplicada no `dependencyManagement` do POM raiz já existia no `develop`, fora do escopo |

### 12.2 Histórico das medições (08/12)

| Medição | Configuração | Resultado |
| --- | --- | --- |
| Piloto `evidence` | integração, *timeout* padrão | 2 mutantes, todos `TIMED_OUT` falsos (processo reiniciado a cada ~36 s) |
| Piloto `evidence` | integração, `timeoutConstant` 180 000 | 4 mutantes: 3 mortos, 1 sobrevivente, 6 min 49 s |
| Completa, 1ª tentativa | integração, contêiner por classe | Interrompida a pedido depois de ~1 h 10 min de mutação: 138 unidades, processos de mais de 1 h numa unidade, RAM livre ~500 MB |
| Amostra `sessions.domain` | integração, contêiner por classe | 38 mutantes, 36 mortos (94,7%); cobertura 5 min 19 s, mutação 31 min 53 s, total 37 min 13 s; 7,97 testes por mutante |
| Amostra `sessions.domain` | integração, P-05 | Mesmos 38 mutantes com **status idênticos um a um**; cobertura 4 min 27 s, mutação 20 min 52 s (−35%), total 25 min 19 s |
| Contagem (`dryRun`) | todos os alvos | 1 117 mutantes: `sessions` 298, `participation` 421, `monitoring` 394, `evidence` 4; estimativa com integração ~10 h (2 processos) |
| Completa | **só unidade (P-07)** | 1 117 mutantes em 1 min 6 s; 917 execuções de teste (0,82 por mutante) |

### 12.3 Contêineres compartilhados (VM-10, VM-11)

- `clean verify` antes (07/12): 16 PostgreSQL (um por classe), 6 RabbitMQ e 1 MinIO; soma dos tempos do Surefire
  332 s. Depois: **2 PostgreSQL** (compartilhado + o da migração), **1 RabbitMQ** e 1 MinIO
  ("Creating container for image" no log); soma 280 s; build 6 min 4 s a 6 min 9 s.
- Isolamento: no PIT, a mesma classe roda uma vez por mutante na mesma JVM; a amostra
  `sessions.domain` antes e depois da P-05 teve os 38 status idênticos.

### 12.4 Regressão (VM-06)

1. `DeadlinePolicy.MAX_AFTER_START` de `Duration.ofHours(4)` para `Duration.ofHours(5)`.
2. `./mvnw -B -o test`: `Tests run: 978, Failures: 4`: `SessionsApiIntegrationTest.alterarHorarioLimite`
   (400 esperado, 200 obtido), `SessionsApiIntegrationTest.ct013CriarSessaoSemCampoObrigatorio`
   (400 esperado, 201 obtido), `SessionTest.acceptsTheDeadlineUpToFourHoursAndRejectsPastOrLater` e
   `SessionTest.countsTheLimitFromTheStartOnceStarted`.
3. Arquivo restaurado; `git diff` vazio.
4. PIT restrito à `DeadlinePolicy`: com integração (7 min 58 s) e só com unidade, os 2 mutantes
   mortos, iguais à linha de base, pelo `SessionTest`.

### 12.5 Segurança (VM-09)

Varredura do relatório por JWT (`eyJ...`), chaves privadas, tokens do GitHub e chaves AWS: nenhum
achado. Único e-mail: `20231234@lab.local`, exemplo sintético do Javadoc de `WindowsUser`.

### 12.6 Mescla com o `develop` (T23) em 08/12

Depois do push da branch, o `develop` recebeu o PR #54 (T23, módulo `evidence`). O `origin/develop`
(`9286fe3`) foi **mesclado** na branch (sem reescrever o histórico publicado), sem conflitos. A
`EvidenceIntegrationTest` nova recebeu a mesma troca de declaração (`TestDatabase`) e já está
coberta pelo glob `*IntegrationTest*` da P-07; a conferência de todas as classes com Spring ou
contêiner contra os globs não achou nenhuma fora da lista.

- PIT: 1 306 mutantes (`evidence` passou de 4 para 175), 24,7% de score e 87,3% de *test strength*,
  em 1 min 9 s. É a linha de base do resumo em `docs/quality/mutation/README.md`.
- `clean verify`: `Tests run: 981, Failures: 0, Errors: 1`. O erro é da `EvidenceIntegrationTest`:
  "Falha no build do MinIO" no alvo `client` (`git clone --branch ""`: `MINIO_VERSION` vazio). Este
  notebook não tem `buildx`, e o builder clássico do Docker constrói todos os estágios até o alvo,
  inclusive o `minio-builder`, que precisa de `MINIO_VERSION`, não passado no build do `client`
  pelo `TestStorage`; com BuildKit (CI do GitHub) o estágio não é construído. **Mesma falha no
  `develop` puro** (`9286fe3`, worktree separado, só esse teste: `Tests run: 1, Errors: 1`, mesmo
  log). Não é causada pela T41 e fica fora do escopo; o CI remoto confirma.

## 13. Definition of Done

- [x] Escopo implementado sem alterações fora da issue (ampliações P-05 e P-07 aprovadas).
- [x] CA-01 a CA-04, CA-06 e CA-07 atendidos localmente; CA-05 configurado (VM-08 pendente).
- [x] Testes aplicáveis executados e registrados com evidência.
- [x] Rastreabilidade, documentação e decisões atualizadas.
- [x] Compatibilidade, segurança e privacidade revisadas.
- [ ] CI remoto, revisão e aprovação da equipe registradas.
- [ ] Propostas e PD registradas no `decisoes.md` do argos-infra.
