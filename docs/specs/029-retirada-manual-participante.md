# SPEC-029 · Retirada manual de participante

Status: APROVADA para implementação por Murilo em 11/12/2026 nesta conversa.
Origem: extensão solicitada às tarefas T14/T26; sem criação automática de issue.

## Comportamento aprovado

Só o professor dono pode retirar um participante aprovado, após confirmação na
dashboard. A participação e todas as conexões abertas são encerradas. O cliente
para o monitoramento quando recebe o estado da API; sem comunicação, continua
limitado ao último prazo autorizado. O histórico distingue retirada pelo professor
de saída voluntária. O participante pode pedir ingresso novamente e depende de
nova aprovação, na mesma participação.

## Contrato e plano técnico

- `POST /api/v1/participations/{id}/remove`, sem corpo: `200` com Participation;
  `403` para quem não conduz a sessão, `404` inexistente, `409` para participação
  não aprovada ou sessão finalizada. A repetição não cria outro evento.
- Reutilizar `SESSION_CONDUCT`, o bloqueio da participação e o fechamento de todas
  as conexões da T14/T54. Não apagar dados nem adicionar estado ou migration.
- Publicar `ParticipanteRetirado` com professor, conexão ativa, instante e identidade
  do evento. Gravar na mesma transação `participant_removed`, registro de origem
  servidor, com `data.removed_by` (id interno do professor), sem HMAC/sequência.
- Auditoria `participation.removed`, ator professor, entidade participação.
- SSE `participante`, `kind: removed`, estado `ended`, além do evento completo.
- Dashboard: pedidos de ingresso com Aprovar/Recusar, lista de alunos com ação
  Retirar para aprovados, confirmação identificando aluno/computador, erros e
  atualização por REST/SSE. Coordenador de sessão alheia apenas consulta.
- Preservar o retorno sem aprovação após queda/reinício no mesmo computador,
  quando a participação continua aprovada. Após retirada, ingresso é pendente.
- Contratos comuns: preparar atualização em `argos-infra/docs/project` para PR
  próprio e revisão do Murilo, conforme AGENTS.md da infra.

## Aceite e verificação

1. Professor dono retira aluno online ou offline; todas as conexões fecham, inclusive
   troca pendente, sem `participant_left` nem falso alerta de desconexão.
2. Outro professor/coordenador de sessão alheia/participante não podem retirar.
3. Participação pendente, recusada, encerrada ou sessão finalizada não são alteradas.
4. Histórico/auditoria/SSE identificam retirada; recarga mantém essa distinção.
5. Novo pedido retorna a pendente e pode ser aprovado pelo dono na tela ao vivo.
6. UI preserva tokens, cartões e botões compartilhados, teclado e largura de 390 px.

## Registro de implementação e validação

Implementado nas branches locais `feat/retirar-participante-da-sessao` (API) e
`feat/ingresso-retirada-ao-vivo` (dashboard), sem migration, dependência nova,
publicação. Os contratos comuns foram preparados na infra para
revisão em PR próprio; as alterações locais preexistentes foram preservadas.

| Verificação | Resultado observado |
| --- | --- |
| `mvnw.cmd -B spotless:apply test -Dtest=OpenApiDocumentTest -Dsurefire.failIfNoSpecifiedTests=false -Dargos.openapi.update=true` (JDK 21) | PASS: 10 testes; OpenAPI regenerado com a rota e o SSE `removed` |
| `mvnw.cmd -B spotless:apply test -Dtest=RemoveParticipationUseCaseTest,ParticipationRemovalAuditTest,ParticipationRemovalEventTest,DashboardEventListenerTest,ParticipationTest,ApiAuthorizationMatrixTest -Dsurefire.failIfNoSpecifiedTests=false` | PASS: 542 testes, incluindo 524 da matriz HTTP de autorização |
| Dashboard: `npm.cmd run build`, `npm.cmd run lint`, `npm.cmd run format:check`, `npm.cmd test` | Primeira execução completa: PASS, 102 testes. Rodada concorrente com Docker/análise Java teve timeouts em três testes. Repetição `npm.cmd test -- --maxWorkers=1`: PASS, 102 testes, mesmos critérios |
| `clean verify` com as classes de domínio, retirada, auditoria, segurança, contrato, arquitetura, participação, heartbeat e realtime | PASS: 622 testes, zero falhas/erros/ignorados, PostgreSQL/RabbitMQ descartáveis via Testcontainers. Spotless, Checkstyle, compilação, empacotamento e SpotBugs PASS; zero bugs reportados. Seleção pertinente, não toda a suíte |
| Revisão visual pelo navegador, desktop e 390 px | PASS na rodada posterior: Playwright/Edge autorizado pelo Murilo, capturas desktop/390 px e comparação com o artboard Ao vivo do protótipo. O capturador inicial permaneceu indisponível |

Docker Desktop estava parado e foi iniciado pelo CLI, sem alterar configuração,
volumes ou projetos existentes. Os testes usam somente dados sintéticos. A rodada
inicial cobriu heartbeat e SSE pelo teste HTTP de realtime; o ensaio posterior
abaixo acrescentou o núcleo Rust nativo e os cliques reais da dashboard.

Comando da verificação integrada, com JDK 21 no `JAVA_HOME`:

```powershell
.\mvnw.cmd -B clean verify '-Dtest=RemoveParticipationUseCaseTest,ParticipationApiIntegrationTest,ParticipationRemovalAuditTest,ParticipationRemovalEventTest,DashboardEventListenerTest,ApiAuthorizationMatrixTest,OpenApiDocumentTest,ApplicationModulesTest,HeartbeatApiIntegrationTest,RealtimeApiIntegrationTest,AuditIntegrationTest,ParticipationTest' '-Dsurefire.failIfNoSpecifiedTests=false'
```

Evidências novas: `professorRetiraParticipanteEFechaInclusiveTrocaPendente` passou
com as duas conexões encerradas, ausência de saída voluntária/falso alerta de
desconexão, repetição `409` sem evento duplicado e novo pedido pendente aprovado.
`retiradaChegaAoStreamEHeartbeatInterrompeMonitoramento` passou com SSE `removed`,
evento informativo `participant_removed`, identificação do professor e heartbeat
`ended` sem `hmac_key`/`proof_token`; o novo pedido na mesma participação chegou
como `pending`. Auditoria com ator professor, domínio, listeners e matriz de
permissões passaram. Relatórios em `application/target/surefire-reports/`.

Revisão humana e publicação coordenada da API e da dashboard pendentes. Não há
novas dependências, migrations ou alteração de dados reais nesta entrega.

## Ensaio completo solicitado por Murilo · 11/12/2026

A rodada posterior usou dashboard em modo API, login PKCE real no Keycloak local,
API Java e banco/vhost PostgreSQL/RabbitMQ isolados. O client fictício executa o
Agent Rust real por `protocol_probe`: heartbeat, fila, assinatura e envio; apenas
as observações são sintéticas. Não houve substituição de autenticação.

```powershell
# Na raiz da infra, com JAVA_HOME configurado para JDK 21.
cargo build --locked --manifest-path argos-client/Cargo.toml -p argos-client --example protocol_probe
python argos-dashboard/tests/e2e/participations.py --reuse-services --output "$env:TEMP/argos-ui-admission-e2e-20261211"
```

As **13 verificações passaram**: ingresso tardio via SSE, aprovação pela UI,
evento assinado persistido, retorno no mesmo computador sem nova aprovação,
permissões de professor/coordenador, cancelamento e confirmação da retirada,
heartbeat encerrado sem credenciais, repetição 409, recusa e novo ingresso com
aprovação, troca de computador, retirada com troca pendente encerrando ambas as
conexões, histórico/auditoria após recarga e sessão finalizada. O núcleo rejeitou
novas observações quando não autorizado a monitorar.

Roteiro em `argos-dashboard/tests/e2e/participations.py`; relatório sanitizado em
`argos-dashboard/docs/evidencias/participacoes-e2e-20261211.json`. Capturas desktop
e 390 px foram inspecionadas e comparadas ao protótipo da dashboard. Artefatos
locais em `%TEMP%/argos-ui-admission-e2e-20261211`; busca por segredos do ambiente
e padrões JWT não encontrou credenciais exportadas. A primeira tentativa parou
por seletor de teste ambíguo; o seletor foi corrigido sem alterar a aplicação.

O ensaio não instala o MSI nem exercita bandeja, coletores Windows, políticas do
laboratório ou produção. Não houve alteração no código do client. A implementação
continua sujeita a revisão humana e publicação coordenada.

## Atualização da base antes dos PRs

A implementação foi reaplicada sobre `develop` em `9beb197`, em checkout
isolado, preservando a auditoria de criação de sessão e os filtros recentes de
auditoria/presets. O OpenAPI foi regenerado nessa base: 10 testes PASS.
O ensaio integrado foi repetido com essa API e a dashboard baseada em `b66fa07`:
**13 verificações PASS**. Build, lint, formatação e os **249 testes** da dashboard
passaram na base atualizada.

Contratos comuns no [PR infra #87](https://github.com/Argos-Exam-Monitor-System/argos-infra/pull/87),
interface, roteiro e capturas no [PR dashboard #57](https://github.com/Argos-Exam-Monitor-System/argos-dashboard/pull/57).
Os artefatos da repetição ficam em `%TEMP%/argos-pr-participations-20261211`;
o relatório sanitizado versionado na dashboard identifica as duas bases.
Sem alteração no client, nas dependências ou nas migrations. Publicar a API
compatível antes da dashboard, após revisão humana dos três PRs.

### Preparação da suíte completa no Windows

A primeira tentativa de `clean verify` foi interrompida após identificar dois
problemas do ambiente: o CLI do MinIO em contêiner não alcançava a porta publicada
usando `localhost`, e o checkout com CRLF alterava os hashes byte a byte das
fixtures de RabbitMQ/MinIO. Os casos de negócio concluídos até então não
apresentaram falhas de retirada.

As duas fixtures foram regravadas a partir dos blobs originais do Git, sem diff
versionado ou mudança nos hashes esperados. A conexão ao MinIO foi conferida por
health check a partir do host e do contêiner; `TESTCONTAINERS_HOST_OVERRIDE` passou
a apontar para o IPv4 deste computador acessível pelo Docker. Nenhuma configuração
permanente do Docker, aplicação ou critério de teste foi alterada.

```powershell
# JDK 21 em JAVA_HOME; usar o IPv4 local alcançável pelos contêineres.
$env:TESTCONTAINERS_HOST_OVERRIDE = '<IPv4 local>'
.\mvnw.cmd -B verify
```
