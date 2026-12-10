# ADR 0006 — Token da prova assinado pela API com chave assimétrica

- **Status:** Aceita (decisão `B6` do planejamento do backend, 01/12/2026; `BCK-B6` / `API-Q-07`)
- **Data do registro:** 2026-12-09
- **Escopo:** módulos `auth` e `participation`; T15 (issue #14), T22 (argos-evidence) e
  T43-backend (issue #25)

## Contexto

O cliente envia as capturas de tela direto ao Serviço de Evidências (`argos-evidence`, em Rust), e
não pela API. O serviço precisa saber, sem consultar a API a cada envio, que aquela conexão está
autorizada a enviar evidências daquela sessão e participação, e até quando. O token do Keycloak do
participante não serve: ele não carrega sessão nem conexão e não acompanha o horário-limite.

## Alternativas consideradas

1. **JWT assinado pela API com chave assimétrica** (opção (a) da `B6`): o Serviço de Evidências só
   tem a chave pública e não consegue emitir token.
2. **Segredo compartilhado (HMAC) entre a API e o serviço** (opção (b)): mais simples, mas quem tem
   o segredo emite token, e um vazamento no serviço permite forjar envios.
3. **Consulta à API a cada envio:** o serviço deixaria de funcionar com a API fora do ar e somaria
   uma chamada por print.

## Decisão

O token da prova é um JWT ES256 (ECDSA P-256) assinado pela API. A chave pública sai em
`GET /.well-known/jwks.json`, rota pública, com o `kid` igual ao thumbprint JWK (RFC 7638). O
Serviço de Evidências valida assinatura, emissor, audiência e validade com essa chave.

## Como foi implementada

- O token vem em todo heartbeat com monitoramento autorizado (sessão em andamento, participação
  aprovada e conexão aberta) e não vem para a conexão que aguarda troca de computador (`014-Q-07`,
  `028-Q-05`).
- Claims: `iss` `argos-api`, `aud` `argos-evidence`, `jti`, `iat`, `exp`, `session_id`,
  `participation_id` e `connection_id`. O `exp` é o horário-limite vigente mais 10 min, então
  acompanha a alteração do horário-limite; depois do fim nenhum token novo é entregue e o último
  vale até o próprio `exp` (`014-Q-08`, `PT-PD-02`, RN-18).
- A chave vem de `ARGOS_SIGNING_KEY`, chave privada EC P-256 em PEM PKCS#8. Fora dos profiles
  `local` e `test` ela é obrigatória e a API não sobe sem ela; nesses profiles, sem a variável, a
  API gera uma chave efêmera a cada subida (`014-Q-11`). A mesma chave assina a blacklist
  (`014-Q-09`).
- O Serviço de Evidências lê o JWKS do endereço configurado em `ARGOS_EVIDENCE_JWKS_URL` e o mantém
  em cache. A chave do print no MinIO usa o `participation_id` das claims (`API-Q-09`), e o aviso
  `api.evidencias.recebidas` leva o `connection_id` da claim validada.

## Consequências

- O Serviço de Evidências não emite token, e um vazamento dele não permite forjar envios.
- O JWKS publica só a chave vigente. Trocar `ARGOS_SIGNING_KEY` invalida na hora os tokens e as
  assinaturas de blacklist já entregues; os clientes recebem token e blacklist novos no próximo
  heartbeat, mas prints de sessões já encerradas com a chave antiga deixam de ser aceitos.
- Na rede local, cada reinício da API sem a variável troca a chave efêmera, com o mesmo efeito.
- O token fica só na memória do cliente (`CLI-013`, L-01). Um reinício do cliente depois do fim, com
  prints na fila, perde o token e esses prints viram `not_received`; a entrega de token depois do
  fim segue como questão em aberto no registro de decisões.

## Riscos e mitigação

- **Rotação da chave:** não há publicação de duas chaves ao mesmo tempo. Trocar a chave fora de uma
  sessão em andamento e do prazo de 10 min após o fim evita perder prints.
- **Token copiado de um computador:** vale só para a própria conexão e até o `exp`; o Serviço de
  Evidências limita os envios por minuto por conexão (`0312-Q2`).

## Fontes

- `ARGOS — Planejamento do argos-backend` (01/12/2026), decisão `B6`, página 7.
- [Registro de decisões](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/develop/docs/project/decisoes.md):
  `BCK-B6`, `API-Q-07`, `API-Q-09`, `PT-PD-02`, `014-Q-07`, `014-Q-08`, `014-Q-09`, `014-Q-11`,
  `028-Q-05`, `0312-Q2`.
- [Contrato de evidências](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/develop/docs/project/contratos/evidencias.md)
  e [SPEC-014](../specs/014-heartbeat-blacklist-assinada-e-token-da-prova.md).
