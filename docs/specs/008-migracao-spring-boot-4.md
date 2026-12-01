# SPEC-008 — Migração para Spring Boot 4.x, Spring Data JPA e JUnit 6

## Metadados

| Campo | Valor |
|---|---|
| Issue | #8 |
| Tarefa | T49 |
| Tipo | Chore |
| Status | RASCUNHO |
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

- [ ] Ler o AGENTS.md.
- [ ] Ler a documentação de referência aplicável.
- [ ] Verificar a situação da issue #5.
- [ ] Analisar o pom.xml existente.
- [ ] Identificar versões de dependências e plugins.
- [ ] Analisar os workflows do CI.
- [ ] Identificar testes e verificações arquiteturais existentes.
- [ ] Executar o build inicial para estabelecer uma referência.

### Etapa 2 — Atualização tecnológica

- [ ] Consultar o guia oficial de migração.
- [ ] Selecionar a versão estável do Spring Boot 4.x.
- [ ] Selecionar a versão compatível do Spring Modulith.
- [ ] Atualizar o gerenciamento de dependências.
- [ ] Substituir o starter JDBC pelo starter Data JPA.
- [ ] Garantir a utilização do JUnit 6.
- [ ] Ajustar plugins Maven incompatíveis.

### Etapa 3 — Adequação do código

- [ ] Corrigir incompatibilidades decorrentes da atualização.
- [ ] Adaptar configurações necessárias.
- [ ] Preservar os testes existentes.
- [ ] Ajustar Spotless e Checkstyle.
- [ ] Verificar a compatibilidade do CI.

### Etapa 4 — Validação

- [ ] Verificar a árvore de dependências.
- [ ] Confirmar as versões efetivamente resolvidas.
- [ ] Executar os testes automatizados.
- [ ] Executar o teste de arquitetura.
- [ ] Executar `./mvnw clean verify`.
- [ ] Conferir o diff contra o escopo autorizado.

### Etapa 5 — Documentação

- [ ] Criar o ADR.
- [ ] Atualizar referências técnicas afetadas.
- [ ] Registrar resultados dos testes.
- [ ] Atualizar o índice de specs.
- [ ] Preparar descrição do pull request.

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
| Spring Boot | 3.5.16 | A definir |
| Spring Modulith | Verificar | A definir |
| JUnit | Verificar | 6.x |
| Spring Data JPA | Verificar | A definir |
| Java | Verificar | A definir |
| Spotless | Verificar | A definir |
| Checkstyle | Verificar | A definir |

### Resultados dos testes

| Teste | Status | Evidência |
|---|---|---|
| VT-001 a VT-012 | A EXECUTAR | Pendente |

Após a execução, registrar individualmente cada teste, comando, resultado obtido e evidência correspondente.

### Arquivos modificados

A preencher durante a implementação.

### Defeitos encontrados

A preencher durante a implementação.

### Limitações

A preencher durante a implementação.

## 13. Definition of Done

- [ ] Spring Boot 4.x estável adotado.
- [ ] Spring Modulith compatível.
- [ ] Spring Data JPA configurado.
- [ ] JUnit 6 em utilização.
- [ ] Testes existentes aprovados.
- [ ] Teste de arquitetura aprovado.
- [ ] Spotless aprovado.
- [ ] Checkstyle aprovado.
- [ ] `./mvnw clean verify` aprovado.
- [ ] CI aprovado.
- [ ] ADR criado.
- [ ] Documentação técnica atualizada.
- [ ] Resultados registrados na spec.
- [ ] Escopo da T06 e T07 preservado.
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