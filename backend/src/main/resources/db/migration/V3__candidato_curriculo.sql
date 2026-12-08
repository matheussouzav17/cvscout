CREATE TABLE candidato (
    id                   UUID PRIMARY KEY,
    empresa_id           UUID          NOT NULL REFERENCES empresa (id) ON DELETE CASCADE,
    nome                 VARCHAR(200)  NOT NULL,
    email                VARCHAR(320)  NOT NULL,
    telefone             VARCHAR(50),
    consentimento_em     TIMESTAMPTZ,
    consentimento_texto  TEXT,
    expira_em            TIMESTAMPTZ   NOT NULL,
    token_remocao        VARCHAR(40)   NOT NULL UNIQUE,
    criado_em            TIMESTAMPTZ   NOT NULL,
    UNIQUE (empresa_id, email)
);

CREATE TABLE curriculo (
    id             UUID PRIMARY KEY,
    candidato_id   UUID         NOT NULL REFERENCES candidato (id) ON DELETE CASCADE,
    empresa_id     UUID         NOT NULL REFERENCES empresa (id) ON DELETE CASCADE,
    vaga_id        UUID         REFERENCES vaga (id) ON DELETE SET NULL,
    ficheiro       BYTEA        NOT NULL,
    texto          TEXT,
    dados          JSONB,
    estado         VARCHAR(20)  NOT NULL,
    erro_mensagem  VARCHAR(300),
    origem         VARCHAR(20)  NOT NULL,
    criado_em      TIMESTAMPTZ  NOT NULL
);

CREATE INDEX idx_curriculo_candidato ON curriculo (candidato_id, criado_em DESC);
CREATE INDEX idx_curriculo_pendente ON curriculo (criado_em) WHERE estado = 'PENDENTE';

CREATE TABLE experiencia (
    id            UUID PRIMARY KEY,
    candidato_id  UUID          NOT NULL REFERENCES candidato (id) ON DELETE CASCADE,
    empresa       VARCHAR(300)  NOT NULL,
    cargo         VARCHAR(300)  NOT NULL,
    inicio        DATE          NOT NULL,
    fim           DATE,
    descricao     TEXT
);

CREATE TABLE formacao (
    id            UUID PRIMARY KEY,
    candidato_id  UUID          NOT NULL REFERENCES candidato (id) ON DELETE CASCADE,
    instituicao   VARCHAR(300)  NOT NULL,
    curso         VARCHAR(300)  NOT NULL,
    grau          VARCHAR(100),
    ano_fim       INT
);

CREATE TABLE competencia (
    id                UUID PRIMARY KEY,
    candidato_id      UUID          NOT NULL REFERENCES candidato (id) ON DELETE CASCADE,
    nome              VARCHAR(200)  NOT NULL,
    nome_normalizado  VARCHAR(200)  NOT NULL
);

CREATE TABLE idioma (
    id                UUID PRIMARY KEY,
    candidato_id      UUID          NOT NULL REFERENCES candidato (id) ON DELETE CASCADE,
    nome              VARCHAR(100)  NOT NULL,
    nome_normalizado  VARCHAR(100)  NOT NULL,
    nivel             VARCHAR(10)   NOT NULL
);

CREATE INDEX idx_experiencia_candidato ON experiencia (candidato_id);
CREATE INDEX idx_formacao_candidato ON formacao (candidato_id);
CREATE INDEX idx_competencia_candidato ON competencia (candidato_id);
CREATE INDEX idx_competencia_nome ON competencia (nome_normalizado);
CREATE INDEX idx_idioma_candidato ON idioma (candidato_id);
