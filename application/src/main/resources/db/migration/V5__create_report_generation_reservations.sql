CREATE TABLE reservas_geracao_relatorio (
    report_id UUID PRIMARY KEY REFERENCES relatorios (id),
    tentativa_id UUID NOT NULL,
    token UUID NOT NULL,
    versao BIGINT NOT NULL CHECK (versao > 0),
    expira_em TIMESTAMPTZ NOT NULL,
    finalizacao_id UUID,
    chave_temporaria TEXT,
    versao_temporaria TEXT,
    chave_definitiva VARCHAR(500),
    sha256 CHAR(64),
    tamanho BIGINT CHECK (tamanho > 0),
    paginas INTEGER CHECK (paginas > 0),
    recibo UUID UNIQUE,
    versao_definitiva TEXT,
    erro VARCHAR(500),
    CONSTRAINT ck_reserva_finalizacao_completa CHECK (
        num_nonnulls(finalizacao_id, chave_temporaria, versao_temporaria,
            chave_definitiva, sha256, tamanho, paginas) IN (0, 7)
    ),
    CONSTRAINT ck_reserva_conclusao CHECK (
        (recibo IS NULL AND versao_definitiva IS NULL AND erro IS NULL)
        OR (recibo IS NOT NULL AND finalizacao_id IS NOT NULL
            AND versao_definitiva IS NOT NULL AND erro IS NULL)
        OR (recibo IS NOT NULL AND finalizacao_id IS NULL
            AND versao_definitiva IS NULL AND erro IS NOT NULL)
    )
);
