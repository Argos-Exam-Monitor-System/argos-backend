# Referências do ARGOS

Este diretório torna consultáveis as fontes disponíveis para as specs. Cada arquivo
separa texto confirmado de lacunas documentais: ausência de fonte não autoriza
completar requisitos por suposição.

## Inventário de fontes em 01/12/2026

| Fonte esperada | Situação | Uso nesta base |
| --- | --- | --- |
| Declaração de Escopo ARGOS | Não localizada no workspace. | [scope.md](scope.md) registra o que foi informado no brief e o que falta. |
| Declaração de Requisitos ARGOS | Não localizada no workspace. | [requirements.md](requirements.md) preserva os intervalos de identificadores sem inventar texto. |
| Diagrama de Arquitetura C4 | Não localizado no workspace. | [architecture.md](architecture.md) distingue a arquitetura indicada no brief do código. |
| Estratégia de Testes v5.4, 30/11/2026 | Não localizada no workspace. | [test-strategy.md](test-strategy.md) preserva somente as diretrizes recebidas. |
| Plano de Testes v5.4, 30/11/2026 | Não localizado no workspace. | [test-plan.md](test-plan.md) não inventa casos oficiais. |
| Modelo de dados, casos de uso e mensageria | Não localizados. | Dependências e pendências estão em [pending-decisions.md](pending-decisions.md). |
| Código, POMs, migrations, CI e documentação técnica deste repositório | Disponíveis. | Evidenciam o estado de implementação, não requisitos oficiais. |
| `../argos-infra` no mesmo workspace | Disponível, mas é outro repositório. | Evidencia infraestrutura local; não é contrato de produto do backend. |
| GitHub issues e pull requests | Consulta não disponível nesta execução: `gh` tem token inválido e a leitura pública falhou. | Títulos, descrições, PRs e backlog não foram deduzidos por commits. |

## Regras de precedência

1. Requisitos e decisões oficialmente aprovados pela equipe prevalecem.
2. Specs aprovadas detalham uma issue sem contrariar as fontes oficiais.
3. ADR aprovada registra uma decisão arquitetural; a ADR 0001 existente permanece
   com status `Proposta`.
4. Código e testes evidenciam somente o comportamento implementado.
5. O brief de adoção SDD fornecido com esta tarefa é uma orientação de organização e
   contexto; não substitui os documentos formais ausentes.

Ao receber uma fonte oficial, transcreva-a para Markdown preservando versão,
identificadores e significado, registre o caminho/origem e revise as specs
impactadas antes de alterar código.
