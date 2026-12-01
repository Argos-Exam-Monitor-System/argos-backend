# Estratégia de testes de referência

- **Fonte de origem:** Estratégia de Testes ARGOS v5.4, datada de 30/11/2026 —
  documento não disponibilizado no workspace.
- **Diretrizes preservadas do brief SDD:** prioridades Essencial/Alta,
  Importante/Média e Desejável/Baixa; prioridade pode ter exceção justificada pelo
  risco; percentuais de saída permanecem propostas até confirmação da equipe.
- **Limite:** esta não é uma transcrição da estratégia oficial v5.4.

## Abordagem que as specs devem adotar

| Nível/tipo | Aplicação quando houver requisito e implementação |
| --- | --- |
| Unitário | Regras de negócio, invariantes e cenários negativos. |
| Integração | Persistência, transações, migrations, integrações entre módulos e contratos internos. |
| API e contrato | Contratos REST/SSE, validação de entrada, erros e compatibilidade pública. |
| Segurança | Autenticação institucional, autorização por papel/propriedade e tentativas de acesso indevido. |
| Regressão | Fluxos e comportamentos afetados por uma mudança. |
| Mensageria/resiliência | Idempotência, reentrega, falha e recuperação, quando RabbitMQ e contratos correspondentes existirem. |
| Desempenho/carga | Cenários de risco e metas oficialmente aprovadas. |

Os marcadores oficiais CT, MQ, EVD, RPT, DER, NFR, TRN e LOAD devem ser usados
exatamente como vierem no Plano de Testes. Não há catálogo disponível para criar ou
renumerar casos nesta base.

## Capacidades atuais verificadas no código

| Capacidade | Tecnologia atual |
| --- | --- |
| Testes de aplicação/HTTP | JUnit Jupiter 6.0.3, Spring Boot Test e cliente HTTP Java. |
| Arquitetura modular | Spring Modulith `ApplicationModules.verify()`. |
| PostgreSQL e migrations | Testcontainers PostgreSQL, Spring JDBC e Flyway. |
| Qualidade | Spotless, Google Java Format e Checkstyle, todos integrados ao build Maven. |
| Automação | GitHub Actions executando `./mvnw -B clean verify`. |

A SPEC-008 adota JUnit 6 como evolução técnica em relação ao JUnit 5 proposto
na Estratégia de Testes v5.4. A sincronização do documento oficial permanece
pendente de revisão da equipe; este arquivo não altera a fonte original.

Não há testes implementados para identidade Keycloak/SUAP, endpoints de domínio,
SSE, RabbitMQ, MinIO, Serviço de Relatórios, Serviço de Evidências, carga ou os
casos oficiais. A falta de implementação não é evidência de cobertura.

## Critérios e registros

- Cada spec deve relacionar somente casos oficiais efetivamente aplicáveis.
- O resultado de execução deve ser `PASS`, `FAIL`, `BLOCKED` ou `A EXECUTAR`.
- Um cenário bloqueado por uma decisão PD não deve ser executado como se o contrato
  estivesse definido.
- Evidências devem apontar para relatório de teste, log sanitizado, resultado de CI
  ou outro artefato reproduzível, sem dados pessoais ou credenciais.
- Metas percentuais e critérios de saída da v5.4 devem continuar marcados como
  proposta até confirmação formal da equipe.
