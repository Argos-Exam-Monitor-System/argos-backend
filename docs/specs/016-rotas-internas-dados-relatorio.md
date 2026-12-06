# SPEC-016 — Rotas internas de dados de relatório

Implementação autorizada na branch `feat/t51-dados-internos-relatorios`, a partir
de `develop`. Referências: [T51](https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/16),
[T20](https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/17),
[decisões](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/develop/docs/project/decisoes.md)
e [OpenAPI](../openapi/openapi.json).

## Plano e contrato

1. Criar `reports` para compor leituras em lote pelas APIs nomeadas de
   `sessions`, `auth`, `participation`, `events` e `evidence`. Manter o
   controller e os DTOs HTTP em `application`. A V2 já contém os dados necessários.
2. Preservar os GETs `/api/v1/internal/sessions/{id}/report-data` e
   `/api/v1/internal/sessions/{id}/participations/{participationId}/report-data`,
   com os mesmos payloads. O individual verifica o vínculo da participação
   com a sessão antes de consultar eventos. Sessão ou participação inexistente,
   inclusive participação de outra sessão, retorna 404.
3. Projetar título, turma, professor e horários da sessão a partir de
   `sessoes_avaliacao` e `usuarios`. A entrada é o primeiro
   `conexoes.ingressado_em`; a saída vem de `participacoes.encerrado_em`.
   Preservar todas as conexões, inclusive encerradas, com horários próprios
   e hostname de `computadores`.
4. Ler alertas de `eventos.classificacao = alerta`, a linha do tempo de
   todos os eventos da participação e metadados de `evidencias` por
   `evento_id`. Ordenar por ocorrência, depois UUID da conexão em ordem
   textual, sequência crescente com ausência por último, recebimento e UUID
   textual do evento. Assim a sequência ordena empates dentro da conexão.
5. Proteger exatamente os dois GETs com `X-API-Key` e segredo externo
   `ARGOS_REPORT_DATA_API_KEY`. Chave ausente ou inválida, inclusive JWT
   sozinho, retorna 401. Sem segredo configurado ou com o mesmo segredo da
   reserva, a T51 retorna 503. A chave da reserva tem configuração e escopo
   próprios. O Report usa `REPORT_API_KEY` para chamar estas rotas.
6. Validar CT-118 e NFR-02 e os payloads com PostgreSQL semeado. Regenerar o
   OpenAPI e executar a verificação completa.

Pedido, estado e download públicos pertencem à T27. Ingestão e classificação
reais pertencem à T20, e o fluxo de recebimento e reconciliação de evidências
à T23. Consumo pelo Report contra o Compose real é uma validação de integração.

## Registro de implementação e validação

- `./mvnw.cmd -B -ntp spotless:apply`: código 0. A primeira compilação para
  regenerar o OpenAPI apontou a dependência direta de `spring-context` do
  adaptador JDBC de `evidence`. A dependência foi declarada.
- `./mvnw.cmd -B -ntp -pl application -am test "-Dtest=OpenApiDocumentTest,ReportDataApiIntegrationTest,ApplicationModulesTest" "-Dsurefire.failIfNoSpecifiedTests=false" "-Dargos.openapi.update=true"`:
  código 0 e 17 testes aprovados. A comparação com o OpenAPI da base confirmou
  que as URLs e os esquemas dos payloads de sucesso ficaram iguais.
- CT-118 e NFR-02 validados nos dois GETs com chave dedicada, ausência de
  chave, valor incorreto, chave da reserva e JWT de professor. A chave da
  T51 também foi recusada nos caminhos de reserva, públicos protegidos e
  JWKS, e nos POSTs para as duas URLs da T51.
- Os testes HTTP com PostgreSQL 16.6 semeado cobriram filtros de sessão,
  histórico de conexões, entrada e saída, timeline, alertas e evidências.
  A consulta individual para uma participação de outra sessão retornou
  404 sem chamar o leitor de eventos.
- `./mvnw.cmd -B -ntp clean verify`: código 0, 762 testes, zero falhas,
  erros ou ignorados. Evidências em `application/target/surefire-reports`
  e `target/t51-clean-verify.log`.
- O cliente real `ReportDataClient` consumiu os dois GETs do JAR do backend
  em loopback, com PostgreSQL 16.6 descartável. Validou geral, individual,
  conexão, evento, evidência e resposta 401 com chave incorreta. Evidência em
  `target/t51-consumption/result.log`. O aceite pelo Compose do sistema
  permanece pendente.
- A verificação dos eventos produzidos, sua classificação, integridade e
  reentrega depende da T20. A recepção, o vínculo e as transições reais dos
  metadados de evidência dependem da T23.
