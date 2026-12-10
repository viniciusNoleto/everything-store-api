-- Reserva de estoque (stock reservation): o checkout separa as unidades do pedido enquanto o Pix não é pago.
-- product_variants.stock passa a ser o estoque físico (on hand); o disponível para venda é o físico menos as reservas
-- ativas e ainda no prazo. A reserva vira baixa do físico (committed) quando o pagamento é confirmado e é liberada
-- (released) se o pedido for cancelado. Passado o prazo ela deixa de contar sozinha; a varredura só marca expired.
CREATE TABLE stock_reservations
(
    id         UUID PRIMARY KEY,
    order_id   UUID        NOT NULL REFERENCES orders (id) ON DELETE CASCADE,
    variant_id UUID        NOT NULL REFERENCES product_variants (id) ON DELETE CASCADE,
    quantity   INTEGER     NOT NULL CHECK (quantity > 0),
    -- active → committed | released | expired
    status     VARCHAR(20) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (order_id, variant_id)
);

-- O disponível de cada variante soma só as reservas ativas: o índice parcial fica do tamanho dos checkouts abertos.
CREATE INDEX stock_reservations_active_index ON stock_reservations (variant_id, expires_at) INCLUDE (quantity)
    WHERE status = 'active';

-- Pedidos que já esperavam o Pix tinham baixado o estoque na criação: as unidades voltam ao físico e viram reserva,
-- com o prazo do Pix mais a folga padrão.
INSERT INTO stock_reservations (id, order_id, variant_id, quantity, status, expires_at)
SELECT gen_random_uuid(), oi.order_id, oi.variant_id, SUM(oi.quantity), 'active', p.expires_at + INTERVAL '60 seconds'
FROM order_items oi
         JOIN orders o ON o.id = oi.order_id
         JOIN payments p ON p.order_id = o.id
WHERE o.status = 'awaiting_payment'
  AND oi.variant_id IS NOT NULL
GROUP BY oi.order_id, oi.variant_id, p.expires_at;

UPDATE product_variants v
SET stock = v.stock + r.quantity
FROM (SELECT variant_id, SUM(quantity) AS quantity FROM stock_reservations GROUP BY variant_id) r
WHERE r.variant_id = v.id;
