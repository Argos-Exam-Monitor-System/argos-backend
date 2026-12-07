# Instruções de desenvolvimento — ARGOS Backend

Este arquivo é a orientação permanente para pessoas e agentes que trabalham neste
repositório. Ele define o processo de desenvolvimento; não substitui os documentos
oficiais do produto. Quando uma informação necessária não estiver documentada, pare
e registre a decisão pendente em vez de inferi-la.

## Contexto e estado atual

O ARGOS apoia o monitoramento de sessões de avaliação presenciais em computadores.
O backend central é responsável pelo domínio, pelas autorizações, sessões,
participantes, computadores, presets, eventos, alertas e metadados, nos limites
definidos pelas fontes aprovadas. Eventos e alertas são insumos para análise humana:
não determinam automaticamente fraude. O monitoramento deve ficar limitado à sessão
autorizada, ao período autorizado e à finalidade informada.

O código atual é uma fundação Java 21 de monólito modular Maven. Ele não implementa
as funcionalidades de negócio. A persistência atualmente se limita à infraestrutura
JPA, configuração PostgreSQL/Flyway e à migration técnica inicial. A política HTTP libera somente
`/actuator/health` e nega os demais caminhos até que a integração institucional de
identidade e autorização seja especificada e implementada.

A fonte de verdade do projeto (escopo, requisitos, registro de decisões, contratos
comuns, arquitetura, modelo de dados e testes) está em
[argos-infra/docs/project](https://github.com/Argos-Exam-Monitor-System/argos-infra/tree/develop/docs/project)
e vale sobre qualquer documento local, issue ou cópia no Drive (`0312-Q15`, `0312-Q17`).
Leia de lá o [registro de decisões](https://github.com/Argos-Exam-Monitor-System/argos-infra/tree/develop/docs/project/decisoes.md),
os [contratos comuns](https://github.com/Argos-Exam-Monitor-System/argos-infra/tree/develop/docs/project/contratos/README.md)
e o [glossário](https://github.com/Argos-Exam-Monitor-System/argos-infra/tree/develop/docs/project/glossario.md)
antes de implementar. Os documentos deste repositório descrevem o estado do código, e não
o que o produto deve ser; em conflito, vale `docs/project`.

## Stack e comandos confirmados

| Item | Estado confirmado no repositório |
| --- | --- |
| Linguagem | Java 21; o Enforcer exige JDK >= 21 e < 22. |
| Build | Maven Wrapper 3.9.11, via `./mvnw`. |
| Framework | Spring Boot 4.1.2 e Spring Modulith 2.1.2. |
| Testes | JUnit Jupiter, Spring Boot Test, Spring Modulith e Testcontainers PostgreSQL e RabbitMQ. |
| Persistência | PostgreSQL, Spring Data JPA e Flyway. |
| Mensageria | RabbitMQ via Spring AMQP; a API não declara filas, só as confere (T20). |
| Qualidade | Spotless/Google Java Format e Checkstyle. |
| Pipeline | GitHub Actions executa `./mvnw -B clean verify`. |

Execute os comandos a partir da raiz deste repositório:

`
./mvnw spotless:apply       # formata fontes Java; revisar o diff antes de manter
./mvnw spotless:check       # verifica formatação
./mvnw -pl application -am test
./mvnw clean verify         # validação completa: estilo, compilação e testes
./mvnw clean package
java -jar application/target/application-0.0.1-SNAPSHOT.jar --spring.profiles.active=local
`

Os testes de integração com PostgreSQL e RabbitMQ usam Testcontainers e requerem Docker
disponível. O profile local recebe as variáveis de banco e do RabbitMQ descritas no README;
não crie arquivos com credenciais nem use valores reais em documentação ou testes.

## Organização e responsabilidades

O agregador Maven possui os módulos `application`, `auth`, `sessions`, `presets`,
`participation`, `monitoring`, `evidence` e `realtime`.

| Local | Responsabilidade atual |
| --- | --- |
| `application/` | Bootstrap Spring Boot, composição dos módulos, profiles, segurança HTTP e migration. |
| `auth/` | Limite de identidade e autorização; validação do token do Keycloak, chave ES256 da API, token da prova e JWKS (T15). |
| `sessions/` | Ciclo de vida da sessão, código de ingresso, horário-limite e versões da blacklist (T13); visão institucional da coordenação, `GET /coordination/sessions` (T28). |
| `presets/` | Catálogo de itens de blacklist e presets compartilhados (T12). |
| `participation/` | Ingresso, aprovação, recusa, ingresso tardio, saída voluntária e fim das participações com a sessão (T14); heartbeat, chave HMAC e presença (T15); troca de computador, volta sem nova aprovação e conexão simultânea (T54). |
| `monitoring/` | Lote de eventos do cliente, fila `api.eventos.processar`, cadeia de HMAC, reaplicação da blacklist, eventos do servidor e alertas (T20); grava também os eventos do servidor da participação, da presença e da troca de computador. |
| `evidence/` | Limite para metadados e acesso autorizado a evidências. |
| `realtime/` | Limite para atualizações da dashboard; SSE é futuro. |

Os módulos funcionais expõem somente contratos em `api/`, marcados como interfaces
nomeadas do Spring Modulith. Respeite a matriz em
[docs/architecture/dependencies.md](docs/architecture/dependencies.md): consumidores
não podem importar `domain`, `usecases`, `http`, `persistence` ou outros detalhes
internos de outro módulo. Em um módulo, as camadas que já tenham uso real ficam em
`usecases`, `domain`, `ports`, `http`, `persistence`, `events` e `config`. Não crie
camadas, módulos ou dependências para necessidades ainda não autorizadas.

## Fonte de verdade documental

- Fonte de verdade do projeto, que vale sobre os documentos locais: [argos-infra/docs/project](https://github.com/Argos-Exam-Monitor-System/argos-infra/tree/develop/docs/project)
- Registro de decisões, inclusive as pendentes: [decisoes.md](https://github.com/Argos-Exam-Monitor-System/argos-infra/tree/develop/docs/project/decisoes.md)
- Especificações versionadas por issue: [docs/specs/](docs/specs/README.md)
- Template de spec: [docs/specs/TEMPLATE.md](docs/specs/TEMPLATE.md)
- ADRs: [docs/adr/](docs/adr/README.md)
- Documentação técnica existente: [docs/architecture/](docs/architecture/modules.md)

O código descreve o estado implementado; não substitui requisitos oficiais. Uma ADR
com status `Proposta` também não é uma decisão aprovada.

## Protocolo obrigatório para uma issue

Antes de implementar:

1. Leia este arquivo.
2. Localize a spec correspondente em `docs/specs/`.
3. Leia integralmente a spec e confirme que seu status é `APROVADA` ou que a equipe
   autorizou explicitamente a etapa indicada.
4. Consulte somente as referências relevantes apontadas pela spec.
5. Verifique dependências e itens PD em aberto.
6. Analise a implementação e os contratos existentes.
7. Identifique os testes e casos oficiais aplicáveis.
8. Elabore um plano técnico pequeno e verificável.
9. Implemente exclusivamente o escopo aprovado.
10. Execute os testes disponíveis e aplicáveis.
11. Atualize a seção “Registro de implementação e validação” da spec com comandos,
    resultados, evidências e limitações reais.

Não inicie implementação se a spec estiver ausente, em `RASCUNHO`, não aprovada ou
bloqueada por decisão pendente. Não marque teste como PASS sem executá-lo.

## Convenções, segurança e domínio

- Preserve padrões, contratos públicos e compatibilidade já existentes.
- Não faça refatoração, migração, dependência ou abstração fora do escopo da issue.
- Não altere migrations aplicadas sem autorização explícita; crie uma nova migration
  quando uma mudança aprovada exigir evolução de schema.
- Não substitua controles de segurança por mecanismos provisórios inseguros e não
  desabilite validações ou testes para fazê-los passar.
- A autenticação institucional é obrigatória quando a operação a exigir. Autorize por
  papel e propriedade: professor opera apenas suas sessões; coordenador acumula as
  funções de professor e consulta institucional, mas não conduz sessão de outro
  professor.
- Minimize dados pessoais e use somente dados sintéticos nos testes.
- Não registre tokens, senhas, credenciais ou dados pessoais em logs, fixtures,
  documentação ou arquivos versionados.
- Não amplie coleta, monitoramento ou acesso a evidências para fora do período e da
  finalidade autorizados.
- Não conecte o cliente diretamente a RabbitMQ ou MinIO. A geração de PDF pertence
  ao Serviço de Relatórios e o recebimento de arquivos de evidência ao Serviço de
  Evidências quando esses componentes estiverem formalmente especificados.

## Controle de versão

Preserve alterações locais de outras pessoas. Trabalhe somente nos arquivos e no
escopo autorizados pela issue. Não execute `git reset --hard`, force-push, commit,
push, merge, fechamento de issue ou alteração de estado remoto sem autorização
expressa. Deixe um diff revisável e registre limitações objetivamente.
