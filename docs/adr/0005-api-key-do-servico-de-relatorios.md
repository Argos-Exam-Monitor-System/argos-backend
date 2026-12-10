# ADR 0005 — API keys do Serviço de Relatórios nas rotas internas

- **Status:** Aceita (decisão `B5` do planejamento do backend, 01/12/2026, complementada por
  `0612-chaves-internas`)
- **Data do registro:** 2026-12-09
- **Escopo:** `application` (cadeias de segurança) e módulo `reports`; T51 (issue #16), T27
  (issue #22) e T43-backend (issue #25)

## Contexto

O Serviço de Relatórios (`argos-report`, `PL-D1`) gera os PDFs fora da API e precisa dos dados da
sessão e das participações. Os documentos formais e o C4 previam leitura do PostgreSQL em modo
somente leitura. O serviço não tem usuário humano: não há access token do Keycloak para ele, e as
rotas da dashboard exigem papel e dono da sessão.

## Alternativas consideradas

1. **Views `relatorio_*` e usuário do banco com `SELECT` só nelas** (opção (a) da `B5`): as views
   viram o contrato, mas o serviço continua acoplado ao PostgreSQL e às migrations deste
   repositório.
2. **Leitura direta das tabelas** (opção (b)): mais rápido no início, mas acopla o serviço ao
   esquema inteiro.
3. **Client credentials no Keycloak:** token de serviço com papel próprio; acrescenta um client, a
   renovação do token e a dependência do Keycloak na geração.
4. **Rotas internas da API com API key do serviço** (decidida): o contrato é HTTP e versionado no
   OpenAPI, e o serviço não toca o banco.

## Decisão

O Serviço de Relatórios busca os dados pelas rotas `/api/v1/internal/**` da API, autenticado por
API key própria no header `X-API-Key`, e não acessa o banco. Os prints continuam vindo direto do
MinIO, com credencial só de leitura, para não carregar a API.

Desde a T48 são duas chaves, ambas do Serviço de Relatórios e diferentes entre si, cada uma
valendo só nas próprias rotas (`0612-chaves-internas`):

| Variável na API | Rotas |
| --- | --- |
| `ARGOS_REPORT_DATA_API_KEY` | `GET /api/v1/internal/sessions/{id}/report-data` e `GET /api/v1/internal/sessions/{id}/participations/{participationId}/report-data` (T51) |
| `ARGOS_REPORT_RESERVATION_API_KEY` | `/api/v1/internal/reports/{report_id}/generation-reservation` e suas sub-rotas (T48) |

## Como foi implementada

- Cada conjunto de rotas tem uma `SecurityFilterChain` própria, de ordem anterior à do JWT
  (`ReportDataSecurityConfiguration` e `ReportReservationSecurityConfiguration`). Nelas o JWT é
  ignorado; a chave é comparada em tempo constante (`MessageDigest.isEqual`) e um header repetido é
  recusado.
- Chave errada ou ausente responde `401` com `WWW-Authenticate: ApiKey`. Chave não configurada
  responde `503`, sem abrir a rota; nas rotas de dados, a chave igual à da reserva também conta
  como não configurada.
- As demais rotas de `/api/v1/internal/**` continuam fechadas (`403`) com ou sem token.

## Consequências

- A troca de uma chave exige atualizar a API e o Serviço de Relatórios juntos; as chaves vêm do
  ambiente e nunca são versionadas.
- A chave não identifica um usuário: a autorização de quem pediu o relatório continua na rota
  pública (`POST /sessions/{id}/reports`), e as rotas internas só entregam dados de relatórios.
- O C4 ainda mostra o Serviço de Relatórios lendo o PostgreSQL. Vale a `BCK-B5`, e a divergência
  está registrada na página de arquitetura do `argos-infra`.

## Riscos e mitigação

- **Vazamento da chave:** dá leitura dos dados de relatório de qualquer sessão. As rotas internas
  respondem `404` no Nginx da produção e só valem na rede do Docker, a chave fica só no ambiente dos dois serviços e as duas
  finalidades usam chaves separadas para limitar o efeito.

## Fontes

- `ARGOS — Planejamento do argos-backend` (01/12/2026), decisão `B5`, páginas 4 e 7.
- [Registro de decisões](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/develop/docs/project/decisoes.md):
  `BCK-B5`, `0612-chaves-internas`, `PL-D1`.
- [SPEC-016](../specs/016-rotas-internas-dados-relatorio.md),
  [contrato da reserva](../specs/reserva-geracao-relatorio.md) e
  [ADR 0001 do argos-report](https://github.com/Argos-Exam-Monitor-System/argos-report/blob/develop/docs/adr/0001-servico-de-relatorios-separado.md).
