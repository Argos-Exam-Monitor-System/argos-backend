-- T52: leitura institucional mais recente e filtros por sessão/autor/ação com a mesma ordem.
-- A PK existente é a identidade estável do evento; não há tabela ou constraint duplicada.
CREATE INDEX ix_auditoria_ocorrido_id ON auditoria (ocorrido_em DESC, id DESC);
CREATE INDEX ix_auditoria_sessao_ocorrido_id ON auditoria (sessao_id, ocorrido_em DESC, id DESC);
CREATE INDEX ix_auditoria_usuario_ocorrido_id ON auditoria (usuario_id, ocorrido_em DESC, id DESC);
CREATE INDEX ix_auditoria_acao_ocorrido_id ON auditoria (acao, ocorrido_em DESC, id DESC);
