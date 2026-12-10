# SPEC-006 — Contrato da API no Swagger

## Metadados

| Campo | Valor |
| --- | --- |
| Identificador da spec | 006 |
| Issue | #6 — T05 · Contrato da API no Swagger |
| Link da issue | https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/6 |
| Tarefa | T05 |
| Tipo | Feature (contrato HTTP e de mensageria, sem regra de negócio) |
| Status | CONCLUÍDA (PR #31 integrado ao `develop` em 03/12/2026, merge commit `5e52f22`) |
| Versão da especificação | 1.2.0 (revisão do Murilo em 02/12/2026: autenticação no header nas rotas de arquivo e de stream, status do relatório só para frente, servidor relativo no Swagger). Versão anterior: 1.1.0, segunda revisão de 01/12/2026. |
| Aprovação | Responsável pela issue, em 01/12/2026, com as recomendações da seção 11. A revisão de Murilo e Ayrton continua pendente (critério da issue). |
| Responsável | @Nathan1227n |
| Revisores do contrato | Murilo (cliente Rust) e Ayrton (Serviço de Relatórios), conforme a issue |
| Sprint | Sprint 4 · 01/12 |
| Estimativa | 3 SP |
| Dificuldade | Média |
| Dependências | Nenhuma (“Depende de: —” na issue). |
| Tarefas que dependem desta | #12 (T16-backend). O contrato também é consumido por T07, T12, T13, T14, T15, T20, T21, T23, T27, T28, T51, T52 e T54. |
| Branch | `feat/contrato-api-swagger` |
| Branch de destino | `develop` |
| Fontes documentais | Ver tabela abaixo. |

| Fonte | Uso nesta spec | Limitação |
| --- | --- | --- |
| Issue #6 | Escopo, critérios e formatos mínimos. | — |
| Issues #7, #9, #10, #11, #12, #13, #14, #15, #16, #17, #18, #22, #23, #25, #27 e #28 | Rotas, papéis, estados e responsabilidade de cada tarefa. | Consultadas com `gh issue view` em 01/12/2026. |
| Decisões do responsável pela issue em 01/12/2026 | B1 (code-first), B2 (rotas em inglês sob `/api/v1`), Opção A, snake_case, UUID, UTC, ProblemDetail, esquemas de segurança e liberação do Swagger. | Registradas nesta spec; não há ADR. |
| Declaração de Requisitos (01-12), Plano de Testes v5.6, Estratégia de Testes v5.5 e DER rev. 3 (DBML) | Identificadores RF/RNF/RN, casos oficiais, itens PD do plano e enums do DER. | Recebidos em 01/12/2026 como `.docx`/`.dbml`. Ainda não foram transcritos em `docs/reference/`, porque a conversão foi adiada pelo responsável. As issues citam o Plano 5.5; a versão recebida é a 5.6. |

### Convenção de origem

Cada item de contrato traz a origem:

- **Issue #n**: está escrito na issue indicada.
- **Decidido**: decisão do responsável pela issue, registrada em 01/12/2026.
- **Fonte oficial**: Requisitos, Plano de Testes v5.6 ou DER rev. 3.
- **Proposta**: não está nas issues nem nas decisões. Em 01/12/2026, o responsável
  aprovou as Propostas como padrão do contrato v1. A marcação continua para que Murilo,
  Ayrton e a equipe saibam o que ainda podem contestar na revisão do Swagger.
- **Revisão de 01/12**: decisão tomada na aprovação da spec ou na segunda revisão do
  mesmo dia (seção 11).
- **Revisão de 02/12**: decisão da revisão do Murilo no PR #31, registrada na seção 11.

Os itens PD aparecem em dois registros com a mesma numeração. Nesta spec,
“PD-xx do repositório” é [pending-decisions.md](https://github.com/Argos-Exam-Monitor-System/argos-backend/blob/8633e8564eb8f5993f5f45077b40e25ad6a7e43a/docs/reference/pending-decisions.md) (removido na `0312-Q17`; as decisões vigentes estão no [registro de decisões](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/develop/docs/project/decisoes.md)), e
“PD-xx do Plano v5.6” é a seção 15 do Plano de Testes v5.6.

## 1. Contexto

O cliente Windows (Rust), a dashboard, o Serviço de Relatórios e o Serviço de
Evidências precisam trabalhar em paralelo com a API central. A issue #6 pede que o
contrato seja publicado hoje no Swagger em abordagem code-first (B1). O contrato sai
de controllers e DTOs com respostas de exemplo fixas, e cada rota ganha sua
implementação real na tarefa dona.

O backend atual é a fundação Spring Boot 4.1.2 e Spring Modulith 2.1.2 descrita na
[SPEC-008](008-migracao-spring-boot-4.md). Ele não tem controllers de negócio, e a
política HTTP libera somente `/actuator/health`. A validação de JWT, os papéis e o
`@RestControllerAdvice` são da T07 (#7). A API key das rotas internas é da T51 (#16).

## 2. Objetivo

Publicar a versão 1 do contrato HTTP da API em dois lugares: no Swagger UI do
profile local e em `docs/openapi/openapi.json`. O contrato cobre todas as rotas do
planejamento, com formatos, papéis, erros e exemplos. Também será descrito, em
`docs/contracts/messaging.md`, o conteúdo das mensagens das quatro filas. Nenhuma
regra de negócio, banco, fila ou armazenamento será implementado, e a política de
segurança fora da documentação não muda.

## 3. Escopo

- Adicionar `springdoc-openapi-starter-webmvc-ui` 3.2.0 ao módulo `application`
  (seção 7.1).
- Configurar o OpenAPI: título, versão, servidores, tags por área, esquemas de
  segurança e respostas de erro reutilizáveis.
- Criar controllers e DTOs de exemplo para todas as rotas da seção 7.6, em
  `br.edu.argos.contract.<area>` (Opção A, seção 7.2). Os DTOs são records com Bean
  Validation e `@Schema` com exemplos, e os controllers devolvem exemplos fixos.
- Documentar os erros em ProblemDetail (RFC 9457) para 400, 401, 403, 404, 409, 422,
  429 e 503, com exemplos.
- Liberar somente `/swagger-ui/**` e `/v3/api-docs/**`, e só quando o springdoc
  estiver ligado. O springdoc fica ligado somente no profile `local`.
- Salvar o documento em `docs/openapi/openapi.json`, com um teste que falha quando o
  arquivo está desatualizado e um procedimento documentado de regeneração.
- Criar `docs/contracts/messaging.md` com o conteúdo das quatro filas (seção 7.10).
- Criar testes para: o Swagger no profile local, a ausência de exposição fora dele e o
  `403` das rotas de exemplo. A verificação do Modulith tem de continuar verde.
- Registrar a exceção temporária da Opção A em `docs/architecture/modules.md` e
  acrescentar ao `README.md` uma nota curta de acesso ao Swagger. O README completo
  pertence à T43 (#25).

## 4. Fora do escopo

- Regras de negócio, persistência, migrations, filas reais, RabbitMQ, MinIO e
  integração com o Keycloak. Cada rota é implementada pela tarefa dona (seção 7.2).
- Validar JWT e papéis, aplicar Bean Validation em tempo de execução para retornar
  erros e criar o `@RestControllerAdvice` (T07). Aqui só se documenta o formato.
- O filtro de API key das rotas `/internal/**` (T51) e a emissão do token da prova
  e da chave HMAC (T15).
- A forma canônica do HMAC encadeado (T16) e o SSE funcional (T21).
- Criar os módulos `presets`, `reports`, `audit` ou `monitoring`, ou renomear
  `events` para `monitoring`. Isso pertence a T12, T51, T52 e T20.
- Liberar qualquer rota de exemplo. Elas continuam em `403` até a T07.
- Expor o Swagger em qualquer profile além do `local`.
- A API de upload do Serviço de Evidências (repositório `argos-evidence`, T22).
- Transcrever as fontes oficiais para `docs/reference/` (adiado pelo responsável).

## 5. Rastreabilidade

A T05 publica o contrato e não implementa requisitos. A tabela abaixo indica quais
requisitos cada área do contrato vai servir e qual tarefa é dona da implementação
e dos casos oficiais. Os casos não são atribuídos à T05.

| Área do contrato | Requisitos e regras atendidos pelo formato | Tarefa dona | Casos oficiais da tarefa dona |
| --- | --- | --- | --- |
| Ingresso (`enrollment`) | RF-02, RF-04, RF-05, RF-06, RF-17, RF-18, RF-19, RN-02, RN-05A, RN-21 | T14 | CT-004, CT-005, CT-006, CT-007, CT-024, CT-025, CT-026 |
| Heartbeat (`connection`) | RF-14, RF-24, RF-25, RNF-14, RNF-29, RNF-31, RN-18 | T15 | CT-017, CT-033, CT-034, CT-035, CT-105, NFR-29, NFR-31 |
| Lote de eventos (`connection`) | RF-35, RF-36, RF-37, RF-38, RNF-07, RNF-08, RNF-19, RNF-20, RNF-21, RNF-24 | T20 | CT-053, CT-055, CT-094, CT-095, MQ-001, MQ-007, MQ-010, NFR-21 |
| Catálogo e presets | RF-07, RF-08, RF-09, RF-10, RN-19, RN-20 | T12 | CT-008, CT-009, CT-010, CT-011, CT-109, CT-110 |
| Sessões | RF-11, RF-12, RF-13, RF-14, RF-15 | T13 | CT-012, CT-013, CT-014, CT-015, CT-016, CT-018, CT-019 |
| Participações | RF-20, RF-21, RF-22, RF-23, RN-22 | T14 e T54 | CT-027, CT-028, CT-029, CT-108 (T14); CT-030, CT-031, CT-032, CT-052 (T54) |
| Eventos e SSE | RF-41, RF-42, RF-44, RNF-09 | T21 | CT-059, CT-060, CT-062, CT-093, CT-111 |
| Evidências | RF-40, RF-43, RNF-13, RNF-22, RNF-23 | T23 | CT-061, EVD-004, EVD-008, EVD-009 |
| Relatórios | RF-45, RF-46, RF-47, RNF-16, RNF-35 | T27 | CT-063, CT-064, CT-065, CT-085, RPT-005 a RPT-008 |
| Rotas internas | RNF-02, RNF-35 | T51 | CT-118 |
| Coordenação | RF-48, RF-49, RN-11, RN-12 | T28 | CT-066, CT-067, CT-068, CT-069 |
| Auditoria | RNF-10 | T52 | NFR-10 |
| Filas | RF-37, RF-40, RF-47, RNF-19, RNF-35 | T20, T23, T27 e T48 | MQ-001 a MQ-013 |
| Papéis por rota | RNF-02, RN-11, RN-12 | T07 | CT-002, CT-091, CT-092, NFR-02 |

Validação da própria T05: Estratégia de Testes v5.5, seção 5.3 (testes de API e
contratos). Não existe caso oficial específico da T05. Os identificadores CA e VT
desta spec são locais e não substituem casos do Plano de Testes.

## 6. Regras de negócio

Nenhuma regra é implementada. As regras abaixo vêm das fontes e determinam a forma
do contrato. Elas aparecem nas descrições do Swagger e serão aplicadas pelas tarefas
donas.

| Regra refletida no contrato | Fonte |
| --- | --- |
| O código de ingresso é guardado como hash, então o texto do código só aparece nas respostas de `POST /sessions` e `POST /sessions/{id}/code`. | Issue #11; consequência registrada como Proposta |
| A blacklist completa só vem no heartbeat quando a versão muda. Ela é assinada e versionada. | Issue #14; RF-25; RNF-29 |
| O token da prova vale até 10 minutos depois do fim, e somente para evidências pendentes. | Issue #14; RN-18; RNF-14; PD-02 do Plano v5.6 (resolvido) |
| O evento tem id gerado pelo cliente, sequência por conexão, horário de ocorrência e HMAC encadeado. | Issue #6; RNF-07; RNF-08; RNF-21 |
| Uma evidência por evento. Cada nova captura gera um novo evento, e o SHA-256 não é único. | Issue #15; PD-07 do Plano v5.6 (resolvido) |
| Editar um preset de outro autor gera uma cópia com a origem registrada. A exclusão é lógica. | Issue #10; RN-20; PD-08 do Plano v5.6 (resolvido) |
| O coordenador consulta tudo e não conduz sessão de outro professor. | Issues #7 e #23; RN-11; RN-12 |
| Eventos e alertas não são conclusão de fraude. As descrições do contrato não usam esse termo. | RN-08; RN-09; RN-14; RN-17 |
| A dashboard recebe prints e PDFs pela API, sem acesso ao MinIO. As rotas públicas não expõem `storage_key`. | Plano v5.6, versão 5.5 do controle de versões |

## 7. Requisitos técnicos

### 7.1 Dependência e versão

| Item | Decisão | Evidência |
| --- | --- | --- |
| Artefato | `org.springdoc:springdoc-openapi-starter-webmvc-ui` só em `application/pom.xml`. | Issue #6 |
| Versão | 3.2.0, gerenciada pelo `org.springdoc:springdoc-openapi-bom:3.2.0` importado no `dependencyManagement` do POM pai, como o BOM do Modulith. | O POM `springdoc-openapi:3.2.0` no Maven Central herda `spring-boot-starter-parent` 4.1.2, a mesma versão do projeto. A 3.2.1 herda o Boot 4.2.0 e troca o swagger-core para 3.0.0, por isso não foi escolhida. A linha 2.x é do Boot 3. `./mvnw -q -B dependency:get -Dartifact=org.springdoc:springdoc-openapi-starter-webmvc-ui:3.2.0` resolveu a dependência em 01/12/2026. |
| Versão do documento OpenAPI | **Revisão de 01/12:** 3.0.1, configurada explicitamente. | Alguns geradores de código Rust só leem 3.0.x. O Murilo ainda confirma (Q-01). |
| Serialização | **Proposta:** nomes snake_case com `@JsonProperty` explícito em cada componente dos records. Não haverá estratégia global de nomes. | O springdoc 3.2.0 gera schemas com o swagger-core (Jackson 2), enquanto o Boot 4 serializa com o Jackson 3. Como `jackson-annotations` é compartilhado pelos dois, o nome fica igual no schema e na resposta. |

### 7.2 Organização (Opção A)

Origem: **Decidido**.

- Todos os controllers e DTOs de exemplo ficam no módulo Maven `application`, no
  pacote `br.edu.argos.contract.<area>`. As áreas são `enrollment`, `connection`,
  `catalog`, `preset`, `session`, `participation`, `event`, `report`, `evidence`,
  `coordination`, `audit`, `internal` e `stream`.
- **Proposta:** `br.edu.argos.contract.common` reúne o que as áreas compartilham:
  schema de ProblemDetail, envelope de página e referências de usuário. A configuração
  OpenAPI fica em `br.edu.argos.config.OpenApiConfiguration`, porque é transversal e
  continua no `application` depois da migração dos controllers.
- `br.edu.argos.contract` não recebe `@ApplicationModule`. Com
  `detection-strategy: explicitly-annotated`, o Modulith continua reconhecendo só os
  seis módulos, e as classes de contrato não importam nada dos módulos funcionais.
- Não serão criados os módulos `presets`, `reports`, `audit` ou `monitoring`, e
  `events` não será renomeado.
- Quando uma tarefa implementar a regra, ela move o seu controller e os seus DTOs para
  o módulo dono e remove o exemplo correspondente. O `openapi.json` precisa continuar
  igual, ou ser regenerado e revisado. Quando a última área sair, o pacote
  `br.edu.argos.contract` é removido.

| Área | Tarefa que move | Módulo de destino |
| --- | --- | --- |
| `catalog`, `preset` | T12 | `presets`, que a T12 cria (Issue #10, B3) |
| `session` | T13 | `sessions` (responsabilidade em `docs/architecture/modules.md`) |
| `enrollment`, `participation` | T14 e T54 | `participation` (idem) |
| `connection` (heartbeat e JWKS) | T15 | A definir pela T15 |
| `connection` (lote de eventos), `event` | T20 e T21 | `monitoring`, que a T20 cria ao renomear `events` (Issue #17, B3) |
| `stream` | T21 | `realtime` (responsabilidade em `docs/architecture/modules.md`) |
| `evidence` | T23 | `evidence` |
| `report` | T27 | `reports`, que a T51 cria (Issue #16) |
| `internal` | T51 | `reports` (Issue #16) |
| `coordination` | T28 | `sessions` ([SPEC-023](023-historico-e-coordenacao.md), P-01) |
| `audit` | T52 | `audit`, que a T52 cria (Issue #27, B3) |

### 7.3 Convenções do contrato

| Convenção | Regra | Origem |
| --- | --- | --- |
| Prefixo | Todas as rotas ficam sob `/api/v1`. A única exceção é `GET /.well-known/jwks.json`. | Issue #6 (B2); JWKS: Proposta |
| Idioma | Caminhos, campos e valores de enum em inglês. Os papéis seguem os nomes do Keycloak: `professor`, `coordenador` e `participante`. | Decidido; papéis: Issue #7 |
| JSON | snake_case. | Decidido |
| Identificadores | UUID em texto. | Decidido |
| Datas | ISO-8601 em UTC com sufixo `Z`, por exemplo `2026-12-03T13:00:00Z`. | Decidido |
| Campos opcionais | **Proposta:** campos ausentes são omitidos da resposta, não enviados como `null`. | Proposta |
| Listas paginadas | **Proposta:** `GET /sessions`, `GET /sessions/{id}/events`, `GET /coordination/sessions` e `GET /audit` recebem `page` (a partir de 0, padrão 0) e `size` (padrão 50, máximo 200). Respondem `{ "items": [], "page": 0, "size": 50, "total_items": 0, "total_pages": 0 }`. | Proposta |
| Listas simples | **Proposta:** `GET /catalog`, `GET /presets`, `GET /sessions/{id}/participations` e `GET /sessions/{id}/reports` devolvem um array. | Proposta |
| `Location` | **Proposta:** as respostas `201` e `202` trazem `Location` quando existe rota `GET` para o recurso criado. | Proposta |
| `Retry-After` | Em `429` e `503` de `POST /connections/{id}/events`, em segundos. | Issue #17 |

Mapeamento proposto dos enums do DER rev. 3 para o contrato. Valores marcados como
Decidido vêm da issue ou da mensagem de decisões; os demais são **Proposta**:

| Enum do DER | Valores no contrato |
| --- | --- |
| `status_sessao_avaliacao` | `created`, `in_progress`, `finished` |
| `tipo_encerramento_sessao` | `teacher`, `deadline` |
| `tipo_status_participacao` | `pending` (Decidido), `approved`, `rejected`, `ended` |
| `tipo_status_conexao` | `online`, `offline`, `closed` |
| `tipo_classificacao_evento` | `record`, `alert` (Decidido) |
| `tipo_origem_evento` | `client`, `server` |
| `status_evidencia` | `pending`, `received`, `received_late`, `inconsistent`, `not_received` |
| `status_geracao_relatorio` | `pending`, `processing`, `ready` (Decidido), `failed` (Decidido) |
| `tipo_relatorio` | `general`, `individual` |
| `tipo_autor_preset` | `system`, `teacher` |
| `categoria_item_blacklist` | `program`, `site`, `extension`, `general_signal` |
| `tipo_item_livre` | `program`, `domain_url` |

### 7.4 Esquemas de segurança documentados

| Esquema | Definição | Onde vale | Origem |
| --- | --- | --- | --- |
| `bearer-jwt` | HTTP `bearer`, formato JWT, emitido pelo Keycloak (realm `argos-dev` no ambiente local). Papéis: `professor`, `coordenador` e `participante`. | Todas as rotas `/api/v1/**`, menos `/api/v1/internal/**` | Decidido; Issue #7 |
| `api-key` | `apiKey` no header `X-API-Key`. | Somente `/api/v1/internal/**`. O JWT não vale nessas rotas, e a API key não vale fora delas. | Esquema: Decidido. Nome do header: Proposta. Regra: Issue #16 |
| Nenhum | Rota pública. | `GET /.well-known/jwks.json` | Proposta |

Cada operação informa os papéis aceitos de duas formas: em uma linha `Papéis: ...` na
descrição e na extensão **Proposta** `x-argos-roles`, um array com os nomes dos papéis.
Nesta entrega a validação não existe, e todas as rotas de exemplo respondem `403`.

### 7.5 Segurança HTTP efetiva nesta entrega

Origem: **Decidido**, salvo indicação.

- `HttpSecurityConfiguration` mantém a política atual: health anônimo, todo o resto
  `denyAll` e ponto de entrada `403`.
- **Proposta de implementação:** uma segunda `SecurityFilterChain`, de ordem mais
  alta, com `securityMatcher` limitado a `/v3/api-docs`, `/v3/api-docs/**`,
  `/swagger-ui.html` e `/swagger-ui/**`. Ela libera somente `GET` e nega os demais
  métodos. O bean só existe com `springdoc.api-docs.enabled=true`
  (`@ConditionalOnProperty`).
- No `application.yml` base, `springdoc.api-docs.enabled: false` e
  `springdoc.swagger-ui.enabled: false`. Em `application-local.yml`, os dois ficam
  `true`. O `application-test.yml` não muda e o springdoc segue desligado nele.
- Os testes que precisam do springdoc ativam os profiles `local` e `test`, nessa
  ordem. O `test` sobrepõe porta, datasource e Flyway; o `local` liga o springdoc.
- As rotas de exemplo continuam `403` em todos os profiles até a T07. CSRF, headers e
  as demais proteções permanecem iguais.
- **Proposta:** `springdoc.writer-with-order-by-keys: true` e servidores declarados
  explicitamente. O JSON fica determinístico e não depende da porta do teste.
- **Revisão de 02/12:** o servidor declarado é relativo (`/`). O profile local escuta em
  `127.0.0.1:8080`, e um servidor fixo em `http://localhost:8080` é outra origem para o
  navegador: o “Try it out” seria bloqueado por CORS (“Failed to fetch”) em vez de mostrar
  a resposta da API.

### 7.6 Rotas

Papéis: “dono” é o professor responsável pela sessão. “Coordenador (consulta)”
significa leitura de sessões de outros professores, sem condução (RN-11, RN-12).
Em todas as rotas com `bearer-jwt`, os erros `401` e `403` ficam implícitos e não se
repetem na tabela.

#### Cliente — papel `participante`

| # | Método e rota | Sucesso | Erros adicionais | Tarefa | Origem |
| --- | --- | --- | --- | --- | --- |
| 1 | `POST /api/v1/enrollments` | `201` | `400`; `409` (**Proposta:** participação já aprovada nesta sessão); `422` (**Proposta:** código inexistente ou de sessão finalizada) | T14 | Issue #13 |
| 2 | `POST /api/v1/connections/{id}/heartbeat` | `200` | `400`; `404`; `409` (**Proposta:** conexão encerrada ou substituída) | T15 | Issue #14 |
| 3 | `POST /api/v1/connections/{id}/events` | `202` | `400`; `404`; `409` (**Proposta:** conexão encerrada ou substituída); `429` e `503` com `Retry-After` | T20 | Issue #17 |
| 36 | `POST /api/v1/participations/{id}/leave` | `200`, com a participação em `ended` | `403` (a participação é de outro participante); `404`; `409` (participação não aprovada ou já encerrada) | T14 | `PT-PD-05` e `0312-Q9`, de 03/12. O número segue o fim da tabela para não renumerar as rotas publicadas na versão 1.0.0 |

#### Dashboard — papéis `professor` e `coordenador`

| # | Método e rota | Papéis | Sucesso | Erros adicionais | Tarefa | Origem |
| --- | --- | --- | --- | --- | --- | --- |
| 4 | `GET /api/v1/catalog` | professor, coordenador | `200` | — | T12 | Issue #10 |
| 5 | `GET /api/v1/presets` | professor, coordenador | `200` | — | T12 | Issue #10 |
| 6 | `POST /api/v1/presets` | professor, coordenador | `201` | `400`; `422` (**Proposta:** item de catálogo inexistente) | T12 | Issue #10 |
| 7 | `GET /api/v1/presets/{id}` | professor, coordenador | `200` | `404` | T12 | Proposta |
| 8 | `PUT /api/v1/presets/{id}` | professor, coordenador | `200` para o próprio preset; `201` com a cópia quando o autor é outro (RN-20) | `400`; `404`; `422` | T12 | Rota: Issue #10. `201` na cópia: Proposta |
| 9 | `POST /api/v1/presets/{id}/copy` | professor, coordenador | `201` | `404` | T12 | Issue #10 |
| 10 | `DELETE /api/v1/presets/{id}` | professor, coordenador (**Proposta:** só o autor; preset do sistema não pode ser excluído) | `204`, exclusão lógica | `404` | T12 | Rota e `204`: Proposta. Exclusão lógica: Issue #10 (PD-08 do Plano v5.6) |
| 11 | `GET /api/v1/sessions` | professor, coordenador (somente as próprias sessões) | `200`, paginado | `400` (filtro inválido) | T13 | Proposta: escopo e filtro `status` |
| 12 | `POST /api/v1/sessions` | professor, coordenador (nas próprias sessões) | `201`, com o código em texto | `400`; `422` (**Proposta:** preset inexistente ou excluído) | T13 | Issue #11 |
| 13 | `GET /api/v1/sessions/{id}` | dono, coordenador (consulta) | `200` | `404` | T13 | Proposta |
| 14 | `PATCH /api/v1/sessions/{id}` | dono | `200` | `400`; `404`; `409` (sessão já iniciada); `422` | T13 | Proposta: troca do preset antes do início |
| 15 | `POST /api/v1/sessions/{id}/code` | dono | `200`, com o novo código | `404`; `409` (sessão finalizada) | T13 | Issue #11 |
| 16 | `POST /api/v1/sessions/{id}/start` | dono | `200` | `404`; `409` | T13 | Issue #11 |
| 17 | `POST /api/v1/sessions/{id}/end` | dono | `200` | `404`; `409` | T13 | Issue #11 |
| 18 | `PATCH /api/v1/sessions/{id}/deadline` | dono | `200` | `400`; `404`; `409` | T13 | Issue #11 |
| 19 | `GET /api/v1/sessions/{id}/participations` | dono, coordenador (consulta) | `200` | `404` | T14 | Issue #13 |
| 20 | `POST /api/v1/participations/{id}/approve` | dono | `200` | `404`; `409` (não pendente) | T14 | Issue #13 |
| 21 | `POST /api/v1/participations/{id}/reject` | dono | `200` | `404`; `409` (não pendente) | T14 | Issue #13 |
| 22 | `POST /api/v1/participations/{id}/connections/{connectionId}/authorize` | dono | `200` | `404`; `409` | T54 | Proposta |
| 23 | `GET /api/v1/sessions/{id}/events` | dono, coordenador (consulta) | `200`, paginado | `400`; `404` | T21 | Rota: Decidido. Filtros `classification`, `participation_id` e `reviewed`: Proposta |
| 24 | `POST /api/v1/events/{id}/reviewed` | dono | `200`. **Proposta:** idempotente; repetir devolve a marcação original | `404`; `422` (**Proposta:** o evento é `record`) | T21 | Issue #18 |
| 25 | `GET /api/v1/sessions/{id}/stream` | dono, coordenador (consulta) | `200`, `text/event-stream` | `404` | T21 | Issue #18 |
| 26 | `POST /api/v1/sessions/{id}/reports` | dono, coordenador | `202` | `400`; `404`; `422` (**Proposta:** participação de outra sessão) | T27 | Issue #22 |
| 27 | `GET /api/v1/sessions/{id}/reports` | dono, coordenador | `200` | `404` | T27 | Proposta |
| 28 | `GET /api/v1/reports/{id}` | dono, coordenador | `200` | `404` | T27 | Issue #22 |
| 29 | `GET /api/v1/reports/{id}/download` | dono, coordenador | `200`, `application/pdf` | `404`; `409` (**Proposta:** relatório não está `ready`) | T27 | Issue #22 |
| 30 | `GET /api/v1/evidence/{id}/content` | dono, coordenador | `200`, `image/jpeg` | `404`; `409` (**Proposta:** evidência ainda não recebida) | T23 | Issue #15 |
| 31 | `GET /api/v1/coordination/sessions` | coordenador | `200`, paginado | `400` | T28 | Issue #23 |
| 32 | `GET /api/v1/audit` | coordenador | `200`, paginado | `400` | T52 | Rota: Issue #27. Filtros: Proposta |

#### Internas — esquema `api-key` (Serviço de Relatórios)

| # | Método e rota | Sucesso | Erros | Tarefa | Origem |
| --- | --- | --- | --- | --- | --- |
| 33 | `GET /api/v1/internal/sessions/{id}/report-data` | `200` | `401` (**Proposta:** chave ausente ou inválida, inclusive quando só vem JWT; o CT-118 aceita `401` ou `403`); `404` | T51 | Issue #16 |
| 34 | `GET /api/v1/internal/sessions/{id}/participations/{participationId}/report-data` | `200` | `401`; `404` | T51 | Issue #16, com `participants/{participantId}`. Trocado por `participations/{participationId}` na Revisão de 01/12 |

#### Pública

| # | Método e rota | Sucesso | Uso | Tarefa | Origem |
| --- | --- | --- | --- | --- | --- |
| 35 | `GET /.well-known/jwks.json` | `200` | O Serviço de Evidências valida o token da prova, e o cliente confere a assinatura da blacklist. | T15 | Chave pública disponível ao Serviço de Evidências: Issue #14. Caminho e uso pelo cliente: Proposta |

Filtros propostos para as listas paginadas (**Proposta**, exceto onde a issue os cita):

| Rota | Filtros |
| --- | --- |
| `GET /sessions` | `status` |
| `GET /sessions/{id}/events` | `classification`, `participation_id`, `reviewed` (booleano) |
| `GET /coordination/sessions` | `teacher_id`, `class_group`, `from`, `to` (data de criação da sessão) e `status`. Os quatro critérios (professor, turma, período e estado) estão na Issue #23. |
| `GET /audit` | `session_id`, `user_id`, `action`, `from`, `to` |

### 7.7 Erros em ProblemDetail

Origem: **Decidido**. O `@RestControllerAdvice` é da T07; aqui o formato é apenas
documentado.

- Tipo de mídia: `application/problem+json`. Campos: `type`, `title`, `status`,
  `detail` e `instance`.
- Em `400` e `422`, entra a extensão `errors`: `[{ "field": "...", "message": "..." }]`.
- **Proposta:** `type` usa `urn:argos:problem:<slug>`, com os slugs
  `validation-error` (400), `unauthorized` (401), `forbidden` (403), `not-found`
  (404), `conflict` (409), `unprocessable` (422), `rate-limited` (429) e
  `service-unavailable` (503). As tarefas podem acrescentar slugs específicos.
- **Proposta:** `title` e `detail` em português, porque são exibidos ao usuário.
- **Proposta de critério entre 400, 422 e 409:**
  - `400`: o erro se verifica só com o corpo da requisição (sintaxe, tipos, Bean
    Validation, regras entre campos do mesmo corpo).
  - `422`: o corpo é válido, mas depende de dados do servidor (código inexistente,
    item ou preset inexistente).
  - `409`: o pedido conflita com o estado atual do recurso (iniciar sessão já
    iniciada, aprovar participação que não está pendente).

Exemplo `400`:

```json
{
  "type": "urn:argos:problem:validation-error",
  "title": "Requisição inválida",
  "status": 400,
  "detail": "Um ou mais campos são inválidos.",
  "instance": "/api/v1/sessions",
  "errors": [
    { "field": "deadline", "message": "não deve ser nulo" },
    { "field": "preset_id", "message": "não deve ser nulo" }
  ]
}
```

Exemplo `503` em `POST /connections/{id}/events`, com o header `Retry-After: 10`:

```json
{
  "type": "urn:argos:problem:service-unavailable",
  "title": "Serviço indisponível",
  "status": 503,
  "detail": "O lote não foi aceito. Mantenha os eventos na fila local e reenvie depois.",
  "instance": "/api/v1/connections/7b1d3c5e-2f4a-4b6c-9d8e-0a1b2c3d4e5f/events"
}
```

### 7.8 Formatos do cliente

#### Ingresso — `POST /api/v1/enrollments` (T14)

A identidade do participante vem do JWT, não do corpo (RF-04).

| Campo | Tipo | Obrigatório | Origem |
| --- | --- | --- | --- |
| `code` | string, até 32 caracteres | sim | Issue #13 (tamanho: Proposta) |
| `notice_accepted_at` | data-hora | sim | Issue #13; RF-17; RN-21 |
| `computer_id_hash` | string, até 100 caracteres | sim | Issue #13; DER `Computadores.identificador_hash`. **Proposta:** SHA-256 em hex de um identificador da máquina escolhido pelo cliente. |
| `hostname` | string, até 100 | sim | Decidido; DER `nome_host` |
| `windows_user` | string, até 100 | sim | Issue #13; DER `conta_so` |
| `os` | string, até 50 | sim | Decidido; DER `sistema_operacional` |
| `initial_state` | objeto | sim | Issue #13; RF-19. Estrutura interna: Proposta |

`initial_state` (**Proposta**):

```json
{
  "programs": [{ "name": "Code.exe", "path": "C:\\Program Files\\Microsoft VS Code\\Code.exe", "original_name": "Code.exe", "signer": "Microsoft Corporation" }],
  "browser_extensions": [{ "browser": "chrome", "id": "aaaabbbbccccddddeeeeffffgggghhhh", "name": "Extensão Exemplo" }],
  "vscode_extensions": [{ "id": "publisher.extensao-exemplo", "name": "Extensão Exemplo" }],
  "monitors": [{ "id": "DISPLAY1", "primary": true, "width": 1920, "height": 1080 }],
  "network": { "interfaces": [{ "name": "Ethernet", "type": "ethernet", "connected": true }] },
  "proxy": { "enabled": false }
}
```

Resposta `201` (campos da Issue #13 e da decisão):

```json
{
  "participation_id": "5a8f0c2e-1b3d-4e5f-8a9b-0c1d2e3f4a5b",
  "connection_id": "7b1d3c5e-2f4a-4b6c-9d8e-0a1b2c3d4e5f",
  "status": "pending"
}
```

#### Heartbeat — `POST /api/v1/connections/{id}/heartbeat` (T15)

O cliente envia o heartbeat a cada 3 a 5 segundos (Issue #14; RNF-31).

Pedido (**Proposta**):

| Campo | Tipo | Significado |
| --- | --- | --- |
| `last_sequence` | inteiro ≥ 0 | Última sequência de evento gerada pelo cliente nesta conexão. |
| `blacklist_version` | inteiro ≥ 0 | Versão da blacklist que o cliente tem; `0` quando não tem nenhuma. |
| `has_credentials` | booleano | Indica se o cliente já tem em memória o token da prova e a chave HMAC. |

Resposta `200`:

| Campo | Presença | Origem |
| --- | --- | --- |
| `session_status`, `participation_status`, `deadline`, `server_time`, `blacklist_version` | sempre | Issue #14 e Decidido (`server_time`) |
| `blacklist` = `{ version, items, signature, kid }` | só quando a versão muda | Issue #14; formato do objeto: Decidido |
| `proof_token` | quando o cliente ainda não o tem e quando o horário-limite muda ou a sessão é encerrada | Issue #14. Regras de entrega: Proposta |
| `hmac_key` (base64) | só quando o cliente ainda não a tem | Issue #14; mesma regra Proposta; PD-06 do Plano v5.6 em aberto |

- `proof_token`: JWT com chave assimétrica (B6), válido até 10 minutos depois do fim
  da sessão (Issue #14). O `kid` do cabeçalho aponta para uma chave do JWKS. O cliente
  apresenta o token ao Serviço de Evidências no envio do print (`POST /evidence/{id}`
  no `argos-evidence`, decisão B2), e o serviço monta a chave do print com as claims.
  Claims (**Revisão de 01/12**; schema `ProofTokenClaims` no Swagger):

  | Claim | Conteúdo |
  | --- | --- |
  | `iss` | `argos-api` |
  | `aud` | `argos-evidence` |
  | `jti` | UUID único do token |
  | `iat` | emissão, em segundos desde 1970-01-01T00:00:00Z |
  | `exp` | horário-limite vigente mais 10 minutos (RN-18) |
  | `session_id` | sessão; primeiro segmento da chave do print |
  | `participation_id` | participação (`Participacoes.id`); segundo segmento da chave |
  | `connection_id` | conexão dona do token; envio de outra conexão é rejeitado (EVD-013) |

  O token é emitido antes do fim real da sessão, então `exp` parte do horário-limite.
  Quando o horário-limite muda ou a sessão termina antes, o heartbeat seguinte entrega
  um token novo com o prazo ajustado. Um token antigo continua válido até o próprio
  `exp`, por isso a API também confere `received_at` contra o fim mais 10 minutos ao
  consumir `api.evidencias.recebidas` (T15 e T23). O algoritmo de assinatura segue em
  aberto (Q-07); o exemplo usa ES256.
- `blacklist.items` (**Proposta**): `{ id, name, category, source, rules }`, com
  `category` igual a `program`, `site`, `extension` ou `general_signal` e `source`
  igual a `catalog` ou `free`. Os itens livres viram regras do mesmo formato.
  `rules` pode conter `process_names`, `original_names`, `signers`,
  `command_line_contains`, `domains`, `urls`, `extension_ids` e `window_titles`
  (RF-07, RF-26 e RF-27). O formato definitivo é da T12 (Q-11).
- `blacklist.signature`: assinatura da API em base64url. O conteúdo assinado e o
  algoritmo são da T15 (Q-07).
- **Chave HMAC a cada entrega (Revisão de 01/12):** reenviar a mesma chave a
  qualquer heartbeat com `has_credentials=false` permitiria que quem tivesse o token
  do participante obtivesse a chave e assinasse eventos. Por isso, cada entrega de
  `hmac_key` é uma chave nova. A API verifica com ela os eventos de sequência maior que
  o `last_sequence` informado no mesmo heartbeat, e a T15 registra a troca como evento
  do servidor. O PD-06 do Plano v5.6 continua aberto para a assinatura depois de um
  reinício sem rede.

```json
{
  "session_status": "in_progress",
  "participation_status": "approved",
  "deadline": "2026-12-03T15:00:00Z",
  "server_time": "2026-12-03T13:05:12Z",
  "blacklist_version": 2,
  "blacklist": {
    "version": 2,
    "items": [
      { "id": "c1a2b3c4-d5e6-4f70-8192-a3b4c5d6e7f8", "name": "Programa de IA Exemplo", "category": "program", "source": "catalog", "rules": { "original_names": ["iaexemplo.exe"], "signers": ["Fornecedor Exemplo"] } },
      { "id": "d2b3c4d5-e6f7-4081-9203-b4c5d6e7f809", "name": "ia.exemplo.invalid", "category": "site", "source": "free", "rules": { "domains": ["ia.exemplo.invalid"] } },
      { "id": "e3c4d5e6-f708-4192-a314-c5d6e7f8091a", "name": "Monitor adicional", "category": "general_signal", "source": "catalog", "rules": {} }
    ],
    "signature": "ZXhlbXBsby1kZS1hc3NpbmF0dXJh",
    "kid": "argos-2026-12"
  },
  "proof_token": "eyJhbGciOiJFUzI1NiIsImtpZCI6ImFyZ29zLTIwMjYtMTIifQ.eyJleGVtcGxvIjp0cnVlfQ.ZXhlbXBsbw",
  "hmac_key": "ZXhlbXBsby1kZS1jaGF2ZS1obWFjLTMyLWJ5dGVzISE="
}
```

#### Lote de eventos — `POST /api/v1/connections/{id}/events` (T20)

O corpo é `{ "events": [ ... ] }`, com pelo menos um evento. **Proposta:** máximo de
100 eventos por lote (Q-08).

| Campo do evento | Tipo | Obrigatório | Origem |
| --- | --- | --- | --- |
| `id` | UUID gerado pelo cliente | sim | Issue #6; RNF-07 |
| `connection_id` | UUID; igual ao `{id}` da rota, senão `400` (**Proposta**) | sim | Decidido |
| `sequence` | inteiro ≥ 1, contínuo por conexão (**Proposta**: começa em 1) | sim | Issue #6; RNF-08 |
| `occurred_at` | data-hora calculada a partir do `server_time`, independente do relógio local (RNF-08) | sim | Issue #6 |
| `type` | string, até 80. O catálogo de tipos ainda não foi fechado (Q-10). | sim | Issue #6; DER `tipo_evento` |
| `classification` | `record` ou `alert` | sim | Issue #6; Decidido |
| `blacklist_item` | string, até 150; o item que gerou o alerta | não | Decidido; DER `item_blacklist` |
| `blacklist_version` | inteiro; versão usada na classificação, que a API reaplica (RF-39) | não | Decidido; DER `blacklist_versao` |
| `data` | objeto livre com os dados observados | sim | Issue #6 |
| `hmac` | hex de 64 caracteres; HMAC encadeado cuja forma canônica é da T16 (#12) | sim | Issue #6 |
| `evidence_id` | UUID; só no evento de print | não | Issue #6 |
| `evidence_sha256` | hex de 64 caracteres; só no evento de print | não | Issue #6 |

O “evento de print” é o evento de alerta que disparou a captura (RN-13, RF-36), e cada
captura gera um novo evento (PD-07 do Plano v5.6). O cliente envia o arquivo ao
Serviço de Evidências, que grava o arquivo no MinIO com a chave
`sessoes/{session_id}/{participation_id}/{evidence_id}.jpg`. É a regra
`sessoes/{sessao}/{participante}/{evidencia}.jpg` da Issue #6 com cada segmento explícito
(**Revisão de 01/12**, Q-09): `session_id` e `participation_id` vêm das claims do token
da prova, e `evidence_id` é o do evento de print. A API calcula a mesma chave ao criar a
evidência pendente (T23). A regra aparece na descrição do evento no Swagger.

```json
{
  "events": [
    {
      "id": "0f1e2d3c-4b5a-4968-8776-655443322110",
      "connection_id": "7b1d3c5e-2f4a-4b6c-9d8e-0a1b2c3d4e5f",
      "sequence": 41,
      "occurred_at": "2026-12-03T13:04:58Z",
      "type": "window_focus_changed",
      "classification": "record",
      "blacklist_version": 2,
      "data": { "window_title": "Documento sem título" },
      "hmac": "3f7a9c1e5b2d4f6081a3c5e7f9b1d3f5a7c9e1b3d5f7a9c1e3b5d7f9a1c3e5f7"
    },
    {
      "id": "1a2b3c4d-5e6f-4a7b-8c9d-0e1f2a3b4c5d",
      "connection_id": "7b1d3c5e-2f4a-4b6c-9d8e-0a1b2c3d4e5f",
      "sequence": 42,
      "occurred_at": "2026-12-03T13:05:03Z",
      "type": "process_started",
      "classification": "alert",
      "blacklist_item": "Programa de IA Exemplo",
      "blacklist_version": 2,
      "data": { "name": "iaexemplo.exe", "original_name": "iaexemplo.exe", "path": "C:\\Users\\aluno\\Downloads\\iaexemplo.exe" },
      "hmac": "9b8a7f6e5d4c3b2a19087f6e5d4c3b2a19087f6e5d4c3b2a19087f6e5d4c3b2a",
      "evidence_id": "6c5b4a39-2817-4f06-9e5d-4c3b2a190807",
      "evidence_sha256": "a3f1c9e7b5d3f1a9c7e5b3d1f9a7c5e3b1d9f7a5c3e1b9d7f5a3c1e9b7d5f3a1"
    }
  ]
}
```

Resposta `202` (**Proposta**): `{ "accepted": 2, "received_at": "2026-12-03T13:05:04Z" }`.
O `202` só é devolvido depois que o broker confirma a publicação (Issue #17). Com o
broker fora, a resposta é `503`; com sobrecarga, `429` ou `503`, sempre com
`Retry-After` (Issue #17). Sem `202`, o cliente mantém o lote na fila local (MQ-007,
MQ-010).

### 7.9 Formatos da dashboard e das rotas internas

Os nomes de campos abaixo são **Proposta**, exceto quando a origem diz outra coisa.
Os exemplos completos ficam no Swagger.

| Schema | Campos |
| --- | --- |
| `CatalogItem` | `id`, `name`, `category`, `rules` (RF-07) |
| `Preset` | `id`, `name`, `author_type`, `author` `{ id, name }`, `origin_preset_id` (RN-20), `items`, `created_at`, `updated_at` |
| `PresetItem` | `id` e exatamente um destes: `catalog_item` `{ id, name, category }` ou `free_item` `{ type, value }` (DER-010) |
| `PresetRequest` | `name`; `items[]` com `catalog_item_id` ou `free_item` `{ type: program \| domain_url, value }` |
| `Session` | `id`, `title`, `class_group`, `description`, `deadline`, `preset_id`, `status`, `closure_type`, `blacklist_version`, `teacher` `{ id, name }`, `created_at`, `code_generated_at`, `started_at`, `ended_at` |
| `SessionCreated` | `Session` mais `code`. Só nesta resposta e na troca de código. |
| `SessionCreateRequest` | `deadline` e `preset_id` obrigatórios (Issue #11). `title` e `class_group` obrigatórios (NOT NULL no DER rev. 3). `description` opcional. |
| `SessionUpdateRequest` | `preset_id` |
| `DeadlineUpdateRequest` | `deadline` (futuro; senão `400`) |
| `AccessCode` | `code`, `generated_at` |
| `Participation` | `id`, `session_id`, `participant` `{ id, registration, name }`, `status`, `late_entry`, `notice_accepted_at`, `requested_at`, `verified_by`, `verified_at`, `connections[]` |
| `Connection` | `id`, `computer` `{ id, hostname }`, `os`, `windows_user`, `windows_user_mismatch` (RN-05A), `status`, `joined_at`, `last_seen_at`, `last_sequence`, `swap_authorized_by`, `initial_state` (RF-20) |
| `Event` | `id`, `participation_id`, `connection_id`, `origin`, `sequence` (vazio nos eventos do servidor), `type`, `classification`, `blacklist_item`, `blacklist_version`, `data`, `occurred_at`, `received_at`, `classification_divergence` (RF-39), `evidence` `{ id, status, sha256 }`, `reviewed_at`, `reviewed_by`. Não expõe `hmac`. |
| `ReportRequest` | `type` (`general` ou `individual`) e `participation_id`, obrigatório quando `individual` (DER-011) |
| `Report` | `id`, `session_id`, `participation_id`, `type`, `status`, `requested_by`, `requested_at`, `processing_started_at`, `generated_at`, `pages`, `sha256`, `error`. Não expõe `storage_key`. |
| `AuditEntry` | `id`, `user_id`, `session_id`, `action`, `entity`, `entity_id`, `details`, `occurred_at` (DER `Auditoria`) |
| `JwkSet` | `{ keys: [{ kty, crv, kid, use, alg, x, y }] }`. Exemplo sintético; o algoritmo é da T15. |

Rotas internas (T51; os dados exigidos estão na Issue #16, e a estrutura é
**Proposta**):

- `SessionReportData`:
  - `session`: `{ id, title, class_group, description, teacher { id, name },
    created_at, started_at, ended_at, deadline, closure_type }`.
  - `participants[]`: `{ participant_id, participation_id, registration, name,
    status, late_entry, joined_at, left_at, computers[] { computer_id, hostname,
    connection_id, joined_at, ended_at } }`.
  - `alerts[]`: `{ event_id, participant_id, participation_id, connection_id, origin,
    type, blacklist_item, occurred_at, reviewed_at, reviewed_by, evidence {
    evidence_id, storage_key, sha256, status } }`. A `storage_key` da evidência
    (“alertas com a chave do print”) só aparece nas rotas internas.
- `ParticipantReportData` (rota `.../participations/{participationId}/report-data`, em que
  `participationId` é o `participation_id` da fila e do relatório): `session`, `participant` (mesmo formato do item de
  `participants[]`), `alerts[]` do participante e `timeline[]`. A `timeline` traz
  todos os eventos do participante em ordem: `{ event_id, origin, type,
  classification, blacklist_item, occurred_at, received_at, data, evidence }`.

### 7.10 SSE — `GET /api/v1/sessions/{id}/stream` (T21)

- Tipo de mídia `text/event-stream`, autenticado pelo Bearer. Acessam o professor
  dono e o coordenador (Issue #18).
- **Revisão de 02/12:** o token vai só no header `Authorization`, nunca na URL. Como o
  `EventSource` nativo não envia esse header, a dashboard usa `fetch` (por exemplo,
  `@microsoft/fetch-event-source`). A mesma regra vale para `GET /evidence/{id}/content` e
  `GET /reports/{id}/download`: `<img src>` e `<a href>` não enviam o header, e a dashboard
  mostra o print e o PDF a partir de um blob (`URL.createObjectURL`).
- Cada mensagem tem as linhas `event: <tipo>`, `id: <uuid>` (**Proposta**) e
  `data: <json>`.
- Keep-alive: a linha de comentário `: keep-alive` a cada 15 segundos (Issue #18).
- **Proposta:** os nomes de evento seguem a Issue #18 em português (Q-06).

| `event:` | Quando (Issue #18) | `data` (**Proposta**) |
| --- | --- | --- |
| `participante` | pedido, aprovado, conectado, desconectado, saída voluntária | `{ kind: requested \| approved \| connected \| disconnected \| left, participation_id, connection_id, participant { id, registration, name }, status, occurred_at }` |
| `evento` | evento `record` aceito | `Event` |
| `alerta` | alerta criado ou marcado como analisado | `Event` |
| `sessao` | horário-limite, código, encerrada | `{ kind: deadline_changed \| code_changed \| ended, session_id, status, deadline, occurred_at }`. **Proposta:** a mensagem não leva o código em texto. |
| `relatorio` | mudança de estado | `{ report_id, session_id, participation_id, type, status, occurred_at }` |

Exemplo:

```text
event: alerta
id: 8e7d6c5b-4a39-4281-9f0e-1d2c3b4a5968
data: {"id":"1a2b3c4d-5e6f-4a7b-8c9d-0e1f2a3b4c5d","participation_id":"5a8f0c2e-1b3d-4e5f-8a9b-0c1d2e3f4a5b","connection_id":"7b1d3c5e-2f4a-4b6c-9d8e-0a1b2c3d4e5f","origin":"client","sequence":42,"type":"process_started","classification":"alert","blacklist_item":"Programa de IA Exemplo","blacklist_version":2,"data":{"name":"iaexemplo.exe"},"occurred_at":"2026-12-03T13:05:03Z","received_at":"2026-12-03T13:05:04Z","classification_divergence":false,"evidence":{"id":"6c5b4a39-2817-4f06-9e5d-4c3b2a190807","status":"pending","sha256":"a3f1c9e7b5d3f1a9c7e5b3d1f9a7c5e3b1d9f7a5c3e1b9d7f5a3c1e9b7d5f3a1"}}

: keep-alive

```

O controller de exemplo envia uma mensagem de cada tipo e encerra o stream. O SSE
real, com o `SseEmitter` aberto, é da T21.

### 7.11 Chaves no MinIO

| Objeto | Chave | Origem |
| --- | --- | --- |
| Evidência | `sessoes/{session_id}/{participation_id}/{evidence_id}.jpg` | Issue #6 (`sessoes/{sessao}/{participante}/{evidencia}.jpg`); segmentos explícitos na Revisão de 01/12 (Q-09) |
| Relatório | `relatorios/{sessao}/{relatorio}.pdf` | Proposta |

### 7.12 Filas — conteúdo de `docs/contracts/messaging.md`

Fonte das regras de operação: Plano de Testes v5.6, seção 8 (“filas duráveis,
confirmação de publicação, ack manual após persistência, até três tentativas e DLQ”).
Os payloads são **Decidido**, exceto onde está indicado. Os campos e os exemplos JSON
de cada fila estão em [docs/contracts/messaging.md](../contracts/messaging.md).

| Fila | Publica | Consome | Chave de idempotência | Origem |
| --- | --- | --- | --- | --- |
| `api.eventos.processar` | API, depois de aceitar o lote | API (T20) | `id` do evento e o par (`connection_id`, `sequence`) | Issue #17 |
| `api.evidencias.recebidas` | Serviço de Evidências | API (T23) | `evidence_id` | Issue #15 |
| `api.relatorios.gerar` | API (T27, externalização do Modulith) | Serviço de Relatórios (T48) | `report_id` | Issue #22 |
| `api.relatorios.concluidos` | Serviço de Relatórios | API (T27) | `report_id` e `status` (**Revisão de 02/12**: só com o `report_id`, o `ready` seria descartado como repetição do `processing`) | Issue #22 |

Regras de operação:

- As filas são duráveis e as mensagens persistentes (Fonte oficial).
- O publicador usa confirmação de publicação. Em `api.eventos.processar`, o `202`
  só sai depois da confirmação (Issue #17; MQ-001; MQ-010).
- O consumidor faz ack manual só depois de persistir (Fonte oficial).
- São até três tentativas; depois, a mensagem vai para a DLQ (Issue #17; MQ-009;
  RPT-008).
- **Proposta:** a DLQ de cada fila se chama `<fila>.dlq`. O `content_type` é
  `application/json` e o `message_id` é a chave natural (`evidence_id`, `report_id` ou,
  no lote de eventos, o `id` do primeiro evento). JSON em snake_case e datas em UTC, como na API.
- A topologia (exchanges e bindings) e a forma de contar as tentativas ficam para a
  T20 e para a infraestrutura (T08).

Decisões da revisão de 01/12/2026 sobre as mensagens:

- `api.relatorios.gerar` mantém só `participation_id` no relatório individual (Q-02). A
  primeira revisão acrescentou `participant_id`; a segunda o retirou e trocou a rota
  interna para `participations/{participationId}`, porque o relatório individual pertence
  à participação (DER: `Relatorios.participacao_id`, DER-011).
- `api.relatorios.concluidos` também leva `processing` (Q-03), porque CT-065 e RPT-005
  exigem esse estado. O Serviço de Relatórios publica `failed`, com `error`, quando a
  última das três tentativas falha, antes de a mensagem ir para a DLQ.

Decisão da revisão de 02/12/2026 (Murilo):

- O status do relatório só anda para frente: `pending` → `processing` → `ready` ou
  `failed`. Uma mensagem que o levaria para trás é ignorada. Sem isso, um `processing`
  reentregue depois do `ready` deixaria a dashboard mostrando “gerando” para sempre. A
  regra está em [messaging.md](../contracts/messaging.md) e é aplicada pela T27.

### 7.13 Documento salvo e teste de atualização

- `docs/openapi/openapi.json` guarda o documento gerado em `/v3/api-docs`, com chaves
  ordenadas, indentado e com quebra de linha no fim. O cliente e a dashboard usam
  esse arquivo.
- **Proposta:** um teste `OpenApiDocumentTest` sobe o contexto com os profiles `local`
  e `test`, lê `/v3/api-docs` e compara a árvore JSON com o arquivo. Se forem
  diferentes, ele falha e mostra o comando de regeneração.
- Regeneração (**Proposta**): o teste grava o arquivo quando recebe
  `-Dargos.openapi.update=true`:

  ```bash
  ./mvnw -pl application -am test -Dtest=OpenApiDocumentTest \
    -Dsurefire.failIfNoSpecifiedTests=false -Dargos.openapi.update=true
  ```

- O CI roda o teste dentro de `./mvnw -B clean verify`. Um contrato desatualizado
  quebra o build.

### 7.14 Compatibilidade

- O contrato atual de `/actuator/health` e os testes existentes são preservados.
- Nenhuma dependência Maven entre módulos funcionais é criada, e a matriz de
  `docs/architecture/dependencies.md` não muda.
- `application` passa a hospedar controllers de exemplo temporariamente (Opção A). A
  exceção fica registrada em `docs/architecture/modules.md`.

## 8. Critérios de aceitação

- **CA-01 — Versão compatível:** Dado o POM atualizado, quando o Maven resolver as
  dependências, então `springdoc-openapi-starter-webmvc-ui` 3.2.0 aparece só no
  `application` e o Boot continua 4.1.2.
- **CA-02 — Swagger no profile local:** Dado o profile `local`, quando
  `/swagger-ui/index.html` e `/v3/api-docs` forem requisitados sem credencial, então
  os dois respondem `200`.
- **CA-03 — Sem exposição fora do local:** Dada a configuração base (profile `test`),
  quando `/v3/api-docs` e `/swagger-ui/index.html` forem requisitados, então a
  resposta é `403` e o documento não é devolvido.
- **CA-04 — Rotas de exemplo fechadas:** Dado o profile `local`, quando cada operação
  presente no documento OpenAPI for chamada sem credencial, então a resposta é `403`
  e o corpo não contém o exemplo.
- **CA-05 — Rotas completas:** Dado o documento gerado, quando for comparado com a
  seção 7.6, então as 35 operações existem, com método, status de sucesso, papéis,
  requisito de segurança e erros documentados.
- **CA-06 — Formatos do cliente:** Dado o documento, quando os schemas de heartbeat e
  de evento forem inspecionados, então eles têm os campos da seção 7.8, incluindo
  `evidence_id`, `evidence_sha256` e a regra da chave do MinIO na descrição.
- **CA-07 — ProblemDetail:** Dado o documento, quando as respostas de erro forem
  inspecionadas, então 400, 401, 403, 404, 409, 422, 429 e 503 usam
  `application/problem+json` com exemplo, e 400 e 422 trazem `errors[]`.
- **CA-08 — Esquemas de segurança:** Dado o documento, então `bearer-jwt` e `api-key`
  existem. `/api/v1/internal/**` usa só `api-key`, as demais rotas `/api/v1/**` usam
  só `bearer-jwt`, e o JWKS não exige nenhum.
- **CA-09 — JSON salvo atualizado:** Dado `docs/openapi/openapi.json`, quando o teste
  rodar, então ele passa com o arquivo atual e falha se o arquivo for alterado. A
  regeneração documentada recria o arquivo.
- **CA-10 — Filas descritas:** Dado `docs/contracts/messaging.md`, então ele descreve
  as quatro filas com exemplo JSON e as regras de operação da seção 7.12.
- **CA-11 — Arquitetura preservada:** Dado o código alterado, quando
  `ApplicationModulesTest` rodar, então os seis módulos e a matriz continuam
  verificados, e nenhum módulo foi criado ou renomeado.
- **CA-12 — Qualidade:** Quando `./mvnw clean verify` rodar, então Spotless,
  Checkstyle e todos os testes passam.
- **CA-13 — Escopo:** Dado o diff, então não há regra de negócio, persistência,
  publicação em fila nem liberação de rota além de `/swagger-ui/**` e
  `/v3/api-docs/**` com o springdoc ligado.
- **CA-14 — Revisão do contrato:** Dado o Swagger no profile local, quando Murilo e
  Ayrton revisarem, então a aprovação fica registrada (critério da issue; depende de
  pessoas).

## 9. Estratégia de testes

| ID | Camada/tipo | Cenário | Resultado esperado | Estado |
| --- | --- | --- | --- | --- |
| VT-001 | Build | `./mvnw -pl application -am dependency:tree` | springdoc 3.2.0 e Boot 4.1.2 | PASS |
| VT-002 | API/contrato | `GET /swagger-ui/index.html` e `GET /v3/api-docs` com `local` | `200` | PASS |
| VT-003 | Negativo/segurança | Os mesmos caminhos com `test` | `403` | PASS |
| VT-004 | Negativo/segurança | Todas as operações do documento, sem credencial, com `local` | `403` e sem corpo de exemplo | PASS |
| VT-005 | API/contrato | Comparação entre `/v3/api-docs` e `docs/openapi/openapi.json` | Iguais | PASS |
| VT-006 | API/contrato | Alterar o arquivo salvo e rodar o teste | Falha com instrução de regeneração | PASS |
| VT-007 | API/contrato | Inspeção das 35 operações, dos schemas e dos esquemas de segurança | CA-05 a CA-08 | PASS |
| VT-008 | Regressão | `ArgosApplicationTest` e `PostgreSQLMigrationIntegrationTest` | Verdes | PASS |
| VT-009 | Arquitetura | `ApplicationModulesTest` | Verde, seis módulos | PASS |
| VT-010 | Qualidade | `./mvnw spotless:apply` e `./mvnw clean verify` | BUILD SUCCESS | PASS |
| VT-011 | Revisão | Diff contra o escopo | CA-13 | PASS |
| VT-012 | Revisão humana | Murilo e Ayrton no Swagger local | Aprovado | A EXECUTAR |
| VT-013 | CI | Pipeline do PR para `develop` | Verde | A EXECUTAR |

VT-004 descobre as operações pelo próprio documento gerado. Assim, uma rota nova não
escapa da verificação de `403`. Os casos oficiais de cada rota (seção 5) são
executados pelas tarefas donas, não pela T05.

## 10. Plano de implementação

Etapa 1 — spec:

- [x] Ler `AGENTS.md`, o template, a SPEC-008, `dependencies.md` e as issues.
- [x] Confirmar a versão do springdoc no Maven Central e com `./mvnw`.
- [x] Escrever esta spec em `RASCUNHO` e atualizar o índice.
- [x] Revisão e aprovação do responsável (01/12/2026).
- [x] Revisão de Murilo e Ayrton (Murilo por comentário no PR #31, com as decisões R-01 a R-04; Ayrton aprovou o PR).

Etapa 2 — depois da aprovação:

- [x] Importar o BOM do springdoc no POM pai e adicionar o starter ao `application`.
- [x] Configurar o springdoc: desligado no `application.yml`, ligado no
      `application-local.yml`, versão 3.0.1, chaves ordenadas.
- [x] Criar a cadeia de segurança da documentação, condicionada ao springdoc.
- [x] Criar `OpenApiConfiguration`: info, servidor local, tags, esquemas de
      segurança, schemas e respostas de ProblemDetail.
- [x] Criar DTOs e controllers por área (cliente, dashboard, internas, JWKS).
- [x] Criar os testes VT-002 a VT-006 e gerar `docs/openapi/openapi.json`.
- [x] Criar `docs/contracts/messaging.md` a partir da seção 7.12.
- [x] Atualizar `docs/architecture/modules.md` e o `README.md`.
- [x] Rodar `./mvnw spotless:apply` e `./mvnw clean verify`.
- [x] Preencher a seção 12.

Commits previstos, em Conventional Commits e terminando com `Refs #6`:
`docs(spec)`, `build(deps)`, `feat(api)` (um por grupo de áreas),
`feat(security)`, `test(api)`, `docs(contracts)` e `docs(spec)` com o registro.
Push e PR só com autorização.

## 11. Dependências e decisões pendentes

| Item | Tipo | Efeito | Estado |
| --- | --- | --- | --- |
| PD-03 do repositório (contrato de IAM) | Decisão | Papéis e esquema documentados; issuer, claims e validação são da T07. | PENDENTE |
| PD-05 do repositório (contratos das filas) | Decisão | Esta spec propõe os payloads (seção 7.12). | Proposta em revisão |
| PD-06 do repositório (Serviço de Relatórios) | Decisão | Rotas internas e mensagens propostas; Ayrton revisa. | Proposta em revisão |
| PD-07 do repositório (Serviço de Evidências) | Decisão | Regra da chave e token da prova documentados; o upload fica fora. | PENDENTE |
| PD-04 do Plano v5.6 (divisão da verificação de hash) | Decisão | Define quando a evidência fica `inconsistent`. | PENDENTE |
| PD-06 do Plano v5.6 (entrega e guarda da chave HMAC) | Decisão | O contrato adota uma chave nova a cada entrega (seção 7.8). Ainda falta definir a assinatura depois de um reinício sem rede. | PENDENTE (parcial) |
| Numeração PD duplicada | Documentação | O Plano v5.6 e o `pending-decisions.md` usam os mesmos números (PD-01 em diante). Esta spec sempre qualifica a origem. Unificar quando as fontes forem transcritas. | PENDENTE |
| PD-14 do Plano v5.6 (SUAP/Keycloak indisponível, expiração do token) | Decisão | Semântica de `401` durante a sessão. | PENDENTE |
| PD-05 do Plano v5.6 (sair da sessão) | Decisão | **Decidido em 03/12** (`PT-PD-05`, `0312-Q9`): o participante sai pela rota `POST /participations/{id}/leave`, e a dashboard é avisada pelo evento SSE `participante` com `kind: left`. Os dois entram no contrato por este PR; encerrar a participação e registrar `participant_left` é da T14 e da T21. | DECIDIDO |
| Risco da Opção A | Risco | Depois da T07, uma rota liberada cujo controller ainda seja exemplo devolve dados fictícios. A tarefa dona precisa trocar o exemplo antes de liberar a rota fora do ambiente local. | MITIGADO pela revisão 1.1.0 da SPEC-007: os controllers de exemplo só existem nos profiles `local` e `test`. |
| Fontes oficiais fora de `docs/reference/` | Limitação | A rastreabilidade cita documentos ainda não versionados no repositório. | PENDENTE (conversão adiada) |

Itens do contrato que não estão no planejamento. O planejamento trata os nomes como
proposta a confirmar na publicação do Swagger, então o Swagger é a versão final; estes
itens precisam ser comunicados no PR:

| Item | Interessados |
| --- | --- |
| `GET /presets/{id}` e `DELETE /presets/{id}` (exclusão lógica) | Dashboard |
| `GET /sessions/{id}/events` com filtros | Dashboard |
| `GET /sessions/{id}/reports` | Dashboard |
| `POST /participations/{id}/connections/{connectionId}/authorize` (troca de computador) | Dashboard e cliente |
| `GET /.well-known/jwks.json` | Cliente e Serviço de Evidências |
| Estado `processing` em `api.relatorios.concluidos` | Ayrton (T48) e dashboard |
| Rota interna `participations/{participationId}` no lugar de `participants/{participantId}` | Ayrton (T51 e T48) |
| Chave do print com `participation_id` e claims do token da prova | Serviço de Evidências (T22) e cliente |
| Token só no header em `/stream`, `/evidence/{id}/content` e `/reports/{id}/download`; `fetch` com header e blob (Revisão de 02/12) | Dashboard |
| Status do relatório só anda para frente; chave `report_id` e `status` (Revisão de 02/12) | Ayrton (T48) e T27 |

Questões para os revisores, o que a revisão de 01/12/2026 decidiu e o que a rodada de
03/12 com o Murilo fechou. Nas questões que seguem em aberto (Q-06, Q-08 e Q-11), o
contrato publica a Proposta como padrão, à espera de confirmação formal.

| ID | Pergunta | Quem responde | Situação |
| --- | --- | --- | --- |
| Q-01 | Documento em OpenAPI 3.0.1 (compatível com geradores Rust) ou 3.1? | Murilo | Adotada a 3.0.1; o Murilo confirma. |
| Q-02 | Qual id identifica o participante na rota interna e na mensagem `api.relatorios.gerar`? | Ayrton | Decidido na segunda revisão: o id da participação. A rota passa a `participations/{participationId}` e a mensagem usa `participation_id`; `participant_id` saiu da mensagem. |
| Q-03 | Como o estado `processing` chega à API, se a conclusão só tem `ready` e `failed`? | Ayrton | Decidido: `api.relatorios.concluidos` também leva `processing`. |
| Q-04 | Na troca de computador (T54), o cliente novo chama `POST /enrollments` com o código e recebe uma conexão aguardando a autorização? | Murilo e T54 | **Decidido em 03/12** (`API-Q-04`): sim. Na máquina nova o aluno chama `POST /enrollments` com o código; a API encontra a participação existente e cria uma conexão nova aguardando autorização. O professor autoriza em `POST /participations/{id}/connections/{connectionId}/authorize`, a conexão antiga é encerrada e fica o evento do servidor `computer_switch_authorized`. |
| Q-05 | Código inexistente ou de sessão finalizada: `422` (proposto) ou `404`? | Murilo | **Decidido em 03/12** (`API-Q-05`): `422`, com a mesma mensagem para código inexistente e para sessão finalizada, para não revelar quais códigos existem. |
| Q-06 | Nomes dos eventos SSE em português (Issue #18) ou em inglês (B2)? | Equipe da dashboard | Proposta publicada: português, como na Issue #18. |
| Q-07 | Algoritmo e conteúdo assinado da blacklist; algoritmo do token da prova (`kid` no JWKS). | T15 | **Decidido em 03/12** (`API-Q-07`): ES256 na blacklist e no token da prova, com o `kid` publicado no JWKS; a blacklist é assinada sobre o JSON canônico (RFC 8785) de `{version, items}`. As claims do token estão na seção 7.8. |
| Q-08 | Limite de eventos por lote (proposto: 100). | Murilo | Proposta publicada: 100. |
| Q-09 | `{participante}` na chave do MinIO é o id do usuário ou o `participation_id`? | Murilo, T22 e T23 | Decidido na segunda revisão: `participation_id`, lido das claims do token da prova. |
| Q-10 | Catálogo de valores de `type` dos eventos: quem define e onde fica? | Murilo e T20 | **Decidido em 03/12** (`API-Q-10`): o catálogo fica em `argos-infra/docs/project/contratos/eventos-e-integridade.md`, e `type` novo entra por PR naquele arquivo. A classificação não depende do `type`. |
| Q-11 | Formato de `rules` no catálogo e na blacklist. | T12 e Murilo | Proposta publicada (seção 7.8). |
| Q-12 | O código em texto só aparece em `POST /sessions` e `POST /sessions/{id}/code`, porque é guardado como hash. | Equipe da dashboard | Confirmado. Se o professor perder o código, gera um novo. |

Decisões da revisão do Murilo no PR #31, em 02/12/2026 (registro pedido pelo `AGENTS.md`):

| ID | Decisão | Motivo | Onde foi aplicada |
| --- | --- | --- | --- |
| R-01 | Nas rotas de stream, print e PDF, o token vai só no header `Authorization: Bearer`, nunca na URL. A dashboard usa `fetch` com o header (para o SSE, uma biblioteca como `@microsoft/fetch-event-source`) e mostra print e PDF a partir de um blob (`URL.createObjectURL`). | `EventSource`, `<img src>` e `<a href>` não enviam o header e receberiam 401. Token na URL acabaria em logs e no histórico. | Descrições das três rotas no Swagger; seção 7.10. |
| R-02 | O status do relatório só anda para frente (`pending` → `processing` → `ready` ou `failed`); mensagem que mandaria para trás é ignorada. A chave de idempotência de `api.relatorios.concluidos` é `report_id` e `status`. | Uma reentrega fora de ordem de `processing` depois de `ready` deixaria a dashboard em “gerando” para sempre. Só com `report_id`, o `ready` seria descartado como repetição. | `docs/contracts/messaging.md`; seção 7.12. A T27 aplica no consumo. |
| R-03 | O servidor do documento OpenAPI é relativo (`/`). | O profile local escuta em `127.0.0.1:8080`, e o servidor fixo `http://localhost:8080` é outra origem: o “Try it out” falharia por CORS. | `OpenApiConfiguration`; seção 7.5. |
| R-04 | O PR #31 é integrado com merge commit, sem squash. | O PR #32 (T07) foi construído sobre este branch e passa a apontar para `develop` sem conflito. | Descrição do PR. |

## 12. Registro de implementação e validação

Execução em 01/12/2026, no branch `feat/contrato-api-swagger`, com JDK 21.0.13.1
(Temurin), Maven 3.9.11 pelo wrapper e Docker disponível para o Testcontainers.

| Campo | Registro |
| --- | --- |
| Arquivos criados | `application/src/main/java/br/edu/argos/config/OpenApiConfiguration.java`; 28 classes em `application/src/main/java/br/edu/argos/contract/` (`common` e as 13 áreas); `application/src/test/java/br/edu/argos/contract/OpenApiDocumentTest.java` e `ContractNamingTest.java`; `docs/openapi/openapi.json` (5.889 linhas); `docs/contracts/messaging.md`. |
| Arquivos modificados | `pom.xml`, `application/pom.xml`, `application.yml`, `application-local.yml`, `HttpSecurityConfiguration.java`, `ArgosApplicationTest.java`, `README.md`, `docs/architecture/modules.md`, `docs/specs/README.md` e esta spec. |
| Comandos executados | `./mvnw -B -pl application dependency:tree`; `./mvnw -B spotless:apply`; `./mvnw -B clean verify`; `./mvnw -B -pl application -am test -Dtest=OpenApiDocumentTest -Dsurefire.failIfNoSpecifiedTests=false` com o JSON salvo alterado e depois restaurado; `java -jar application/target/application-0.0.1-SNAPSHOT.jar --spring.profiles.active=local --server.port=8082` com o PostgreSQL do `argos-infra`, seguido de `curl`. |
| Testes executados | `./mvnw -B clean verify`: 33 testes, 0 falhas, 0 erros, 0 ignorados. `ArgosApplicationTest` 16, `ApplicationModulesTest` 2, `ContractNamingTest` 2, `OpenApiDocumentTest` 11 e `PostgreSQLMigrationIntegrationTest` 2. |
| Resultados observados | VT-001: springdoc 3.2.0 (swagger-core 2.2.55, swagger-ui 5.34.0) com Boot 4.1.2. VT-002 a VT-005 e VT-007: verdes no `OpenApiDocumentTest`, com 35 operações, OpenAPI 3.0.1, esquemas `bearer-jwt` e `api-key`, erros 400, 401, 403, 404, 409, 422, 429 e 503 em `application/problem+json` e snake_case em schemas e parâmetros de query. VT-003: o `ArgosApplicationTest` recebe 403 em `/v3/api-docs`, `/v3/api-docs/swagger-config`, `/swagger-ui.html` e `/swagger-ui/index.html` no profile `test`. VT-006: com o título alterado no JSON salvo, o teste falhou com a instrução de regeneração; restaurado, passou. VT-009: `ApplicationModulesTest` verde, com os seis módulos. VT-010: BUILD SUCCESS. Profile `local` real: `/swagger-ui/index.html` 200, `/swagger-ui.html` 302 para o UI, `/v3/api-docs` 200 e igual ao JSON salvo, `GET /api/v1/sessions`, `POST /api/v1/enrollments` e `GET /.well-known/jwks.json` 403, health 200. |
| Evidências disponíveis | Relatórios Surefire em `application/target/surefire-reports/` da execução local; `./mvnw -B clean verify` final de 01/12/2026, depois da segunda revisão (BUILD SUCCESS, 33 testes). |
| Decisões de implementação | snake_case: `@JsonProperty` só nos componentes com mais de uma palavra, porque os demais já são snake_case. O `ContractNamingTest` cobre o Jackson 3, e o `OpenApiDocumentTest`, o documento. Os enums usam constantes em minúsculas, que são os próprios valores do JSON e dos filtros. Os campos ausentes são omitidos por `spring.jackson.default-property-inclusion: non_null` (seção 7.3). O `SseEmitter` é ignorado como tipo de resposta, e as mensagens do stream ficam em `oneOf` com exemplos. A extensão `x-argos-roles` gera a linha “Papéis” da descrição e as respostas 401 e 403. O conteúdo de ProblemDetail é aplicado por um `OpenApiCustomizer`, e os controllers usam só anotações padrão para poderem migrar. |
| Defeitos encontrados | Durante o desenvolvimento: (1) a linha “Papéis” não entrava, porque o swagger-core entrega a extensão como array JSON e não como `List`; (2) o sucesso saía como `*/*`; (3) havia um schema `SseEmitter` órfão; (4) as listas de texto e os mapas livres herdavam exemplo e descrição nos itens; (5) o `ContractNamingTest` lia `@JsonProperty` no componente do record, mas a anotação só é propagada ao campo e ao acessor. Todos corrigidos antes da primeira execução completa. (6) Na conferência final contra a issue, os schemas `Problem`, `ValidationProblem` e `FieldError` não estavam no JSON, e 127 referências ficavam quebradas. O springdoc remove os schemas sem referência antes de rodar os customizers. A correção registra esses schemas no próprio customizer, e o teste `resolvesEveryInternalReference` passou a exigir que toda referência resolva: ele falha no código anterior e passa no corrigido. |
| Segunda revisão (01/12/2026) | Pedida pela revisão do contrato. (a) A chave do print passa a `sessoes/{session_id}/{participation_id}/{evidence_id}.jpg`, e a rota interna individual passa a `participations/{participationId}`; `participant_id` saiu de `api.relatorios.gerar`. (b) As claims do token da prova não estavam definidas na versão 1.0.0. Agora estão na seção 7.8 e no schema `ProofTokenClaims`, publicado por `ProofTokenSchemaCustomizer` e verificado pelo teste `publishesTheProofTokenClaimsUsedByTheEvidenceService`; o token de exemplo carrega essas claims. (c) A seção 11 lista os itens fora do planejamento para a descrição do PR. |
| Revisão do Murilo (02/12/2026) | Decisões R-01 a R-04 da seção 11. Arquivos: `StreamController`, `EvidenceController`, `ReportController` (autenticação no header na descrição), `OpenApiConfiguration` (servidor `/`), `docs/contracts/messaging.md` (status só para frente e chave `report_id` e `status`), `docs/openapi/openapi.json` e esta spec. O `openapi.json` foi regenerado pelo comando do README; conferido com `jq`, mudaram só `servers` e as descrições das três rotas. `./mvnw -B clean verify`: BUILD SUCCESS, 33 testes, 0 falhas. **“Try it out” no navegador**: JAR no profile `local` em `127.0.0.1:8080`, Chromium headless dirigido pelo protocolo de depuração; em `GET /api/v1/catalog`, o Swagger aberto por `http://127.0.0.1:8080` chamou `http://127.0.0.1:8080/api/v1/catalog` e mostrou `403`, e aberto por `http://localhost:8080` chamou `http://localhost:8080/api/v1/catalog` e mostrou `403`. Nenhum “Failed to fetch”. |
| Limitações | CI, revisão de Murilo e Ayrton, revisão do PR e integração estão pendentes. Push e PR não foram autorizados nesta execução. As fontes oficiais citadas ainda não estão transcritas em `docs/reference/`. `docs/reference/architecture.md` ainda diz que não há contratos REST; ele será substituído na transcrição das fontes. Q-04, Q-07 e Q-10 continuam em aberto. |

## 13. Definition of Done

- [x] Escopo implementado sem alterações fora da issue.
- [x] CA-01 a CA-13 atendidos e registrados com evidência.
- [x] Swagger acessível no profile local (critério da issue).
- [x] JSON do OpenAPI salvo em `docs/` (critério da issue).
- [x] Contrato revisado por Murilo e Ayrton (critério da issue).
- [x] Testes e análise estática verdes no CI (`verify` do PR #31).
- [x] Rastreabilidade, documentação e decisões pendentes atualizadas.
- [x] Segurança revisada: nenhuma rota liberada além da documentação no profile local.
- [x] PR revisado por outra pessoa e integrado ao `develop` (PR #31, aprovado por @AyrtonCav).
