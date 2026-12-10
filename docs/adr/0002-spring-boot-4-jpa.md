# ADR 0002 — Spring Boot 4 e Spring Data JPA

- **Status:** Aceita (decisão `PL-D3` do plano de tarefas, 30/11/2026; revisada em 09/12/2026 na T43-backend)
- **Data:** 2026-12-01
- **Escopo:** SPEC-008 / T49

## Contexto

A fundação utilizava Java 21, Spring Boot 3.5.16, Spring Modulith 1.4.13,
Spring JDBC e JUnit Jupiter 5.12.2. A T49 estabelece a plataforma para as
futuras tarefas de persistência e segurança sem antecipar seus modelos ou fluxos.

## Decisão proposta e implementação

Adotar Spring Boot 4.1.2, Spring Modulith 2.1.2, Spring Data JPA 4.1.2 e
JUnit Jupiter 6.0.3; manter Java 21 e Maven Wrapper 3.9.11. O parent Boot
gerencia JPA, JUnit e Testcontainers 2.0.5; o BOM Modulith gerencia seus módulos.
Spotless 2.46.1, Google Java Format 1.25.2, plugin Checkstyle 3.6.0 e
Checkstyle 10.21.4 permanecem. O Surefire resolvido é 3.5.6.

O POM publicado do Modulith 2.1.2 referencia Boot 4.1.2; a combinação foi
testada pelo build local. JPA oferece a infraestrutura de persistência prevista
para T06. JDBC permanece transitivo; Flyway e PostgreSQL permanecem responsáveis
pela migration técnica. A geração automática de schema está desativada.
Os starters MVC e Flyway seguem a modularização do Boot 4 e o health mantém
seu contrato anterior. Nenhuma entidade ou repositório de domínio foi criado.

## Alternativas e consequências

- Manter Boot 3 e JDBC reduziria a mudança imediata, mas não atenderia à T49.
- Forçar versões separadas de JUnit ou Framework aumentaria risco de incompatibilidade;
  a seleção usa o gerenciamento oficial.
- JPA prepara T06 e permite integração com transações; adiciona Hibernate e exige
  atenção futura a mapeamento, consultas e desempenho. T07 deve validar sua própria
  segurança sobre a nova plataforma, sem fluxos antecipados nesta entrega.
- A documentação oficial de testes deve ser sincronizada com JUnit 6 (veja a seção abaixo).

## JUnit 6 e a especificação do integrador

A especificação do integrador e a Estratégia de Testes v5.5 citam JUnit 5. O Spring Framework 7,
base do Boot 4, exige JUnit 6 (Jupiter 6.0.3 no parent 4.1.2), e forçar JUnit 5 sobre o Boot 4
quebraria o suporte de testes do Spring. A `PL-D3` aceitou essa diferença e pediu que ela ficasse
nesta ADR. Para a equipe, a mudança é pequena: as anotações e a API do Jupiter são as mesmas, os
testes continuam em `org.junit.jupiter`, e o que caiu no JUnit 6 (Java 17+ como mínimo, APIs já
marcadas como obsoletas no 5) não era usado aqui. O PIT usa o plugin `pitest-junit5-plugin`, que
roda sobre a plataforma do JUnit 6 ([SPEC-024](../specs/024-teste-de-mutacao-pit.md)).

## Situação em 09/12/2026

A plataforma está em uso desde a T49 e serviu de base para todas as tarefas seguintes. A
persistência de domínio entrou com a migration V2 (T06) e as entidades JPA de cada módulo, com
`ddl-auto: validate`. CI, revisão e integração da T49 foram concluídos no `develop`.

## Referências

- [Guia oficial de migração Boot 4](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide)
- [POM publicado do Modulith 2.1.2](https://repo.maven.apache.org/maven2/org/springframework/modulith/spring-modulith-core/2.1.2/spring-modulith-core-2.1.2.pom)
- [Spring Data JPA](https://docs.spring.io/spring-data/jpa/reference/)
- [JUnit 6](https://docs.junit.org/6.0.3/overview.html)
- [Registro de decisões](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/develop/docs/project/decisoes.md): `PL-D3`.
