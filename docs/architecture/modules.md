# Módulos e camadas do ARGOS

## Estado desta fundação

Há um pai/agregador Maven e dez projetos filhos: `application`, `auth`, `sessions`, `presets`, `participation`, `events`, `evidence`, `realtime`, `audit` e `reports`. Todos executam no mesmo processo; somente `application` produz um JAR Spring Boot executável. Os módulos funcionais são bibliotecas JAR comuns. Têm casos de uso implementados `presets` (T12, [SPEC-010](../specs/010-catalogo-e-presets.md)), `sessions` (T13, [SPEC-011](../specs/011-sessoes-ciclo-de-vida.md)), `participation` (T14, [SPEC-013](../specs/013-participacao-ingresso.md)), `audit` (T52, [SPEC-027](../specs/027-modulo-auditoria.md)) e, em parte, `events` (eventos do servidor da T14). `reports` contém somente o contrato público da issue #22, sem produtor.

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

## Responsabilidades futuras dos módulos funcionais

| Módulo | Responsabilidades | Limites |
| --- | --- | --- |
| `audit` | Trilha institucional append-only na tabela `auditoria` da T06; seis eventos públicos e consulta coordenador em `/api/v1/audit`. | Não gera ações de outros módulos nem expõe escrita HTTP. |
| `reports` | Contrato `reports :: api`: `RelatorioSolicitado`, conforme issue #22 e contrato `api.relatorios.gerar`. | Só contrato; T27/T51 ainda implementam produtores, persistência, externalização e consulta do relatório. |
| `auth` | Integração IAM/SUAP; usuários institucionais; identidade autenticada; perfis e permissões gerais; contratos de identidade. Desde a T07: validação do access token do Keycloak e conversão dos papéis (`auth.security.oidc`), e o contrato `auth :: api` com `AuthenticatedUser`, `CurrentUser`, `Role` e a porta `SessionOwnerLookup`. | Não implementa login próprio nem emissão manual de JWT. A federação com o SUAP é da T33. |
| `sessions` | Ciclo de vida da sessão (T13): rotas `/sessions`, código de ingresso guardado como SHA-256 e único entre sessões não finalizadas, início, horário-limite de até 4 h, encerramento pelo professor e automático (tarefa agendada), versões da blacklist (preset + sinais gerais) e o evento `SessaoEncerrada`. Dono das tabelas `sessoes_avaliacao` e `versoes_blacklist_sessao` e da porta de dono da sessão. | É a autoridade sobre o ciclo de vida e a autorização temporal do monitoramento. A assinatura da blacklist e a entrega ao cliente são da T15. |
| `presets` | Catálogo de itens de blacklist e presets compartilhados (T12, B3): `GET /catalog` e as rotas `/presets`; autor registrado; cópia com origem ao editar o preset de outro autor (RN-20); exclusão lógica (PD-08 do Plano v5.6). Dono das tabelas `catalogo_itens_blacklist`, `presets_blacklist` e `itens_preset`. Publica em `presets :: api` os itens de um preset e os sinais gerais (`PresetBlacklistSource`, T13). | Não monta a blacklist da sessão nem a versão assinada: isso é da T13 e da T15. |
| `participation` | Solicitações de ingresso; identificação de participantes/computadores; vínculo sessão–participante–computador; aprovação/rejeição pelo professor; estado de participação e conexão. Desde a T14: rotas `POST /enrollments`, `GET /sessions/{id}/participations`, `approve`, `reject` e `leave`; porta de dono da participação; encerramento das participações ao receber `SessaoEncerrada`; eventos em `participation :: api`. Dono das tabelas `participacoes`, `conexoes` e `computadores`. | Não assume a propriedade do ciclo de vida da sessão ou da identidade institucional. |
| `events` | Recepção de eventos do cliente; validação do contexto autorizado; persistência; idempotência das retransmissões; histórico; regras e alertas. Desde a T14, grava em `eventos` os eventos do servidor `windows_user_mismatch` e `participant_left`, ouvindo `participation :: api`. | Eventos e alertas são registros de apoio e não prova automática de fraude. |
| `evidence` | Solicitar upload; autorizar temporariamente o armazenamento; metadados e referências; associação ao evento; consulta e acesso autorizado; futura integração MinIO/S3. | A captura da tela pertence ao cliente nativo. O backend recebe e controla acesso às referências/evidências. |
| `realtime` | Distribuir notificações e atualizações para a dashboard; assinaturas de sessões; SSE; integração com eventos internos de negócio. | Sem SSE funcional nesta entrega; sem WebSocket ou broker externo para comunicação interna. |

O monitoramento só poderá ocorrer em uma sessão iniciada e autorizada. Os futuros fluxos de eventos/evidências devem verificar explicitamente esse contexto.

## Composição em application

`br.edu.argos.ArgosApplication` inicializa o contexto e realiza o component scan de `br.edu.argos`. O projeto compõe os nove JARs funcionais, os starters MVC/Validation/Security/Actuator, profiles e configurações transversais em `br.edu.argos.config`. Não contém UseCases ou regras de negócio.

O profile `test` inicia o contexto sem infraestrutura externa. Os testes globais verificam arquitetura e política HTTP. O profile `local` permite iniciar o artefato empacotado em loopback. O health permanece anônimo. As rotas `/api/**` exigem o token do Keycloak e seguem a matriz rota → regra da [SPEC-007](../specs/007-seguranca-jwt-papeis-e-erros.md), aplicada em `br.edu.argos.config` junto com o tratamento de erros em ProblemDetail; as demais URLs continuam negadas.

## Exceção temporária: contrato da API (SPEC-006)

Por decisão da T05 (Opção A), os controllers e DTOs de exemplo do contrato v1 ficam em
`application`, no pacote `br.edu.argos.contract.<area>`, e não em um módulo funcional. Esse
pacote não tem `@ApplicationModule`, não importa nada dos módulos e só devolve exemplos fixos.
Os controllers têm `@ExampleContract` e só existem nos profiles `local` e `test` (SPEC-007,
revisão 1.1.0); fora deles, a rota não implementada responde 404.
Desde a T07, as rotas seguem a matriz da SPEC-007; as de evento, relatório e evidência
continuam negadas até cada tarefa dona implementar a porta de propriedade (a da sessão é da T13 e a da participação, da T14), e as internas e o JWKS continuam fechados. A configuração OpenAPI fica em
`br.edu.argos.config.OpenApiConfiguration` e o springdoc só é ligado no profile `local`.

A T12 já moveu `catalog` e `preset` para o módulo `presets`, e a T13 moveu `session` para o módulo
`sessions` e a T14 moveu `enrollment` e as rotas de `participation` para o módulo `participation`
(só o `authorize` da troca de computador ficou no exemplo, até a T54). A T52 moveu `audit` e sua entidade da T06 para o módulo `audit`; o contrato HTTP de exemplo de relatório continua em `application` até a T27. Os tipos que essas rotas compartilham com áreas ainda de exemplo (`UserRef`, `Page`,
`RecognitionRules` e os enums) foram copiados com as mesmas anotações em
`presets.http.dto.SharedSchemas`, `sessions.http.dto.SharedSchemas` e
`participation.http.dto.SharedSchemas`; o `openapi.json` só mudou nas descrições do 409 e do 422
do ingresso (SPEC-013, Q-15). O `Session` de exemplo continua em `contract.session` para a coordenação (T28). Cada
tarefa dona restante (T15, T20, T21, T23, T27, T28, T51, T52 e T54) move o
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

Essa árvore é uma convenção, não uma lista de diretórios ou classes a criar antecipadamente. Em `realtime`, use `http`, `streaming`, `events/listeners` e `config` conforme necessário, sem domínio ou persistência artificiais. `evidence` poderá usar `storage` quando integrar armazenamento de objetos.

- `api`: contratos públicos mínimos, interfaces, tipos de entrada/saída e eventos destinados a outros módulos. Não expõe representações HTTP ou entidades persistidas.
- `usecases`: operações de aplicação, coordenação de domínio, validação de aplicação, transações e portas externas. Exemplos de nomenclatura: `CreateSessionUseCase`, `StartSessionUseCase`, `FinishSessionUseCase`, `ApproveParticipationUseCase`, `ReceiveEventUseCase`.
- `domain`: regras e conceitos de negócio; exceções em `domain.exceptions`.
- `ports`: interfaces que a aplicação necessita para persistência e outras dependências externas. Implementações ficam nos adapters.
- `http`: controllers e DTOs exclusivos do transporte. Mappers convertem request/response em comandos/resultados adequados à aplicação.
- `persistence`: entidades, repositories e mappers exclusivos do armazenamento; implementa portas sem vazar detalhes para consumidores de outros módulos.
- `events/listeners`: integração com eventos internos, respeitando os contratos expostos em `api` quando cruzar módulos.
- `config`: configuração interna do módulo.

Um UseCase não depende de DTOs HTTP, controllers, adapters de infraestrutura nem de entidades JPA/repositories concretos de outro módulo. As operações não são agrupadas em serviços genéricos sem responsabilidade clara. Não se criam módulos compartilhados sem uma necessidade demonstrada.

### Adequação da T52 à decisão B3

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

Comunicação síncrona usa APIs públicas; notificações podem usar eventos de aplicação publicados como contratos. Não é necessário RabbitMQ para isso. As permissões máximas estão em [dependencies.md](dependencies.md). As dependências Maven entre módulos funcionais são `presets → auth` (SPEC-010) e `sessions → auth` e `sessions → presets` (SPEC-011), sempre pelo `api` do fornecedor.

O Rota Fácil foi uma referência para nomes e separação de projetos, conforme a solicitação de implementação. Esta organização define seus próprios limites e não depende de código ou componentes desse projeto.
