# SPEC-010 — T12 · Catálogo e presets

## Metadados

| Campo | Valor |
| --- | --- |
| Identificador da spec | 010 |
| Issue | #10 — T12 · Catálogo e presets |
| Link da issue | https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/10 |
| Status | EM REVISÃO |
| Versão da especificação | 1.0.0 |
| Responsável | @Nathan1227n |
| Sprint | Sprint 5 · 02/12 |
| Estimativa | 3 SP · Média · Backend |
| Dependências | #9 (T06, integrada ao `develop` pelo PR #34); #7 (T07, papéis e erros); #6 (T05, contrato) |
| Branch | `feat/catalogo-e-presets`, a partir de `origin/develop` (`1f023a2`) |
| Fontes documentais | Declaração de Requisitos (01/12), Declaração de Escopo (01/12), Plano de Testes v5.6, Estratégia de Testes v5.5 e DBML do DER rev. 3: cópias locais da equipe, não versionadas, e o `docs/reference/der-rev3-2026-12-01.dbml` versionado; SPEC-006, SPEC-007 e SPEC-009 |

**Forma de trabalho.** Por pedido do responsável em 03/12/2026, a implementação foi feita
antes desta spec, que registra o que foi entregue. As decisões que não estão na issue nem
nos documentos oficiais estão marcadas como **Proposta** e listadas na seção 11 para
aprovação da equipe. A issue cita o Plano de Testes 5.5; os casos foram conferidos na
v5.6, que é a versão disponível e mantém os mesmos identificadores.

## 1. Contexto

O professor monta a blacklist da sessão a partir de presets. Um preset junta itens de um
catálogo do sistema e itens livres, e é compartilhado entre professores e coordenadores
(RF-07 a RF-10, RN-20). A T05 publicou as rotas no Swagger com exemplos fixos, a T07 aplicou
os papéis e a T06 criou as tabelas `CatalogoItensBlacklist`, `PresetsBlacklist` e
`ItensPreset` do DER rev. 3, com a exclusão lógica da PD-08. Faltava a regra de negócio, o
conteúdo do catálogo e o módulo `presets` previsto pela decisão B3.

## 2. Objetivo

Entregar o catálogo carregado por migração e as rotas de presets com a regra real: autor
registrado, uso por qualquer professor ou coordenador, cópia com origem ao editar o preset
de outro autor, e edição e exclusão que não alteram as sessões já criadas.

## 3. Escopo

- Módulo Maven e Modulith `presets` (B3), com as entidades das três tabelas movidas de
  `sessions`.
- Migração `V3__load_blacklist_catalog.sql` com programas, sites, extensões e os sinais
  gerais do RN-19, com as características de reconhecimento, e os dois presets do sistema
  (`0312-C8`).
- `GET /api/v1/catalog`; `GET` e `POST /api/v1/presets`; `GET`, `PUT` e `DELETE
  /api/v1/presets/{id}`; `POST /api/v1/presets/{id}/copy`. `GET /{id}` e `DELETE` são rotas
  do contrato da T05 (SPEC-006, seção 7.6) e o `DELETE` atende o CT-110.
- Item de preset do catálogo ou livre (programa `.exe`, domínio ou URL).
- Registro do autor em `Usuarios` no primeiro acesso (seção 7.4), porque `autor_id` é chave
  estrangeira para `Usuarios` e nenhuma tarefa anterior cria essas linhas.
- Testes de integração com PostgreSQL via Testcontainers (B7).

## 4. Fora do escopo

- Blacklist da sessão, versão 1 com a cópia das regras e troca de preset antes do início
  (T13). A criação da sessão em CT-075 e CT-076 é da T13; aqui vale a parte da API de presets.
- Blacklist assinada e entregue ao cliente (T15).
- Tela de presets (T17).
- Sincronização do nome e dos dados do usuário com o SUAP (T33).
- Auditoria das operações de preset (T52).

## 5. Rastreabilidade

| Tipo | Identificadores | Fonte/observação |
| --- | --- | --- |
| Requisitos funcionais | RF-07, RF-08, RF-09, RF-10; RF-11 (parte do preset) | Declaração de Requisitos (01/12) |
| Regras de negócio | RN-19 (sinais gerais no catálogo), RN-20 | Declaração de Requisitos (01/12) |
| Decisões | PD-08 do Plano v5.6 (resolvida em 01/12); B3 (módulo `presets`) | Issue #10; DBML rev. 3 |
| Casos de uso | Gerenciar Presets de Blacklist; Selecionar Preset de Blacklist da Sessão (parte) | Plano v5.6, seção de casos de uso |
| Casos de teste | CT-008, CT-009, CT-010, CT-011, CT-075, CT-076, CT-109, CT-110, DER-010, TRN-20 | Issue #10; Plano v5.6 |

## 6. Regras de negócio

| Regra | Origem |
| --- | --- |
| O catálogo expõe só itens ativos, cada um com nome, categoria e características de reconhecimento. | RF-07; contrato da T05 ("Itens ativos do catálogo") |
| O catálogo tem programas, sites, extensões, os 13 sinais gerais do RN-19 e o navegador não suportado. | Issue #10; RN-19; `PT-PD-12` |
| O catálogo tem exatamente os itens de `0312-C1` a `0312-C7`, com os cortes de `0412-catalogo`. | `argos-infra/docs/project/contratos/blacklist.md` |
| A V3 carrega os dois presets do sistema, sem autor: "Prova sem IA" (C1, C2 e C3) e "Prova sem IA e sem comunicação" (também C4). | `0312-C8`; RN-20 |
| Um item de preset é um item do catálogo ou um item livre, exatamente um dos dois. | RF-08; DER-010 |
| O autor de um preset é registrado: `sistema` ou `professor`. O coordenador cria presets como autor `professor`, porque o DER só tem esses dois tipos. | RF-09; DER rev. 3 |
| Qualquer professor ou coordenador lista, consulta e usa qualquer preset não excluído. | RF-09; RN-20 |
| Editar o preset de outro autor, inclusive do sistema, cria uma cópia do usuário com `origem_preset_id` e deixa o original inalterado. | RF-10; RN-20 |
| O autor edita o próprio preset no mesmo registro. A edição não muda sessões já criadas, que guardam a cópia das regras. | PD-08 do Plano v5.6; RN-20 |
| A exclusão é lógica (`excluido_em`): o preset some das listas e das novas sessões; o registro, os itens e o vínculo das sessões continuam. | PD-08 do Plano v5.6; issue #10 |
| Só o autor exclui; o preset do sistema não é excluído pela API (403). | **Proposta** da SPEC-006, seção 7.6, rota 10 |
| Item de catálogo inexistente ou inativo devolve 422. | **Proposta** da SPEC-006 |
| `PUT` no preset de outro autor devolve 201 com `Location` da cópia. | **Proposta** da SPEC-006 |
| A cópia por `POST /copy` mantém os itens e recebe o nome com o sufixo " (cópia)", cortando o original para caber em 150 caracteres. | **Proposta** (exemplo `PRESET_COPY` da T05) |

## 7. Requisitos técnicos

### 7.1 Módulo `presets`

- Projeto Maven `presets`, entre `sessions` e `participation` no agregador, com
  `@ApplicationModule(allowedDependencies = {"auth :: api"})` e o pacote `api` vazio. A T13
  acrescenta ali o contrato de leitura do preset quando precisar dele.
- Camadas usadas: `domain` (regras de autoria, cópia e exclusão), `usecases` (uma classe por
  operação), `ports` (`PresetStore`, `CatalogStore`), `persistence` (entidades, repositórios
  Spring Data e adaptadores JPA) e `http` (controllers, DTOs e mappers).
- Entidades `CatalogoItemBlacklist`, `PresetBlacklist`, `ItemPreset` e os enums
  `CategoriaItemBlacklist`, `TipoAutorPreset`, `TipoItemLivre` movidos de
  `br.edu.argos.sessions.persistence.entities` para `br.edu.argos.presets.persistence.entities`,
  sem mudança de mapeamento. Referências por UUID, como na SPEC-009.
- Os controllers e DTOs de exemplo `br.edu.argos.contract.catalog` e
  `br.edu.argos.contract.preset` foram removidos (SPEC-006, seção 7.2).
- Dependências Maven de `presets`: `auth`, `spring-modulith-api`, `jakarta.persistence-api`,
  `hibernate-core`, `spring-data-jpa`, `spring-web`, `jakarta.validation-api`,
  `jackson-annotations` e `swagger-annotations-jakarta`, todas com versão gerenciada pelo Boot
  ou pelo BOM do springdoc. `auth` passa a declarar `spring-data-jpa` e `slf4j-api`.

### 7.2 Rotas

| Operação | Sucesso | Erros da T12 |
| --- | --- | --- |
| `GET /catalog` | 200, itens ativos por categoria (ordem do enum do DER) e nome | — |
| `GET /presets` | 200, presets não excluídos de todos os autores, por nome | — |
| `POST /presets` | 201 e `Location: /api/v1/presets/{id}` | 400 (corpo); 422 (item de catálogo inexistente ou inativo); 403 (usuário sem registro, seção 7.4) |
| `GET /presets/{id}` | 200 | 404 (inexistente ou excluído) |
| `PUT /presets/{id}` | 200 no próprio preset; 201 e `Location` com a cópia nos demais | 400; 404; 422; 403 (seção 7.4) |
| `POST /presets/{id}/copy` | 201 e `Location` | 404; 403 (seção 7.4) |
| `DELETE /presets/{id}` | 204 | 403 (não é o autor ou preset do sistema); 404 (inexistente ou já excluído) |

- Os papéis continuam na matriz da SPEC-007 (professor ou coordenador em todas). Os erros
  saem em ProblemDetail pelo `ApiExceptionHandler`, a partir de `ErrorResponseException`.
- 422: `errors` com `field` = `items[i].catalog_item_id` e `message` = "item de catálogo
  inexistente ou inativo", uma entrada por item.
- **Proposta:** os itens do preset são devolvidos com os do catálogo primeiro, por categoria e
  nome, e depois os livres, por tipo e valor. `ItensPreset` não tem coluna de posição.
- **Proposta:** a edição troca todos os itens por itens com ids novos. O preset mantém o id,
  `criado_em`, autor e origem, e recebe `atualizado_em`.
- Instantes gravados com precisão de microssegundos, a do `TIMESTAMPTZ`, para que a resposta
  da escrita seja igual à leitura seguinte.
- `rules` do catálogo é o JSON de `CatalogoItensBlacklist.regras`, publicado sem conversão
  (`@JsonRawValue`) no formato `RecognitionRules` da SPEC-006.

### 7.3 Validação do corpo

- Mantidas as regras do contrato: `name` obrigatório até 150; `items` obrigatório (lista vazia
  aceita); cada item com exatamente um entre `catalog_item_id` e `free_item`, com a mesma
  mensagem da T05; `free_item.type` obrigatório e `value` obrigatório até 255.
- **Proposta:** formato do valor livre, com erro 400 em `items[i].free_item.value`:
  - `program`: nome de executável terminado em `.exe`, sem caminho nem os caracteres
    proibidos do Windows. Mensagem: "informe o nome de um programa .exe, sem caminho".
  - `domain_url`: domínio (`exemplo.com`), domínio com caminho ou URL `http`/`https`, sem
    usuário na URL. Mensagem: "informe um domínio ou uma URL http ou https".
- Nome e valor são gravados sem os espaços das pontas.

### 7.4 Registro do autor (`auth :: api`)

- `AuthenticatedUser` ganhou o componente `name` (claim `name` do Keycloak, opcional). O
  construtor de três argumentos da SPEC-007 continua existindo.
- Nova porta `UserDirectory` em `auth :: api`, implementada em `auth.usecases` sobre
  `Usuarios`:
  - `registerCurrentUser()`: devolve o usuário do token e, no primeiro acesso, cria a linha
    com `identity_subject` = `sub`, `matricula` e `nome_completo`. A inserção usa
    `ON CONFLICT DO NOTHING`, então duas requisições simultâneas não falham.
  - `findByIds(ids)`: id e nome dos autores para a resposta.
- **Proposta:** sem matrícula válida (ausente, vazia ou com mais de 30 caracteres), ou com a
  matrícula já ligada a outro `sub`, o usuário não é registrado e a escrita responde 403 com
  o detalhe "Não foi possível registrar o usuário: o token não traz uma matrícula válida.". O
  log registra o motivo sem dados pessoais.
- **Proposta:** sem a claim `name`, o nome gravado é a matrícula. O nome não é atualizado
  depois do registro (sincronização: T33). O email do token não é gravado (minimização).
- As leituras não registram o usuário.

### 7.5 Catálogo carregado pela V3

Composição decidida em `0312-C1` a `0312-C8` e `0412-catalogo`, no
[contrato de blacklist](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/develop/docs/project/contratos/blacklist.md)
da fonte de verdade. Os ids são fixos (`ca7a1060-0000-4000-8000-000000000NNN`: 1xx programas,
2xx sites, 3xx extensões, 4xx sinais gerais e 9xx presets do sistema). Itens novos entram por
nova migração; um item retirado fica com `ativo = false`, porque presets antigos podem apontar
para ele.

Ficaram fora por `0412-catalogo`: GitHub Copilot CLI, Mistral Le Chat, GitHub Copilot (web) e
as extensões Claude Code, Codex e Gemini Code Assist do VS Code.

| Categoria | Itens | Características usadas |
| --- | --- | --- |
| Programa (17) | C1: ChatGPT (aplicativo); Claude (aplicativo e Claude Code); Gemini CLI; Codex CLI; Ollama; Copilot (aplicativo do Windows); LM Studio; GPT4All; Cursor; Windsurf; Aider. C4: WhatsApp Desktop; Discord; Telegram Desktop; Slack; Messenger; Microsoft Teams | `process_names`, `signers` (só quando confirmados), `command_line_contains` (pacote das ferramentas de terminal), `window_titles` |
| Site (16) | C2: ChatGPT; Gemini; Claude; Microsoft Copilot; Perplexity; DeepSeek; Grok; Poe; Meta AI; Hugging Face Chat. C4: WhatsApp Web; Telegram Web; Discord (web); Slack (web); Messenger (web); Microsoft Teams (web) | `domains`, `urls` |
| Extensão (10) | VS Code: GitHub Copilot (e Copilot Chat); Amazon Q; Cline; Continue; Windsurf/Codeium; Tabnine. Navegador: Sider; Monica; Merlin; MaxAI | `extension_ids` |
| Sinal geral (14) | Os 13 sinais do RN-19, na ordem da regra, e o navegador não suportado (`PT-PD-12`) | `{}`, salvo "Acesso remoto" (AnyDesk, TeamViewer, RustDesk, Chrome Remote Desktop, Parsec e clientes VNC), "Máquina virtual" (VirtualBox, VMware, Hyper-V, QEMU e Windows Sandbox; o WSL fica de fora) e "Navegador não suportado" (Firefox e Opera, com `original_names` para as versões portáteis), como pede o CT-039 |

| Preset do sistema | Grupos | Itens |
| --- | --- | --- |
| Prova sem IA | C1, C2 e C3 | 31 |
| Prova sem IA e sem comunicação | C1, C2, C3 e C4 | 43 |

Os presets do sistema têm `autor_tipo = sistema` e `autor_id` nulo. C5 (acesso remoto) e C6
(máquina virtual) não entram, porque já são sinais gerais e valem em toda sessão.

Os exemplos citados no Plano v5.6 estão no catálogo: chatgpt.com (CT-040), WhatsApp Desktop,
Discord e Telegram (CT-081), GitHub Copilot no VS Code (CT-083), AnyDesk e VirtualBox
(CT-039). As extensões de navegador entram pelo nome, com `extension_ids` vazio, até a equipe
confirmar os ids na loja; até lá a T24 não as reconhece, embora elas já apareçam no catálogo e
nos presets do sistema. As assinaturas digitais e os nomes de processo dos programas
acrescentados em 04/12 precisam ser conferidos com o cliente real (T24).

### 7.6 Contrato OpenAPI

O `docs/openapi/openapi.json` não mudou. Os DTOs movidos mantêm nomes, anotações e exemplos.
`UserRef`, `RecognitionRules` e os enums `PresetAuthorType`, `BlacklistCategory` e
`FreeItemType` continuam sendo usados por áreas de exemplo da T05. Por isso foram copiados
com as mesmas anotações em `presets.http.dto.SharedSchemas` e geram o mesmo schema. Uma
mudança em um deles precisa ser repetida no outro até as áreas restantes saírem do exemplo.

### 7.7 Testes HTTP sem banco

O profile `test` sobe sem datasource (SPEC-009). Com rotas reais que dependem do banco, a
anotação de teste `WithoutDatabase` troca `UserDirectory`, `PresetStore` e `CatalogStore`
por mocks (`@MockitoBean`) nos seis contextos desse profile. O `ApiAuthorizationMatrixTest`
configura os mocks com o preset de exemplo, de que todo chamador é autor, e continua
verificando só a regra de rota. As regras de negócio ficam no `PresetsApiIntegrationTest`,
com banco real. Cada tarefa que criar uma porta com banco a acrescenta à anotação.

## 8. Critérios de aceitação

- **CA-01 — Catálogo:** dado o banco migrado, quando um professor ou coordenador chama
  `GET /catalog`, então recebe os itens ativos das quatro categorias, com as características
  de reconhecimento, os 13 sinais gerais e o navegador não suportado.
- **CA-02 — Criação:** dado um corpo com itens do catálogo e itens livres válidos, quando o
  professor chama `POST /presets`, então recebe 201 com o preset, o autor e os itens gravados.
- **CA-03 — Itens inválidos:** item de catálogo inexistente ou inativo resulta em 422, e item
  livre em formato inválido ou item sem exatamente um alvo resulta em 400, sem gravar nada.
- **CA-04 — Compartilhamento:** dado um preset de A, quando B ou um coordenador o consulta,
  então ele aparece com o autor A.
- **CA-05 — Cópia:** quando B edita ou copia o preset de A, então recebe 201 com uma cópia sua
  com `origin_preset_id` de A, e o preset de A fica inalterado.
- **CA-06 — Edição em uso:** quando A edita o próprio preset usado por uma sessão em andamento,
  então recebe 200 e a sessão mantém preset, versão e conteúdo da versão.
- **CA-07 — Exclusão lógica:** quando A exclui o próprio preset usado por uma sessão, então
  recebe 204, o preset some das listas e responde 404, e o registro, os itens e a sessão
  continuam no banco. B, o coordenador e o preset do sistema recebem 403.
- **CA-08 — Arquitetura e contrato:** a verificação do Modulith passa com sete módulos, e o
  `openapi.json` gerado é igual ao versionado.

## 9. Estratégia de testes

| Camada | Cenário | Caso oficial | Estado |
| --- | --- | --- | --- |
| Integração (HTTP + PostgreSQL) | Catálogo por categoria, item inativo oculto, regras de reconhecimento | CT-008 | PASS |
| Integração | Preset com 2 itens do catálogo, 1 programa e 2 domínios/URLs; 422 e 400 | CT-009 | PASS |
| Integração | B e coordenador consultam o preset de A com o autor | CT-010 | PASS |
| Integração | B e coordenador editam o preset de A e recebem cópia; A inalterado | CT-011, TRN-20 | PASS |
| Integração | Cópia por `POST /copy` com os mesmos itens e ids novos | TRN-20 | PASS |
| Integração | Cópia de B disponível na lista e aceita como preset de uma sessão de B | CT-075 (API) | PASS |
| Integração | Preset criado por B aceito como preset de uma sessão de B | CT-076 (API) | PASS |
| Integração | Item sem alvo ou com os dois: 400; colunas alternativas gravadas | DER-010 | PASS |
| Integração | A edita o preset usado na sessão em andamento de B | CT-109 | PASS |
| Integração | Exclusão lógica do preset em uso; 403 para outros e para o sistema | CT-110 | PASS |
| Integração | Registro do autor no primeiro acesso, sem email; 403 sem matrícula | — | PASS |
| Unitário | Autoria, edição, cópia, nome da cópia no limite e exclusão | — | PASS |
| Unitário | Formato do item livre (16 combinações) | — | PASS |
| Regressão | Matriz de papéis (461), OpenAPI, erros, Modulith e migrações | — | PASS |
| Manual | Fluxo com token do Keycloak real e dashboard | — | A EXECUTAR |

O DER-010 no banco (CHECK `ck_itens_preset_origem`) continua coberto pelo
`PostgreSQLDerConstraintsTest` da SPEC-009.

### Registro para T42

Em 03/12/2026, PostgreSQL 16.6-alpine via Testcontainers 2.0.5, Flyway V1 a V3, servidor HTTP
em porta aleatória e tokens RS256 do emissor OIDC falso, no formato do Keycloak (`sub`,
`matricula`, `name`, `realm_access.roles`). Dados sintéticos. Relatório:
`application/target/surefire-reports/TEST-br.edu.argos.presets.PresetsApiIntegrationTest.xml`.

| Caso | Verificação | Resultado |
| --- | --- | --- |
| CT-008 | 200 para professor e coordenador; as quatro categorias na ordem do enum; 14 sinais gerais; item com `ativo = false` fora da lista; `domains` do ChatGPT, `process_names`/`signers`/`command_line_contains` do Claude, `extension_ids` do Copilot e `process_names` do sinal "Acesso remoto" | PASS |
| CT-009 | 201 com `Location`, autor A, `author_type` `teacher` e 5 itens; `GET` igual à resposta; 5 linhas em `itens_preset` com tipo e valor livres corretos. 422 com `items[1]` e `items[2]` (inexistente e inativo); 400 para `C:\Temp\ia.exe` e `ftp://…`; nenhum preset gravado | PASS |
| CT-010 | Professor B e coordenador veem o preset de A na lista e no `GET /{id}`, com o nome de A | PASS |
| CT-011 | `PUT` de B: 201, id novo, `origin_preset_id` = A, autor B, itens editados; corpo e linha de A iguais aos anteriores. `PUT` de B na própria cópia: 200, mesmo id. `PUT` do coordenador: 201 com cópia dele | PASS |
| CT-075 (API) | Cópia de B listada junto do original; sessão de B gravada com a cópia (FK); A inalterado. A criação da sessão pela API é da T13 | PASS (parte da T12) |
| CT-076 (API) | Preset de B com autor B e `autor_tipo` `professor`; sessão de B gravada com ele (FK). A criação da sessão pela API é da T13 | PASS (parte da T12) |
| DER-010 | Item sem alvo e item com os dois: 400 em `items[0]`; item do catálogo e item livre gravados nas colunas alternativas | PASS |
| TRN-20 | Cópia por edição (CT-011) e por `POST /copy`: original preservado, origem registrada, itens com ids novos; `POST /copy` de preset inexistente: 404 | PASS |
| CT-109 | `PUT` de A no preset da sessão `em_andamento` de B: 200; sessão com o mesmo `preset_id`, `blacklist_versao_atual` = 1 e o mesmo `conteudo` | PASS |
| CT-110 | `DELETE` de B e do coordenador: 403. `DELETE` de A: 204; fora da lista; `GET` e `DELETE` 404; `PUT` e `POST /copy` 404; `excluido_em` preenchido; item, `preset_id` da sessão e `conteudo` preservados. Preset do sistema: listado sem autor, copiado ao editar e 403 ao excluir | PASS |

## 10. Plano de implementação

- [x] Ler AGENTS.md, a issue #10, as specs 006, 007 e 009 e os documentos de 01/12.
- [x] Criar o módulo `presets` e mover as entidades de `sessions`.
- [x] Domínio, portas e casos de uso.
- [x] Adaptadores JPA e repositórios.
- [x] Controllers e DTOs no módulo, sem mudar o `openapi.json`; remover os exemplos.
- [x] `UserDirectory` em `auth :: api` e o registro do usuário.
- [x] Migração V3 do catálogo.
- [x] `WithoutDatabase` nos contextos sem banco e mocks da matriz.
- [x] `PresetsApiIntegrationTest`, `PresetTest` e `FreeItemValueTest`.
- [x] Atualizar `ApplicationModulesTest`, `PostgreSQLMigrationIntegrationTest`,
      `ContractValidationTest` e `ApiErrorHandlingTest`.
- [x] Atualizar AGENTS.md, README, `docs/architecture/` e `docs/reference/architecture.md`.
- [x] `./mvnw spotless:apply` e `./mvnw clean verify`.
- [ ] Teste manual com o Keycloak real e a dashboard.
- [ ] Aprovação das Propostas (seção 11), PR, CI e revisão.

## 11. Dependências e decisões pendentes

| Item | Tipo | Efeito | Estado |
| --- | --- | --- | --- |
| Q-01 · Composição inicial do catálogo (seção 7.5) | Decisão | Itens, assinaturas e nomes de processo do catálogo. A Declaração de Requisitos mantém a questão em aberto | Proposta |
| Q-02 · Ids das extensões de navegador | Decisão | Extensões de IA do navegador (CT-046) fora da V3 | PENDENTE |
| Q-03 · Formato do valor livre (seção 7.3) | Decisão | `.exe` obrigatório no programa; domínio ou URL http(s) | Proposta |
| Q-04 · Registro do usuário no primeiro acesso (seção 7.4) | Decisão | 403 sem matrícula; nome = matrícula sem a claim `name`; email não gravado; nome não atualizado | Proposta |
| Q-05 · Só o autor exclui; o sistema não é excluído | Decisão | 403 nos demais casos | Proposta da SPEC-006 |
| Q-06 · Ordem dos itens e troca dos ids na edição (seção 7.2) | Decisão | `ItensPreset` não guarda posição | Proposta |
| Q-07 · Nome da cópia por `POST /copy` | Decisão | Sufixo " (cópia)" | Proposta |
| T13 | Dependência | Vínculo da sessão com o preset, versão 1 da blacklist (RN-19) e rejeição de preset excluído em `POST /sessions`. Vai precisar de um contrato em `presets :: api` e da aresta `sessions → presets` na matriz | PENDENTE |
| Tipos duplicados com o contrato de exemplo (seção 7.6) | Risco | Divergência entre as cópias mudaria o schema | ABERTO até as áreas restantes saírem do exemplo |
| Plano de Testes 5.5 citado na issue | Documentação | Casos conferidos na v5.6 | Registrado |

## 12. Registro de implementação e validação

| Campo | Registro |
| --- | --- |
| Arquivos modificados | Novo módulo `presets/` (POM, `domain`, `ports`, `usecases`, `persistence`, `http`); entidades movidas de `sessions`; `auth`: `AuthenticatedUser`, `UserDirectory`, `UserSummary`, `RegisteredUserDirectory`, `UsuarioRepository`, getters de `Usuario`, `SecurityContextCurrentUser` e POM; `pom.xml` e `application/pom.xml`; `V3__load_blacklist_catalog.sql`; remoção de `contract/catalog` e `contract/preset`; testes `PresetsApiIntegrationTest`, `PresetTest`, `FreeItemValueTest`, `WithoutDatabase` e ajustes em `ApiAuthorizationMatrixTest`, `ApiErrorHandlingTest`, `ContractValidationTest`, `ApplicationModulesTest`, `PostgreSQLMigrationIntegrationTest`, `ArgosApplicationTest`, `OpenApiDocumentTest`, `IdentityProviderUnavailableTest`, `SecurityTestJwtTest` e `ApiHttpTest`; AGENTS.md, README, `docs/architecture/`, `docs/reference/architecture.md`, esta spec e o índice |
| Comandos executados | `./mvnw spotless:apply`; `./mvnw -B clean verify` |
| Ambiente | OpenJDK 21.0.11, Maven Wrapper 3.9.11, Docker local, PostgreSQL 16.6-alpine (Testcontainers 2.0.5) |
| Resultados observados | 03/12/2026: `BUILD SUCCESS` nos nove projetos do reactor. 619 testes, 0 falhas, 0 erros, 0 ignorados. Spotless e Checkstyle aprovados. `OpenApiDocumentTest` aprovado sem regenerar o `openapi.json`. `ApplicationModulesTest` com sete módulos |
| Evidências | `application/target/surefire-reports/`, em especial `PresetsApiIntegrationTest` (13), `PresetTest` (4), `FreeItemValueTest` (16), `ApiAuthorizationMatrixTest` (461), `PostgreSQLMigrationIntegrationTest` (7) |
| Defeitos encontrados | A resposta do `POST` trazia `created_at` com nanossegundos e o `GET` seguinte, com microssegundos. Corrigido com `PresetClock`. A primeira regressão também mostrou dois testes presos ao pacote de exemplo (`ContractValidationTest`) e ao comportamento de exemplo (`ApiErrorHandlingTest`); foram ajustados ao novo local e à regra real |
| Limitações | Sem teste com o Keycloak real: o realm `argos-dev` não habilita o fluxo por senha, e o fluxo com navegador fica para a verificação manual. A presença da claim `name` no access token do Keycloak não foi conferida; sem ela, o nome gravado é a matrícula. CT-075 e CT-076 cobrem só a parte da API de presets. O conteúdo do catálogo ainda precisa de validação com o cliente real (T24) |

### Validação manual sugerida

Com a infraestrutura local (`argos-infra`) e o backend no profile `local`, entrar na dashboard
ou no Swagger com `professor-a`, criar um preset, entrar com `professor-b`, editar o preset de
A e conferir a cópia, e excluir com `professor-a`. Conferir em `usuarios` que os dois
professores foram registrados com a matrícula do realm.

## 13. Definition of Done

- [x] Escopo implementado sem alterações fora da issue, salvo o registro do autor (seção 7.4),
      necessário para a chave estrangeira do autor.
- [x] CA-01 a CA-08 verificados por testes automatizados.
- [x] Casos da issue executados e registrados para a T42.
- [x] Rastreabilidade, documentação e decisões pendentes atualizadas.
- [x] Dados sintéticos; nenhum token, senha ou dado pessoal em arquivo versionado ou log.
- [ ] Propostas da seção 11 aprovadas.
- [ ] CI verde, PR revisado por outra pessoa e integrado ao `develop`.
- [ ] Casos marcados na issue #10.

## 14. Referências

- Issue #10 — T12 · Catálogo e presets.
- Declaração de Requisitos (01/12/2026): RF-07 a RF-11, RN-19, RN-20 e seção 9.
- Plano de Testes v5.6: CT-008 a CT-011, CT-075, CT-076, CT-109, CT-110, DER-010, TRN-20 e
  PD-08.
- [DBML do DER rev. 3](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/develop/docs/project/modelo-de-dados/der-rev3.dbml).
- [SPEC-006](006-contrato-da-api-no-swagger.md), [SPEC-007](007-seguranca-jwt-papeis-e-erros.md)
  e [SPEC-009](009-migracao-v2-modelo-relacional.md).
- [docs/architecture/modules.md](../architecture/modules.md) e
  [dependencies.md](../architecture/dependencies.md).
