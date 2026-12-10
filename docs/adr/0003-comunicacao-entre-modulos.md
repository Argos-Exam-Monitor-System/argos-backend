# ADR 0003 — Comunicação, dados e camadas entre os módulos

- **Status:** Aceita (decisão `B3` do planejamento do backend, 01/12/2026)
- **Data do registro:** 2026-12-09
- **Escopo:** todos os módulos funcionais; T43-backend (issue #25)

## Contexto

A [ADR 0001](0001-modular-monolith.md) fixou o monólito multimódulo verificado pelo Spring
Modulith, mas não disse como os módulos conversam nem quem é dono de cada dado. O planejamento do
backend de 01/12/2026 (decisão `B3`) criou os módulos `presets`, `reports` e `audit`, renomeou
`events` para `monitoring` (para não confundir com os eventos do Modulith) e definiu três regras,
que esta ADR registra.

Os efeitos colaterais do domínio (auditar, avisar a dashboard, criar a evidência pendente, pedir o
relatório) cruzam módulos e não podem se perder quando a transação de origem confirma. O pedido de
relatório, além disso, sai do processo para o Serviço de Relatórios pelo RabbitMQ.

## Alternativas consideradas

1. **Presets e relatórios dentro de `sessions`** (opção (b) da `B3`): menos módulos, mas `sessions`
   vira o módulo de tudo e o teste de arquitetura deixa de separar responsabilidades.
2. **Chamadas síncronas também para os efeitos colaterais:** o produtor passaria a depender de
   `audit`, `realtime` e `evidence`, criando ciclos e acoplando a transação de origem a falhas
   desses consumidores.
3. **Associações JPA entre entidades de módulos diferentes:** consultas mais curtas, mas qualquer
   módulo enxergaria o esquema dos outros e a fronteira do Modulith ficaria só no papel.
4. **Publicar na fila dentro da transação ou logo depois dela, sem registro:** gravar o pedido e
   publicar na fila poderiam falhar separados, deixando pedido sem mensagem ou mensagem sem pedido.

## Decisão

1. **Comunicação.** Consulta é chamada síncrona à `api` do outro módulo. Efeito colateral é evento
   de aplicação do Modulith, com o registro de publicação (`event_publication`) ligado: o ouvinte
   roda depois do commit e a publicação incompleta é reenviada. O pedido de relatório sai para
   `api.relatorios.gerar` a partir desse registro, para que gravar o pedido e publicar na fila não
   falhem separados.
2. **Dados.** Cada módulo é dono das próprias tabelas. Entre módulos, a referência é só por id
   (UUID), sem associação JPA.
3. **Camadas enxutas.** A entidade JPA é o modelo de domínio, DTOs só na borda HTTP e `ports` só
   para o que é externo (MinIO, RabbitMQ, Keycloak). `persistence/mappers` e `http/mappers` só
   existem quando há o que mapear.

## Como foi implementada

- `spring.modulith.events.completion-mode: update` e prazos de 2 min para publicações paradas
  (`application.yml`). Os eventos que cruzam módulos são contratos em `<modulo>.api` e estão
  listados em [application-events.md](../contracts/application-events.md).
- A externalização do pedido de relatório usa a alternativa que a própria `B3` previa: um ouvinte
  do registro de publicações no módulo `reports` (`@ApplicationModuleListener` de
  `RelatorioSolicitado`) publica com confirmação do broker, `mandatory` e `message_id`, e a
  publicação sem confirmação fica incompleta e é reenviada. O externalizador AMQP do Modulith
  2.1.2, no modo padrão, dá a publicação por concluída sem esperar a confirmação e descarta o
  `message_id`, o que não atende ao contrato das filas (decisão `022-P-03`, opção (a),
  [SPEC-022](../specs/022-relatorios-na-api.md) seção 7.6).
- O RabbitMQ só entra na conversa com o cliente e os serviços externos, pelas filas declaradas pelo
  `argos-infra` (`INF-I5`). Entre módulos do mesmo processo não há broker. A fila
  `api.eventos.processar` é da API para ela mesma: separa o aceite do lote de eventos (`202`) do
  processamento, não a conversa entre módulos.
- A regra 3 foi aplicada por inteiro nos módulos criados depois da decisão, como `audit` (T52). Os
  módulos anteriores mantêm as estruturas já revisadas e não foram refatorados só por causa dela
  ([modules.md](../architecture/modules.md)).
- `ApplicationModulesTest` roda `ApplicationModules.verify()` e protege a matriz de
  [dependencies.md](../architecture/dependencies.md) em todo build.

## Consequências

- Um módulo novo ou uma dependência nova exige atualizar `allowedDependencies`, a matriz e o teste.
- Os ouvintes precisam ser idempotentes, porque o registro pode reentregar o mesmo evento depois de
  uma falha ou de uma parada da aplicação.
- Uma consulta que precisa de dados de outro módulo passa pela `api` dele em vez de um `JOIN`; as
  telas de leitura que juntam vários módulos (histórico, relatório) pagam algumas consultas a mais.
- O Serviço de Relatórios precisa tratar a mensagem repetida por `report_id` (reserva da T48), já
  que o reenvio depois de uma confirmação perdida é possível.

## Riscos e mitigação

- **Registro de publicações crescendo:** com `completion-mode: update`, as publicações concluídas
  continuam em `event_publication`, e nenhuma rotina as apaga ainda. O expurgo da
  [SPEC-019](../specs/019-rotinas-agendadas.md) só consulta as incompletas, para não apagar um
  relatório com publicação pendente. A limpeza das concluídas é uma pendência.
- **Contrato de evento vazando detalhe interno:** os eventos só levam ids e valores, sem entidades,
  e ficam em `api`.

## Fontes

- `ARGOS — Planejamento do argos-backend` (01/12/2026), decisões `B3` e `B9`, páginas 2, 6 e 7.
- [Registro de decisões](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/develop/docs/project/decisoes.md):
  `INF-I5`, `022-P-03`, `0612-reservas`.
- [SPEC-022](../specs/022-relatorios-na-api.md) e [SPEC-027](../specs/027-modulo-auditoria.md).
