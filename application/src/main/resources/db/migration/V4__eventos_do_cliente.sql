-- T20 (#17) · Eventos do cliente (SPEC-015, seção 7.13).
--
-- P-02: o evento do cliente gravado depois de reinício sem rede não tem HMAC (PT-PD-06 do
-- registro de decisões do argos-infra), então a assinatura deixa de ser obrigatória na origem
-- cliente. O DER rev. 3 já só exige a assinatura vazia nos eventos do servidor.
--
-- P-07: o evento de print traz evidence_id e evidence_sha256, que entram no HMAC encadeado
-- (0412-HMAC). Guardá-los permite conferir a cadeia depois do consumo, quando o evento anterior
-- chega fora de ordem (Q-06), e dá à T23 o hash declarado. Os dois existem juntos e só no evento
-- do cliente. Esta mudança no modelo precisa ser repetida no der-rev3.dbml do argos-infra.

ALTER TABLE eventos ADD COLUMN evidencia_id UUID;
ALTER TABLE eventos ADD COLUMN evidencia_sha256 CHAR(64);

ALTER TABLE eventos ADD CONSTRAINT ck_eventos_evidencia_completa CHECK (
    (evidencia_id IS NULL) = (evidencia_sha256 IS NULL)
);

ALTER TABLE eventos DROP CONSTRAINT ck_eventos_campos_por_origem;
ALTER TABLE eventos ADD CONSTRAINT ck_eventos_campos_por_origem CHECK (
    (origem = 'cliente' AND numero_sequencia IS NOT NULL)
    OR (origem = 'servidor' AND numero_sequencia IS NULL AND assinatura IS NULL
        AND evidencia_id IS NULL)
);
