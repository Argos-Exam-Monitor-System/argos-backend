# Architecture Decision Records

As ADRs registram as decisões de arquitetura internas da API e seu status, sem substituir
requisitos ou specs por issue. Decisões que valem para mais de um repositório ficam no
[registro de decisões](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/develop/docs/project/decisoes.md)
do `argos-infra/docs/project`, que prevalece em caso de conflito (`0312-Q15`); a ADR cita o ID
de lá.

| ADR | Título | Decisão de origem | Status |
| --- | --- | --- | --- |
| [0001](0001-modular-monolith.md) | Fundação como monólito multimódulo Maven | `B3` | Aceita |
| [0002](0002-spring-boot-4-jpa.md) | Spring Boot 4 e Spring Data JPA | `PL-D3` (T49) | Aceita |
| [0003](0003-comunicacao-entre-modulos.md) | Comunicação, dados e camadas entre os módulos | `B3` | Aceita |
| [0004](0004-sse-com-sseemitter.md) | Atualizações da dashboard por SSE no Spring MVC | `B4` | Aceita |
| [0005](0005-api-key-do-servico-de-relatorios.md) | API keys do Serviço de Relatórios nas rotas internas | `B5` / `BCK-B5` | Aceita |
| [0006](0006-token-da-prova.md) | Token da prova assinado pela API com chave assimétrica | `B6` / `BCK-B6` | Aceita |

"Aceita" quer dizer que a decisão foi tomada pela equipe (no planejamento do backend de
01/12/2026 ou no registro de decisões); o texto de cada ADR ainda passa pela revisão do PR da
T43-backend. As decisões `B1`, `B2`, `B7`, `B8` e `B9` do mesmo planejamento (contrato
code-first, rotas em inglês sob `/api/v1`, Testcontainers, idempotência dos eventos e auditoria
por ouvintes) estão nas specs [006](../specs/006-contrato-da-api-no-swagger.md),
[015](../specs/015-eventos-recepcao-fila-e-alertas.md) e [027](../specs/027-modulo-auditoria.md).

ADRs dos outros serviços:
[Serviço de Relatórios](https://github.com/Argos-Exam-Monitor-System/argos-report/tree/develop/docs/adr)
e [infraestrutura](https://github.com/Argos-Exam-Monitor-System/argos-infra/tree/develop/docs/infra/adr).

Uma ADR nova recebe o próximo número e informa status, contexto, alternativas, decisão,
consequências, riscos e fontes. Só mude o status para Aceita com uma decisão explícita da equipe,
citando onde ela foi tomada. Uma ADR aceita não é reescrita: a mudança de decisão gera uma ADR nova
que a substitui, ou uma seção de revisão datada.
