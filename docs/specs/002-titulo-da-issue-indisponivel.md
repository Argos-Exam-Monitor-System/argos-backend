# Spec 002 — Issue #2: título indisponível

## Metadados

| Campo | Valor |
| --- | --- |
| Identificador da spec | 002 |
| Issue | #2 — título não recuperado |
| Link da issue | https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/2 |
| Status | EM TESTES, conforme informação da equipe. |
| Versão da especificação | 0.1.0 |
| Responsável | Não informado. |
| Dependências | Não confirmadas. |
| Fontes documentais | Brief SDD recebido em 01/12/2026; commit local `97a3467` com `Refs #2`; código e testes atuais; GitHub/PR indisponíveis nesta execução. |

> A referência no commit comprova um vínculo com a issue #2, mas não revela o
> título, a descrição ou os critérios originais. As seções “implementado” abaixo
> descrevem apenas o estado observável do código.

## Situação atual

| Aspecto | Registro |
| --- | --- |
| Solicitado | Não recuperado; o conteúdo real da issue permanece indisponível. |
| Implementado | Configuração técnica PostgreSQL/Flyway, migration V1 e teste de integração, observados no commit `97a3467` e no código atual. |
| Verificado | `./mvnw -B clean verify` passou em 01/12/2026: 13 testes, sem falhas, erros ou ignorados. |
| Ainda a testar/confirmar | Critérios de aceitação, requisitos e casos oficiais que não foram recuperados; cenários adicionais somente após confirmação de escopo. |
| Defeitos conhecidos | Nenhum defeito observado na execução atual; não há histórico suficiente para declarar ausência de defeitos da issue. |
| Pendências/bloqueadores | PD-01, PD-02 e PD-09; ver seção 11. |

## 1. Contexto

A equipe informou que a issue #2 está em testes. Não foi possível recuperar seu
conteúdo real no GitHub. O commit local `97a3467` referencia #2 e introduz suporte
técnico de PostgreSQL/Flyway, que é analisado nesta spec como implementação
observada, não como reconstituição do pedido original.

## 2. Objetivo

O objetivo original é desconhecido. O resultado observável é a adição de
configuração de PostgreSQL/Flyway e testes de migration, sem afirmação de que isso
corresponde integralmente ao objetivo da issue.

## 3. Escopo

Implementado e observável no código atual:

- dependências JDBC, PostgreSQL, Flyway e Testcontainers no módulo `application`;
- configuração Flyway e datasource local por variáveis de ambiente;
- migration `V1__initial_migration.sql` que cria `application_metadata` e registra
  a versão técnica 1;
- teste de integração com PostgreSQL 16 via Testcontainers para executar a migration
  e confirmar que ela não é reaplicada.

O escopo solicitado originalmente permanece aguardando recuperação da issue.

## 4. Fora do escopo

Não há exclusões oficiais recuperadas. O commit observado não implementa entidades
de domínio, endpoints de negócio, autenticação Keycloak/SUAP, RabbitMQ, MinIO,
relatórios, serviço de evidências ou SSE.

## 5. Rastreabilidade

| Tipo | Identificadores aplicáveis | Situação |
| --- | --- | --- |
| RF/RNF/RN | Nenhum confirmado. | Declaração de Requisitos não disponível. |
| Casos de uso | Nenhum confirmado. | Fonte não disponível. |
| CT/MQ/EVD/RPT/DER/NFR/TRN/LOAD | Nenhum confirmado. | Plano de Testes não disponível. |
| Código relacionado | Commit `97a3467` e arquivos alterados por ele. | Vínculo por `Refs #2`; não substitui rastreabilidade oficial. |

## 6. Regras de negócio

Nenhuma regra de negócio foi recuperada nem inferida a partir da migration técnica.

## 7. Requisitos técnicos

- **Componentes afetados:** `application`, profiles Spring, migration Flyway e
  teste de integração.
- **Persistência:** PostgreSQL com Flyway; migrations versionadas ficam em
  `application/src/main/resources/db/migration/` e uma migration aplicada não deve
  ser alterada sem autorização.
- **Configuração:** profile local usa `DB_HOST`, `DB_PORT`, `DB_NAME`,
  `DB_USERNAME` e `DB_PASSWORD`. O profile de teste desabilita datasource/Flyway
  para testes que não o requerem; o teste de migration injeta datasource isolado.
- **Segurança/privacidade:** não há credencial versionada no código observado; a
  configuração local exige a senha por variável de ambiente.
- **Contratos e transações:** nenhum contrato de API, regra de transação ou
  compatibilidade funcional foi recuperado na issue.

## 8. Critérios de aceitação

Os critérios originais não foram recuperados; nenhum CA foi inventado. Para concluir
a issue, a equipe deve recuperar ou confirmar os CA oficiais e relacioná-los às
verificações abaixo.

## 9. Estratégia de testes

| Camada/tipo | Cenário observável | Caso oficial | Prioridade | Estado |
| --- | --- | --- | --- | --- |
| Integração/persistência | Iniciar PostgreSQL isolado e aplicar V1. | Não mapeado. | A confirmar. | PASS em 01/12/2026 |
| Integração/persistência | Confirmar que V1 não é reaplicada no mesmo banco. | Não mapeado. | A confirmar. | PASS em 01/12/2026 |
| Regressão | Executar o reactor completo, incluindo segurança e arquitetura. | Não mapeado. | A confirmar. | PASS em 01/12/2026 |

Testes negativos, autorização, contrato de API, mensageria e carga não têm relação
confirmada com a issue; não foram declarados como cobertura dela.

## 10. Plano de implementação

- [x] Implementar os arquivos relacionados ao commit `97a3467` (evidência no Git; não equivale a aceitação).
- [ ] Recuperar descrição e critérios oficiais da issue #2.
- [ ] Mapear RF/RNF/RN e casos oficiais aplicáveis.
- [x] Executar e registrar os testes de integração e regressão aplicáveis.
- [ ] Corrigir defeitos encontrados dentro do escopo aprovado.
- [ ] Obter revisão/aprovação da equipe antes de alterar o status para CONCLUÍDA.

## 11. Dependências e decisões pendentes

| Item | Tipo | Efeito | Estado |
| --- | --- | --- | --- |
| PD-01 | Fontes oficiais de produto e testes. | Impede rastreabilidade e CA oficiais. | PENDENTE |
| PD-02 | Conteúdo da issue/PR no GitHub. | Impede confirmar escopo, responsável e critérios. | BLOQUEADA |
| PD-09 | Mapeamento de requisitos/casos. | Impede validação formal. | PENDENTE |
| Docker disponível | Dependência de ambiente. | Necessário para Testcontainers. | Disponível com acesso elevado; validação concluída. |

## 12. Registro de implementação e validação

| Campo | Registro |
| --- | --- |
| Arquivos modificados | Conforme commit `97a3467`: `application/pom.xml`, profiles, `application.yml`, migration V1, teste PostgreSQL e README. |
| Comandos executados | Análise estática do histórico, POMs, configurações e migration; `./mvnw -B clean verify` em 01/12/2026. |
| Testes executados | PASS atual: 13 testes, 0 falhas, 0 erros, 0 ignorados. Inclui `ArgosApplicationTest` (9), `ApplicationModulesTest` (2) e `PostgreSQLMigrationIntegrationTest` (2). |
| Resultados observados | Build completo bem-sucedido; a migration foi aplicada e não reaplicada no PostgreSQL Testcontainers. O status da issue permanece EM TESTES por informação da equipe. |
| Evidências disponíveis | Commit `97a3467`, arquivos versionados e relatórios locais em `application/target/surefire-reports/` da execução atual. |
| Defeitos encontrados | Nenhum defeito observado na execução atual; isso não valida CA originais indisponíveis. |
| Limitações | Conteúdo da issue, critérios, requisitos, casos oficiais, PRs e resultados históricos indisponíveis. |

## 13. Definition of Done

- [ ] Conteúdo e CA oficiais da issue recuperados ou confirmados pela equipe.
- [ ] Escopo implementado confrontado com os CA, sem extrapolação.
- [x] Testes de integração/regressão atualmente disponíveis executados e registrados
  com resultado real.
- [ ] RF/RNF/RN e casos oficiais aplicáveis mapeados, ou exceções aprovadas.
- [ ] Defeitos dentro do escopo resolvidos ou aceitos explicitamente.
- [ ] Documentação, segurança, migrations e compatibilidade revisadas.
- [ ] Revisão e aprovação da equipe registradas.
