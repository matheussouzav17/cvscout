CREATE TABLE decisao (
    id              UUID PRIMARY KEY,
    empresa_id      UUID         NOT NULL REFERENCES empresa (id) ON DELETE CASCADE,
    vaga_id         UUID         NOT NULL REFERENCES vaga (id) ON DELETE CASCADE,
    candidato_id    UUID         NOT NULL REFERENCES candidato (id) ON DELETE CASCADE,
    estado          VARCHAR(20)  NOT NULL,
    utilizador_id   UUID         REFERENCES utilizador (id) ON DELETE SET NULL,
    atualizada_em   TIMESTAMPTZ  NOT NULL,
    UNIQUE (vaga_id, candidato_id)
);

CREATE INDEX idx_decisao_candidato ON decisao (candidato_id);
