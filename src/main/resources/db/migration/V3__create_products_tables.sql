-- Produto com variações (como na Amazon: o mesmo tênis em várias cores e tamanhos).
-- Os IDs do catálogo são UUID (v7, gerados pela aplicação: ordenam pela criação).
CREATE TABLE products
(
    id         UUID PRIMARY KEY,
    name       VARCHAR(255) NOT NULL,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX products_name_index ON products (LOWER(name));

-- Eixos de variação do produto (ex.: Cor, Tamanho), na ordem de exibição (`position`, a partir de 0).
CREATE TABLE product_attributes
(
    id         UUID PRIMARY KEY,
    product_id UUID        NOT NULL REFERENCES products (id) ON DELETE CASCADE,
    name       VARCHAR(50) NOT NULL,
    position   INTEGER     NOT NULL CHECK (position >= 0),
    UNIQUE (product_id, position)
);

CREATE UNIQUE INDEX product_attributes_product_name_unique ON product_attributes (product_id, LOWER(name));

-- Valores possíveis de cada eixo (ex.: Cor → Azul, Vermelho), na ordem de exibição.
CREATE TABLE product_attribute_options
(
    id           UUID PRIMARY KEY,
    attribute_id UUID         NOT NULL REFERENCES product_attributes (id) ON DELETE CASCADE,
    label        VARCHAR(100) NOT NULL,
    position     INTEGER      NOT NULL CHECK (position >= 0),
    UNIQUE (attribute_id, position),
    -- Alvo da FK composta de product_variant_attributes: garante que a opção é daquele atributo.
    UNIQUE (attribute_id, id)
);

CREATE UNIQUE INDEX product_attribute_options_attribute_label_unique ON product_attribute_options (attribute_id, LOWER(label));

-- Cada variante é o item que de fato se compra: tem SKU, preço e estoque próprios.
CREATE TABLE product_variants
(
    id         UUID PRIMARY KEY,
    product_id UUID           NOT NULL REFERENCES products (id) ON DELETE CASCADE,
    sku        VARCHAR(64)    NOT NULL,
    price      NUMERIC(12, 2) NOT NULL CHECK (price >= 0),
    stock      INTEGER        NOT NULL DEFAULT 0 CHECK (stock >= 0),
    created_at TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX product_variants_sku_unique ON product_variants (LOWER(sku));
CREATE INDEX product_variants_product_index ON product_variants (product_id);

-- A opção escolhida pela variante em cada atributo do produto: uma linha por atributo.
-- (A combinação não se repetir no produto é checada pela aplicação.)
CREATE TABLE product_variant_attributes
(
    variant_id   UUID NOT NULL REFERENCES product_variants (id) ON DELETE CASCADE,
    attribute_id UUID NOT NULL REFERENCES product_attributes (id) ON DELETE CASCADE,
    option_id    UUID NOT NULL,
    PRIMARY KEY (variant_id, attribute_id),
    FOREIGN KEY (attribute_id, option_id) REFERENCES product_attribute_options (attribute_id, id)
);

CREATE INDEX product_variant_attributes_option_index ON product_variant_attributes (option_id);
