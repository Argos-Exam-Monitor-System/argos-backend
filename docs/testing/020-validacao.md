# T35-backend — Registro de implementação e validação

Data: 07/12/2026. Branch `feature/metricas-resiliencia-api`; base develop
`01b0f3bf3b4bc2298960013386a88340bff29d2a`. Sem commit, push, merge ou deploy.
Este registro complementa a [SPEC-020](../specs/020-metricas-resiliencia-api.md).

## 1. Diagnóstico inicial

Issue #20 OPEN; dependência argos-infra#12 CLOSED, verificadas no GitHub CLI.
Branch já criada e exatamente sobre develop. Alterações prévias preservadas:
SPEC-020 não versionada e inclusão no índice. O backend tem T20/T21/T54, Boot 4,
contratos de identidade, auditoria e controles de qualidade integrados ao código.
O AGENTS tem trechos históricos de fundação; foram conferidos os fluxos atuais.
Somente `argos-backend` foi alterado; `argos-infra` foi consultado para leitura.

## 2. O que já existia

Actuator/health, Micrometer transitivo, JWT Nimbus com discovery adiado e cache,
validação de claims e papéis, distinção 401/403/503 nos filtros, publicação RabbitMQ
com confirmação, consumo transacional/idempotente, eventos internos de alertas e
registros, SSE após commit, JaCoCo/SpotBugs e teste de arquitetura modular.
Não existiam SDK, presign, adapter ou chamadas MinIO no backend; os módulos de
evidências/relatórios consultam metadados. Não foram reimplementados componentes.

## 3. Dependências e versões

Java 21; Maven Wrapper 3.9.11; Boot 4.1.2; Security 7.1.2; Modulith 2.1.2;
Micrometer 1.17.2. Adicionados Prometheus registry 1.17.2 e Resilience4j
circuitbreaker/retry/micrometer 2.4.0. Core Resilience4j é transitivo.
Bulkhead, RateLimiter e TimeLimiter transitivos excluídos. Sem starter Boot 3/4,
AOP, SDK MinIO, downgrade ou atualização indiscriminada. `spring-webmvc`,
`jakarta.servlet-api` provided e `micrometer-core` explicitados no módulo monitoring.
A resolução real e o problema do BOM estão descritos em [observability](../observability.md).

## 4. Módulos e arquivos alterados

| Módulo/local | Alteração |
| --- | --- |
| `pom.xml` | Gerenciamento explícito Resilience4j 2.4.0 |
| `auth/pom.xml`, `KeycloakSecurityConfiguration`, `IssuerJwtDecoder`, novo `ResilientJwksRestTemplate` | HTTP de JWKS protegido e URI configurada sem discovery |
| `monitoring/pom.xml`, novo `config/BusinessMetrics`, novo `http/controllers/BatchRejectionMetrics` | Contadores no módulo dono e recusas do handler real |
| `application/pom.xml`, novos `config/ResilienceConfiguration` e `MetricsSecurityConfiguration` | Registries/binders, Prometheus e cadeia de scrape |
| `application*.yml` | Configuração externalizada, health groups e loopback local; readiness sem db no profile sem DataSource |
| `application/src/test/.../KeycloakResilienceHttpTest`, `ResilientJwksRestTemplateTest`, `ResilienceConfigurationTest` | Falhas/retries, timeout, rotação, isolamento, auth e scrape |
| `EventBatchApiIntegrationTest`, `EventBrokerOutageIntegrationTest` | Contadores com banco/broker reais, rollback, confirmação e idempotência |
| `ArgosApplicationTest`, `support/FakeIssuer`, `support/WithoutDatabase` | Novas cadeias/grupos e cenários sintéticos de JWKS |
| `README`, `docs/architecture/dependencies`, SPEC e índice | Estado real, configuração e fronteiras preservadas |
| `docs/observability.md`, `020-insomnia.md`, `t35-event-batch.py`, este registro | Entrega infra/T42 e ensaio manual reproduzível |

Não foram alterados migrations, schema, outros módulos de negócio, cliente,
dashboard, federação SUAP nem arquivos dos demais repositórios.

## 5. Métricas implementadas

`argos_events_accepted_total`, `argos_alerts_generated_total` e
`argos_batches_rejected_total`; Counters Micrometer pré-registrados sem tags.
Incluem zero na primeira coleta. Métricas padrão HTTP/JVM e binders Resilience4j
também disponíveis. Contadores operacionais por JVM, sem armazenamento próprio
e sem equivalência com auditoria append-only.

## 6. Pontos de incremento

Eventos novos do cliente: callback após commit de `RegistroGravado` ou `AlertaGerado`.
Alertas efetivos do cliente/servidor: callback após commit de `AlertaGerado`.
INSERT idempotente descartado não publica novamente. Rollback não executa callback.
O 202 não incrementa e continua condicionado à confirmação RabbitMQ. Mensagem com
confirmação perdida mas posteriormente consumida conta uma vez no commit, conforme
o contrato de reenvio. Recusas: interceptor apenas do handler MVC de ingestão,
uma vez por 400/403/404/409/422/429/503 conhecido. Falhas dos filtros e erros genéricos
de outras rotas não entram. Detalhes e limites em [observability](../observability.md).

## 7. Chamadas externas protegidas

Consulta GET de JWKS em `auth`, somente quando uma chave é necessária. Cache,
validação JWT, tráfego RabbitMQ e operações de domínio não são envolvidos em retry.
Instância MinIO registrada, sem adapter para aplicar proteção. Essa limitação foi
confirmada pelo responsável; CA-05 não é declarado atendido artificialmente.

## 8. Circuit Breakers

`minio` e `keycloak` independentes: COUNT_BASED, janela 10, mínimo 5, limiar 50%,
aberto por 10 s, duas operações half-open. A janela mede operação lógica depois
dos retries. Uma falha não altera o estado da outra instância. Próxima chamada
necessária após espera permite recuperação; não é preciso restart.

## 9. Retries e timeouts

Até três tentativas totais, espera 200 ms, connect 2 s/read 3 s positivos.
Ordem `CircuitBreaker(Retry(HTTP))`; circuito aberto não entra no retry.
I/O e HTTP 429/500/502/503/504 transitórios; 400/403/404 e demais erros permanentes
ignorados pelo retry e pela janela de falhas. Orçamento nominal 15,4 s por consulta,
mais overhead de transporte/DNS/TLS; não é deadline global da requisição.
Não existe SDK MinIO com retries a combinar. Contagem HTTP de JWKS testada.

## 10. Tratamento de 503

Reaproveitado o fluxo existente do `BearerTokenAuthenticationFilter` com failure
handler `ProblemResponses` e resolver para `ApiExceptionHandler`. Falha de JWKS
necessário ou circuito aberto devolve ProblemDetail existente, sem endereço interno,
stack trace, token ou WWW-Authenticate. Códigos e Retry-After da ingestão preservados.
Não há implementação fictícia de resposta MinIO.

## 11. JWT com Keycloak offline

Inicializa sem discovery. Com chave em cache e token válido, valida localmente;
chave ausente e consulta indisponível: 503. Mantém 401 para token ausente ou
invalidade verificável e 403 para autorização negada. Testes incluem expiração,
assinatura inválida, rotação de kid e recuperação. Issuer/exp/sub/typ/azp, papéis,
matrícula, cache padrão e tokens da T55 preservados. Audience continua pendência
anterior, sem flexibilização nesta tarefa. Não aceita token sem verificar assinatura.

## 12. Segurança do scrape

Produção: header `X-API-Key`, segredo `ARGOS_METRICS_API_KEY`, independente de
Keycloak. Sem configuração/acesso incorreto: 403. Local: loopback explícito,
com API ligada em 127.0.0.1. Apenas GET; JWT não libera scrape. Apenas health e
prometheus expostos. Demais endpoints administrativos permanecem fechados.

## 13. Resultados dos testes

**PASS local:** `./mvnw clean verify`, em snapshot isolado de fontes idênticos ao
workspace, 5 min 14 s. **954 testes, 0 falhas, 0 erros, 0 ignorados**, em 62 suítes.
Spotless, Checkstyle e arquitetura modular aprovados; SpotBugs: **0 bugs nos dez
módulos**. JaCoCo agregado: **5911/6131 linhas (96,41%)**, **1320/1601 branches
(82,45%)**. Thresholds, testes e exclusões de qualidade preservados.
Os dois artefatos obrigatórios do CI existem e não estão vazios. Árvore de
dependências verbose resolvida sem conflitos nos grupos examinados, sem starter
Boot 3, SDK MinIO ou os mecanismos extras excluídos. `git diff --check`: PASS.
Não foi executado CI remoto.

Rodada focada inicial: 41 testes, 1 falha na expectativa antiga do corpo health;
ajustada para os dois grupos agora expostos. Cinco testes novos de JWKS e os 16
de ingestão passaram nessa rodada. Não foi tratada como aprovação final.

Primeiro `clean verify` na pasta aberta pela IDE: 954 testes, 3 falhas e 8 erros.
Houve recompilação concorrente de `target/classes`: classes tinham timestamps
posteriores à compilação Maven e faltava `ReportReservationController$1`; um
contexto também deixou de descobrir o registry. A rodada foi descartada como
evidência confiável do código e repetida com snapshot idêntico em `/tmp`, sem
alterar/excluir testes ou baixar thresholds. Uma tentativa anterior de baseline
também coincidiu com edições e foi interrompida; não é prova de falha preexistente.

## 14. Comandos para reexecução

Na raiz do backend, com JDK 21 e Docker disponíveis:

```bash
./mvnw clean verify
test -s application/target/site/jacoco-aggregate/index.html
test -s application/target/site/jacoco-aggregate/jacoco.xml
./mvnw -B dependency:tree -Dverbose \
  '-Dincludes=io.github.resilience4j:*,io.micrometer:*,org.springframework.security:*,io.minio:*'
git diff --check
```

O CI executa `./mvnw -B clean verify` e as duas verificações de artefato acima;
`-B` não muda os testes/checks. Evitar compilação automática da IDE escrevendo no
mesmo `target` durante Maven. Alternativa reproduzível: copiar somente os arquivos
versionados e novos não ignorados para `/tmp` e executar o mesmo wrapper lá.

Teste focado, se necessário após mudança relevante:

```bash
./mvnw -B -pl application -am test \
  -Dtest=KeycloakResilienceHttpTest,ResilientJwksRestTemplateTest,ResilienceConfigurationTest,IdentityProviderUnavailableTest,EventBatchApiIntegrationTest,EventBrokerOutageIntegrationTest \
  -Dsurefire.failIfNoSpecifiedTests=false
```

## 15. Roteiro completo do Insomnia

[020-insomnia.md](020-insomnia.md): infraestrutura, API, login Authorization
Code/PKCE, criação/autorização de sessão/participação, heartbeat, lote HMAC real,
recusa, contadores antes/depois, MinIO offline com pendência explícita, JWKS
cache quente/frio, códigos 401/403/503, recuperação e limpeza sem apagar volumes.
[Helper de lote](t35-event-batch.py) conferido com chave sintética, sintaxe Python,
JSON, sequências e dois HMACs. Nenhum token ou credencial vem preenchido.
Execução manual do roteiro: **A EXECUTAR**.

## 16. Comparação com critérios da SPEC-020

| Critério | Estado e evidência |
| --- | --- |
| CA-01 | PASS local: teste HTTP de scrape autorizado, chave ausente/incorreta e JWT insuficiente |
| CA-02/03/04 | PASS local: banco/broker reais, commit, reenvio idempotente, rollback, recusa e ausência de confirmação |
| CA-05 | BLOCKED: não existe integração MinIO na API; não declarar 503 fictício |
| CA-06 | Rotas atuais são independentes por ausência de adapter; ensaio Compose A EXECUTAR |
| CA-07/08/09/10 | PASS local para API: inicialização offline, cache quente/frio, rotação, indisponibilidade, 401/403/503 |
| CA-11/12/13 | PASS local para JWKS/registries: limites, timeout, isolamento e recuperação; HTTP MinIO BLOCKED |
| CA-14 | PASS local: counters sem tags e scrape sem os identificadores/segredos sintéticos testados |
| CA-15 | PASS local: inicialização com emissor parado e sem discovery |
| CA-16 | PASS local: clean verify, estilo, testes, JaCoCo, SpotBugs e arquitetura; CI remoto pendente |
| CA-17 | PENDENTE: CI remoto, revisão humana e merge não executados |

## 17. Evidências disponíveis para T42

Suíte usa dados/tokens sintéticos, emissores HTTP locais, PostgreSQL e RabbitMQ
Testcontainers, sem SUAP real. Resultados locais não aprovam integralmente
CT-098/099 ou NFR-06: cliente, fila offline, dashboard, evidências e serviços
integrados continuam sob responsabilidade dos cenários completos. Plano 5.6 e
Estratégia 5.5 conferidos com decisões posteriores PT-PD-14 e 0612-sso-max.
Resumo versionado: [020-resultados.json](020-resultados.json), com números por suíte,
contadores de cobertura, SpotBugs por módulo e SHA dos inputs de build conferidos.
Os fontes Java, POMs e configurações usados no snapshot correspondem ao workspace.

Artefatos locais preservados (ignorados pelo Git):

- `application/target/t35-verified/clean-verify.log` e `dependencies.log`;
- `application/target/t35-verified/surefire-reports/` (62 relatórios de suíte);
- `application/target/t35-verified/*-spotbugs.xml` (dez módulos, zero bugs);
- `application/target/t35-verified/prometheus-binders.txt` (probe sintético com as bibliotecas do JAR validado, não scrape do ambiente manual);
- `application/target/site/jacoco-aggregate/index.html` e `jacoco.xml`;
- `application/target/application-0.0.1-SNAPSHOT.jar`, binário validado para ensaio local.

Com os mesmos fontes em `/tmp/argos-t35-verify-xlreutgr`, as 11 falhas/erros de
classes da primeira rodada não se reproduziram. Não foi necessário corrigir código
anterior de migrations/reservas, ignorar casos ou reduzir controles de qualidade.

## 18. Pendências externas

Adapter MinIO e sua rota/conversão HTTP; T35-infra configurando scrape; ensaio
manual; cobertura integrada T42; CI remoto; PR/revisão humana e merge.
SPEC permanece fora de CONCLUÍDA. Nenhuma alteração no SUAP ou em validade de token.

## 19. Configuração necessária à T35-infra

Alvo interno **`api:8080/actuator/prometheus`**, GET, header `X-API-Key` com segredo
próprio repassado à API por `ARGOS_METRICS_API_KEY`. Não há exposição pública pelo
Nginx atual. Métricas de negócio e famílias Resilience4j, com `name=minio/keycloak`,
estão em [observability](../observability.md).
Não depender de Keycloak para coletar. Não habilitar endpoints administrativos.
Nenhum Compose ou painel foi implementado nesta entrega.

## 20. Sugestão de commit e PR

Commit: `feat(observability): adiciona métricas Prometheus e resiliência do JWKS (#20)`.

Título de PR: `T35-backend: métricas da API e resiliência das consultas JWKS`.
Base: `develop`; origem: `feature/metricas-resiliencia-api`.

Descrição sugerida: expõe contadores pós-commit/idempotentes e scrape com chave
independente de Keycloak; protege apenas consultas necessárias de JWKS com Retry,
Circuit Breaker e timeouts, preservando validação/cache JWT e códigos existentes.
Registra instância MinIO independente, mas deixa explícita a ausência do adapter
na API. Anexar os resultados locais da seção 13, roteiro Insomnia e pendências CA-05/CA-17.
Não marcar revisão ou CI remoto como aprovados com base apenas em execução local.
