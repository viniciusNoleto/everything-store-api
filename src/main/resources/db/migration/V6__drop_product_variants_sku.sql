-- A variante é identificada só pelo ID e pela combinação de opções: a loja não usa mais SKU.
DROP INDEX IF EXISTS product_variants_sku_unique;
ALTER TABLE product_variants DROP COLUMN sku;
