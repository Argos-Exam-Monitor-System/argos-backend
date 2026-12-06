# SPEC-021 — JaCoCo e análise estática no CI

## Metadados

| Campo | Valor |
|---|---|
| Repositório | argos-backend |
| Issue | #21 |
| Tarefa | T40-backend |
| Tipo | Feature |
| Status | APROVADA |
| Versão | 1.0 |
| Responsável | @vix-git |
| Sprint | Sprint 5 |
| Estimativa | 1 SP |
| Dificuldade | Baixa |
| Frente | Qualidade |
| Dependência | #5 — T03-backend |
| Branch | feature/jacoco-spotbugs-ci |
| Branch de destino | develop |

Issue oficial: https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/21

## 1. Contexto

O backend do ARGOS possui integração contínua estabelecida pela T03-backend, utilizando Maven e GitHub Actions.

O projeto possui arquitetura modular, testes automatizados e ferramentas de verificação de qualidade, incluindo Checkstyle e Spotless.

A T40-backend complementa essa infraestrutura com medição de cobertura de testes e análise estática de possíveis defeitos no código Java.

## 2. Objetivo

Integrar JaCoCo e SpotBugs ao processo de build e ao CI existente, disponibilizando relatórios de cobertura a cada execução válida e impedindo a aprovação de código com violações detectadas pelas verificações obrigatórias.

## 3. Escopo

- Configurar o JaCoCo no projeto Maven multimódulo.
- Coletar cobertura dos testes automatizados.
- Gerar relatório de cobertura consolidado.
- Disponibilizar relatórios HTML e XML.
- Publicar o relatório como artefato do GitHub Actions.
- Configurar SpotBugs.
- Integrar SpotBugs ao ciclo de verificação Maven.
- Preservar Checkstyle, Spotless e testes existentes.
- Garantir falha do CI quando SpotBugs detectar uma violação abrangida pela configuração.
- Executar testes positivos e negativos.
- Atualizar documentação e registrar evidências.

## 4. Fora do escopo

- Testes de mutação, previstos na T41-backend.
- Configuração do PIT/PITest.
- Definição arbitrária de porcentagem mínima de cobertura.
- Introdução de SonarQube ou serviços externos de qualidade.
- Refatorações arquiteturais sem relação com a tarefa.
- Implementação de novos requisitos funcionais.
- Alterações no modelo relacional ou nas migrations existentes.
- Alterações em outros repositórios.
- Reimplementação do CI já estabelecido pela T03-backend.

## 5. Rastreabilidade

| Referência | Relação |
|---|---|
| Issue #21 | Origem da especificação |
| Issue #5 / T03-backend | CI existente |
| Issue #8 / T49 | Atualização das versões do backend |
| T41-backend | Testes de mutação, fora do escopo |
| T42 | Registro das evidências de teste |
| AGENTS.md | Diretrizes de desenvolvimento |
| Estratégia de Testes | Qualidade e verificações automatizadas |

Não inventar identificadores oficiais de requisitos ou casos do Plano de Testes.

## 6. Requisitos técnicos

### RT-01 — Diagnóstico do projeto

Antes da implementação, identificar:

- Versão efetiva do Java.
- Versão do Spring Boot.
- Versão do Spring Modulith.
- Versão do Maven.
- Módulos existentes.
- Configuração de Surefire e Failsafe.
- Configuração de Checkstyle e Spotless.
- Workflow atual do GitHub Actions.
- Testes unitários e de integração existentes.
- Configuração atual do JaCoCo e SpotBugs, caso já existam.

Preservar as convenções estabelecidas nas tarefas anteriores.

### RT-02 — Compatibilidade

Selecionar versões estáveis do jacoco-maven-plugin e spotbugs-maven-plugin compatíveis com o Java e com as dependências efetivamente utilizadas.

Versionar explicitamente os plugins conforme a estratégia de gerenciamento de versões do projeto.

Não atualizar Spring Boot, Spring Modulith, JUnit, Java ou outras dependências sem necessidade comprovada e aprovação.

### RT-03 — JaCoCo

Configurar o plugin:

org.jacoco:jacoco-maven-plugin

Integrar o agente do JaCoCo ao ciclo de execução dos testes.

Utilizar o objetivo prepare-agent ou mecanismo equivalente oficialmente suportado.

As configurações deverão:

- Instrumentar o código Java executado pelos testes.
- Coletar dados de cobertura.
- Preservar argumentos de JVM existentes.
- Preservar configurações de Surefire e Failsafe.
- Contabilizar testes de integração efetivamente executados.
- Evitar sobrescrita indevida dos dados de cobertura.
- Funcionar durante a execução normal do Maven.

Não desabilitar testes para facilitar a geração do relatório.

### RT-04 — Cobertura multimódulo

O relatório deverá representar o código de produção dos módulos existentes.

Considerar que testes executados no módulo application podem exercitar classes dos demais módulos.

Utilizar report-aggregate ou uma estratégia equivalente que preserve essa cobertura entre módulos.

Preferir uma solução simples e compatível com a estrutura atual.

Caso necessário, criar um módulo exclusivamente técnico para agregação de cobertura, sem introduzir um novo módulo funcional do Spring Modulith.

Se a agregação for realizada em application, garantir que o próprio código de produção de application também seja incluído.

Não calcular a cobertura global utilizando média aritmética dos percentuais individuais dos módulos.

Verificar que as classes e pacotes relevantes realmente aparecem no relatório.

### RT-05 — Formatos do relatório

Gerar pelo menos:

- Relatório HTML navegável.
- Relatório XML com métricas de cobertura.

O relatório deverá disponibilizar, quando aplicável:

- Cobertura de instruções.
- Cobertura de linhas.
- Cobertura de branches.
- Cobertura de métodos.
- Cobertura de classes.

Documentar o caminho efetivo dos arquivos gerados.

Não versionar arquivos gerados em target/.

### RT-06 — Política de cobertura

A issue exige medição e disponibilização de cobertura, mas não estabelece porcentagem mínima.

Portanto:

- Registrar a cobertura observada.
- Não estabelecer limite mínimo arbitrário.
- Não reprovar o build exclusivamente por baixa cobertura.
- Não excluir classes apenas para aumentar artificialmente a porcentagem.

Qualquer exclusão tecnicamente necessária deverá ser específica, justificada e documentada.

### RT-07 — SpotBugs

Configurar o plugin:

com.github.spotbugs:spotbugs-maven-plugin

A análise deverá abranger o código de produção dos módulos Java existentes.

Configurar a execução do objetivo check no ciclo Maven, preferencialmente na fase verify.

O build deverá falhar quando forem detectados defeitos abrangidos pela configuração adotada.

Utilizar configuração explícita de falha, sem mascarar violações.

Definir e justificar o nível de esforço e o threshold da análise.

Preferir uma configuração rigorosa, compatível com o código existente e adequada ao escopo da tarefa.

### RT-08 — Tratamento de violações

Caso o SpotBugs identifique problemas existentes:

- Identificar classe, método, categoria e motivo.
- Diferenciar defeitos reais de falsos positivos.
- Corrigir problemas simples diretamente relacionados à análise.
- Preservar o comportamento funcional.
- Executar testes de regressão após as correções.

Não realizar refatorações extensas fora da tarefa.

Caso uma correção relevante ultrapasse o escopo, registrar o bloqueador.

Filtros de exclusão deverão ser específicos e justificados.

Não utilizar exclusões genéricas, supressões indiscriminadas, failOnError=false ou configurações destinadas exclusivamente a produzir um CI verde.

### RT-09 — Checkstyle e Spotless

Preservar as verificações existentes.

Confirmar que continuam sendo executadas no build e no CI.

Não substituir Checkstyle ou Spotless por SpotBugs, pois as ferramentas possuem responsabilidades diferentes.

Não reduzir a severidade das verificações existentes sem justificativa aprovada.

### RT-10 — Integração Maven

A execução principal de referência deverá permanecer:

```bash
./mvnw clean verify
```

Esse comando deverá executar:

- Compilação.
- Testes unitários.
- Testes de integração configurados.
- Verificações arquiteturais existentes.
- Checkstyle.
- Spotless.
- SpotBugs.
- Geração dos relatórios JaCoCo.

Não introduzir execução duplicada desnecessária da suíte de testes.

Confirmar a ordem efetiva das etapas no reactor Maven.

### RT-11 — GitHub Actions

Adaptar o workflow existente.

Preservar:

- Eventos de execução.
- Branches monitoradas.
- Nome dos checks existentes.
- Configuração do Java.
- Cache de dependências.
- Disponibilidade de Docker para Testcontainers.
- Permissões mínimas.
- Proteções de branches estabelecidas anteriormente.

Não criar um workflow concorrente sem justificativa.

Não utilizar continue-on-error para permitir aprovação de uma verificação obrigatória que falhou.

### RT-12 — Publicação de artefatos

Utilizar a ação oficial actions/upload-artifact, em versão suportada pelo GitHub Actions.

Nome sugerido:

jacoco-coverage-report

Publicar o diretório completo do relatório HTML, incluindo seus recursos auxiliares, e o relatório XML.

O artefato deverá estar disponível em todas as execuções normais que concluírem a geração da cobertura.

Se o build passar, a ausência do relatório deverá ser tratada como falha, e não como sucesso silencioso.

Em caso de falha posterior à geração, publicar o relatório disponível sem mascarar o erro original.

Quando uma falha de compilação ou de testes impedir a geração completa, registrar a limitação e preservar os resultados parciais existentes quando tecnicamente possível.

Não fabricar relatórios vazios para atender à exigência de artefato.

Não expor tokens, credenciais ou configurações sensíveis.

### RT-13 — Teste negativo do SpotBugs

Introduzir temporariamente um defeito Java detectável pelo SpotBugs.

O código de teste deverá:

- Compilar corretamente.
- Atender ao Checkstyle e Spotless.
- Não provocar falhas nos testes existentes.
- Ser detectado especificamente pelo SpotBugs.
- Produzir código de saída diferente de zero no build.

Sugestão de categoria: desreferenciamento de referência nula.

Executar o teste em ambiente de trabalho isolado ou por meio de fixture temporária.

Remover o código propositalmente defeituoso após a validação.

Para comprovação remota, utilizar um PR de teste controlado.

Não integrar o defeito à develop.

### RT-14 — Documentação

Atualizar o README com:

- Finalidade do JaCoCo.
- Finalidade do SpotBugs.
- Como executar as verificações localmente.
- Caminho do relatório HTML.
- Caminho do relatório XML.
- Como interpretar as métricas.
- Como acessar os artefatos no GitHub Actions.
- Como reproduzir a falha do SpotBugs.
- Limitações conhecidas.

Atualizar esta especificação e o índice conforme os resultados observados.

## 7. Critérios de aceitação

### CA-01 — Cobertura automática

Dado o backend configurado,

Quando o comando Maven de verificação for executado,

Então os testes deverão produzir dados reais de cobertura.

### CA-02 — Cobertura multimódulo

Dado um teste de integração que execute código de outro módulo,

Quando o relatório agregado for gerado,

Então essa execução deverá ser contabilizada corretamente.

### CA-03 — Relatórios

Dada uma execução normal bem-sucedida,

Quando o build terminar,

Então os relatórios HTML e XML deverão existir e possuir dados reais.

### CA-04 — Artefato remoto

Dada uma execução bem-sucedida do GitHub Actions,

Quando o workflow terminar,

Então o relatório deverá estar disponível para download na seção Artifacts.

### CA-05 — Análise estática

Dado código sem violações abrangidas pela configuração,

Quando o build executar,

Então SpotBugs e Checkstyle deverão passar.

### CA-06 — Detecção de defeito

Dado código Java compilável contendo um defeito detectável pelo SpotBugs,

Quando a análise executar,

Então o build deverá falhar por causa do SpotBugs.

### CA-07 — Teste remoto negativo

Dado um PR de teste contendo um defeito detectável pelo SpotBugs,

Quando o CI executar,

Então o workflow deverá falhar.

### CA-08 — Regressão

Dado o projeto com JaCoCo e SpotBugs integrados,

Quando os testes existentes forem executados,

Então as funcionalidades anteriores deverão continuar funcionando.

### CA-09 — Revisão e integração

O PR deverá apresentar testes e análise estática aprovados, relatório de cobertura disponível, revisão de outro integrante e integração à develop.

## 8. Estratégia de testes

| ID | Cenário | Resultado esperado |
|---|---|---|
| VT-001 | Compilar todos os módulos | Sucesso |
| VT-002 | Executar testes existentes | Sucesso |
| VT-003 | Gerar dados JaCoCo | Dados reais |
| VT-004 | Gerar relatório HTML | Disponível |
| VT-005 | Gerar relatório XML | Disponível |
| VT-006 | Verificar cobertura multimódulo | Módulos contabilizados |
| VT-007 | Verificar cobertura de testes entre módulos | Contabilizada |
| VT-008 | Executar Checkstyle | Sucesso |
| VT-009 | Executar Spotless | Sucesso |
| VT-010 | Executar SpotBugs com código válido | Sucesso |
| VT-011 | Introduzir defeito temporário | SpotBugs detecta |
| VT-012 | Verificar código de saída do build negativo | Diferente de zero |
| VT-013 | Remover defeito e repetir build | Sucesso |
| VT-014 | Executar CI remoto com código válido | Verde |
| VT-015 | Baixar artefato do JaCoCo | Disponível |
| VT-016 | Abrir PR com defeito controlado | CI vermelho por SpotBugs |
| VT-017 | Confirmar regressão das verificações existentes | Sucesso |
| VT-018 | Inspecionar arquivos e logs | Sem credenciais expostas |

Os identificadores VT são exclusivos desta especificação e não representam casos oficiais do Plano de Testes.

Registrar resultado esperado, resultado observado, comando utilizado, evidência e status.

## 9. Plano de implementação

- [x] Ler AGENTS.md.
- [x] Conferir issue #21.
- [x] Confirmar dependência #5.
- [x] Inspecionar POMs e workflow atual.
- [x] Identificar configuração de testes.
- [x] Selecionar versões compatíveis dos plugins.
- [x] Configurar JaCoCo.
- [x] Configurar agregação da cobertura.
- [x] Configurar SpotBugs.
- [x] Preservar Checkstyle e Spotless.
- [x] Executar build inicial.
- [x] Tratar eventuais violações.
- [x] Adaptar workflow existente.
- [x] Configurar publicação do artefato.
- [x] Executar teste negativo local.
- [x] Remover defeito temporário.
- [x] Executar build final.
- [x] Atualizar README.
- [x] Registrar evidências para T42.
- [ ] Abrir PR.
- [ ] Confirmar CI verde.
- [ ] Conferir artefato remoto.
- [ ] Executar PR de teste negativo.
- [ ] Obter revisão.
- [ ] Integrar à develop.

## 10. Dependências

Dependência formal:

- Issue #5 — T03-backend.

Contexto técnico:

- Versões efetivas do backend após T49.
- Configuração Maven multimódulo.
- Docker disponível para os testes de integração.
- Workflow de CI existente.

Não introduzir dependências desnecessárias de outras tarefas.

## 11. Registro de implementação

| Item | Valor |
|---|---|
| Versão JaCoCo | 0.8.16 |
| Versão SpotBugs Maven Plugin | 4.10.5.0 (motor 4.10.5) |
| Estratégia de agregação | `application:report-aggregate`, com `includeCurrentProject=true`; sem módulo adicional |
| Caminho do relatório HTML | `application/target/site/jacoco-aggregate/index.html` |
| Caminho do relatório XML | `application/target/site/jacoco-aggregate/jacoco.xml` |
| Nome do artefato | `jacoco-coverage-report` |
| Workflow modificado | `.github/workflows/ci.yml`, workflow `CI`, job `verify` |
| Threshold SpotBugs | `Low`; esforço `Max`; `failOnError=true`; zero violações permitidas |

### Diagnóstico anterior e decisões técnicas (04/12/2026)

- Início: branch `feature/jacoco-spotbugs-ci`, HEAD `156cdff`, árvore limpa.
  Nenhuma outra branch/repositório foi modificada. SPEC em `APROVADA` (mantido).
- Descrição original da issue #21 consultada por `gh issue view 21 --repo
  Argos-Exam-Monitor-System/argos-backend --json title,body,state,url`: pede relatório
  JaCoCo no CI/artefato, Checkstyle e SpotBugs, PR negativo, CI verde, revisão e merge.
  Todos esses itens estão contemplados nesta spec; os passos remotos permanecem pendentes.
- Dependência #5 consultada pelo mesmo comando: `CLOSED`, checklists de proteção
  concluídos pelo responsável. CI presente desde `9df6e3a`. Não se tentou push direto
  nem se alteraram proteções para revalidar o processo administrativo da T03.
- T49/#8: `CLOSED`; PR #29 integrado em `f5fad07`. Diff inspecionado: Boot 4.1.2,
  Modulith 2.1.2, starters MVC/Flyway, JPA, ADR 0002 e JUnit 6. Nenhuma versão dessas
  dependências foi alterada nesta implementação.
- Lidos integralmente AGENTS, SPEC-021 e os nove POMs, além do workflow existente,
  Wrapper, Checkstyle, README, testes e referências locais de `argos-infra/docs/project`
  (decisões, contratos, glossário e estratégia de testes). Pendências funcionais não
  afetam esta configuração de qualidade.
- Ambiente: OpenJDK Ubuntu 21.0.13.1; `./mvnw -version`: Maven 3.9.11. POM efetivo
  por herança do Boot: JUnit Jupiter 6.0.3, Surefire/Failsafe 3.5.6. Failsafe só
  gerenciado, sem ativação; testes unitários/integração `*Test` executados pelo Surefire
  em `application`. Sem argumentos JVM prévios ou configuração local de forks.
- Oito módulos Java: `auth`, `sessions`, `presets`, `participation`, `events`,
  `evidence`, `realtime`, `application`. `application` depende dos sete; `presets`
  depende de `auth`. Raiz é agregador POM. Sem JaCoCo/SpotBugs anteriores.
- Preservados Checkstyle plugin 3.6.0/motor 10.21.4 e Spotless 2.46.1/Google Java
  Format 1.25.2 em `validate`, testes JUnit, PostgreSQL 16.6-alpine/Testcontainers,
  Spring Modulith e todas as dependências funcionais/migrations.
- JaCoCo estável 0.8.16 e SpotBugs plugin estável 4.10.5.0 selecionados conforme
  documentação oficial e confirmados pela resolução/execução Maven com Java 21.
  Fontes: [releases JaCoCo](https://www.jacoco.org/jacoco/trunk/doc/changes.html),
  [agregação](https://www.jacoco.org/jacoco/trunk/doc/report-aggregate-mojo.html),
  [agente/argumentos JVM](https://www.jacoco.org/jacoco/trunk/doc/prepare-agent-mojo.html),
  [SpotBugs check](https://spotbugs.github.io/spotbugs-maven-plugin/check-mojo.html) e
  [ação oficial de artefatos](https://github.com/actions/upload-artifact).
- Agente em `initialize`, `jacocoArgLine` separado de `argLine`, avaliação tardia
  em Surefire/Failsafe e `append=true`: sem sobrescrever argumentos/dados entre fases.
  Failsafe permanece inativo; caso ativado futuramente, usa o mesmo agente e preserva
  dados. `clean` impede misturar builds distintos.
- Reactor: raiz → auth → sessions → presets → participation → events → evidence →
  realtime → application. Em cada JAR: validate (estilo), initialize (agente), compile,
  test (Surefire), package, verify (relatório local e SpotBugs). Em application, o
  agregado roda depois do relatório local e antes do SpotBugs, usando classes próprias
  e dependências em escopo compile, com todos os `.exec` disponíveis. Não há média de
  percentuais, exclusões, mínimo de cobertura nem novo módulo funcional/técnico.
- Workflow preserva nome `CI`, check/job `verify`, eventos push/pull_request sem filtro,
  Java 21, cache, permissões `contents: read`, runner e timeout de 15 minutos. Uma
  checagem obrigatória exige HTML/XML não vazios após build verde. Upload v4 usa
  `if: !cancelled()` combinado à existência de cobertura, sem `continue-on-error`.
  Publica relatórios locais, agregado e `.exec` produzidos mesmo após falhas. Falhas
  anteriores ao agregado deixam somente dados parciais; sem dados não há artefato.
  O upload não transforma falha do Maven em sucesso nem fabrica relatórios.
- Primeira tentativa restrita falhou antes da análise por cache `~/.m2` somente leitura.
  Validações foram repetidas com permissão para Maven/cache/rede e Docker. Primeiro
  build completo alcançou SpotBugs de `presets` e falhou por 20 avisos de exposição
  de listas; registro dos ajustes abaixo. Falhas de diagnóstico não são PASS.

### Apontamentos existentes e correções

Foram encontrados 81 apontamentos: 20 em `presets` e 61 em `application`.
Os demais módulos não apresentaram violações. Nenhum filtro ou supressão foi mantido.

| Categoria | Local/método | Ocorrências | Tratamento |
| --- | --- | ---: | --- |
| `EI_EXPOSE_REP` / `EI_EXPOSE_REP2` | `presets.http.dto.PresetDtos.Preset.items`, `PresetRequest.items` (construtores/acessores) | 4 | Cópias estruturais não modificáveis; preservar null e elementos null para Bean Validation. |
| `EI_EXPOSE_REP` / `EI_EXPOSE_REP2` | `presets.http.dto.SharedSchemas.RecognitionRules`: processNames, originalNames, signers, commandLineContains, domains, urls, extensionIds, windowTitles (construtor/acessores) | 16 | Cópias das oito listas, sem alterar o JSON nem campos opcionais. |
| `EI_EXPOSE_REP` / `EI_EXPOSE_REP2` | `contract.common.CommonDtos.Page`: items (construtor/acessores) | 2 | Cópias estruturais não modificáveis, preservando null e ordem. |
| `EI_EXPOSE_REP` / `EI_EXPOSE_REP2` | `contract.common.CommonDtos.RecognitionRules`: commandLineContains, domains, extensionIds, originalNames, processNames, signers, urls, windowTitles (construtor/acessores) | 16 | Cópias estruturais não modificáveis, preservando null e ordem. |
| `EI_EXPOSE_REP` / `EI_EXPOSE_REP2` | `contract.connection.ConnectionDtos.ClientEvent`: data (construtor/acessores) | 2 | Cópias estruturais não modificáveis, preservando null e ordem. |
| `EI_EXPOSE_REP` / `EI_EXPOSE_REP2` | `contract.connection.ConnectionDtos.EventBatchRequest`: events (construtor/acessores) | 2 | Cópias estruturais não modificáveis, preservando null e ordem. |
| `EI_EXPOSE_REP` / `EI_EXPOSE_REP2` | `contract.connection.ConnectionDtos.JwkSet`: keys (construtor/acessores) | 2 | Cópias estruturais não modificáveis, preservando null e ordem. |
| `EI_EXPOSE_REP` / `EI_EXPOSE_REP2` | `contract.connection.ConnectionDtos.SignedBlacklist`: items (construtor/acessores) | 2 | Cópias estruturais não modificáveis, preservando null e ordem. |
| `EI_EXPOSE_REP` / `EI_EXPOSE_REP2` | `contract.enrollment.EnrollmentDtos.InitialState`: browserExtensions, monitors, programs, vscodeExtensions (construtor/acessores) | 8 | Cópias estruturais não modificáveis, preservando null e ordem. |
| `EI_EXPOSE_REP` / `EI_EXPOSE_REP2` | `contract.enrollment.EnrollmentDtos.NetworkInfo`: interfaces (construtor/acessores) | 2 | Cópias estruturais não modificáveis, preservando null e ordem. |
| `EI_EXPOSE_REP` / `EI_EXPOSE_REP2` | `contract.event.EventDtos.EventView`: data (construtor/acessores) | 2 | Cópias estruturais não modificáveis, preservando null e ordem. |
| `EI_EXPOSE_REP` / `EI_EXPOSE_REP2` | `contract.internal.InternalDtos.ParticipantReportData`: alerts, timeline (construtor/acessores) | 4 | Cópias estruturais não modificáveis, preservando null e ordem. |
| `EI_EXPOSE_REP` / `EI_EXPOSE_REP2` | `contract.internal.InternalDtos.ReportParticipant`: computers (construtor/acessores) | 2 | Cópias estruturais não modificáveis, preservando null e ordem. |
| `EI_EXPOSE_REP` / `EI_EXPOSE_REP2` | `contract.internal.InternalDtos.SessionReportData`: alerts, participants (construtor/acessores) | 4 | Cópias estruturais não modificáveis, preservando null e ordem. |
| `EI_EXPOSE_REP` / `EI_EXPOSE_REP2` | `contract.internal.InternalDtos.TimelineEntry`: data (construtor/acessores) | 2 | Cópias estruturais não modificáveis, preservando null e ordem. |
| `EI_EXPOSE_REP` / `EI_EXPOSE_REP2` | `contract.participation.ParticipationDtos.Participation`: connections (construtor/acessores) | 2 | Cópias estruturais não modificáveis, preservando null e ordem. |
| `NP_NULL_ON_SOME_PATH_FROM_RETURN_VALUE` | `config.ApiExceptionHandler.isArgosType` e lambda de `handleErrorResponseException` | 2 | Referências locais estáveis para type/properties, sem repetir getters nullable. |
| `NP_NULL_ON_SOME_PATH_FROM_RETURN_VALUE` | `config.SessionAccess.decide`, decisões professor/coordenador | 2 | Referências locais e negação explícita se a API de autorização retornar null. |
| `THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION` | `config.HttpSecurityConfiguration`: apiDocumentationSecurityFilterChain, apiSecurityFilterChain, closedRoutesSecurityFilterChain, securityFilterChain | 4 | Remoção de throws Exception desnecessário. `javap` em Spring Security config 7.1.2 confirma `AbstractSecurityBuilder.build()` sem checked exception. |
| `VA_FORMAT_STRING_USES_NEWLINE` | `contract.report.ReportController.blankPdf`, lambda dos offsets | 1 | LF literal fora de String.format; preserva os bytes e offsets do PDF, inclusive no Windows. |

As cópias de coleções são estruturais: os valores arbitrários em `Map<String,Object>`
continuam sendo os próprios objetos recebidos; não há conversão recursiva de JSON.
A mudança impede alterar a coleção por alias ou pelo acessor; não introduz novas regras
funcionais nem rejeita valores anteriormente aceitos pela desserialização/validação.
Cinco testes de regressão adicionais verificam isolamento das listas/mapas, recusa de
mutação por acessores e preservação de null/Bean Validation. A suíte existente cobre
contrato OpenAPI, matriz de autorização e integrações PostgreSQL após as correções.

### Resultados (execução local de 04/12/2026)

Resultado esperado, observado e evidência são registrados por cenário abaixo. Os IDs
VT pertencem exclusivamente a esta spec, sem criação de casos oficiais do Plano.
`final` = `/tmp/argos-spec021-final.log`; `negativo` =
`/tmp/argos-spec021-negative.log`. Comando de ambos: `./mvnw clean verify`.

| ID | Esperado | Observado / evidência | Status |
| --- | --- | --- | --- |
| VT-001 | Compilar todos os módulos | Reactor completo SUCCESS no log final; oito JARs e agregador. | PASS |
| VT-002 | Testes existentes aprovados | 673 existentes + 5 novos = 678; zero falhas, erros e ignorados; XML Surefire. | PASS |
| VT-003 | Dados reais JaCoCo | `application/target/jacoco.exec` não vazio; log de carregamento no agregado. | PASS |
| VT-004 | HTML disponível | `application/target/site/jacoco-aggregate/index.html` não vazio e recursos locais presentes. | PASS |
| VT-005 | XML disponível | `application/target/site/jacoco-aggregate/jacoco.xml` parseado; contadores reais abaixo. | PASS |
| VT-006 | Módulos contabilizados | Oito grupos no XML; sete com instruções e realtime somente com package-info, sem código executável. | PASS |
| VT-007 | Execução entre módulos contabilizada | `presets.persistence.JpaPresetStore.save`: 61/61 instruções e 12/12 linhas; somente application possui dados de teste. | PASS |
| VT-008 | Checkstyle aprovado | Zero violações em validate no reactor completo, log final. | PASS |
| VT-009 | Spotless aprovado | Todos os checks de validate aprovados no log final. | PASS |
| VT-010 | SpotBugs válido aprovado | Zero BugInstance nos oito XML de análise; check aprovado em verify. | PASS |
| VT-011 | Defeito temporário detectado | Fixture compila; `NP_ALWAYS_NULL` (High) e `NP_LOAD_OF_KNOWN_NULL_VALUE` (Low), log negativo/XML. | PASS |
| VT-012 | Build negativo não zero | Código 1; falha específica no goal spotbugs:check de application; 678 testes sem falhas. | PASS |
| VT-013 | Remoção e novo build verde | Fonte, classe, JAR e XML finais sem fixture; clean verify final com código 0. | PASS |
| VT-014 | CI remoto verde | Não executado: sem commit/push nesta entrega. | A EXECUTAR |
| VT-015 | Artefato remoto baixável | Upload configurado; download no GitHub ainda não realizado. | A EXECUTAR |
| VT-016 | PR negativo remoto vermelho | Instruções exatas no README; PR de teste não publicado. | A EXECUTAR |
| VT-017 | Regressão preservada | 678 testes, incluindo 2 testes de arquitetura, 34 testes PostgreSQL/Testcontainers e contrato OpenAPI. | PASS |
| VT-018 | Sem credenciais adicionadas | Diff/fontes revisados; sem .env ou migrations alterados; varredura por JWT literal, token GitHub e chave privada nos logs/diff sem ocorrências. | PASS |

### Resultado real por módulo

Todos compilaram, passaram por Spotless/Checkstyle e tiveram zero violações SpotBugs.
Os testes atuais residem em application; zeros nos demais significam ausência de suíte
própria, não testes ignorados. Cobertura abaixo vem do agregado, incluindo execução
por testes de outro módulo. Raiz (`packaging=pom`) também concluiu com SUCCESS.

| Módulo | Testes | Falhas | Erros | Ignorados | Bugs | Classes cobertas/total | Linhas cobertas/total |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| auth | 0 | 0 | 0 | 0 | 0 | 10/10 | 121/128 |
| sessions | 0 | 0 | 0 | 0 | 0 | 2/4 | 7/9 |
| presets | 0 | 0 | 0 | 0 | 0 | 53/53 | 494/499 |
| participation | 0 | 0 | 0 | 0 | 0 | 2/5 | 9/12 |
| events | 0 | 0 | 0 | 0 | 0 | 3/3 | 19/20 |
| evidence | 0 | 0 | 0 | 0 | 0 | 1/2 | 6/7 |
| realtime | 0 | 0 | 0 | 0 | 0 | — (sem código executável) | — (sem código executável) |
| application | 678 | 0 | 0 | 0 | 0 | 90/94 | 803/839 |

`ApplicationModulesTest`: 2 testes aprovados; `PostgreSQLMigrationIntegrationTest`: 7;
`PostgreSQLDerConstraintsTest`: 13; `PresetsApiIntegrationTest`: 14. O método de
persistência save é executado pelos testes reais de API com PostgreSQL. Nenhum dos
sete módulos de dependência tem arquivo próprio de execução JaCoCo nesta suíte:
a cobertura dessas classes é proveniente de `application/target/jacoco.exec`.
`application` está explicitamente presente no XML com suas próprias classes.

### Teste negativo e proteção dos relatórios

A fixture temporária documentada no README foi criada somente para a execução local,
sem commit, push ou publicação. Ela não é componente Spring nem é chamada pelos testes.
O log negativo mostra Checkstyle/Spotless aprovados, compilação concluída, 678 testes
sem falhas/erros/ignorados, geração do agregado e, somente depois, a falha do SpotBugs:

```text
High: Null pointer dereference of value in br.edu.argos.config.SpotBugsFailureProbe.length()
NP_ALWAYS_NULL
Low: Load of known null value in br.edu.argos.config.SpotBugsFailureProbe.length()
NP_LOAD_OF_KNOWN_NULL_VALUE
Failed to execute goal com.github.spotbugs:spotbugs-maven-plugin:4.10.5.0:check
(bug-check) on project application: failed with 2 bugs and 0 errors
BUILD FAILURE
```

Código de saída observado: **1**. A classe compilada existia e HTML/XML agregados
não vazios permaneceram disponíveis após a falha. O resumo foi preservado em
`/tmp/argos-spec021-negative-evidence.json` antes do clean final. A fixture foi
removida e o build completo repetido, com **código 0** e nenhuma classe/entrada da
fixture no JAR, target ou relatório final.

YAML do workflow parseado localmente; nomes/eventos preservados. O script real da
etapa `Conferir relatório obrigatório` foi extraído e executado com bash -e:
relatórios presentes → 0; nenhum relatório → 1; somente HTML, XML ausente → 1.
Evidência: `/tmp/argos-spec021-workflow-check.log`. A condição de upload e o serviço
remoto de artefatos ainda dependem da execução no GitHub; não há PASS remoto.

### Cobertura observada após implementação

Contadores do XML agregado final; não se trata de média dos módulos nem de um gate.

| Métrica | Cobertos | Total | Percentual |
| --- | ---: | ---: | ---: |
| Instruções | 7437 | 7813 | 95.19% |
| Linhas | 1459 | 1514 | 96.37% |
| Branches | 298 | 390 | 76.41% |
| Métodos | 433 | 455 | 95.16% |
| Classes | 161 | 171 | 94.15% |

### Arquivos modificados

18 modificados e 2 testes novos; nenhum arquivo gerado em target é versionado.

- `.github/workflows/ci.yml`
- `README.md`
- `application/pom.xml`
- `application/src/main/java/br/edu/argos/config/ApiExceptionHandler.java`
- `application/src/main/java/br/edu/argos/config/HttpSecurityConfiguration.java`
- `application/src/main/java/br/edu/argos/config/SessionAccess.java`
- `application/src/main/java/br/edu/argos/contract/common/CommonDtos.java`
- `application/src/main/java/br/edu/argos/contract/connection/ConnectionDtos.java`
- `application/src/main/java/br/edu/argos/contract/enrollment/EnrollmentDtos.java`
- `application/src/main/java/br/edu/argos/contract/event/EventDtos.java`
- `application/src/main/java/br/edu/argos/contract/internal/InternalDtos.java`
- `application/src/main/java/br/edu/argos/contract/participation/ParticipationDtos.java`
- `application/src/main/java/br/edu/argos/contract/report/ReportController.java`
- `application/src/test/java/br/edu/argos/contract/ContractCollectionSnapshotsTest.java`
- `application/src/test/java/br/edu/argos/presets/http/dto/PresetDtoCollectionsTest.java`
- `docs/specs/021-jacoco-analise-estatica-ci.md`
- `docs/specs/README.md`
- `pom.xml`
- `presets/src/main/java/br/edu/argos/presets/http/dto/PresetDtos.java`
- `presets/src/main/java/br/edu/argos/presets/http/dto/SharedSchemas.java`

### Evidências para T42 e comparação com a issue original

Execuções locais sobre HEAD inicial `156cdff` mais o diff desta implementação,
branch `feature/jacoco-spotbugs-ci`, sem commit. Logs locais completos (temporários,
não versionados) e resumos persistidos nesta spec:

| Execução | Comando | Resultado | Duração |
| --- | --- | --- | --- |
| `/tmp/argos-spec021-positive.log` | `./mvnw clean verify` | Código 0; 678 testes e qualidade aprovados | 01:58 min |
| `/tmp/argos-spec021-negative.log` | `./mvnw clean verify` | Código 1; 678 testes aprovados; SpotBugs reprovou a fixture | 01:57 min |
| `/tmp/argos-spec021-final.log` | `./mvnw clean verify` | Código 0; 678 testes e qualidade aprovados | 01:50 min |

Os relatórios e logs em target/ e /tmp não são evidências hospedadas. Antes de limpar
ou encerrar o ambiente, o responsável por T42 pode arquivá-los. A spec preserva os
resultados observados; o CI futuro publicará HTML/XML e dados brutos como artefato.
Nenhuma execução remota, aprovação ou merge foi inventado.

| Item da issue #21 | Implementação / resultado | Pendência |
| --- | --- | --- |
| JaCoCo gerado no CI e guardado como artefato | Configurado no workflow existente; HTML/XML locais reais; guard obrigatório testado. | Executar CI e baixar artefato remoto. |
| Análise estática: Checkstyle existente e SpotBugs | Preservados Checkstyle/Spotless; SpotBugs Max/Low sem filtros; build local verde. | Confirmar execução remota verde. |
| PR com bug óbvio deve falhar | Teste local com 2 categorias, código 1; instruções exatas para branch/PR separado no README. | Publicar PR negativo controlado e registrar execução/SHA. |
| Fora do escopo: mutação/T41 | Nenhum PIT, mutação, SonarQube, gate de cobertura ou serviço externo acrescentado. | Nenhuma. |
| Relatório disponível em cada execução | Obrigatório quando build passa; após falhas publica o que existir, sem ocultar falha. | Falha antecipada/cancelamento pode impedir geração; verificar upload remoto. |
| Testes e análise verdes no CI | Local: 678/0/0/0 e qualidade aprovada. | CI remoto ainda não executado. |
| PR revisado por outra pessoa e integrado à develop | Diff revisável deixado na branch solicitada, sem operações remotas. | Abrir PR válido, revisão independente e merge pelo responsável. |
| Dependência #5 | Issue fechada e CI existente confirmado; T49/#8 integrada e preservada. | Nenhuma mudança administrativa nesta tarefa. |

CA-01, CA-02, CA-03, CA-05, CA-06 e CA-08: PASS local.
CA-04, CA-07 e CA-09: A EXECUTAR no GitHub. RT-01 a RT-10 e RT-14 atendidos
localmente; RT-11/RT-12 configurados e parcialmente verificados localmente, faltando
execução/upload remotos; RT-13 comprovado localmente, faltando o PR de teste remoto.

### Pendências

- CI válido no GitHub, download do artefato e inspeção do HTML/XML extraídos.
- PR negativo separado, sem merge, com evidência real de falha específica do SpotBugs.
- PR válido, revisão por outro integrante e integração à develop pelo responsável.
- Limitação: falhas antes de verify podem deixar somente .exec/relatórios parciais;
  sem dados produzidos não há artefato. Cancelamento pode impedir upload.
- Nenhum bloqueador local permanece. A implementação local não conclui a issue.

### Instruções manuais e proposta de entrega

Na raiz: `./mvnw clean verify`; abrir
`application/target/site/jacoco-aggregate/index.html`, conferir os oito grupos e o XML.
No GitHub: Actions → CI → execução → Artifacts → jacoco-coverage-report; extrair o ZIP
inteiro e abrir `application/target/site/jacoco-aggregate/index.html`. Os passos exatos,
fixture e comandos de branch/commit/PR negativo estão em
[README — teste negativo](../../README.md#teste-negativo-controlado-do-spotbugs).
As instruções remotas são para execução manual posterior, não foram executadas aqui.

Commit sugerido: `feat: integrar JaCoCo e SpotBugs ao CI`.

Título de PR sugerido: `feat: adicionar cobertura agregada e SpotBugs no CI (#21)`.

Descrição sugerida:

> Integra JaCoCo 0.8.16 e SpotBugs 4.10.5.0 ao clean verify, preservando Checkstyle,
> Spotless e os testes existentes. O relatório agregado inclui application e os sete
> módulos e é publicado como jacoco-coverage-report; ausência de HTML/XML após build
> verde reprova o job e relatórios disponíveis são preservados após falhas.
>
> Corrige 81 apontamentos existentes sem filtros, alterações dos contratos HTTP ou migrations.
> Validação local: 678 testes, zero falhas/erros/ignorados; qualidade aprovada. Fixture
> temporária compilável reprovou exclusivamente no SpotBugs com NP_ALWAYS_NULL e
> NP_LOAD_OF_KNOWN_NULL_VALUE (exit 1); removida, seguida de clean verify verde.
>
> Refs #21 / SPEC-021. Confirmar CI remoto, artefato e teste negativo remoto; revisão
> independente e integração à develop continuam sob responsabilidade da equipe.

### Compatibilização com origin/develop (05/12/2026)

Resolução do merge já iniciado na branch `feature/jacoco-spotbugs-ci`, entre HEAD
`2070485` e `origin/develop`/MERGE_HEAD `730c7c2`, com base comum `941d421`.
Não foi executado outro merge, commit ou operação remota.

- Conflitos explícitos: `application/.../contract/enrollment/EnrollmentDtos.java`,
  `application/.../contract/participation/ParticipationDtos.java` e o índice de specs.
- Mantida a movimentação de ingresso e participação para o módulo `participation`
  (SPEC-013, seção 7.1), sem restaurar endpoints ou DTOs de exemplo substituídos.
  `application` mantém os tipos usados pelo exemplo da troca de computador (T54).
- Preservadas as cópias defensivas de `InitialState` e `NetworkInfo` no exemplo e
  transferidas para os DTOs efetivos de `participation`, inclusive `Participation.connections`.
  A paginação copiada para `sessions.http.dto.SharedSchemas.Page` recebeu a mesma
  proteção de `contract.common.CommonDtos.Page`, preservando ordem, null e elementos null.
- Índice reúne #11, #12, #13 e #21; specs e registros das demais tarefas preservados.
  README combina as funcionalidades de develop com as instruções de qualidade da branch.
- POM raiz, POM de application e workflow mantidos como na branch; POMs de sessions,
  participation e events mantidos como em develop. Sem atualização de dependências,
  versões, filtros ou redução das verificações. Migrations V1, V2 e V3 conferidas
  byte a byte: idênticas a HEAD e MERGE_HEAD.
- Primeiro `./mvnw clean verify`: exit 1 em `sessions`, por `EI_EXPOSE_REP` e
  `EI_EXPOSE_REP2` em `ListSessionsUseCase.Result.items`. Aplicada cópia defensiva
  estrutural, sem alterar o conteúdo da página. Log: `/tmp/argos-merge-verify.log`.
- Segunda execução: sessions e participation aprovados; exit 1 em `events`, por
  exposição de `EventHmacInput.data` (duas ocorrências) e `FE_FLOATING_POINT_EQUALITY`
  em `EcmaScriptNumber.shortestDecimal`. O mapa recebeu cópia estrutural não modificável,
  preservando null e seus valores. A comparação usa `Double.compare`, conservando a
  igualdade exata dos doubles positivos e finitos exigida pelo algoritmo, sem tolerância
  numérica ou alteração da forma canônica. Log: `/tmp/argos-merge-verify-2.log`.
- Terceira execução: análise estática dos módulos funcionais aprovada; exit 1 nos
  testes de application por restrições do sandbox (`Operation not permitted` nos
  sockets locais e falha de self-attach do agente Mockito). Log:
  `/tmp/argos-merge-verify-3.log`. Repetição do mesmo comando autorizada fora do sandbox,
  sem alterar POMs, profiles ou habilitação de testes.
- Validação final: `./mvnw clean verify`, exit **0**, **BUILD SUCCESS**, reactor
  completo aprovado em **03:01 min**. Log: `/tmp/argos-merge-verify-final.log`.
  XMLs Surefire conferidos: **760 testes, 0 falhas, 0 erros e 0 ignorados**,
  incluindo arquitetura (2), matriz de autorização (510), OpenAPI (10), HMAC/JSON
  canônico (54), APIs de presets (14), participação (17) e sessões (15), constraints
  PostgreSQL (13) e migrations Flyway (7). Integrações executadas com Docker/Testcontainers.
- Spotless e Checkstyle aprovados; oito XMLs SpotBugs conferidos com zero
  `BugInstance`. HTML e XML agregados JaCoCo presentes e não vazios, com os oito
  grupos esperados: 13747/14366 instruções (95,69%), 2865/2975 linhas (96,30%) e
  600/746 branches (80,43%). Sem gate de cobertura ou exclusões adicionais.
- `git diff --check` e `git diff --cached --check` aprovados. Nenhum caminho
  não mesclado permanece; resoluções preparadas no índice, com o merge original
  aguardando commit pelo responsável. CI remoto e publicação de artefato não executados.

### Nova sincronização com develop (06/12/2026, `4a0860d`)

- Merge iniciado pelo responsável: HEAD `1161f16`, MERGE_HEAD `4a0860d`, na branch
  `feature/jacoco-spotbugs-ci`. Resolvidos os conflitos em `HttpSecurityConfiguration`,
  `ConnectionDtos` e no índice de specs, preservando as funcionalidades novas de develop
  e a configuração de JaCoCo/SpotBugs da branch.
- Mantidas as cadeias de segurança de relatórios, o JWKS público apenas para GET e a
  precedência das rotas internas. Removidas declarações desnecessárias de `throws Exception`.
- Mantida a migração de DTOs para `auth`, `participation` e `monitoring`. As cópias
  defensivas foram transferidas para `JwkSet`, `EventBatchRequest` e `ClientEvent`;
  `ContractCollectionSnapshotsTest` passou a usar o DTO efetivo de eventos.
- Primeiro `./mvnw -B clean verify`: falha em participation por 19 apontamentos do
  SpotBugs. Log: `/tmp/argos-merge-develop-verify.log`. Diagnóstico adicional de todos os
  módulos com `./mvnw -B test-compile spotbugs:spotbugs`, sem executar a suíte nem alterar
  a configuração das verificações: 32 apontamentos no total, sendo 19 em participation,
  cinco em monitoring, quatro em reports e quatro em application.
  Log: `/tmp/argos-merge-develop-analysis.log`.
- Aplicadas cópias defensivas às regras de reconhecimento, conexões da projeção de
  participação, listas de dados de relatório e mapa do evento de domínio. Preservados
  ordem, valores e aceitação de null onde já existia. Reutilizado `SecureRandom` na
  configuração do segredo efêmero, mantendo sorteio criptograficamente seguro.
- Campos serializáveis das exceções de monitoring deixaram de ser `transient`, para
  preservar `Retry-After` e índices após serialização. Na reserva de relatórios,
  adotada a interface `JdbcOperations` para a dependência de operações de banco e usado
  o retorno de `requireActive` para tornar explícita a reserva validada ao analisador.
- Acrescentadas regressões para cópia do mapa do evento, serialização dos detalhes de
  erro e rejeição de conclusão sem reserva ativa. Nenhuma migration, versão de
  dependência, exclusão de análise ou política de falha foi alterada nesta resolução.
- Validação final: `./mvnw -B clean verify`, exit 0, BUILD SUCCESS, 5 min 10 s.
  Surefire: **881 testes, zero falhas, zero erros, zero ignorados**. Integrações com
  PostgreSQL e RabbitMQ executadas via Docker/Testcontainers, fora do sandbox para
  permitir acesso aos sockets e ao agente de testes.
  Log: `/tmp/argos-merge-develop-verify-2.log`.
- Spotless e Checkstyle aprovados; nove XMLs de SpotBugs inspecionados, todos com zero
  `BugInstance`. As três regressões novas passaram, assim como o teste de snapshot
  atualizado, a matriz de autorização e as integrações de relatórios.
- HTML e XML agregados JaCoCo presentes e não vazios, com os nove grupos:
  `application`, `reports`, `auth`, `sessions`, `presets`, `participation`, `monitoring`,
  `evidence` e `realtime`. Cobertura: 22593/23605 instruções (95,71%), 4808/5001 linhas
  (96,14%) e 1092/1346 branches (81,13%). Sem gate de cobertura ou novas exclusões.
- Migrations idênticas a MERGE_HEAD. `git diff --check` e `git diff --cached --check`
  aprovados, sem arquivos não mesclados. Resoluções e ajustes preparados no índice;
  o merge aguarda commit pelo responsável. Commit, push e CI remoto não executados.

## 12. Definition of Done

- [x] JaCoCo integrado ao Maven.
- [x] Dados reais de cobertura gerados.
- [x] Cobertura multimódulo validada.
- [x] Relatório HTML disponível.
- [x] Relatório XML disponível.
- [ ] Relatório publicado como artefato do CI.
- [x] SpotBugs integrado ao build.
- [x] SpotBugs reprova defeitos detectados.
- [x] Checkstyle preservado e aprovado.
- [x] Spotless preservado e aprovado.
- [x] Testes existentes aprovados.
- [x] Teste negativo local aprovado.
- [ ] PR de teste com defeito reprova especificamente no SpotBugs.
- [x] Nenhum defeito proposital permanece na implementação.
- [x] Documentação atualizada.
- [x] Evidências registradas para T42.
- [ ] Workflow verde no GitHub.
- [ ] PR revisado por outra pessoa.
- [ ] PR integrado à develop.

A implementação local não representa a conclusão integral da issue.

## 13. Referências

- Issue #21 — T40-backend.
- Issue #5 — T03-backend.
- Issue #8 — T49.
- AGENTS.md.
- https://www.jacoco.org/jacoco/trunk/doc/maven.html
- https://www.jacoco.org/jacoco/trunk/doc/report-aggregate-mojo.html
- https://spotbugs.github.io/spotbugs-maven-plugin/
- https://spotbugs.github.io/spotbugs-maven-plugin/examples/violationChecking.html
- https://docs.github.com/en/actions/concepts/workflows-and-actions/workflow-artifacts
