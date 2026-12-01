# SPEC-008 — Migração para Spring Boot 4.x, Spring Data JPA e JUnit 6

## Metadados

| Campo | Valor |
|---|---|
| Issue | #8 |
| Tarefa | T49 |
| Tipo | Chore |
| Status | APROVADA |
| Versão | 1.0 |
| Responsável | @vix-git |
| Sprint | Sprint 4 |
| Estimativa | 5 SP |
| Dificuldade | Alta |
| Dependência | Issue #5 — T03-backend |
| Branch | `chore/migrar-spring-boot-4` |
| Branch de destino | `develop` |
| Data planejada | 01/12/2026 |

**Issue de referência:** https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/8

## 1. Contexto

O backend do ARGOS utiliza Spring Boot 3.5.16 e possui uma estrutura inicial baseada em Spring Modulith.

A especificação do Projeto Integrador exige a atualização da stack tecnológica para Spring Boot 4.x, Spring Data JPA e JUnit 6.

A atualização deverá estabelecer uma base tecnológica estável para as próximas tarefas de persistência e segurança, preservando a arquitetura e as funcionalidades existentes.

## 2. Objetivo

Atualizar a infraestrutura tecnológica do backend para Spring Boot 4.x, substituindo o starter JDBC pelo starter Spring Data JPA, adotando JUnit 6 e garantindo compatibilidade com Spring Modulith, ferramentas de qualidade de código e pipeline de integração contínua.

## 3. Escopo

- Atualizar Spring Boot 3.5.16 para uma versão estável da série 4.x.
- Atualizar Spring Modulith para uma versão oficialmente compatível com a versão escolhida do Spring Boot.
- Substituir `spring-boot-starter-jdbc` por `spring-boot-starter-data-jpa`.
- Adotar JUnit 6.
- Adequar as dependências e plugins Maven necessários.
- Ajustar Spotless e Checkstyle quando necessário.
- Preservar os testes existentes.
- Garantir a aprovação do teste de arquitetura do Spring Modulith.
- Garantir a execução bem-sucedida do build local e no CI.
- Elaborar um ADR documentando a adoção de Spring Boot 4 e Spring Data JPA.
- Atualizar as referências técnicas afetadas pela migração.

## 4. Fora do escopo

- Criação de tabelas do domínio.
- Implementação do modelo de dados.
- Criação antecipada de entidades JPA do domínio.
- Implementação de novos repositórios de domínio.
- Implementação das migrations previstas na T06.
- Implementação de autenticação e autorização previstas na T07.
- Integração com Keycloak ou SUAP.
- Criação de endpoints ou funcionalidades de negócio.
- Reestruturação desnecessária dos módulos existentes.
- Alterações em outros serviços do ARGOS.

## 5. Rastreabilidade

Esta issue possui natureza técnica e arquitetural, não implementando diretamente requisitos funcionais do ARGOS.

| Referência | Relação |
|---|---|
| Issue #8 | Origem da especificação |
| T49 | Atualização da stack tecnológica |
| Issue #5 / T03 | Dependência da estrutura inicial do backend |
| T06 | Consumirá a infraestrutura de persistência atualizada |
| T07 | Consumirá a infraestrutura Spring Boot atualizada |
| Arquitetura C4 | Preservação das responsabilidades do backend |
| Estratégia de Testes v5.4 | Preservação da abordagem de testes e regressão |
| Plano de Testes v5.4 | Referência geral para validação futura |
| AGENTS.md | Diretrizes obrigatórias de desenvolvimento |

Não atribuir artificialmente requisitos RF, RNF ou casos CT à atualização de dependências.

Os critérios de aceitação desta spec constituem a cobertura específica da migração tecnológica.

## 6. Restrições técnicas

- Preservar a arquitetura modular existente.
- Preservar a organização dos pacotes.
- Preservar os contratos públicos existentes.
- Utilizar versões estáveis e oficialmente compatíveis.
- Não utilizar versões SNAPSHOT, milestone ou release candidate sem autorização.
- Priorizar o gerenciamento de versões pelo Spring Boot e pelos BOMs oficiais.
- Evitar declarações redundantes de versões de dependências.
- Preservar a versão do Java adotada pelo projeto quando compatível.
- Não desabilitar testes, verificações arquiteturais ou análise estática.
- Não introduzir credenciais nos arquivos de configuração.
- Não implementar funcionalidades previstas em outras issues.
- Não realizar alterações destrutivas no banco de dados.
- Não habilitar geração automática de tabelas de domínio como solução provisória.

## 7. Requisitos técnicos

### RT-01 — Spring Boot

Atualizar o projeto para uma versão estável da série Spring Boot 4.x.

Consultar a documentação oficial de migração e identificar as incompatibilidades com as dependências existentes.

Registrar no ADR a versão escolhida e sua justificativa.

### RT-02 — Spring Modulith

Selecionar uma versão do Spring Modulith compatível com a versão escolhida do Spring Boot.

Preservar as fronteiras entre módulos e as verificações arquiteturais existentes.

O teste de arquitetura deverá continuar sendo executado e aprovado.

### RT-03 — Spring Data JPA

Remover a declaração direta de `spring-boot-starter-jdbc`, substituindo-a por:

`org.springframework.boot:spring-boot-starter-data-jpa`

Preservar a infraestrutura PostgreSQL existente e suas configurações aplicáveis.

A presença transitiva de componentes JDBC é permitida, pois JPA depende dessa infraestrutura.

Não antecipar a modelagem de entidades, tabelas ou repositórios prevista nas próximas issues.

### RT-04 — JUnit 6

Atualizar a infraestrutura de testes para JUnit 6.

Verificar a compatibilidade do Maven Surefire e do Failsafe, quando utilizado, com as dependências de teste.

Adaptar imports, anotações e configurações incompatíveis, quando necessário.

Preservar a finalidade e as verificações dos testes existentes.

Confirmar a versão efetivamente resolvida pelo Maven e a execução dos testes.

### RT-05 — Qualidade de código

Verificar a compatibilidade de:

- Spotless.
- Checkstyle.
- Formatadores existentes.
- Plugins Maven utilizados no processo de verificação.

Atualizar somente o que for necessário para a migração.

Não reduzir as exigências de qualidade para obter aprovação artificial do build.

### RT-06 — Integração contínua

Verificar os workflows existentes do GitHub Actions.

Adequar somente as configurações necessárias à compatibilidade com a nova stack.

Garantir que o pipeline continue executando testes e análise estática.

### RT-07 — ADR

Criar um Architecture Decision Record em `docs/adr/`, respeitando o padrão existente de nomes e numeração.

O ADR deverá documentar:

- Contexto da decisão.
- Stack tecnológica anterior.
- Stack tecnológica adotada.
- Versões escolhidas.
- Justificativa da migração.
- Motivo da adoção de Spring Data JPA.
- Alternativas consideradas.
- Consequências positivas e negativas.
- Impactos sobre as próximas issues.
- Referências técnicas oficiais.

### RT-08 — Documentação técnica

Atualizar as referências do repositório que mencionem versões ou tecnologias substituídas.

A Estratégia de Testes v5.4 menciona JUnit 5 como ferramenta proposta. Registrar a adoção de JUnit 6 como evolução técnica e indicar a necessidade de sincronizar a documentação oficial.

Não modificar silenciosamente requisitos acadêmicos ou documentos oficiais de origem.

## 8. Critérios de aceitação

### CA-01 — Atualização do Spring Boot

**Dado** o projeto backend existente,

**Quando** as dependências forem resolvidas pelo Maven,

**Então** a versão efetiva do Spring Boot deverá pertencer à série 4.x estável.

### CA-02 — Compatibilidade do Spring Modulith

**Dado** o backend atualizado,

**Quando** o teste de arquitetura for executado,

**Então** as verificações dos módulos deverão ser aprovadas, preservando as restrições existentes.

### CA-03 — Disponibilidade do Spring Data JPA

**Dado** o arquivo de dependências atualizado,

**Quando** o Maven resolver as dependências,

**Então** o starter Spring Data JPA deverá estar presente e o starter JDBC não deverá permanecer como dependência direta substituída.

### CA-04 — JUnit 6

**Dado** o ambiente de testes atualizado,

**Quando** os testes automatizados forem executados,

**Então** deverá ser comprovada a utilização do JUnit 6 e a execução dos testes existentes.

### CA-05 — Análise estática

**Dado** o projeto atualizado,

**Quando** as verificações de qualidade forem executadas,

**Então** Spotless e Checkstyle deverão concluir sem violações.

### CA-06 — Build local

**Dado** um ambiente de desenvolvimento configurado conforme o projeto,

**Quando** for executado `./mvnw clean verify`,

**Então** o processo deverá terminar com sucesso.

### CA-07 — Integração contínua

**Dado** um pull request direcionado ao `develop`,

**Quando** o pipeline de CI for executado,

**Então** build, testes e análise estática deverão ser aprovados.

### CA-08 — Documentação da decisão

**Dado** que a migração tecnológica foi realizada,

**Quando** a documentação for revisada,

**Então** deverá existir um ADR descrevendo as versões adotadas, justificativas, impactos e consequências da decisão.

### CA-09 — Preservação do escopo

**Dado** o conjunto de alterações da issue,

**Quando** o diff for revisado,

**Então** não deverão existir implementações antecipadas das tarefas T06 e T07.

### CA-10 — Ausência de regressão

**Dado** que existem funcionalidades e testes anteriores,

**Quando** a suíte de regressão aplicável for executada,

**Então** o comportamento anteriormente validado deverá permanecer preservado.

## 9. Estratégia de testes

| ID | Cenário | Resultado esperado |
|---|---|---|
| VT-001 | Verificar versão efetiva do Spring Boot | Spring Boot 4.x |
| VT-002 | Verificar compatibilidade do Modulith | Versão oficialmente compatível |
| VT-003 | Verificar dependências de persistência | Starter Data JPA presente |
| VT-004 | Verificar versão efetiva do JUnit | JUnit 6 |
| VT-005 | Executar testes existentes | Todos os testes aplicáveis aprovados |
| VT-006 | Executar teste de arquitetura | Arquitetura modular aprovada |
| VT-007 | Executar Spotless | Sem violações |
| VT-008 | Executar Checkstyle | Sem violações |
| VT-009 | Executar build completo | BUILD SUCCESS |
| VT-010 | Executar pipeline CI | Verificações aprovadas |
| VT-011 | Revisar alterações de escopo | T06 e T07 não antecipadas |
| VT-012 | Revisar ADR | Decisão registrada e rastreável |

### Comandos de verificação

Executar inicialmente, conforme disponibilidade do ambiente:

```bash
./mvnw --version
./mvnw dependency:tree
./mvnw help:effective-pom
./mvnw clean verify
```

Executar os comandos específicos de Spotless e Checkstyle conforme a configuração real do projeto.

Não utilizar opções de execução que ignorem testes ou verificações obrigatórias.

Os identificadores VT pertencem exclusivamente a esta spec e não substituem os casos oficiais do Plano de Testes do ARGOS.

## 10. Plano de implementação

### Etapa 1 — Diagnóstico

- [x] Ler o AGENTS.md.
- [ ] Ler a documentação de referência aplicável.
- [x] Verificar a situação da issue #5.
- [x] Analisar o pom.xml existente.
- [x] Identificar versões de dependências e plugins.
- [x] Analisar os workflows do CI.
- [x] Identificar testes e verificações arquiteturais existentes.
- [x] Executar o build inicial para estabelecer uma referência.

### Etapa 2 — Atualização tecnológica

- [x] Consultar o guia oficial de migração.
- [x] Selecionar a versão estável do Spring Boot 4.x.
- [x] Selecionar a versão compatível do Spring Modulith.
- [x] Atualizar o gerenciamento de dependências.
- [x] Substituir o starter JDBC pelo starter Data JPA.
- [x] Garantir a utilização do JUnit 6.
- [x] Ajustar plugins Maven incompatíveis.

### Etapa 3 — Adequação do código

- [x] Corrigir incompatibilidades decorrentes da atualização.
- [x] Adaptar configurações necessárias.
- [x] Preservar os testes existentes.
- [x] Ajustar Spotless e Checkstyle.
- [x] Verificar a compatibilidade do CI.

### Etapa 4 — Validação

- [x] Verificar a árvore de dependências.
- [x] Confirmar as versões efetivamente resolvidas.
- [x] Executar os testes automatizados.
- [x] Executar o teste de arquitetura.
- [x] Executar `./mvnw clean verify`.
- [x] Conferir o diff contra o escopo autorizado.

### Etapa 5 — Documentação

- [x] Criar o ADR.
- [x] Atualizar referências técnicas afetadas.
- [x] Registrar resultados dos testes.
- [x] Atualizar o índice de specs.
- [x] Preparar descrição do pull request.

### Etapa 6 — Revisão humana

- [ ] Abrir pull request para develop.
- [ ] Confirmar aprovação do CI.
- [ ] Obter revisão de outro integrante da equipe.
- [ ] Integrar ao develop.
- [ ] Atualizar o status da spec.

## 11. Dependências e decisões pendentes

### Dependências

- Issue #5 — T03-backend.

### Tarefas dependentes desta entrega

- T06 — Persistência e tabelas.
- T07 — Segurança.

### Decisões técnicas a verificar durante a implementação

- Versão exata do Spring Boot 4.x.
- Versão compatível do Spring Modulith.
- Necessidade de atualização dos plugins Maven.
- Compatibilidade da versão atual do Java.
- Ajustes necessários nas configurações de testes e CI.

Essas decisões deverão ser fundamentadas na documentação oficial e nas dependências reais do repositório.

Mudanças que ultrapassem o escopo da issue deverão ser submetidas à equipe.

## 12. Registro de implementação e validação

### Versões adotadas

| Tecnologia | Versão anterior | Versão adotada |
|---|---|---|
| Spring Boot | 3.5.16 | 4.1.2 |
| Spring Modulith | 1.4.13 | 2.1.2 |
| JUnit Jupiter | 5.12.2 | 6.0.3 |
| Spring Data JPA | Não utilizado | 4.1.2 |
| Java | 21 | 21.0.13 |
| Spotless / Google Java Format | 2.46.1 / 1.25.2 | 2.46.1 / 1.25.2 |
| Plugin Checkstyle / Checkstyle | 3.6.0 / 10.21.4 | 3.6.0 / 10.21.4 |

### Resultados dos testes

| Teste | Status | Evidência |
|---|---|---|
| VT-001 | PASS | `./mvnw -pl application -am dependency:tree`: Boot 4.1.2. |
| VT-002 | PASS | BOM 2.1.2, POM publicado referencia Boot 4.1.2; teste de arquitetura passou. |
| VT-003 | PASS | Árvore Maven: starter Data JPA direto; JDBC transitivo. |
| VT-004 | PASS | Árvore Maven: Jupiter/engine 6.0.3; Surefire 3.5.6 executou os testes. |
| VT-005 | PASS | `./mvnw clean verify`: 13 testes, sem falhas, erros ou skips. |
| VT-006 | PASS | `ApplicationModulesTest`: 2 testes no relatório Surefire. |
| VT-007 | PASS | `clean verify`: Spotless na fase validate. |
| VT-008 | PASS | `clean verify`: Checkstyle sem violações. |
| VT-009 | PASS | `./mvnw clean verify`: BUILD SUCCESS com Docker e portas locais acessíveis. |
| VT-010 | A EXECUTAR | CI depende de PR/push, não autorizado nesta execução. |
| VT-011 | PASS | Diff revisado: sem entidades, tabelas de domínio ou autenticação T06/T07. |
| VT-012 | PASS | [ADR 0002](../adr/0002-spring-boot-4-jpa.md), proposta sujeita à revisão da equipe. |

Após a execução, registrar individualmente cada teste, comando, resultado obtido e evidência correspondente.

### Arquivos modificados

`pom.xml`, `application/pom.xml`, `ArgosApplication.java`, `application.yml`,
`application-test.yml`, `ArgosApplicationTest.java`, `AGENTS.md`, `README.md`,
`docs/reference/architecture.md`, `docs/reference/test-strategy.md`,
`docs/adr/README.md`, `docs/adr/0002-spring-boot-4-jpa.md`,
`docs/specs/README.md` e esta spec.

### Situação dos critérios de aceitação

CA-01 a CA-06 e CA-08 a CA-10: atendidos localmente pelas evidências VT acima.
CA-07: pendente de execução e aprovação do CI em pull request para `develop`.
O POM efetivo aponta Surefire e Failsafe 3.5.6; Failsafe não é utilizado no
projeto. A análise de CI constatou que o workflow mantém Java 21 e `clean verify`,
mas não substitui uma execução remota.

### Defeitos encontrados

O primeiro build migrado falhou na compilação por mudança de pacote Jackson;
após adaptação, falhou porque o Boot 4 passou a expor grupos no health. Ambos
foram corrigidos preservando o teste e o contrato HTTP; a execução final passou.

### Descrição proposta para o pull request

Atualiza a fundação para Boot 4.1.2, Modulith 2.1.2, JPA e JUnit 6,
preservando a arquitetura, Flyway e o contrato HTTP de health. `./mvnw clean
verify` passou com 13 testes; CI e revisão por outra pessoa permanecem pendentes.

### Limitações

- Em 01/12/2026, a [issue #5](https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/5)
  estava aberta, com status `Todo` e critérios de conclusão desmarcados, conforme
  consulta à API do GitHub. O usuário autorizou explicitamente iniciar a T49 antes
  da conclusão da #5 nesta conversa; a conclusão da dependência continua pendente.
- O build inicial fora do sandbox passou com 13 testes; no sandbox, falhou por
  restrições de acesso ao Docker e portas locais. O build final passou fora do sandbox.
- CI, revisão por outro integrante, integração e sincronização da Estratégia de
  Testes oficial permanecem pendentes. Testcontainers emite aviso de API obsoleta.

## 13. Definition of Done

- [x] Spring Boot 4.x estável adotado.
- [x] Spring Modulith compatível.
- [x] Spring Data JPA configurado.
- [x] JUnit 6 em utilização.
- [x] Testes existentes aprovados.
- [x] Teste de arquitetura aprovado.
- [x] Spotless aprovado.
- [x] Checkstyle aprovado.
- [x] `./mvnw clean verify` aprovado.
- [ ] CI aprovado.
- [x] ADR criado.
- [x] Documentação técnica atualizada.
- [x] Resultados registrados na spec.
- [x] Escopo da T06 e T07 preservado.
- [ ] Pull request revisado por outro integrante.
- [ ] Alterações integradas ao develop.

A implementação técnica concluída não representa automaticamente a conclusão da issue.

O status CONCLUÍDA somente poderá ser atribuído após os critérios de revisão e integração serem atendidos.

## 14. Referências técnicas

- https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide
- https://docs.spring.io/spring-modulith/reference/appendix.html
- https://docs.spring.io/spring-boot/reference/testing/
- https://docs.spring.io/spring-data/jpa/reference/
- https://docs.junit.org/current/user-guide/
