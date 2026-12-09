-- Imagens de cada variante (a camiseta azul tem as fotos dela; a vermelha, as dela), na ordem de exibição.
-- A primeira (`position` 0) é a capa. Só a URL: o arquivo fica num CDN/armazenamento fora da API.
CREATE TABLE product_variant_images
(
    id         UUID PRIMARY KEY,
    variant_id UUID          NOT NULL REFERENCES product_variants (id) ON DELETE CASCADE,
    url        VARCHAR(2048) NOT NULL,
    position   INTEGER       NOT NULL CHECK (position >= 0),
    -- Conferida no commit: trocar a galeria insere as novas antes de o Hibernate apagar as antigas.
    UNIQUE (variant_id, position) DEFERRABLE INITIALLY DEFERRED
);
