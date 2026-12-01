# Escopo de referência

- **Fonte de origem:** Declaração de Escopo ARGOS — não disponibilizada neste
  workspace; orientações explícitas do brief de adoção de SDD recebido em 01/12/2026
  e README do repositório para o estado atual.
- **Versão de origem:** não disponível.
- **Confiabilidade:** este arquivo não é uma reprodução da declaração oficial.

## Finalidade confirmada no contexto recebido

O ARGOS apoia o monitoramento de sessões de avaliação presenciais em computadores.
O backend central trata o domínio e seus controles de acesso; eventos e alertas
servem à análise humana e não comprovam automaticamente fraude. O monitoramento
deve ser autorizado, limitado à sessão e à finalidade aplicáveis.

## Limites arquiteturais informados

O contexto fornecido atribui ao ecossistema: API e serviços centrais em Java/Spring
Boot; identidade por Keycloak integrado ao SUAP; PostgreSQL transacional; RabbitMQ
interno; MinIO para objetos; REST/SSE para dashboard; Serviço de Relatórios
independente em Java/Spring Boot com JasperReports; Serviço de Evidências
independente em Rust/Axum; e cliente Windows em Rust. Veja a separação entre essa
intenção e o estado atual em [architecture.md](architecture.md).

## Não confirmado

As entregas oficiais, prioridades, limites funcionais detalhados, critérios gerais
de aceitação e a versão da Declaração de Escopo não foram disponibilizados. Nenhuma
spec deve tratar este resumo como autorização para implementar um componente,
endpoint ou integração futura.
