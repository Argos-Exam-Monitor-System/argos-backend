# SPEC-027 — Módulo audit: ouvintes e consulta

## Metadados

| Campo | Valor |
|---|---|
| Repositório | argos-backend |
| Issue | #27 |
| Tarefa | T52 |
| Tipo | Feature |
| Status | APROVADA |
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
- Arquitetura B3 e B9.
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

- [ ] Ler AGENTS.md.
- [ ] Conferir issue #27.
- [ ] Confirmar dependência #9.
- [ ] Conferir arquitetura e contratos.
- [ ] Inspecionar modelo de auditoria existente.
- [ ] Inventariar eventos produtores.
- [ ] Implementar ou completar módulo audit.
- [ ] Implementar persistência.
- [ ] Implementar ouvintes.
- [ ] Implementar consulta.
- [ ] Implementar filtros.
- [ ] Implementar autorização.
- [ ] Validar integridade histórica.
- [ ] Validar rollback e reprocessamento.
- [ ] Executar testes unitários e de integração.
- [ ] Executar verificações arquiteturais.
- [ ] Executar análise estática.
- [ ] Registrar evidências para T42.
- [ ] Atualizar documentação.
- [ ] Abrir PR.
- [ ] Confirmar CI verde.
- [ ] Obter revisão.
- [ ] Integrar à develop.

## 12. Registro de implementação

| Item | Valor |
|---|---|
| Módulo proprietário | audit |
| Tabela física | A confirmar |
| Entidade JPA | A confirmar |
| Eventos consumidos | A confirmar |
| Endpoint | GET /audit |
| Filtros definitivos | A confirmar |
| Estratégia de autorização | A confirmar |
| Estratégia de idempotência | A confirmar |
| Migration adicional | Somente se necessária |

### Resultados

Registrar cada teste com:

- Identificador.
- Resultado esperado.
- Resultado observado.
- Comando utilizado.
- Evidência.
- Status.

Status permitidos:

- PASS.
- FAIL.
- BLOCKED.
- A EXECUTAR.

### Caso oficial

| Caso | Status inicial |
|---|---|
| NFR-10 — Integridade histórica (registro) | A EXECUTAR |

### Pendências

Registrar funcionalidades produtoras indisponíveis, contratos não encontrados e testes integrados ainda não executados.

## 13. Definition of Done

- [ ] Módulo audit implementado.
- [ ] Tabela existente reutilizada.
- [ ] Ouvintes do Spring Modulith implementados.
- [ ] Aprovação de participante registrada.
- [ ] Encerramento de sessão registrado.
- [ ] Solicitação de relatório registrada.
- [ ] Eventos de pedido e recusa contemplados conforme T14.
- [ ] Autor, ação, entidade, sessão e horário corretos.
- [ ] GET /audit implementado.
- [ ] Filtros funcionando.
- [ ] Autorização da coordenação funcionando.
- [ ] Registros protegidos contra alterações não autorizadas.
- [ ] Testes de consistência transacional aprovados.
- [ ] NFR-10 executado e registrado conforme cobertura real.
- [ ] Evidências disponíveis para T42.
- [ ] Testes e análise estática verdes.
- [ ] Documentação atualizada.
- [ ] Status da SPEC e índice sincronizados.
- [ ] PR revisado por outra pessoa.
- [ ] PR integrado à develop.

A implementação local não representa automaticamente a conclusão integral da issue.

## 14. Referências técnicas

- https://docs.spring.io/spring-modulith/reference/events.html
- https://docs.spring.io/spring-modulith/reference/testing.html
- https://spring.io/projects/spring-data-jpa
- https://spring.io/projects/spring-security

Utilizar as referências correspondentes às versões efetivamente instaladas no projeto.