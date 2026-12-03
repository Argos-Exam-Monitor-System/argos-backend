# Plano de testes de referência

- **Fonte de origem:** Plano de Testes ARGOS v5.4, datado de 30/11/2026 — não
  disponibilizado no workspace.
- **Versão de origem:** v5.4, 30/11/2026, conforme informação recebida.
- **Regra:** CT, MQ, EVD, RPT, DER, NFR, TRN e LOAD não foram criados, renumerados
  nem mapeados sem a fonte oficial.

## Catálogos oficiais pendentes

| Família | Conteúdo disponível | Estado |
| --- | --- | --- |
| CT | Nenhum caso oficial localizado. | A EXECUTAR após disponibilização do plano. |
| MQ | Nenhum teste oficial de mensageria localizado. | BLOCKED por plano e contratos de fila ausentes. |
| EVD | Nenhum teste oficial de evidências localizado. | BLOCKED por plano e contrato do serviço ausentes. |
| RPT | Nenhum teste oficial de relatórios localizado. | BLOCKED por plano e contrato do serviço ausentes. |
| DER | DER-001 a DER-012 listados na [issue #9](https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/9). | [Registro individual para T42](../specs/009-migracao-v2-modelo-relacional.md#registro-para-t42), com o critério DER-008 atualizado pela PD-07. A edição integral v5.5 segue pendente. |
| NFR | Nenhum teste oficial não funcional localizado. | A EXECUTAR após disponibilização do plano. |
| TRN | Nenhum teste oficial de regra de negócio localizado. | A EXECUTAR após disponibilização do plano. |
| LOAD | Nenhum teste oficial de carga localizado. | A EXECUTAR após disponibilização do plano. |

## Testes existentes no repositório

Estes testes não recebem identificador oficial por falta de rastreabilidade
disponível. O estado abaixo registra presença no código, não resultado histórico.

| Teste | Escopo observado | Categoria técnica | Resultado histórico |
| --- | --- | --- | --- |
| `ArgosApplicationTest` | Contexto Spring, health, headers e negação de endpoints não autorizados. | Aplicação/segurança de fundação. | A EXECUTAR |
| `ApplicationModulesTest` | Seis módulos, interfaces `api`, matriz permitida e verificação Modulith. | Arquitetura/regressão. | A EXECUTAR |
| `PostgreSQLMigrationIntegrationTest` | PostgreSQL isolado, migration V1 e não reaplicação da migration. | Integração/persistência. | A EXECUTAR |

Depois de cada execução, a spec da issue deve registrar comando, data, ambiente,
resultado e evidência. Não altere retrospectivamente o resultado acima para PASS
sem evidência de execução correspondente.

## Execução atual desta adoção SDD

Em 01/12/2026, `./mvnw -B clean verify` foi executado com JDK 21.0.13 e Maven
3.9.11, com Docker acessível para Testcontainers. O reactor foi concluído com
sucesso: 13 testes, 0 falhas, 0 erros e 0 ignorados. Os relatórios locais da
execução estão em `application/target/surefire-reports/`:

| Teste | Execução atual |
| --- | --- |
| `ArgosApplicationTest` | PASS — 9 testes. |
| `ApplicationModulesTest` | PASS — 2 testes. |
| `PostgreSQLMigrationIntegrationTest` | PASS — 2 testes. |

Esse registro é uma evidência técnica da execução atual e não atribui
retroativamente casos oficiais ou resultados históricos às issues.
