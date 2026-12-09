# Teste de mutação da API — linha de base (T41, SPEC-024)

Resumo guardado para a T42 (argos-infra#21). O relatório completo (HTML e XML) é gerado a cada
execução do CI no artefato **pit-mutation-report** e pode ser refeito localmente:

```bash
./mvnw -B test-compile org.pitest:pitest-maven:mutationCoverage
# application/target/pit-reports/index.html e mutations.xml
```

| Campo | Valor |
| --- | --- |
| Data | 08/12/2026 |
| Base | `develop` em `9286fe3` (com a T23, módulo `evidence`) + branch `feat/teste-de-mutacao-pit` (código de produção sem alteração) |
| Ferramenta | PIT 1.30.2 (`pitest-maven`) + `pitest-junit5-plugin` 1.2.3, JUnit 6.0.3, Java 21 |
| Alvos | Todas as classes de `sessions`, `participation`, `monitoring` e `evidence` |
| Testes usados | Só os de unidade: as classes que sobem contexto Spring ou contêiner ficam de fora (SPEC-024, P-07) |
| Mutadores | `DEFAULTS` do PIT |
| Duração | 1 min 9 s (notebook de desenvolvimento, 2 processos) |
| Limite mínimo | Nenhum (SPEC-024, P-04): esta medição é a linha de base |

## Como ler

- **Morto:** algum teste falhou com o mutante. **Sobrevivente:** o código foi alterado e todos os
  testes passaram. **Sem cobertura:** nenhum teste de unidade passa pela linha alterada.
- **Mutation score** = detectados / todos os mutantes. **Test strength** = detectados / mutantes
  com cobertura: mede a qualidade dos testes onde eles existem.
- Os mutantes sem cobertura de unidade estão, na maioria, cobertos por testes de integração
  (a SPEC-021 mostra a cobertura do JaCoCo com a suíte inteira). Esta medição não os conta,
  porque o PIT com integração leva horas (seção "Medição com integração").

## Resultado por módulo

| Módulo | Mutantes | Detectados | Sobreviventes | Sem cobertura | Mutation score | Test strength |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| `sessions` | 301 | 100 | 14 | 187 | 33,2% | 87,7% |
| `participation` | 421 | 70 | 8 | 343 | 16,6% | 89,7% |
| `monitoring` | 409 | 131 | 18 | 260 | 32,0% | 87,9% |
| `evidence` | 175 | 21 | 7 | 147 | 12,0% | 75,0% |
| **Total** | **1 306** | **322** | **47** | **937** | **24,7%** | **87,3%** |

Detectados = 320 mortos + 2 por *timeout* (um mutante que torna infinito o laço de
`CanonicalJson.writeString` e um em `RabbitEventBatchPublisher.publish`; o PIT os conta como
detectados).

## Resultado por camada (os quatro módulos)

| Camada | Mutantes | Detectados | Sobreviventes | Sem cobertura | Mutation score | Test strength |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| `usecases` | 473 | 9 | 1 | 463 | 1,9% | 90,0% |
| `domain` | 279 | 197 | 23 | 59 | 70,6% | 89,5% |
| `persistence` | 207 | 0 | 0 | 207 | 0,0% | — |
| `http` | 116 | 0 | 1 | 115 | 0,0% | — |
| `api` | 99 | 68 | 12 | 19 | 68,7% | 85,0% |
| `messaging` | 83 | 41 | 9 | 33 | 49,4% | 82,0% |
| `config` | 19 | 7 | 1 | 11 | 36,8% | 87,5% |
| `storage` | 17 | 0 | 0 | 17 | 0,0% | — |
| `listeners` | 11 | 0 | 0 | 11 | 0,0% | — |
| `ports` | 2 | 0 | 0 | 2 | 0,0% | — |

## Achados

1. **Onde há teste de unidade, ele é bom:** *test strength* de 87%. O `domain` tem 71% dos mutantes
   detectados.
2. **Os casos de uso não têm teste de unidade:** 463 dos 473 mutantes de `usecases` não são
   alcançados. As classes com mais mutantes sem cobertura são `ReconcileEvidence` (75),
   `EnrollUseCase` (50), `ProcessEventBatchUseCase` (43) e `HeartbeatUseCase` (27). Elas são
   verificadas só pelos testes de integração, o que contraria a pirâmide da Estratégia de Testes
   (seção 7: maior volume em testes de unidade). Sugestão: issue própria para testes de unidade
   dos `usecases`.
3. **`persistence`, `http`, `storage` e `listeners`** são verificados só por integração (Testcontainers e
   HTTP real), o que é esperado para essas camadas.
4. **Sobreviventes que merecem atenção** (47 no total; lista completa no `mutations.xml`):
   - `participation.config.HmacSecretConfiguration.hmacKeyDerivation`: remover
     `SecureRandom.nextBytes` não faz nenhum teste de unidade falhar, ou seja, um segredo efêmero
     zerado passaria despercebido.
   - `monitoring.domain.integrity.ChainVerification.verify` e `EventChainHmac.decodeKey`: uma
     condição de cada pode ser removida sem falha (integridade de eventos).
   - `monitoring.domain.Blacklist` (`host`, `uuid`, `matchesUrl`, `matchesProcess`): condições de
     correspondência da blacklist.
   - `sessions.api.EcmaScriptNumber` e `CanonicalJson` (12): limites da serialização canônica do
     HMAC (RFC 8785) que o vetor de teste não exercita.
   - `evidence.messaging.ReceiptMessage` (6) e `EvidenceReceipt.sameUpload`: limites e condições da
     leitura do aviso de recebimento da evidência.
   - `participation.domain.Connection` (4) e `WindowsUser` (3): condições de estado da conexão e da
     normalização do usuário.

## Teste de regressão (SPEC-024, P-01)

Alteração temporária de uma regra real, revertida em seguida: o horário-limite máximo da sessão
(`DeadlinePolicy.MAX_AFTER_START`, PT-PD-14) passou de 4 h para 5 h.

| Passo | Resultado |
| --- | --- |
| Suíte com a regra alterada (`./mvnw test`) | 978 testes, **4 falhas**: `SessionTest` (2, unidade) e `SessionsApiIntegrationTest` (2, incluindo a CT-013) |
| Regra revertida | Arquivo idêntico ao original (`git diff` vazio) |
| PIT restrito à classe (`-Dpit.targetClasses=br.edu.argos.sessions.domain.DeadlinePolicy`) | 2 mutantes, os 2 mortos, iguais à linha de base, mortos pelo `SessionTest` |

## Medição com integração

Com os testes de integração, cada mutante reexecuta em média 8 testes que sobem a API inteira:
a amostra de `sessions.domain` (38 mutantes) deu 94,7% de *mutation score* em 25 min, e a medição
completa levaria cerca de 10 h. Ela continua possível sob pedido:

```bash
./mvnw -B test-compile org.pitest:pitest-maven:mutationCoverage \
  -Dpit.excludedTestClasses=br.edu.argos.Nenhum -Dpit.timeoutConstant=120000
```
