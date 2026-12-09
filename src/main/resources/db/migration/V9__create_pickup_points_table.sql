-- Lojas onde o cliente retira o pedido. O endereço vai para a tela do checkout e para o pedido.
CREATE TABLE pickup_points
(
    id            UUID PRIMARY KEY,
    name          VARCHAR(120) NOT NULL,
    street        VARCHAR(255) NOT NULL,
    number        VARCHAR(20)  NOT NULL,
    complement    VARCHAR(120),
    district      VARCHAR(120) NOT NULL,
    city          VARCHAR(120) NOT NULL,
    state         VARCHAR(2)   NOT NULL,
    postal_code   VARCHAR(8)   NOT NULL,
    opening_hours VARCHAR(255) NOT NULL,
    -- Prazo, em dias úteis depois do pagamento, para o pedido ficar pronto para retirada.
    ready_in_days INTEGER      NOT NULL CHECK (ready_in_days >= 0),
    active        BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

-- Endereço fictício da loja física.
INSERT INTO pickup_points (id, name, street, number, complement, district, city, state, postal_code, opening_hours, ready_in_days)
VALUES ('01938f4e-6a00-7000-8000-000000000001', 'Everything Store — Loja Centro', 'Rua das Coisas Todas', '404', 'Térreo',
        'Vila Tudo Junto', 'São Paulo', 'SP', '01001000', 'Segunda a sexta, das 9h às 18h; sábado, das 9h às 13h', 2);
