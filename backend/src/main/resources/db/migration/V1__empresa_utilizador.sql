CREATE TABLE empresa (
    id              UUID PRIMARY KEY,
    nome            VARCHAR(200) NOT NULL,
    slug            VARCHAR(120) NOT NULL UNIQUE,
    retencao_meses  INT          NOT NULL DEFAULT 12,
    criada_em       TIMESTAMPTZ  NOT NULL
);

CREATE TABLE utilizador (
    id             UUID PRIMARY KEY,
    empresa_id     UUID         NOT NULL REFERENCES empresa (id) ON DELETE CASCADE,
    nome           VARCHAR(200) NOT NULL,
    email          VARCHAR(320) NOT NULL UNIQUE,
    password_hash  VARCHAR(100) NOT NULL,
    papel          VARCHAR(20)  NOT NULL,
    criado_em      TIMESTAMPTZ  NOT NULL
);

CREATE INDEX idx_utilizador_empresa ON utilizador (empresa_id);
