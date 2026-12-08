CREATE TABLE avaliacao (
    id             UUID PRIMARY KEY,
    empresa_id     UUID          NOT NULL REFERENCES empresa (id) ON DELETE CASCADE,
    vaga_id        UUID          NOT NULL REFERENCES vaga (id) ON DELETE CASCADE,
    candidato_id   UUID          NOT NULL REFERENCES candidato (id) ON DELETE CASCADE,
    curriculo_id   UUID          NOT NULL REFERENCES curriculo (id) ON DELETE CASCADE,
    nota           INT           CHECK (nota BETWEEN 0 AND 100),
    justificacao   VARCHAR(300),
    cumpridos      JSONB         NOT NULL DEFAULT '[]',
    em_falta       JSONB         NOT NULL DEFAULT '[]',
    estado         VARCHAR(10)   NOT NULL,
    modelo         VARCHAR(100)  NOT NULL,
    criada_em      TIMESTAMPTZ   NOT NULL,
    UNIQUE (vaga_id, candidato_id)
);

CREATE INDEX idx_avaliacao_candidato ON avaliacao (candidato_id);
