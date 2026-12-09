-- Produtos que o usuário favoritou: uma linha por par (usuário, produto). Sai sozinha quando um dos dois é excluído.
CREATE TABLE product_favorites
(
    user_id    BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    product_id UUID        NOT NULL REFERENCES products (id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (user_id, product_id)
);

-- Lista do usuário, mais recentes primeiro.
CREATE INDEX product_favorites_user_created_index ON product_favorites (user_id, created_at DESC);
CREATE INDEX product_favorites_product_index ON product_favorites (product_id);
