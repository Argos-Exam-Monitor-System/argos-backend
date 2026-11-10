# ADR 0001 — Fundação como monólito multimódulo Maven

- **Status:** Proposta
- **Data:** 2026-11-09
- **Escopo:** implementação inicial do backend central ARGOS

## Contexto

O ARGOS apoia o monitoramento de sessões de avaliação presenciais. O cliente nativo coleta eventos e captura evidências, a dashboard atende aplicadores/coordenadores e o backend central valida, armazena e disponibiliza os registros. O monitoramento depende de sessão iniciada e autorizada. Eventos e evidências não são comprovação automática de fraude.

A identidade institucional obrigatória será fornecida pelo SUAP; os detalhes de IAM ainda precisam ser definidos. Os limites de negócio incluem identidade, sessões, participação/dispositivos, eventos/alertas, evidências e atualização da dashboard.

Documentos anteriores do ARGOS descrevem RabbitMQ e um microsserviço dedicado de relatórios. A implementação inicial solicitada adota um monólito multimódulo sem esses componentes. Não foi encontrada documentação de aprovação formal pela equipe neste workspace; por isso, esta ADR permanece **Proposta**. Criar esta fundação não altera automaticamente documentos oficiais de escopo/requisitos e não constitui evidência de aprovação da mudança.

## Alternativas consideradas

1. **Monólito de um único projeto Maven:** operação simples, mas menor explicitação de fronteiras de compilação e maior facilidade de acoplamento acidental entre áreas.
2. **Monólito multimódulo Maven com verificação de packages:** um processo e um artefato executável, separação de projetos e contratos, limites verificáveis no build.
3. **Microsserviços, mensageria externa e serviço de relatórios:** isolamento de implantação e escala, com maior custo inicial de rede, consistência, observabilidade, segurança e operação distribuída.

## Decisão proposta e implementação inicial

Implementar um pai/agregador Maven com exatamente sete filhos: `application`, `auth`, `sessions`, `participation`, `events`, `evidence` e `realtime`. Somente `application` produz o JAR executável Spring Boot; os seis módulos funcionais são JARs comuns carregados no mesmo processo.

Adotar o package base `br.edu.argos`, contratos em `api`, módulos fechados e matriz acíclica de permissões. Maven controla a composição física; Spring Modulith verifica a descoberta e as dependências lógicas com `ApplicationModules.verify()` no build. Não adicionar dependências entre módulos antes de existirem contratos usados de fato.

Organizar operações de aplicação em `usecases`, mantendo DTOs HTTP, comandos, domínio e representações persistidas separados. Criar camadas somente conforme funcionalidades reais. Não criar módulos compartilhados genéricos, API Gateway ou microsserviços nesta fundação.

Não criar `reports` agora. Não instalar infraestrutura externa para iniciar a aplicação. A comunicação interna poderá usar APIs e eventos de aplicação; `realtime` poderá entregar SSE futuramente.

## Justificativa

O domínio e os contratos ainda estão sendo definidos. Um processo único permite evolução inicial com menos custo operacional e mantém os fluxos locais. Projetos Maven independentes explicitam a disponibilidade de dependências; as interfaces nomeadas e os testes Modulith combatem o acoplamento a detalhes internos.

A decisão preserva uma trajetória para separar componentes no futuro, quando existirem evidências de necessidade de escala ou autonomia, sem pagar antecipadamente o custo de sistemas distribuídos.

## Consequências

- Build e implantação unificados; mudanças em qualquer módulo geram um novo executável.
- A equipe precisa manter contratos públicos pequenos e a matriz de dependências atualizada.
- O CI rejeita violações de arquitetura, testes, estilo e formatação.
- A segurança inicial nega todos os endpoints de aplicação até a definição do IAM/SUAP; só o health está acessível anonimamente.
- Não há persistência, broker, armazenamento de objetos ou funcionalidades de negócio nesta entrega. Serão decisões e implementações futuras.
- A escolha de Spring Boot 3.5.16/Modulith 1.4.13 mantém o requisito de JUnit 5. A migração para Boot 4 exigirá JUnit 6 e revisão de starters/configurações, conforme a justificativa técnica no README.

## Riscos e mitigação

- **Acoplamento indevido:** restringir uso a `api`, não vazar DTOs HTTP ou entidades, executar a verificação arquitetural em cada PR.
- **Erosão da composição:** não colocar UseCases/regras em `application`; revisar configurações transversais para evitar atalhos entre módulos.
- **Falha compartilhada e escala conjunta:** aceitar inicialmente um processo; monitorar carga e falhas antes de propor extrações.
- **Dependências por eventos pouco claras:** publicar contratos de eventos em `api`, explicitar a direção e manter o grafo acíclico.
- **Divergência com documentos anteriores:** manter o status proposto e submeter a decisão ao processo formal da equipe; não reescrever o escopo como se a aprovação já tivesse ocorrido.
- **Evolução da plataforma:** reavaliar suporte e atualizações do Boot/Modulith durante a evolução, sem forçar combinações incompatíveis de testes e framework.

## Relatórios no futuro

O processamento de relatórios poderá se tornar um módulo interno ou ser extraído como microsserviço independente, conforme volume, requisitos de isolamento, latência e autonomia de implantação. Essa possibilidade não cria uma dependência de RabbitMQ, um contrato de distribuição ou um módulo `reports` nesta fundação. Uma nova ADR deverá definir limites, contratos, consistência e operação antes de uma extração.
