-- Conteúdo longo da página do produto (descrição, destaques, ficha técnica), fora do GET do produto: a página busca
-- só a descrição da variante escolhida. Várias variantes podem usar a mesma (a camiseta azul P, M e G).
-- Texto puro, sem HTML; `**trecho**` no texto das seções marca o negrito.
CREATE TABLE product_descriptions
(
    id               UUID PRIMARY KEY,
    product_id       UUID         NOT NULL REFERENCES products (id) ON DELETE CASCADE,
    title            VARCHAR(255) NOT NULL,
    -- [{"title": "Bem-estar", "text": "Ajustes magnéticos..."}]: o resumo "Sobre o produto".
    highlights       JSONB        NOT NULL DEFAULT '[]',
    -- [{"title": "Mecanismo Frog" | null, "body": "parágrafos separados por linha em branco"}]
    sections         JSONB        NOT NULL DEFAULT '[]',
    -- [{"title": "Dimensões", "items": [{"label": "Altura", "value": "132 cm"}]}]
    specifications   JSONB        NOT NULL DEFAULT '[]',
    -- ["1 cadeira", "1 kit de montagem"]
    package_contents JSONB        NOT NULL DEFAULT '[]',
    warranty         VARCHAR(500),
    -- Peso bruto, com a embalagem.
    weight_grams     INTEGER CHECK (weight_grams > 0),
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at       TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    -- Alvo da FK composta de product_variants: a variante só usa descrição do próprio produto.
    UNIQUE (product_id, id)
);

ALTER TABLE product_variants
    ADD COLUMN description_id UUID,
    ADD FOREIGN KEY (product_id, description_id) REFERENCES product_descriptions (product_id, id)
        ON DELETE SET NULL (description_id);

CREATE INDEX product_variants_description_index ON product_variants (description_id);
