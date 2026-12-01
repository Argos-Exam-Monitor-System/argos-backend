# ADR 0002 — Spring Boot 4 e Spring Data JPA

- **Status:** Proposta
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
- O CI, revisão e integração ainda precisam ser confirmados; a aprovação desta ADR
  depende da equipe. A documentação oficial de testes deve ser sincronizada com JUnit 6.

## Referências

- [Guia oficial de migração Boot 4](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide)
- [POM publicado do Modulith 2.1.2](https://repo.maven.apache.org/maven2/org/springframework/modulith/spring-modulith-core/2.1.2/spring-modulith-core-2.1.2.pom)
- [Spring Data JPA](https://docs.spring.io/spring-data/jpa/reference/)
- [JUnit 6](https://docs.junit.org/6.0.3/overview.html)
