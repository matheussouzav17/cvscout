CREATE TABLE vaga (
    id             UUID PRIMARY KEY,
    empresa_id     UUID          NOT NULL REFERENCES empresa (id) ON DELETE CASCADE,
    titulo         VARCHAR(200)  NOT NULL,
    descricao      TEXT          NOT NULL DEFAULT '',
    estado         VARCHAR(20)   NOT NULL,
    token_publico  VARCHAR(40)   NOT NULL UNIQUE,
    criada_em      TIMESTAMPTZ   NOT NULL,
    atualizada_em  TIMESTAMPTZ   NOT NULL
);

CREATE INDEX idx_vaga_empresa ON vaga (empresa_id);

CREATE TABLE requisito (
    id                 UUID PRIMARY KEY,
    vaga_id            UUID         NOT NULL REFERENCES vaga (id) ON DELETE CASCADE,
    texto              VARCHAR(200) NOT NULL,
    texto_normalizado  VARCHAR(200) NOT NULL,
    tipo               VARCHAR(20)  NOT NULL,
    peso               INT          NOT NULL DEFAULT 1 CHECK (peso BETWEEN 1 AND 5)
);

CREATE INDEX idx_requisito_vaga ON requisito (vaga_id);
