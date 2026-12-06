# SPEC-014 — T15 · Heartbeat, blacklist assinada, chave HMAC e token da prova

## Metadados

| Campo | Valor |
| --- | --- |
| Identificador da spec | 014 |
| Issue | #14 — T15 · Heartbeat, blacklist assinada, chave HMAC e token da prova |
| Link da issue | https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/14 |
| Status | EM TESTES (implementado; `clean verify` local e teste manual com o Keycloak real aprovados; PR, CI e revisão pendentes) |
| Versão da especificação | 1.1.0 (refinamentos da implementação na seção 7.1) |
| Responsável | @Nathan1227n |
| Sprint | Sprint 6 · 03/12 |
| Estimativa | 5 SP · Alta · Backend |
| Dependências | #13 (T14, PR #40 integrado: participação, conexão, `ParticipanteAprovado`, fim das participações com a sessão); #11 (T13, PR #38 integrado: sessão, horário-limite, versões da blacklist com assinatura vazia, P-01); #12 (T16, PR #39 integrado: `CanonicalJson` RFC 8785); #7 (T07: papéis, rotas fechadas e JWKS negado); #6 (T05: contrato do heartbeat e do JWKS) |
| Branch | `feat/heartbeat-blacklist-assinada`, a partir de `origin/develop` (`730c7c2`), depois da aprovação |
| Fontes documentais | [`argos-infra/docs/project`](https://github.com/Argos-Exam-Monitor-System/argos-infra/tree/develop/docs/project) no commit `cf1fbe7`: `decisoes.md`, `contratos/` (blacklist, identidade, eventos e integridade, evidências), `glossario.md`, `modelo-de-dados/der-rev3.dbml` (DER rev. 3), `requisitos/requisitos.md`, `requisitos/escopo.md` e `testes/plano-de-testes.md` (5.6). Locais: SPEC-006 (seção 7.8), SPEC-007, SPEC-011, SPEC-012 e SPEC-013 |

Tudo o que não está na issue, no registro de decisões ou nos documentos oficiais está marcado
como **Proposta** (Q-xx) ou **PD** (P-xx) e listado na seção 11. Em conflito, vale o
`decisoes.md`.

**Aprovação.** Em 05/12/2026 o responsável aprovou as Propostas Q-01 a Q-14 e as opções
recomendadas das PD: P-01 (a), chave HMAC derivada de segredo do ambiente, sem tabela, e P-02
(a), JSON canônico em `sessions :: api`. As Propostas continuam marcadas no texto porque ainda
não entraram no registro de decisões do argos-infra; valem para esta implementação.

## 1. Contexto

O cliente ARGOS envia um sinal de presença (heartbeat) a cada 3 a 5 s (RNF-31). A resposta
traz o que ele precisa para monitorar: estado da sessão, horário-limite, versão da blacklist e,
quando for o caso, a blacklist assinada, o token da prova e a chave HMAC (escopo, seção 2;
SPEC-006, seção 7.8). Sem heartbeat por 15 s, o participante fica desconectado e a API gera um
alerta como evento do servidor (`PT-PD-01`, RN-19).

Estado atual: a rota `POST /api/v1/connections/{id}/heartbeat` é um exemplo fixo da T05
(`br.edu.argos.contract.connection.ConnectionController`), aceita para qualquer participante;
`GET /.well-known/jwks.json` é um exemplo fixo negado a todos (SPEC-007, Q-01). A T13 grava as
versões da blacklist com `assinatura` vazia, que significa "ainda não assinada" (SPEC-011,
P-01); a T14 cria a conexão `online` com `visto_por_ultimo_em` e deixa para esta tarefa a
passagem a `offline` (SPEC-013, Q-07).

## 2. Objetivo

Entregar o heartbeat real e a chave pública: a API atualiza a presença da conexão, devolve o
estado vigente, entrega a blacklist assinada só quando a versão do cliente é outra, entrega o
token da prova e a chave HMAC só com monitoramento autorizado, e detecta a ausência de
heartbeat por 15 s, gerando o alerta do servidor e o evento interno `ParticipanteDesconectado`.

## 3. Escopo

- `POST /api/v1/connections/{id}/heartbeat` no módulo `participation`, no lugar do exemplo da
  T05, só para o participante dono da conexão.
- Resposta com `session_status`, `participation_status`, `deadline`, `server_time` e
  `blacklist_version` sempre; `blacklist` só quando a versão do cliente for diferente da
  vigente; `proof_token` e `hmac_key` só com monitoramento autorizado (issue #14; seção 7.3).
- Blacklist assinada em ES256 sobre o JSON canônico (RFC 8785) de `{version, items}`, com o
  `kid` no JWKS (`API-Q-07`); assinatura gravada em `versoes_blacklist_sessao.assinatura`.
- Token da prova: JWT ES256 com `kid` no JWKS, `exp` = horário-limite vigente + 10 min
  (`BCK-B6`, `PT-PD-02`, claims da SPEC-006, seção 7.8).
- Chave HMAC nova a cada entrega e evento do servidor `hmac_key_reissued` (`PT-PD-06` rede).
- `GET /.well-known/jwks.json` público, com a chave pública ES256 (issue #14: "chave pública do
  token da prova disponível para o Serviço de Evidências").
- Detecção de 15 s sem heartbeat: conexão `offline`, evento do servidor
  `participant_disconnected` (alerta) e `ParticipanteDesconectado` em `participation :: api`;
  volta do heartbeat: conexão `online` e `participant_reconnected` (Proposta Q-10).
- Monitoramento só com a sessão em andamento (RN-06, RN-07).
- Testes de integração com PostgreSQL via Testcontainers para os casos da issue.

## 4. Fora do escopo

- Recepção de eventos, verificação do HMAC encadeado, `client_restarted_offline`,
  `event_chain_broken` e recusa de eventos fora do período (T20; RNF-24 parte da API).
- Uso de `last_sequence` para detectar lacuna (CT-097, T20) e gravação de
  `conexoes.ultimo_numero_sequencia`, que fica para a T20 (Proposta Q-13).
- Rejeição da blacklist com assinatura inválida e alerta no cliente (T24; parte cliente da
  NFR-29 e `PT-PD-13`).
- Validação do token da prova no Serviço de Evidências (T22) e conferência do prazo de 10 min
  ao consumir `api.evidencias.recebidas` (T23).
- SSE `participante` com desconexão e volta (T21); auditoria (T52).
- Troca de computador, reconexão e `simultaneous_connection` (T54).
- Configuração da chave de assinatura no deploy (T34); a spec só define as variáveis.

## 5. Rastreabilidade

| Tipo | Identificadores | Fonte/observação |
| --- | --- | --- |
| Requisitos funcionais | RF-14 (comunicar o horário aos clientes), RF-24 (parte da API), RF-25, RF-34 (ausência de presença) | Requisitos (01/12) |
| Requisitos não funcionais | RNF-03, RNF-14 (token limitado à conexão e ao período), RNF-21 (entrega da chave), RNF-29 (parte da API), RNF-31 | Requisitos (01/12) |
| Regras de negócio | RN-06, RN-07, RN-08, RN-10, RN-18, RN-19 | Requisitos (01/12) |
| Decisões | `API-Q-07`, `BCK-B6`, `PT-PD-01`, `PT-PD-02`, `PT-PD-06` (rede e arquitetura), `PT-PD-08`, `PT-PD-13` (cliente), `0412-classification`, `011-Q-07`, `013-Q-16` | `decisoes.md` (`cf1fbe7`) |
| Contratos | Blacklist (entrega ao cliente), identidade (token da prova), eventos e integridade (catálogo de `type`, chave HMAC), evidências (envio) | `contratos/` |
| Casos de uso | Acompanhar Eventos e Alertas da Sessão; Criar e Gerenciar Sessão de Avaliação (CT-017) | Plano de Testes 5.6 |
| Casos de teste | CT-017, CT-033, CT-034, CT-035, CT-105, NFR-29, NFR-31, TRN-06, TRN-07, TRN-10 | Issue #14; Plano 5.6 |
| Casos relacionados | CT-027, CT-028 e CT-029 ("monitoramento inicia" e "recusa informada no cliente", deixados pela T14) | SPEC-013, seção 9 |

## 6. Regras de negócio

| Regra | Origem |
| --- | --- |
| O cliente envia heartbeat a cada 3 a 5 s; sem heartbeat por mais de 15 s, o participante fica desconectado, com alerta. | RNF-31; glossário; issue #14 |
| O alerta de desconexão é evento do servidor na tabela de eventos, com origem servidor, sem sequência e sem HMAC. | `PT-PD-01`; catálogo `participant_disconnected` |
| A interrupção é sinalizada para verificação e não é, sozinha, irregularidade. | RN-10; TRN-10; RN-08 |
| O monitoramento só ocorre em sessão autorizada e iniciada; a finalização encerra a autorização. | RN-06; RN-07; issue #14 |
| A resposta informa estado da sessão, horário-limite e versão vigente da blacklist; a alteração do horário-limite chega no heartbeat seguinte. | Escopo, seção 2; RF-14; CT-017 |
| A blacklist completa só vem quando a versão muda; é versionada e assinada pela API. | RF-25; RNF-29; contrato de blacklist |
| Assinatura ES256 sobre o JSON canônico (RFC 8785) de `{version, items}`, com `kid` no JWKS. | `API-Q-07` |
| A sessão usa a cópia versionada; editar o preset depois não muda a sessão. | `PT-PD-08` |
| Token da prova: JWT ES256 com `kid` no JWKS, válido até 10 min depois do fim, só para evidências pendentes; claims `session_id` e `participation_id`. | `BCK-B6`; `PT-PD-02`; RN-18; contrato de identidade |
| Cada entrega da chave HMAC gera uma chave nova e o evento do servidor `hmac_key_reissued`. | `PT-PD-06` (rede); issue #14 |
| A chave HMAC fica só em memória no cliente. | RNF-21; `PT-PD-06` (arquitetura) |
| A chave privada é segredo do ambiente da API; o Serviço de Evidências valida com a chave pública. | Contrato de identidade |

## 7. Requisitos técnicos

### 7.1 Módulos, contratos e dependências

Sem nova aresta na matriz de `docs/architecture/dependencies.md`, se a P-02 for decidida como
recomendado:

- **`auth`** (identidade e autorização) passa a guardar a chave ES256 da API:
  - **Proposta (Q-01):** `auth :: api` ganha `ApiSigner` (`sign(byte[]) → ApiSignature(value,
    kid)` e `verify(byte[], ApiSignature)`) e `ProofTokenIssuer` (`issue(ProofTokenRequest) →
    String`), sem tipos do Spring. Implementação em `auth.security.signing`, com o
    `NimbusJwtEncoder` e as classes do `nimbus-jose-jwt` que já vêm com
    `spring-security-oauth2-jose` (sem dependência nova).
  - **Proposta (Q-02):** `GET /.well-known/jwks.json` em `auth.http`, o que acrescenta
    `spring-web` e `swagger-annotations-jakarta` ao POM de `auth`, como nos outros módulos. O
    exemplo `contract/connection/JwksController` sai do `application`.
- **`sessions`** assina as versões da blacklist (dona de `versoes_blacklist_sessao`), usando
  `ApiSigner` (`sessions → auth :: api` já existe).
  - **Proposta (Q-03):** `sessions :: api` ganha `SessionMonitoring`, com
    `findMonitoringState(UUID) → Optional<MonitoringState(state, deadline, startedAt, endedAt,
    blacklistVersion)>`, `findInProgressSessions() → List<MonitoringState>` (para a detecção)
    e `findSignedBlacklist(UUID) → SignedBlacklist(version, itemsJson, signature, kid)`.
- **`participation`** recebe o heartbeat (a conexão é dele), emite a chave HMAC, pede o token da
  prova ao `auth` e roda a detecção de presença (`participation → auth :: api` e
  `sessions :: api` já existem).
  - **Proposta (Q-04):** eventos novos em `participation :: api`: `ParticipanteDesconectado`
    (nome da issue), `ParticipanteReconectado` e `ChaveHmacEntregue`.
- **`events`**: o ouvinte síncrono `ParticipationServerEvents` (SPEC-013, P-02) grava
  `participant_disconnected`, `participant_reconnected` e `hmac_key_reissued`.
- **`application`**: remove os exemplos `ConnectionController.heartbeat` e `JwksController`;
  `ConnectionController` fica só com `POST /events` (T20). `HttpSecurityConfiguration` libera
  `GET /.well-known/jwks.json` (seção 7.7).
- **PD P-02 — JSON canônico (RFC 8785):** a assinatura precisa do `CanonicalJson` da T16, que
  está em `events.domain.integrity`, e `sessions` não pode depender de `events` (ciclo). Opções
  na seção 11.

**Refinamentos da implementação (1.1.0).** Nenhum muda o comportamento aprovado:

- `ApiSigner.verify` recebe a assinatura em texto (`verify(byte[], String)`), porque a versão
  gravada guarda só o texto; o `kid` é lido de `ApiSigner.kid()`.
- O token da prova é montado com `SignedJWT` e `ECDSASigner` do `nimbus-jose-jwt`, e não com o
  `NimbusJwtEncoder`: o cabeçalho precisa de `kid` e `typ` fixos e não há `JWKSource` a manter.
  O Boot 4 não gerencia a versão do nimbus, então o POM de `auth` não o declara e usa o que vem
  de `spring-security-oauth2-jose`.
- `MonitoringState` leva também o `sessionId`, usado pela detecção.
- Com a P-02 (a), `events` passa a declarar a dependência Maven de `sessions` (a aresta
  `events → sessions :: api` já era permitida; a matriz não muda). `sessions` declara
  `jackson-databind` para ler o conteúdo da versão.
- O controller do heartbeat em `participation` se chama `HeartbeatController`, porque o
  `ConnectionController` do `application` continua existindo (T20) e os nomes de bean colidiriam.
- `WithoutDatabase` não mudou: as portas são mocks de interface inteira. A matriz de papéis usa
  uma conexão aprovada de exemplo em `ExampleParticipations`, porque só o dono da conexão chama o
  heartbeat.

### 7.2 Rota do heartbeat

`POST /api/v1/connections/{id}/heartbeat`, papel `PARTICIPANT`. Pedido como na SPEC-006
(seção 7.8): `last_sequence` (≥ 0), `blacklist_version` (≥ 0; 0 = nenhuma) e
`has_credentials`.

| Situação | Resposta |
| --- | --- |
| Corpo inválido | 400 |
| Conexão inexistente | 404 |
| Conexão de outro participante | 403 (como o `leave` da T14) |
| Conexão encerrada e substituída por outra da mesma participação (pedido em outro computador, `013-Q-06`) | 409 (**Proposta Q-05**; o contrato já prevê 409 "Proposta") |
| Conexão aberta, ou encerrada e ainda a mais recente da participação (recusa, saída ou fim da sessão) | 200 com o estado (**Proposta Q-05**): é assim que a recusa (CT-028) e o fim (TRN-07) chegam ao cliente |

Efeitos (na mesma transação, com bloqueio da linha da conexão, **Proposta Q-06**):

1. Conexão aberta: `visto_por_ultimo_em = agora`. Se estava `offline`, volta a `online` e
   publica `ParticipanteReconectado` (seção 7.6).
2. Conexão encerrada: nada é gravado; só a resposta.

### 7.3 Conteúdo da resposta

"Monitoramento autorizado" = sessão `em_andamento`, participação `confirmado` e conexão aberta
(RN-06, RN-07).

| Campo | Quando | Fonte |
| --- | --- | --- |
| `session_status`, `participation_status`, `deadline`, `server_time`, `blacklist_version` | sempre | Issue #14; SPEC-006 |
| `blacklist` | monitoramento autorizado **e** `blacklist_version` do pedido ≠ vigente | Issue #14 (só quando muda); **Proposta Q-07** (só com monitoramento autorizado) |
| `proof_token` | monitoramento autorizado, em todo heartbeat | **Proposta Q-08** |
| `hmac_key` | monitoramento autorizado **e** `has_credentials = false` | SPEC-006; `PT-PD-06` |

- **Proposta Q-07:** antes do início, com participação pendente, recusada ou encerrada, ou com a
  sessão finalizada, a resposta não traz `blacklist`, `proof_token` nem `hmac_key` (CT-033,
  TRN-06, TRN-07). O escopo diz que "após o início da sessão, o cliente obtém a blacklist"; o
  CT-034 tem como pré-condição "sessão iniciada".
- **Proposta Q-08 (token em todo heartbeat):** a SPEC-006 pede um token novo "quando o
  horário-limite muda ou a sessão é encerrada", mas a API não guarda o `exp` do último token
  entregue (não há coluna no DER) e o pedido só traz `has_credentials`. Entregar o token em todo
  heartbeat com monitoramento autorizado é sem estado e já cobre a alteração do horário-limite
  (CT-017): o `exp` acompanha o horário vigente. Custo: uma assinatura ES256 por heartbeat
  (~40/s com 150 clientes). Depois do fim, nenhum token novo: o último entregue vale até o
  próprio `exp` (horário-limite + 10 min ≥ fim + 10 min), e a T23 confere o prazo de 10 min ao
  consumir `api.evidencias.recebidas`, como a SPEC-006 já prevê. Alternativas na seção 11.
- `participation_status` usa os valores do contrato (`pending`, `approved`, `rejected`,
  `ended`); `session_status`, `created`, `in_progress`, `finished`.
- `server_time` com o relógio da API (RNF-08).
- O OpenAPI muda só nas descrições (regras de entrega e 403/409); `docs/openapi/openapi.json` é
  regenerado e a diferença registrada na seção 12.

### 7.4 Blacklist assinada

- Conteúdo assinado (`API-Q-07`): os bytes UTF-8 do JSON canônico (RFC 8785) de
  `{"version": n, "items": [...]}`, exatamente o `conteudo` gravado pela T13 (SPEC-011,
  seção 7.6), lido e canonicalizado.
- **Proposta Q-09 (formato da assinatura):** ECDSA P-256 com SHA-256, no formato JWS
  (RFC 7518, seção 3.4): `R ‖ S` com 32 bytes cada (64 bytes), em base64url sem `=`. É o que o
  campo `signature` já descreve ("base64url"); no Rust, `p256::ecdsa::Signature::from_slice`.
  Vai para o contrato de blacklist do argos-infra depois da aprovação.
- A resposta devolve `items` **sem conversão** (o JSON gravado, como valor bruto), para que o
  cliente, ao canonicalizar o que recebeu, chegue aos mesmos bytes. Um DTO tipado com `rules`
  (`RecognitionRules`) mudaria o conteúdo (campos `null` omitidos ou acrescentados).
- **Proposta Q-09 (gravação):** a versão é assinada na primeira entrega: se `assinatura` estiver
  vazia (P-01 da SPEC-011), ou não conferir com a chave atual (chave trocada; no profile `local`
  a chave pode ser efêmera), a API assina e grava em `assinatura` (base64url, 86 caracteres;
  coluna `VARCHAR(512)`). Duas entregas simultâneas gravam assinaturas diferentes e ambas
  válidas. Sem migration.
- O `kid` entregue é sempre o da chave atual, publicada no JWKS.

### 7.5 Token da prova e chave HMAC

Token da prova (SPEC-006, seção 7.8, revisão de 01/12; `BCK-B6`):

- Cabeçalho `{"alg":"ES256","kid":<kid>,"typ":"JWT"}`.
- Claims `iss = argos-api`, `aud = argos-evidence`, `jti` (UUID novo), `iat`,
  `exp = horário-limite vigente + 10 min`, `session_id`, `participation_id`, `connection_id`.

Chave ES256 da API (**Proposta Q-11**):

- Variável `ARGOS_SIGNING_KEY`: chave privada EC P-256 em PEM PKCS#8. Obrigatória fora dos
  profiles `local` e `test`: sem ela a aplicação não sobe (como `KEYCLOAK_ISSUER_URI`,
  `007-R-02`). No `local` e nos testes, se ausente, a API gera uma chave efêmera e registra um
  aviso no log (sem o conteúdo da chave).
- `kid` = thumbprint JWK (RFC 7638) da chave pública, em base64url: estável entre reinícios com
  a mesma chave.
- O JWKS publica só a chave vigente (`kty EC`, `crv P-256`, `use sig`, `alg ES256`, `kid`, `x`,
  `y`). Rotação de chave fica fora desta entrega.

Chave HMAC (**PD P-01**, seção 11, com a opção recomendada):

- 32 bytes, em base64 padrão (`hmac_key`), nova a cada entrega (`PT-PD-06`).
- Recomendado (P-01 a): a chave não é gravada; é derivada de um segredo do ambiente,
  `ARGOS_HMAC_SECRET` (mesmas regras da `ARGOS_SIGNING_KEY`):
  `chave = HMAC-SHA256(segredo, "argos-hmac-key/v1\n" + connection_id + "\n" + id_da_entrega)`,
  onde `id_da_entrega` é o id do evento `hmac_key_reissued` gravado na mesma transação. A T20
  reconstrói a chave pelos eventos `hmac_key_reissued` da conexão, sem tabela nova (o README do
  modelo de dados diz que a decisão sobre o `PD-06` "não muda tabelas").
- **Proposta Q-12:** `hmac_key_reissued` em toda entrega, inclusive a primeira depois da
  aprovação (o `decisoes.md` diz "cada entrega"; o catálogo descreve como "chave HMAC entregue
  de novo"; vale o `decisoes.md`). Classificação `registro`; `dados_evento`
  `{"from_sequence": last_sequence + 1}`, a sequência a partir da qual a nova chave vale
  (SPEC-006, seção 7.8). A chave nunca vai para log, evento ou resposta de outra rota.

### 7.6 Presença e desconexão

- **Proposta Q-14:** a tarefa agendada `PresenceScheduler` (`participation.config`) roda a cada
  1 s (propriedade `argos.participation.presence-check-interval`, padrão `PT1S`), com espera
  inicial de 15 s depois da subida, para que uma API recém-reiniciada não marque como
  desconectados os clientes que ainda não mandaram heartbeat.
- Candidatas: conexões abertas e `online` de participações `confirmado` em sessões
  `em_andamento` (RN-06; antes do início nada é monitorado, CT-033).
- **Proposta Q-14:** a conexão fica desconectada quando
  `agora − max(visto_por_ultimo_em, iniciado_em da sessão, verificado_em da participação) > 15 s`.
  Contar do início e da aprovação evita alerta datado antes de o monitoramento começar.
- Cada conexão é tratada na própria transação, com bloqueio e nova conferência (o heartbeat
  pode chegar no meio): `status_conexao = offline`, publica `ParticipanteDesconectado`. Falha de
  uma não impede as demais (como `011-Q-07`).
- **Proposta Q-10:** `participant_disconnected` com classificação `alerta`, `ocorrido_em` =
  referência + 15 s (o instante em que o limite foi passado, independente do atraso da tarefa,
  como o fim no horário-limite em `011-Q-07`) e `dados_evento` `{"last_seen_at": "<ISO-8601 UTC>"}`;
  `participant_reconnected` com `registro`, `ocorrido_em` = instante do heartbeat e
  `dados_evento` `{}`. O par registra o intervalo da interrupção (`PT-PD-01`, RF-22). Sem
  sequência, HMAC, item nem versão da blacklist, como `windows_user_mismatch` (`013-Q-16`).
- Nada mais muda: a participação continua aprovada e nenhuma ação automática é tomada (RN-10,
  TRN-10).
- Conexões encerradas (saída, recusa, fim da sessão) nunca passam a `offline` e não geram
  `participant_disconnected` (`PT-PD-05`).

### 7.7 Segurança

- `GET /.well-known/jwks.json`: público, sem leitura do header `Authorization` (rota da chave
  pública). Os demais caminhos de `/.well-known/**` e `/api/v1/internal/**` continuam negados.
- Heartbeat: `PARTICIPANT` e dono da conexão (SPEC-007, pendência "conexão do participante").
- Nenhum token, chave HMAC, chave privada ou assinatura no log. A chave privada e o segredo HMAC
  só vêm do ambiente; nada de chave em arquivo versionado. Os testes geram as chaves em tempo de
  execução.

### 7.8 Testes HTTP sem banco

As portas com banco já são mocks em `WithoutDatabase` (sem mudança, seção 7.1); a matriz de
papéis continua cobrindo a regra da rota (heartbeat `PARTICIPANT`; JWKS público, regra `PUBLIC`).

## 8. Critérios de aceitação

- **CA-01 — Antes do início (CT-033, TRN-06):** participante aprovado e sessão `criada`: 200 com
  `created`, `approved`, horário-limite e versão, sem `blacklist`, `proof_token` nem `hmac_key`,
  mesmo com `has_credentials = false`; nenhum `hmac_key_reissued` nem `participant_disconnected`.
- **CA-02 — Blacklist assinada (CT-034, NFR-29 parte da API):** sessão iniciada, cliente com
  versão 0: `blacklist` com `version`, `items` iguais ao `conteudo`, `signature` e `kid`; a
  assinatura confere com a chave do JWKS sobre o JSON canônico de `{version, items}`; alterar um
  item ou a assinatura faz a verificação falhar; `assinatura` gravada no banco.
- **CA-03 — Versão (CT-035):** cliente com a versão vigente não recebe `blacklist`; com versão
  anterior recebe a vigente; troca de preset antes do início muda `blacklist_version` no
  heartbeat seguinte e, depois do início, o cliente com a versão antiga baixa a nova.
- **CA-04 — Horário-limite (CT-017):** depois de `PATCH /sessions/{id}/deadline` com a sessão em
  andamento, o heartbeat seguinte traz o novo `deadline` e um `proof_token` com
  `exp` = novo horário + 10 min.
- **CA-05 — Credenciais:** com monitoramento autorizado e `has_credentials = false`: `hmac_key`
  de 32 bytes e `proof_token` com as claims da seção 7.5, válido pelo JWKS; uma
  `hmac_key_reissued` (registro, `from_sequence`) por entrega; duas entregas dão chaves
  diferentes; com `has_credentials = true`, sem `hmac_key`.
- **CA-06 — Desconexão (CT-105, NFR-31, TRN-10):** conexão aprovada sem heartbeat por mais de
  15 s: `offline`, um `participant_disconnected` (servidor, alerta, sem sequência nem HMAC),
  `ParticipanteDesconectado` uma vez; participação continua `approved`; com 15 s ou menos, nada;
  heartbeat seguinte: `online` e um `participant_reconnected`.
- **CA-07 — Fim (TRN-07):** depois do `end` (ou do horário-limite), o heartbeat responde 200 com
  `finished` e `ended`, sem credenciais nem blacklist; nenhuma desconexão é gerada para conexões
  encerradas.
- **CA-08 — Recusa e substituição (Q-05):** pedido recusado: 200 com `rejected`; conexão
  substituída por pedido em outro computador: 409.
- **CA-09 — Acesso:** sem token 401; token de professor 403; outro participante 403; conexão
  inexistente 404; corpo inválido 400. JWKS sem token 200, com `kty EC`, `crv P-256`, `alg ES256`
  e o `kid` usado nas assinaturas.
- **CA-10 — Arquitetura e contrato:** Modulith verde sem aresta nova (P-02 a); `openapi.json`
  regenerado com a diferença registrada; matriz de papéis verde.

## 9. Estratégia de testes

| Camada | Cenário | Caso oficial | Prioridade | Estado |
| --- | --- | --- | --- | --- |
| Integração (HTTP + PostgreSQL) | Heartbeat antes do início: sem credenciais nem blacklist | CT-033, TRN-06 | Alta | PASS (05/12) |
| Integração | Blacklist assinada verificada com o JWKS; adulteração falha | CT-034, NFR-29 (API) | Alta | PASS (05/12) |
| Integração | Blacklist só quando a versão muda | CT-035 | Alta | PASS (05/12) |
| Integração | Horário-limite alterado chega no heartbeat seguinte | CT-017 | Média | PASS (05/12) |
| Integração | Token da prova e chave HMAC; `hmac_key_reissued` por entrega | — (issue #14) | Alta | PASS (05/12) |
| Integração | 15 s sem heartbeat: `offline`, alerta do servidor, evento interno; volta | CT-105, NFR-31, TRN-10 | Alta | PASS (05/12) |
| Integração | Fim da sessão: heartbeat informa e não entrega credenciais | TRN-07 | Alta | PASS (05/12) |
| Integração | Recusa informada; conexão substituída 409; dono e erros | CT-028 (cliente), SPEC-007 | — | PASS (05/12) |
| Unitário | Regra de entrega, limite de 15 s, derivação da chave HMAC, assinatura e `kid` | — | — | PASS (05/12) |
| Regressão | Matriz de papéis, OpenAPI, Modulith, sessões, participação, vetor HMAC | — | — | PASS (05/12) |
| Manual | API no profile `local` com o Keycloak real (roteiro HTTP, sem o Swagger) | CT-033, CT-034, CT-035, CT-017, CT-105, NFR-29, NFR-31, TRN-06, TRN-07, TRN-10 | — | PASS (05/12, 24/24) |

A desconexão é testada sem esperar 15 s: o teste recua `visto_por_ultimo_em` no banco e chama o
caso de uso da detecção, como o encerramento automático da T13. "Testado contra a peça real no
Compose" e o cliente real (T24) dependem do cliente existir (seção 12).

## 10. Plano de implementação

- [x] Branch a partir de `origin/develop` atualizada.
- [x] P-02: mover ou expor o JSON canônico conforme a decisão.
- [x] `auth`: chave ES256 (variável, efêmera no `local`/teste, `kid`), `ApiSigner`,
      `ProofTokenIssuer`, JWKS e testes unitários.
- [x] `sessions :: api`: `SessionMonitoring`; assinatura preguiçosa das versões.
- [x] `participation`: heartbeat (caso de uso, controller, DTOs), emissão da chave HMAC, eventos
      `ParticipanteDesconectado`, `ParticipanteReconectado`, `ChaveHmacEntregue`, detecção agendada.
- [x] `events`: três eventos do servidor no ouvinte síncrono.
- [x] `application`: remover exemplos, liberar o JWKS, ajustar matriz e `WithoutDatabase`.
- [x] Testes de integração da seção 9; regenerar `openapi.json`.
- [x] `./mvnw spotless:apply` e `./mvnw clean verify`; registro na seção 12; docs
      (`dependencies.md`, `modules.md`, README com as variáveis novas, índice).

## 11. Dependências e decisões pendentes

| Item | Tipo | Efeito | Estado |
| --- | --- | --- | --- |
| P-01 · Guarda da chave HMAC pela API | Decisão | A T20 precisa da chave para verificar os eventos. (a) **Recomendada:** derivar de `ARGOS_HMAC_SECRET` + conexão + id da entrega (`hmac_key_reissued`), sem tabela; o banco não guarda chaves. (b) Migration V4 com tabela de chaves por conexão (muda o DER; precisa da revisão do Murilo). (c) Coluna em `conexoes` só com a última chave (perde as anteriores; eventos atrasados não seriam verificados). | APROVADA em 05/12 |
| P-02 · Onde fica o JSON canônico (RFC 8785) | Decisão | `sessions` precisa dele e não pode depender de `events`. (a) **Recomendada:** mover `CanonicalJson` e `EcmaScriptNumber` de `events.domain.integrity` para `sessions :: api` (`events → sessions :: api` já é permitido; sem aresta nova; os testes da T16 só mudam o pacote). (b) Mover para `auth :: api` e abrir a aresta `events → auth :: api` (muda a matriz). (c) Copiar a classe em `sessions` (duplicação). | APROVADA em 05/12 |
| Q-01 · `ApiSigner` e `ProofTokenIssuer` em `auth :: api` (7.1) | Proposta | Chave ES256 fica no módulo de identidade e autorização | APROVADA em 05/12 |
| Q-02 · JWKS em `auth.http`, com `spring-web` no POM de `auth` (7.1) | Proposta | Alternativa: controller no `application` | APROVADA em 05/12 |
| Q-03 · `SessionMonitoring` em `sessions :: api` (7.1) | Proposta | Contrato de leitura para o heartbeat e a detecção | APROVADA em 05/12 |
| Q-04 · `ParticipanteDesconectado` (issue), `ParticipanteReconectado` e `ChaveHmacEntregue` (7.1) | Proposta | Consumidores: `events`, T21, T52 | APROVADA em 05/12 |
| Q-05 · 200 com o estado em conexão encerrada e mais recente; 409 só para a substituída (7.2) | Proposta | A recusa e o fim chegam ao cliente pelo heartbeat | APROVADA em 05/12 |
| Q-06 · Bloqueio da linha da conexão no heartbeat e na detecção (7.2, 7.6) | Proposta | Evita `offline` e `online` cruzados | APROVADA em 05/12 |
| Q-07 · Blacklist e credenciais só com monitoramento autorizado (7.3) | Proposta | Antes do início, só estado e versão | APROVADA em 05/12 |
| Q-08 · `proof_token` em todo heartbeat autorizado; nenhum depois do fim (7.3) | Proposta | Alternativas: (b) nova coluna com o `exp` do último token (migration); (c) cache em memória por conexão, com entrega depois de reinício da API | APROVADA em 05/12 |
| Q-09 · Formato da assinatura (R‖S, base64url) e assinatura na primeira entrega, regravada se a chave mudar (7.4) | Proposta | Contrato com o cliente (T24); registrar no `contratos/blacklist.md` | APROVADA em 05/12 |
| Q-10 · Classificação, `ocorrido_em` e `dados_evento` de `participant_disconnected` e `participant_reconnected` (7.6) | Proposta | Dashboard e relatórios | APROVADA em 05/12 |
| Q-11 · `ARGOS_SIGNING_KEY` obrigatória fora de `local`/`test`, chave efêmera nesses, `kid` por thumbprint (7.5) | Proposta | Deploy (T34) precisa das variáveis | APROVADA em 05/12 |
| Q-12 · `hmac_key_reissued` em toda entrega, registro, `{"from_sequence"}` (7.5) | Proposta | Leitura literal do `PT-PD-06` | APROVADA em 05/12 |
| Q-13 · `ultimo_numero_sequencia` não é tocado pela T15 (4) | Proposta | Fica para a T20 (CT-097) | APROVADA em 05/12 |
| Q-14 · Detecção a cada 1 s, espera inicial de 15 s, referência = max(último heartbeat, início, aprovação) (7.6) | Proposta | Detecção entre 15 e 16 s | APROVADA em 05/12 |
| CT-035 durante a sessão | Observação | O Plano fala em "professor edita o preset da própria sessão"; pela T13 (SPEC-011, seção 7.2) a troca de preset só vale antes do início (409 depois) e editar o preset não muda a sessão (`PT-PD-08`). A versão só muda antes do início; o mecanismo da T15 é genérico e é testado assim. | REGISTRADO |
| T24 (cliente real) e Compose | Dependência | "Testado contra a peça real" e o teste de 04/12 dependem do heartbeat no argos-client; em 05/12 o `develop` do cliente ainda não chama a API | PENDENTE |
| T20, T21, T22, T23, T34 | Consumidores | Verificação HMAC, SSE, Serviço de Evidências, prazo das evidências, variáveis no deploy | Registrado |

## 12. Registro de implementação e validação

| Campo | Registro |
| --- | --- |
| Arquivos modificados | Branch `feat/heartbeat-blacklist-assinada` (de `origin/develop` `730c7c2`), sem commit. **`auth`:** `api/ApiSigner`, `ApiSignature`, `ProofTokenIssuer`, `ProofTokenRequest`; `security/signing/ApiSigningKey`, `ApiSignatures`, `JwtProofTokens`, `ApiPublicKeys`, `SigningConfiguration`; `http/controllers/JwksController`, `http/dto/JwksDtos`; `pom.xml`. **`sessions`:** `api/CanonicalJson` e `api/EcmaScriptNumber` (movidos de `events`, P-02), `api/SessionMonitoring`, `MonitoringState`, `SignedBlacklist`; `usecases/SessionMonitoringService`, `BlacklistCanonicalForm`, `SessionDirectoryService`; `ports/SessionStore`; `persistence/JpaSessionStore`, `VersaoBlacklistSessaoRepository` (novo), `SessaoAvaliacaoRepository`, `VersaoBlacklistSessao`, `SessionEntityMapper`; `pom.xml`. **`participation`:** `api/ParticipanteDesconectado`, `ParticipanteReconectado`, `ChaveHmacEntregue`; `domain/Presence`, `HmacKeyDerivation`, `Connection`; `config/HmacSecretConfiguration`, `PresenceScheduler`; `usecases/HeartbeatUseCase`, `HeartbeatCommand`, `HeartbeatResult`, `DetectDisconnectionsUseCase`, `ConnectionDisconnector`; `ports/ParticipationStore`; `persistence/JpaParticipationStore`, `ConexaoRepository`; `http/controllers/HeartbeatController`, `http/dto/HeartbeatDtos`, `Examples`, `SharedSchemas`, `http/mappers/HeartbeatHttpMapper`, `ParticipationHttpMapper`. **`events`:** `domain/ServerEvent`, `domain/integrity/EventChainHmac` (import), `listeners/ParticipationServerEvents`; `pom.xml`. **`application`:** `config/HttpSecurityConfiguration` (cadeia `publicKeysSecurityFilterChain`), `ApiAccessRules` (javadoc), `contract/connection/ConnectionController` e `ConnectionDtos` (sem o heartbeat e o JWKS), `JwksController` removido; `application.yml`, `application-local.yml`, `application-test.yml`. **Testes:** novos `HeartbeatApiIntegrationTest`, `PresenceTest`, `HmacKeyDerivationTest`, `HmacSecretConfigurationTest`, `ApiSigningKeyTest`, `SigningSecretsRequiredTest`, `support/TestSigningKeys`; `CanonicalJsonTest` movido para `sessions.api`; ajustados `ArgosApplicationTest`, `ApiAuthorizationMatrixTest`, `IssuerRequiredTest`, `OutsideLocalProfileTest`, `ParticipationApiIntegrationTest`, `SessionsApiIntegrationTest`, `PresetsApiIntegrationTest`, `PostgreSQLMigrationIntegrationTest`, `ApiHttpTest`, `ExampleParticipations`, `ExampleRequests`. **Docs:** esta spec, `docs/specs/README.md`, `docs/openapi/openapi.json`, `docs/architecture/dependencies.md`, `docs/architecture/modules.md`, `README.md`, `AGENTS.md` (tabela de módulos). Nenhuma migration nova. |
| Comandos executados | `./mvnw -B spotless:apply` (05/12, BUILD SUCCESS, 0 arquivos alterados). `./mvnw -B clean verify` (05/12 14:25 −03:00, BUILD SUCCESS em 1 min 39 s). Na verificação final, depois da correção do defeito (5): `./mvnw -B spotless:apply` e `./mvnw -B clean verify` de novo (05/12 14:37 −03:00, BUILD SUCCESS em 1 min 43 s, 784 testes, 0 falhas). Durante a implementação: `./mvnw -pl application -am test -Dtest=OpenApiDocumentTest -Dsurefire.failIfNoSpecifiedTests=false -Dargos.openapi.update=true` para regenerar o contrato. |
| Testes executados | `clean verify`: **784 testes, 0 falhas, 0 erros, 0 ignorados**; Checkstyle com 0 violações em todos os módulos. Da T15: `HeartbeatApiIntegrationTest` 10 (PostgreSQL 16.6 via Testcontainers), `ApiSigningKeyTest` 8, `HmacKeyDerivationTest` 4, `HmacSecretConfigurationTest` 3, `PresenceTest` 2, `SigningSecretsRequiredTest` 2. Regressão: `ApiAuthorizationMatrixTest` 510, `ArgosApplicationTest` 17, `OpenApiDocumentTest` 10, `ApplicationModulesTest` 2, `CanonicalJsonTest` 31 (no pacote novo), `EventChainHmacTest` 19, `ParticipationApiIntegrationTest` 17, `SessionsApiIntegrationTest` 15, `IssuerRequiredTest` 1, `OutsideLocalProfileTest` 3. |
| Resultados observados | **CA-01 / CT-033, TRN-06:** PASS — antes do início, 200 com `created`, `approved`, horário-limite e versão 1, sem `blacklist`, `proof_token` nem `hmac_key`; detecção não desconecta. **CA-02 / CT-034, NFR-29 (API):** PASS — assinatura de 64 bytes em base64url sem `=`, verificada com a chave do JWKS sobre o JCS de `{version, items}`; `items` iguais ao `conteudo` gravado; assinatura gravada em `versoes_blacklist_sessao.assinatura`; item alterado, versão trocada ou um bit da assinatura invertido fazem a verificação falhar. **CA-03 / CT-035:** PASS — troca de preset antes do início leva `blacklist_version` a 2 sem entregar a lista; depois do início, o cliente com a versão 1 recebe a 2 assinada (com "WhatsApp Desktop", do preset sem comunicação); com a vigente, nada. **CA-04 / CT-017:** PASS — novo `deadline` no heartbeat seguinte e `exp` = novo horário + 10 min. **CA-05:** PASS — JWT ES256 com `kid` e `typ JWT`, claims da seção 7.5, `aud` em texto; `hmac_key` de 32 bytes igual à derivada do id do `hmac_key_reissued` (servidor, registro, sem sequência nem HMAC, `{"from_sequence":1}` e depois `8`); a chave não aparece no evento; `has_credentials=true` não traz chave. **CA-06 / CT-105, NFR-31, TRN-10:** PASS — 15 s exatos não desconectam; 15 s + 1 ms: `offline`, um `participant_disconnected` (alerta, `ocorrido_em` = referência + 15 s, `{"last_seen_at"}`), `ParticipanteDesconectado` uma vez; pendente não é monitorado; participação continua `confirmado`; nova detecção não repete o alerta; heartbeat seguinte: `online` e um `participant_reconnected` (`{}`). Q-14: início ou aprovação recentes adiam a contagem. **CA-07 / TRN-07:** PASS — depois do `end`, 200 com `finished` e `ended`, sem credenciais; nenhuma desconexão. **CA-08:** PASS — recusado: 200 com `rejected`; conexão substituída: 409; a nova: 200 `pending`. **CA-09:** PASS — 401 sem token, 403 professor e outro participante, 404 conexão inexistente, 400 corpo inválido sem tocar na conexão; JWKS 200 sem token, com token inválido e com token válido, `EC`/`P-256`/`ES256`/`sig`, sem `d`; `POST` no JWKS e `/.well-known/openid-configuration` 403. **CA-10:** PASS — Modulith verde; `openapi.json` regenerado; matriz de papéis verde. **Q-11:** PASS — sem `ARGOS_SIGNING_KEY` ou sem `ARGOS_HMAC_SECRET` fora de `local`/`test` a aplicação não sobe; PEM sem a chave pública, de outra curva, com chave pública trocada ou inválido é recusado sem ecoar o conteúdo. |
| Evidências disponíveis | Saída local de `./mvnw -B clean verify` (BUILD SUCCESS, 784 testes) e relatórios em `application/target/surefire-reports` (não versionados). Diferença do `openapi.json`: só descrições — JWKS (ES256, sem "Proposta"), heartbeat (encerrada e mais recente responde o estado; 403 "conexão de outro participante"; 409 "substituída"), `has_credentials`, `deadline` (CT-017), `hmac_key` (32 bytes, `hmac_key_reissued`), `proof_token` (ES256, em todo heartbeat autorizado), `HeartbeatResponse`, `Jwk`, `ProofTokenClaims` e `SignedBlacklist` (JCS, R‖S em base64url). Nenhum schema, rota, código de resposta ou campo mudou. |
| Teste manual (05/12) | Profile `local`, `java -jar` do `application`, PostgreSQL 16.6 e Keycloak do `argos-infra` (realm `argos-dev`), banco novo `argos_t15_manual` (V1 a V3 aplicadas), sem `ARGOS_SIGNING_KEY` e `ARGOS_HMAC_SECRET` (efêmeros; o log mostra só o `kid`). Tokens reais por authorization code + PKCE: `professor-a` (`argos-dashboard`), `participante-1` e `participante-2` (`argos-client`). Roteiro HTTP próprio, com a assinatura conferida em Python (`cryptography`), independente do código Java. **24/24 PASS:** JWKS público (`EC`/`P-256`/`ES256`, sem `d`), 200 com token, `POST` 403; antes do início, estado sem credenciais (aprovado e pendente); 403 para outro participante e para professor, 401, 404, 400; blacklist versão 1 (45 itens) assinada e conferida com a chave do JWKS sobre o JCS, adulteração recusada, assinatura gravada; token da prova ES256 com `kid`, `typ JWT` e claims corretas (`exp` = horário-limite + 10 min); chave HMAC de 32 bytes e um `hmac_key_reissued` `{"from_sequence":1}` sem a chave; com a versão vigente, nada além do token; `PATCH /deadline` refletido no heartbeat seguinte e no `exp`; 18 s sem heartbeat com a **detecção agendada real**: `offline`, um `participant_disconnected` (servidor, alerta, sem sequência, `ocorrido_em` = último sinal + 15,00 s), participação `confirmado`, pendente não monitorado; volta `online` com `participant_reconnected`; depois do `end`, `finished`/`ended` sem credenciais e nenhuma desconexão nova em 18 s. Log sem `ERROR` e sem PEM, token ou chave HMAC. Swagger (navegador) não usado; a latência exata da detecção não é medida, porque `recebido_em` dos eventos do servidor é igual a `ocorrido_em` (só se sabe que ficou abaixo de 18 s). |
| Defeitos encontrados | Durante a implementação: (1) o Boot 4 não gerencia a versão do `nimbus-jose-jwt` — a dependência explícita foi retirada, e o POM usa a transitiva; (2) com a cadeia nova, `ArgosApplicationTest` e a matriz esperavam o JWKS fechado — ajustados para a regra `PUBLIC` e para `/.well-known/openid-configuration` continuar 403; (3) um `@Max` no `blacklist_version` mudava o schema do contrato — retirado; (4) dois erros do próprio teste novo (nome do item e recuo do início da sessão no cenário da Q-14), corrigidos. (5) Na verificação final: a descrição de `exp` em `ProofTokenClaims` (exemplo da T05) ainda dizia que, com fim antecipado, o heartbeat entregaria um token com o fim real + 10 min, o que contradiz a Q-08; texto corrigido e `openapi.json` regenerado (só essa descrição mudou). Nenhum defeito em aberto. |
| Limitações | O cliente real (T24) ainda não chama o heartbeat, então "testado contra a peça real no Compose" e o NFR-29 do lado do cliente (rejeitar a lista adulterada) não foram verificados; a API só foi verificada pelo próprio teste, que faz o papel do cliente. A chave e o segredo efêmeros dos profiles `local` e `test` mudam a cada subida: tokens, assinaturas e chaves entregues antes de um reinício deixam de valer (registrado no log com o `kid`). A detecção roda a cada 1 s numa só instância; várias instâncias dependem do bloqueio da linha (Q-06), sem teste de concorrência entre instâncias. Q-01 a Q-14 e a P-01/P-02 ainda precisam entrar no `decisoes.md` e no `contratos/blacklist.md` do argos-infra. PR, CI e revisão pendentes. |

## 13. Definition of Done

- [x] Escopo implementado sem alterações fora da issue.
- [x] Todos os CA verificáveis atendidos.
- [x] Testes aplicáveis executados e registrados com evidência.
- [x] Rastreabilidade, documentação e decisões pendentes atualizadas.
- [ ] Compatibilidade, segurança e privacidade revisadas.
- [ ] Revisão e aprovação da equipe registradas.
