# Módulos e camadas do ARGOS

## Estado atual

Há um pai/agregador Maven e dez projetos filhos: `application`, `auth`, `sessions`, `presets`, `participation`, `monitoring`, `evidence`, `realtime`, `audit` e `reports`. Todos executam no mesmo processo; somente `application` produz um JAR Spring Boot executável. Os módulos funcionais são bibliotecas JAR comuns. Têm casos de uso implementados `presets` (T12, [SPEC-010](../specs/010-catalogo-e-presets.md)) `sessions` (T13, [SPEC-011](../specs/011-sessoes-ciclo-de-vida.md); visão da coordenação na T28, [SPEC-023](../specs/023-historico-e-coordenacao.md)), `participation` (T14, [SPEC-013](../specs/013-participacao-ingresso.md); heartbeat e presença na T15, [SPEC-014](../specs/014-heartbeat-blacklist-assinada-e-token-da-prova.md)), `monitoring` (lote de eventos, fila e alertas, T20, [SPEC-015](../specs/015-eventos-recepcao-fila-e-alertas.md); era `events` até a T20), `reports` (dados internos dos relatórios, T51, [SPEC-016](../specs/016-rotas-internas-dados-relatorio.md); pedido, estado e download, T27, [SPEC-022](../specs/022-relatorios-na-api.md)), `realtime` (stream SSE por sessão, consulta de eventos e alerta analisado, T21, [SPEC-018](../specs/018-sse-por-sessao-e-alerta-analisado.md)), `audit` (T52, [SPEC-027](../specs/027-modulo-auditoria.md)) e, em parte, `auth` (assinatura ES256 da API e JWKS, T15).

Os limites funcionais são reconhecidos por packages anotados, mesmo estando em projetos Maven separados. Cada módulo contém:

```text
<modulo>/
├── pom.xml
└── src/
    ├── main/
    │   ├── java/br/edu/argos/<modulo>/
    │   │   ├── package-info.java          # @ApplicationModule
    │   │   └── api/package-info.java      # @NamedInterface("api")
    │   └── resources/.gitkeep
    └── test/java/.gitkeep
```

Os `.gitkeep` preservam apenas os diretórios mínimos acordados em um checkout; não representam funcionalidades.

## Responsabilidades dos módulos funcionais

| Módulo | Responsabilidades | Limites |
| --- | --- | --- |
| `audit` | Trilha institucional append-only na tabela `auditoria` da T06; seis eventos públicos e consulta coordenador em `/api/v1/audit`. | Não gera ações de outros módulos nem expõe escrita HTTP. |
| `auth` | Integração IAM/SUAP; usuários institucionais; identidade autenticada; perfis e permissões gerais; contratos de identidade. Desde a T07: validação do access token do Keycloak e conversão dos papéis (`auth.security.oidc`), e o contrato `auth :: api` com `AuthenticatedUser`, `CurrentUser`, `Role` e a porta `SessionOwnerLookup`. Desde a T15: chave ES256 da API (`ARGOS_SIGNING_KEY`), assinatura destacada (`ApiSigner`), token da prova (`ProofTokenIssuer`) e a rota pública `GET /.well-known/jwks.json`. | Não implementa login próprio nem emissão manual de JWT. A federação com o SUAP é da T33. |
| `sessions` | Ciclo de vida da sessão (T13): rotas `/sessions`, código de ingresso guardado como SHA-256 e único entre sessões não finalizadas, início, horário-limite de até 4 h, encerramento pelo professor e automático (tarefa agendada), versões da blacklist (preset + sinais gerais) e o evento `SessaoEncerrada`. Desde a T28, a visão institucional da coordenação (`GET /coordination/sessions`, todas as sessões com filtros por professor, turma, período de criação e estado; [SPEC-023](../specs/023-historico-e-coordenacao.md)). Dono das tabelas `sessoes_avaliacao` e `versoes_blacklist_sessao` e da porta de dono da sessão. | É a autoridade sobre o ciclo de vida e a autorização temporal do monitoramento. Desde a T15, assina cada versão da blacklist em ES256 sobre o JSON canônico na primeira entrega e expõe o estado do monitoramento e a blacklist assinada por `SessionMonitoring` (`sessions :: api`), onde também está o `CanonicalJson`. |
| `presets` | Catálogo de itens de blacklist e presets compartilhados (T12, B3): `GET /catalog` e as rotas `/presets`; autor registrado; cópia com origem ao editar o preset de outro autor (RN-20); exclusão lógica (PD-08 do Plano v5.6). Dono das tabelas `catalogo_itens_blacklist`, `presets_blacklist` e `itens_preset`. Publica em `presets :: api` os itens de um preset e os sinais gerais (`PresetBlacklistSource`, T13). | Não monta a blacklist da sessão nem a versão assinada: isso é da T13 e da T15. |
| `participation` | Solicitações de ingresso; identificação de participantes/computadores; vínculo sessão–participante–computador; aprovação/rejeição pelo professor; estado de participação e conexão. Desde a T14: rotas `POST /enrollments`, `GET /sessions/{id}/participations`, `approve`, `reject` e `leave`; porta de dono da participação; encerramento das participações ao receber `SessaoEncerrada`; eventos em `participation :: api`. Desde a T15: `POST /connections/{id}/heartbeat` (estado, blacklist assinada, token da prova e chave HMAC derivada de `ARGOS_HMAC_SECRET`) e a verificação de presença agendada, que marca a conexão offline com mais de 15 s sem heartbeat. Desde a T54 ([SPEC-028](../specs/028-troca-de-computador-reconexao-e-conexao-simultanea.md)): pedido de participação aprovada (volta no mesmo computador ou conexão que aguarda a troca), `POST /participations/{id}/connections/{connectionId}/authorize` e detecção da conexão simultânea. Dono das tabelas `participacoes`, `conexoes` e `computadores`. | Não assume a propriedade do ciclo de vida da sessão ou da identidade institucional. |
| `monitoring` | Lote de eventos do cliente (T20): rota `POST /connections/{id}/events`, publicação com confirmação em `api.eventos.processar`, consumo com ack manual, três tentativas e DLQ, gravação idempotente (`ON CONFLICT DO NOTHING`), conferência da cadeia de HMAC e das lacunas de sequência, reaplicação da blacklist da versão do evento, eventos do servidor `event_chain_broken` e `client_restarted_offline`, e os eventos internos `AlertaGerado` e `PrintRegistrado` em `monitoring :: api`. Desde a T14, a T15 e a T54, grava em `eventos` os eventos do servidor da participação, da presença, da troca de computador e da conexão simultânea, ouvindo `participation :: api`. Camada `messaging` para o RabbitMQ (Q-12). | Eventos e alertas são registros de apoio e não prova automática de fraude. |
| `evidence` | T23: metadados e vínculo pelo `PrintRegistrado`, consumo de `api.evidencias.recebidas`, reconciliação durável e acesso autorizado ao JPEG no MinIO. Implementa a porta de dono do recurso EVIDENCE e preserva a projeção usada por `reports` e `realtime`. | A captura pertence ao cliente e o upload à T22. `monitoring` é dono dos alertas de servidor. |
| `realtime` | Atualizações da dashboard (T21): `GET /sessions/{id}/stream` com `SseEmitter` (mensagens `participante`, `evento`, `alerta`, `sessao` e, desde a T27, `relatorio`; comentário `: connected` ao abrir e `: keep-alive` a cada 15 s; fim no `exp` do token), `GET /sessions/{id}/events` e `POST /events/{id}/reviewed`, e a porta de dono do recurso EVENT. Ouve os eventos internos de `sessions`, `participation`, `monitoring` e `reports` e entrega depois do commit, em ordem por sessão, numa fila limitada por inscrição. As inscrições ficam em memória (uma instância da API, Q-06). | Sem reenvio (`Last-Event-ID` é ignorado): a dashboard recarrega pelas consultas. Sem WebSocket ou broker externo. |
| `reports` | Compor os dados internos do relatório geral e individual pelas APIs nomeadas dos donos, conforme a [SPEC-016](../specs/016-rotas-internas-dados-relatorio.md). Desde a T27 ([SPEC-022](../specs/022-relatorios-na-api.md)): `POST` e `GET /sessions/{id}/reports`, `GET /reports/{id}` e `/download`, a tabela `relatorios`, a publicação em `api.relatorios.gerar` com confirmação e reenvio pelo registro de publicações, o consumo de `api.relatorios.concluidos` com a conferência do recibo da reserva, a leitura do PDF no MinIO e a porta de dono do recurso REPORT. Publica `RelatorioSolicitado` e `RelatorioAtualizado` em `reports :: api`. | A geração do PDF é do Serviço de Relatórios (argos-report). A reserva de geração e suas rotas internas continuam em `application` (`0612-reservas`); `reports` só lê a tabela. |

O monitoramento só ocorre em uma sessão iniciada e autorizada. Os fluxos de eventos e evidências verificam explicitamente esse contexto.

## Composição em application

`br.edu.argos.ArgosApplication` inicializa o contexto e realiza o component scan de `br.edu.argos`. O projeto compõe os JARs funcionais, os starters MVC/Validation/Security/Actuator, profiles e configurações transversais em `br.edu.argos.config`. O controller e os DTOs da T51 ficam na camada HTTP de `application` e delegam as consultas a `reports :: api`.

A T29 compõe o relógio e o agendador das duas rotinas em `application`. O expurgo
usa JDBC nesse ponto de composição para coordenar a transação das tabelas
relacionadas. A conferência de evidências permanece em `evidence` e passa pela
reconciliação da T23. [SPEC-019](../specs/019-rotinas-agendadas.md).

O profile `test` inicia o contexto sem infraestrutura externa. Os testes globais verificam arquitetura e política HTTP. O profile `local` permite iniciar o artefato empacotado em loopback. O health permanece anônimo. As rotas `/api/**` exigem o token do Keycloak e seguem a matriz rota → regra da [SPEC-007](../specs/007-seguranca-jwt-papeis-e-erros.md), aplicada em `br.edu.argos.config` junto com o tratamento de erros em ProblemDetail; as demais URLs continuam negadas.

## Exceção temporária: contrato da API (SPEC-006)

Por decisão da T05 (Opção A), os controllers e DTOs de exemplo do contrato v1 ficam em
`application`, no pacote `br.edu.argos.contract.<area>`, e não em um módulo funcional. Esse
pacote não tem `@ApplicationModule`, não importa nada dos módulos e só devolve exemplos fixos.
Os controllers têm `@ExampleContract` e só existem nos profiles `local` e `test` (SPEC-007,
revisão 1.1.0); fora deles, a rota não implementada responde 404.
Desde a T07, as rotas seguem a matriz da SPEC-007; as de evento, relatório e evidência
continuam negadas até cada tarefa dona implementar a porta de propriedade (a da sessão é da T13, a da participação, da T14, e a do evento, da T21). A T51 libera apenas as duas rotas internas de dados com a chave do Report. A configuração OpenAPI fica em
`br.edu.argos.config.OpenApiConfiguration` e o springdoc só é ligado no profile `local`.

A T12 já moveu `catalog` e `preset` para o módulo `presets`, e a T13 moveu `session` para o módulo
`sessions` e a T14 moveu `enrollment` e as rotas de `participation` para o módulo `participation`
(só o `authorize` da troca de computador ficou no exemplo, até a T54, que o moveu para `participation` e removeu `contract.participation` e `contract.enrollment`; [SPEC-028](../specs/028-troca-de-computador-reconexao-e-conexao-simultanea.md)). A T52 moveu `audit` e sua entidade da T06 para o módulo `audit`. A T27 moveu `report` e a entidade `Relatorio` da T06 para o módulo `reports`, com `ReportStatus` e `ReportType` copiados em `reports.http.dto.SharedSchemas`; o `openapi.json` mudou nas descrições e no `503` do download (SPEC-022, Q-06). Os tipos que essas rotas compartilham com áreas ainda de exemplo (`UserRef`, `Page`,
`RecognitionRules` e os enums) foram copiados com as mesmas anotações em
`presets.http.dto.SharedSchemas`, `sessions.http.dto.SharedSchemas` e
`participation.http.dto.SharedSchemas`; o `openapi.json` só mudou nas descrições do 409 e do 422
do ingresso (SPEC-013, Q-15). A T21 moveu `stream` e `event` para `realtime.http`, com os
tipos compartilhados copiados em `realtime.http.dto.SharedSchemas`; o `openapi.json` mudou nas
descrições, no exemplo `: connected` e nos valores `rejected` e `started` (SPEC-018, Q-02 e
Q-14). A T28 moveu `coordination` para `sessions.http` (`GET /coordination/sessions`) e removeu
`contract.coordination` e o `Session` de exemplo de `contract.session`; o `openapi.json` só mudou
nas descrições ([SPEC-023](../specs/023-historico-e-coordenacao.md), Q-14). Cada
tarefa dona restante (T15, T20 e T23) move o
controller e os DTOs da sua área para o módulo dono ao implementar a regra, mantendo o
contrato publicado ou regenerando `docs/openapi/openapi.json` com revisão. Quando a última
área sair, o pacote `br.edu.argos.contract` é removido. A tabela de destino está na seção 7.2
da [SPEC-006](../specs/006-contrato-da-api-no-swagger.md).

## Convenção para futuras funcionalidades

```text
br.edu.argos.<modulo>/
├── api/
├── usecases/
├── domain/
│   └── exceptions/
├── ports/
├── http/
│   ├── controllers/
│   ├── dto/
│   │   ├── request/
│   │   └── response/
│   └── mappers/
├── persistence/
│   ├── entities/
│   ├── repositories/
│   └── mappers/
├── events/
│   └── listeners/
└── config/
```

Essa árvore é uma convenção, não uma lista de diretórios ou classes a criar antecipadamente. Em `realtime`, use `http`, `streaming`, `events/listeners` e `config` conforme necessário, sem domínio ou persistência artificiais. `evidence` usa `storage` para a leitura do JPEG no MinIO.

- `api`: contratos públicos mínimos, interfaces, tipos de entrada/saída e eventos destinados a outros módulos. Não expõe representações HTTP ou entidades persistidas.
- `usecases`: operações de aplicação, coordenação de domínio, validação de aplicação, transações e portas externas. Exemplos de nomenclatura: `CreateSessionUseCase`, `StartSessionUseCase`, `FinishSessionUseCase`, `ApproveParticipationUseCase`, `ReceiveEventUseCase`.
- `domain`: regras e conceitos de negócio; exceções em `domain.exceptions`.
- `ports`: interfaces que a aplicação necessita para persistência e outras dependências externas. Implementações ficam nos adapters.
- `http`: controllers e DTOs exclusivos do transporte. Mappers convertem request/response em comandos/resultados adequados à aplicação.
- `persistence`: entidades, repositories e mappers exclusivos do armazenamento; implementa portas sem vazar detalhes para consumidores de outros módulos.
- `events/listeners`: integração com eventos internos, respeitando os contratos expostos em `api` quando cruzar módulos.
- `messaging` (só em `monitoring`, desde a T20): publicador e consumidor do RabbitMQ, adapters das portas de publicação; a API não declara filas (`INF-I5`).
- `config`: configuração interna do módulo.

Um UseCase não depende de DTOs HTTP, controllers, adapters de infraestrutura nem de entidades JPA/repositories concretos de outro módulo. As operações não são agrupadas em serviços genéricos sem responsabilidade clara. Não se criam módulos compartilhados sem uma necessidade demonstrada.

### Adequação da T52 à decisão B3

As regras da `B3` (comunicação, dados e camadas) estão registradas na
[ADR 0003](../adr/0003-comunicacao-entre-modulos.md).

O planejamento do backend (01/12/2026, B3, páginas 6–7; PDF externo disponibilizado em
05/12) define entidade JPA como modelo, DTOs na borda HTTP e ports para sistemas externos.
No novo módulo `audit`, `Auditoria` é esse modelo único; os ouvintes e `ListAuditUseCase`
usam o repositório interno `AuditRepository`, sem interface de port para PostgreSQL nem
cópia do modelo de auditoria. `AuditFilter` representa os critérios da consulta, e a
paginação usa o tipo `Page` do Spring Data. Somente o controller monta DTOs de resposta.

Essa adequação fica restrita à T52. As estruturas dos módulos anteriores, documentadas
acima, não foram refatoradas. A renomeação de `events` para `monitoring`, também prevista
em B3, permanece na T20; a externalização do pedido de relatório permanece na T27.
B9 confirma os ouvintes do Modulith em vez de Envers, sem catálogo adicional de ações.

## Contratos e evolução

Consumidores de outro módulo só podem usar `<outroModulo>.api`. É proibido importar `domain`, `usecases`, `http`, `persistence` ou demais packages internos de outro módulo, mesmo que suas classes sejam `public` para uso dentro do próprio módulo.

Comunicação síncrona usa APIs públicas; notificações podem usar eventos de aplicação publicados como contratos. Não é necessário RabbitMQ para isso: ele só entra na comunicação com o cliente e os serviços externos, pelas filas do `argos-infra` (`api.eventos.processar` desde a T20, `api.relatorios.gerar` e `api.relatorios.concluidos` desde a T27 e `api.evidencias.recebidas` desde a T23). As permissões máximas estão em [dependencies.md](dependencies.md). As dependências Maven entre módulos funcionais são `presets → auth` (SPEC-010), `sessions → auth` e `sessions → presets` (SPEC-011), `participation → auth`, `participation → sessions` e `monitoring → participation` (SPEC-013), `monitoring → sessions` (SPEC-014), `realtime → auth`, `sessions`, `participation`, `monitoring` e `evidence` (SPEC-018) `realtime → reports` (SPEC-022) e `evidence → monitoring` e `auth` (T23), sempre pelo `api` do fornecedor.

O Rota Fácil foi uma referência para nomes e separação de projetos, conforme a solicitação de implementação. Esta organização define seus próprios limites e não depende de código ou componentes desse projeto.
