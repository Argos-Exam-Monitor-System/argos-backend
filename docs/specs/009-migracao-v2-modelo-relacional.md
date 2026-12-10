# SPEC-009 — Migração V2 com o modelo relacional

## Metadados

| Campo | Valor |
|---|---|
| Repositório | argos-backend |
| Issue | #9 |
| Tarefa | T06 |
| Tipo | Feature |
| Status | EM REVISÃO |
| Versão | 1.0 |
| Responsável | @vix-git |
| Sprint | Sprint 5 |
| Estimativa | 5 SP |
| Dificuldade | Média |
| Frente | Backend |
| Dependências | #5 — T03-backend; #8 — T49 |
| Branch | feature/migracao-v2-modelo-relacional |
| Branch de destino | develop |
| Data planejada | 02/12/2026 |

Issue oficial: https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/9

## 1. Contexto

O backend do ARGOS utiliza PostgreSQL, Flyway, Spring Boot 4.x, Spring Data JPA, JUnit 6 e Spring Modulith, conforme as entregas anteriores.

O modelo relacional foi revisado em 01/12/2026, resultando no DER rev. 3, que incorpora alterações relacionadas às decisões PD-01, PD-07, PD-08, PD-09 e PD-18, além da tabela Auditoria.

Esta entrega estabelece a estrutura de persistência necessária para as próximas funcionalidades do backend.

O DER rev. 3 e seu DBML oficial deverão orientar a implementação das tabelas, tipos, relacionamentos e restrições.

## 2. Objetivo

Criar a estrutura completa do banco de dados por meio da migração V2 do Flyway, implementar as entidades JPA nos módulos responsáveis e garantir que as restrições DER-001 a DER-012 sejam aplicadas diretamente pelo PostgreSQL.

A implementação deverá ser validada com testes de integração utilizando Testcontainers.

## 3. Escopo

### Documentação

- Atualizar o DER no dbdiagram.io utilizando o DBML oficial da revisão 3.
- Atualizar o PDF Diagrama de Modelo Relacional no Drive da equipe.
- Registrar a revisão utilizada nas referências do repositório.
- Preservar o DBML oficial ou sua referência versionada.

As alterações no dbdiagram.io e no Drive serão realizadas pelo responsável humano, salvo autorização explícita para utilização de ferramentas conectadas.

### Persistência

- Criar a migração V2 do Flyway.
- Criar as 12 tabelas originais do DER rev. 3.
- Criar os enums previstos no modelo.
- Criar a tabela Auditoria, relacionada à T52.
- Criar a tabela de publicação de eventos do Spring Modulith, conforme B3.
- Implementar chaves primárias.
- Implementar chaves estrangeiras.
- Implementar restrições de unicidade.
- Implementar restrições NOT NULL e CHECK aplicáveis.
- Implementar índices compostos e parciais.
- Preservar a integridade referencial sem exclusão em cascata.

### JPA e arquitetura

- Criar entidades JPA nos módulos proprietários.
- Criar os enums Java correspondentes.
- Mapear UUID, JSON, campos temporais e demais tipos PostgreSQL.
- Utilizar referências por identificador entre módulos distintos.
- Preservar o teste arquitetural do Spring Modulith.
- Utilizar Flyway como responsável pela criação e evolução do schema.

### Testes

- Criar testes de migração com PostgreSQL real via Testcontainers.
- Validar individualmente DER-001 a DER-012.
- Validar as decisões PD incorporadas ao DER rev. 3.
- Validar a compatibilidade dos mapeamentos JPA.
- Executar regressão.
- Executar análise estática e build completo.
- Registrar evidências para a T42.

## 4. Fora do escopo

- Implementação das regras de negócio dos módulos.
- Criação de endpoints REST.
- Implementação da autenticação e autorização da T07.
- Implementação da federação SUAP.
- Processamento de eventos.
- Classificação automática de eventos.
- Implementação de captura ou envio de evidências.
- Geração de relatórios.
- Implementação do comportamento de auditoria da T52, além da tabela e do mapeamento necessários.
- Expurgo de registros da T29.
- Implementação de regras de ingresso e aprovação.
- Implementação do gerenciamento de presets.
- Implementação de operações de domínio não necessárias ao mapeamento e aos testes.
- Alterações em outros repositórios.

## 5. Rastreabilidade

### Fontes

| Referência | Relação |
|---|---|
| DER rev. 3 — 01/12/2026 | Modelo relacional vigente |
| DBML oficial rev. 3 | Definição detalhada do modelo |
| Issue #9 — T06 | Escopo da entrega |
| Issue #5 — T03-backend | Estrutura inicial do backend |
| Issue #8 — T49 | Spring Boot 4, JPA e JUnit 6 |
| B3 | Modularidade e publicação de eventos |
| T52 | Tabela Auditoria |
| T42 | Registro de evidências dos testes |
| PD-01 | Alertas armazenados em Eventos |
| PD-07 | Uma evidência por evento; SHA-256 não único |
| PD-08 | Exclusão lógica e preservação das regras |
| PD-09 | Participação única por sessão |
| PD-18 | Unicidade parcial do código de ingresso |

### Requisitos relacionados

- RF-04 e RF-06 — Identidade de participantes e computadores.
- RF-07 a RF-11 — Catálogo, presets e sessões.
- RF-12 — Código de ingresso.
- RF-17 a RF-23 — Participações, ingresso e conexões.
- RF-25 — Blacklist versionada.
- RF-35 a RF-40 — Eventos, alertas e evidências.
- RF-44 — Registro de análise de alertas.
- RF-45 a RF-49 — Relatórios, histórico e auditoria.
- RNF-07 — Prevenção de eventos duplicados.
- RNF-10 — Integridade do histórico.
- RNF-15 — Associação entre evidência e evento.
- RNF-17 — Metadados e referências do armazenamento de objetos.
- RNF-21 — Estrutura de integridade e sequência de eventos.

Essas relações representam cobertura estrutural de persistência, não implementação integral dos requisitos funcionais.

## 6. Decisões do modelo relacional

### PD-01 — Alertas

Não criar tabela Alertas.

A tabela Eventos deverá possuir:

- origem;
- classificacao;
- analisado_por_id;
- analisado_em.

Não utilizar a coluna gravidade do modelo anterior.

Eventos originados pelo servidor deverão admitir numero_sequencia e assinatura nulos.

Conferir os valores oficiais do enum tipo_origem_evento e implementar as restrições condicionais de acordo com o DBML e as decisões aprovadas.

Não permitir que eventos do cliente deixem de cumprir os campos obrigatórios de sequência e assinatura quando exigidos pelo contrato.

Não implementar a lógica de geração ou análise dos alertas nesta tarefa.

### PD-07 — Evidências

Cada evento poderá possuir no máximo uma evidência.

A coluna evento_id deverá ser:

- NOT NULL;
- chave estrangeira para Eventos;
- única.

A coluna sha256 não deverá possuir restrição de unicidade.

Dois eventos diferentes poderão possuir evidências com o mesmo SHA-256.

A lista de casos da issue ainda menciona a unicidade de SHA-256 no DER-008. Essa expectativa está desatualizada em relação à decisão explícita da PD-07 e ao DER rev. 3.

Implementar a decisão atualizada e registrar a divergência para correção do Plano de Testes.

### PD-08 — Presets

Adicionar PresetsBlacklist.excluido_em, permitindo exclusão lógica.

Preservar os relacionamentos históricos entre sessões e presets.

As versões da blacklist deverão armazenar uma cópia do conteúdo das regras em VersoesBlacklistSessao.conteudo.

Não implementar a lógica de atualização, cópia ou exclusão de presets nesta tarefa.

### PD-09 — Participações

Impedir mais de uma participação para o mesmo participante na mesma sessão.

Criar restrição de unicidade composta:

(sessao_id, participante_id)

Permitir que uma participação possua múltiplas conexões, respeitando o modelo relacional.

Não implementar a lógica de novo pedido de ingresso após recusa.

### PD-18 — Código de ingresso

A unicidade do código de ingresso deverá abranger somente sessões não finalizadas.

Criar índice único parcial sobre a representação de código definida no DER, codigo_acesso_hash, utilizando o estado oficial de finalização.

Confirmar o contrato de representação do código de ingresso.

A unicidade do hash não garante a unicidade do código original quando diferentes salts ou representações não determinísticas são empregados.

Caso esse contrato ainda não esteja definido, registrar a decisão necessária antes de declarar DER-003 integralmente atendido.

Não armazenar código de ingresso em texto claro apenas para contornar esse problema.

## 7. Requisitos técnicos

### RT-01 — Diagnóstico

Antes da implementação:

- Ler AGENTS.md.
- Ler integralmente esta especificação.
- Conferir a descrição original da issue #9.
- Verificar as dependências #5 e #8.
- Inspecionar o pom.xml.
- Identificar as versões efetivas de Spring Boot, Hibernate, Flyway, Modulith e Testcontainers.
- Analisar o schema e a migração V1 existentes.
- Identificar os módulos reais do backend.
- Ler o DER rev. 3 e o DBML oficial.
- Consultar o Plano de Testes v5.5 quando disponível.

Não inventar módulos, enums, cardinalidades ou decisões ausentes.

### RT-02 — Flyway

Criar a migração V2 seguindo a convenção já existente no projeto.

Nome sugerido, caso compatível:

`src/main/resources/db/migration/V2__create_relational_model.sql`

Preservar a migração V1.

Não alterar migrations já aplicadas ou compartilhadas.

Validar a execução da V2 sobre:

- banco vazio, executando V1 e V2;
- banco existente com a V1 aplicada.

Caso haja conflito com o schema anterior, registrar o problema e preparar uma migração compatível.

Não executar Flyway clean ou apagar bancos existentes.

### RT-03 — Tabelas obrigatórias

Criar as seguintes tabelas de domínio e auditoria, utilizando a convenção física de nomenclatura existente.

A listagem abaixo representa os atributos identificados no PDF do DER rev. 3. Tipos completos, nulabilidade, valores de enums, restrições e defaults deverão ser conferidos com o DBML oficial.

#### 1. Usuarios

- id
- identity_subject
- matricula
- nome_completo
- email
- criado_em

Garantir unicidade de identity_subject, matricula e email, conforme o DER.

#### 2. Computadores

- id
- identificador_hash
- nome_host
- criado_em

Garantir unicidade de identificador_hash.

#### 3. CatalogoItensBlacklist

- id
- nome
- categoria
- regras
- ativo
- criado_em

#### 4. PresetsBlacklist

- id
- nome
- autor_tipo
- autor_id
- origem_preset_id
- criado_em
- atualizado_em
- excluido_em

Preservar a referência ao autor e a referência de origem do preset.

#### 5. ItensPreset

- id
- preset_id
- catalogo_item_id
- tipo_item_livre
- valor_livre

Implementar a restrição que diferencia item de catálogo de item livre.

#### 6. SessoesAvaliacao

- id
- professor_id
- preset_id
- titulo_avaliacao
- turma
- descricao
- status
- horario_limite
- tipo_encerramento
- codigo_acesso_hash
- codigo_acesso_gerado_em
- blacklist_versao_atual
- criado_em
- iniciado_em
- finalizado_em

Garantir horario_limite obrigatório e índice único parcial do código.

#### 7. VersoesBlacklistSessao

- id
- sessao_id
- versao
- conteudo
- assinatura
- criado_em

Garantir unicidade composta de sessao_id e versao.

#### 8. Participacoes

- id
- sessao_id
- participante_id
- status_participacao
- aviso_aceito_em
- ingresso_tardio
- verificado_por_id
- verificado_em
- criado_em
- encerrado_em

Garantir unicidade composta de sessao_id e participante_id.

#### 9. Conexoes

- id
- participacao_id
- computador_id
- sistema_operacional
- conta_so
- conta_so_divergente
- situacao_inicial
- status_conexao
- troca_autorizada_por_id
- ingressado_em
- visto_por_ultimo_em
- ultimo_numero_sequencia
- encerrado_em

Preservar os vínculos obrigatórios com participação e computador.

#### 10. Eventos

- id
- conexao_id
- numero_sequencia
- origem
- tipo_evento
- classificacao
- item_blacklist
- blacklist_versao
- dados_evento
- ocorrido_em
- recebido_em
- assinatura
- divergencia_classificacao
- analisado_em
- analisado_por_id

Garantir unicidade de id e unicidade composta de conexao_id e numero_sequencia.

Permitir a representação de eventos do servidor conforme PD-01.

Não criar coluna gravidade ou tabela Alertas.

#### 11. Evidencias

- id
- evento_id
- sha256
- storage_key
- status_evidencia
- tamanho_bytes
- recebida_em
- criado_em

Garantir unicidade de evento_id.

Não criar unicidade para sha256.

#### 12. Relatorios

- id
- sessao_id
- participacao_id
- tipo_relatorio
- solicitado_por_id
- status_geracao
- solicitado_em
- processamento_iniciado_em
- gerado_em
- storage_key
- sha256
- paginas
- mensagem_erro

Relatórios individuais deverão exigir participação válida.

Preservar os metadados de geração e integridade previstos na revisão 3.

#### 13. Auditoria

- id
- usuario_id
- sessao_id
- acao
- entidade
- entidade_id
- detalhes
- ocorrido_em

Preservar as referências a usuário e sessão previstas no DER.

Não criar uma chave estrangeira polimórfica para entidade_id sem definição expressa no modelo.

Esta entrega cria a estrutura e seu mapeamento. A produção dos registros de auditoria pertence à T52.

### RT-04 — Enums

O DER rev. 3 apresenta os seguintes tipos enumerados:

- categoria_item_blacklist;
- tipo_autor_preset;
- tipo_item_livre;
- status_sessao_avaliacao;
- tipo_encerramento_sessao;
- tipo_status_participacao;
- tipo_status_conexao;
- tipo_origem_evento;
- tipo_classificacao_evento;
- status_evidencia;
- tipo_relatorio;
- status_geracao_relatorio.

Consultar o DBML oficial para identificar os valores exatos de cada enum.

Não inferir os valores exclusivamente pelos nomes dos tipos.

Implementar os tipos no PostgreSQL e seus correspondentes Java de maneira compatível.

Não utilizar persistência ordinal de enums.

Quando utilizados enums nativos PostgreSQL, configurar explicitamente o mapeamento Hibernate necessário.

### RT-05 — Tipos de dados

Preservar os tipos e limites definidos no DER e DBML.

Considerar:

- UUID para identificadores.
- VARCHAR com os limites especificados.
- CHAR(64) onde definido para SHA-256 ou assinatura.
- BIGINT para números de sequência.
- INTEGER para valores inteiros.
- BOOLEAN para indicadores.
- JSON para campos estruturados.
- Tipos temporais compatíveis com PostgreSQL.

O tipo datetime do modelo deverá ser convertido para um tipo temporal PostgreSQL compatível com a semântica do campo.

JSONB e TIMESTAMPTZ podem ser considerados decisões de implementação, desde que compatíveis com os contratos existentes e devidamente justificadas.

Não alterar silenciosamente os limites de tamanho do DER.

### RT-06 — Integridade referencial

Implementar todas as chaves estrangeiras do modelo.

Não utilizar ON DELETE CASCADE para registros históricos.

Utilizar comportamento restritivo apropriado, como NO ACTION ou RESTRICT.

Preservar:

- sessões com participações;
- participações com conexões;
- conexões com eventos;
- eventos com evidências;
- presets referenciados por sessões;
- demais relacionamentos históricos.

Não introduzir exclusão em cascata no JPA que contorne a intenção das restrições SQL.

### RT-07 — Restrições compostas

Implementar:

- Participacoes: UNIQUE(sessao_id, participante_id).
- Eventos: UNIQUE(conexao_id, numero_sequencia).
- VersoesBlacklistSessao: UNIQUE(sessao_id, versao).

Considerar corretamente a semântica de valores nulos no PostgreSQL.

Eventos do servidor com sequência nula não deverão conflitar indevidamente entre si.

### RT-08 — CHECK constraints

Implementar os CHECKs necessários aos casos DER e decisões aprovadas.

Incluindo:

- ItensPreset: alternativa válida entre referência ao catálogo e item livre.
- Relatorios: relatório individual exige participação.
- Eventos: campos condicionais conforme a origem, quando definidos pelas decisões oficiais.

Tratar explicitamente valores nulos, evitando condições SQL que sejam aceitas apenas por produzirem resultado desconhecido.

Não introduzir regras de negócio adicionais sem respaldo documental.

### RT-09 — Entidades JPA

Criar entidades JPA para as 13 tabelas de domínio e auditoria.

Utilizar as APIs jakarta.persistence compatíveis com a stack atual.

Preservar:

- nomes de tabelas e colunas;
- tipos;
- tamanhos;
- nulabilidade;
- identificadores;
- mapeamento de enums;
- mapeamento de JSON;
- relacionamentos permitidos.

O identificador dos eventos do cliente deverá ser preservado.

Não utilizar geração automática de identificadores que substitua o UUID recebido para eventos originados pelo cliente.

Evitar introduzir repositories, serviços e métodos de negócio não necessários nesta entrega.

### RT-10 — Spring Modulith

Distribuir as entidades pelos módulos proprietários já estabelecidos.

Antes de criar as classes, elaborar uma matriz contendo:

- tabela;
- entidade Java;
- módulo proprietário;
- pacote;
- dependências.

Não criar um módulo central contendo todas as entidades apenas por conveniência.

Entre módulos distintos, utilizar referências por UUID, sem associações JPA diretas que dependam de entidades internas de outro módulo.

Dentro do mesmo módulo, utilizar associações JPA quando apropriadas e compatíveis com a arquitetura.

As chaves estrangeiras deverão continuar existindo no banco, mesmo quando o Java representar a referência por UUID.

Executar o teste de arquitetura existente do Spring Modulith.

### RT-11 — Publicação de eventos do Spring Modulith

Criar a tabela de publicação de eventos exigida pela decisão B3.

Identificar a implementação de persistência de eventos efetivamente adotada e a versão do Spring Modulith.

Preferir o mecanismo JPA quando compatível com a decisão arquitetural e a configuração existente.

Utilizar o schema oficial correspondente à versão instalada.

Não inventar colunas nem copiar estruturas de versões incompatíveis.

Integrar a criação da estrutura ao Flyway conforme a arquitetura definida.

Evitar criação concorrente da mesma tabela pelo Flyway, Hibernate ou inicializadores automáticos.

Validar o funcionamento do Event Publication Registry no contexto da aplicação.

Não implementar os eventos de negócio das próximas issues.

### RT-12 — Configuração do Hibernate

Flyway deverá ser responsável pela criação e evolução do schema.

Utilizar validação do schema pelo Hibernate nos ambientes aplicáveis.

Configuração recomendada:

`spring.jpa.hibernate.ddl-auto=validate`

Não utilizar create, create-drop ou update para mascarar divergências da migração.

Preservar as configurações de conexão e profiles existentes.

### RT-13 — Testcontainers

Utilizar PostgreSQL real via Testcontainers, preferencialmente na mesma versão principal utilizada pela infraestrutura ARGOS.

A infraestrutura anteriormente documentada utiliza PostgreSQL 16.6. Confirmar a versão atual do argos-infra.

Utilizar as dependências compatíveis com JUnit 6 e Spring Boot 4 já adotadas na T49.

Não substituir PostgreSQL por H2, SQLite ou mocks para validar restrições específicas do banco.

Os testes deverão executar a migração Flyway real e tentar violar as restrições diretamente por SQL ou JDBC.

A validação JPA não substitui os testes de integridade do banco.

### RT-14 — Qualidade e CI

Preservar os testes anteriores.

Executar:

- teste de arquitetura do Modulith;
- testes de migração;
- testes de integração JPA;
- Spotless;
- Checkstyle;
- build completo.

Comando obrigatório:

`./mvnw clean verify`

Verificar que os testes Testcontainers são efetivamente executados pelo Maven e pelo CI.

Não aceitar build verde obtido com testes ignorados.

### RT-15 — Documentação

Atualizar as referências técnicas necessárias para identificar:

- DER rev. 3;
- migration V2;
- tabela proprietária por módulo;
- enums;
- decisões PD;
- restrições;
- resultados dos testes;
- divergências documentais;
- instruções de execução.

Não inventar a atualização externa do dbdiagram ou do Drive.

Registrar essas tarefas como concluídas somente após confirmação humana.

## 8. Critérios de aceitação

### CA-01 — Migração

Dado um banco PostgreSQL vazio, quando o Flyway executar as migrations, então o schema deverá conter as tabelas e tipos exigidos pela issue.

### CA-02 — Evolução

Dado um banco com a V1 aplicada, quando a V2 for executada, então a atualização deverá concluir sem alterar o histórico anterior indevidamente.

### CA-03 — Conformidade com o DER

Todas as tabelas, campos, tipos, tamanhos e relacionamentos deverão corresponder ao DER rev. 3 e ao DBML oficial.

### CA-04 — Integridade

O PostgreSQL deverá impedir as violações correspondentes aos casos DER-001 a DER-012.

### CA-05 — Alertas

O schema deverá representar registros e alertas na tabela Eventos e admitir eventos do servidor conforme PD-01.

Não deverá existir tabela Alertas.

### CA-06 — Evidências

O banco deverá impedir duas evidências para o mesmo evento e permitir evidências de eventos diferentes com SHA-256 idêntico.

### CA-07 — Código de ingresso

O índice parcial deverá impedir códigos equivalentes entre sessões não finalizadas e permitir reutilização em sessões finalizadas.

A cobertura da equivalência do código original deverá respeitar o contrato de hash adotado.

### CA-08 — Presets

A exclusão lógica deverá ser representável sem perda dos relacionamentos históricos e as versões da blacklist deverão possuir conteúdo próprio.

### CA-09 — Participações

O banco deverá impedir participações duplicadas para o mesmo participante e sessão e admitir múltiplas conexões válidas para uma participação.

### CA-10 — JPA

Os mapeamentos JPA deverão ser compatíveis com o schema criado pelo Flyway.

A aplicação deverá inicializar sem erros de validação do Hibernate.

### CA-11 — Modularidade

Cada entidade deverá estar no módulo responsável.

Referências entre módulos não deverão criar acoplamentos JPA indevidos.

O teste arquitetural do Spring Modulith deverá passar.

### CA-12 — Auditoria

A tabela Auditoria e seu mapeamento deverão existir conforme o DER rev. 3.

### CA-13 — Publicação de eventos

A estrutura de publicação de eventos deverá corresponder à versão e implementação adotadas do Spring Modulith.

### CA-14 — Testes

Os casos DER deverão ser executados em PostgreSQL real via Testcontainers, com evidências dos resultados.

### CA-15 — Documentação

O DBML do dbdiagram e o PDF no Drive deverão estar atualizados para a revisão 3.

### CA-16 — CI e revisão

O build, testes e análise estática deverão estar verdes no CI.

O PR deverá ser revisado por outra pessoa e integrado ao develop.

## 9. Estratégia de testes

### DER-001 — Usuarios

- Inserir usuário válido: deve passar.
- Repetir matrícula: deve falhar.
- Repetir identity_subject: deve falhar.
- Repetir email: deve falhar conforme DER rev. 3.

### DER-002 — Computadores

- Inserir computadores com identificadores distintos: deve passar.
- Repetir identificador_hash: deve falhar.

### DER-003 — SessoesAvaliacao

- Inserir sessão válida com horario_limite: deve passar.
- Inserir sessão sem horario_limite: deve falhar.
- Repetir representação do código entre sessões não finalizadas: deve falhar.
- Reutilizar representação do código de sessão finalizada: deve passar.
- Atualizar estado ou código de maneira que viole o índice parcial: deve falhar.

Registrar a cobertura adicional necessária quando a unicidade do código original depender do contrato de hash.

### DER-004 — Participacoes

- Inserir uma participação válida: deve passar.
- Repetir sessao_id e participante_id: deve falhar.
- Utilizar o mesmo participante em outra sessão: deve passar.

### DER-005 — Conexoes

- Inserir conexão com participação e computador válidos: deve passar.
- Inserir conexão sem vínculo obrigatório: deve falhar.
- Inserir conexão com referência inexistente: deve falhar.
- Inserir nova conexão para outro computador na mesma participação: deve passar.

### DER-006 — Eventos

- Inserir evento válido com sequência: deve passar.
- Repetir sequência na mesma conexão: deve falhar.
- Utilizar sequência igual em conexão diferente: deve passar.
- Inserir múltiplos eventos do servidor com sequência nula: deve passar quando respeitadas as demais restrições.

### DER-007 — Eventos

- Inserir evento utilizando UUID fornecido pelo cliente: deve passar.
- Tentar inserir novamente o mesmo UUID: deve falhar pela chave primária.
- Confirmar que o banco mantém apenas um registro para aquele identificador.

A implementação do tratamento idempotente de retransmissões pela aplicação permanece fora do escopo.

### DER-008 — Evidencias, atualizado pela PD-07

- Inserir evidência vinculada a evento válido: deve passar.
- Inserir evidência sem evento: deve falhar.
- Inserir evidência com evento inexistente: deve falhar.
- Inserir segunda evidência para o mesmo evento: deve falhar.
- Inserir evidências de eventos distintos com SHA-256 idêntico: deve passar.

Registrar explicitamente que o critério anterior de unicidade de SHA-256 foi substituído pela PD-07.

Preservar o identificador DER-008.

### DER-009 — VersoesBlacklistSessao

- Inserir versão válida: deve passar.
- Repetir a mesma versão na mesma sessão: deve falhar.
- Utilizar a mesma versão em outra sessão: deve passar.

### DER-010 — ItensPreset

- Inserir item válido do catálogo: deve passar.
- Inserir item livre válido: deve passar.
- Inserir item sem catálogo e sem valor livre: deve falhar.
- Inserir combinação simultânea incompatível de catálogo e item livre: deve falhar conforme o contrato oficial.
- Verificar campos obrigatórios de tipo e valor do item livre.

### DER-011 — Relatorios

- Inserir relatório geral válido: deve passar.
- Inserir relatório individual com participação válida: deve passar.
- Inserir relatório individual sem participação: deve falhar.

Não adicionar restrições de negócio não previstas no modelo.

### DER-012 — Integridade referencial

- Tentar excluir sessão que possui participações.
- Tentar excluir preset referenciado por sessão.
- Tentar excluir evento que possui evidência.
- Testar demais relacionamentos históricos relevantes.

As operações deverão ser recusadas sem remoção em cascata dos registros dependentes.

### Testes técnicos complementares

| ID | Cenário | Resultado esperado |
|---|---|---|
| VT-001 | Executar V1 e V2 em banco vazio | Migrações aprovadas |
| VT-002 | Executar V2 após V1 existente | Atualização aprovada |
| VT-003 | Executar Flyway validate | Histórico consistente |
| VT-004 | Conferir tabelas e colunas | Modelo completo |
| VT-005 | Conferir enums PostgreSQL | Valores oficiais |
| VT-006 | Inicializar Hibernate em validate | Schema compatível |
| VT-007 | Persistir e recuperar UUIDs | Mapeamento correto |
| VT-008 | Persistir e recuperar enums | Valores preservados |
| VT-009 | Persistir e recuperar JSON | Conteúdo preservado |
| VT-010 | Validar campos temporais | Sem perda indevida |
| VT-011 | Validar estrutura de Auditoria | Conforme DER |
| VT-012 | Validar registro de eventos Modulith | Estrutura compatível |
| VT-013 | Executar teste de arquitetura | Aprovado |
| VT-014 | Validar exclusão lógica de preset | Histórico preservado |
| VT-015 | Validar cópia de conteúdo da versão | Conteúdo independente |
| VT-016 | Validar eventos do servidor | Conforme PD-01 |
| VT-017 | Executar clean verify | BUILD SUCCESS |
| VT-018 | Validar CI | Verificações aprovadas |

### Qualidade das evidências

Os testes deverão isolar cada violação de restrição.

Não considerar uma falha de SQL genérica como prova de que a restrição correta funcionou.

Quando aplicável, verificar o SQLSTATE e o nome da constraint:

- 23502 — violação de NOT NULL;
- 23503 — violação de chave estrangeira;
- 23505 — violação de unicidade;
- 23514 — violação de CHECK.

Isolar transações após operações rejeitadas para evitar falsos positivos decorrentes de transações abortadas.

Utilizar exclusivamente dados fictícios.

### Registro para T42

Os casos DER usam PostgreSQL 16.6-alpine via Testcontainers 2.0.5,
JUnit 6 e V1 + V2 aplicadas pelo Flyway. O Surefire registra os casos em
`application/target/surefire-reports/TEST-br.edu.argos.persistence.PostgreSQLDerConstraintsTest.xml`.
Cada rejeição verifica o SQLSTATE e a constraint ou, para `23502`, a tabela e
a coluna. Cada chamada JDBC usa autocommit.

| Caso | Cenário positivo esperado e observado | Rejeição esperada e observada | Resultado para T42 |
| --- | --- | --- | --- |
| DER-001 | Usuários distintos e múltiplos emails nulos aceitos | `23505` em `uq_usuarios_identity_subject`, `uq_usuarios_matricula` e `uq_usuarios_email` | PASS |
| DER-002 | Identificadores de computadores distintos aceitos | `23505` em `uq_computadores_identificador_hash` | PASS |
| DER-003 | Sessão com horário-limite aceita. Hash repetido permitido em sessão finalizada e reutilizável após finalizar a sessão ativa | `23502` em `sessoes_avaliacao.horario_limite`. `23505` em `uq_sessoes_avaliacao_codigo_nao_finalizada` ao inserir hash ativo duplicado, mudar código ou reabrir estado conflitante | PASS para horário-limite e hash armazenado. BLOCKED para unicidade do código original, à espera do contrato da T13 |
| DER-004 | Mesmo participante em sessões distintas e participantes distintos na mesma sessão aceitos | `23505` em `uq_participacoes_sessao_participante` | PASS |
| DER-005 | Conexões de computadores distintos na mesma participação aceitas | `23502` em `conexoes.participacao_id` e `conexoes.computador_id`. `23503` em `fk_conexoes_participacao_id` e `fk_conexoes_computador_id` | PASS |
| DER-006 | Mesma sequência em conexões distintas e múltiplos eventos de servidor com sequência e assinatura nulas aceitos | `23505` em `uq_eventos_conexao_sequencia`. `23514` em `ck_eventos_campos_por_origem` para sequência ou assinatura ausente no cliente ou preenchida no servidor | PASS |
| DER-007 | UUID do cliente gravado uma única vez, com a sequência original | `23505` em `pk_eventos` com sequência distinta na segunda inserção. `23502` em `eventos.id` para UUID ausente | PASS |
| DER-008 | Evidências de eventos distintos com SHA-256 idêntico aceitas | `23502` em `evidencias.evento_id`. `23503` em `fk_evidencias_evento_id`. `23505` em `uq_evidencias_evento_id` mesmo com SHA-256 diferente | PASS com o critério atualizado pela PD-07 |
| DER-009 | Versões diferentes na mesma sessão e mesma versão em sessões distintas aceitas | `23505` em `uq_versoes_blacklist_sessao_versao` | PASS |
| DER-010 | Item de catálogo e item livre completo aceitos | `23514` em `ck_itens_preset_origem` para item vazio, mistura das alternativas ou item livre incompleto | PASS |
| DER-011 | Relatório geral sem participação e individual com participação válida aceitos | `23514` em `ck_relatorios_individual_participacao` para individual sem participação. `23503` em `fk_relatorios_participacao_id` para participação inexistente | PASS |
| DER-012 | Exclusão de preset sem vínculos aceita. Histórico preservado e 21 FKs com ação restritiva | `23503` em `fk_sessoes_avaliacao_professor_id`, `fk_sessoes_avaliacao_preset_id`, `fk_participacoes_sessao_id`, `fk_conexoes_participacao_id`, `fk_conexoes_computador_id`, `fk_eventos_conexao_id` e `fk_evidencias_evento_id` | PASS |

## 10. Plano de implementação

### Etapa 1 — Diagnóstico

- [x] Ler AGENTS.md.
- [x] Conferir issue #9.
- [x] Verificar dependências #5 e #8.
- [x] Inspecionar migração V1.
- [x] Inspecionar stack tecnológica.
- [x] Ler DER rev. 3.
- [x] Localizar DBML oficial.
- [x] Conferir valores dos enums.
- [x] Identificar módulos existentes.
- [x] Registrar divergências documentais.
- [x] Elaborar matriz de propriedade das tabelas.

### Etapa 2 — Migração

- [x] Criar V2.
- [x] Criar tipos enumerados.
- [x] Criar 12 tabelas originais.
- [x] Criar Auditoria.
- [x] Criar estrutura de publicação de eventos Modulith.
- [x] Criar chaves primárias.
- [x] Criar chaves estrangeiras.
- [x] Criar restrições NOT NULL.
- [x] Criar constraints UNIQUE.
- [x] Criar constraints CHECK.
- [x] Criar índice único parcial.
- [x] Garantir ausência de exclusão em cascata.
- [x] Validar PD-01.
- [x] Validar PD-07.
- [x] Validar PD-08.
- [x] Validar PD-09.
- [ ] Validar PD-18 integralmente. O índice foi verificado e o contrato do código original segue pendente.

### Etapa 3 — JPA

- [x] Criar enums Java.
- [x] Criar entidades nos módulos proprietários.
- [x] Mapear referências entre módulos por UUID.
- [x] Mapear tipos PostgreSQL.
- [x] Mapear campos JSON.
- [x] Mapear campos temporais.
- [x] Configurar Hibernate para validação.
- [x] Preservar integridade arquitetural.

### Etapa 4 — Testes

- [x] Configurar Testcontainers compatível.
- [x] Validar instalação limpa.
- [x] Validar atualização a partir da V1.
- [x] Executar DER-001.
- [x] Executar DER-002.
- [x] Executar DER-003.
- [x] Executar DER-004.
- [x] Executar DER-005.
- [x] Executar DER-006.
- [x] Executar DER-007.
- [x] Executar DER-008 atualizado.
- [x] Executar DER-009.
- [x] Executar DER-010.
- [x] Executar DER-011.
- [x] Executar DER-012.
- [x] Validar mapeamentos JPA.
- [x] Validar estrutura Modulith.
- [x] Executar regressão.
- [x] Executar clean verify.

### Etapa 5 — Documentação

- [x] Atualizar referências do repositório.
- [ ] Atualizar DBML no dbdiagram.
- [ ] Atualizar PDF no Drive.
- [x] Registrar resultados para T42.
- [x] Registrar decisões técnicas.
- [x] Atualizar SPEC-009.
- [x] Atualizar índice das specs.

### Etapa 6 — Revisão

- [ ] Abrir PR para develop.
- [ ] Confirmar CI verde.
- [ ] Obter revisão de outro integrante.
- [ ] Integrar ao develop.
- [ ] Atualizar situação da issue e da spec.

## 11. Dependências e decisões pendentes

- Issue #5 (T03-backend) fechada. A issue registra a proteção de `main` e `develop` e a verificação de rejeição de push direto. O merge de `develop` em `main` está no PR #30. A proteção foi conferida pelo registro da issue.
- Issue #8 (T49) fechada. A migração para Boot 4, JPA e JUnit 6 entrou em `develop` pelo PR #29 (`f5fad07`, implementação `09b016b`) e está na branch da T06.
- A [T13](https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/11) especifica o armazenamento como hash e a unicidade parcial. A representação estável do mesmo código original ainda precisa de definição.
- O Plano de Testes v5.5 integral não estava disponível. Os casos oficiais foram recuperados da issue #9. O enunciado do DER-008 da issue e a expectativa antiga do Plano de Testes precisam refletir a PD-07.
- A equipe deve confirmar as atualizações do dbdiagram.io e do PDF no Drive e realizar o fluxo de CI, revisão e integração ao `develop`.

## 12. Registro de implementação e validação

A implementação partiu da SPEC-009 v1.0 com status `APROVADA`. O PDF do DER
rev. 3 (01/12/2026) e o [DBML oficial versionado](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/develop/docs/project/modelo-de-dados/der-rev3.dbml)
coincidem na lista de 13 tabelas e de 117 colunas, nos tipos e tamanhos exibidos.
O DBML detalha as 21 FKs, a nulabilidade, as unicidades e os valores dos 12 enums.
O modelo não declara defaults de coluna. `usuarios.email` é opcional e único
quando informado. Os UUIDs são atribuídos pelo chamador, inclusive o UUID do
evento de cliente.

### Tecnologias

| Tecnologia | Versão |
|---|---|
| Java | 21.0.13.1 |
| Maven Wrapper | 3.9.11 |
| Spring Boot | 4.1.2 |
| Spring Data JPA | 4.1.2 |
| Hibernate ORM | 7.4.13.Final |
| Spring Modulith | 2.1.2 |
| PostgreSQL | 16.6-alpine |
| Flyway | 12.4.0 |
| Testcontainers | 2.0.5 |
| JUnit Jupiter | 6.0.3 |

### Propriedade das tabelas

| Tabela física | Entidade | Módulo atual | Pacote | Referências SQL |
| --- | --- | --- | --- | --- |
| `usuarios` | `Usuario` | `auth` | `br.edu.argos.auth.persistence.entities` | — |
| `computadores` | `Computador` | `participation` | `br.edu.argos.participation.persistence.entities` | — |
| `catalogo_itens_blacklist` | `CatalogoItemBlacklist` | `sessions` | `br.edu.argos.sessions.persistence.entities` | — |
| `presets_blacklist` | `PresetBlacklist` | `sessions` | `br.edu.argos.sessions.persistence.entities` | Usuário, preset de origem |
| `itens_preset` | `ItemPreset` | `sessions` | `br.edu.argos.sessions.persistence.entities` | Preset, item de catálogo |
| `sessoes_avaliacao` | `SessaoAvaliacao` | `sessions` | `br.edu.argos.sessions.persistence.entities` | Usuário, preset |
| `versoes_blacklist_sessao` | `VersaoBlacklistSessao` | `sessions` | `br.edu.argos.sessions.persistence.entities` | Sessão |
| `participacoes` | `Participacao` | `participation` | `br.edu.argos.participation.persistence.entities` | Sessão, participante, verificador |
| `conexoes` | `Conexao` | `participation` | `br.edu.argos.participation.persistence.entities` | Participação, computador, autorizador |
| `eventos` | `Evento` | `events` | `br.edu.argos.events.persistence.entities` | Conexão, analista |
| `evidencias` | `Evidencia` | `evidence` | `br.edu.argos.evidence.persistence.entities` | Evento |
| `relatorios` | `Relatorio` | `application` (provisório) | `br.edu.argos.persistence.report` | Sessão, participação, solicitante |
| `auditoria` | `Auditoria` | `application` (provisório) | `br.edu.argos.persistence.audit` | Usuário, sessão |
| `event_publication` | `DefaultJpaEventPublication` (biblioteca) | `application` | `org.springframework.modulith.events.jpa.updating` | — |

O catálogo e os presets ficam em `sessions`, que já responde pelas políticas de
monitoramento. O módulo `presets` está previsto pela T12. Os módulos definitivos
`reports` e `audit` estão previstos pelas issues #16 (T51) e #27 (T52), por isso
`application` abriga provisoriamente apenas seus mapeamentos. As referências são
UUIDs em Java, inclusive no mesmo módulo, e FKs no banco. As entidades não
adicionam dependências Java entre módulos de negócio.

### Migração e decisões técnicas

- `V2__create_relational_model.sql` cria os 12 tipos enumerados, as 12 tabelas do
  domínio, `auditoria` e `event_publication`. A V1 continua com a estrutura e o
  marcador `application_metadata` originais. O histórico do Flyway passa a V2.
- Os nomes físicos usam `snake_case`. Os campos `datetime` são `TIMESTAMPTZ`,
  mapeados com `Instant`, coerentes com o contrato de instantes UTC da SPEC-006.
  Campos estruturados permanecem em `JSON`, com binding PostgreSQL explícito
  para preservar a representação textual do DBML, inclusive em conteúdo assinado.
- Os valores Java dos enums preservam os rótulos do DBML, inclusive a caixa.
  O Hibernate mapeia os enums nativos por nome. Strings de assinatura e SHA-256
  mantêm `CHAR(64)` onde previsto.
- Todas as FKs usam a ação padrão `NO ACTION`. O índice parcial do código usa o
  estado `finalizada` do DBML. A PK de eventos exige o UUID informado, e o
  `CHECK` de origem torna sequência e assinatura obrigatórias no cliente e nulas
  no servidor. A análise e a classificação ficam em `eventos`.
- O `CHECK` de item de preset diferencia as duas alternativas e o de relatório
  exige participação para o tipo `individual`, validada pela FK. A V2 mantém as
  demais decisões de negócio para as tarefas que as implementam.
- O starter JPA do Spring Modulith usa o modo `UPDATE`. A tabela foi derivada do
  [mapeamento JPA 2.1.2](https://github.com/spring-projects/spring-modulith/blob/2.1.2/spring-modulith-events/spring-modulith-events-jpa/src/main/java/org/springframework/modulith/events/jpa/JpaEventPublication.java).
  A coluna `serialized_event` é `TEXT` para guardar o payload completo.
  Flyway cria a estrutura e Hibernate roda com `ddl-auto: validate`. O profile
  `test`, dedicado aos testes HTTP sem datasource, exclui as duas
  autoconfigurações do registro. Os testes de persistência sobem a configuração
  normal com PostgreSQL e exercitam o registro JPA real.

### Arquivos

- Migração em `application/src/main/resources/db/migration/V2__create_relational_model.sql`
  e configuração em `application.yml` e `application-test.yml`.
- Entidades e enums nos pacotes da matriz. Dependências em `application/pom.xml`,
  `auth/pom.xml`, `sessions/pom.xml`, `participation/pom.xml`, `events/pom.xml`
  e `evidence/pom.xml`.
- `PostgreSQLDerConstraintsTest`, `RelationalFixtures` e atualização de
  `PostgreSQLMigrationIntegrationTest` em `application/src/test/java/br/edu/argos/persistence/`.
  O teste arquitetural existente está em `ApplicationModulesTest`.
- SPEC-009, índice de specs, referências técnicas e DBML oficial versionado.

### Resultados e evidências

Em 03/12/2026, `./mvnw clean verify` terminou com `BUILD SUCCESS`.
O Surefire executou 586 testes, com 0 falhas, 0 erros e 0 ignorados. Spotless
e Checkstyle passaram nos oito projetos do reactor, incluindo o agregador.

| Verificação | Resultado observado | Evidência |
| --- | --- | --- |
| VT-001 a VT-003 | PASS. V1 e V2 aplicadas em banco vazio. Em outro banco com V1, apenas V2 executada. Linha de histórico, checksum e dados gravados na V1 preservados. `Flyway.validate()` aprovado e nova execução sem migrações pendentes | `PostgreSQLMigrationIntegrationTest` |
| VT-004 e VT-005 | PASS. Tabelas esperadas e valores dos 12 tipos nativos conferidos no catálogo do PostgreSQL. Os 117 campos de domínio e auditoria foram comparados com o PDF e o DBML | `PostgreSQLMigrationIntegrationTest`, V2 e DBML versionado |
| VT-006 a VT-011 | PASS. Hibernate em `validate` reconheceu as 13 entidades e a entidade do Modulith. Round-trip JPA preservou UUID recebido, enums, JSON, instantes, assinatura e vínculos de Auditoria | `PostgreSQLMigrationIntegrationTest` |
| VT-012 | PASS. Event Publication Registry JPA persistiu, recuperou e completou uma publicação com payload superior a 255 caracteres | `PostgreSQLMigrationIntegrationTest` |
| VT-013 | PASS. Os 2 testes de arquitetura verificaram os seis módulos e a matriz de dependências | `ApplicationModulesTest` |
| VT-014 a VT-016 | PASS. Preset ocultado sem romper o vínculo da sessão, conteúdo histórico preservado após edição do preset e eventos do servidor com campos condicionais nulos | `PostgreSQLDerConstraintsTest` |
| VT-017 | PASS. `./mvnw clean verify`, incluindo regressão, Spotless e Checkstyle | `application/target/surefire-reports/` e saída Maven |
| VT-018 | A EXECUTAR. O workflow publica o mesmo comando em push e em PR | `.github/workflows/ci.yml` |

A primeira regressão identificou que o registro JPA tentava iniciar no profile
HTTP que já excluía o datasource. A configuração do profile foi ajustada e a
regressão passou. O contexto do teste JPA encerra antes do contêiner PostgreSQL.

### Limitações e divergências

- O DER-008 segue a PD-07. A unicidade é de `evento_id`, e o mesmo SHA-256 pode
  aparecer em evidências de eventos distintos.
- O índice da PD-18 garante unicidade da representação persistida. A equivalência
  entre código original e hash depende do contrato da T13 e segue bloqueada.
- Atualizações do dbdiagram.io e do PDF no Drive aguardam confirmação humana. O
  CI remoto e a revisão do PR ainda precisam de execução.

### Validação manual

Na raiz de `argos-backend`, com JDK 21 e Docker disponível, execute
`./mvnw clean verify`. O Testcontainers cria um banco descartável para a
instalação limpa e outro para o upgrade de V1. Consulte
`application/target/surefire-reports/` para os resultados individuais dos
testes DER, JPA e de arquitetura.

## 13. Definition of Done

- [ ] DER atualizado no dbdiagram.
- [ ] PDF atualizado no Drive.
- [x] V1 preservada.
- [x] V2 criada e validada.
- [x] 12 tabelas originais do DER criadas.
- [x] Auditoria criada.
- [x] Estrutura de publicação de eventos Modulith criada.
- [x] Enums oficiais implementados.
- [x] Chaves estrangeiras sem exclusão em cascata.
- [ ] Casos DER-001 a DER-012 integralmente atendidos. As restrições SQL passaram e a cobertura do código original no DER-003 segue pendente.
- [x] PD-01 implementada.
- [x] PD-07 implementada.
- [x] PD-08 implementada.
- [x] PD-09 implementada.
- [ ] PD-18 integralmente atendida. A V2 garante a unicidade do hash entre sessões não finalizadas.
- [x] Entidades JPA nos módulos proprietários.
- [x] Referências entre módulos realizadas por identificador.
- [x] Hibernate validate aprovado.
- [x] Testes Testcontainers efetivamente executados.
- [x] Teste de arquitetura aprovado.
- [x] Casos DER registrados para T42.
- [x] Spotless aprovado.
- [x] Checkstyle aprovado.
- [x] clean verify aprovado.
- [ ] CI aprovado.
- [x] Nenhuma regra de negócio futura antecipada.
- [ ] PR revisado por outro integrante.
- [ ] Alterações integradas ao develop.

## 14. Referências

- Issue #9 — T06.
- ARGOS — DER rev. 3, de 01/12/2026.
- [DBML oficial da revisão 3](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/develop/docs/project/modelo-de-dados/der-rev3.dbml).
- Declaração de Escopo.
- Documento de Requisitos.
- Arquitetura C4.
- Plano de Testes v5.5, quando disponível.
- Estratégia de Testes.
- AGENTS.md.
- SPEC-008 — Migração para Spring Boot 4.x.
- https://www.postgresql.org/docs/16/ddl-constraints.html
- https://www.postgresql.org/docs/16/indexes-partial.html
- https://docs.spring.io/spring-modulith/reference/events.html
- https://java.testcontainers.org/

Consultar documentação compatível com as versões efetivamente instaladas.