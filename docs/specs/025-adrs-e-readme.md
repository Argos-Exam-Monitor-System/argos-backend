# Spec 025 — T43-backend · ADRs e README

## Metadados

| Campo | Valor |
| --- | --- |
| Identificador da spec | 025 |
| Issue | #25 — T43-backend · ADRs e README |
| Link da issue | https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/25 |
| Status | EM REVISÃO (executada a pedido do responsável, sem aprovação prévia da spec; tarefa só de documentação) |
| Versão da especificação | 1.0.0 |
| Responsável | Nathan (`@Nathan1227n`) |
| Dependências | argos-infra#12 (T34, CLOSED) |
| Fontes documentais | Issue #25; `ARGOS — Planejamento do argos-backend` (01/12/2026, decisões `B1` a `B9`, PDF externo); [registro de decisões](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/develop/docs/project/decisoes.md) (`0312-Q15` a `0312-Q17`, `PL-D1`, `PL-D3`, `BCK-B5`, `BCK-B6`); [glossário](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/develop/docs/project/glossario.md) |

## 1. Contexto

A especificação do integrador cobra pelo menos cinco ADRs e um README completo. O planejamento do
backend de 01/12 mandou as regras da `B3` para o "ADR da T43" e decidiu `B4`, `B5` e `B6`, que
ainda não tinham ADR. O README e o `AGENTS.md` descreviam a fundação de novembro ("os módulos de
negócio ainda não implementam funcionalidades"), e as ADRs 0001 e 0002 continuavam como Proposta.

A `0312-Q17` removeu o `docs/reference` em favor do `argos-infra/docs/project`; a remoção entrou no
`develop` pelo commit `3849fa5` (04/12), mas specs antigas ainda apontavam para arquivos de lá.

## 2. Objetivo

Decisões da API registradas em ADRs e README que permita rodar, configurar e testar a API sem
consultar outra fonte, apontando para `argos-infra/docs/project` como fonte de verdade.

## 3. Escopo

- README e `AGENTS.md` apontando para `argos-infra/docs/project`; `docs/reference` removido.
- "Dispositivos" trocado por "computadores" no README, no `AGENTS.md` e em
  `docs/architecture/modules.md` (glossário).
- ADRs: 0001 (monólito modular) e 0002 (Boot 4 e JPA, T49) revisadas; novas 0003 (comunicação
  entre módulos, `B3`), 0004 (SSE, `B4`), 0005 (API key do Serviço de Relatórios, `B5`) e 0006
  (token da prova, `B6`).
- Revisão das ADRs do Serviço de Evidências e do Serviço de Relatórios.
- README completo: rodar, perfis, Swagger e testes.

## 4. Fora do escopo

- Mudança de código, contrato, migration, CI ou configuração.
- Texto definitivo do aviso de monitoramento (`0312-aviso`, ligado à T43 no registro de decisões):
  pertence à T10 e às T43 do cliente e da dashboard; a API não exibe o aviso.
- Escrever a ADR do Serviço de Evidências: é da T43-evidence (argos-evidence#5).
- Alterar documentos de outros repositórios. O parecer sobre a ADR do argos-report fica nesta spec
  e vai para o repositório dele só quando o responsável autorizar.

## 5. Rastreabilidade

| Tipo | Identificadores aplicáveis | Fonte/observação |
| --- | --- | --- |
| Decisões | `B3`, `B4`, `B5`, `B6`, `PL-D1`, `PL-D3`, `BCK-B5`, `BCK-B6`, `0312-Q15`, `0312-Q16`, `0312-Q17`, `0612-chaves-internas` | Planejamento do backend e registro de decisões |
| Requisitos e casos de teste | Não aplicável | Tarefa de documentação; nenhum comportamento muda |

## 6. Decisões tomadas nesta tarefa

- **Status das ADRs.** As ADRs 0001 e 0003 a 0006 ficam como **Aceita** porque registram decisões
  já tomadas pela equipe (planejamento de 01/12, marcadas "Decidido", e o registro de decisões), e a
  0002 pela `PL-D3`. O índice de ADRs explica que o texto ainda passa pela revisão do PR. Se a
  equipe preferir manter Proposta até a revisão, basta trocar o status sem mexer no conteúdo.
- **ADRs aceitas não são reescritas.** A 0001 ganhou uma seção "Revisão de 09/12/2026" com o que
  mudou (módulos novos, `PL-D1`, RabbitMQ e MinIO), mantendo o texto original.
- **Desvio documentado na 0003.** A `B3` previa a externalização do Modulith para
  `api.relatorios.gerar`; a T27 usou a alternativa que a própria `B3` admitia (ouvinte do registro
  com confirmação do broker, `022-P-03`). A ADR registra o porquê.
- **README.** Reescrito no formato do README do `argos-infra`, a pedido do responsável: visão
  geral, o que a API oferece, arquitetura, documentação, desenvolvimento, testes, produção e
  segurança. Os detalhes (perfis, variáveis, Swagger, segurança, integrações, rotinas, testes,
  Docker, módulos e limitações) foram para o [guia de desenvolvimento](../desenvolvimento.md). A
  lista exaustiva de classes de teste, que estava desatualizada, virou uma tabela por tipo.
- **`.env.example`.** Novo, a pedido do responsável, só com as `DB_*`, as únicas sem as quais a
  API não sobe no perfil `local`. As demais variáveis, opcionais no `local`, ficam na tabela do
  guia de desenvolvimento. O README passa a usá-lo.
- **Links para o `docs/reference`.** As specs 001, 009 e 010 passam a apontar para o Plano de Testes
  e o DBML do `argos-infra`. A spec 006 aponta para a última versão do `pending-decisions.md` no
  histórico do Git (commit `8633e85`), porque a numeração PD-xx do repositório não foi migrada.

## 7. Revisão das ADRs dos outros serviços

### Serviço de Evidências (argos-evidence)

**BLOCKED.** O argos-evidence ainda não tem ADR (`docs/` só tem `specs/` e o vetor HMAC). A ADR
"que justifica o serviço separado (revisado pelo Nathan)" é escopo da T43-evidence
(argos-evidence#5, OPEN, responsável `@murlokfs`). A revisão fica pendente até ela existir.

### Serviço de Relatórios (argos-report, ADR 0001)

Parecer sobre `docs/adr/0001-servico-de-relatorios-separado.md` (integrado no `develop` pelo PR #20):

| # | Tipo | Observação |
| --- | --- | --- |
| R-01 | Conferido | Contexto, decisão e consequências batem com `PL-D1`, `BCK-B5`, `0612-chaves-internas`, `0612-reservas` e `0612-bucket-temporario`, com RNF-16, RNF-35 e RNF-36 e com a implementação da API (rotas internas, reserva e `api.relatorios.*`). A divergência do C4 está registrada na página de arquitetura do `argos-infra`, como a ADR diz. Os links relativos e a âncora `#evidências-do-jar-e-do-rpt-009` existem. |
| R-02 | Sugestão | Status: a decisão já foi tomada (`PL-D1`). Pode passar a "Aceita (`PL-D1`, 30/11/2026)", como as ADRs do backend. Os campos de metadados estão sem dois-pontos (`**Status** proposta...`). |
| R-03 | Sugestão | Alternativas: falta a geração síncrona, na própria requisição da API, que é a mais simples e é descartada pelo RNF-16. Vale uma linha na tabela. |
| R-04 | Ajuste | "A recuperação de `failed` sem confirmação e a limpeza de versões temporárias permanecem pendentes" não aparece na seção "Em aberto" do registro de decisões. Registrar lá ou citar onde a pendência está (spec da T48). |
| R-05 | Sugestão | Depois do merge desta tarefa, citar a [ADR 0005](../adr/0005-api-key-do-servico-de-relatorios.md) do backend ao falar das chaves internas. |

Conclusão: a ADR está correta e pode ser aprovada com os ajustes R-02 a R-04.

## 8. Critérios de aceitação

- **CA-01:** README e `AGENTS.md` apontam para `argos-infra/docs/project` e não há link para
  `docs/reference` no repositório.
- **CA-02:** "dispositivo" não aparece no README, no `AGENTS.md`, em `docs/architecture/` nem nas ADRs.
- **CA-03:** Há pelo menos cinco ADRs, cada uma com status, contexto, alternativas, decisão,
  consequências e fontes, e o índice lista todas.
- **CA-04:** O README e o guia de desenvolvimento cobrem rodar (local e Docker), perfis, variáveis, Swagger e testes, e cada
  afirmação confere com o código e com o `argos-infra`.
- **CA-05:** ADRs revisadas por outra pessoa e PR revisado (critério de pronto da issue).

## 9. Estratégia de testes

| Camada/tipo | Cenário | Caso oficial | Prioridade | Estado |
| --- | --- | --- | --- | --- |
| Documentação | Links relativos dos arquivos alterados resolvem para arquivos existentes | — | Essencial | PASS |
| Documentação | Busca por `docs/reference`, `../reference/` e "dispositivo" | — | Essencial | PASS |
| Documentação | `git diff --check` | — | Essencial | PASS |
| Regressão | `./mvnw spotless:check` (nenhum arquivo Java alterado) | — | Importante | PASS |
| Revisão | ADRs e PR revisados por outra pessoa | — | Essencial | A EXECUTAR |

## 10. Plano de implementação

- [x] Remover o `docs/reference` local e corrigir os links que apontavam para ele.
- [x] Trocar os termos em desuso (glossário).
- [x] Revisar as ADRs 0001 e 0002; escrever 0003 a 0006; atualizar o índice.
- [x] Reescrever o README; atualizar `AGENTS.md` e `modules.md`.
- [x] Revisar a ADR do argos-report; registrar o bloqueio da do argos-evidence.
- [ ] Revisão por outra pessoa, PR e integração.

## 11. Registro de implementação e validação

| Item | Registro |
| --- | --- |
| Data | 09/12/2026 |
| Branch | `docs/t43-adrs-e-readme`, a partir do `develop` em `5d99acd` |
| Arquivos | `README.md`, `.env.example`, `docs/desenvolvimento.md`, `AGENTS.md`, `docs/adr/` (README, 0001 a 0006), `docs/architecture/modules.md`, `docs/quality/spotbugs-teste-negativo.md`, specs 001, 006, 009, 010, 015 (T23) e 021 e `docs/testing/019-insomnia.md` (links), `docs/specs/README.md` e esta spec |
| `docs/reference` | Já fora do Git desde `3849fa5`. Os seis arquivos que estavam só no índice local (`.docx` e `.png` das fontes oficiais) foram tirados do índice e guardados fora do repositório; os originais em markdown estão no `argos-infra/docs/project` (`0312-Q16`). |
| "Dispositivo" | Nenhuma ocorrência no README, no `AGENTS.md` nem em `modules.md`; a única estava na ADR 0001 ("participação/dispositivos") e foi trocada, junto com "aplicadores". |
| Conferência de fatos | Variáveis, perfis, rotas, filas, Nginx e Compose de produção conferidos no código e no `argos-infra` (`application*.yml`, cadeias de segurança, `SessionStreamHub`, `JwtProofTokens`, `RetentionStore`, `compose.prod.yaml`, `nginx/templates/default.conf.template`, `.env.example`). |
| Validação | Ver a seção 9. Comandos: verificação de links relativos por script, `grep -rn "docs/reference\|\.\./reference/"`, `grep -rni dispositiv`, `git diff --check` e `./mvnw spotless:check`. |
| Limitações | Revisão das ADRs por outra pessoa, PR e CI pendentes. ADR do Serviço de Evidências inexistente (BLOCKED). O parecer da seção 7 ainda não foi enviado ao argos-report. |
