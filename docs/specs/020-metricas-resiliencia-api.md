# SPEC-020 — Métricas e Resilience4j na API

## 1. Identificação

| Campo | Valor |
|---|---|
| Issue | #20 |
| Tarefa | T35-backend |
| Repositório | argos-backend |
| Sprint | 7 |
| Estimativa | 2 SP |
| Dificuldade | Média |
| Status | EM TESTES |
| Branch | feature/metricas-resiliencia-api |
| Dependência | argos-infra#12 — T34 |
| Versão da especificação | 1.1.0 |
| Responsável | Vitor (issue #20) |
| Link da issue | https://github.com/Argos-Exam-Monitor-System/argos-backend/issues/20 |

### Diagnóstico inicial — 07/12/2026

Solicitação explícita de implementação recebida com esta spec APROVADA. Branch
`feature/metricas-resiliencia-api`, HEAD inicial `01b0f3b` (develop com T21/T54).
Alterações locais anteriores: esta spec ainda não versionada e linha do índice;
preservadas. Issue #20 OPEN e argos-infra#12 CLOSED consultadas via GitHub CLI.
Compose atual: base `compose.yaml`, desenvolvimento `compose.override.yaml`,
produção `compose.prod.yaml`; API interna em 8080, apenas Nginx publica 80/443.

Já existem Actuator (só health exposto), Micrometer transitivo, JWT Nimbus com
discovery adiado e cache padrão, tratamento 401/403/503 nos filtros de segurança,
publicação RabbitMQ com confirmação e consumo idempotente/transacional, eventos
internos de alerta e registro, JaCoCo, SpotBugs e verificação Modulith.

Não existem SDK/cliente MinIO, presign ou chamadas de rede ao armazenamento na API.
`evidence` e `reports` consultam metadados; a rota de conteúdo é contrato futuro.
Não é possível demonstrar 503 de MinIO numa rota implementada sem ampliar o escopo.
Registrar instância independente não equivale a proteger uma integração inexistente.
O responsável confirmou em 07/12: seguir com o código atual e documentar essa
pendência, sem incorporar outra branch nem implementar o adapter ausente.

Plano mínimo: reaproveitar eventos internos após commit para os contadores; contar
recusas apenas na rota MVC de ingestão; expor Prometheus com acesso independente de
Keycloak; proteger somente o HTTP de JWKS com bibliotecas core Resilience4j;
preservar validação/cache JWT; testar limites, isolamento e regressão; documentar
pendência MinIO, operação local e entrega à T35-infra. Sem migrations.

## 2. Contexto

A API do ARGOS depende de serviços externos para determinadas operações, incluindo o armazenamento de evidências e relatórios no MinIO e a autenticação institucional intermediada pelo Keycloak.

A indisponibilidade temporária desses serviços não deve causar a interrupção integral da API.

Além disso, a infraestrutura necessita de métricas operacionais e de negócio para acompanhar a disponibilidade, o processamento de eventos e a geração de alertas.

A T35-backend estabelece a instrumentação da API e os mecanismos de tolerância a falhas necessários para essa finalidade.

## 3. Objetivo

Disponibilizar métricas da API em formato Prometheus por meio do Micrometer e Spring Boot Actuator.

Implementar Circuit Breaker e Retry com Resilience4j nas chamadas externas ao MinIO e ao Keycloak, preservando a disponibilidade das funcionalidades que não dependem dos serviços indisponíveis.

## 4. Escopo

### 4.1. Observabilidade

- Spring Boot Actuator.
- Micrometer.
- Registro de métricas Prometheus.
- Métricas HTTP, JVM e demais métricas padrão aplicáveis.
- Métricas de negócio.
- Métricas dos mecanismos de resiliência.
- Endpoint de exposição das métricas.
- Configuração segura de acesso.

### 4.2. Resiliência

- Circuit Breaker para chamadas ao MinIO.
- Circuit Breaker para chamadas ao Keycloak.
- Retry limitado para falhas transitórias.
- Timeouts explícitos nas operações externas.
- Tratamento consistente de indisponibilidade.
- Retorno HTTP 503 nas operações efetivamente afetadas.
- Preservação das operações independentes.
- Recuperação automática após o retorno dos serviços.

## 5. Fora do escopo

- Implantação do Prometheus.
- Configuração de Grafana.
- Criação de dashboards de observabilidade.
- Configuração de alertas operacionais externos.
- Alterações no repositório argos-infra.
- Alterações no Serviço de Evidências.
- Alterações no Serviço de Relatórios.
- Alterações no cliente desktop.
- Alterações na dashboard.
- Redesenho dos mecanismos de autenticação.
- Alterações na federação SUAP implementada pela T33.
- Substituição da política de DLQ do RabbitMQ.
- Criação de infraestrutura própria de observabilidade.

O painel de métricas pertence à T35-infra.

## 6. Referências

- Issue argos-backend#20.
- Issue argos-infra#12.
- AGENTS.md.
- docs/specs/TEMPLATE.md.
- Documentação oficial vigente do projeto.
- Contrato de identidade.
- Contrato de eventos e integridade.
- Contrato de evidências.
- Decisões oficiais do ARGOS.
- Plano de Testes vigente.
- Estratégia de Testes vigente.
- SPEC-008 — atualização do Spring Boot, conforme nomenclatura efetiva.
- SPEC-021 — qualidade de código e testes, conforme nomenclatura efetiva.
- Spring Boot Actuator.
- Micrometer.
- Spring Security OAuth2 Resource Server.
- Resilience4j.

## 7. Requisitos funcionais

### RF-T35-01 — Exposição de métricas

A API deverá expor métricas em formato compatível com Prometheus.

Endpoint esperado:

GET /actuator/prometheus

O endpoint deverá ser acessível ao coletor autorizado e nos ambientes locais de teste.

A exposição em produção deverá respeitar os mecanismos de segurança da infraestrutura.

### RF-T35-02 — Eventos aceitos

A API deverá contabilizar eventos efetivamente aceitos conforme o contrato de processamento vigente.

Nome proposto no Micrometer:

argos.events.accepted

Nome esperado na exposição Prometheus:

argos_events_accepted_total

A unidade contabilizada é o evento, e não a requisição ou o lote.

Eventos rejeitados não deverão incrementar esse contador.

Eventos duplicados ou reenviados não deverão ser contabilizados como novos eventos aceitos quando o contrato de idempotência determinar que já foram aceitos anteriormente.

O incremento deverá ocorrer após a confirmação efetiva da aceitação, evitando contabilizar operações posteriormente revertidas ou não confirmadas.

### RF-T35-03 — Alertas gerados

A API deverá contabilizar alertas efetivamente gerados.

Nome proposto no Micrometer:

argos.alerts.generated

Nome esperado na exposição Prometheus:

argos_alerts_generated_total

O incremento deverá ocorrer após a criação efetiva do alerta.

Reprocessamentos idempotentes, consultas e notificações repetidas não deverão contabilizar o mesmo alerta como uma nova geração.

### RF-T35-04 — Lotes recusados

A API deverá contabilizar lotes efetivamente recusados pelo fluxo de ingestão.

Nome proposto no Micrometer:

argos.batches.rejected

Nome esperado na exposição Prometheus:

argos_batches_rejected_total

A unidade contabilizada é o lote recusado.

Uma requisição recusada contendo vários eventos deverá incrementar esse contador uma única vez.

Os motivos considerados recusa deverão respeitar o contrato vigente de ingestão.

Não contabilizar indiscriminadamente qualquer resposta HTTP 4xx ou 5xx de outras rotas como lote recusado.

### RF-T35-05 — Resiliência do MinIO

As chamadas externas realizadas pela API ao MinIO deverão possuir proteção por Circuit Breaker e Retry, respeitando a natureza de cada operação.

Durante a indisponibilidade:

- Operações que dependam efetivamente do MinIO deverão responder HTTP 503 quando a operação não puder ser concluída.
- Operações independentes deverão continuar funcionando.
- A API não deverá retornar sucesso fictício.
- Evidências e relatórios não deverão sofrer alterações indevidas de estado.

### RF-T35-06 — Resiliência do Keycloak

As chamadas externas efetivamente realizadas pela API ao Keycloak deverão possuir proteção por Circuit Breaker e Retry.

Quando a API possuir as chaves públicas necessárias, os tokens válidos deverão continuar sendo verificados localmente, respeitando integralmente os mecanismos de segurança existentes.

Quando a validação depender de uma consulta externa indisponível, a API deverá responder HTTP 503.

A indisponibilidade do Keycloak não autoriza:

- Aceitação de tokens sem assinatura válida.
- Aceitação de tokens expirados.
- Aceitação de tokens com issuer incorreto.
- Concessão de papéis sem validação.
- Extensão artificial da validade de tokens.
- Utilização de autenticação alternativa insegura.

Tokens inválidos deverão continuar resultando em HTTP 401 quando sua invalidade puder ser determinada.

Usuários autenticados sem autorização deverão continuar recebendo HTTP 403.

### RF-T35-07 — Recuperação

Após o retorno de uma dependência indisponível, o Circuit Breaker deverá permitir novas tentativas conforme sua configuração.

A API deverá recuperar o funcionamento da operação afetada sem necessidade de reinicialização manual, respeitando as condições de recuperação do serviço externo.

### RF-T35-08 — Isolamento

Os Circuit Breakers do MinIO e do Keycloak deverão possuir instâncias independentes.

A indisponibilidade de um serviço não deverá abrir o circuito do outro.

## 8. Requisitos não funcionais

### RNF-T35-01 — Compatibilidade

Preservar a versão vigente do Spring Boot, Java, Spring Security e demais dependências estruturais.

O Resilience4j deverá ser compatível com a versão efetivamente utilizada pelo backend.

Não realizar downgrade do Spring Boot.

### RNF-T35-02 — Segurança

Preservar integralmente os controles de autenticação, autorização, assinatura, integridade e segregação de papéis.

Não expor informações sensíveis nas respostas de erro ou métricas.

### RNF-T35-03 — Cardinalidade

As métricas não deverão utilizar identificadores individuais como labels.

São proibidos como labels:

- Matrículas.
- IDs de usuários.
- IDs de sessões.
- IDs de eventos.
- IDs de evidências.
- Tokens.
- Endereços de e-mail.
- Caminhos individuais de objetos.

Categorias ou motivos poderão ser utilizados somente quando possuírem conjunto limitado e controlado de valores.

### RNF-T35-04 — Falhas limitadas

Retries e timeouts deverão possuir limites explícitos.

Não permitir chamadas bloqueadas indefinidamente, retries infinitos ou tempestades de requisições.

### RNF-T35-05 — Idempotência

Não repetir automaticamente operações que possam gerar efeitos colaterais sem comprovação de idempotência.

Preservar os contratos de processamento de eventos, evidências, relatórios e mensageria.

### RNF-T35-06 — Modularidade

Preservar a arquitetura modular vigente.

A instrumentação deverá ser inserida nos módulos responsáveis pelos respectivos acontecimentos de negócio.

Não criar dependências circulares entre módulos.

### RNF-T35-07 — Qualidade

A implementação deverá passar pelos testes automatizados, análise estática e verificações de arquitetura já configurados no projeto.

## 9. Métricas propostas

| Métrica Prometheus | Tipo | Unidade |
|---|---|---|
| argos_events_accepted_total | Counter | Evento aceito |
| argos_alerts_generated_total | Counter | Alerta gerado |
| argos_batches_rejected_total | Counter | Lote recusado |

Também deverão estar disponíveis as métricas padrão aplicáveis do Actuator e as métricas das instâncias Resilience4j.

Os nomes definitivos deverão respeitar convenções existentes e o contrato de coleta com a T35-infra.

Os contadores representam métricas operacionais acumuladas desde a inicialização do processo. Não constituem um mecanismo de auditoria persistente nem substituem os registros de negócio.

## 10. Configuração inicial proposta de resiliência

Os seguintes valores constituem uma proposta inicial, sujeita à validação dos contratos, timeouts e infraestrutura existentes.

| Propriedade | Valor inicial |
|---|---|
| Sliding window type | COUNT_BASED |
| Sliding window size | 10 |
| Minimum number of calls | 5 |
| Failure rate threshold | 50% |
| Wait duration in open state | 10 segundos |
| Permitted calls in half-open state | 2 |
| Retry max attempts | 2, incluindo a chamada inicial (revisão de 07/12: com 3, o pior caso com o Keycloak travado chegava a ~15 s por requisição até o circuito abrir; com 2, ~10 s) |
| Retry wait duration | 200 ms |
| Connect timeout | 2 segundos |
| Read timeout | 3 segundos |

Instâncias propostas:

- minio.
- keycloak.

Os valores deverão ser externalizados e testados de maneira determinística.

A composição entre Retry e Circuit Breaker deverá ser explícita, evitando novas tentativas sobre circuitos abertos e multiplicação indevida de retries internos dos SDKs.

Não repetir erros permanentes, falhas de autenticação, erros de autorização ou erros de negócio.

## 11. Contrato de respostas HTTP

| Cenário | Resposta esperada |
|---|---|
| Operação válida e dependências disponíveis | Resposta normal da rota |
| MinIO indisponível em operação que depende dele | 503 |
| MinIO indisponível em operação independente | Resposta normal |
| Keycloak indisponível e token validável localmente | Resposta normal |
| Keycloak indisponível e chave necessária indisponível | 503 |
| Circuito aberto em operação dependente | 503 |
| Token comprovadamente inválido ou expirado | 401 |
| Ausência de token em rota protegida | 401 |
| Usuário sem autorização | 403 |
| Recurso inexistente | Código original do contrato |
| Erro de validação de negócio | Código original do contrato |

As respostas deverão seguir o formato de erros vigente da API.

Não introduzir outro formato global de erro exclusivamente para esta tarefa.

## 12. Health checks

A liveness da API não deverá indicar falha apenas porque MinIO ou Keycloak estão indisponíveis.

Os indicadores de saúde existentes deverão continuar representando corretamente as dependências monitoradas.

A política de readiness deverá preservar o atendimento das rotas independentes, evitando que a infraestrutura retire toda a API de circulação devido a uma falha parcial.

Não mascarar falhas reais de inicialização ou indisponibilidade de dependências essenciais.

## 13. Critérios de aceitação

| ID | Critério |
|---|---|
| CA-01 | Endpoint Prometheus disponível para coleta autorizada |
| CA-02 | Contador de eventos aceitos incrementado corretamente |
| CA-03 | Contador de alertas gerados incrementado corretamente |
| CA-04 | Contador de lotes recusados incrementado corretamente |
| CA-05 | Operações dependentes do MinIO retornam 503 quando indisponível |
| CA-06 | Operações independentes continuam funcionando durante queda do MinIO |
| CA-07 | API continua disponível durante queda do Keycloak |
| CA-08 | Tokens válidos verificáveis localmente continuam sendo aceitos |
| CA-09 | Falha de comunicação necessária com Keycloak resulta em 503 |
| CA-10 | Respostas 401 e 403 continuam respeitando os contratos existentes |
| CA-11 | Circuit Breakers e retries funcionam com limites configurados |
| CA-12 | Dependências recuperam suas operações após retorno |
| CA-13 | Circuit Breakers independentes |
| CA-14 | Ausência de dados sensíveis nas métricas |
| CA-15 | Inicialização sem dependência obrigatória de discovery remoto do Keycloak |
| CA-16 | Testes e análise estática aprovados |
| CA-17 | CI remoto aprovado, PR revisado e integrado ao develop |

## 14. Estratégia de testes

### Testes unitários

- Incremento correto dos contadores.
- Ausência de incremento indevido.
- Classificação de exceções transitórias e permanentes.
- Configuração dos mecanismos de resiliência.
- Limitação do Retry.
- Abertura e recuperação do Circuit Breaker.

### Testes de integração

- Endpoint Prometheus.
- Formato e nomes das métricas.
- Ingestão de eventos válidos.
- Lotes recusados.
- Geração e reprocessamento de alertas.
- Rollback e confirmação de operações.
- Indisponibilidade simulada do MinIO.
- Indisponibilidade simulada do Keycloak/JWKS.
- Validação de JWT com chave disponível.
- Preservação dos códigos 401 e 403.
- Independência entre Circuit Breakers.
- Inicialização com Keycloak indisponível.
- Recuperação das dependências.

### Testes manuais

Utilizar o Compose de desenvolvimento e o Insomnia para validar os serviços reais.

Interromper somente o MinIO ou Keycloak do ambiente local autorizado.

Verificar rotas afetadas e independentes, métricas e recuperação.

Não interromper serviços de produção.

## 15. Relação com o Plano de Testes

Conferir a versão vigente do Plano de Testes.

Conferidos o Plano **5.6** e a Estratégia **5.5**, originais versionados em
`argos-infra/docs/project/testes`, com o registro de decisões vigente:
CT-098 trata da indisponibilidade do Keycloak durante a prova, CT-099 trata da
expiração do token e NFR-06 trata da resiliência de comunicação. A PD-14 citada
no Plano foi posteriormente resolvida por `PT-PD-14` (03/12), complementada por
`0612-sso-max` (06/12); não é autorização para a API aceitar token expirado.

Esses casos possuem responsabilidades que ultrapassam a API. Os testes desta tarefa deverão registrar a cobertura correspondente ao backend, sem declarar aprovação integral de cenários que exigem outros componentes.

## 16. Evidências

Registrar:

- Comandos executados.
- Ambiente e versões.
- Resultados dos testes.
- Métricas antes e depois das operações.
- Códigos HTTP durante as falhas.
- Estados dos Circuit Breakers.
- Recuperação após retorno das dependências.
- Resultado de testes e análise estática.
- Pendências externas.

Não registrar tokens, credenciais ou dados pessoais.

## 17. Critério de pronto

- Critérios de aceitação atendidos.
- API permanece disponível durante indisponibilidade parcial.
- Métricas expostas corretamente.
- Testes automatizados aprovados.
- Análise estática aprovada.
- Evidências disponíveis para T42.
- Documentação atualizada.
- CI remoto aprovado.
- PR revisado por outra pessoa.
- Integração ao develop.

## 18. Histórico

| Versão | Alteração |
|---|---|
| 1.0 | Especificação inicial da T35-backend |
| 1.1.0 | Diagnóstico, implementação autorizada, rastreabilidade atualizada, limites MinIO e documentação operacional |

## 19. Rastreabilidade e regras preservadas

Complementa as seções anteriores com os campos do TEMPLATE vigente, sem criar
identificadores oficiais novos. As RF-T35/RNF-T35 acima são requisitos locais
desta spec, não renumeração dos requisitos de produto.

| Tipo | Identificadores/fontes vigentes | Cobertura da tarefa |
| --- | --- | --- |
| Requisitos | RF-03, RF-35, RF-37, RF-39; RNF-06, RNF-07, RNF-21, RNF-24 | Validação local de identidade, ingestão/idempotência e contadores; indisponibilidade HTTP necessária |
| Regras | RN-08, RN-11, RN-13, RN-17, RN-23; B8 | Alerta não determina fraude; propriedade/papéis, integridade e idempotência preservadas |
| Casos de uso | Autenticar-se via Sistema Institucional; Acompanhar Eventos e Alertas da Sessão | Apenas a parte da API |
| Casos oficiais | CT-098, CT-099, NFR-06; regressão CT-055, CT-094, CT-095, MQ-001, MQ-004, MQ-007, MQ-010, DER-006/007 e NFR-21 | Sem declaração de PASS integrado do desktop/dashboard/SUAP/evidências |
| Decisões | `007-R-02`, `PT-PD-01`, `PT-PD-14`, `0612-sso-max`, `015-P-06`, `015-Q-03`, `INF-I8` | azp/issuer, alertas na tabela eventos, validade dos tokens, confirmação do broker e Compose existentes |

Fontes consultadas: `argos-infra/docs/project/{decisoes,glossario}.md`,
`contratos/{README,identidade,eventos-e-integridade,evidencias}.md`, Plano 5.6 e
Estratégia 5.5; SPEC-008, SPEC-021, matriz modular, contratos HTTP/mensageria e
POMs/configuração/CI locais. Issue #20 e dependência #12 lidas pelo GitHub CLI;
a consulta web pública inicial falhou, sem impedir o acesso autenticado posterior.
Nenhum arquivo de outro repositório foi alterado.

Aceitação operacional: um evento conta quando a gravação de uma linha nova do
cliente foi confirmada por commit do consumidor, após entrega pelo broker.
O recebimento/202 sozinho não incrementa. Confirmação de publicação perdida pode
coexistir com consumo posterior: o evento então conta somente após persistência,
uma vez, conforme o contrato de reenvio idempotente da T20.

## 20. Plano de implementação

- [x] Identificar versões, mecanismos existentes, contratos, estado local e T34.
- [x] Registrar contadores sem tags e incrementar apenas após commit dos eventos internos existentes.
- [x] Contar recusas conhecidas do handler de ingestão, preservando erros originais.
- [x] Expor scrape com chave independente de JWT e loopback explícito no local.
- [x] Proteger transporte JWKS com registries core, timeout e retry limitados; manter cache/claims/papéis.
- [x] Registrar instâncias independentes e binders únicos de resiliência.
- [x] Preparar testes determinísticos, documentação, helper e roteiro Insomnia.
- [x] Concluir validação automatizada completa e registrar resultados reais na seção 22.
- [ ] Execução manual pelo responsável, CI remoto, revisão e integração.

## 21. Dependências e decisões pendentes

| Item | Efeito | Estado |
| --- | --- | --- |
| argos-infra#12 / T34 | Compose e publicação do sistema | CLOSED no GitHub; estrutura conferida somente para leitura |
| Integração real MinIO na API | Sem rota/adaptador para demonstrar CA-05 ou recuperação HTTP do armazenamento | BLOCKED; limitação aceita pelo responsável em 07/12 |
| T35-infra | Injetar chave de scrape na API/coletor e coletar porta interna 8080 | PENDENTE; contrato em `docs/observability.md` |
| Audience JWT | Pendência anterior da SPEC-007; `azp` continua obrigatório | PENDENTE, sem ampliar a T35 |
| CT-098/099 e NFR-06 completos | Exigem desktop, dashboard, serviços e ambiente integrado | PENDENTE para T42; cobertura somente da API |
| Insomnia/Compose manual | Ensaio real pelo responsável | A EXECUTAR |
| CI remoto, revisão humana, merge | CA-17 e pronto da issue | PENDENTE; não executados automaticamente |

## 22. Registro de implementação e validação

Registro detalhado: [020-validacao](../testing/020-validacao.md).
Configuração e contrato de scrape: [observability](../observability.md).
Roteiro manual: [020-insomnia](../testing/020-insomnia.md), com métodos, URLs,
headers, corpos, tokens necessários, diferenças de contadores, comandos de
interrupção/restauração e limites dos cenários de armazenamento.

`./mvnw clean verify`: **PASS**, 954 testes, 0 falhas, 0 erros, 0 ignorados;
Spotless/Checkstyle, arquitetura modular, JaCoCo e SpotBugs (0 bugs nos dez módulos)
PASS. Build de 5 min 14 s em snapshot de fontes idênticos, isolado da compilação
concorrente da IDE. SHA dos inputs conferido com o workspace. Artefatos obrigatórios
do CI (HTML/XML agregados) existentes. `dependency:tree -Dverbose` PASS; versões
Boot/Security/Micrometer preservadas, sem starter Boot 3 nem mecanismos extras.
`git diff --check` PASS. Detalhes e evidências: registro acima e
[020-resultados.json](../testing/020-resultados.json).

JaCoCo agregado: 5911/6131 linhas (96,41%), 1320/1601 branches (82,45%). Os
thresholds existentes não foram alterados. Insomnia, CI remoto e revisão não
foram executados. Status EM TESTES reflete essa etapa e a pendência MinIO aceita.

## 23. Definition of Done acompanhada

- [x] Alterações restritas à issue e ao repositório autorizado, sem migration.
- [x] Compatibilidade Boot 4, integridade, idempotência e controles JWT preservados no código.
- [x] Documentação, rastreabilidade e pendências atualizadas.
- [ ] Todos os critérios de aceitação (MinIO depende de adapter ainda ausente).
- [x] Validação automatizada final registrada.
- [ ] Teste manual e evidências integradas T42.
- [ ] CI remoto aprovado, revisão humana e integração ao develop.

O status não será CONCLUÍDA enquanto esses critérios não forem satisfeitos.
