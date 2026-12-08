CREATE TABLE avisos_evidencias (
    evidencia_id UUID PRIMARY KEY,
    storage_key VARCHAR(500) NOT NULL,
    sha256 CHAR(64) NOT NULL,
    tamanho_bytes INTEGER NOT NULL CHECK (tamanho_bytes BETWEEN 1 AND 2000000),
    recebida_em TIMESTAMPTZ NOT NULL,
    conexao_id UUID REFERENCES conexoes (id),
    primeiro_aviso_em TIMESTAMPTZ NOT NULL DEFAULT clock_timestamp(),
    reconciliado_em TIMESTAMPTZ,
    origem_pendente BOOLEAN NOT NULL DEFAULT FALSE,
    rejeicao VARCHAR(40),
    -- Marcador histórico da emissão, independente de eventual expurgo do evento (T29).
    alerta_sem_evento_id UUID
);

CREATE INDEX ix_avisos_evidencias_prazo ON avisos_evidencias (primeiro_aviso_em, evidencia_id)
    WHERE reconciliado_em IS NULL AND rejeicao IS NULL
        AND alerta_sem_evento_id IS NULL AND NOT origem_pendente;

CREATE INDEX ix_eventos_evidencia_id ON eventos (evidencia_id) WHERE evidencia_id IS NOT NULL;
