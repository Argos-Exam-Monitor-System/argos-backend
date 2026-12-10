# SPEC-030 — Presets: paginação, filtros, nome da cópia e exclusão na tela

## Metadados

| Campo | Valor |
| --- | --- |
| Identificador da spec | 030 (a 029 está proposta para a T23, ver o índice) |
| Issue | Sem issue aberta. Pedido do responsável em 10/12/2026 |
| Link da issue | A criar |
| Status | EM TESTES (decisões P-01 a P-04 tomadas pelo responsável em 10/12/2026) |
| Versão da especificação | 1.0.0 |
| Responsável | @Nathan1227n |
| Dependências | #10 (T12, catálogo e presets, integrada); SPEC-023 (paginação de `GET /sessions`, `023-Q-06`); argos-dashboard, página de presets (T17) |
| Branch | `feat/presets-paginacao-filtro-exclusao`, a partir de `origin/develop` (`5d99acd`), neste repositório e no argos-dashboard |
| Fontes documentais | `argos-infra/docs/project`: requisitos (RF-08 a RF-10, RN-20), decisões (`PT-PD-08`, `023-Q-06`), contrato de [blacklist](https://github.com/Argos-Exam-Monitor-System/argos-infra/tree/develop/docs/project/contratos/blacklist.md); SPEC-010 e SPEC-023 deste repositório |

## 1. Contexto

A página de presets da dashboard lista todos os presets de uma vez, sem busca. Com presets
compartilhados entre todos os professores (RN-20), a lista cresce e fica difícil achar um
preset. Além disso:

- editar o preset de outro autor cria uma cópia (RF-10), mas a cópia pode ficar com o mesmo
  nome do original, e a lista passa a mostrar dois presets iguais;
- a API já exclui o próprio preset (`DELETE /api/v1/presets/{id}`, SPEC-010, CT-110), mas a tela
  não oferece a exclusão, e não sabe quais presets são do usuário.

## 2. Objetivo

Paginar e filtrar a lista de presets na API e na tela, exigir um nome diferente do original na
cópia feita por edição e oferecer a exclusão do próprio preset na tela.

## 3. Escopo

Backend:

- `GET /api/v1/presets` paginado e com filtros (P-01, P-02).
- Campo `owned` em todo preset devolvido pela API (P-04).
- `PUT /api/v1/presets/{id}` no preset de outro autor com o nome igual ao do original: 422
  (P-03).
- Contrato OpenAPI regenerado.

Dashboard (argos-dashboard):

- Página de presets com busca por nome, filtro por autor, filtro por item do catálogo e
  paginação de 10 em 10. Editar e excluir são botões de ícone (lápis e lixeira), com o nome
  do preset no rótulo acessível.
- Edição do preset de outro autor com o nome sugerido `<nome do usuário> - <nome original>` e a
  validação do nome.
- Botão "Excluir" com confirmação só nos presets do usuário.
- Seleção de preset da nova sessão adaptada à resposta paginada.

## 4. Fora do escopo

- Unicidade de nome entre todos os presets (opção recusada em P-03).
- Mudança no nome da cópia feita por `POST /copy`, que continua com o sufixo " (cópia)"
  (SPEC-010, Q-07).
- Busca sem diferenciar acentos: exigiria a extensão `unaccent` e uma migração.
- Exclusão pela coordenação de presets de outros autores, e exclusão de presets do sistema.
- Auditoria das operações de preset (T52).

## 5. Rastreabilidade

| Tipo | Identificadores | Fonte/observação |
| --- | --- | --- |
| Requisitos funcionais | RF-08, RF-09, RF-10 | Requisitos |
| Regras de negócio | RN-20 | Requisitos |
| Decisões | `PT-PD-08` (exclusão lógica); `023-Q-06` (paginação) | Registro de decisões |
| Casos de teste | CT-010, CT-011, CT-110 (regressão) | Plano de testes |

## 6. Regras de negócio

| Regra | Origem |
| --- | --- |
| A lista de presets é paginada como `GET /sessions`: `page` ≥ 0 (padrão 0) e `size` de 1 a 200 (padrão 50); fora disso, 400. Página além do fim devolve `items` vazio com o `total_items` real. | P-01; `023-Q-06` |
| A ordem da lista é por nome, agora sem diferenciar maiúsculas, e, no empate, por id. Antes a ordem seguia o collation do banco, que no PostgreSQL de teste põe "Paginação 3" antes de "paginação 2". | SPEC-010, seção 7.2; ajuste desta spec |
| Filtro `q`: trecho contido no nome, sem diferenciar maiúsculas; espaços das pontas ignorados; vazio vale como ausente; mais de 150 caracteres, 400. `%`, `_` e `\` valem como texto. | P-02 |
| Filtro `author`: `mine` (do usuário do token), `system` (do sistema) ou `others` (de outros professores). Ausente, todos. Usuário ainda sem registro não tem presets: `mine` devolve vazio e `others` devolve todos os de professor. | P-02 |
| Filtro `catalog_item_id`: presets com ao menos um item desse item do catálogo. Id sem item, lista vazia. | P-02 |
| Os filtros se combinam (E). | P-02 |
| `owned` é `true` quando o usuário do token é o autor do preset. Preset do sistema nunca é `owned`. | P-04 |
| Editar o preset de outro autor, inclusive do sistema, com o nome igual ao do original (sem diferenciar maiúsculas, depois de tirar os espaços das pontas) devolve 422 com erro no campo `name`. Nada é gravado. | P-03 |
| O autor pode manter o nome ao editar o próprio preset. | SPEC-010 |
| A tela sugere `<nome do usuário> - <nome original>` (cortado em 150 caracteres) ao editar o preset de outro autor, e o usuário pode alterar. | P-03 |
| A tela mostra "Excluir" só quando `owned` é `true` e pede confirmação. A exclusão continua lógica e não muda as sessões já criadas. | P-04; `PT-PD-08` |

## 7. Requisitos técnicos

### 7.1 `GET /api/v1/presets`

Parâmetros opcionais: `q`, `author` (`mine`, `system`, `others`), `catalog_item_id` (UUID),
`page`, `size`. Resposta 200 com `{ items, page, size, total_items, total_pages }`, o mesmo
formato de `GET /sessions`. Erros: 400 para paginação, `author` ou `catalog_item_id`
inválidos, ou `q` longo demais.

A consulta usa `Specification` com só os critérios presentes (como a SPEC-023, Q-13) e carrega
os itens e os autores apenas dos presets da página.

### 7.2 Campo `owned`

Novo campo obrigatório `owned` (boolean) no schema `Preset`, em todas as respostas (lista,
consulta, criação, edição e cópia). Nas leituras, o usuário é resolvido por
`UserDirectory.findCurrentUser()`, sem registrá-lo (SPEC-011, seção 7.2).

### 7.3 Nome da cópia por edição

`EditPresetUseCase` rejeita, antes de gravar, a cópia cujo nome normalizado é igual ao do
original. O erro segue a SPEC-007, seção 7.7: 422 com
`errors: [{ "field": "name", "message": "altere o nome para criar a sua cópia" }]`.

### 7.4 Compatibilidade

`GET /api/v1/presets` deixa de devolver uma lista e passa a devolver uma página. O único
consumidor conhecido é o argos-dashboard, alterado na mesma entrega. A seleção de preset da
nova sessão pede `size=200`; com mais de 200 presets, só os 200 primeiros pela ordem de nome
aparecem no seletor (limitação registrada).

## 8. Critérios de aceitação

- **CA-01 — Paginação:** com 3 presets do usuário e `size=2`, a página 0 traz 2, a página 1
  traz 1, `total_items` = 3 (no filtro `mine`) e `total_pages` = 2; `size=0`, `size=201` e
  `page=-1` devolvem 400.
- **CA-02 — Busca:** `q` com parte do nome em outra caixa encontra o preset; `q=%` não encontra
  todos.
- **CA-03 — Autor:** `mine` traz só os do usuário; `system` só os dois do sistema; `others` traz
  os de outros professores e nenhum do usuário nem do sistema.
- **CA-04 — Item do catálogo:** `catalog_item_id` do ChatGPT traz os presets com esse item e não
  traz os outros.
- **CA-05 — `owned`:** o autor recebe `owned: true` no próprio preset; outro professor recebe
  `false`; o preset do sistema é `false`.
- **CA-06 — Nome da cópia:** `PUT` de B no preset de A com o mesmo nome (mesmo com outra caixa
  e espaços) devolve 422 no campo `name` e não cria preset; com outro nome, 201 como antes. A
  com o mesmo nome no próprio preset, 200.
- **CA-07 — Tela:** a dashboard filtra, pagina, sugere o nome da cópia, exige que ele mude e só
  oferece "Excluir" no preset do usuário, com confirmação.

## 9. Estratégia de testes

| Camada/tipo | Cenário | Caso oficial | Prioridade | Estado |
| --- | --- | --- | --- | --- |
| Integração | CA-01 a CA-06 com PostgreSQL (Testcontainers) | CT-010, CT-011 | Essencial | PASS |
| Regressão | Casos da SPEC-010 adaptados à página | CT-010, CT-011, CT-110, TRN-20 | Essencial | PASS |
| API/contrato | `OpenApiDocumentTest` com o contrato regenerado | — | Essencial | PASS |
| Segurança | Matriz de autorização com a lista paginada | — | Essencial | PASS |
| Dashboard | Testes de componente da página de presets e build, lint, format e testes | — | Importante | PASS |
| Manual | Página de presets no navegador, com a API real, em desktop e em tela estreita | CA-07 | Importante | A EXECUTAR |

## 10. Plano de implementação

- [x] Porta `PresetStore.findAvailable(filter, page, size)` com `Specification`.
- [x] `ListPresetsUseCase` paginado e com filtros; `owned` em `PresetDetails`.
- [x] Controller, DTO de página e campo `owned`; 422 do nome da cópia.
- [x] Testes de integração e regressão; OpenAPI regenerado.
- [x] Dashboard: serviço paginado, filtros, paginação, nome da cópia, exclusão e nova sessão.
- [ ] Verificação manual no navegador com a API real.

## 11. Dependências e decisões pendentes

| Item | Tipo | Efeito | Estado |
| --- | --- | --- | --- |
| P-01 · Paginação no backend | Decisão | `GET /presets` devolve página | APROVADA em 10/12 |
| P-02 · Filtros: nome, autor e item do catálogo | Decisão | Parâmetros `q`, `author`, `catalog_item_id` | APROVADA em 10/12 |
| P-03 · Backend exige nome diferente na cópia por edição e a tela sugere `<nome> - <original>` | Decisão | 422 no `PUT` | APROVADA em 10/12 |
| P-04 · Campo `owned` | Decisão | Tela sabe o que pode excluir | APROVADA em 10/12 |
| Registro no argos-infra | Dependência | P-01 a P-04 mudam o contrato da API e devem entrar em `decisoes.md` | PENDENTE |
| Issue | Dependência | Abrir a issue e ligar esta spec | PENDENTE |

## 12. Registro de implementação e validação

| Campo | Registro |
| --- | --- |
| Arquivos modificados | Backend: módulo `presets` (portas `PresetFilter`, `PresetPage` e `PresetStore`; `JpaPresetStore` e `PresetBlacklistRepository`; casos de uso de lista, consulta, criação, edição e cópia; `PresetDetails` e `PresetDetailsLoader`; `Preset.hasSameName`; `CopyNameUnchangedException`; controller, DTOs, mapper e `PresetProblems`), `PresetsApiIntegrationTest`, `ApiAuthorizationMatrixTest` e `docs/openapi/openapi.json`. Dashboard: `services/presets.ts`, `services/usePresets.ts`, `pages/PresetsPage.tsx`, `pages/PresetsPage.test.tsx`, `pages/SessionsPage.test.tsx`, `pages/SessionWorkflow.css`, `organisms/PresetForm.tsx` e `organisms/NewSessionForm.tsx` |
| Comandos executados | `./mvnw -pl application -am test -Dtest=PresetsApiIntegrationTest`; `./mvnw -pl application -am test -Dtest=OpenApiDocumentTest -Dargos.openapi.update=true`; `./mvnw -B clean verify`. Dashboard: `npm run build`, `npm run lint`, `npm run format:check`, `npm test` |
| Testes executados | Backend: 1021 testes no `clean verify` (20 em `PresetsApiIntegrationTest`, 6 deles novos da SPEC-030; 510 na matriz de autorização; 10 no contrato). Dashboard: 92 testes, 7 novos em `PresetsPage.test.tsx` |
| Resultados observados | Backend: `BUILD SUCCESS`, 0 falhas, 0 erros, 0 violações de Checkstyle, em 10/12/2026. Dashboard: build, lint e format sem erro; 92/92 testes PASS |
| Evidências disponíveis | Relatórios do Surefire em `*/target/surefire-reports`; saída local dos comandos |
| Defeitos encontrados | Na primeira execução, a ordem por nome seguia o collation do banco e diferenciava maiúsculas; corrigida com a ordem sem diferenciar maiúsculas. O CT-011 comparava a resposta vista por A com a vista por B, que agora diferem em `owned`; o teste passou a comparar a visão de B antes e depois |
| Limitações | Sem verificação manual no navegador com a API real. A busca não ignora acentos. O seletor de preset da nova sessão mostra só os 200 primeiros. P-01 a P-04 ainda não estão em `decisoes.md` do argos-infra |

## 13. Definition of Done

- [ ] Escopo implementado sem alterações fora da spec.
- [ ] Todos os CA verificáveis atendidos.
- [ ] Testes aplicáveis executados e registrados com evidência.
- [ ] Rastreabilidade, documentação e decisões pendentes atualizadas.
- [ ] Compatibilidade, segurança e privacidade revisadas.
- [ ] Revisão e aprovação da equipe registradas.
