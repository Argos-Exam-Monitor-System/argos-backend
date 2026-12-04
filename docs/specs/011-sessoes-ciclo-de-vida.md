# SPEC-011 — T13 · Sessões: código, ciclo de vida e horário-limite

## Metadados

| Campo | Valor |
| --- | --- |
| Identificador da spec | 011 |
| Issue | #11 — T13 · Sessões: código, ciclo de vida e horário-limite |
| Link da issue | https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/11 |
| Status | EM REVISÃO (implementado e testado; PR, CI e revisão pendentes) |
| Versão da especificação | 1.0.0 |
| Responsável | @Nathan1227n |
| Sprint | Sprint 5 · 02/12 |
| Estimativa | 5 SP · Média · Backend |
| Dependências | #9 (T06, PR #34 integrado); #7 (T07, papéis, erros e `SessionOwnerLookup`); #10 (T12, PR #35 integrado: presets, catálogo e `UserDirectory`) |
| Branch | `feat/sessoes-ciclo-de-vida`, a partir de `origin/develop` (`941d421`) |
| Fontes documentais | [`argos-infra/docs/project`](https://github.com/Argos-Exam-Monitor-System/argos-infra/tree/develop/docs/project) no commit `fcd3938`: registro de decisões, glossário, contrato de blacklist, Documento de Requisitos (01/12), Plano de Testes 5.6 e DBML do DER rev. 3. Locais: SPEC-006, SPEC-007, SPEC-009 e SPEC-010 |

A partir desta spec, as fontes oficiais são as de `argos-infra/docs/project` (`0312-Q15`,
`0312-Q17`). Tudo o que não está na issue, no registro de decisões ou nos documentos
oficiais está marcado como **Proposta** e listado na seção 11.

**Aprovação.** Em 04/12/2026 o responsável aprovou as Propostas Q-01 a Q-10 e escolheu a opção
(a) para a P-01. As Propostas continuam marcadas no texto porque não entraram no registro de
decisões do argos-infra; valem para esta implementação.

## 1. Contexto

O professor cria a sessão de avaliação, entrega o código de ingresso aos alunos, inicia,
pode alterar o horário-limite e encerra a sessão, que também termina sozinha no
horário-limite (RF-11 a RF-15, RN-07). A T05 publicou as rotas da sessão com exemplos fixos
(`br.edu.argos.contract.session`), a T07 aplicou os papéis e deixou a porta
`SessionOwnerLookup` sem implementação para sessões (todas as rotas de sessão respondem 403),
a T06 criou `sessoes_avaliacao` e `versoes_blacklist_sessao` com o índice único parcial do
código, e a T12 entregou os presets e o catálogo com os sinais gerais.

## 2. Objetivo

Entregar o ciclo de vida real da sessão na API: criação com código e versão 1 da blacklist,
troca de código, troca de preset antes do início, início, alteração do horário-limite,
encerramento pelo professor e encerramento automático no horário-limite, publicando
`SessaoEncerrada` para os módulos que reagirão a ele.

## 3. Escopo

- Rotas da sessão no módulo `sessions`, no lugar do exemplo da T05 (SPEC-006, seção 7.2):
  `GET /sessions`, `POST /sessions`, `GET /sessions/{id}`, `PATCH /sessions/{id}`,
  `POST /sessions/{id}/code`, `POST /sessions/{id}/start`, `POST /sessions/{id}/end` e
  `PATCH /sessions/{id}/deadline`. As rotas `GET` e o `PATCH /sessions/{id}` estão na
  SPEC-006 como da T13; o `PATCH` atende "trocar o preset antes de iniciar grava nova versão"
  da issue.
- Código de ingresso gerado na criação e na troca, guardado como SHA-256 do código
  normalizado, único só entre sessões não finalizadas (`PT-PD-18`), em texto só nas respostas
  de criação e troca (`API-Q-12`).
- Horário-limite obrigatório e no máximo 4 h depois do início, na criação e na alteração
  (`PT-PD-14`).
- Versão 1 da blacklist na criação: cópia dos itens do preset mais os sinais gerais do catálogo
  (RN-19); nova versão a cada troca de preset antes do início; edição posterior do preset não
  muda a sessão (`PT-PD-08`).
- Encerramento automático agendado no horário-limite.
- Evento interno `SessaoEncerrada` em `sessions :: api`, publicado pelo Spring Modulith.
- Implementação de `SessionOwnerLookup` para `SessionResource.SESSION` (SPEC-007, seção 7.6).
- Contrato `sessions :: api` para a T14 achar a sessão pelo código (CT-014 e CT-015).
- Contrato `presets :: api` com os itens de um preset utilizável e os sinais gerais, e a aresta
  `sessions → presets :: api`.
- Testes de integração com PostgreSQL via Testcontainers.

## 4. Fora do escopo

- Ingresso e aprovação de participantes, e a rota `POST /enrollments` (T14).
- Horário-limite, encerramento e blacklist chegando ao cliente pelo heartbeat, token da prova e
  assinatura ES256 da blacklist (T15).
- Encerramento das participações e conexões ao finalizar a sessão, que reagirá a
  `SessaoEncerrada` (T14/T15).
- Mensagens SSE `sessao` para a dashboard (T21).
- Visão institucional e histórico (`GET /coordination/sessions`, T28).
- Auditoria das operações (T52).
- Validade de 5 h do token do participante, que é configuração do Keycloak (T02, `PT-PD-14`).

## 5. Rastreabilidade

| Tipo | Identificadores | Fonte/observação |
| --- | --- | --- |
| Requisitos funcionais | RF-11, RF-12, RF-13, RF-14 (parte da API), RF-15 | Documento de Requisitos (01/12) |
| Requisitos não funcionais | RNF-24 (parte: sessão finalizada no horário-limite) | Recusa de eventos posteriores é da T20 |
| Regras de negócio | RN-07, RN-11, RN-12, RN-19, RN-23 | Documento de Requisitos (01/12) |
| Decisões | `PT-PD-08`, `PT-PD-14`, `PT-PD-18`, `API-Q-12`, `API-Q-05` (mensagem única para a T14) | Registro de decisões |
| Casos de uso | Criar e Gerenciar Sessão de Avaliação; Selecionar Preset de Blacklist da Sessão | Plano de Testes 5.6 |
| Casos de teste | CT-012, CT-013, CT-014, CT-015, CT-016, CT-018, CT-019, DER-003, DER-009, TRN-07, TRN-19 | Issue #11; Plano de Testes 5.6 |
| Casos relacionados | CT-075 e CT-076 (parte da sessão, completando a T12); CT-069, CT-092, TRN-11 e TRN-12 com dono real (completando a T07) | SPEC-007 e SPEC-010 |

CT-017 (alterar horário-limite com clientes conectados) não está na issue: a gravação do novo
horário é desta tarefa e a chegada ao cliente é da T15.

## 6. Regras de negócio

| Regra | Origem |
| --- | --- |
| A sessão é criada no estado `criada`, com título, turma, descrição opcional, horário-limite e preset; o professor é o usuário do token. | RF-11; DER rev. 3; issue #11 |
| Horário-limite e preset são obrigatórios. Título e turma também, por serem NOT NULL no DER. | Issue #11; CT-013; SPEC-006 |
| Estados: `criada` → `em_andamento` → `finalizada`. | Glossário; DER rev. 3 |
| O código é aceito até o encerramento; gerar um novo invalida o anterior. | RF-12; CT-014; CT-015 |
| O código é único só entre sessões não finalizadas, com índice único parcial. | `PT-PD-18`; DER-003 |
| O código é guardado como SHA-256 do código normalizado (maiúsculas, sem espaços). | `PT-PD-18` |
| O código em texto só aparece nas respostas de `POST /sessions` e `POST /sessions/{id}/code`. | `API-Q-12` |
| O horário-limite fica no máximo 4 h depois do início, na criação e na alteração. | `PT-PD-14` |
| O professor inicia a sessão; o estado passa a `em_andamento`. | RF-13; CT-016 |
| O professor encerra a sessão; ela também termina sozinha no horário-limite. A finalização encerra a autorização de monitoramento. | RF-15; RN-07; CT-018; CT-019; TRN-07 |
| A blacklist da sessão é o preset mais os sinais gerais, sempre ativos. | RN-19; TRN-19 |
| A sessão guarda uma cópia versionada; editar o preset depois não muda a sessão. Excluir um preset em uso preserva a sessão. | `PT-PD-08` |
| `(sessao_id, versao)` é único. | DER-009 |
| O professor só opera as próprias sessões; o coordenador consulta as de outros e não as conduz. | RN-11; RN-12; SPEC-007, seção 7.5 |

## 7. Requisitos técnicos

### 7.1 Módulos e dependências

- `sessions` passa a ter `domain`, `ports`, `usecases`, `persistence`, `http` e `config`, como
  `presets` na T12. As entidades `SessaoAvaliacao` e `VersaoBlacklistSessao` já estão em
  `sessions.persistence.entities` (T06) e não mudam de mapeamento.
- **Proposta:** nova aresta `sessions → presets :: api` na matriz de
  `docs/architecture/dependencies.md` e no `@ApplicationModule` de `sessions`
  (`allowedDependencies = {"auth :: api", "presets :: api"}`). A SPEC-010 já previa essa
  necessidade. Não cria ciclo: `presets` depende só de `auth`.
- **Proposta:** contrato `presets :: api`:
  - `PresetBlacklistSource.findUsablePresetItems(UUID presetId)`: vazio quando o preset não
    existe ou está excluído; senão, os itens do preset como `BlacklistEntry`.
  - `PresetBlacklistSource.generalSignals()`: os itens ativos da categoria `sinal_geral`.
  - `BlacklistEntry(UUID id, String name, String category, String source, String rulesJson)`,
    no formato `blacklist.items` da SPEC-006, seção 7.8.
- **Proposta:** contrato `sessions :: api`:
  - `SessaoEncerrada(UUID sessionId, SessionClosure closure, Instant endedAt)` e o enum
    `SessionClosure { TEACHER, DEADLINE }`.
  - `SessionAccessCodes.findOpenSessionByCode(String code)`: normaliza, calcula o hash e devolve
    o id da sessão não finalizada com esse código, para a T14 (`API-Q-05`).
- `SessionOwnerLookup` para `SessionResource.SESSION`, em `sessions`, devolvendo o
  `identity_subject` do professor.
- `UserDirectory` (`auth :: api`) ganhou dois métodos de leitura, implementados em
  `RegisteredUserDirectory`: `findSubject(UUID)`, que dá o `sub` do professor à porta de dono, e
  `findCurrentUser()`, que dá o usuário do token sem registrá-lo, para `GET /sessions`.
- Em `presets :: api`, `BlacklistEntry.toJson()` monta o item com `rules` copiado sem conversão, e
  `JsonText` escapa os textos (RFC 8259), sem trazer uma biblioteca JSON para os módulos.
- Os controllers e DTOs de exemplo `br.edu.argos.contract.session` saem do `application`. O
  exemplo usado pela coordenação (T28) continua lá até a T28.

### 7.2 Rotas

| Operação | Sucesso | Erros |
| --- | --- | --- |
| `GET /sessions` | 200, página das sessões do usuário do token | 400 (filtro ou paginação) |
| `POST /sessions` | 201, `SessionCreated` com o código e `Location` | 400; 422 (preset inexistente ou excluído) |
| `GET /sessions/{id}` | 200 | 403; 404 |
| `PATCH /sessions/{id}` | 200, nova versão da blacklist | 400; 403; 404; 409 (sessão não está `criada`); 422 (preset) |
| `POST /sessions/{id}/code` | 200, `AccessCode` | 403; 404; 409 (finalizada) |
| `POST /sessions/{id}/start` | 200 | 403; 404; 409 (não está `criada`, ou horário-limite já passou) |
| `POST /sessions/{id}/end` | 200 | 403; 404; 409 (já finalizada) |
| `PATCH /sessions/{id}/deadline` | 200 | 400; 403; 404; 409 (finalizada) |

- Papéis e dono pela matriz da SPEC-007 (`DASHBOARD`, `SESSION_READ`, `SESSION_CONDUCT`),
  agora com o dono real. Recurso inexistente: 404 (SPEC-007, seção 7.6).
- Escritas registram o usuário com `UserDirectory.registerCurrentUser()`, como na T12, porque
  `professor_id` é FK para `usuarios`.
- **Proposta:** `GET /sessions` ordena por `criado_em` decrescente, com o filtro `status` e a
  paginação da SPEC-006. O coordenador também vê só as próprias (visão institucional é T28).
- O `openapi.json` deve continuar igual. Se uma descrição precisar mudar (por exemplo, retirar
  "Proposta" de uma regra aprovada), o arquivo é regenerado e a diferença registrada aqui.

### 7.3 Código de ingresso

- **Proposta:** 6 caracteres do alfabeto `ABCDEFGHJKMNPQRSTUVWXYZ23456789` (31 símbolos, sem
  `0`, `O`, `1`, `I` e `L`), gerados com `SecureRandom`, como o exemplo `K7M2QX` da T05.
- Normalização: maiúsculas (`Locale.ROOT`) e sem espaços em branco. Hash: SHA-256 em hex
  minúsculo (64 caracteres) em `codigo_acesso_hash`; `codigo_acesso_gerado_em` com o instante
  da geração.
- **Proposta:** antes de gravar, o código é conferido contra as sessões não finalizadas; se já
  estiver em uso, outro é gerado, até 5 tentativas; depois, 503. O índice
  `uq_sessoes_avaliacao_codigo_nao_finalizada` continua sendo a garantia final. Com 31⁶
  combinações a colisão é improvável.
- Troca permitida em `criada` e `em_andamento`; em `finalizada`, 409. O código antigo deixa de
  ser encontrado na hora.
- O código nunca aparece em log, em `GET` nem em evento.

### 7.4 Horário-limite

- `deadline` obrigatório e no futuro (400), como no contrato da T05.
- **Proposta (interpretação de `PT-PD-14`):** a sessão ainda não iniciada não tem início, então
  o limite é contado a partir de agora: na criação e no `PATCH` de sessão `criada`,
  `deadline ≤ agora + 4 h`; no `PATCH` de sessão `em_andamento`, `deadline ≤ iniciado_em + 4 h`.
  Como o início sempre vem depois, a regra garante `deadline ≤ iniciado_em + 4 h`. Fora do
  limite: 400 no campo `deadline`, com "o horário-limite deve ser no máximo 4 h depois do
  início".
- **Proposta:** `PATCH /deadline` vale em `criada` e `em_andamento` (RF-14 fala só da sessão em
  andamento; antes do início a alteração é inofensiva); em `finalizada`, 409.

### 7.5 Ciclo de vida e encerramento automático

- `start`: só em `criada`; grava `iniciado_em`. **Proposta:** horário-limite já passado dá 409.
- `end`: grava `finalizado_em`, `tipo_encerramento = professor` e publica `SessaoEncerrada`.
  **Proposta:** também aceito em `criada` (cancelar uma sessão não iniciada e liberar o código);
  `iniciado_em` fica vazio.
- Encerramento automático: `SessionDeadlineScheduler` (`sessions.config`, com `@EnableScheduling`)
  chama `CloseExpiredSessionsUseCase`, que encerra cada sessão vencida na própria transação
  (`ExpiredSessionCloser`); a falha de uma é registrada no log e não impede as demais.
  - **Proposta:** a cada 10 s (propriedade `argos.sessions.deadline-check-interval`), finaliza as
    sessões com `horario_limite ≤ agora` e estado diferente de `finalizada`, com
    `tipo_encerramento = horario_limite` e `finalizado_em = horario_limite`, publicando
    `SessaoEncerrada` com `DEADLINE`.
  - **Proposta:** a tarefa finaliza também sessões `criada` vencidas. RF-15 só exige as em
    andamento; sem isso, a sessão nunca iniciada prenderia o código para sempre.
  - `finalizado_em = horario_limite` porque o cliente para de coletar nesse instante (RNF-24),
    mesmo que a tarefa rode até 10 s depois.
- Concorrência: cada transição carrega a sessão com bloqueio pessimista
  (`SELECT … FOR UPDATE`), então o encerramento pelo professor e o automático não publicam
  `SessaoEncerrada` duas vezes.
- `SessaoEncerrada` é publicado na mesma transação pelo `ApplicationEventPublisher`; o registro
  de publicações do Spring Modulith (`event_publication`, já criado pela V2) guarda a entrega
  para os ouvintes futuros. Nenhum ouvinte é criado nesta tarefa.
- **Proposta:** `SessaoEncerrada` é publicado nos dois encerramentos (a issue cita só o
  automático; os consumidores precisam dos dois).

### 7.6 Versões da blacklist

- Criação: versão 1. `PATCH /sessions/{id}` com outro preset (ou o mesmo, para atualizar depois
  de editá-lo): versão `blacklist_versao_atual + 1`, e a sessão aponta para o novo preset.
- `conteudo` = `{ "version": n, "items": [...] }`, o mesmo objeto `{version, items}` que a T15
  assina (`API-Q-07`), com itens `{ id, name, category, source, rules }` da SPEC-006, seção 7.8.
- **Proposta:** composição e ordem:
  1. itens do catálogo do preset que estejam ativos, pela ordem da T12 (categoria e nome);
  2. itens livres: `program` vira `category: program`, `rules: { process_names: [valor] }`;
     `domain_url` vira `category: site`, com `rules: { domains: [valor] }` quando o valor é só
     um domínio e `{ urls: [valor] }` nos demais; `name` = valor; `id` = id do item do preset;
  3. sinais gerais ativos, sem repetir um item que o preset já tenha.
- Preset inexistente ou excluído na criação ou na troca: 422 no campo `preset_id`.
- `assinatura` (NOT NULL no DER rev. 3) é gravada como texto vazio, que significa "ainda não
  assinada" (P-01, opção a). A T15 assina as versões pendentes antes de entregá-las; o cliente
  nunca recebe uma versão sem assinatura.

### 7.7 Testes HTTP sem banco

- `SessionStore` entrou na anotação `WithoutDatabase` (SPEC-010, seção 7.7).
- `ExampleSessionOwners` deixou de registrar o dono falso de `SESSION`. Nos contextos sem banco, a
  porta real lê o `SessionStore` mockado, que o novo apoio `ExampleSessions` configura com a sessão
  de exemplo do professor A, criada e com vencimento em 1 h. A matriz de papéis continua
  verificando só a regra de rota.
- `ExampleRequests.FUTURE_DEADLINE` passou a ser "agora + 2 h", porque 2099 viola o limite de 4 h.
- `SessionOwnershipFailClosedTest` verifica que só a sessão tem porta e que as 7 rotas de
  participação, evento, relatório e evidência continuam negadas a todos.
- `OutsideLocalProfileTest` procurava uma rota GET de exemplo com a regra `DASHBOARD`; a última era
  `GET /sessions`. O teste passou a aceitar também as rotas `COORDINATION` de exemplo, com token de
  coordenador, e continua verificando o 404 fora dos profiles `local` e `test`.
- `ContractValidationTest` inclui o pacote `br.edu.argos.sessions.http`.

## 8. Critérios de aceitação

- **CA-01 — Criar (CT-012, TRN-19):** dado um preset válido, quando o professor cria a sessão,
  então recebe 201 com estado `created`, código de 6 caracteres, `blacklist_version` 1 e
  `Location`; o banco guarda o hash do código e a versão 1 com os itens do preset e todos os
  sinais gerais, inclusive acesso remoto quando o preset não o tem.
- **CA-02 — Obrigatórios (CT-013):** sem `deadline`, sem `preset_id`, sem título ou sem turma,
  400 com o campo; preset inexistente ou excluído, 422; nada é gravado.
- **CA-03 — Limite de 4 h:** `deadline` acima do limite na criação ou no `PATCH`, 400.
- **CA-04 — Código (CT-014, CT-015, DER-003):** o código é encontrado em `criada` e
  `em_andamento` (inclusive com minúsculas e espaços) e não é encontrado depois do
  encerramento; após a troca, o novo é encontrado e o antigo não; o hash de uma sessão
  finalizada pode se repetir numa sessão nova.
- **CA-05 — Iniciar (CT-016):** `start` em `criada` dá 200 e `in_progress`; de novo, 409.
- **CA-06 — Encerrar (CT-018, TRN-07):** `end` dá 200, `finished`, `closure_type: teacher`,
  `SessaoEncerrada` publicado uma vez; o código deixa de valer; `end`, `start`, troca de código e
  `PATCH` seguintes dão 409.
- **CA-07 — Automático (CT-019, TRN-07):** sessão com horário-limite vencido é finalizada pela
  tarefa com `closure_type: deadline` e `finalizado_em` igual ao horário-limite, e
  `SessaoEncerrada` é publicado uma vez.
- **CA-08 — Versões (DER-009, PD-08):** troca de preset antes do início grava a versão 2; editar
  o preset depois não muda o `conteudo`; troca depois do início, 409.
- **CA-09 — Propriedade:** professor B recebe 403 nas rotas da sessão de A; o coordenador lê a
  sessão de A e recebe 403 nas de condução; `GET /sessions` só lista as próprias.
- **CA-10 — Arquitetura e contrato:** Modulith verde com a nova aresta; `openapi.json` igual ao
  versionado (ou diferença registrada); matriz de papéis verde.

## 9. Estratégia de testes

| Camada | Cenário | Caso oficial | Prioridade | Estado |
| --- | --- | --- | --- | --- |
| Integração (HTTP + PostgreSQL) | Criação válida com versão 1 = preset + sinais gerais | CT-012, TRN-19, CT-075/CT-076 (sessão) | Alta | PASS |
| Integração | Campos obrigatórios, preset excluído, limite de 4 h | CT-013 | Alta | PASS |
| Integração | Código válido até o encerramento, normalização | CT-014 | Alta | PASS |
| Integração | Troca de código | CT-015 | Alta | PASS |
| Integração | Iniciar | CT-016 | Alta | PASS |
| Integração | Encerrar pelo professor e evento publicado | CT-018, TRN-07 | Alta | PASS |
| Integração | Encerramento automático, com relógio controlado no teste | CT-019, TRN-07 | Alta | PASS |
| Integração | Unicidade do código entre não finalizadas pela API; reuso após finalizar | DER-003 | — | PASS |
| Integração | Versão 2 na troca de preset; edição do preset não altera; `(sessao_id, versao)` único | DER-009, PD-08 | — | PASS |
| Integração | Dono real: professor B 403, coordenador consulta sem conduzir | CT-069, CT-092, TRN-11, TRN-12 | Alta | PASS |
| Integração | Horário-limite alterado antes e depois do início, no limite e acima dele | — | — | PASS |
| Unitário | Máquina de estados, limite de 4 h, gerador, normalização e hash do código | — | — | PASS |
| Regressão | Matriz de papéis, OpenAPI, erros, Modulith, migrações, presets | — | — | PASS |
| Manual | Swagger no profile `local` com o Keycloak real | — | — | PASS |

O fluxo completo de CT-014 e CT-015 pelo `POST /enrollments` e a parte "monitoramento encerrado
nos clientes" do CT-018 e do TRN-07 ficam para a T14 e a T15; aqui os casos cobrem a parte da API
de sessões.

### Registro para T42

Em 04/12/2026, PostgreSQL 16.6-alpine via Testcontainers, Flyway V1 a V3, servidor HTTP em porta
aleatória e tokens RS256 do emissor OIDC falso, no formato do Keycloak. Dados sintéticos. A tarefa
agendada roda de hora em hora no teste, e o CT-019 chama o caso de uso com o instante escolhido.
`SessaoEncerrada` é observado por um ouvinte de teste. Relatório:
`application/target/surefire-reports/TEST-br.edu.argos.sessions.SessionsApiIntegrationTest.xml`.

| Caso | Verificação | Resultado |
| --- | --- | --- |
| CT-012 | 201 com `Location`, `created`, título, turma, descrição, horário-limite, preset, professor, `blacklist_version` 1 e código de 6 caracteres do alfabeto; banco com o SHA-256 do código (diferente do texto); `GET` sem `code` | PASS |
| CT-013 | Sem `deadline` e sem `preset_id`: 400 no campo; horário-limite 4 h e 1 min depois: 400; preset inexistente e preset excluído: 422 em `preset_id`; nenhuma sessão gravada. Exatamente 4 h (menos 5 s de folga): 201 | PASS |
| CT-014 | Código encontrado em `created` e `in_progress`, também digitado em minúsculas e com espaços; não encontrado depois do encerramento; texto só com espaços não encontra nada. Parte da API de sessões; o ingresso é da T14 | PASS (parte da T13) |
| CT-015 | `POST /code`: 200, código novo; novo encontrado e antigo não; `code_generated_at` igual a `generated_at`; hash gravado do novo | PASS (parte da T13) |
| CT-016 | `start`: 200, `in_progress`, `started_at`; segundo `start`: 409; `start` com horário-limite vencido: 409 | PASS |
| CT-018 | `end`: 200, `finished`, `closure_type` `teacher`; `SessaoEncerrada` com `TEACHER` e o `ended_at` da resposta, uma vez; `end`, `start`, `code`, `PATCH /deadline` e `PATCH` seguintes: 409. `end` em sessão criada cancela e libera o código. "Monitoramento encerrado nos clientes" é da T15 | PASS (parte da T13) |
| CT-019 | Sessão em andamento e sessão criada com horário-limite vencido: finalizadas com `horario_limite`, `finalizado_em` igual ao horário-limite e um `SessaoEncerrada` com `DEADLINE` cada; sessão em andamento não vencida intacta; segunda execução não encerra nem publica de novo | PASS |
| DER-003 | Códigos de duas sessões diferentes; inserção de outra sessão aberta com o hash do mesmo código digitado em minúsculas e com espaço: `uq_sessoes_avaliacao_codigo_nao_finalizada`; depois de finalizada, o hash é aceito numa sessão nova | PASS |
| DER-009 | Versão 2 gravada na troca de preset; inserção repetida de `(sessao_id, 2)`: `uq_versoes_blacklist_sessao_versao` | PASS |
| TRN-07 | Mesmos dados de CT-018 e CT-019: a finalização encerra o código e as operações de condução. A interrupção no cliente é da T15 | PASS (parte da T13) |
| TRN-19 | Preset "Prova sem IA" (sem acesso remoto): versão 1 com os 31 itens e os 14 sinais gerais, entre eles "Acesso remoto" com `AnyDesk.exe`; sinal geral incluído no preset não se repete; itens livres viram `process_names`, `domains` e `urls` | PASS |
| PD-08 | Editar o preset depois da troca não muda o `conteudo` da versão 2 | PASS |
| CT-069, CT-092, TRN-11, TRN-12 | Professor B: 403 em `GET`, `start`, `code` e `PATCH /deadline` da sessão de A. Coordenador: `GET` 200 sem código; `start`, `end`, `code` e `PATCH`: 403; sessão continua `criada`. Sessão inexistente: 404 | PASS (dono real) |

## 10. Plano de implementação

- [x] Ler AGENTS.md, a issue #11, as fontes de `argos-infra/docs/project` e as specs 006, 007,
      009 e 010.
- [x] Escrever esta spec em RASCUNHO e atualizar o índice.
- [x] Aprovação das Propostas e de P-01 (seção 11), em 04/12/2026.
- [x] `presets :: api` (`PresetBlacklistSource`) e a aresta na matriz e no Modulith.
- [x] Domínio da sessão: estados, limite de 4 h e código, com testes unitários.
- [x] Portas, adaptadores JPA, repositórios com bloqueio pessimista.
- [x] Casos de uso das oito rotas e a tarefa agendada; `SessaoEncerrada` e `SessionAccessCodes`.
- [x] `SessionOwnerLookup` de sessão.
- [x] Controllers e DTOs no módulo; remover o exemplo da T05 (menos o usado pela T28).
- [x] `WithoutDatabase`, `ExampleSessionOwners`, `ExampleSessions` e matriz de papéis.
- [x] `SessionsApiIntegrationTest` com os casos da seção 9.
- [x] Atualizar AGENTS.md, README e `docs/architecture/`.
- [x] `./mvnw spotless:apply` e `./mvnw clean verify`.
- [x] Teste manual no profile `local` com o Keycloak real.
- [x] Registrar resultados na seção 12.
- [ ] PR, CI e revisão.

## 11. Dependências e decisões pendentes

| Item | Tipo | Efeito | Estado |
| --- | --- | --- | --- |
| P-01 · `assinatura` NOT NULL antes da T15 | Decisão | Opção (a): texto vazio = "ainda não assinada"; a T15 assina as versões pendentes antes de entregá-las. Sem mudança de schema nem do DER | APROVADA em 04/12 |
| Q-01 · Aresta `sessions → presets :: api` e o contrato `PresetBlacklistSource` (7.1) | Decisão | Matriz de dependências | Proposta aprovada em 04/12 |
| Q-02 · `SessaoEncerrada`, `SessionClosure` e `SessionAccessCodes` em `sessions :: api` (7.1) | Decisão | Contrato usado pela T14/T15 | Proposta aprovada em 04/12 |
| Q-03 · Formato do código: 6 caracteres, alfabeto sem ambíguos, 5 tentativas (7.3) | Decisão | Dashboard e cliente | Proposta aprovada em 04/12 |
| Q-04 · Limite de 4 h contado de agora antes do início (7.4) | Decisão | Interpretação de `PT-PD-14` | Proposta aprovada em 04/12 |
| Q-05 · `PATCH /deadline` também em `criada` (7.4) | Decisão | RF-14 fala da sessão em andamento | Proposta aprovada em 04/12 |
| Q-06 · `start` com horário-limite vencido: 409; `end` também em `criada` (7.5) | Decisão | Cancelamento de sessão não iniciada | Proposta aprovada em 04/12 |
| Q-07 · Tarefa a cada 10 s, também para `criada` vencida, com `finalizado_em = horario_limite` (7.5) | Decisão | Libera o código de sessões nunca iniciadas | Proposta aprovada em 04/12 |
| Q-08 · `SessaoEncerrada` nos dois encerramentos (7.5) | Decisão | Consumidores da T14/T15 | Proposta aprovada em 04/12 |
| Q-09 · Composição, ordem e conversão dos itens livres na blacklist; itens de catálogo inativos ficam de fora (7.6) | Decisão | Formato entregue ao cliente na T15 | Proposta aprovada em 04/12 |
| Q-10 · Ordem e escopo de `GET /sessions` (7.2) | Decisão | Dashboard | Proposta aprovada em 04/12 |
| T14, T15, T21 | Dependência | Ingresso pelo código (`SessionAccessCodes`), assinatura das versões pendentes e entrega ao cliente, encerramento das participações ao receber `SessaoEncerrada` e SSE consomem esta tarefa | Registrado |
| Registro das Propostas no argos-infra | Documentação | Q-03 (formato do código), Q-04 (limite antes do início) e Q-07 (encerramento de sessão criada) afetam a dashboard e o cliente; convém registrá-las em `decisoes.md` | PENDENTE |

## 12. Registro de implementação e validação

| Campo | Registro |
| --- | --- |
| Arquivos modificados | `sessions/`: POM, `package-info`, `api` (`SessaoEncerrada`, `SessionClosure`, `SessionAccessCodes`), `domain` (`Session`, `SessionDraft`, `SessionStatus`, `AccessCode`, `DeadlinePolicy`, `BlacklistVersion` e exceções), `ports`, `usecases`, `persistence` (entidades com construtores e getters, repositório, mapper e `JpaSessionStore`), `http` (controller, DTOs, mapper, problemas) e `config` (`SessionDeadlineScheduler`); `.gitkeep` removidos. `presets/`: `api` (`PresetBlacklistSource`, `BlacklistEntry`, `JsonText`) e `PresetBlacklistService`. `auth/`: `UserDirectory` e `RegisteredUserDirectory`. `application/`: remoção de `contract/session/SessionController`, `SessionDtos` reduzido ao `Session` da coordenação e `CoordinationController` com a sessão de exemplo. Testes: `SessionsApiIntegrationTest`, `SessionTest`, `AccessCodeTest`, `ExampleSessions` e ajustes em `ApiAuthorizationMatrixTest`, `SecurityTestJwtTest`, `SessionOwnershipFailClosedTest`, `OutsideLocalProfileTest`, `ContractValidationTest`, `ApplicationModulesTest`, `ExampleRequests`, `ExampleSessionOwners` e `WithoutDatabase`. Docs: AGENTS.md, README, `docs/architecture/dependencies.md` e `modules.md`, esta spec e o índice |
| Comandos executados | `./mvnw spotless:apply`; `./mvnw -B clean verify`; execuções isoladas de `SessionsApiIntegrationTest`, `SessionTest` e `OutsideLocalProfileTest` |
| Ambiente | OpenJDK 21.0.11, Maven Wrapper 3.9.11, Docker local, PostgreSQL 16.6-alpine (Testcontainers) |
| Testes executados | 04/12/2026: `BUILD SUCCESS` nos nove projetos do reactor. 675 testes, 0 falhas, 0 erros, 0 ignorados. Checkstyle sem violações nos nove projetos; Spotless aprovado |
| Resultados observados | `SessionsApiIntegrationTest` 15, `SessionTest` 6, `AccessCodeTest` 3, `ApiAuthorizationMatrixTest` 510, `SessionOwnershipFailClosedTest` 15, `OutsideLocalProfileTest` 3 (nenhum ignorado), `PresetsApiIntegrationTest` 14, `PostgreSQLMigrationIntegrationTest` 7, `ApplicationModulesTest` 2 (com a aresta `sessions → presets :: api`). `OpenApiDocumentTest` aprovado sem regenerar o `openapi.json`, que não mudou. **Mutações**: com o limite trocado para 5 h, `SessionTest` falhou (2 falhas); com a publicação de `SessaoEncerrada` comentada em `EndSessionUseCase`, o CT-018 falhou; restaurados, passaram |
| Evidências disponíveis | `application/target/surefire-reports/`, em especial `TEST-br.edu.argos.sessions.SessionsApiIntegrationTest.xml` |
| Defeitos encontrados | Na primeira execução, três asserções do próprio teste esperavam `null` em campos que a API omite (`default-property-inclusion: non_null`) e o tamanho do preset errado; corrigidas no teste. A primeira regressão mostrou que `ContractValidationTest` não olhava o pacote novo e que `OutsideLocalProfileTest` ficaria ignorado sem rota `DASHBOARD` de exemplo; ajustados (seção 7.7) |
| Teste manual | 04/12/2026, profile `local`, banco novo `argos_t13` (V1 a V3), Keycloak `argos-dev` com `professor-a`, `professor-b` e `coordenador`, chamadas HTTP com o token real: criar 201 (`created`, código de 6 caracteres, versão 1 com 45 itens, hash de 64 caracteres no banco); sem `deadline` 400; horário-limite 6 h 400; `GET` 200 sem `code`; `POST /code` 200 com código novo; professor B 403; coordenador `GET` 200 e `start` 403; `start` 200 e repetido 409; `PATCH /deadline` 3 h 200 e 6 h 400; `end` 200 (`teacher`) e repetido 409; sessão com horário-limite em 1 min iniciada e encerrada pela tarefa com `deadline`, `ended_at` igual ao horário-limite. PASS |
| Limitações | O banco local `argos` antigo não sobe com a V3 atual (checksum alterado na T12, em 04/12); usado um banco novo. `event_publication` fica vazio porque ainda não há ouvintes de `SessaoEncerrada`. O ingresso pelo código (CT-014, CT-015) é verificado pela porta `SessionAccessCodes`, sem o `POST /enrollments` da T14. A parte do cliente do CT-018 e do TRN-07 é da T15. Nenhum ouvinte de `SessaoEncerrada` existe ainda. Num ambiente com mais de uma instância da API, a tarefa agendada roda em cada uma; o bloqueio da linha impede encerramento e evento duplicados |

## 13. Definition of Done

- [x] Escopo implementado sem alterações fora da issue, salvo os dois métodos de leitura em
      `UserDirectory` e os ajustes de teste da seção 7.7, necessários para a sessão real.
- [x] CA-01 a CA-10 verificados por testes automatizados.
- [x] Casos da issue executados e registrados para a T42.
- [x] Rastreabilidade, documentação e decisões pendentes atualizadas.
- [x] Dados sintéticos; nenhum código, token, senha ou dado pessoal em arquivo versionado ou log.
- [x] Propostas e P-01 aprovadas.
- [x] Teste manual no profile `local` com o Keycloak real.
- [ ] CI verde, PR revisado por outra pessoa e integrado ao `develop`.
- [ ] Casos marcados na issue #11.

## 14. Referências

- Issue #11 — T13 · Sessões: código, ciclo de vida e horário-limite.
- [Registro de decisões](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/develop/docs/project/decisoes.md):
  `PT-PD-08`, `PT-PD-14`, `PT-PD-18`, `API-Q-05`, `API-Q-07`, `API-Q-12`.
- [Documento de Requisitos](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/develop/docs/project/requisitos/requisitos.md):
  RF-11 a RF-15, RNF-24, RN-07, RN-11, RN-12, RN-19.
- [Plano de Testes 5.6](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/develop/docs/project/testes/plano-de-testes.md):
  CT-012 a CT-019, DER-003, DER-009, TRN-07, TRN-19.
- [DER rev. 3](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/develop/docs/project/modelo-de-dados/der-rev3.dbml).
- [Contrato de blacklist](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/develop/docs/project/contratos/blacklist.md).
- [SPEC-006](006-contrato-da-api-no-swagger.md), [SPEC-007](007-seguranca-jwt-papeis-e-erros.md),
  [SPEC-009](009-migracao-v2-modelo-relacional.md) e [SPEC-010](010-catalogo-e-presets.md).
