# SPEC-027 — Módulo audit: ouvintes e consulta

## Metadados

| Campo | Valor |
|---|---|
| Repositório | argos-backend |
| Issue | #27 |
| Tarefa | T52 |
| Tipo | Feature |
| Status | EM REVISÃO |
| Versão | 1.0 |
| Responsável | @vix-git |
| Sprint | Sprint 8 |
| Estimativa | 3 SP |
| Dificuldade | Média |
| Frente | Backend |
| Dependência | #9 — T06 |
| Branch | feature/modulo-auditoria |
| Destino | develop |

Issue oficial: https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/27

## 1. Contexto

O ARGOS necessita de uma trilha de auditoria institucional para registrar ações relevantes realizadas durante a utilização do sistema.

A T06 estabeleceu o modelo relacional, incluindo a tabela de auditoria e a infraestrutura de persistência de eventos do Spring Modulith.

A T52 deverá utilizar essa infraestrutura para consumir eventos dos módulos responsáveis pelas operações de negócio, persistir registros históricos e disponibilizar sua consulta à coordenação.

A trilha de auditoria institucional é distinta dos eventos de monitoramento dos computadores dos participantes.

## 2. Objetivo

Implementar o módulo audit, responsável pela persistência de registros de auditoria provenientes de eventos de aplicação e pela disponibilização de uma API de consulta autenticada, autorizada e filtrável.

## 3. Referências obrigatórias

- Issue #27 — T52.
- Issue #9 — T06.
- SPEC-009.
- Modelo relacional vigente.
- Arquitetura B3 e B9: `ARGOS — Planejamento do argos-backend.pdf`, documento de
  01/12/2026, disponibilizado fora do repositório em 05/12/2026; decisões nas páginas 6–8.
- RNF-10 — Integridade histórica.
- NFR-10 — Integridade histórica (registro).
- Plano de Testes v5.6.
- T14 — Eventos relacionados ao ingresso e à recusa de participação.
- T30 — Tela de auditoria.
- T42 — Relatório de resumo de teste.
- AGENTS.md.
- Contratos e decisões oficiais disponíveis em docs/project/.

Consultar as versões mais recentes dos documentos presentes no repositório.

Não inventar nomes de eventos, formatos de resposta, requisitos ou decisões arquiteturais.

## 4. Escopo

- Criar ou completar o módulo audit.
- Transferir a responsabilidade pela entidade de auditoria ao módulo proprietário, quando necessário.
- Reutilizar a tabela de auditoria estabelecida pela T06.
- Consumir eventos de aplicação do Spring Modulith.
- Registrar autor, ação, entidade, sessão, horário e detalhes pertinentes.
- Registrar aprovação de participante.
- Registrar encerramento de sessão.
- Registrar solicitação de relatório.
- Contemplar eventos de pedido e recusa de participação da T14.
- Implementar GET /audit.
- Implementar os filtros de consulta previstos no contrato.
- Restringir a consulta à coordenação.
- Proteger os registros contra alterações não autorizadas.
- Implementar testes automatizados.
- Registrar evidências para NFR-10 e T42.

## 5. Fora do escopo

- Tela de auditoria — T30.
- Alterações no frontend ou cliente desktop.
- Alterações no repositório argos-infra.
- Implementação integral das funcionalidades de outros módulos.
- Criação de um novo sistema de mensageria.
- Substituição do Spring Modulith por RabbitMQ para auditoria interna.
- Modificação retroativa da migration V2.
- Implementação de mecanismos gerais de expurgo.
- Exportação de auditoria em PDF ou CSV, salvo previsão explícita no contrato.
- Criação de endpoints públicos para inserir, modificar ou excluir registros de auditoria.
- Refatorações não relacionadas à T52.

## 6. Requisitos técnicos

### RT-01 — Diagnóstico do projeto

Antes da implementação, identificar:

- Estrutura Maven e módulos existentes.
- Configuração do Spring Modulith.
- Convenções arquiteturais.
- Entidade JPA de auditoria existente.
- Tabela e colunas físicas estabelecidas pela T06.
- Configuração do Event Publication Registry.
- Eventos de aplicação já publicados.
- Contratos dos módulos produtores.
- Configuração de segurança e identificação dos usuários.
- Convenções de controllers, DTOs, paginação e tratamento de erros.
- Contrato oficial do endpoint GET /audit.
- Disponibilidade das funcionalidades produtoras de eventos.

Registrar eventuais divergências entre a especificação e o estado atual do projeto.

### RT-02 — Módulo audit

Implementar o módulo audit conforme a arquitetura vigente.

O módulo deverá possuir os componentes necessários para:

- Receber eventos de aplicação.
- Converter eventos em registros de auditoria.
- Persistir registros.
- Consultar registros.
- Aplicar filtros.
- Expor a API autorizada.

Respeitar as regras de dependência entre módulos e os contratos públicos existentes.

Não acessar diretamente repositories, entidades internas ou implementações privadas de outros módulos.

Utilizar identificadores UUID para relacionamentos entre módulos, conforme as decisões arquiteturais existentes.

Não criar dependências circulares.

A organização de pacotes deverá seguir as convenções do repositório, sem introduzir um padrão arquitetural paralelo.

### RT-03 — Modelo de persistência

Reutilizar a estrutura de auditoria existente.

O DER da T06 estabeleceu os seguintes atributos, que deverão ser conferidos com a migration efetiva:

| Campo | Finalidade |
|---|---|
| id | Identificador do registro |
| usuario_id | Autor da ação |
| sessao_id | Sessão associada |
| acao | Ação realizada |
| entidade | Tipo da entidade envolvida |
| entidade_id | Identificador da entidade envolvida |
| detalhes | Informações complementares |
| ocorrido_em | Momento da ocorrência |

Preservar os tipos, restrições, relacionamentos e convenções definidos pela T06.

Caso a entidade de auditoria ainda esteja provisoriamente localizada no módulo application, transferi-la ao módulo proprietário sem duplicar o mapeamento JPA.

Não criar uma segunda tabela para a mesma responsabilidade.

Não utilizar Hibernate para alterar automaticamente o schema.

Qualquer alteração relacional indispensável deverá utilizar uma nova migration Flyway, respeitando a próxima versão disponível e as convenções da equipe.

Não modificar migrations anteriormente integradas.

### RT-04 — Registro do autor

O registro deverá identificar o usuário responsável pela ação.

Utilizar o UUID interno do usuário conforme o contrato de identidade.

Não confundir:

- Usuário responsável pela ação.
- Participante afetado.
- Professor responsável pela sessão.
- Identificador externo do provedor de identidade.

O autor deverá ser capturado a partir do contexto autenticado e transportado pelo evento, ou obtido por mecanismo equivalente previsto no contrato.

Não depender do SecurityContext da requisição original durante o processamento assíncrono.

Não confiar em identificadores de autor fornecidos livremente pelo cliente HTTP.

Para ações automáticas, utilizar a representação definida pelo contrato e pelas restrições do banco.

Não fabricar um usuário para preencher a auditoria.

### RT-05 — Registro temporal

Registrar o instante em que a ação ocorreu, e não simplesmente o horário em que o listener processou o evento.

Preservar a representação temporal adotada pelo backend.

Preferir Instant quando compatível com o modelo existente.

O horário original deverá permanecer estável em caso de reprocessamento do evento.

### RT-06 — Ouvintes do Spring Modulith

Utilizar @ApplicationModuleListener ou mecanismo transacional equivalente estabelecido no projeto.

Os ouvintes deverão:

- Consumir eventos públicos dos módulos produtores.
- Processar ações confirmadas.
- Persistir os registros em transação apropriada.
- Preservar os dados de autoria e ocorrência.
- Integrar-se ao Event Publication Registry existente.
- Permitir identificação e recuperação de falhas conforme a estratégia vigente.

Não substituir o mecanismo existente por publicação manual sem garantias transacionais.

Não gravar como concluída uma ação cuja transação de negócio sofreu rollback.

Não capturar e ignorar falhas de persistência apenas para concluir uma publicação.

### RT-07 — Eventos auditáveis

Implementar os ouvintes referentes às ações exigidas pela issue.

| Ação | Autor esperado | Entidade relacionada |
|---|---|---|
| Aprovação de participante | Usuário que realizou a aprovação | Participação |
| Encerramento de sessão | Usuário responsável ou origem automática definida no contrato | Sessão |
| Solicitação de relatório | Usuário solicitante | Relatório |
| Pedido de participação | Autor definido pelo contrato de ingresso | Participação ou entidade definida no contrato |
| Recusa de participação | Usuário ou origem responsável pela recusa | Participação ou entidade definida no contrato |

Os nomes técnicos dos eventos e os valores do campo acao deverão ser obtidos nos contratos oficiais e no código existente.

Não considerar os nomes descritivos desta tabela como enums definitivos.

Identificar outras ações principais previstas expressamente pelos contratos B3 e B9.

Não ampliar arbitrariamente a lista de eventos auditáveis.

Caso algum módulo produtor ainda não esteja disponível:

- Identificar o contrato correspondente.
- Implementar a integração somente quando o contrato estiver definido.
- Executar testes isolados dos ouvintes.
- Registrar a pendência de teste ponta a ponta.
- Não criar funcionalidades de negócio simuladas no código de produção.

### RT-08 — Idempotência e reprocessamento

Considerar que eventos podem ser entregues novamente durante recuperação de falhas.

Inspecionar a estratégia de identificação dos eventos e a configuração do Event Publication Registry.

Quando houver identificador estável de evento, utilizá-lo conforme a arquitetura aprovada para impedir duplicação indevida de registros.

A estratégia deverá diferenciar:

- Reprocessamento do mesmo evento.
- Duas ações legítimas realizadas sobre a mesma entidade.

Não deduplicar registros apenas por autor, ação e entidade, pois ações legítimas distintas podem possuir os mesmos atributos.

Não presumir que o Event Publication Registry oferece processamento exatamente uma vez em todos os cenários.

Caso seja indispensável alterar contratos ou criar uma restrição de unicidade adicional, justificar a necessidade e utilizar a estratégia de migração vigente.

Registrar limitações caso não exista uma identidade de evento confiável.

### RT-09 — Integridade histórica

A trilha deverá possuir comportamento append-only no fluxo normal da aplicação.

Os registros existentes deverão permanecer disponíveis para consulta e protegidos contra alterações não autorizadas.

Não disponibilizar operações de alteração ou exclusão pela API de auditoria.

Não implementar endpoints POST, PUT, PATCH ou DELETE para manipulação direta dos registros.

Evitar métodos públicos de domínio que permitam alterar registros consolidados.

Preservar as restrições de integridade da T06 e impedir exclusões em cascata que comprometam o histórico.

Não confundir proteção pela API com imutabilidade absoluta no banco.

Caso os documentos oficiais exijam proteção adicional na camada de persistência, implementar e testar essa proteção conforme o escopo aprovado.

### RT-10 — Endpoint GET /audit

Implementar o endpoint:

GET /audit

Respeitar o prefixo efetivo da API e as convenções já utilizadas pelos controllers.

Utilizar DTOs de resposta.

Não retornar diretamente entidades JPA.

O retorno deverá apresentar as informações de auditoria autorizadas pelo contrato.

A consulta deverá ser somente leitura e não alterar os registros existentes.

### RT-11 — Filtros

Consultar o contrato oficial para identificar os filtros obrigatórios.

Na ausência de definição específica, avaliar os seguintes filtros como proposta:

- Sessão.
- Usuário responsável.
- Ação.
- Tipo de entidade.
- Identificador da entidade.
- Data inicial.
- Data final.

Utilizar nomes de parâmetros compatíveis com o padrão da API.

Permitir combinação de filtros conforme o contrato.

Validar UUIDs, datas, intervalos e valores enumerados.

Entradas inválidas deverão ser tratadas conforme o padrão de erros da aplicação.

Utilizar consultas parametrizadas.

Não construir SQL por concatenação de valores recebidos do cliente.

### RT-12 — Paginação e ordenação

Preservar a convenção de paginação existente.

Na ausência de definição, propor paginação com limite máximo de registros por página.

A ordenação deverá ser determinística.

Preferir ordem decrescente de ocorrido_em, com um critério secundário estável para registros com o mesmo horário.

A ausência de resultados deverá retornar uma coleção ou página vazia conforme o contrato.

Não retornar toda a tabela de auditoria sem limite.

### RT-13 — Autorização

A consulta institucional da trilha deverá ser restrita ao papel coordenador.

Utilizar o mecanismo de autorização já adotado pelo backend.

Garantir que:

- Coordenador autenticado pode consultar registros autorizados.
- Professor sem o papel coordenador não pode acessar a trilha institucional.
- Participante não pode acessar a trilha institucional.
- Requisição sem autenticação válida é rejeitada.
- O papel professor, isoladamente, não concede permissão de coordenador.

Utilizar os códigos de resposta e o formato de erro previstos nos contratos existentes.

Confirmar a aplicação real das regras no SecurityFilterChain e/ou mecanismo equivalente.

Não criar permissões administrativas genéricas.

### RT-14 — Privacidade dos registros

Registrar somente informações necessárias à auditoria.

Não armazenar em detalhes:

- Senhas.
- Access tokens.
- Refresh tokens.
- Client secrets.
- Chaves privadas.
- Conteúdo integral de requisições com informações sensíveis.
- Dados de monitoramento sem relação com a ação auditada.

Utilizar uma estrutura explícita de detalhes permitidos.

Não serializar entidades completas indiscriminadamente.

### RT-15 — Desempenho e migrations

Avaliar as consultas e os índices existentes na tabela de auditoria.

Caso índices adicionais sejam necessários para os filtros, justificar sua criação conforme as consultas implementadas.

Utilizar a próxima versão Flyway disponível.

Não assumir que V3 ainda está livre.

Não implementar nesta tarefa índices ou constraints de outros módulos sem relação com a auditoria.

Preservar a migration V2 e seus checksums.

### RT-16 — Documentação e CI

Atualizar:

- SPEC-027.
- Índice docs/specs/README.md.
- Contratos técnicos diretamente relacionados, quando necessário.
- Documentação de testes e utilização.

Manter o README objetivo.

Preservar os checks existentes do CI.

Não alterar regras administrativas do GitHub.

Não introduzir outro workflow sem necessidade.

Sincronizar o status da SPEC-027 com o índice.

## 7. Critérios de aceitação

### CA-01 — Módulo audit

O módulo deverá ser reconhecido pela arquitetura vigente e passar nas verificações arquiteturais.

### CA-02 — Aprovação de participante

Dada uma aprovação de participante confirmada,

Quando o evento correspondente for processado,

Então deverá existir um registro de auditoria contendo o autor, a ação, a participação, a sessão e o momento da ocorrência.

### CA-03 — Encerramento de sessão

Dado o encerramento confirmado de uma sessão,

Quando o evento correspondente for processado,

Então deverá existir um registro de auditoria associado à sessão encerrada.

### CA-04 — Solicitação de relatório

Dada uma solicitação válida de relatório,

Quando o evento correspondente for processado,

Então deverá existir um registro com o solicitante, a ação e a sessão correspondente.

O registro deverá representar a solicitação, sem confundi-la com a conclusão da geração do relatório.

### CA-05 — Pedido e recusa de participação

Os eventos previstos pela T14 deverão ser registrados conforme os contratos existentes.

Quando o produtor ainda não estiver disponível, registrar separadamente a cobertura do listener e a pendência de integração.

### CA-06 — Consulta

Um coordenador autenticado deverá conseguir consultar a trilha de auditoria.

### CA-07 — Filtros

Os filtros deverão retornar somente os registros que atendam aos critérios informados.

### CA-08 — Autorização

Usuários sem o papel coordenador não deverão acessar a trilha institucional.

### CA-09 — Integridade histórica

Tentativas de alteração ou exclusão não autorizadas deverão ser impedidas, preservando a disponibilidade dos registros para consulta.

### CA-10 — Consistência transacional

Uma ação de negócio revertida não deverá produzir um registro de ação concluída.

### CA-11 — Reprocessamento

O reprocessamento de um evento não deverá gerar duplicações indevidas quando existir identidade estável e estratégia de idempotência aplicável.

### CA-12 — Qualidade e integração

Testes automatizados, verificações arquiteturais e análise estática deverão passar.

O PR deverá ser revisado por outra pessoa e integrado à develop.

## 8. Estratégia de testes

Os identificadores VT são exclusivos desta especificação.

| ID | Cenário | Resultado esperado |
|---|---|---|
| VT-01 | Verificar arquitetura | Módulo válido, sem ciclos |
| VT-02 | Processar aprovação | Registro persistido |
| VT-03 | Processar encerramento | Registro persistido |
| VT-04 | Processar solicitação de relatório | Registro persistido |
| VT-05 | Processar pedido de participação | Registro conforme contrato |
| VT-06 | Processar recusa de participação | Registro conforme contrato |
| VT-07 | Conferir autoria | UUID do autor correto |
| VT-08 | Conferir sessão | UUID da sessão correta |
| VT-09 | Conferir horário | Momento original preservado |
| VT-10 | Reverter transação de negócio | Sem registro de ação concluída |
| VT-11 | Reprocessar mesmo evento | Sem duplicação indevida |
| VT-12 | Registrar ações legítimas distintas | Registros distintos preservados |
| VT-13 | Consultar como coordenador | Acesso permitido |
| VT-14 | Consultar como professor | Acesso proibido |
| VT-15 | Consultar como participante | Acesso proibido |
| VT-16 | Consultar sem autenticação | Requisição rejeitada |
| VT-17 | Filtrar por sessão | Somente registros correspondentes |
| VT-18 | Filtrar por autor e ação | Somente registros correspondentes |
| VT-19 | Filtrar por período | Registros dentro do intervalo |
| VT-20 | Combinar filtros | Interseção dos critérios |
| VT-21 | Consultar página vazia | Resposta válida e vazia |
| VT-22 | Informar parâmetros inválidos | Erro conforme contrato |
| VT-23 | Verificar paginação e ordenação | Resultado determinístico |
| VT-24 | Tentar alterar registro | Alteração impedida |
| VT-25 | Tentar excluir registro | Exclusão impedida |
| VT-26 | Consultar após tentativa de alteração | Registro original preservado |
| VT-27 | Inspecionar detalhes | Sem credenciais ou dados indevidos |
| VT-28 | Simular falha do listener e recuperação | Comportamento conforme registry |
| VT-29 | Executar build completo | BUILD SUCCESS |
| VT-30 | Executar CI remoto | Verificações aprovadas |

Adaptar os casos aos filtros e contratos efetivamente disponíveis.

## 9. Caso oficial NFR-10

### NFR-10 — Integridade histórica (registro)

Referência: RNF-10 e Plano de Testes v5.6.

Objetivo:

Comprovar que registros históricos não podem ser alterados indevidamente e permanecem disponíveis para consulta autorizada.

Procedimento proposto, sujeito à confirmação do plano oficial:

1. Produzir ações válidas que gerem registros de auditoria.
2. Consultar e guardar os valores originais.
3. Tentar realizar alterações não autorizadas.
4. Tentar excluir registros por operações não permitidas.
5. Confirmar que as operações são rejeitadas.
6. Consultar novamente os registros como coordenador.
7. Comparar os dados originais e finais.
8. Registrar evidências.

Resultado esperado:

- Ações legítimas registradas.
- Alterações não autorizadas impedidas.
- Exclusões não autorizadas impedidas.
- Registros originais preservados.
- Consulta autorizada disponível.

A comprovação deverá utilizar o escopo e as etapas oficiais do Plano de Testes v5.6.

Não declarar PASS integral do NFR-10 quando apenas uma parte do requisito tiver sido validada.

## 10. Estratégia de integração

Utilizar a infraestrutura de testes existente.

Priorizar:

- PostgreSQL real via Testcontainers.
- Migrations Flyway reais.
- Publicação de eventos do Spring Modulith.
- Ouvintes reais.
- Persistência real.
- Testes de autorização HTTP.
- Verificações arquiteturais.

Não substituir a comprovação de persistência por mocks de repositories.

Testes dos ouvintes deverão publicar eventos no contexto transacional adequado.

Confirmar o commit da transação original antes de verificar o listener.

Utilizar espera assíncrona limitada e verificações reproduzíveis.

Não utilizar sleeps arbitrários como única garantia de processamento.

Diferenciar testes isolados de listener e testes ponta a ponta que acionam os produtores reais.

## 11. Plano de implementação

- [x] Ler AGENTS.md.
- [x] Conferir issue #27.
- [x] Confirmar dependência #9.
- [x] Conferir integralmente B3/B9. Planejamento do backend recebido e lido em 05/12; conferência e adequação da T52 registradas abaixo.
- [x] Inspecionar modelo de auditoria existente.
- [x] Inventariar eventos produtores.
- [x] Implementar ou completar módulo audit.
- [x] Implementar persistência.
- [x] Implementar ouvintes.
- [x] Implementar consulta.
- [x] Implementar filtros.
- [x] Implementar autorização.
- [x] Validar integridade histórica.
- [x] Validar rollback e reprocessamento.
- [x] Executar testes unitários e de integração.
- [x] Executar verificações arquiteturais.
- [x] Executar análise estática.
- [x] Registrar evidências para T42.
- [x] Atualizar documentação.
- [ ] Abrir PR.
- [ ] Confirmar CI verde.
- [ ] Obter revisão.
- [ ] Integrar à develop.

## 12. Registro de implementação e validação

Implementação em 05/12/2026 na branch `feature/modulo-auditoria`, a partir da spec
APROVADA v1.0. Status agora **EM REVISÃO**, sincronizado com o índice. Não houve
commit, push, PR, merge nem alteração em outro repositório. A issue não está concluída.

### Diagnóstico e rastreabilidade das fontes

| Fonte / requisito | Evidência encontrada | Decisão aplicada / limitação |
| --- | --- | --- |
| Issue #27 original | Consultada pelo `gh issue view 27 --repo Argos-Exam-Monitor-System/argos-backend --json title,body,state`: módulo audit, ouvintes, GET filtrável, NFR-10; status OPEN | Escopo da T52 preservado |
| Dependência #9 / SPEC-009 | Issue CLOSED, critérios de integração marcados; V2 e entidades presentes no HEAD `43f8cc4` | Dependência técnica disponível; o status antigo da SPEC-009 não foi reinterpretado nem alterado |
| Modelo T06 | `auditoria`: 8 colunas, PK UUID, FKs de usuário e sessão, JSON, TIMESTAMPTZ | Reutilização integral; entidade antes em `application` |
| Maven / Modulith | Boot 4.1.2, Modulith 2.1.2, JDK 21; sete módulos funcionais anteriores; detecção explícita e `:: api` | `audit` proprietário; `reports` apenas contrato; nove módulos fechados, sem ciclos |
| Registry | `spring-modulith-starter-jpa`, `event_publication` da V2, `completion-mode: update` | Reutilizado; nenhuma criação concorrente de schema, broker ou registry paralelo |
| Arquitetura oficial disponível | `argos-infra/docs/project/arquitetura/{README.md,c4.drawio}`, decisões, glossário e contratos; árvore remota de develop conferida | Limites de API, identidade, minimização e eventos transacionais respeitados |
| B3 e B9 integrais | Planejamento do backend de 01/12, recebido em 05/12: B3 nas páginas 6–7 e B9 na página 8, lidos integralmente | Pendência documental resolvida. B9 confirma listeners; B3 confirma propriedade das tabelas, referências por id e camadas enxutas. Auditoria adequada sem refatorar produtores |
| Documentos externos examinados | `ARGOS — Planejamento do argos-backend.pdf` disponibilizado posteriormente pelo responsável; também foram examinados planejamento da infra, apresentação, ZIP e planilha antigos | O novo PDF supre os textos B3/B9 antes ausentes. Decisões posteriores versionadas e contratos vigentes continuam prevalecendo em caso de divergência |
| T14 / PT-PD-09 | Quatro eventos oficiais em `participation :: api`, casos de uso HTTP reais, novo ingresso na mesma participação após recusa | Pedido, aprovação, recusa e saída auditados; a recusa permanece após reabertura |
| T13 / 011-Q-07 | `SessaoEncerrada` publicado no encerramento manual/automático; horário original disponível, autor manual ausente | Acrescentados `endedBy` e identidade do evento; autor resolvido na origem. Automático usa nulo e horário-limite |
| T27 / T51 | [Issue #22](https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/22) nomeia `RelatorioSolicitado`; `messaging.md` define ids, tipo, solicitante e data. Controller é só exemplo | Listener implementado pelo contrato; nenhum produtor fictício. Teste E2E de relatório BLOCKED |
| API T05 / T07 | `/api/v1/audit`, filtros session_id/user_id/action/from/to, Page, ProblemDetail; matriz COORDINATION já existente | Rota real substitui o exemplo, mantendo nomes e autorização; professor não recebe acesso institucional |
| Plano de Testes v5.6 | Original convertido em `argos-infra/docs/project/testes/plano-de-testes.md`, tabela 10: NFR-10, RNF-10, “Tentativa de alteração não autorizada” → “Alteração impedida e consulta preservada” | Teste automatizado executa essa parte para a trilha audit; não afirma PASS integral do histórico ARGOS |
| Migrations | V1 técnica, V2 modelo/registry, V3 catálogo, V4 eventos (T20) e V5 reserva de relatório (T48) já ocupadas | V6 exclusivamente com índices de consulta da auditoria; V2 não modificada |
| Análise estática | Spotless, Checkstyle e verificação arquitetural presentes | Preservados. JaCoCo e SpotBugs não estão integrados neste checkout; não foram adicionados nem simulados |

SHA-256 da V2 no HEAD e após a implementação, idêntico:
`594284a4b40c336e3b48361c35ad454ac800ee2b75214a74254298a7ad9728fc`.

### Conferência do planejamento recebido posteriormente

Documento: `ARGOS — Planejamento do argos-backend.pdf`, de Murilo, 01/12/2026, 8 páginas,
localizado no diretório pai do backend e lido integralmente em 05/12. SHA-256:
`7db06c799cb2e04e81b648c3ba1efbeba980bfa91b1274e68f4c9b83345d761c`.
O PDF permanece fora do repositório; nenhuma alteração foi feita no argos-infra.

| Trecho do planejamento | Conferência e atendimento na T52 |
| --- | --- |
| B3, pp. 6–7: módulos presets, reports e audit | Confirmado; audit possui tabela e consulta; reports contém somente o contrato exigido pelo listener enquanto o produtor T27 não existe |
| B3 regra 1: efeitos colaterais por eventos do Modulith com registry | Confirmado nos seis listeners; transação, rollback, falha e recuperação já cobertos por integração |
| B3 regra 2: cada módulo dono das tabelas, referências por id | Auditoria pertence a audit; tabela V2 preservada; referências UUID, sem associações JPA entre módulos |
| B3 regra 3: entidade JPA como modelo, DTOs HTTP e ports somente externos | Ajustado em audit: entidade única, AuditRepository interno, sem AuditStore/AuditRecord/AuditPage; DTOs só na borda HTTP |
| B9, p. 8: listeners de eventos, não Envers | Confirmado; quem, ação, momento e sessão são persistidos. A decisão não acrescenta catálogo de ações |
| B3, pp. 2–3: SessaoIniciada, ParticipanteDesconectado, AlertaGerado, PrintRegistrado | São eventos previstos para os módulos produtores; não existem neste checkout e B9 não exige auditoria indistinta de todos eles. Não se inventaram contratos ou listeners |
| B3: events passa a monitoring | Evolução da T20, já atribuída a ela na SPEC-006; renomeação transversal fora da T52. O módulo atual events permanece |
| B3: externalizar RelatorioSolicitado em api.relatorios.gerar | Responsabilidade da T27. O texto confirma o contrato consumido, mas não fornece um produtor implementado; E2E continua BLOCKED |
| B7: integração com PostgreSQL e RabbitMQ reais | PostgreSQL real executado pela T52; auditoria interna não usa RabbitMQ. Integração com broker fica com o produtor/externalizador T27 |
| Pronto quando: peças reais no Compose, CI, revisão e integração | O documento não comprova execução dessas etapas. Insomnia/ambiente integrado, NFR-10 completo, CI e revisão continuam pendentes |

Não foi necessário acrescentar eventos auditáveis, alterar endpoint, filtros, autorização,
migration ou payloads públicos. A alteração de código ficou na organização interna de audit
e nos doubles dos testes sem banco; os testes de persistência continuam usando PostgreSQL real.

Validação após a adequação à B3: `./mvnw clean verify`, em 05/12/2026 às 18:45:51 -03:00,
**BUILD SUCCESS — 784 testes, 0 falhas, 0 erros, 0 ignorados**. Os 29 casos da auditoria,
a verificação arquitetural dos nove módulos, OpenAPI, autorização, rollback, reprocessamento
e recuperação do registry passaram novamente. O JSON de exemplo abaixo e os arquivos de
evidência refletem essa nova execução. `git diff --check` também passou.

### Estrutura final e arquivos

```text
audit/
  pom.xml
  src/main/java/br/edu/argos/audit/
    package-info.java
    api/package-info.java
    usecases/{AuditFilter,ListAuditUseCase}.java
    listeners/AuditListeners.java
    persistence/AuditRepository.java
    persistence/entities/Auditoria.java
    http/{AuditController,AuditDtos}.java
reports/
  pom.xml
  src/main/java/br/edu/argos/reports/
    package-info.java
    api/{package-info,RelatorioSolicitado}.java
```

`Auditoria` saiu de `application/.../persistence/audit` e o controller saiu de
`application/.../contract/audit`: não há mapeamento JPA nem rota duplicados. A entidade
usa `@Immutable`, tem somente construtor/getters e mantém as 8 colunas da V2.
`Auditoria` é também o modelo usado nos ouvintes e no caso de uso, conforme B3.
`AuditRepository` possui apenas inserção append-only e busca, sem save/delete genéricos.
Foram removidos a porta interna `AuditStore` e os modelos intermediários `AuditRecord` e
`AuditPage`. A consulta usa `Page<Auditoria>` internamente; somente o controller monta DTOs.

Arquivos existentes ajustados: POM pai e POM `application`; quatro eventos públicos de
participação; `SessaoEncerrada` e `EndSessionUseCase`; testes `WithoutDatabase`,
`ApiAuthorizationMatrixTest`, `SessionsApiIntegrationTest`,
`PostgreSQLMigrationIntegrationTest` e `ApplicationModulesTest`; README, índice de specs,
OpenAPI e documentação de arquitetura/mensageria. Novos: módulos acima,
`V6__audit_query_indexes.sql`, `AuditIntegrationTest` e `docs/contracts/application-events.md`.
As mudanças nos testes existentes preservam verificações e adaptam a propriedade da entidade,
a nova migration, a identidade dos eventos e o repositório real da consulta.

### Eventos, autoria, transação, idempotência e privacidade

O [contrato de eventos](../contracts/application-events.md) documenta os seis eventos,
campos exatos, fontes, construtores compatíveis, estratégias e limites:

| Evento consumido | Ação gravada | Autor | Entidade / id | Tempo |
| --- | --- | --- | --- | --- |
| `IngressoSolicitado` | `participation.requested` | participantId | participation / participationId | requestedAt |
| `ParticipanteAprovado` | `participation.approved` | approvedBy | participation / participationId | approvedAt |
| `ParticipanteRecusado` | `participation.rejected` | rejectedBy | participation / participationId | rejectedAt |
| `ParticipanteSaiu` | `participation.left` | participantId | participation / participationId | leftAt |
| `SessaoEncerrada` | `session.ended` | endedBy; nulo no automático | session / sessionId | endedAt |
| `RelatorioSolicitado` | `report.requested` | requestedBy | report / reportId | requestedAt |

A sessão é sempre `sessionId`. O UUID do autor é interno e vem do produtor autenticado;
`EndSessionUseCase` agora o captura por `UserDirectory`. O listener não lê SecurityContext.
O automático não atribui falsamente a ação ao professor nem cria usuário de sistema.

`@ApplicationModuleListener` aguarda o commit produtor e executa em transação nova.
Falhas propagam e ficam no registry. O teste provoca uma FK de autor inexistente, verifica
FAILED sem auditoria, corrige a pré-condição e usa `IncompleteEventPublications` com filtro
para recuperar a publicação serializada. O registry termina a publicação e mantém o momento
original. Não foi criado endpoint de administração/reprocessamento nem job de retry paralelo.

A PK `auditoria.id` recebe o UUID estável `eventId` criado na origem, ou `reportId` na
solicitação de relatório. `ON CONFLICT (id) DO NOTHING` é atômico, não altera registros
existentes e preserva ações distintas com os mesmos demais atributos. Teste com duas
transações simultâneas comprova a PK. Não há promessa de exactly-once do registry.
Eventos legados sem eventId não podem ser deduplicados com segurança; autoria legada ausente
permanece nula. A publicação simultânea do mesmo objeto duas vezes foi observada deixando uma
publicação pendente no Modulith 2.1.2, mesmo com uma auditoria; produtores devem publicar uma
vez e recuperar pelo registry, conforme o contrato documentado.

Os detalhes são uma lista explícita de ids e indicadores do contrato. Não incluem credenciais,
requisições completas, dados de ambiente/monitoramento ou código de ingresso. Testes verificam
essa lista, a ausência do token real sintético e a preservação da recusa anterior.

### Endpoint e parâmetros definitivos

`GET /api/v1/audit`, somente coordenador autenticado. A matriz HTTP existente não mudou.
Professor isolado e participante: 403. Sem token: 401 com WWW-Authenticate Bearer.
Sem endpoints de inserção, alteração ou exclusão: POST/PUT/PATCH/DELETE em `/audit`
e `/audit/{id}` são negados (403 para usuários autenticados), inclusive ao coordenador.

| Parâmetro | Contrato |
| --- | --- |
| `session_id` | UUID opcional, igualdade com sessao_id |
| `user_id` | UUID opcional, igualdade com usuario_id (autor) |
| `action` | String opcional, 1–80 caracteres, não vazia/branca, comparação exata; ação desconhecida retorna página vazia |
| `from` | Instant ISO-8601 opcional; ocorrido_em >= from |
| `to` | Instant ISO-8601 opcional; ocorrido_em <= to; não pode anteceder from |
| `page` | Inteiro >= 0, padrão 0; page × size deve caber no offset JPA |
| `size` | Inteiro 1–200, padrão 50 |

Filtros combinam por AND. Ordem fixa `ocorrido_em DESC, id DESC`; não há parâmetro de sort.
O contrato existente já define os filtros; por isso não se acrescentaram filtros por entidade.
Criteria/JPA aplica filtros e paginação no PostgreSQL, com parâmetros, sem carregar a tabela.
A consulta usa transação read-only. A V6 indexa a ordem padrão e os prefixos sessão, autor e
ação com a mesma ordem temporal, sem tocar dados ou constraints da V2.

Envelope: `items`, `page`, `size`, `total_items`, `total_pages`; somente DTOs. UUIDs, datas,
intervalos e paginação inválidos retornam 400 em `application/problem+json`:

```json
{
  "type": "urn:argos:problem:validation-error",
  "title": "Requisição inválida",
  "status": 400,
  "detail": "Um ou mais campos são inválidos.",
  "instance": "/api/v1/audit",
  "errors": [{"field":"to","message":"deve ser maior ou igual a from"}]
}
```

Exemplo válido sem correspondência, executado nos testes:
`GET /api/v1/audit?session_id=<UUID inexistente válido>` → 200:

```json
{"items":[],"page":0,"size":50,"total_items":0,"total_pages":0}
```

Exemplo real capturado no teste NFR-10 da execução final de `clean verify`, com dados
sintéticos. Requisição:
`GET /api/v1/audit?session_id=cb5638bd-0075-454c-8507-27ed495a9774`, Bearer do coordenador. Resposta 200:

```json
{
  "items": [
    {
      "id": "742c1d2b-2919-40df-b556-d5777502016a",
      "user_id": "8a94898a-caa4-41d2-98c9-2135a0e06740",
      "session_id": "cb5638bd-0075-454c-8507-27ed495a9774",
      "action": "participation.approved",
      "entity": "participation",
      "entity_id": "f79c127c-2b65-43b0-ad05-e8a042aeccd0",
      "details": {
        "late_entry": false,
        "connection_id": "5745094d-2789-4294-b15a-ce5d12725398"
      },
      "occurred_at": "2026-12-05T21:45:30.087480Z"
    },
    {
      "id": "14c96ff9-322d-471e-979f-e6f5ecb662f4",
      "user_id": "7895aa12-3cf4-4101-88ab-a2593ac9aa74",
      "session_id": "cb5638bd-0075-454c-8507-27ed495a9774",
      "action": "participation.requested",
      "entity": "participation",
      "entity_id": "f79c127c-2b65-43b0-ad05-e8a042aeccd0",
      "details": {
        "late_entry": false,
        "reopened": false,
        "connection_id": "5745094d-2789-4294-b15a-ce5d12725398"
      },
      "occurred_at": "2026-12-05T21:45:30.066105Z"
    }
  ],
  "page": 0,
  "size": 50,
  "total_items": 2,
  "total_pages": 1
}
```

Esses ids pertencem ao banco descartável desse teste; em outro ambiente, utilize os ids
recebidos nas respectivas operações. O teste preservou exatamente o mesmo JSON antes e
depois das 24 tentativas indevidas.

### Comandos executados e resultados esperados/observados

Na raiz do backend, JDK 21 e Docker acessível. Testcontainers cria PostgreSQL
`postgres:16.6-alpine` e Flyway executa V1–V6 reais. Não usar profile `test` para os testes de
persistência: ele exclui datasource. Nenhum teste abaixo foi ignorado.

| Comando exato | Esperado | Observado |
| --- | --- | --- |
| `./mvnw spotless:apply` | Fontes formatadas sem alterar regras | PASS; diff revisado |
| `./mvnw -pl application -am test -Dtest=AuditIntegrationTest -Dsurefire.failIfNoSpecifiedTests=false` | Casos de auditoria, HTTP, rollback/replay/recuperação sem falhas | Rodada intermediária: 26 PASS; rodada combinada seguinte: 28 PASS. Versão final tem 29, todos executados no clean verify |
| `./mvnw -pl application -am test -Dtest=AuditIntegrationTest,ApplicationModulesTest,OpenApiDocumentTest -Dsurefire.failIfNoSpecifiedTests=false -Dargos.openapi.update=true` | Atualizar contrato e validar integração/arquitetura | PASS: 40 testes na rodada anterior ao último caso de parâmetro em branco |
| `./mvnw clean verify` | Build completo, testes anteriores, estilo e arquitetura aprovados | **BUILD SUCCESS; 784 testes, 0 falhas, 0 erros, 0 ignorados; 05/12/2026 18:45:51 -03:00, 1 min 31 s** |
| `git diff --check` | Sem erros de whitespace | PASS |

A primeira rodada direcionada teve erros de fixture/expectativa nos testes novos e evidenciou
a limitação de publicação duplicada concorrente do registry. Foram corrigidos o URN esperado,
a autenticação do teste de rollback e os relacionamentos reais da fixture. Concorrência da
inserção e reprocessamento do registry são verificados separadamente, com a limitação registrada.
O build final não contém falhas nem testes desativados. JaCoCo/SpotBugs não estavam presentes
no POM; Spotless, Checkstyle, Maven Enforcer e arquitetura foram preservados, sem mudar CI.

### Matriz VT e evidências para T42

Todos os métodos abaixo pertencem a `AuditIntegrationTest`, salvo indicação contrária.
Cada PASS corresponde a execução no `clean verify` final.

| ID | Cenário / método | Esperado e observado | Status |
| --- | --- | --- | --- |
| VT-01 | `ApplicationModulesTest` (2 casos) | Nove módulos, nove interfaces api, matriz restrita e verify sem ciclos | PASS |
| VT-02 | `realEnrollmentRejectionReopeningApprovalLeaveAndSessionEndAreAudited` | Aprovação real HTTP gravada com professor como autor | PASS |
| VT-03 | Mesmo método + `automaticEndHasNoFabricatedAuthorAndKeepsTheDeadline` | Encerramentos manual e automático reais auditados | PASS |
| VT-04 | `reportListenerUsesTheOfficialContractAndDeduplicatesByReportId` (2 casos) | Geral/individual via publicação transacional: autor, sessão, pedido, horário e identidade corretos | PASS listener; E2E BLOCKED |
| VT-05 | Fluxo real + `isolatedListenersKeepAuthorSessionEntityAndOriginalMicroseconds` | Pedido de ingresso auditado com participante como autor | PASS |
| VT-06 | Fluxo real com recusa e novo pedido | Recusa preservada após a mesma participação voltar a pendente | PASS |
| VT-07/08/09 | Fluxos reais e listener isolado | Autor distinto do afetado, sessão/entidade e horário original; microssegundos preservados | PASS |
| VT-10 | `producerRollbackRemovesBusinessChangeAndRegistryPublication` + `transactionalPublicationRollbackNeverCreatesAnAuditEntry` | Rollback do caso de uso real e da publicação elimina ação/publicação/auditoria | PASS |
| VT-11 | `replayKeepsOneEntryButDistinctEventsAtTheSameInstantSurvive` + `concurrentInsertOfTheSameIdentityIsAtomicInPostgreSQL` | Replay com mesmo id e duas inserções simultâneas mantêm uma linha | PASS |
| VT-12 | Mesmo teste + relatório | Ids distintos no mesmo instante preservam ações legítimas | PASS |
| VT-13 | Filtros/paginação/NFR-10 com coordenador | Consulta real HTTP 200 e dados do banco | PASS |
| VT-14/15/16 | `institutionalQueryRejectsOtherRoles` (3 casos) | Professor 403, participante 403, anônimo 401; ProblemDetail | PASS |
| VT-17/18/19/20 | `filtersIndividuallyAndCombinedAndUnknownActionReturnsAnEmptyPage` | Filtros individuais, limites inclusivos e interseção; string SQL maliciosa não amplia resultado | PASS |
| VT-21 | Mesmo método + paginação | UUID inexistente, ação desconhecida e página além do fim devolvem coleção vazia | PASS |
| VT-22 | `invalidParametersUseTheExistingProblemDetailContract` (13 casos) | UUIDs/datas inválidos, página/tamanho inválidos, ação vazia/branca/longa, intervalo e offset inválidos: 400 + errors | PASS |
| VT-23 | `paginationUsesTimeDescendingThenUuidDescendingWithNoDuplicates` | Página 0 e 1 sem duplicação, ordem temporal e desempate UUID, defaults e totais | PASS |
| VT-24/25/26 | `nfr10AuditScopeRejectsMutationsAndPreservesTheOriginalAuthorizedQuery` | POST/PUT/PATCH/DELETE negados, 24 tentativas; consulta final idêntica e disponível | PASS no escopo audit |
| VT-27 | Fluxo real + relatório | Lista de detalhes permitidos; sem token/código/credenciais/ambiente | PASS |
| VT-28 | `failedListenerRemainsInRegistryAndRecoversWithItsSerializedIdentity` | FK provoca FAILED; recuperação pelo registry completa uma linha com id/autor/data originais | PASS |
| VT-29 | `./mvnw clean verify` | 784 testes, zero falhas/erros/ignorados, BUILD SUCCESS | PASS |
| VT-30 | CI remoto | Checks do futuro PR aprovados | A EXECUTAR |

Evidências geradas pela execução, não versionadas:

- `application/target/surefire-reports/TEST-br.edu.argos.audit.AuditIntegrationTest.xml`: **29/0/0/0** (testes/falhas/erros/ignorados).
- Demais XMLs no mesmo diretório totalizam **784/0/0/0**, conferidos pela soma dos atributos.
- `application/target/audit-evidence/nfr10-before.json` e `nfr10-after.json`: igualdade JSON confirmada.
- `PostgreSQLMigrationIntegrationTest`: 7 PASS; `PostgreSQLDerConstraintsTest`: 13 PASS; `ApplicationModulesTest`: 2 PASS.
- `SessionsApiIntegrationTest`: 15 PASS; `ParticipationApiIntegrationTest`: 17 PASS, além das operações reais no teste de auditoria.
- Log local da execução: `/tmp/audit-b3-clean-verify.log` (artefato temporário).

### NFR-10 e resumo para T42

| Parte do procedimento oficial aplicada à auditoria | Resultado esperado | Resultado observado |
| --- | --- | --- |
| Produzir pedido/aprovação válidos | Ações principais registradas | Duas linhas por operações HTTP reais e consulta do coordenador 200 |
| Guardar consulta original | Fotografia dos campos do registro | JSON gravado em nfr10-before.json |
| Tentar alterações indevidas | Operações negadas | 24 respostas 403: quatro verbos, coleção/item, três papéis |
| Consultar novamente | Consulta autorizada disponível | 200; JSON em nfr10-after.json |
| Comparar conteúdo | Original intacto | Igualdade estrutural de todo o JSON e mesma contagem de linhas |

**Status do NFR-10 completo: A EXECUTAR.** A parte referente à API da trilha de auditoria
foi executada com PASS. Não se generaliza esse resultado para eventos/evidências/relatórios,
acesso SQL administrativo ou implantação institucional. O pedido de relatório real está BLOCKED
pela T27. B3/B9 foram conferidas no planejamento recebido posteriormente; a validação manual
pelo Insomnia continua pendente.
Este registro fornece evidência para a T42; não cria identificador oficial adicional.

### Reexecução manual pelo responsável

Comandos que podem ser executados novamente (resultados esperados para o estado final):

```bash
# Suite completa: BUILD SUCCESS, 784 testes e zero falhas/erros/ignorados.
./mvnw clean verify

# Só auditoria: 29 testes; PostgreSQL real, HTTP, registry, autorização, integridade.
./mvnw -pl application -am test -Dtest=AuditIntegrationTest -Dsurefire.failIfNoSpecifiedTests=false

# NFR-10 no escopo audit: um teste PASS e os dois JSONs iguais em target/audit-evidence.
./mvnw -pl application -am test -Dtest=AuditIntegrationTest#nfr10AuditScopeRejectsMutationsAndPreservesTheOriginalAuthorizedQuery -Dsurefire.failIfNoSpecifiedTests=false

# Produtores reais, schema, arquitetura: todos os testes selecionados passam.
./mvnw -pl application -am test -Dtest=SessionsApiIntegrationTest,ParticipationApiIntegrationTest,PostgreSQLMigrationIntegrationTest,PostgreSQLDerConstraintsTest,ApplicationModulesTest -Dsurefire.failIfNoSpecifiedTests=false

# Estilo sem modificar os arquivos: zero violações.
./mvnw spotless:check checkstyle:check
```

Para subir manualmente, com as variáveis documentadas no README, banco local e emissor
OIDC configurados, depois do `clean verify`:

```bash
java -jar application/target/application-0.0.1-SNAPSHOT.jar --spring.profiles.active=local
```

Esperado: aplicação inicia, Flyway aplica até V6 e Hibernate valida o schema. A configuração
local e as credenciais ficam fora dos arquivos versionados. Não iniciar outro processo na
mesma porta se a API já estiver rodando.

### Procedimento pelo Insomnia (A EXECUTAR)

**Para começar sem tokens e sem conhecer o fluxo de login**, siga o
[guia completo do Insomnia](../testing/027-auditoria-insomnia.md) e importe a
[coleção pronta com 24 requisições](../testing/027-auditoria-insomnia.json).
O guia explica usuário/senha local, OAuth 2.0 com PKCE na janela interna do Insomnia,
onde copiar cada token e a ordem de envio. A coleção preenche automaticamente datas e
ids das respostas; não inclui credenciais. O resumo abaixo permanece como referência.
A execução manual continua A EXECUTAR; preparar o roteiro não equivale a executá-lo.


Variáveis locais: `base_url=http://localhost:8080`, tokens obtidos pelo fluxo OIDC/PKCE
existente para coordenador, professor e participante; ids das respostas. Authorization do
Insomnia: Bearer Token em cada requisição. Nunca pôr token na URL nem exportar o ambiente com
segredos. Utilize usuários/dados sintéticos de laboratório.

1. Como professor, `GET {{base_url}}/api/v1/presets` e guarde `preset_id` disponível.
2. `POST {{base_url}}/api/v1/sessions`, Body raw JSON:

   ```json
   {"title":"Teste T52","class_group":"TEST","deadline":"<UTC futura em até 4 h>","preset_id":"<id retornado>"}
   ```

   Esperado: 201; guardar `session_id` e `code` retornados.
3. Como participante, `POST {{base_url}}/api/v1/enrollments`:

   ```json
   {
     "code":"<código retornado>",
     "notice_accepted_at":"<UTC atual>",
     "computer_id_hash":"aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
     "hostname":"LAB-TEST",
     "windows_user":"<matrícula sintética do participante>",
     "os":"Windows 11",
     "initial_state":{"programs":[],"browser_extensions":[],"vscode_extensions":[],"monitors":[],"network":{"interfaces":[]},"proxy":{"enabled":false}}
   }
   ```

   Esperado: 201; guardar participation_id/connection_id.
4. Como professor, `POST /api/v1/participations/{{participation_id}}/reject` (sem corpo): 200.
5. Repetir o ingresso como mesmo participante: 201, mesmo participation_id e nova connection_id.
6. Como professor, `POST /api/v1/participations/{{participation_id}}/approve`: 200.
7. Opcionalmente como participante, `POST /api/v1/participations/{{participation_id}}/leave`: 200.
8. Como professor, `POST /api/v1/sessions/{{session_id}}/end`: 200.
9. Como coordenador, após processamento assíncrono, consultar
   `GET {{base_url}}/api/v1/audit?session_id={{session_id}}`: 200, ações, autores e horários
   das operações, incluindo a recusa anterior e os dois pedidos. Se executou leave, seis linhas;
   sem leave, cinco. Evitar outras chamadas de ingresso para manter a contagem prevista.
10. Exercitar filtros: `&user_id={{professor_id_interno}}&action=participation.approved`,
    `&from=<UTC>&to=<UTC>`, `&page=0&size=1`. Esperado: interseção correta, janela inclusiva
    e ordem decrescente determinística. `size=201`, UUID inválido ou from > to: 400 + errors.
11. Repetir GET como professor sem coordenação e como participante: 403; sem token: 401.
12. Guardar JSON original e o id de uma auditoria. Tentar PATCH, PUT e DELETE em
    `{{base_url}}/api/v1/audit/{{audit_id}}`, inclusive como coordenador; 403. POST na coleção:
    403. Consultar novamente como coordenador: 200, conteúdo idêntico. Não usar SQL de alteração.
13. Não contabilizar o `POST /sessions/{id}/reports` de exemplo como prova de auditoria:
    aguardar implementação do produtor T27. O listener já é validado pelos testes transacionais.

### SQL somente leitura para conferência

Conectar ao banco apropriado com credencial de leitura, usando UUIDs obtidos na API.
As variáveis abaixo usam a sintaxe de parâmetros do cliente; substitua os marcadores por
valores UUID no seu cliente SQL. Não executar UPDATE/DELETE/TRUNCATE em dados históricos.

```sql
-- Parâmetro :session_id UUID; dados originais da trilha.
SELECT id, usuario_id, sessao_id, acao, entidade, entidade_id, detalhes, ocorrido_em
FROM auditoria
WHERE sessao_id = :session_id
ORDER BY ocorrido_em DESC, id DESC
LIMIT 200;

-- Autor interno e horário por ação, sem expor nome, matrícula ou identidade externa.
SELECT acao, usuario_id, entidade_id, ocorrido_em
FROM auditoria
WHERE sessao_id = :session_id
ORDER BY ocorrido_em, id;

-- Contagem de publicações por listener/estado: sem expor o payload serializado.
SELECT listener_id, status, count(*)
FROM event_publication
WHERE listener_id LIKE 'br.edu.argos.audit.%'
GROUP BY listener_id, status
ORDER BY listener_id, status;

-- Histórico do Flyway e índices efetivos.
SELECT version, description, checksum, success
FROM flyway_schema_history ORDER BY installed_rank;
SELECT indexname, indexdef FROM pg_indexes WHERE tablename = 'auditoria' ORDER BY indexname;
```

Esperado: auditorias das ações executadas; autores internos corretos e nulo apenas no
automático/legado sem autoria; publicações concluídas após sucesso; V1–V6 válidas; PK da V2
e quatro índices da V6. Os testes de falha/recovery consultam o registry durante a falha e
após recuperação, mas não expõem essa operação pela API.

### Comparação com todos os requisitos da issue #27

| Requisito da issue oficial | Resultado local |
| --- | --- |
| Módulo audit (B3) | Implementado; texto integral conferido e camadas ajustadas ao modelo JPA único, sem port de banco interno |
| Ouvintes Modulith: quem/o quê/quando/sessão (B9) | Texto integral conferido; confirma a implementação por listeners, sem Envers ou novas ações obrigatórias |
| GET /audit com filtros para coordenação | `/api/v1/audit` real; filtros, DTO, paginação e quatro perfis de acesso PASS |
| Aprovar participante aparece na trilha | Operação HTTP real com PostgreSQL e listener PASS |
| Encerrar sessão aparece na trilha | Manual e automático reais PASS |
| Pedir relatório aparece na trilha | Listener transacional geral/individual PASS; produtor real T27 BLOCKED |
| NFR-10 · Integridade histórica (registro) | PASS no escopo audit; integral A EXECUTAR, sem marcar o caso oficial como concluído |
| Ações principais na trilha | Disponíveis PASS; integração produtora de relatório pendente |
| Testes/análise estática verdes no CI | Build local PASS; CI remoto A EXECUTAR |
| PR revisado e integrado a develop | A EXECUTAR; não houve commit/push/merge |
| Tela T30 fora do escopo | Nenhuma tela ou alteração de frontend |

### Pendências e sugestão para revisão

- T27 (#22): implementar produtor real de `RelatorioSolicitado` na transação do pedido;
  executar E2E HTTP e externalização. T51 continua responsável pelos dados internos do relatório.
- B3/B9: pendência resolvida pela conferência do planejamento e adequação localizada de audit.
  A renomeação geral para monitoring e produtores de eventos futuros continuam nas tarefas donas.
- Eventos legados sem identidade confiável não têm garantia de deduplicação; autor ausente não
  é reconstruído por suposição. Conferir publicações antigas antes de promover a integração.
- Teste manual no Insomnia, NFR-10 completo, CI remoto, PR, revisão humana e merge pendentes.
- A proteção append-only é do fluxo normal/API e do mapeamento imutável, não uma garantia
  contra credenciais SQL com UPDATE/DELETE. Não se alteraram privilégios nem criou trigger geral.

Sugestão de commit (não executado):
`feat(audit): implementar trilha transacional e consulta da coordenação`.

Sugestão de título de PR:
`T52: auditar eventos do Modulith e implementar GET /api/v1/audit`.

Descrição sugerida:

> Implementa o módulo audit sobre a tabela da T06, substituindo o endpoint de exemplo por
> consulta paginada e filtrável restrita ao coordenador. Registra eventos oficiais de
> participação, encerramento e pedido de relatório após commit, com autor/horário de origem
> e idempotência pela PK. Acrescenta somente o contrato público de relatório; o produtor T27
> e seu E2E continuam pendentes. Inclui V6 de índices, OpenAPI e evidências parciais NFR-10/T42.
>
> Validação: `./mvnw clean verify` — 784 testes, 0 falhas, 0 erros, 0 ignorados; PostgreSQL
> Testcontainers, Flyway real, autorização, rollback, recuperação do registry e arquitetura.
> B3/B9 conferidas. Pendências: produtor de relatório, Insomnia, NFR-10 integral e CI remoto.

### Filtros por título e nome

`session_title` (até 200 caracteres) e `user_name` (até 150) buscam por trecho literal do título da sessão e do nome cadastrado do autor, respectivamente, sem diferenciar maiúsculas e minúsculas. Um valor em branco é tratado como filtro ausente. A consulta combina os filtros antes da paginação e mantém os parâmetros por ID. Um registro sem sessão ou autor associado não corresponde ao respectivo filtro por texto.

Validação dos filtros por texto. O comando `mvnw.cmd -pl application -am test -Dtest=OpenApiDocumentTest,AuditIntegrationTest,HistoryAndCoordinationIntegrationTest -Dsurefire.failIfNoSpecifiedTests=false -Dargos.openapi.update=true` regenerou o OpenAPI e passou com 44 testes, incluindo consultas paginadas no PostgreSQL. Em `mvnw.cmd -B clean verify`, os testes de auditoria, coordenação e OpenAPI passaram novamente. A suíte completa executou 994 testes e terminou com duas falhas de hash em arquivos do checkout com finais CRLF e um erro de provisionamento do leitor S3 no Docker Desktop.

## 13. Definition of Done

- [x] Módulo audit implementado.
- [x] Tabela existente reutilizada.
- [x] Ouvintes do Spring Modulith implementados.
- [x] Aprovação de participante registrada.
- [x] Encerramento de sessão registrado.
- [ ] Solicitação de relatório pelo produtor real. Listener PASS; E2E BLOCKED pela T27.
- [x] Eventos de pedido e recusa contemplados conforme T14.
- [x] Autor, ação, entidade, sessão e horário corretos.
- [x] GET /audit implementado.
- [x] Filtros funcionando.
- [x] Autorização da coordenação funcionando.
- [x] Registros protegidos contra alterações não autorizadas.
- [x] Testes de consistência transacional aprovados.
- [x] NFR-10 executado e registrado conforme cobertura real.
- [x] Evidências disponíveis para T42.
- [x] Testes e análise estática verdes.
- [x] Documentação atualizada.
- [x] Status da SPEC e índice sincronizados.
- [ ] PR revisado por outra pessoa.
- [ ] PR integrado à develop.

A implementação local não representa automaticamente a conclusão integral da issue.

## 14. Referências técnicas

- https://docs.spring.io/spring-modulith/reference/events.html
- https://docs.spring.io/spring-modulith/reference/testing.html
- https://spring.io/projects/spring-data-jpa
- https://spring.io/projects/spring-security

Utilizar as referências correspondentes às versões efetivamente instaladas no projeto.
