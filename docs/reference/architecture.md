# Arquitetura de referência

- **Fontes de origem:** contexto arquitetural do brief de adoção SDD (01/12/2026);
  `README.md`, `docs/architecture/`, `docs/adr/0001-modular-monolith.md`, POMs,
  configurações e código do backend; `../argos-infra/compose.yaml` como evidência
  de infraestrutura local em outro repositório.
- **Diagrama C4 oficial:** não disponibilizado.
- **Regra de interpretação:** “previsto” não significa implementado ou aprovado.

## Arquitetura prevista no contexto recebido

| Componente | Responsabilidade/protocolo declarado |
| --- | --- |
| API e serviços centrais | Java/Spring Boot; domínio, autorizações, sessões, participantes, computadores, presets, eventos, alertas e metadados. |
| Identidade | Keycloak integrado ao SUAP. |
| Persistência | PostgreSQL transacional. |
| Mensageria interna | RabbitMQ; filas: `api.eventos.processar`, `api.evidencias.recebidas`, `api.relatorios.gerar` e `api.relatorios.concluidos`. |
| Objetos | MinIO. |
| Dashboard | REST e SSE. |
| Serviço de Relatórios | Microsserviço Java/Spring Boot com JasperReports; gera PDFs. |
| Serviço de Evidências | Microsserviço Rust/Axum; recebe arquivos de evidência. |
| Cliente ARGOS | Aplicação nativa Windows em Rust; não acessa RabbitMQ nem MinIO diretamente. |

Os contratos de fila, payload, idempotência, retenção, autenticação, erros e
observabilidade não foram disponibilizados. Eles continuam pendentes.

## Estado efetivamente implementado neste repositório

O backend é um monólito modular Maven em Java 21 e Spring Boot 4.1.2. `application`
compõe sete módulos funcionais (`auth`, `sessions`, `presets`, `participation`,
`events`, `evidence` e `realtime`) no mesmo processo. Desde a T12
([SPEC-010](../specs/010-catalogo-e-presets.md)), o catálogo e os presets têm regra de
negócio real em `presets`. Spring Modulith verifica os limites de
pacotes e o CI executa `./mvnw -B clean verify`.

Há PostgreSQL, Flyway, JDBC, uma migration `V1__initial_migration.sql` de tabela
técnica `application_metadata` e teste de integração com Testcontainers. Não há
entidades de domínio, controllers de negócio, contratos REST, SSE funcional,
integração Keycloak/SUAP, RabbitMQ, MinIO, JasperReports, serviço Rust/Axum ou
cliente Windows neste repositório.

A configuração HTTP permite somente health anonimamente e nega as demais URLs. O
módulo `evidence` é um limite interno sem serviço de recebimento de arquivos. O
módulo `realtime` indica uma futura responsabilidade de SSE, sem implementação.

## Divergências que exigem decisão

1. O contexto prevê serviços independentes de Evidências e Relatórios, enquanto o
   código possui módulos internos `evidence` e nenhum módulo/serviço de relatórios.
2. O contexto prevê RabbitMQ e quatro filas nomeadas; o backend não contém
   dependência, configuração ou consumidor/produtor de RabbitMQ.
3. O contexto prevê Keycloak/SUAP; o código ainda bloqueia operações de negócio e
   não possui integração de identidade.
4. O contexto prevê REST/SSE; não há endpoints de negócio nem stream SSE.
5. O repositório de infraestrutura local provisiona RabbitMQ, MinIO e Keycloak, mas
   isso não prova integração do backend nem aprova contratos de produção.
6. A ADR 0001 descreve a fundação modular e declara explicitamente status
   `Proposta`; ela não resolve as divergências acima.

Consulte [pending-decisions.md](pending-decisions.md) antes de transformar qualquer
item previsto em código.
