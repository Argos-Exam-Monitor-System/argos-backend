# Decisões pendentes

Os itens deste registro não são decisões tomadas. Cada spec deve citar os PD
aplicáveis e permanecer bloqueada quando a decisão for indispensável.

| ID | Decisão/insumo pendente | Impacto | Estado |
| --- | --- | --- | --- |
| PD-01 | Disponibilizar Declaração de Escopo, Declaração de Requisitos, C4, Estratégia e Plano de Testes v5.4, modelo de dados, casos de uso e mensageria. | Rastreabilidade de requisitos, casos e aceitação de todas as specs. | PENDENTE |
| PD-02 | Recuperar no GitHub títulos, descrições, critérios, responsáveis, PRs e backlog das issues. | Specs 001, 002 e índice de demais issues. | BLOQUEADA por acesso: token `gh` inválido e consulta pública indisponível nesta execução. |
| PD-03 | Definir contrato de IAM: Keycloak/SUAP, papéis, atributos, autenticação, autorização e tratamento de falhas. | `auth`, endpoints e testes de segurança. | PARCIAL: a [SPEC-007](../specs/007-seguranca-jwt-papeis-e-erros.md), aprovada em 02/12/2026, define emissor, claims (`sub`, `matricula`, `realm_access.roles`), papéis, hierarquia e respostas 401, 403 e 503. Continuam pendentes a audience, a federação com o SUAP (T33) e o comportamento com o Keycloak indisponível durante a prova (PD-14 do Plano v5.6). |
| PD-04 | Aprovar ou revisar a compatibilidade entre a arquitetura prevista com serviços independentes e a ADR 0001 de monólito modular, que ainda é `Proposta`. | Fronteiras, implantação e futuras specs. | PENDENTE |
| PD-05 | Definir contratos das filas `api.eventos.processar`, `api.evidencias.recebidas`, `api.relatorios.gerar` e `api.relatorios.concluidos`, incluindo payload, autenticação, idempotência e operação. | Mensageria, MQ e resiliência. | PENDENTE |
| PD-06 | Definir limites e contrato do Serviço de Relatórios Java/Spring Boot/JasperReports. | Geração de PDF, RPT e integrações. | PENDENTE |
| PD-07 | Definir limites e contrato do Serviço de Evidências Rust/Axum, incluindo upload, metadados, acesso a MinIO e retenção. | Evidências, EVD, privacidade e módulo `evidence`. | PENDENTE |
| PD-08 | Confirmar critérios de saída e percentuais da Estratégia/Plano de Testes v5.4. | Gate de qualidade e encerramento de issues. | PENDENTE; percentuais continuam propostas. |
| PD-09 | Mapear RF/RNF/RN e CT/MQ/EVD/RPT/DER/NFR/TRN/LOAD oficiais às issues e à implementação. | Rastreabilidade e Definition of Done. | PENDENTE |

## Decisões resolvidas

Nenhuma decisão arquitetural ou de produto formalmente aprovada foi localizada no
workspace. A existência de código, infraestrutura local ou ADR em status `Proposta`
não é registrada como decisão resolvida.
