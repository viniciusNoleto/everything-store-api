-- Carrinho do usuário logado: uma linha por variante, com a quantidade. Sai sozinha quando o usuário ou a variante
-- é excluído. O preço não fica aqui: o carrinho mostra sempre o preço atual da variante.
CREATE TABLE cart_items
(
    user_id    BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    variant_id UUID        NOT NULL REFERENCES product_variants (id) ON DELETE CASCADE,
    quantity   INTEGER     NOT NULL CHECK (quantity > 0),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (user_id, variant_id)
);

CREATE INDEX cart_items_variant_index ON cart_items (variant_id);
