-- Tokens opacos (não JWT): só o sha256 é persistido; o valor cru existe só na resposta do login/refresh.

CREATE TABLE access_tokens
(
    id         BIGSERIAL PRIMARY KEY,
    user_id    BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    -- Família do refresh emitido junto: na detecção de reuso os access tokens dela caem na hora.
    family_id  UUID,
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX access_tokens_user_id_index ON access_tokens (user_id);
CREATE INDEX access_tokens_family_id_index ON access_tokens (family_id);

CREATE TABLE refresh_tokens
(
    id         BIGSERIAL PRIMARY KEY,
    user_id    BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    -- Todos os tokens nascidos da mesma sessão original compartilham family_id;
    -- reuso de um token já rotacionado revoga a família inteira (sinal de roubo).
    family_id  UUID        NOT NULL,
    revoked    BOOLEAN     NOT NULL DEFAULT FALSE,
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX refresh_tokens_user_id_index ON refresh_tokens (user_id);
CREATE INDEX refresh_tokens_family_id_index ON refresh_tokens (family_id);
