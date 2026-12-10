# ARGOS · Backend

O ARGOS apoia o acompanhamento de avaliações presenciais. Durante uma sessão autorizada, o Cliente registra sinais do computador do participante. O professor acompanha a sessão no Dashboard e avalia os alertas no contexto da prova. Eventos e alertas são insumos para análise humana e não comprovam fraude automaticamente.

O `argos-backend` é a API central do sistema: um monólito modular em Java 21 e Spring Boot que guarda o domínio, decide quem pode fazer o quê e coordena os demais componentes. É o ponto de partida para quem precisa entender uma regra de sessão, integrar um componente à API ou acompanhar o caminho de um evento do Cliente até o Dashboard.

## O que a API oferece

- **Sessões e presets.** O professor monta a blacklist a partir do catálogo e de presets compartilhados, cria a sessão com código de ingresso e horário-limite de até 4 h, inicia, prorroga e encerra. A sessão termina sozinha no horário-limite.
- **Participação e presença.** O participante pede ingresso pelo Cliente e o professor aprova ou recusa. O heartbeat entrega ao Cliente a blacklist assinada, a chave HMAC e o token da prova, e marca a desconexão depois de 15 s sem sinal. A troca de computador e a conexão simultânea também passam pela API.
- **Eventos e alertas.** A API aceita os lotes de eventos com `202`, processa pela fila, descarta repetições, confere a cadeia de HMAC e reaplica a blacklist da sessão para classificar registros e alertas.
- **Acompanhamento ao vivo.** O Dashboard recebe pedidos de ingresso, conexões, eventos, alertas e o andamento dos relatórios por SSE, e o professor marca os alertas analisados.
- **Evidências e relatórios.** A API reconcilia os prints recebidos pelo Serviço de Evidências, pede os PDFs ao Serviço de Relatórios e entrega os dois ao professor dono e ao coordenador.
- **Histórico, coordenação e auditoria.** O coordenador consulta todas as sessões sem conduzi-las. As ações principais ficam numa trilha de auditoria, e uma rotina diária expurga os dados com mais de 180 dias.

## Arquitetura

O Cliente e o Dashboard chamam a API por REST sob `/api/v1`, com o token do Keycloak. A API guarda os registros no PostgreSQL, usa o RabbitMQ para o lote de eventos e para conversar com os serviços, e lê do MinIO os prints e os PDFs. O Serviço de Evidências recebe os arquivos direto do Cliente, autorizado pelo token da prova que a API assina. O Serviço de Relatórios consome os pedidos da fila e busca os dados nas rotas internas da API. O Cliente e o Dashboard nunca acessam o banco, as filas ou o armazenamento.

Por dentro, cada área é um módulo Maven verificado pelo Spring Modulith. Um módulo só usa a `api` do outro, os efeitos colaterais viajam como eventos de aplicação e cada módulo é dono das próprias tabelas.

| Módulo | Responsabilidade |
| --- | --- |
| `application` | Inicialização, segurança HTTP, erros, OpenAPI, migrations e testes |
| `auth` | Token do Keycloak, papéis, dono da sessão, chave de assinatura e JWKS |
| `presets` | Catálogo de itens da blacklist e presets compartilhados |
| `sessions` | Ciclo de vida da sessão, código, horário-limite, blacklist, histórico e coordenação |
| `participation` | Ingresso, aprovação, heartbeat, presença e troca de computador |
| `monitoring` | Lote de eventos, fila, cadeia de HMAC, reaplicação da blacklist e alertas |
| `evidence` | Evidências pendentes, reconciliação e download dos prints |
| `realtime` | Stream SSE por sessão e alerta analisado |
| `reports` | Pedido, situação e download dos relatórios e rotas internas de dados |
| `audit` | Trilha de auditoria e consulta do coordenador |

Consulte os [módulos e camadas](docs/architecture/modules.md), a [matriz de dependências](docs/architecture/dependencies.md) e a [arquitetura C4](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/develop/docs/project/arquitetura/README.md) do projeto.

## Documentação

| Local | Conteúdo |
| --- | --- |
| [argos-infra/docs/project](https://github.com/Argos-Exam-Monitor-System/argos-infra/tree/develop/docs/project) | Fonte de verdade do projeto: requisitos, [registro de decisões](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/develop/docs/project/decisoes.md), contratos comuns, modelo de dados, glossário e Plano de Testes. Prevalece sobre os documentos daqui (`0312-Q15`) |
| [Guia de desenvolvimento](docs/desenvolvimento.md) | Perfis, variáveis de ambiente, Swagger, segurança, integrações, rotinas agendadas, testes e imagem Docker |
| [docs/openapi](docs/openapi/openapi.json) e [docs/contracts](docs/contracts/messaging.md) | Contrato da API, mensagens das filas e [eventos entre módulos](docs/contracts/application-events.md) |
| [SPECs](docs/specs/README.md) e [ADRs](docs/adr/README.md) | Especificações por issue e registro das decisões de arquitetura da API |
| [docs/testing](docs/testing/) e [docs/quality](docs/quality/) | Roteiros manuais no Insomnia, validações, teste de mutação e análise estática |
| [AGENTS.md](AGENTS.md) | Processo de desenvolvimento para pessoas e agentes |

## Desenvolvimento

Use JDK 21 e Docker Engine. O Maven vem pelo Wrapper (`./mvnw`, ou `mvnw.cmd` no Windows). A API roda no host e usa as dependências do [argos-infra](https://github.com/Argos-Exam-Monitor-System/argos-infra), clonado ao lado deste repositório e iniciado conforme o README de lá.

```bash
git clone https://github.com/Argos-Exam-Monitor-System/argos-backend.git
cd argos-backend
git switch develop
```

Copie o [`.env.example`](.env.example) e preencha com as mesmas credenciais do `.env` do `argos-infra`. O `.env` fica fora do Git, e o Spring Boot não o lê sozinho: exporte as variáveis antes de subir a API. Execute na raiz do clone.

```bash
cp -n .env.example .env
set -a; source .env; set +a

./mvnw clean package
java -jar application/target/application-0.0.1-SNAPSHOT.jar --spring.profiles.active=local
```

O `package` roda os testes e precisa do Docker. O perfil `local` aplica as migrations ao subir, gera uma chave de assinatura e um segredo HMAC efêmeros e liga o Swagger. Com o RabbitMQ, o MinIO ou o Keycloak fora do ar, a API sobe mesmo assim e só as rotas que dependem deles respondem `503`.

| Endereço | Finalidade e acesso |
| --- | --- |
| `http://127.0.0.1:8080/api/v1` | Rotas do Cliente e do Dashboard. Token do Keycloak no header `Authorization: Bearer` |
| `http://127.0.0.1:8080/swagger-ui/index.html` | Swagger UI, só no perfil `local`. O JSON fica em `/v3/api-docs` |
| `http://127.0.0.1:8080/actuator/health` | Saúde da aplicação, sem autenticação |
| `http://127.0.0.1:8080/actuator/prometheus` | Métricas, por loopback no `local` e com chave em produção |
| `http://127.0.0.1:8080/.well-known/jwks.json` | Chave pública do token da prova, usada pelo Serviço de Evidências |
| `http://127.0.0.1:8080/api/v1/internal/...` | Rotas do Serviço de Relatórios, com API key no header `X-API-Key` |

O token vem do login do Dashboard ou do Cliente no realm `argos-dev`. Faça o login por `localhost`, e não por `127.0.0.1`, porque o emissor do token precisa ser igual ao configurado na API. Os roteiros do Insomnia em [docs/testing](docs/testing/) mostram como obter os tokens dos papéis e chamar as rotas. A lista completa de variáveis e o que muda em cada perfil estão no [guia de desenvolvimento](docs/desenvolvimento.md#variáveis-de-ambiente).

## Testes e qualidade

```bash
./mvnw spotless:apply        # formata o Java; revise o diff antes de manter
./mvnw clean verify          # estilo, compilação, testes, cobertura e SpotBugs
./mvnw -B test-compile org.pitest:pitest-maven:mutationCoverage   # teste de mutação
```

Os testes de integração sobem PostgreSQL, RabbitMQ e MinIO reais pelo Testcontainers e exercitam as rotas com um servidor HTTP e um emissor OIDC falso. O teste de arquitetura do Modulith reprova o build quando um módulo usa o interno de outro, e a matriz de autorização percorre todas as operações do contrato com cada papel. Cada classe de teste cita os casos do Plano de Testes da sua spec.

O workflow de CI executa `./mvnw -B clean verify` em push e pull request, publica a cobertura do JaCoCo e o relatório do PIT como artefatos e constrói a imagem Docker. Detalhes em [testes e qualidade](docs/desenvolvimento.md#testes-e-qualidade).

## Produção

A API roda como contêiner no Compose de produção do `argos-infra`, que constrói a imagem a partir do [Dockerfile](Dockerfile) multi-stage na versão aprovada. O Nginx publica `/api/` com HTTPS, desliga o buffering no stream SSE e não expõe as rotas internas nem o Actuator.

Fora do perfil `local`, a API não sobe sem `KEYCLOAK_ISSUER_URI`, `ARGOS_SIGNING_KEY` e `ARGOS_HMAC_SECRET`, e o Swagger fica desligado. Uma instância atende o sistema inteiro, porque os streams SSE ficam em memória. O procedimento de deploy, atualização e rollback está no [guia de deploy](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/develop/docs/infra/deploy.md) do `argos-infra`.

## Segurança e proteção de dados

A API aceita só o token do Keycloak emitido para o Dashboard ou o Cliente e autoriza por papel e por dono: o professor opera apenas as próprias sessões, e o coordenador consulta todas sem conduzir a de outro professor. O monitoramento só vale com a sessão em andamento, a participação aprovada e a conexão aberta. O Serviço de Evidências só tem a chave pública do token da prova e não consegue emitir tokens.

Segredos, chaves e senhas ficam fora do Git, e os testes usam apenas dados sintéticos. A retenção de 180 dias e o aviso provisório de monitoramento seguem a [documentação de LGPD](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/develop/docs/project/lgpd.md). As limitações em aberto, como a verificação da audience do token e a federação com o SUAP, estão no [índice das SPECs](docs/specs/README.md) e no registro de decisões.
