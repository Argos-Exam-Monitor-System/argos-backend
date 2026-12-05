# SPEC-021 — JaCoCo e análise estática no CI

## Metadados

| Campo | Valor |
|---|---|
| Repositório | argos-backend |
| Issue | #21 |
| Tarefa | T40-backend |
| Tipo | Feature |
| Status | APROVADA |
| Versão | 1.0 |
| Responsável | @vix-git |
| Sprint | Sprint 5 |
| Estimativa | 1 SP |
| Dificuldade | Baixa |
| Frente | Qualidade |
| Dependência | #5 — T03-backend |
| Branch | feature/jacoco-spotbugs-ci |
| Branch de destino | develop |

Issue oficial: https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/21

## 1. Contexto

O backend do ARGOS possui integração contínua estabelecida pela T03-backend, utilizando Maven e GitHub Actions.

O projeto possui arquitetura modular, testes automatizados e ferramentas de verificação de qualidade, incluindo Checkstyle e Spotless.

A T40-backend complementa essa infraestrutura com medição de cobertura de testes e análise estática de possíveis defeitos no código Java.

## 2. Objetivo

Integrar JaCoCo e SpotBugs ao processo de build e ao CI existente, disponibilizando relatórios de cobertura a cada execução válida e impedindo a aprovação de código com violações detectadas pelas verificações obrigatórias.

## 3. Escopo

- Configurar o JaCoCo no projeto Maven multimódulo.
- Coletar cobertura dos testes automatizados.
- Gerar relatório de cobertura consolidado.
- Disponibilizar relatórios HTML e XML.
- Publicar o relatório como artefato do GitHub Actions.
- Configurar SpotBugs.
- Integrar SpotBugs ao ciclo de verificação Maven.
- Preservar Checkstyle, Spotless e testes existentes.
- Garantir falha do CI quando SpotBugs detectar uma violação abrangida pela configuração.
- Executar testes positivos e negativos.
- Atualizar documentação e registrar evidências.

## 4. Fora do escopo

- Testes de mutação, previstos na T41-backend.
- Configuração do PIT/PITest.
- Definição arbitrária de porcentagem mínima de cobertura.
- Introdução de SonarQube ou serviços externos de qualidade.
- Refatorações arquiteturais sem relação com a tarefa.
- Implementação de novos requisitos funcionais.
- Alterações no modelo relacional ou nas migrations existentes.
- Alterações em outros repositórios.
- Reimplementação do CI já estabelecido pela T03-backend.

## 5. Rastreabilidade

| Referência | Relação |
|---|---|
| Issue #21 | Origem da especificação |
| Issue #5 / T03-backend | CI existente |
| Issue #8 / T49 | Atualização das versões do backend |
| T41-backend | Testes de mutação, fora do escopo |
| T42 | Registro das evidências de teste |
| AGENTS.md | Diretrizes de desenvolvimento |
| Estratégia de Testes | Qualidade e verificações automatizadas |

Não inventar identificadores oficiais de requisitos ou casos do Plano de Testes.

## 6. Requisitos técnicos

### RT-01 — Diagnóstico do projeto

Antes da implementação, identificar:

- Versão efetiva do Java.
- Versão do Spring Boot.
- Versão do Spring Modulith.
- Versão do Maven.
- Módulos existentes.
- Configuração de Surefire e Failsafe.
- Configuração de Checkstyle e Spotless.
- Workflow atual do GitHub Actions.
- Testes unitários e de integração existentes.
- Configuração atual do JaCoCo e SpotBugs, caso já existam.

Preservar as convenções estabelecidas nas tarefas anteriores.

### RT-02 — Compatibilidade

Selecionar versões estáveis do jacoco-maven-plugin e spotbugs-maven-plugin compatíveis com o Java e com as dependências efetivamente utilizadas.

Versionar explicitamente os plugins conforme a estratégia de gerenciamento de versões do projeto.

Não atualizar Spring Boot, Spring Modulith, JUnit, Java ou outras dependências sem necessidade comprovada e aprovação.

### RT-03 — JaCoCo

Configurar o plugin:

org.jacoco:jacoco-maven-plugin

Integrar o agente do JaCoCo ao ciclo de execução dos testes.

Utilizar o objetivo prepare-agent ou mecanismo equivalente oficialmente suportado.

As configurações deverão:

- Instrumentar o código Java executado pelos testes.
- Coletar dados de cobertura.
- Preservar argumentos de JVM existentes.
- Preservar configurações de Surefire e Failsafe.
- Contabilizar testes de integração efetivamente executados.
- Evitar sobrescrita indevida dos dados de cobertura.
- Funcionar durante a execução normal do Maven.

Não desabilitar testes para facilitar a geração do relatório.

### RT-04 — Cobertura multimódulo

O relatório deverá representar o código de produção dos módulos existentes.

Considerar que testes executados no módulo application podem exercitar classes dos demais módulos.

Utilizar report-aggregate ou uma estratégia equivalente que preserve essa cobertura entre módulos.

Preferir uma solução simples e compatível com a estrutura atual.

Caso necessário, criar um módulo exclusivamente técnico para agregação de cobertura, sem introduzir um novo módulo funcional do Spring Modulith.

Se a agregação for realizada em application, garantir que o próprio código de produção de application também seja incluído.

Não calcular a cobertura global utilizando média aritmética dos percentuais individuais dos módulos.

Verificar que as classes e pacotes relevantes realmente aparecem no relatório.

### RT-05 — Formatos do relatório

Gerar pelo menos:

- Relatório HTML navegável.
- Relatório XML com métricas de cobertura.

O relatório deverá disponibilizar, quando aplicável:

- Cobertura de instruções.
- Cobertura de linhas.
- Cobertura de branches.
- Cobertura de métodos.
- Cobertura de classes.

Documentar o caminho efetivo dos arquivos gerados.

Não versionar arquivos gerados em target/.

### RT-06 — Política de cobertura

A issue exige medição e disponibilização de cobertura, mas não estabelece porcentagem mínima.

Portanto:

- Registrar a cobertura observada.
- Não estabelecer limite mínimo arbitrário.
- Não reprovar o build exclusivamente por baixa cobertura.
- Não excluir classes apenas para aumentar artificialmente a porcentagem.

Qualquer exclusão tecnicamente necessária deverá ser específica, justificada e documentada.

### RT-07 — SpotBugs

Configurar o plugin:

com.github.spotbugs:spotbugs-maven-plugin

A análise deverá abranger o código de produção dos módulos Java existentes.

Configurar a execução do objetivo check no ciclo Maven, preferencialmente na fase verify.

O build deverá falhar quando forem detectados defeitos abrangidos pela configuração adotada.

Utilizar configuração explícita de falha, sem mascarar violações.

Definir e justificar o nível de esforço e o threshold da análise.

Preferir uma configuração rigorosa, compatível com o código existente e adequada ao escopo da tarefa.

### RT-08 — Tratamento de violações

Caso o SpotBugs identifique problemas existentes:

- Identificar classe, método, categoria e motivo.
- Diferenciar defeitos reais de falsos positivos.
- Corrigir problemas simples diretamente relacionados à análise.
- Preservar o comportamento funcional.
- Executar testes de regressão após as correções.

Não realizar refatorações extensas fora da tarefa.

Caso uma correção relevante ultrapasse o escopo, registrar o bloqueador.

Filtros de exclusão deverão ser específicos e justificados.

Não utilizar exclusões genéricas, supressões indiscriminadas, failOnError=false ou configurações destinadas exclusivamente a produzir um CI verde.

### RT-09 — Checkstyle e Spotless

Preservar as verificações existentes.

Confirmar que continuam sendo executadas no build e no CI.

Não substituir Checkstyle ou Spotless por SpotBugs, pois as ferramentas possuem responsabilidades diferentes.

Não reduzir a severidade das verificações existentes sem justificativa aprovada.

### RT-10 — Integração Maven

A execução principal de referência deverá permanecer:

```bash
./mvnw clean verify
```

Esse comando deverá executar:

- Compilação.
- Testes unitários.
- Testes de integração configurados.
- Verificações arquiteturais existentes.
- Checkstyle.
- Spotless.
- SpotBugs.
- Geração dos relatórios JaCoCo.

Não introduzir execução duplicada desnecessária da suíte de testes.

Confirmar a ordem efetiva das etapas no reactor Maven.

### RT-11 — GitHub Actions

Adaptar o workflow existente.

Preservar:

- Eventos de execução.
- Branches monitoradas.
- Nome dos checks existentes.
- Configuração do Java.
- Cache de dependências.
- Disponibilidade de Docker para Testcontainers.
- Permissões mínimas.
- Proteções de branches estabelecidas anteriormente.

Não criar um workflow concorrente sem justificativa.

Não utilizar continue-on-error para permitir aprovação de uma verificação obrigatória que falhou.

### RT-12 — Publicação de artefatos

Utilizar a ação oficial actions/upload-artifact, em versão suportada pelo GitHub Actions.

Nome sugerido:

jacoco-coverage-report

Publicar o diretório completo do relatório HTML, incluindo seus recursos auxiliares, e o relatório XML.

O artefato deverá estar disponível em todas as execuções normais que concluírem a geração da cobertura.

Se o build passar, a ausência do relatório deverá ser tratada como falha, e não como sucesso silencioso.

Em caso de falha posterior à geração, publicar o relatório disponível sem mascarar o erro original.

Quando uma falha de compilação ou de testes impedir a geração completa, registrar a limitação e preservar os resultados parciais existentes quando tecnicamente possível.

Não fabricar relatórios vazios para atender à exigência de artefato.

Não expor tokens, credenciais ou configurações sensíveis.

### RT-13 — Teste negativo do SpotBugs

Introduzir temporariamente um defeito Java detectável pelo SpotBugs.

O código de teste deverá:

- Compilar corretamente.
- Atender ao Checkstyle e Spotless.
- Não provocar falhas nos testes existentes.
- Ser detectado especificamente pelo SpotBugs.
- Produzir código de saída diferente de zero no build.

Sugestão de categoria: desreferenciamento de referência nula.

Executar o teste em ambiente de trabalho isolado ou por meio de fixture temporária.

Remover o código propositalmente defeituoso após a validação.

Para comprovação remota, utilizar um PR de teste controlado.

Não integrar o defeito à develop.

### RT-14 — Documentação

Atualizar o README com:

- Finalidade do JaCoCo.
- Finalidade do SpotBugs.
- Como executar as verificações localmente.
- Caminho do relatório HTML.
- Caminho do relatório XML.
- Como interpretar as métricas.
- Como acessar os artefatos no GitHub Actions.
- Como reproduzir a falha do SpotBugs.
- Limitações conhecidas.

Atualizar esta especificação e o índice conforme os resultados observados.

## 7. Critérios de aceitação

### CA-01 — Cobertura automática

Dado o backend configurado,

Quando o comando Maven de verificação for executado,

Então os testes deverão produzir dados reais de cobertura.

### CA-02 — Cobertura multimódulo

Dado um teste de integração que execute código de outro módulo,

Quando o relatório agregado for gerado,

Então essa execução deverá ser contabilizada corretamente.

### CA-03 — Relatórios

Dada uma execução normal bem-sucedida,

Quando o build terminar,

Então os relatórios HTML e XML deverão existir e possuir dados reais.

### CA-04 — Artefato remoto

Dada uma execução bem-sucedida do GitHub Actions,

Quando o workflow terminar,

Então o relatório deverá estar disponível para download na seção Artifacts.

### CA-05 — Análise estática

Dado código sem violações abrangidas pela configuração,

Quando o build executar,

Então SpotBugs e Checkstyle deverão passar.

### CA-06 — Detecção de defeito

Dado código Java compilável contendo um defeito detectável pelo SpotBugs,

Quando a análise executar,

Então o build deverá falhar por causa do SpotBugs.

### CA-07 — Teste remoto negativo

Dado um PR de teste contendo um defeito detectável pelo SpotBugs,

Quando o CI executar,

Então o workflow deverá falhar.

### CA-08 — Regressão

Dado o projeto com JaCoCo e SpotBugs integrados,

Quando os testes existentes forem executados,

Então as funcionalidades anteriores deverão continuar funcionando.

### CA-09 — Revisão e integração

O PR deverá apresentar testes e análise estática aprovados, relatório de cobertura disponível, revisão de outro integrante e integração à develop.

## 8. Estratégia de testes

| ID | Cenário | Resultado esperado |
|---|---|---|
| VT-001 | Compilar todos os módulos | Sucesso |
| VT-002 | Executar testes existentes | Sucesso |
| VT-003 | Gerar dados JaCoCo | Dados reais |
| VT-004 | Gerar relatório HTML | Disponível |
| VT-005 | Gerar relatório XML | Disponível |
| VT-006 | Verificar cobertura multimódulo | Módulos contabilizados |
| VT-007 | Verificar cobertura de testes entre módulos | Contabilizada |
| VT-008 | Executar Checkstyle | Sucesso |
| VT-009 | Executar Spotless | Sucesso |
| VT-010 | Executar SpotBugs com código válido | Sucesso |
| VT-011 | Introduzir defeito temporário | SpotBugs detecta |
| VT-012 | Verificar código de saída do build negativo | Diferente de zero |
| VT-013 | Remover defeito e repetir build | Sucesso |
| VT-014 | Executar CI remoto com código válido | Verde |
| VT-015 | Baixar artefato do JaCoCo | Disponível |
| VT-016 | Abrir PR com defeito controlado | CI vermelho por SpotBugs |
| VT-017 | Confirmar regressão das verificações existentes | Sucesso |
| VT-018 | Inspecionar arquivos e logs | Sem credenciais expostas |

Os identificadores VT são exclusivos desta especificação e não representam casos oficiais do Plano de Testes.

Registrar resultado esperado, resultado observado, comando utilizado, evidência e status.

## 9. Plano de implementação

- [ ] Ler AGENTS.md.
- [ ] Conferir issue #21.
- [ ] Confirmar dependência #5.
- [ ] Inspecionar POMs e workflow atual.
- [ ] Identificar configuração de testes.
- [ ] Selecionar versões compatíveis dos plugins.
- [ ] Configurar JaCoCo.
- [ ] Configurar agregação da cobertura.
- [ ] Configurar SpotBugs.
- [ ] Preservar Checkstyle e Spotless.
- [ ] Executar build inicial.
- [ ] Tratar eventuais violações.
- [ ] Adaptar workflow existente.
- [ ] Configurar publicação do artefato.
- [ ] Executar teste negativo local.
- [ ] Remover defeito temporário.
- [ ] Executar build final.
- [ ] Atualizar README.
- [ ] Registrar evidências para T42.
- [ ] Abrir PR.
- [ ] Confirmar CI verde.
- [ ] Conferir artefato remoto.
- [ ] Executar PR de teste negativo.
- [ ] Obter revisão.
- [ ] Integrar à develop.

## 10. Dependências

Dependência formal:

- Issue #5 — T03-backend.

Contexto técnico:

- Versões efetivas do backend após T49.
- Configuração Maven multimódulo.
- Docker disponível para os testes de integração.
- Workflow de CI existente.

Não introduzir dependências desnecessárias de outras tarefas.

## 11. Registro de implementação

| Item | Valor |
|---|---|
| Versão JaCoCo | A definir |
| Versão SpotBugs Maven Plugin | A definir |
| Estratégia de agregação | A definir |
| Caminho do relatório HTML | A definir |
| Caminho do relatório XML | A definir |
| Nome do artefato | A confirmar |
| Workflow modificado | A confirmar |
| Threshold SpotBugs | A definir |

### Resultados

Registrar individualmente os testes VT-001 a VT-018.

Status permitidos:

- PASS
- FAIL
- BLOCKED
- A EXECUTAR

Não registrar PASS para execuções não realizadas.

### Cobertura inicial

| Métrica | Cobertos | Total | Percentual |
|---|---:|---:|---:|
| Instruções | — | — | — |
| Linhas | — | — | — |
| Branches | — | — | — |
| Métodos | — | — | — |
| Classes | — | — | — |

Preencher exclusivamente com os resultados reais do relatório agregado.

### Arquivos modificados

A preencher durante a implementação.

### Pendências

A preencher durante a implementação.

## 12. Definition of Done

- [ ] JaCoCo integrado ao Maven.
- [ ] Dados reais de cobertura gerados.
- [ ] Cobertura multimódulo validada.
- [ ] Relatório HTML disponível.
- [ ] Relatório XML disponível.
- [ ] Relatório publicado como artefato do CI.
- [ ] SpotBugs integrado ao build.
- [ ] SpotBugs reprova defeitos detectados.
- [ ] Checkstyle preservado e aprovado.
- [ ] Spotless preservado e aprovado.
- [ ] Testes existentes aprovados.
- [ ] Teste negativo local aprovado.
- [ ] PR de teste com defeito reprova especificamente no SpotBugs.
- [ ] Nenhum defeito proposital permanece na implementação.
- [ ] Documentação atualizada.
- [ ] Evidências registradas para T42.
- [ ] Workflow verde no GitHub.
- [ ] PR revisado por outra pessoa.
- [ ] PR integrado à develop.

A implementação local não representa a conclusão integral da issue.

## 13. Referências

- Issue #21 — T40-backend.
- Issue #5 — T03-backend.
- Issue #8 — T49.
- AGENTS.md.
- https://www.jacoco.org/jacoco/trunk/doc/maven.html
- https://www.jacoco.org/jacoco/trunk/doc/report-aggregate-mojo.html
- https://spotbugs.github.io/spotbugs-maven-plugin/
- https://spotbugs.github.io/spotbugs-maven-plugin/examples/violationChecking.html
- https://docs.github.com/en/actions/concepts/workflows-and-actions/workflow-artifacts