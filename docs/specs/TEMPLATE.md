# Spec <NNN> — <título real da issue>

> Copie este template para `docs/specs/<NNN>-<titulo-curto>.md`. Não preencha
> campos com suposições. Mantenha seções não aplicáveis como “não aplicável, com
> justificativa” e as desconhecidas como “aguardando fonte/decisão”.

## Metadados

| Campo | Valor |
| --- | --- |
| Identificador da spec | <NNN> |
| Issue | #<número> — <título> |
| Link da issue | <URL> |
| Status | RASCUNHO | APROVADA | EM IMPLEMENTAÇÃO | EM TESTES | EM REVISÃO | CONCLUÍDA | BLOQUEADA |
| Versão da especificação | 0.1.0 |
| Responsável | <nome ou não informado> |
| Dependências | <issues, serviços, ADRs ou nenhuma confirmada> |
| Fontes documentais | <links, versões e limitações de acesso> |

## 1. Contexto

Problema e motivação conforme a issue e as fontes aprovadas.

## 2. Objetivo

Resultado esperado, sem antecipar funcionalidades de outras issues.

## 3. Escopo

- <inclusão verificável>

## 4. Fora do escopo

- <exclusão explícita>

## 5. Rastreabilidade

| Tipo | Identificadores aplicáveis | Fonte/observação |
| --- | --- | --- |
| Requisitos funcionais | RF-<n> | |
| Requisitos não funcionais | RNF-<n> | |
| Regras de negócio | RN-<n> | |
| Casos de uso | <id> | |
| Casos de teste | CT-/MQ-/EVD-/RPT-/DER-/NFR-/TRN-/LOAD-<id> | |

Não crie ou renumere identificadores oficiais. Se o catálogo não estiver disponível,
registre a lacuna e bloqueie a aprovação quando ela impedir a validação.

## 6. Regras de negócio

Condições, invariantes, restrições e comportamento esperado. Cite a fonte de cada
regra.

## 7. Requisitos técnicos

Preencha somente o que se aplicar: componentes e responsabilidades; contratos de
API; validação; autenticação/autorização; erros; persistência/migrations;
transações; mensageria/idempotência; segurança/privacidade; compatibilidade.

## 8. Critérios de aceitação

- **CA-01 — <nome>:** Dado <estado>, quando <ação>, então <resultado verificável>.

## 9. Estratégia de testes

| Camada/tipo | Cenário | Caso oficial | Prioridade | Estado |
| --- | --- | --- | --- | --- |
| Unitário | | | Essencial/Importante/Desejável | A EXECUTAR |
| Integração | | | | A EXECUTAR |
| API/contrato | | | | A EXECUTAR |
| Negativo/segurança | | | | A EXECUTAR |
| Regressão | | | | A EXECUTAR |

Inclua mensageria, resiliência, persistência ou carga quando aplicáveis. Use somente
`PASS`, `FAIL`, `BLOCKED` e `A EXECUTAR` para resultados executados/planejados.

## 10. Plano de implementação

- [ ] <tarefa técnica pequena e verificável>
- [ ] <teste ou verificação correspondente>

As caixas devem refletir o progresso real.

## 11. Dependências e decisões pendentes

| Item | Tipo | Efeito | Estado |
| --- | --- | --- | --- |
| PD-<n> ou issue #<n> | Decisão/dependência | | PENDENTE/BLOQUEADA |

## 12. Registro de implementação e validação

| Campo | Registro |
| --- | --- |
| Arquivos modificados | |
| Comandos executados | |
| Testes executados | |
| Resultados observados | |
| Evidências disponíveis | |
| Defeitos encontrados | |
| Limitações | |

## 13. Definition of Done

- [ ] Escopo implementado sem alterações fora da issue.
- [ ] Todos os CA verificáveis atendidos.
- [ ] Testes aplicáveis executados e registrados com evidência.
- [ ] Rastreabilidade, documentação e decisões pendentes atualizadas.
- [ ] Compatibilidade, segurança e privacidade revisadas.
- [ ] Revisão e aprovação da equipe registradas.
