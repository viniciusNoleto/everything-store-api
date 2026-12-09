-- Pedido: os itens são uma cópia do que foi comprado (nome, opções, preço e foto da época). O estoque é reservado na
-- criação e volta se o Pix expirar ou o pedido for cancelado.
CREATE TABLE orders
(
    id                 UUID PRIMARY KEY,
    user_id            BIGINT         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    -- awaiting_payment → paid | cancelled | expired
    status             VARCHAR(20)    NOT NULL,
    fulfillment_method VARCHAR(20)    NOT NULL,
    -- pending → preparing → ready_for_pickup → picked_up (retirada) ou shipped → out_for_delivery → delivered (entrega);
    -- cancelled quando o pedido não foi pago.
    fulfillment_status VARCHAR(20)    NOT NULL,
    pickup_point_id    UUID REFERENCES pickup_points (id),
    subtotal           NUMERIC(12, 2) NOT NULL CHECK (subtotal >= 0),
    shipping_price     NUMERIC(12, 2) NOT NULL CHECK (shipping_price >= 0),
    total              NUMERIC(12, 2) NOT NULL CHECK (total >= 0),
    paid_at            TIMESTAMPTZ,
    cancelled_at       TIMESTAMPTZ,
    created_at         TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at         TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

CREATE INDEX orders_user_created_index ON orders (user_id, created_at DESC);

CREATE TABLE order_items
(
    id            UUID PRIMARY KEY,
    order_id      UUID           NOT NULL REFERENCES orders (id) ON DELETE CASCADE,
    -- Ficam nulos se o produto ou a variante forem excluídos; o resto da linha continua contando a compra.
    product_id    UUID           REFERENCES products (id) ON DELETE SET NULL,
    variant_id    UUID           REFERENCES product_variants (id) ON DELETE SET NULL,
    product_name  VARCHAR(255)   NOT NULL,
    variant_label VARCHAR(255)   NOT NULL,
    image_url     VARCHAR(2048),
    unit_price    NUMERIC(12, 2) NOT NULL CHECK (unit_price >= 0),
    quantity      INTEGER        NOT NULL CHECK (quantity > 0),
    position      INTEGER        NOT NULL CHECK (position >= 0),
    UNIQUE (order_id, position)
);

-- Cobrança Pix do pedido no PSP (mocked-payment-gateway). O PSP é a fonte da verdade: esta linha espelha o status
-- dele, atualizada pelo webhook e pela conciliação. O txid é derivado do ID do pedido (sabemos qual é mesmo se a
-- criação da cobrança cair no meio).
CREATE TABLE payments
(
    id              UUID PRIMARY KEY,
    order_id        UUID        NOT NULL UNIQUE REFERENCES orders (id) ON DELETE CASCADE,
    method          VARCHAR(20) NOT NULL,
    -- creating (cobrança ainda não confirmada pelo PSP) → pending → paid | expired | cancelled
    status          VARCHAR(20) NOT NULL,
    txid            VARCHAR(35) NOT NULL UNIQUE,
    -- Em centavos, como o PSP.
    amount_cents    BIGINT      NOT NULL CHECK (amount_cents > 0),
    expires_in      INTEGER     NOT NULL CHECK (expires_in > 0),
    payer_name      VARCHAR(200),
    payer_document  VARCHAR(14),
    qr_code         TEXT,
    expires_at      TIMESTAMPTZ NOT NULL,
    paid_at         TIMESTAMPTZ,
    e2e_id          VARCHAR(32) UNIQUE,
    last_error      VARCHAR(255),
    last_synced_at  TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- A conciliação varre só as cobranças em aberto.
CREATE INDEX payments_open_index ON payments (last_synced_at) WHERE status IN ('creating', 'pending');

-- Webhooks do PSP já processados (X-Webhook-Id): duplicatas e retentativas viram 200 sem efeito.
CREATE TABLE payment_webhook_events
(
    id          VARCHAR(100) PRIMARY KEY,
    event       VARCHAR(40)  NOT NULL,
    txid        VARCHAR(35),
    received_at TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);
