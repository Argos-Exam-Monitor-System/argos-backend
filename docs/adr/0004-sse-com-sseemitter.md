# ADR 0004 — Atualizações da dashboard por SSE no Spring MVC

- **Status:** Aceita (decisão `B4` do planejamento do backend, 01/12/2026)
- **Data do registro:** 2026-12-09
- **Escopo:** módulo `realtime`; T21 (issue #18) e T43-backend (issue #25)

## Contexto

Durante a sessão, o professor acompanha ao vivo os pedidos de ingresso, as conexões, os eventos, os
alertas e o andamento dos relatórios. O fluxo é do servidor para a dashboard; a dashboard age pelas
rotas REST. A API é um monólito Spring MVC (servlet) e a autenticação é o access token do Keycloak
no header `Authorization: Bearer` (`API-R-01`: nas rotas de stream, print e PDF o token nunca vai
na URL).

## Alternativas consideradas

1. **`SseEmitter` no Spring MVC** (opção (a) da `B4`): um modelo de programação só e a mesma cadeia
   de segurança das outras rotas. O `EventSource` do navegador não manda header, então a dashboard
   usa um cliente SSE baseado em `fetch`.
2. **WebFlux só para o SSE** (opção (b)): dois modelos de programação e duas configurações de
   segurança no mesmo processo.
3. **WebSocket:** canal bidirecional que o caso não pede, com protocolo, proxy e autenticação
   próprios.
4. **Polling da dashboard:** atraso e carga proporcional ao número de telas abertas.

## Decisão

`GET /api/v1/sessions/{id}/stream` responde `text/event-stream` com `SseEmitter`, uma conexão por
sessão aberta na dashboard, autenticada pelo mesmo Bearer das demais rotas. Só o professor dono e o
coordenador abrem o stream. A dashboard usa `@microsoft/fetch-event-source`.

## Como foi implementada

- O módulo `realtime` só escuta os eventos de aplicação dos outros módulos
  ([ADR 0003](0003-comunicacao-entre-modulos.md)) e os transforma nas mensagens do contrato
  (`participante`, `evento`, `alerta`, `sessao`, `relatorio`).
- Ao abrir chega o comentário `: connected` e depois `: keep-alive` a cada 15 s. Cada mensagem tem
  `event:`, `id:` e `data:` em JSON. Não há reenvio (`Last-Event-ID` é ignorado): ao abrir ou
  reabrir, a dashboard carrega o estado pelas rotas de consulta (`018-Q-03`, `018-Q-05`).
- O stream termina no `exp` do access token usado para abri-lo, e a dashboard reabre com o token
  renovado (`018-P-03`). Assim o acesso não dura mais do que o token.
- As inscrições ficam em memória na instância (`SessionStreamHub`), com uma fila limitada por
  inscrição (`argos.realtime.queue-capacity`); fila cheia ou erro de envio encerram só aquela
  inscrição (`018-Q-06`).
- O Nginx da produção desliga o buffering e alonga o timeout de leitura na rota do stream
  (`INF-I3`).

## Consequências

- O hub em memória vale para uma instância da API, que é o deploy decidido (`INF-I1`). Mais de uma
  instância exigiria distribuir as mensagens pelo broker.
- Uma mensagem emitida enquanto a dashboard reconecta não é reenviada; a recarga pelas rotas de
  consulta cobre essa janela.
- Cada stream aberto ocupa uma requisição assíncrona do servlet, não uma thread.
- A dashboard reabre o stream a cada renovação do token (5 min no realm `argos-dev`).

## Fontes

- `ARGOS — Planejamento do argos-backend` (01/12/2026), decisão `B4`, página 7.
- [Registro de decisões](https://github.com/Argos-Exam-Monitor-System/argos-infra/blob/develop/docs/project/decisoes.md):
  `API-R-01`, `INF-I1`, `INF-I3`, `018-Q-03`, `018-Q-05`, `018-Q-06`, `018-P-03`.
- [SPEC-018](../specs/018-sse-por-sessao-e-alerta-analisado.md).
