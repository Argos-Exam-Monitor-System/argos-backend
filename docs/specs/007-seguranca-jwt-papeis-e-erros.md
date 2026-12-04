# SPEC-007 — Segurança: JWT, papéis e tratamento de erros

## Metadados

| Campo | Valor |
| --- | --- |
| Identificador da spec | 007 |
| Issue | #7 — T07 · Segurança: JWT, papéis e tratamento de erros |
| Link da issue | https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/7 |
| Tarefa | T07 |
| Tipo | Feature (segurança HTTP, identidade e erros) |
| Status | EM REVISÃO (revisão 1.1.0 de 03/12/2026, em PR próprio; a versão 1.0.0 foi concluída no PR #32, merge commit `9e54471`, e a issue #7 foi fechada) |
| Versão da especificação | 1.1.0 (revisão de 03/12/2026: exemplos só em `local` e `test`, `azp` obrigatório e emissor obrigatório fora do `local`). Versão anterior: 1.0.0. |
| Aprovação | Responsável pela issue, em 02/12/2026, com todas as propostas da seção 11 (Q-01 a Q-09) aceitas como estão. |
| Responsável | @Nathan1227n |
| Sprint | Sprint 4 · 01/12 |
| Estimativa | 5 SP |
| Dificuldade | Alta |
| Dependências | #8 (T49), integrada ao `develop`. argos-infra#6 (T02), com o realm integrado ao `develop` do `argos-infra` pelo PR #26. #6 (T05), cujo PR #31 ainda não foi integrado: a T07 trabalha sobre as rotas de exemplo dela. |
| Branch | `feat/seguranca-jwt`, criado de `origin/feat/contrato-api-swagger` (`dae3384`). Depois da integração do PR #31, o branch é rebaseado em `develop`. Nenhum PR antes disso. |
| Branch de destino | `develop` |
| Fontes documentais | Ver tabela abaixo. |

| Fonte | Uso nesta spec | Limitação |
| --- | --- | --- |
| Issue #7 | Escopo, casos oficiais e critério de pronto. | Consultada com `gh issue view 7` em 01/12/2026. |
| [SPEC-006](006-contrato-da-api-no-swagger.md) e `docs/openapi/openapi.json` (`dae3384`) | As 35 operações, os papéis por operação, o formato ProblemDetail e a divisão entre 400, 422 e 409. | A SPEC-006 está EM REVISÃO e o PR #31 não foi integrado. |
| Declaração de Requisitos (01-12) | Atores (seção 3), RF-01, RF-09, RF-43, RF-45, RF-46, RF-48, RF-49, RNF-02, RN-11, RN-12, RN-20 e RN-23. | `.docx` em `docs/reference/`, ainda não transcrito (conversão adiada pelo responsável). |
| Plano de Testes v5.6 | CT-002, CT-067, CT-069, CT-085, CT-091, CT-092, CT-093, CT-111, NFR-02, TRN-11, TRN-12 e o PD-14 do Plano. | A issue cita a versão 5.5; os casos têm os mesmos identificadores na 5.6. Também não transcrito. |
| Estratégia de Testes v5.5, seções 5.3 e 6.3 | Cada endpoint precisa de testes negativos de token ausente, token inválido, token de outro perfil e token de outra conexão ou sessão. | Não transcrita. |
| DER rev. 3 (PNG) | `Usuarios.identity_subject` (único) guarda o `sub`; `Usuarios.matricula` tem até 30 caracteres; `SessoesAvaliacao.professor_id` indica o dono. | O `.dbml` não está no repositório. |
| `argos-infra`, branch `develop` (`42f6401`) | `keycloak/realm-argos.json` e `docs/specs/006-realm-keycloak.md`: realm `argos-dev`, papéis de realm `professor`, `coordenador` e `participante` em `realm_access.roles`, claim `matricula` textual e provisória, Keycloak em `localhost:8081`, coordenador com os dois papéis, nenhum client ou mapper de audience para a API. | — |
| Pedido do responsável em 01/12/2026 | Orientações para esta etapa, marcadas como **Proposta (orientação)**. | Não está na issue nem nos requisitos. |

### Convenção de origem

- **Issue #7**: está escrito na issue.
- **Fonte oficial**: Requisitos, Plano de Testes v5.6, Estratégia v5.5 ou DER rev. 3.
- **SPEC-006**: definido no contrato da T05.
- **Realm**: fato do realm versionado no `argos-infra`.
- **Proposta (orientação)**: pedido pelo responsável ao abrir a T07, mas não está na issue
  nem nos requisitos.
- **Proposta**: proposta desta spec, sem orientação prévia.

- **Revisão de 03/12**: ajuste pedido na revisão da T07 depois da integração do PR #32 (seção 11).

Em 02/12/2026 o responsável aprovou as duas categorias como padrão da T07. A marcação
continua para que a revisão do PR saiba o que não vem da issue nem dos requisitos.

## 1. Contexto

A T05 publicou o contrato v1 com 35 operações. Os controllers devolvem exemplos fixos, e
`HttpSecurityConfiguration` nega todas elas com `403`. A T02 publicou o realm `argos-dev`
no `argos-infra`. Falta a API aceitar o token do Keycloak, aplicar o papel e a propriedade
da sessão em cada rota e responder os erros no formato publicado na SPEC-006.

As regras de acesso vêm dos requisitos:

- O professor acessa somente as sessões sob sua responsabilidade (RN-11; ator 3.1).
- O coordenador possui todas as funções do professor (RN-23; ator 3.3). Ele acompanha em
  modo consulta e consulta eventos, alertas, evidências e relatórios de todas as sessões,
  sem conduzir sessões de outros professores nem alterar registros históricos (RN-11,
  RN-12, RF-49).
- O professor, nas suas sessões, e o coordenador, em qualquer sessão, solicitam relatórios
  (RF-45, RF-46, CT-085).
- O acesso às sessões, registros, evidências e relatórios segue o perfil e as permissões do
  usuário autenticado (RNF-02).

A issue diz que o coordenador “não conduz nenhuma”. Conforme o ator 3.3 e a RN-23, isso vale
para sessões de outros professores: o coordenador conduz as próprias sessões.

## 2. Objetivo

Toda rota `/api/**` passa a exigir um JWT válido do realm. O papel e, nas rotas de sessão, o
dono da sessão decidem o acesso conforme a matriz da seção 7.5. Os erros 400, 401, 403, 404,
409 e 422 saem no ProblemDetail publicado no `openapi.json`. Os outros módulos recebem pelo
contrato `auth :: api` o usuário autenticado e uma porta para informar o dono da sessão de
cada recurso. Nenhuma regra de negócio, dado de sessão ou API key é implementada.

## 3. Escopo

- Configurar o resource server OAuth2 com o emissor do realm `argos-dev`, com descoberta
  preguiçosa (seção 7.2).
- Converter `realm_access.roles` em `ROLE_PROFESSOR`, `ROLE_COORDENADOR` e
  `ROLE_PARTICIPANTE`, com a hierarquia `ROLE_COORDENADOR > ROLE_PROFESSOR` (seção 7.3).
- Expor em `auth :: api` o usuário autenticado (subject, matrícula e papéis) e a porta de
  propriedade da sessão, que falha fechado enquanto nenhum módulo a implementar (seções 7.3
  e 7.6).
- Reorganizar as cadeias de segurança HTTP e aplicar a matriz rota → regra às 35 operações
  (seções 7.4 e 7.5).
- Responder 401 e 403 nos filtros do Spring Security, e 400, 404, 409 e 422 em um
  `@RestControllerAdvice`, todos no ProblemDetail publicado (seção 7.7).
- Garantir `@Valid` em todos os `@RequestBody`, a validação dos parâmetros e completar as
  regras de Bean Validation que faltam (seção 7.8).
- Ajustar os textos do contrato que citam a T07 e regenerar `docs/openapi/openapi.json`
  (seção 7.9).
- Trocar o teste que exige `403` em toda rota por um teste guiado pelos dados do
  `openapi.json` (seção 9).
- Atualizar o README (emissor, variável `KEYCLOAK_ISSUER_URI` e o aviso sobre `localhost` e
  `127.0.0.1`) e os documentos de arquitetura afetados.

## 4. Fora do escopo

- API key das rotas `/api/v1/internal/**` (T51). As rotas continuam negadas.
- `GET /.well-known/jwks.json`, o token da prova e a chave HMAC (T15). A rota continua negada.
- Conferir que a conexão de `POST /connections/{id}/heartbeat` e `POST /connections/{id}/events`
  pertence ao participante do token (T14, T15 e T20).
- Implementar a porta de propriedade com dados reais (T13, T14, T21, T23 e T27).
- Regras de negócio que dependem do usuário além do papel e do dono da sessão: `GET /sessions`
  listar só as próprias (T13), editar preset de outro autor gerar cópia e excluir só o próprio
  (T12), e a participação pertencer à sessão no relatório individual (T27).
- Federação Keycloak–SUAP (T33) e o comportamento definitivo com o Keycloak indisponível ou o
  token expirado durante a prova (PD-14 do Plano v5.6). A T07 só define a resposta da seção 7.7.
- Validação de audience (pendência na seção 11), CORS da dashboard e limite de requisições (429).
- Trocar os controllers de exemplo pelas implementações reais (tarefas donas, SPEC-006).

## 5. Rastreabilidade

| Tipo | Identificadores | Uso nesta spec |
| --- | --- | --- |
| Requisitos funcionais | RF-01, RF-02, RF-09, RF-43, RF-45, RF-46, RF-48, RF-49 | Autenticação obrigatória; presets compartilhados; leitura e relatórios pelo coordenador; histórico das próprias sessões. |
| Requisitos não funcionais | RNF-02 | Acesso conforme perfil e permissões. |
| Regras de negócio | RN-05, RN-11, RN-12, RN-20, RN-23 | Autenticação por perfil; dono × coordenador; presets compartilhados; coordenador com as funções do professor. |
| Casos de teste da issue | CT-002, CT-069, CT-091, CT-092, CT-093, NFR-02, TRN-11, TRN-12 | Seção 9.4. |
| Casos relacionados | CT-067, CT-085, CT-111 | Leitura e relatório pelo coordenador; ficam com as tarefas donas (T28, T27 e T21), mas a regra de acesso é verificada aqui. |
| Estratégia v5.5 | Seções 5.3 e 6.3 | Testes negativos por endpoint: token ausente, inválido, de outro perfil e de outra sessão. O token de outra conexão é da T14/T15. |

## 6. Regras de negócio

| Regra aplicada | Fonte |
| --- | --- |
| Toda rota da API exige autenticação válida; sem ela, `401`. | RF-01, RF-02, RN-05; CT-002 |
| O participante usa só as rotas do cliente; nas rotas da dashboard recebe `403`. | Issue #7; CT-091 |
| O professor acessa somente as próprias sessões e os recursos delas. | RN-11; CT-069; TRN-11 |
| O coordenador lê recursos de qualquer sessão: sessão, participações, eventos, stream, relatórios e evidências. | RN-11; RF-43; RF-49; CT-067; CT-111 |
| O coordenador pede relatório de qualquer sessão. | RF-45; RF-46; CT-085 |
| O coordenador não conduz sessão de outro professor: editar, trocar código, iniciar, encerrar, mudar horário-limite, aprovar, recusar, autorizar troca de computador e marcar alerta. | RN-12; RF-49; CT-092; CT-093; TRN-12 |
| O coordenador mantém as funções do professor, inclusive conduzir as próprias sessões. | RN-23; ator 3.3 |
| Presets são compartilhados entre professores e coordenadores. | RF-09; RN-20 |
| Só o coordenador usa a consulta institucional e a auditoria. | Issue #7; RF-49; RNF-10 |

## 7. Requisitos técnicos

### 7.1 Dependências

| Onde | Dependência | Origem |
| --- | --- | --- |
| `application/pom.xml` | `spring-boot-starter-oauth2-resource-server` (gerenciado pelo Boot 4.1.2; Spring Security 7.1.2). | Proposta (orientação) |
| `application/pom.xml`, escopo `test` | `spring-boot-starter-security-test` (traz `spring-security-test`). | Proposta (orientação) |
| `auth/pom.xml` | `spring-security-oauth2-resource-server` e `spring-security-oauth2-jose`, sem starter e sem versão explícita. | **Proposta**: a conversão do token pertence ao limite `auth` (“identidade autenticada; perfis”, em `docs/architecture/modules.md`). O pacote `auth.security.oidc` já existe vazio para isso. |

`dependencies.md` diz hoje que os módulos funcionais só declaram `spring-modulith-api`. A
exceção do `auth` passa a constar nesse documento. A matriz de dependências entre módulos não
muda.

### 7.2 Validação do token

| Item | Regra | Origem |
| --- | --- | --- |
| Emissor | `spring.security.oauth2.resourceserver.jwt.issuer-uri`. **Revisão de 03/12:** no `application.yml` base é `${KEYCLOAK_ISSUER_URI}`, sem padrão, e a aplicação não sobe sem a variável. O padrão `http://localhost:8081/realms/argos-dev` fica só no `application-local.yml`; o `application-test.yml` usa um endereço inalcançável, porque os testes informam o emissor falso. | Proposta (orientação); Realm; Revisão de 03/12 |
| Descoberta | Preguiçosa: a configuração OIDC e o JWKS só são buscados no primeiro token. A API sobe com o Keycloak fora do ar. Uma falha não fica guardada, e a requisição seguinte tenta de novo. | Proposta (orientação). Conferido no Boot 4.1.2: `issuer-uri` sozinho gera um `SupplierJwtDecoder`. |
| Verificações | Assinatura pelo JWKS do emissor; `iss` igual ao emissor configurado; `exp` e `nbf` com a tolerância padrão de 60 segundos. | Proposta (orientação) |
| `sub` obrigatório | Token sem `sub` é inválido (`401`). O `sub` identifica o usuário e o dono da sessão (`Usuarios.identity_subject`). | **Proposta** |
| `typ` igual a `Bearer` | Recusa o ID token e outros tokens do mesmo realm usados como access token (`401`). Mitiga a falta de audience. | **Proposta** |
| `azp` de um client do ARGOS | **Revisão de 03/12:** só tokens com `azp` igual a `argos-dashboard` ou `argos-client` são aceitos; os demais, inclusive os de outros clients do realm (como `account`), recebem `401`. | Revisão de 03/12 |
| Audience | Não é verificada: o realm não tem client nem mapper de audience para a API (seção 11). O `azp` reduz o risco enquanto isso. | Realm; Proposta (orientação) |
| Emissor e host | O `iss` do Keycloak segue o host usado no login. Um login por `http://127.0.0.1:8081` gera um `iss` diferente de `http://localhost:8081/realms/argos-dev`, e a API responde `401`. O README documenta isso. | Proposta (orientação) |
| Implementação | Um `JwtDecoder` próprio no `auth`: descoberta preguiçosa pelo `issuer-uri`, os validadores acima e a falha de descoberta convertida em erro de autenticação. Sem isso, a falha escapa da cadeia de filtros e vira um `403` enganoso no `/error`. | **Proposta** |

O token nunca é registrado em log, em teste ou em documentação.

### 7.3 Papéis e usuário autenticado

| Item | Regra | Origem |
| --- | --- | --- |
| Papéis aceitos | `realm_access.roles` com `professor`, `coordenador` e `participante`, comparados exatamente, viram `ROLE_PROFESSOR`, `ROLE_COORDENADOR` e `ROLE_PARTICIPANTE`. | Issue #7; Realm |
| Papéis ignorados | Todo o resto de `realm_access.roles` (`default-roles-argos-dev`, `offline_access`, `uma_authorization`...), `resource_access` e `scope`. Não são criadas authorities `SCOPE_*`. Claim ausente ou malformada: nenhuma authority, e o usuário recebe `403` em todas as rotas. | Proposta (orientação) |
| Hierarquia | `ROLE_COORDENADOR > ROLE_PROFESSOR`, por um `RoleHierarchy`. O coordenador tem as funções do professor mesmo que o administrador atribua só o papel `coordenador`. | Proposta (orientação); RN-23 |
| Identidade | O nome da autenticação é o `sub`. | **Proposta** |

O contrato `br.edu.argos.auth.api` recebe tipos Java sem dependência de Spring (**Proposta**
para os nomes; o conteúdo é Proposta (orientação)):

| Tipo | Conteúdo |
| --- | --- |
| `Role` | `PROFESSOR`, `COORDENADOR`, `PARTICIPANTE`, com o nome do papel no Keycloak e a authority. |
| `AuthenticatedUser` | `subject` (o `sub`), `registration` (a claim `matricula`; pode faltar, porque a claim é provisória no realm) e `roles` (papéis efetivos, já com a hierarquia: o coordenador também tem `PROFESSOR`). |
| `CurrentUser` | Porta com `Optional<AuthenticatedUser> get()`, para os casos de uso descobrirem quem chama. O `auth` implementa a partir do contexto do Spring Security. |
| `SessionResource` e `SessionOwnerLookup` | Porta de propriedade (seção 7.6). |

A conversão (`JwtAuthenticationConverter`), o `RoleHierarchy`, o `JwtDecoder` e a
implementação de `CurrentUser` ficam em `br.edu.argos.auth.security.oidc`, que é interno ao
módulo. O `application` só usa `auth :: api` e os beans por tipo (**Proposta**).

### 7.4 Cadeias de segurança HTTP

| Ordem | Cadeia | Caminhos | Autenticação | Autorização | Negação | Origem |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | Documentação | `/v3/api-docs`, `/v3/api-docs/**`, `/swagger-ui.html`, `/swagger-ui/**` | Nenhuma | `GET` liberado; o resto negado. Só existe com o springdoc ligado. | `403`, sem mudança | SPEC-006 |
| 2 | Rotas fechadas | `/api/v1/internal/**`, `/.well-known/**` | Nenhuma. O header `Authorization` é ignorado: o JWT nunca vale nessas rotas. | `denyAll` | `403` em ProblemDetail, com ou sem token | Proposta (orientação): continuam negadas até a T51 e a T15. **Proposta**: `403`, como hoje. O `openapi.json` documenta `401` para chave ausente nas internas; a T51 adota esse `401` junto com a API key. |
| 3 | API | `/api/**` | Bearer JWT (seção 7.2) | Matriz da seção 7.5; qualquer outra rota `/api/**` fica em `denyAll` | `401` e `403` em ProblemDetail; `503` com o Keycloak indisponível | Issue #7; Proposta |
| 4 | Padrão | Todo o resto | Nenhuma | `/actuator/health` e `/actuator/health/**` anônimos; o resto `denyAll` | `403`, sem mudança | SPEC-006 |

Na cadeia 3 (**Proposta**): sessão `STATELESS` e CSRF desligado. A API não usa cookie nem
sessão HTTP, e o token vai no header `Authorization`, que o navegador não envia sozinho. Com o
CSRF ligado, um `POST` sem token receberia `403` do filtro de CSRF antes do `401`. Os headers
de proteção continuam com os padrões do Spring Security.

### 7.5 Matriz rota → regra

Regras (Proposta (orientação), exceto onde a origem da linha diz outra coisa):

| Regra | Quem passa |
| --- | --- |
| `PARTICIPANT` | Papel `participante`. |
| `DASHBOARD` | Papel `professor` (o coordenador passa pela hierarquia). Sem verificação de dono. |
| `SESSION_READ` | Papel `professor` e, além disso, ser dono da sessão do recurso ou ter o papel `coordenador`. |
| `SESSION_CONDUCT` | Papel `professor` e ser dono da sessão do recurso. O coordenador só nas próprias sessões. |
| `COORDINATION` | Papel `coordenador`. |
| `CLOSED` | Ninguém (cadeia 2). |

Nas regras `SESSION_READ` e `SESSION_CONDUCT`, o dono é resolvido pela porta da seção 7.6
a partir do `{id}` da rota. A numeração segue a seção 7.6 da SPEC-006.

| # | Operação | Regra | Recurso do `{id}` | Sucesso do exemplo | Tarefa dona | Origem |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `POST /api/v1/enrollments` | `PARTICIPANT` | — | `201` | T14 | Issue #7; SPEC-006 |
| 2 | `POST /api/v1/connections/{id}/heartbeat` | `PARTICIPANT` | Conexão do participante: T15 | `200` | T15 | Issue #7; SPEC-006 |
| 3 | `POST /api/v1/connections/{id}/events` | `PARTICIPANT` | Conexão do participante: T15 e T20 | `202` | T20 | Issue #7; SPEC-006 |
| 4 | `GET /api/v1/catalog` | `DASHBOARD` | — | `200` | T12 | SPEC-006 |
| 5 | `GET /api/v1/presets` | `DASHBOARD` | — | `200` | T12 | RF-09; RN-20 |
| 6 | `POST /api/v1/presets` | `DASHBOARD` | — | `201` | T12 | RF-09; RN-20 |
| 7 | `GET /api/v1/presets/{id}` | `DASHBOARD` | — | `200` | T12 | RF-09; RN-20 |
| 8 | `PUT /api/v1/presets/{id}` | `DASHBOARD` | — | `200` ou `201` (o exemplo devolve `200`) | T12 | RN-20: editar o de outro autor gera cópia (T12) |
| 9 | `POST /api/v1/presets/{id}/copy` | `DASHBOARD` | — | `201` | T12 | RN-20 |
| 10 | `DELETE /api/v1/presets/{id}` | `DASHBOARD` | — | `204` | T12 | Excluir só o próprio é regra da T12 (SPEC-006, Proposta) |
| 11 | `GET /api/v1/sessions` | `DASHBOARD` | — | `200` | T13 | Listar só as próprias é filtro da T13 (RN-11) |
| 12 | `POST /api/v1/sessions` | `DASHBOARD` | — | `201` | T13 | RF-11; RN-23 |
| 13 | `GET /api/v1/sessions/{id}` | `SESSION_READ` | Sessão | `200` | T13 | RN-11; RF-49 |
| 14 | `PATCH /api/v1/sessions/{id}` | `SESSION_CONDUCT` | Sessão | `200` | T13 | RN-12 |
| 15 | `POST /api/v1/sessions/{id}/code` | `SESSION_CONDUCT` | Sessão | `200` | T13 | CT-092 (trocar código) |
| 16 | `POST /api/v1/sessions/{id}/start` | `SESSION_CONDUCT` | Sessão | `200` | T13 | RF-13; RN-12 |
| 17 | `POST /api/v1/sessions/{id}/end` | `SESSION_CONDUCT` | Sessão | `200` | T13 | CT-092 (encerrar) |
| 18 | `PATCH /api/v1/sessions/{id}/deadline` | `SESSION_CONDUCT` | Sessão | `200` | T13 | CT-092 (horário-limite) |
| 19 | `GET /api/v1/sessions/{id}/participations` | `SESSION_READ` | Sessão | `200` | T14 | RF-49; CT-111 |
| 20 | `POST /api/v1/participations/{id}/approve` | `SESSION_CONDUCT` | Participação | `200` | T14 | CT-092 (aprovar) |
| 21 | `POST /api/v1/participations/{id}/reject` | `SESSION_CONDUCT` | Participação | `200` | T14 | CT-092 (recusar) |
| 22 | `POST /api/v1/participations/{id}/connections/{connectionId}/authorize` | `SESSION_CONDUCT` | Participação | `200` | T54 | CT-092 (troca de computador) |
| 23 | `GET /api/v1/sessions/{id}/events` | `SESSION_READ` | Sessão | `200` | T21 | RF-49; CT-111 |
| 24 | `POST /api/v1/events/{id}/reviewed` | `SESSION_CONDUCT` | Evento | `200` | T21 | RF-44; CT-093 |
| 25 | `GET /api/v1/sessions/{id}/stream` | `SESSION_READ` | Sessão | `200` | T21 | RF-49; CT-111 |
| 26 | `POST /api/v1/sessions/{id}/reports` | `SESSION_READ` | Sessão | `202` | T27 | RF-45; RF-46; CT-085 |
| 27 | `GET /api/v1/sessions/{id}/reports` | `SESSION_READ` | Sessão | `200` | T27 | RF-49 |
| 28 | `GET /api/v1/reports/{id}` | `SESSION_READ` | Relatório | `200` | T27 | RF-49; CT-069 |
| 29 | `GET /api/v1/reports/{id}/download` | `SESSION_READ` | Relatório | `200` | T27 | RF-49; CT-069 |
| 30 | `GET /api/v1/evidence/{id}/content` | `SESSION_READ` | Evidência | `200` | T23 | RF-43; CT-069 |
| 31 | `GET /api/v1/coordination/sessions` | `COORDINATION` | — | `200` | T28 | Issue #7; RF-49 |
| 32 | `GET /api/v1/audit` | `COORDINATION` | — | `200` | T52 | Issue #7; RNF-10 |
| 33 | `GET /api/v1/internal/sessions/{id}/report-data` | `CLOSED` | — | — (`403`) | T51 | Issue #7 (fora do escopo) |
| 34 | `GET /api/v1/internal/sessions/{id}/participations/{participationId}/report-data` | `CLOSED` | — | — (`403`) | T51 | Issue #7 (fora do escopo) |
| 35 | `GET /.well-known/jwks.json` | `CLOSED` | — | — (`403`) | T15 | Issue #7 (fora do escopo) |

Resultado esperado por regra e por quem chama. “2xx” é o status de sucesso documentado da
operação. “Dono” é o professor A, a quem pertencem as sessões de exemplo nos testes.

| Regra | Sem token | Token inválido | Sem papel ARGOS | Participante | Professor A (dono) | Professor B | Coordenador (não dono) | Coordenador dono |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `PARTICIPANT` | 401 | 401 | 403 | 2xx | 403 | 403 | 403 | 403 |
| `DASHBOARD` | 401 | 401 | 403 | 403 | 2xx | 2xx | 2xx | 2xx |
| `SESSION_READ` | 401 | 401 | 403 | 403 | 2xx | 403 | 2xx | 2xx |
| `SESSION_CONDUCT` | 401 | 401 | 403 | 403 | 2xx | 403 | 403 | 2xx |
| `COORDINATION` | 401 | 401 | 403 | 403 | 403 | 403 | 2xx | 2xx |
| `CLOSED` | 403 | 403 | 403 | 403 | 403 | 403 | 403 | 403 |

“Token inválido” cobre assinatura de outra chave, `exp` vencido, outro emissor, token
malformado, token sem `sub` e `typ` diferente de `Bearer`. “Sem papel ARGOS” é um token válido
só com os papéis padrão do Keycloak.

**Proposta**: a matriz fica em uma única tabela no `application` (`br.edu.argos.config`),
usada pela cadeia 3. Uma operação nova sem linha cai em `denyAll`, e o teste da seção 9 falha.

### 7.6 Porta de propriedade da sessão

Origem: Proposta (orientação), salvo indicação.

- `auth :: api` define `SessionResource` (`SESSION`, `PARTICIPATION`, `EVENT`, `REPORT`,
  `EVIDENCE`) e a porta `SessionOwnerLookup`. Cada implementação informa o tipo de recurso que
  resolve e responde, para o id do recurso, o `sub` do professor dono da sessão
  (`Usuarios.identity_subject` do `SessoesAvaliacao.professor_id`), ou vazio quando o recurso
  não existe.
- O módulo dono de cada recurso implementa a porta na própria tarefa: sessão na T13,
  participação na T14, evento na T21, relatório na T27 e evidência na T23.
- Sem implementação para o tipo, a decisão é `403` para todos, inclusive o coordenador (falha
  fechado). É o estado em produção até a T13. Duas implementações para o mesmo tipo impedem a
  aplicação de subir (**Proposta**).
- `{id}` que não é UUID: `403` (**Proposta**: sem dono resolvido, nega).
- Recurso inexistente (a porta responde vazio): a requisição segue para o handler, que responde
  `404` pela tarefa dona (**Proposta**). Assim o `404` documentado no contrato continua
  alcançável, e nenhum dado é exposto, porque o recurso não existe.
- A porta é chamada depois da verificação de papel. O participante e o usuário sem papel não
  chegam a consultá-la.
- **Proposta**: a decisão fica em um `AuthorizationManager` do `application`, que lê o `{id}`
  das variáveis do `PathPatternRequestMatcher` e o nome e as authorities da autenticação.

Matriz de dependências: `sessions`, `participation` e `evidence` podem usar `auth :: api`.
`events` não pode (só `sessions :: api` e `participation :: api`), e o módulo `reports` ainda
não existe. A seção 11 registra a pendência para a T21 e a T27.

Nos testes, uma implementação falsa atribui ao professor A os recursos de exemplo da T05:
sessão `9d8c7b6a-…`, participação `5a8f0c2e-…`, evento `1a2b3c4d-…`, relatório `4e3d2c1b-…` e
evidência `6c5b4a39-…` (`ExampleValues`).

### 7.7 Erros em ProblemDetail

O formato é o da SPEC-006, seção 7.7, e dos exemplos do `openapi.json`: `application/problem+json`
com `type`, `title`, `status`, `detail` e `instance`. Em `400` e `422` entra `errors`. `type`,
`title` e o `detail` padrão saem de uma única tabela, usada tanto em tempo de execução quanto
pelo `OpenApiConfiguration` (**Proposta**: hoje a tabela está só no `OpenApiConfiguration`).
`instance` é o caminho da requisição, sem a query.

| Status | Quem produz | `type` | `title` | `detail` | Extras | Origem |
| --- | --- | --- | --- | --- | --- | --- |
| 400 | Advice | `urn:argos:problem:validation-error` | Requisição inválida | Um ou mais campos são inválidos. Para corpo ausente ou JSON ilegível: “O corpo da requisição está ausente ou não é um JSON válido.” | `errors` sempre presente, vazio quando nenhum campo é identificável | SPEC-006; detail do corpo e `errors` vazio: **Proposta** |
| 401 | `AuthenticationEntryPoint` da cadeia 3 | `urn:argos:problem:unauthorized` | Não autenticado | Credencial ausente, inválida ou expirada. | `WWW-Authenticate: Bearer` sem token; `Bearer error="invalid_token"` com token inválido (RFC 6750), sem `error_description` | SPEC-006; header: Proposta (orientação); valores: **Proposta** |
| 403 | `AccessDeniedHandler` das cadeias 2 e 3; advice para `AccessDeniedException` lançada em controller | `urn:argos:problem:forbidden` | Acesso negado | O papel ou a propriedade do recurso não permite esta operação. | — | SPEC-006; Proposta (orientação) |
| 404 | Advice | `urn:argos:problem:not-found` | Recurso não encontrado | O recurso não existe ou não está visível para o usuário. | — | SPEC-006 |
| 409 | Advice | `urn:argos:problem:conflict` | Conflito de estado | A operação conflita com o estado atual do recurso. | — | SPEC-006 |
| 422 | Advice | `urn:argos:problem:unprocessable` | Requisição não processável | Os dados são válidos, mas não podem ser aplicados. | `errors` sempre presente | SPEC-006 |
| 503 | Falha ao obter a configuração ou as chaves do Keycloak | `urn:argos:problem:service-unavailable` | Serviço indisponível | Não foi possível validar a credencial agora. Tente novamente. | Sem `WWW-Authenticate` | **Proposta** (PD-14 do Plano v5.6 segue aberto) |
| 500 | Advice, para exceção não tratada | `urn:argos:problem:internal-error` | Erro interno | Erro inesperado. Tente novamente mais tarde. | Sem stack trace, sem mensagem da exceção; registro em log sem token | **Proposta** |

- Divisão entre 400, 422 e 409: a da SPEC-006, seção 7.7. Nesta tarefa só o `400` tem origem
  real (validação e leitura da requisição). `404`, `409` e `422` ficam prontos para as tarefas
  donas.
- **Proposta** de convenção para as tarefas donas: a camada `http` de cada módulo traduz as
  exceções de domínio em `ErrorResponseException` (ou `ResponseStatusException`) com o status
  do contrato. Um `detail` próprio e a propriedade `errors` informados na exceção são
  preservados. O advice completa `type`, `title` e `instance`. Assim nenhum módulo depende do
  `application`.
- Causas do `400` no advice: `MethodArgumentNotValidException`,
  `HandlerMethodValidationException`, `HttpMessageNotReadableException`,
  `MethodArgumentTypeMismatchException` (UUID ou enum inválido em rota ou query) e
  `MissingServletRequestParameterException`.
- `errors[].field` (**Proposta**): o caminho no JSON com os nomes publicados, em snake_case,
  por exemplo `title`, `initial_state.programs[0].name` e `events[0].connection_id`. Para
  parâmetros, o nome do parâmetro (`size`, `status`, `id`). Nas regras entre campos, o campo a
  corrigir (`participation_id` no relatório individual; `items[0]` no item de preset).
- `errors[].message` em português, independente do `Accept-Language` (**Proposta**: locale
  fixo `pt_BR` para as mensagens do Bean Validation; sem isso, o idioma depende da JVM).
- Outros status gerados pelo Spring MVC (405, 406, 413 e 415) mantêm o status e o formato
  ProblemDetail, com `type` `about:blank` e o `title` padrão do Spring, mais `instance`
  (**Proposta**).

### 7.8 Bean Validation

Situação no `dae3384`: os nove `@RequestBody` já têm `@Valid`, e `page` e `size` têm `@Min` e
`@Max`. O Spring MVC 7 valida esses parâmetros sem `@Validated` na classe (validação de método
nativa), e o advice trata a exceção resultante.

| Item | Mudança | Origem |
| --- | --- | --- |
| Verificação permanente | Um teste confere, por reflexão, que todo `@RequestBody` dos controllers tem `@Valid`. | **Proposta** |
| `PresetItemRequest` | Exatamente um de `catalog_item_id` e `free_item`; senão `400`. | SPEC-006, seção 7.9 e descrição do schema (“exatamente um”); DER-010 |
| `ReportRequest` | A regra existente (`participation_id` no relatório individual) passa a apontar o campo `participation_id` em `errors`. | SPEC-006; DER-011 |
| `ClientEvent` | `evidence_id` e `evidence_sha256` vêm juntos ou não vêm; senão `400`. | **Proposta**: a SPEC-006 diz que os dois só existem no evento de print. |
| Filtro `class_group` de `GET /coordination/sessions` | `@Size(max = 100)`, o mesmo limite do campo. | **Proposta** |

As novas regras de método usam `@Schema(hidden = true)`, como a regra existente de
`ReportRequest`, para não mudarem o `openapi.json`. `connection_id` igual ao `{id}` da rota é
regra da T20 (SPEC-006). Nenhum limite é criado sem fonte: `description` é `text` no DER.

### 7.9 Mudanças no contrato publicado

O `openapi.json` é regenerado pelo comando do README. Mudanças previstas (**Proposta**):

1. `info.description`: troca “todas as rotas respondem 403 até a T07” pelo comportamento
   real: JWT obrigatório, papel e dono da sessão por rota, rotas internas e JWKS ainda
   fechadas.
2. Descrição do esquema `bearer-jwt`: troca “Validação: T07” pelo emissor, pela origem dos
   papéis (`realm_access.roles`), pela hierarquia e pelo `503` com o Keycloak indisponível.
3. Respostas `401` das operações com `bearer-jwt`: documentam o header `WWW-Authenticate`.

Caminhos, schemas, papéis (`x-argos-roles`) e exemplos de erro não mudam. A explicação vai no
registro da seção 12 e na mensagem do commit.

### 7.10 Arquitetura e compatibilidade

- A matriz de `docs/architecture/dependencies.md` não muda. `application` usa `auth :: api`.
- `docs/architecture/dependencies.md` e `modules.md` registram as bibliotecas de segurança no
  `auth` e o que o `auth` passa a oferecer.
- `ApplicationModulesTest` continua verde, com os seis módulos.
- O `ArgosApplicationTest` muda onde a política muda: há mais de uma `SecurityFilterChain`, e
  `/api/**` sem token passa de `403` para `401`. O health, a documentação no profile `test` e
  o `403` dos caminhos fora de `/api/**` continuam iguais.
- Nenhuma migration, entidade ou dado pessoal real.

## 8. Critérios de aceitação

- **CA-01 — Sobe sem Keycloak:** Dado um emissor inacessível, quando a aplicação iniciar, então
  ela sobe e `/actuator/health` responde `200`.
- **CA-02 — Token validado:** Dado um token com assinatura de outra chave, vencido, de outro
  emissor, malformado, sem `sub` ou com `typ` diferente de `Bearer`, quando qualquer rota com
  `bearer-jwt` for chamada, então a resposta é `401` com `WWW-Authenticate` e o ProblemDetail
  `unauthorized`.
- **CA-03 — Sem token:** Dada qualquer rota com `bearer-jwt`, quando chamada sem token, então
  `401` com `WWW-Authenticate: Bearer` (CT-002).
- **CA-04 — Papéis:** Dado um token com papéis extras do Keycloak, quando convertido, então só
  `ROLE_PROFESSOR`, `ROLE_COORDENADOR` e `ROLE_PARTICIPANTE` aparecem, e o coordenador tem
  também `PROFESSOR` pela hierarquia.
- **CA-05 — Matriz completa:** Dadas as operações do `openapi.json`, quando o teste rodar, então
  cada uma tem uma regra da seção 7.5 e cumpre a tabela de resultado por regra; uma operação sem
  regra faz o teste falhar.
- **CA-06 — Participante fora da dashboard:** Dado um token de participante, quando chamar
  qualquer rota de outra regra, então `403` sem dados do exemplo (CT-091).
- **CA-07 — Professor em sessão alheia:** Dado o professor B, quando ler ou conduzir recurso da
  sessão do professor A, então `403` (CT-069).
- **CA-08 — Coordenador:** Dado o coordenador, quando ler recurso da sessão de A, então sucesso;
  quando conduzir ou marcar alerta, então `403` (CT-092, CT-093, TRN-11, TRN-12); quando
  conduzir a própria sessão, então sucesso (RN-23).
- **CA-09 — Falha fechado:** Dado nenhum `SessionOwnerLookup` registrado, quando qualquer usuário,
  inclusive o coordenador, chamar uma rota `SESSION_READ` ou `SESSION_CONDUCT`, então `403`.
- **CA-10 — Rotas fechadas:** Dadas as rotas internas e o JWKS, quando chamadas sem token ou com
  token válido de qualquer papel, então `403`, sem corpo de exemplo.
- **CA-11 — Usuário autenticado:** Dado um token válido, quando `CurrentUser` for consultado,
  então devolve o `sub`, a `matricula` e os papéis efetivos.
- **CA-12 — Erros no formato publicado:** Dadas as respostas 400, 401, 403, 404, 409 e 422,
  então o tipo de mídia é `application/problem+json` e `type`, `title` e `status` são iguais aos
  exemplos do `openapi.json`; em 401 e 403 o `detail` também; 400 e 422 trazem `errors` com
  `field` em snake_case.
- **CA-13 — Keycloak indisponível:** Dado um emissor inacessível, quando chegar um token, então
  `503` em ProblemDetail, sem stack trace; quando o emissor voltar, o token seguinte é validado.
- **CA-14 — Contrato:** O `openapi.json` regenerado tem só as mudanças da seção 7.9, e o
  `OpenApiDocumentTest` passa.
- **CA-15 — Qualidade e arquitetura:** `./mvnw clean verify` passa com Spotless, Checkstyle,
  `ApplicationModulesTest` e todos os testes.

## 9. Estratégia de testes

Nenhum teste depende de Keycloak (Proposta (orientação)). **Proposta**: um emissor OIDC falso,
feito com o `HttpServer` do JDK em `127.0.0.1` e porta aleatória, publica a configuração OIDC e
o JWKS de uma chave RSA gerada no teste. A API usa o `JwtDecoder` de produção, apontado para
esse emissor. Os tokens são assinados com Nimbus, com dados sintéticos.

### 9.1 Testes

| ID | Classe (proposta) | Cenário | Estado |
| --- | --- | --- | --- |
| VT-001 | `ApiAuthorizationMatrixTest` | Lê `docs/openapi/openapi.json`, exige que o conjunto de operações seja igual ao da tabela do teste (cópia independente da seção 7.5) e aplica a tabela de resultado por regra a cada operação: sem token, os seis tokens inválidos, sem papel ARGOS, participante, professor A, professor B, coordenador e coordenador dono. Com a porta falsa da seção 7.6. | PASS |
| VT-002 | idem | Nas respostas negadas: ProblemDetail igual ao exemplo do `openapi.json` (`type`, `title`, `status`, `detail`), `WWW-Authenticate` só no `401` da cadeia 3, e nenhum id de exemplo no corpo. Nas permitidas: o status de sucesso documentado. | PASS |
| VT-003 | `SessionOwnershipFailClosedTest` | Sem `SessionOwnerLookup`: as 18 operações `SESSION_READ` e `SESSION_CONDUCT` dão `403` para professor A e coordenador. | PASS |
| VT-004 | `IdentityProviderUnavailableTest` | Emissor inacessível: o contexto sobe, o health responde `200`, um token recebe `503`. Emissor de volta: `2xx`. | PASS |
| VT-005 | `CurrentUserTest` | `sub`, `matricula`, papéis efetivos, papéis ignorados, claim ausente ou malformada. | PASS |
| VT-006 | `ApiErrorHandlingTest` | `400` por Bean Validation no corpo (caminhos `errors[].field` aninhados e em lista), JSON ilegível, UUID inválido na rota, enum inválido e `size=500` na query, regras novas da seção 7.8. `404`, `409`, `422` e `500` por um controller que existe só no teste. Todos comparados com os exemplos do `openapi.json`. | PASS |
| VT-007 | `ContractValidationTest` | Todo `@RequestBody` dos controllers tem `@Valid`. | PASS |
| VT-008 | `OpenApiDocumentTest` | Sem o teste de `403` em toda rota; o resto continua, inclusive a comparação com o JSON salvo. | PASS |
| VT-009 | `ArgosApplicationTest` | Ajustado à seção 7.10. | PASS |
| VT-010 | `ApplicationModulesTest`, `ContractNamingTest`, `PostgreSQLMigrationIntegrationTest` | Regressão. | PASS |
| VT-011 | Build | `./mvnw spotless:apply` e `./mvnw clean verify`. | PASS |
| VT-013 | `SecurityTestJwtTest` | Pedido na seção “Como testar” da issue: `jwt()` do `spring-security-test` com cada papel, authorities do conversor de produção, 17 combinações dos casos da issue. | PASS |
| VT-012 | Manual, opcional | Profile `local` com o Keycloak do `argos-infra`: token da dashboard em `GET /api/v1/catalog`. Sem registrar o token. | PASS parcial: descoberta e JWKS do Keycloak real conferidos (seção 12). O login da dashboard não foi feito. |

### 9.2 Usuários dos testes

Todos sintéticos. O professor A usa o `sub` `3c2b1a09-…` (`ExampleValues.TEACHER_ID`), dono das
sessões de exemplo. O professor B, o coordenador e o participante têm outros UUIDs. O
coordenador dos testes recebe só o papel `coordenador`, para provar a hierarquia. O
“coordenador dono” é um token com o `sub` de A e o papel `coordenador`. As matrículas seguem o
padrão fictício do realm (`9000000x`).

### 9.3 Corpos de requisição

As nove operações com corpo recebem, nos cenários permitidos, corpos válidos e sintéticos
escritos no teste, com datas futuras (por exemplo `2099-12-03T15:00:00Z`) por causa do
`@Future`. Os cenários negados usam o mesmo corpo, para que a negação não dependa da validação.

### 9.4 Casos oficiais

| Caso | Verificação nesta tarefa | Estado previsto |
| --- | --- | --- |
| CT-002 | Sem token e token inválido nas rotas da dashboard: `401`. | PASS |
| CT-069 | Professor B em sessão, relatório e evidência de A: `403`. | PASS — regra verificada com dono falso; completo na T13/T14/T21 |
| CT-091 | Participante em todas as rotas da dashboard: `403`, sem dados. | PASS |
| CT-092 | Coordenador em aprovar, recusar, autorizar troca, trocar código, alterar horário-limite e encerrar sessão de A: `403`. | PASS — regra verificada com dono falso; completo na T13/T14/T21 |
| CT-093 | Coordenador marca alerta da sessão de A: `403`. “Alerta inalterado” depende da T21. | PASS — regra verificada com dono falso; completo na T13/T14/T21 |
| NFR-02 | Toda operação nega o papel errado. | PASS |
| TRN-11 | Professor B negado; coordenador lê a sessão de A. | PASS (com dono falso) |
| TRN-12 | Coordenador negado em todas as operações de condução da sessão de A. | PASS (com dono falso; “registros inalterados” depende das tarefas donas) |

## 10. Plano de implementação

Etapa 1 — spec:

- [x] Ler `AGENTS.md`, a issue #7, a SPEC-006, o `openapi.json`, `HttpSecurityConfiguration`,
      `OpenApiConfiguration`, o `OpenApiDocumentTest`, os requisitos, o Plano v5.6, a
      Estratégia v5.5, o DER e o realm do `argos-infra`.
- [x] Conferir no Boot 4.1.2 que `issuer-uri` gera um decoder preguiçoso.
- [x] Escrever esta spec em `RASCUNHO` e atualizar o índice.
- [x] Revisão e aprovação do responsável (02/12/2026, Q-01 a Q-09 aceitas).

Etapa 2 — depois da aprovação:

- [x] Dependências (seção 7.1) e `issuer-uri` no `application.yml`.
- [x] `auth :: api`: `Role`, `AuthenticatedUser`, `CurrentUser`, `SessionResource`,
      `SessionOwnerLookup`.
- [x] `auth.security.oidc`: decoder, conversor, hierarquia e `CurrentUser`.
- [x] Tabela de problemas compartilhada, `AuthenticationEntryPoint`, `AccessDeniedHandler`,
      falha do emissor (`503`) e advice.
- [x] Cadeias 2 e 3, matriz e `AuthorizationManager` de propriedade.
- [x] Bean Validation da seção 7.8 e locale das mensagens.
- [x] Testes da seção 9; remover o teste de `403` em toda rota; ajustar o
      `ArgosApplicationTest`.
- [x] Textos do contrato (seção 7.9) e regeneração do `openapi.json`.
- [x] README, `dependencies.md`, `modules.md` e PD-03 em `pending-decisions.md`.
- [x] `./mvnw spotless:apply` e `./mvnw clean verify`.
- [x] Seção 12 com os resultados reais.

Commits pequenos em Conventional Commits, terminando com `Refs #7`, por caminho explícito (há
arquivos de `docs/reference/` preparados no índice que não pertencem a esta tarefa). Push só
com autorização.

## 11. Dependências e decisões pendentes

| Item | Tipo | Efeito | Estado |
| --- | --- | --- | --- |
| PR #31 (T05) | Dependência | Base deste branch. Depois da integração, rebase em `develop`. | PENDENTE |
| PD-03 do repositório (contrato de IAM) | Decisão | Esta spec propõe emissor, claims, papéis e respostas. A federação SUAP continua na T33. | PENDENTE (parcial) |
| Audience | Decisão | O realm não tem client nem mapper de audience para a API. Proposta para o `argos-infra`: um mapper de audience `argos-api` nos clients `argos-dashboard` e `argos-client`; a API passa a exigir esse valor em `spring.security.oauth2.resourceserver.jwt.audiences`. Até lá, `typ`, `azp` (revisão de 03/12) e emissor mitigam. | PENDENTE |
| PD-14 do Plano v5.6 (Keycloak/SUAP indisponível, expiração) | Decisão | A T07 responde `503` quando não consegue as chaves. As chaves ficam em cache; o comportamento durante a prova (CT-098, CT-099) é da decisão. | PENDENTE |
| `events → auth :: api` | Arquitetura | A matriz não permite que o `events` implemente a porta. A T21 escolhe entre um adaptador no `application`, que usa `events :: api`, e ampliar a matriz com ADR. | PENDENTE |
| Módulo `reports` | Arquitetura | Criado pela T51, com dependências ainda não definidas; precisa de `auth :: api` para a porta do relatório (T27). | PENDENTE |
| Conexão do participante | Dependência | Heartbeat e lote de eventos aceitam qualquer participante até a T14/T15 verificarem a conexão. | PENDENTE (T14, T15) |
| Risco da Opção A | Risco | Na versão 1.0.0, as rotas `PARTICIPANT`, `DASHBOARD` e `COORDINATION` devolviam os exemplos a usuários autenticados em qualquer profile. **Revisão de 03/12:** os controllers de exemplo têm `@ExampleContract` (`@Profile({"local", "test"})`); fora desses profiles não existem, e a rota não implementada responde `404`. As rotas de sessão continuam em `403` até a porta existir. A tarefa dona remove a anotação ao trocar o exemplo pela regra real. | MITIGADO |
| CORS da dashboard | Dependência | Sem CORS, o navegador da dashboard em `localhost:5173` não chama a API (o preflight `OPTIONS` recebe `401`). Fora do escopo da issue. | PENDENTE (tarefa a definir) |
| Claim `matricula` | Dependência | Provisória no realm; `AuthenticatedUser` aceita a ausência. | PENDENTE (argos-infra) |
| Emissor fora do ambiente local | Dependência | O `iss` depende do hostname do Keycloak; produção define `KEYCLOAK_ISSUER_URI` e o hostname (T50). Desde a revisão de 03/12, a variável é obrigatória fora do `local`. | PENDENTE |
| Fontes oficiais não transcritas | Limitação | A rastreabilidade cita `.docx` que ainda não estão em Markdown. | PENDENTE (conversão adiada) |

Propostas decididas na aprovação de 02/12/2026 (todas aceitas como estão):

| ID | Proposta | Alternativa |
| --- | --- | --- |
| Q-01 | Rotas internas e JWKS: `403` com ou sem token, sem ler o JWT (seção 7.4). | `401` nas internas, como o `openapi.json` já documenta para chave ausente. |
| Q-02 | Keycloak indisponível: `503` (seção 7.7). | `401`. O padrão do Spring vira um `403` enganoso pelo `/error`. |
| Q-03 | Decoder, conversor, hierarquia e `CurrentUser` no módulo `auth`, que passa a depender de bibliotecas do Spring Security (seção 7.1). | Tudo no `application`; o `auth` só com tipos em `api`. |
| Q-04 | Recurso inexistente segue para o handler e recebe `404` (seção 7.6). | `403` também para recurso inexistente. O `404` documentado deixa de ocorrer nessas rotas. |
| Q-05 | `/api/**` sem sessão HTTP e sem CSRF (seção 7.4). | Manter o CSRF; `POST` sem token responde `403` em vez de `401`. |
| Q-06 | Validar `sub` presente e `typ = Bearer` (seção 7.2). | Só emissor, assinatura e validade. |
| Q-07 | `500` em ProblemDetail e mensagens de validação sempre em `pt_BR` (seção 7.7). | Comportamento padrão do Spring. |
| Q-08 | Documentar `WWW-Authenticate` nas respostas `401` do `openapi.json` (seção 7.9). | Só ajustar os textos. |
| Q-09 | Regras novas de Bean Validation: item de preset com exatamente um alvo; `evidence_id` e `evidence_sha256` juntos; `class_group` até 100 (seção 7.8). | Só a do preset, que está na SPEC-006. |

## 12. Registro de implementação e validação

Execução em 02/12/2026, no branch `feat/seguranca-jwt` (base `dae3384`), com JDK 21.0.13.1,
Maven 3.9.11 pelo wrapper e Docker 29.10.1 para o Testcontainers.

| Campo | Registro |
| --- | --- |
| Arquivos criados | `auth/.../auth/api/`: `Role`, `AuthenticatedUser`, `CurrentUser`, `SessionResource`, `SessionOwnerLookup`. `auth/.../auth/security/oidc/`: `KeycloakSecurityConfiguration`, `IssuerJwtDecoder`, `RealmRolesConverter`, `SecurityContextCurrentUser` (o `.gitkeep` saiu). `application/.../config/`: `ApiProblem`, `ApiExceptionHandler`, `ProblemResponses`, `ApiAccessRules`, `SessionAccess`. `application/.../contract/common/`: `CrossFieldRules`, `CrossFieldValid`. Testes: `security/ApiAuthorizationMatrixTest`, `SessionOwnershipFailClosedTest`, `IdentityProviderUnavailableTest`, `CurrentUserTest`; `config/ApiErrorHandlingTest`, `SessionAccessTest`; `contract/ContractValidationTest`; `support/FakeIssuer`, `ApiHttpTest`, `TestUsers`, `ExampleSessionOwners`, `ExampleRequests`. |
| Arquivos modificados | `auth/pom.xml`, `application/pom.xml`, `application.yml`, `HttpSecurityConfiguration`, `OpenApiConfiguration`, `ReportDtos`, `PresetDtos`, `ConnectionDtos`, `CoordinationController`, `ArgosApplicationTest`, `OpenApiDocumentTest`, `docs/openapi/openapi.json`, `README.md`, `docs/architecture/dependencies.md`, `docs/architecture/modules.md`, `docs/reference/pending-decisions.md` (PD-03), `docs/specs/README.md` e esta spec. |
| Comandos executados | `./mvnw -B spotless:apply`; `./mvnw -B -pl application -am test -Dtest=OpenApiDocumentTest -Dsurefire.failIfNoSpecifiedTests=false -Dargos.openapi.update=true` (regeneração); `./mvnw -B -pl application -am test`; `./mvnw -B clean verify`; teste de mutação descrito abaixo; `java -jar application/target/application-0.0.1-SNAPSHOT.jar --spring.profiles.active=local --server.port=8082` com o PostgreSQL e o Keycloak do `argos-infra`, seguido de `curl`. |
| Testes executados | `./mvnw -B clean verify`: BUILD SUCCESS, 568 testes, 0 falhas, 0 erros, 0 ignorados; 0 violações de Checkstyle (a primeira execução, antes do `SecurityTestJwtTest`, teve 551). `ApiAuthorizationMatrixTest` 461 (35 operações × 13 chamadores, mais 6), `SessionOwnershipFailClosedTest` 37, `SecurityTestJwtTest` 17, `ArgosApplicationTest` 17, `ApiErrorHandlingTest` 10, `OpenApiDocumentTest` 10, `CurrentUserTest` 6, `ApplicationModulesTest` 2, `ContractNamingTest` 2, `ContractValidationTest` 2, `PostgreSQLMigrationIntegrationTest` 2, `IdentityProviderUnavailableTest` 1 e `SessionAccessTest` 1. |
| Resultados observados | VT-001 e VT-002: todas as 35 operações do `openapi.json` têm regra e cumprem a tabela da seção 7.5, com o ProblemDetail igual ao exemplo publicado e `WWW-Authenticate` só no `401`. VT-003: sem porta, as 18 rotas de sessão dão `403` ao professor A e ao coordenador. VT-004: com o emissor parado, health `200` e token `503`; com o emissor de volta, `200`. VT-005 a VT-007: verdes. VT-008 a VT-011: verdes. **Mutação**: com `POST /sessions/{id}/end` trocado de `SESSION_CONDUCT` para `SESSION_READ` em `ApiAccessRules`, o `ApiAuthorizationMatrixTest` falhou (1 falha: coordenador encerrando sessão de A); restaurado, passou. **VT-012 parcial**, com o JAR no profile `local` e o Keycloak real: health `200`; `GET /api/v1/catalog` sem token `401` com `WWW-Authenticate: Bearer` e o ProblemDetail publicado; token forjado com o emissor real `401` com `Bearer error="invalid_token"`, o que mostra que a descoberta e o JWKS do Keycloak funcionaram (a falha delas daria `503`); rotas internas e JWKS `403`; `/v3/api-docs` igual ao JSON salvo; nenhum token no log. |
| Mudanças no `openapi.json` | Regenerado pelo comando do README. Mudaram só: `info.description` (comportamento da T07 no lugar de “todas as rotas respondem 403”); a descrição do esquema `bearer-jwt`; o header `WWW-Authenticate` nas 32 respostas `401` das operações com `bearer-jwt`; e `maxLength: 100` (com `minLength: 0`, gerado pelo `@Size`) no parâmetro `class_group` de `GET /coordination/sessions`, consequência da Q-09. Conferido com `jq` contra a versão anterior. |
| Decisões de implementação | Os filtros do Spring Security entregam 401, 403 e 503 ao `ApiExceptionHandler` pelo `HandlerExceptionResolver`, então o corpo sai do mesmo lugar que os demais erros. A falha do filtro do Bearer passa por um `AuthenticationFailureHandler` próprio, porque o padrão relança a falha do Keycloak. A descoberta e o JWKS usam 5 s de timeout de conexão e de leitura, para um Keycloak travado não prender as threads. As regras entre campos usam `@CrossFieldValid` com `CrossFieldRules`, para que o erro aponte o campo a corrigir; a regra de `ReportRequest` saiu do `@AssertTrue`. O Spring Security 7 acrescenta a authority `FACTOR_BEARER` à autenticação; ela não é papel e não afeta as regras. No Spring 7, o `type` do ProblemDetail fica ausente quando ninguém o define, o que equivale a `about:blank` (RFC 9457); é o caso de 405, 406, 413 e 415. |
| Defeitos encontrados | Durante o desenvolvimento, todos corrigidos antes do build final: (1) o advice dava `NullPointerException` ao ler o `type` nulo do ProblemDetail do Spring 7, e o 415 saía sem corpo pelo resolver padrão; (2) o erro de tipo no corpo (`"deadline":"amanha"`) não indicava o campo, porque a causa mais específica é a do parser de data e não a do Jackson; o advice passou a percorrer a cadeia de causas. |
| Limitações | CI, PR e revisão pendentes; o PR espera a integração do PR #31 e o rebase em `develop`. CT-069, CT-092, CT-093, TRN-11 e TRN-12 usam a porta falsa (sessões de exemplo do professor A); a verificação com dados reais é da T13, T14 e T21. VT-012 não incluiu um login de usuário (o realm não tem Direct Access Grants) nem o aviso de `iss` com `127.0.0.1`, que só aparece com um token real. Audience, CORS, conexão do participante, PD-14 do Plano v5.6 e `events → auth :: api` seguem na seção 11. As fontes oficiais citadas ainda não estão transcritas em `docs/reference/`. Push e PR não foram autorizados. |

### Revisão 1.1.0 (03/12/2026)

Pedida na revisão da T07 depois da integração do PR #32. Decisões, todas aplicadas:

| ID | Decisão | Onde |
| --- | --- | --- |
| R-01 | Os controllers de exemplo só existem nos profiles `local` e `test`. Fora deles, a rota não implementada responde `404` (ProblemDetail `not-found`) para quem tem o papel; sem token continua `401`, e as rotas de sessão continuam `403` até a porta existir. | `br.edu.argos.contract.common.ExampleContract` (`@Profile({"local", "test"})`) nos 14 controllers. |
| R-02 | Só tokens com `azp` igual a `argos-dashboard` ou `argos-client` são aceitos. | `IssuerJwtDecoder.validator`; descrição do `bearer-jwt` no `openapi.json`. |
| R-03 | `KEYCLOAK_ISSUER_URI` é obrigatória fora do `local`; o padrão vai para o `application-local.yml`. | `application.yml`, `application-local.yml` e `application-test.yml`. |

| Campo | Registro |
| --- | --- |
| Arquivos | Novos: `contract/common/ExampleContract.java`, `security/OutsideLocalProfileTest.java`, `security/IssuerRequiredTest.java`. Alterados: os 14 controllers de exemplo, `IssuerJwtDecoder`, `OpenApiConfiguration`, os três `application*.yml`, `ApiAuthorizationMatrixTest` (chamador `OTHER_CLIENT`), `ContractValidationTest` (o scanner passa a usar o profile `test`), `PostgreSQLMigrationIntegrationTest` (informa o emissor, porque sobe sem profile), `docs/openapi/openapi.json`, `README.md`, `docs/architecture/modules.md`, `docs/specs/README.md`, esta spec e o risco da Opção A na SPEC-006. |
| Comandos | `./mvnw -B spotless:apply`; regeneração do `openapi.json` pelo comando do README; `./mvnw -B clean verify`. |
| Resultados | BUILD SUCCESS, 625 testes, 0 falhas, 0 violações de Checkstyle (o total inclui os testes do PR #34, integrado antes). `ApiAuthorizationMatrixTest`: 496 (35 operações × 14 chamadores, mais 6); o `OTHER_CLIENT` (`azp` igual a `account`) recebe `401` em todas as rotas. `OutsideLocalProfileTest`: sem profile, nenhum controller de exemplo existe, `GET /api/v1/catalog` com token de professor responde `404` em ProblemDetail e sem token responde `401`. `IssuerRequiredTest`: sem `KEYCLOAK_ISSUER_URI` e sem profile, a aplicação não sobe e o erro cita a variável. No `openapi.json` só mudou a descrição do `bearer-jwt`, conferido com `jq`. |
| Defeito encontrado | O `ContractValidationTest` passou a não encontrar nenhum controller, porque o scanner do Spring respeita o `@Profile`. Corrigido com um ambiente de teste no scanner. |
| Limitações | O `404` fora do `local` só vale para quem passa pela matriz: as rotas de sessão respondem `403` antes, enquanto nenhuma tarefa implementar a porta de propriedade. |

## 13. Definition of Done

- [x] Escopo implementado sem alterações fora da issue.
- [x] CA-01 a CA-15 atendidos e registrados com evidência.
- [x] Testes de 401 e 403 por papel passando (critério da issue).
- [x] Casos da issue marcados conforme a seção 9.4 (critério da issue). Na issue do GitHub, a marcação fica para o PR.
- [x] Testes e análise estática verdes no CI (critério da issue; `verify` do PR #32).
- [x] Rastreabilidade, documentação e decisões pendentes atualizadas.
- [x] Segurança revisada: nenhum token em log, teste ou documentação; rotas internas e JWKS
      fechadas.
- [x] PR revisado por outra pessoa e integrado ao `develop` (critério da issue; PR #32, aprovado por @AyrtonCav).
