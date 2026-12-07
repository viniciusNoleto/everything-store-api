CREATE TABLE users
(
    id         BIGSERIAL PRIMARY KEY,
    name       VARCHAR(255) NOT NULL,
    email      VARCHAR(255) NOT NULL,
    password   VARCHAR(255) NOT NULL,
    -- Só a semente do admin (CreateAdminUser) grava esta coluna; nenhum endpoint a recebe.
    is_admin   BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

-- E-mail único sem diferenciar maiúsculas: o cadastro grava sempre em minúsculas, e o índice garante.
CREATE UNIQUE INDEX users_email_unique ON users (LOWER(email));
