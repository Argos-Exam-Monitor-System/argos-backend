# SPEC-012 — T16-backend · Vetor de teste HMAC (lado Java)

## Metadados

| Campo | Valor |
| --- | --- |
| Identificador da spec | 012 |
| Issue | #12 — T16-backend · Vetor de teste HMAC (lado Java) |
| Link da issue | https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/12 |
| Status | EM REVISÃO (implementado e testado com o vetor; PR, CI e revisão pendentes) |
| Versão da especificação | 1.0.0 |
| Responsável | @Nathan1227n |
| Sprint | Sprint 5 · 02/12 |
| Estimativa | 1 SP · Média · Backend |
| Dependências | #6 (T05, PR #31 integrado: schema `ClientEvent` e `EventClassification` no OpenAPI). Par no cliente: argos-client#8 (T16-client, @murlokfs), aberta |
| Branch | `feat/vetor-hmac`, a partir de `origin/develop` (`941d421`) |
| Fontes documentais | [`argos-infra/docs/project`](https://github.com/Argos-Exam-Monitor-System/argos-infra/tree/develop/docs/project) no commit `2aa412b` (o `fcd3938` mais o PR #33 do argos-infra, que trouxe o vetor): registro de decisões (`T16`, `0412-HMAC`, `0412-classification`, `PT-PD-01`, `PT-PD-06`), [eventos e integridade](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/develop/docs/project/contratos/eventos-e-integridade.md#forma-canônica-do-hmac), [vetor-hmac.json](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/develop/docs/project/contratos/vetor-hmac.json), glossário ("Chave HMAC"), DER rev. 3 (`eventos.assinatura char(64)`) e Plano de Testes 5.6 (NFR-21). Locais: SPEC-006 (schema `ClientEvent`) |

As fontes oficiais são as de `argos-infra/docs/project` (`0312-Q15`, `0312-Q17`). Tudo o que
não está na issue, no registro de decisões ou no contrato de eventos e integridade está marcado
como **Proposta** e listado na seção 11.

**Aprovação (04/12/2026).** O Murilo confirmou que a forma canônica é a da issue e que ele gera o
`vetor-hmac.json` no cliente; o backend copia o arquivo (PD-01 resolvida; Q-01 a Q-03 retiradas).
O responsável aprovou PD-03 e as Propostas Q-04 a Q-08. A Q-04 não foi confirmada pelo Murilo: o
vetor do cliente é que vai confirmá-la, e qualquer divergência volta para esta spec.

**Vetor (04/12/2026).** O Murilo publicou o vetor no argos-infra, em
`docs/project/contratos/vetor-hmac.json` (PR #33, commit `c6221ee`), e o contrato de eventos e
integridade passou a apontar para ele. O backend guarda a cópia idêntica em `docs/vetor-hmac.json`.

## 1. Contexto

O cliente assina cada evento com um HMAC encadeado: o HMAC de um evento cobre o HMAC do evento
anterior, de modo que remover ou alterar um evento da fila local quebra a cadeia (RNF-21). A API
vai conferir essa cadeia na recepção (T20). Para que a conferência funcione, o Java da API e o
Rust do cliente e do argos-evidence precisam produzir exatamente os mesmos bytes de mensagem e o
mesmo HMAC.

A forma canônica foi fechada com o Murilo em 03/12 (`T16`) e completada em 04/12 (`0412-HMAC`,
`0412-classification`). O vetor de teste fica no argos-infra
(`docs/project/contratos/vetor-hmac.json`): chave, 3 eventos encadeados, a mensagem canônica de
cada um e os HMACs esperados. Cliente, backend e argos-evidence guardam uma cópia idêntica em
`docs/vetor-hmac.json` e rodam o mesmo teste. O registro de decisões ainda lista o arquivo em
aberto: "falta copiá-lo nos três repositórios".

No backend, o módulo `events` ainda não tem código de domínio (só a entidade `Evento` da T06), e
o schema `ClientEvent` da T05 diz que "a forma canônica é da T16 (#12)".

## 2. Objetivo

Ter no backend o cálculo do HMAC encadeado de um evento do cliente, seguindo a forma canônica, e
um teste JUnit que prova, com o `docs/vetor-hmac.json` comum aos três repositórios, que o Java
chega aos mesmos HMACs esperados.

## 3. Escopo

- Montagem da mensagem canônica de um evento (12 campos, na ordem do contrato, separados por
  `\n`) e cálculo do HMAC-SHA256 em hex minúsculo, com a chave em base64.
- Serialização de `data` em JSON canônico (RFC 8785).
- Cópia byte a byte de `argos-infra/docs/project/contratos/vetor-hmac.json` em `docs/vetor-hmac.json`.
- Teste JUnit que lê o vetor e confere a mensagem e o HMAC de cada evento.
- Testes unitários das regras da forma canônica e do JSON canônico.
- Registro do resultado do caso NFR-21 (base) nesta spec.

## 4. Fora do escopo

- Conferência do HMAC e da sequência nos eventos recebidos, eventos `event_chain_broken` e
  `client_restarted_offline` (T20).
- Rota de recepção de eventos, fila `api.eventos.processar` e persistência de eventos (T20).
- Geração, entrega e reentrega da chave HMAC e o evento `hmac_key_reissued` (T15).
- Encadeamento depois da troca de chave ou depois de eventos sem HMAC (reinício sem rede,
  `PT-PD-06`): é regra de conferência da T20 e de geração da T24 (ver PD-02).
- Assinatura da blacklist em ES256 sobre JSON canônico (`API-Q-07`, T15), mesmo que reaproveite
  o JSON canônico desta spec.
- Gerar o vetor e copiá-lo para o argos-client e o argos-evidence (T16-client, @murlokfs) e
  atualizar o registro de decisões no argos-infra.

## 5. Rastreabilidade

| Tipo | Identificadores aplicáveis | Fonte/observação |
| --- | --- | --- |
| Requisitos funcionais | Nenhum diretamente | O HMAC é base para RF-22 e para a conferência da T20 |
| Requisitos não funcionais | RNF-21 (integridade dos eventos) | Issue; Plano de Testes 5.6, seção 12 |
| Regras de negócio | Nenhuma diretamente | |
| Decisões | `T16`, `0412-HMAC`, `0412-classification`, `PT-PD-01`, `PT-PD-06` | decisoes.md, `fcd3938` |
| Casos de uso | Nenhum diretamente | |
| Casos de teste | NFR-21 (base) | Issue. O resultado completo do NFR-21 (lacuna ou assinatura inválida sinalizada ao professor) depende da T20 |

## 6. Regras de negócio

Regras oficiais (contrato [eventos e integridade](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/develop/docs/project/contratos/eventos-e-integridade.md#forma-canônica-do-hmac), `fcd3938`):

- **R-01.** A mensagem é a junção, nesta ordem e separados por `\n`, de: `hmac_anterior`, `id`,
  `connection_id`, `sequence`, `occurred_at`, `type`, `classification`, `blacklist_item`,
  `blacklist_version`, `data`, `evidence_id` e `evidence_sha256` (`T16`, `0412-HMAC`).
- **R-02.** Campo ausente entra como texto vazio. `evidence_id` e `evidence_sha256` entram vazios
  quando o evento não tem print.
- **R-03.** `classification` entra com o valor do JSON, `record` ou `alert`, nunca com o valor do
  banco (`registro`/`alerta`) (`0412-classification`).
- **R-04.** `occurred_at` em UTC, com `Z` e sem milissegundos.
- **R-05.** `data` em JSON canônico (RFC 8785).
- **R-06.** A `sequence` começa em 1. No primeiro evento, `hmac_anterior` são 64 zeros.
- **R-07.** HMAC-SHA256 com a chave decodificada do base64; resultado em hexadecimal minúsculo.
- **R-08.** O vetor `contratos/vetor-hmac.json` tem a chave, 3 eventos encadeados, a mensagem
  canônica de cada um e os HMACs esperados. Cliente, backend e argos-evidence guardam uma cópia
  idêntica em `docs/vetor-hmac.json` e rodam o mesmo teste.
- **R-09.** Eventos do servidor não têm sequência nem HMAC (`PT-PD-01`); o cálculo vale só para
  eventos do cliente.

Detalhes que o contrato não fixa e que podem fazer o Java e o Rust divergirem. **Proposta Q-04**:

- **P-01.** A mensagem é codificada em UTF-8, sem `\n` no fim (11 separadores para 12 campos).
- **P-02.** `id`, `connection_id` e `evidence_id`: UUID em minúsculas, com hífens (36 caracteres),
  como o `UUID.toString()` do Java e o `Display` do crate `uuid`.
- **P-03.** `sequence` e `blacklist_version`: inteiro em decimal, sem zeros à esquerda nem sinal.
- **P-04.** `occurred_at`: `yyyy-MM-ddTHH:mm:ssZ`. Se o instante tiver fração de segundo, ela é
  **truncada** (não arredondada).
- **P-05.** `null` no JSON vale o mesmo que campo ausente: texto vazio. `data` ausente também vira
  texto vazio; `data` vazio (`{}`) vira `{}`.
- **P-06.** `type` e `blacklist_item` entram literalmente, sem escape. `evidence_sha256` e
  `hmac_anterior` em hex minúsculo (o OpenAPI já exige `[0-9a-f]{64}`).
- **P-07.** JSON canônico conforme a RFC 8785: chaves de objeto ordenadas pelas unidades UTF-16
  (`String.compareTo` do Java), sem espaços, strings com o escape mínimo da seção 3.2.2.2
  (`\"`, `\\`, `\b`, `\f`, `\n`, `\r`, `\t` e `\u00xx` minúsculo nos demais controles; o resto
  literal, inclusive acentos e emoji), números como IEEE 754 de precisão dupla escritos pela
  regra do ECMAScript (`1.0` vira `1`, `0.5` fica `0.5`, `1e21` vira `1e+21`), `true`, `false` e
  `null` literais. `NaN` e infinitos são recusados.

## 7. Requisitos técnicos

### 7.1 Componentes (Proposta Q-06)

No módulo `events`, pacote `br.edu.argos.events.domain.integrity`, classes Java sem Spring e sem
dependência nova:

| Classe | Responsabilidade |
| --- | --- |
| `CanonicalJson` | Serializa em JSON canônico (RFC 8785) uma árvore de `Map<String, ?>`, `List<?>`, `String`, `Number`, `Boolean` e `null`, que é o tipo de `data` no `ClientEvent` (`Map<String, Object>`). Tipos fora dessa lista e números não finitos lançam `IllegalArgumentException`. |
| `EventHmacInput` | Record com os 11 campos do evento que entram no HMAC, nos tipos do `ClientEvent` (UUID, `Long`, `Instant`, `String`, `Integer`, `Map`), e `classification` como enum com o valor do JSON (`record`/`alert`). Todos os campos aceitam `null`. |
| `EcmaScriptNumber` | Uso interno do `CanonicalJson`: escreve o `double` pela regra do ECMAScript a partir do decimal mais curto do `Double.toString` (Java 19+), trocando por um dígito quando o ECMAScript o usaria (ex.: `5e-324`). |
| `EventChainHmac` | `GENESIS` (64 zeros); `canonicalMessage(hmacAnterior, input)` devolve a mensagem em texto; `compute(chaveBase64, hmacAnterior, input)` devolve o HMAC em hex minúsculo. |

Nada vai para `events :: api`: o único consumidor previsto é a T20, no próprio módulo. Não há
nova aresta entre módulos nem mudança na matriz de dependências.

### 7.2 Validação

- `hmacAnterior` precisa ser 64 caracteres `[0-9a-f]`; senão `IllegalArgumentException`.
- A chave precisa ser base64 padrão (RFC 4648, alfabeto `+/`) e não vazia; senão
  `IllegalArgumentException`, sem a causa original (que pode citar um caractere da chave). O
  tamanho da chave é da T15 e não é conferido aqui.
- A obrigatoriedade dos campos (`id`, `sequence` etc.) já é validada no `ClientEvent` (T05) e
  será aplicada na recepção (T20); o cálculo segue a R-02 para qualquer campo nulo.

### 7.3 Segurança e privacidade

- A chave só é usada em memória; o cálculo não registra chave, mensagem nem `data` em log.
- O vetor tem só dados sintéticos (conferido na cópia): chave com os bytes `0x00` a `0x1f`, ids
  fictícios, caminho com o usuário genérico `aluno`, nomes de exemplo e hash de print fictício.

### 7.4 Arquivo `docs/vetor-hmac.json`

Cópia byte a byte de `argos-infra/docs/project/contratos/vetor-hmac.json` (commit `2aa412b`),
SHA-256 do arquivo `ec8b686582fc03fbfec4e65def48d1f9191a336936b302acf3c6d478f8f2b87c`. Formato do
Murilo: `descricao`, `chave_base64` e `casos`, cada caso com `evento` (campos do `ClientEvent` sem
o `hmac`; campo ausente fica fora do objeto), `hmac_anterior`, `mensagem_canonica` e `hmac`.

| `sequence` | `type` | `classification` | O que exercita |
| --- | --- | --- | --- |
| 1 | `monitoring_started` | `record` | 64 zeros; `blacklist_item`, `blacklist_version`, `evidence_id` e `evidence_sha256` ausentes; `data` vazio (`{}`) |
| 2 | `process_started` | `alert` | Item e versão da blacklist; print (`evidence_id` e `evidence_sha256`); `data` fora de ordem, com barra invertida, `false` e inteiro |
| 3 | `window_focus_changed` | `record` | `blacklist_version` sem item; `data` com acentos, travessão e aspas no título |

Q-04 confirmada pelo vetor: P-01 (UTF-8, sem `\n` no fim), P-02 (UUID minúsculo), P-03, P-05
para campo ausente, P-06 e, da P-07, a ordem das chaves, o escape de aspas e barra invertida,
texto fora do ASCII literal, inteiros, `false` e `{}`. O vetor não exercita a fração de segundo
(P-04), `null` explícito (P-05), números decimais nem caracteres de controle (P-07): essas regras
continuam Proposta, cobertas só pelos testes unitários do backend (ver seção 11).

## 8. Critérios de aceitação

- **CA-01 — Vetor comum:** Dado o `docs/vetor-hmac.json`, quando o teste JUnit roda, então, para
  cada um dos 3 eventos, a mensagem canônica e o HMAC calculados pelo Java são iguais aos do
  arquivo (`mensagem_canonica` e `hmac`), cada `hmac_anterior` é o `hmac` do evento anterior
  (64 zeros no primeiro), a `sequence` começa em 1 e os eventos só têm campos da forma canônica.
- **CA-02 — Ordem e separadores:** Dado um evento com os 12 campos, a mensagem tem os campos na
  ordem do R-01, separados por 11 `\n`, sem `\n` no fim.
- **CA-03 — Campos ausentes:** Dado um registro sem `blacklist_item`, `evidence_id` e
  `evidence_sha256`, essas posições ficam vazias e a mensagem mantém os 11 separadores.
- **CA-04 — Classificação:** `record` e `alert` entram como no JSON; nenhum valor do banco
  (`registro`/`alerta`) aparece na mensagem.
- **CA-05 — Horário:** `occurred_at` com fração de segundo, ou dado fora de UTC, sai em UTC com
  `Z` e sem fração.
- **CA-06 — JSON canônico:** `data` sai conforme a RFC 8785 nos exemplos da própria RFC (ordem
  de chaves, escape de strings e números), e `NaN`, infinitos e tipos não JSON são recusados.
- **CA-07 — Alteração detectável:** Alterar qualquer um dos 12 campos de um evento do vetor muda o
  HMAC, e alterar o HMAC de um evento muda o HMAC do seguinte.
- **CA-08 — Entradas inválidas:** `hmac_anterior` fora do formato ou chave que não é base64
  lançam `IllegalArgumentException` sem expor a chave na mensagem.

## 9. Estratégia de testes

Q-07 (aprovada): os testes ficam em `application/src/test/java/br/edu/argos/events/...`, como os
testes do domínio de presets, e não sobem contexto Spring nem banco.

| Camada/tipo | Cenário | Caso oficial | Prioridade | Estado |
| --- | --- | --- | --- | --- |
| Unitário | Vetor comum `docs/vetor-hmac.json` (CA-01), `EventHmacVectorTest` | NFR-21 (base) | Essencial | PASS |
| Unitário | Ordem, separadores, ausentes, classificação e horário (CA-02 a CA-05), com HMACs esperados calculados no Python | NFR-21 (base) | Essencial | PASS |
| Unitário | JSON canônico com os exemplos da RFC 8785, seções 3.2.3 e 3.2.4 e apêndice B (CA-06) | — | Essencial | PASS |
| Negativo | Alteração de cada campo e da cadeia muda o HMAC (CA-07) | NFR-21 (base) | Essencial | PASS |
| Negativo | `hmac_anterior` e chave inválidos (CA-08) | — | Importante | PASS |
| Regressão | `./mvnw clean verify` completo | — | Essencial | PASS |

**Integração com Testcontainers: não aplicável nesta task (PD-03, aprovada).** O NFR-21 (base) é um
cálculo puro, sem banco, HTTP nem fila. O teste de integração do NFR-21 completo (evento alterado
ou removido sinalizado ao professor) depende da recepção e da conferência, que são da T20.

## 10. Plano de implementação

- [x] Escrever os testes da forma canônica e do JSON canônico (CA-02 a CA-08).
- [x] Implementar `CanonicalJson`, `EcmaScriptNumber`, `EventHmacInput` e `EventChainHmac` em
      `events`.
- [x] Ajustar a descrição do campo `hmac` no `ClientEvent` e regenerar `docs/openapi/openapi.json`
      (Q-08).
- [x] `./mvnw spotless:apply` e `./mvnw clean verify`.
- [x] Copiar o vetor do argos-infra para `docs/vetor-hmac.json`, escrever o teste do vetor
      (CA-01), rodar `clean verify` e registrar o NFR-21 (base).
- [x] Preencher a seção 12 e atualizar o índice.

## 11. Dependências e decisões pendentes

| Item | Tipo | Efeito | Estado |
| --- | --- | --- | --- |
| PD-01 — Quem gera o vetor | Decisão com o Murilo (T16-client) | O Murilo gerou o vetor no argos-infra (PR #33) e o backend copiou (04/12) | RESOLVIDA |
| PD-02 — Encadeamento depois de troca de chave e depois de eventos sem HMAC | Decisão (T15, T20, T24) | Fora desta task; o contrato não diz qual `hmac_anterior` usar depois de `hmac_key_reissued` nem depois de eventos sem HMAC (`PT-PD-06`). O cálculo desta spec recebe o `hmac_anterior` pronto e não decide isso | PENDENTE (registrar para a T20) |
| PD-03 — Testcontainers | Decisão do responsável | Testes unitários; não há integração a testar (seção 9) | RESOLVIDA (04/12) |
| Q-01 a Q-03 — Geração, formato e conteúdo do vetor | Proposta | Retiradas: são do cliente (PD-01) | RETIRADAS |
| Q-04 — Detalhes da forma canônica (P-01 a P-07) | Proposta | Aprovada pelo responsável. O vetor confirma P-01, P-02, P-03, P-06 e parte de P-05 e P-07 (seção 7.4). Fração de segundo (P-04), `null` explícito, números decimais e caracteres de controle não estão no vetor; precisam entrar no contrato do argos-infra, e de preferência num caso do vetor, para o Rust e o Java não divergirem | APROVADA (parte a confirmar com o Murilo) |
| Q-05 — JSON canônico próprio, sem biblioteca nova | Proposta | Implementação própria sobre os tipos de `data`, testada com os exemplos da RFC 8785. Alternativa: `io.github.erdtman:java-json-canonicalization` (referência da RFC), que acrescenta dependência | APROVADA (04/12) |
| Q-06 — Local e forma do código (seção 7.1) | Proposta | `events/domain/integrity`, classes sem Spring, nada em `api/` | APROVADA (04/12) |
| Q-07 — Testes no módulo `application`, sem contexto Spring | Proposta | Segue o padrão atual (os módulos funcionais não têm testes próprios) | APROVADA (04/12) |
| Q-08 — Descrição do campo `hmac` no OpenAPI | Proposta | Trocar "A forma canônica é da T16 (#12)" por um texto que aponta para o contrato de eventos e integridade. Só documentação; sem mudança de schema | APROVADA (04/12) |
| Observação — `hmac` obrigatório no `ClientEvent` | Para a T20 | O schema exige `hmac` (`@NotNull`), mas `PT-PD-06` aceita eventos sem HMAC depois de reinício sem rede. Fica registrado para a T20 | INFORMATIVO |
| Observação — registro de decisões do argos-infra | Para depois do merge | A linha "Arquivo `vetor-hmac.json`" em "Em aberto" ("falta copiá-lo nos três repositórios") deve ser atualizada quando cliente e argos-evidence também tiverem a cópia | INFORMATIVO |

## 12. Registro de implementação e validação

Primeira parte em 04/12/2026 (tarde), sem o vetor; segunda parte em 04/12/2026 (noite), com o
vetor publicado pelo Murilo no argos-infra.

| Campo | Registro |
| --- | --- |
| Arquivos modificados | Novos: `events/src/main/java/br/edu/argos/events/domain/integrity/{CanonicalJson,EcmaScriptNumber,EventHmacInput,EventChainHmac}.java`; `application/src/test/java/br/edu/argos/events/domain/integrity/{CanonicalJsonTest,EventChainHmacTest,EventHmacVectorTest}.java`; `docs/vetor-hmac.json` (cópia do argos-infra); esta spec. Alterados: `ConnectionDtos.java` (só a descrição do `hmac`), `docs/openapi/openapi.json` (regenerado; muda só essa descrição) e `docs/specs/README.md` |
| Comandos executados | `./mvnw -B -pl application -am test -Dtest='CanonicalJsonTest,EventChainHmacTest,OpenApiDocumentTest' -Dsurefire.failIfNoSpecifiedTests=false -Dargos.openapi.update=true`; `git show origin/develop:docs/project/contratos/vetor-hmac.json > docs/vetor-hmac.json` (no argos-infra, `2aa412b`); `./mvnw -B -pl application -am test -Dtest='EventHmacVectorTest,EventChainHmacTest,CanonicalJsonTest' -Dsurefire.failIfNoSpecifiedTests=false`; `./mvnw -B spotless:apply`; `./mvnw -B clean verify` (JDK 21.0.11) |
| Testes executados | `EventHmacVectorTest` (4: cadeia e sequência do vetor, só campos da forma canônica, mensagem canônica e HMAC dos 3 eventos); `CanonicalJsonTest` (31: exemplos da RFC 8785 seções 3.2.3 e 3.2.4, 24 números do apêndice B, tipos Java, literais, recusas); `EventChainHmacTest` (19: ordem e separadores, HMAC esperado, 64 zeros, ausentes, `data` vazio e ausente, classificação, horário truncado e com fuso, alteração de cada campo e da cadeia, `hmac_anterior` e chave inválidos); suíte completa |
| Resultados observados | Testes do HMAC: 54 testes, 0 falhas, `BUILD SUCCESS`. `clean verify` final: Spotless e Checkstyle sem violações (0 violações em todos os módulos), 727 testes, 0 falhas, 0 erros, 0 ignorados, `BUILD SUCCESS` em 56,7 s, terminado em 2026-12-04T21:13:18-03:00. As linhas `ERROR` no log vêm de testes que provocam erro de propósito (`ApiErrorHandlingTest`, `IssuerRequiredTest`). **NFR-21 (base): PASS** |
| Evidências disponíveis | Saída do `clean verify` nesta execução local. Cópia conferida com `cmp` e SHA-256 `ec8b6865…f8f2b87c`. O vetor foi conferido também por uma implementação independente em Python 3.12 (`hmac`, `hashlib`, `json`): mensagem e HMAC iguais nos 3 casos. Teste de mutação: com um caractere do `hmac` do caso 2 alterado, o `EventHmacVectorTest` falhou (2 falhas); o arquivo foi restaurado e o hash conferido. Os HMACs esperados do `EventChainHmacTest` também vêm do Python |
| Defeitos encontrados | Nenhum |
| Limitações | O vetor não exercita a fração de segundo, `null` explícito, números decimais nem caracteres de controle (seção 7.4); essas regras estão só nos testes unitários do backend e ainda precisam entrar no contrato. O resultado em Rust (T16-client) não foi verificado aqui. Testcontainers não se aplica (PD-03). O NFR-21 completo depende da T20. Caso ainda não marcado na issue; CI e revisão pendentes |

## 13. Definition of Done

- [x] Escopo implementado sem alterações fora da issue.
- [x] Todos os CA verificáveis atendidos.
- [x] Testes aplicáveis executados e registrados com evidência.
- [x] Rastreabilidade, documentação e decisões pendentes atualizadas.
- [x] Compatibilidade, segurança e privacidade revisadas.
- [ ] Teste do vetor passando também no cliente (T16-client).
- [ ] Revisão e aprovação da equipe registradas.
