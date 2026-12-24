CREATE TABLE telegram_codigos (
    usuario_id UUID                     NOT NULL,
    hash       VARCHAR(64)              NOT NULL,
    expira_em  TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT telegram_codigos_pkey PRIMARY KEY (usuario_id),
    CONSTRAINT telegram_codigos_hash_uk UNIQUE (hash)
);

CREATE TABLE telegram_vinculos (
    usuario_id         UUID                     NOT NULL,
    chat_id            BIGINT                   NOT NULL,
    conectado_em       TIMESTAMP WITH TIME ZONE NOT NULL,
    ultima_verificacao DATE,
    CONSTRAINT telegram_vinculos_pkey PRIMARY KEY (usuario_id),
    CONSTRAINT telegram_vinculos_chat_uk UNIQUE (chat_id)
);

CREATE TABLE telegram_alertas (
    usuario_id            UUID NOT NULL,
    competencia           DATE NOT NULL,
    situacao              VARCHAR(10),
    fechamento_enviado_em TIMESTAMP WITH TIME ZONE,
    CONSTRAINT telegram_alertas_pkey PRIMARY KEY (usuario_id, competencia)
);
