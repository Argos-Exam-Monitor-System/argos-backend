# Índice de especificações

As specs são a referência de trabalho por issue. Elas devem ser versionadas e
revisadas antes de orientar implementação. O status descreve a informação conhecida,
não uma inferência feita por quem gerou código.

| Issue | Título | Link | Spec | Status | Dependências | Pendências relevantes |
| --- | --- | --- | --- | --- | --- | --- |
| #1 | Título não recuperado | [Issue #1](https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/1) | [001](001-titulo-da-issue-indisponivel.md) | CONCLUÍDA (informado pela equipe; não verificado) | Não confirmadas | PD-01, PD-02, PD-09 |
| #2 | Título não recuperado | [Issue #2](https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/2) | [002](002-titulo-da-issue-indisponivel.md) | EM TESTES | Não confirmadas | PD-01, PD-02, PD-09 |
| #6 | T05 · Contrato da API no Swagger | [Issue #6](https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/6) | [006](006-contrato-da-api-no-swagger.md) | CONCLUÍDA | Nenhuma; #12 (T16-backend) depende desta | PD-03, PD-05, PD-06, PD-07; PD-04, PD-06 e PD-14 do Plano de Testes v5.6; Q-04, Q-07 e Q-10 em aberto |
| #7 | T07 · Segurança: JWT, papéis e tratamento de erros | [Issue #7](https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/7) | [007](007-seguranca-jwt-papeis-e-erros.md) | EM REVISÃO (revisão 1.1.0; a 1.0.0 foi concluída no PR #32) | #8 (T49); argos-infra#6 (T02); #6 (T05, PR #31 integrado) | PD-03; PD-14 do Plano v5.6; audience; `events → auth :: api`; CORS da dashboard |
| #8 | T49 — Migração para Spring Boot 4.x | [Issue #8](https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/8) | [008](008-migracao-spring-boot-4.md) | APROVADA | #5 | Execução antecipada autorizada; CI, revisão e integração pendentes |
| #9 | T06 — Migração V2 com o modelo relacional | [Issue #9](https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/9) | [009](009-migracao-v2-modelo-relacional.md) | EM REVISÃO | #5 e #8 verificadas | `clean verify` local aprovado. Unicidade do código original (PD-18), correção do DER-008 no Plano de Testes, dbdiagram, Drive, CI e revisão pendentes. |
| #10 | T12 · Catálogo e presets | [Issue #10](https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/10) | [010](010-catalogo-e-presets.md) | EM REVISÃO | #9 (T06), #7 (T07), #6 (T05) | Implementada antes da spec, a pedido do responsável. `clean verify` local aprovado. Propostas Q-01 a Q-07 (composição do catálogo, formato do item livre, registro do usuário), ids das extensões de navegador, teste manual, CI e revisão pendentes. Sessão de CT-075/CT-076 na T13. |
| #11 | T13 · Sessões: código, ciclo de vida e horário-limite | [Issue #11](https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/11) | [011](011-sessoes-ciclo-de-vida.md) | EM REVISÃO | #9 (T06), #7 (T07), #10 (T12) | `clean verify` local aprovado (675 testes) e teste manual no profile `local` aprovado. P-01 (opção a) e Q-01 a Q-10 aprovadas em 04/12. PR, CI e revisão pendentes; registrar Q-03, Q-04 e Q-07 no argos-infra |
| #12 | T16-backend · Vetor de teste HMAC (lado Java) | [Issue #12](https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/12) | [012](012-vetor-de-teste-hmac.md) | EM REVISÃO | #6 (T05, integrada); vetor do argos-infra (PR #33); par com argos-client#8 (T16-client) | `clean verify` local aprovado (727 testes) e NFR-21 (base) PASS com o vetor. Fração de segundo, `null`, decimais e controles fora do vetor e do contrato (Q-04); PD-02 para a T20; PR, CI e revisão pendentes |
| #13 | T14 · Participação: pedido, aprovar, recusar e ingresso tardio | [Issue #13](https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/13) | [013](013-participacao-ingresso.md) | EM TESTES | #11 (T13, PR #38 aberto; branch empilhada), #7 (T07), #9 (T06) | `clean verify` local aprovado (700 testes) e teste manual no profile `local` aprovado. Propostas Q-01 a Q-16, P-01 e P-02 aprovadas em 04/12. PR, CI e revisão pendentes; rebase depois do #38 |
| #14 | T15 · Heartbeat, blacklist assinada, chave HMAC e token da prova | [Issue #14](https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/14) | [014](014-heartbeat-blacklist-assinada-e-token-da-prova.md) | EM TESTES | #13 (T14), #11 (T13), #12 (T16), #7 (T07), #6 (T05) | `clean verify` local aprovado (784 testes) e teste manual com o Keycloak real aprovado (24/24). P-01 (a), P-02 (a) e Q-01 a Q-14 aprovadas em 05/12. PR, CI e revisão pendentes; cliente real (T24) ainda sem heartbeat; registrar as Propostas no argos-infra |
| #16 | T51 · Rotas internas de dados de relatório | [Issue #16](https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/16) | [016](016-rotas-internas-dados-relatorio.md) | EM TESTES | #9 (T06), #7 (T07), #17 (T20) | Validação com produtores reais da T20 e T23 e revisão pendentes |
| #17 | T20 · Eventos: recepção, fila e alertas | [Issue #17](https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/17) | [015](015-eventos-recepcao-fila-e-alertas.md) | EM REVISÃO | #14 (T15, PR #42 aberto; branch empilhada), #12 (T16), #13 (T14), #11 (T13), #6 (T05); topologia do RabbitMQ do argos-infra (T08) | P-01 a P-07 (opção a) e Q-01 a Q-14 aprovadas em 05/12; decisões no argos-infra pelo PR #44 (revisão do Murilo); implementação commitada (`clean verify` com 851 testes); teste manual contra o Compose 29/29 em 05/12; PR draft empilhado no #42 |
| #20 | T35-backend · Métricas e Resilience4j na API | [Issue #20](https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/20) | [020](020-metricas-resiliencia-api.md) | EM TESTES | argos-infra#12 (T34, CLOSED) | clean verify: 954 testes PASS; MinIO sem adapter (pendência aceita); Insomnia, T35-infra, CI remoto e revisão pendentes |
| #21 | T40-backend — JaCoCo e análise estática no CI | [Issue #21](https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/21) | [021](021-jacoco-analise-estatica-ci.md) | APROVADA (881 testes após sincronização com develop em 06/12; negativo SpotBugs confirmado na implementação inicial) | #5 (CLOSED); T49/#8 integrada | CI, artefato, PR negativo remoto, revisão e integração pendentes |
| #22 | T27 · Relatórios na API | [Issue #22](https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/22) | [022](022-relatorios-na-api.md) | EM REVISÃO | #11 (T13), argos-infra#11 (T08), #16 (T51), #27 (T52), reserva V5 (`0612-reservas`), #18 (T21) e #28 (T54) integrados; argos-report PR #10 (T48) integrado | `clean verify` verde (964 testes) e teste manual contra o Compose com o argos-report (25/26; a falha está em argos-report#13). PR #51; variáveis do MinIO e decisões no argos-infra PR #56; revisão pendente |
| #27 | T52 — Módulo audit: ouvintes e consulta | [Issue #27](https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/27) | [027](027-modulo-auditoria.md) | EM REVISÃO | #9 (T06) confirmada | `clean verify`: 784 testes PASS. Listener de relatório PASS; E2E produtor T27 BLOCKED. B3/B9 conferidas e módulo audit ajustado às camadas enxutas. Insomnia, NFR-10 completo, CI e revisão pendentes. |
| #28 | T54 · Participação: troca de computador, reconexão e conexão simultânea | [Issue #28](https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/28) | [028](028-troca-de-computador-reconexao-e-conexao-simultanea.md) | EM TESTES | #13 (T14), #14 (T15), #17 (T20), #7 (T07), #6 (T05) | P-01 a P-03 (opção a) e Q-01 a Q-12 aprovadas em 06/12; `clean verify` local verde (886 testes) com CT-030, CT-031, CT-032, CT-052, DER-005 e TRN-22 PASS; commit, PR, CI e revisão pendentes; SSE da troca na T21; recusa da troca sem decisão |
| #18 | T21 · SSE por sessão e alerta analisado | [Issue #18](https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/18) | [018](018-sse-por-sessao-e-alerta-analisado.md) | EM REVISÃO | #17 (T20, integrada), #13 (T14), #14 (T15), #11 (T13), #7 (T07), #6 (T05); #28 (T54, PR #48, integrado nesta branch) para as mensagens da troca de computador | P-01 a P-05 (opção a) e Q-01 a Q-14 aprovadas em 06/12. `clean verify` local aprovado (891 testes) e teste manual atrás do Nginx da T34 aprovado (43/43). PR #49; decisões no argos-infra pelo PR #46; CI e revisão pendentes; mensagens da T54 incluídas com o #48 (P-04) |
| #23 | T28 · Histórico e coordenação | [Issue #23](https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/23) | [023](023-historico-e-coordenacao.md) | EM REVISÃO | #7 (T07, integrada); usa #11 (T13), #13 (T14), #18 (T21) e #22 (T27), integradas; #15 (T23) aberta | P-01 a P-04 (opção a) e Q-01 a Q-14 aprovadas em 07/12; `clean verify` local verde (978 testes) com CT-066 a CT-069, NFR-10 (pela API), TRN-11 e TRN-12 PASS; teste manual 118/118; PR #53; evidência completa na T23 (P-03); CI e revisão pendentes |
| #24 | T41-backend · Teste de mutação (PIT) | [Issue #24](https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/24) | [024](024-teste-de-mutacao-pit.md) | EM TESTES | #21 (T40, integrada); consumidora argos-infra#21 (T42) | P-01 a P-07 e Q-01 a Q-07 decididas em 08/12; PIT só com testes de unidade no `ci.yml` (1 117 mutantes, 26,9% de score, 88,3% de test strength, ~1 min); contêineres de teste compartilhados por JVM; `clean verify` verde (978); commit, PR, CI remoto e revisão pendentes |

Não foi possível obter o backlog real nesta execução: a autenticação do GitHub CLI
está inválida e a consulta pública falhou. Portanto, não foram criadas specs ou
linhas fictícias para issues adicionais. Atualize este índice após recuperar o
backlog, criando uma spec em `RASCUNHO` apenas quando houver informação suficiente.

## Fluxo para novas issues

1. Criar ou identificar a issue.
2. Copiar [TEMPLATE.md](TEMPLATE.md) para uma spec numerada com o título real.
3. Relacionar requisitos, regras, casos de uso e casos de teste.
4. Revisar e aprovar a spec.
5. Versionar a spec no Git.
6. Solicitar ao agente a implementação da spec aprovada.
7. Elaborar o plano técnico.
8. Implementar somente o escopo autorizado.
9. Executar os testes aplicáveis.
10. Registrar resultados e evidências.
11. Abrir pull request para revisão.
12. Concluir a issue somente após aprovação da equipe.

Se um requisito mudar durante a implementação, atualize e aprove a spec antes de
alterar o comportamento correspondente.
