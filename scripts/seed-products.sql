-- Popula o catálogo com 10 produtos de exemplo (uma variante por combinação de opções).
-- Uso: make seed-products   (só no ambiente local; roda uma vez: se já houver SKUs SEED-*, não faz nada)
--
-- O "Tênis de Corrida Pro" tem 4 atributos com 3 opções cada (81 variantes); o livro não tem atributos
-- (variante única). Preço = preço base + `surcharge` do atributo × índice da opção escolhida (0, 1, 2...).
-- Estoque pseudoaleatório e determinístico, com cerca de 1 variante em 4 zerada.
--
-- IDs no formato UUID v7, como os da aplicação, com o relógio avançando 1 ms por linha: a ordem de
-- criação (vitrine, variantes) fica a mesma da lista abaixo.

CREATE FUNCTION pg_temp.seed_uuid(ms BIGINT) RETURNS UUID
    LANGUAGE sql AS
$fn$
SELECT (lpad(to_hex(ms), 12, '0')
    || '7' || substr(md5(random()::TEXT), 1, 3)
    || to_hex(8 + floor(random() * 4)::INT) || substr(md5(random()::TEXT), 1, 15))::UUID
$fn$;

DO
$$
DECLARE
    clock       BIGINT := floor(extract(EPOCH FROM clock_timestamp()) * 1000)::BIGINT;
    item        RECORD;
    attribute   RECORD;
    option      RECORD;
    product_id  UUID;
    attr_id     UUID;
    opt_id      UUID;
    variant_id  UUID;
    sku         TEXT;
    combos      JSONB;
    next_combos JSONB;
    choices     JSONB;
    combo       JSONB;
    choice      JSONB;
    n           INT;
BEGIN
    IF EXISTS (SELECT 1 FROM product_variants WHERE product_variants.sku LIKE 'SEED-%') THEN
        RAISE NOTICE 'Seed de produtos já aplicado; nada a fazer.';
        RETURN;
    END IF;

    FOR item IN
        SELECT ordinality AS idx, value AS p
        FROM jsonb_array_elements($json$[
            {"name": "Tênis de Corrida Pro", "price": 399.90, "attributes": [
                {"name": "Cor", "options": ["Preto", "Branco", "Azul"]},
                {"name": "Tamanho", "options": ["39", "40", "41"]},
                {"name": "Largura", "options": ["Normal", "Larga", "Extra Larga"], "surcharge": 15},
                {"name": "Solado", "options": ["Asfalto", "Trilha", "Misto"], "surcharge": 30}
            ]},
            {"name": "Camiseta Básica", "price": 49.90, "attributes": [
                {"name": "Cor", "options": ["Branca", "Preta", "Azul", "Verde"]},
                {"name": "Tamanho", "options": ["P", "M", "G", "GG"]}
            ]},
            {"name": "Calça Jeans Reta", "price": 179.90, "attributes": [
                {"name": "Lavagem", "options": ["Clara", "Média", "Escura"]},
                {"name": "Tamanho", "options": ["38", "40", "42", "44"]}
            ]},
            {"name": "Moletom Canguru", "price": 159.90, "attributes": [
                {"name": "Cor", "options": ["Preto", "Mescla", "Vinho"]},
                {"name": "Tamanho", "options": ["P", "M", "G", "GG"], "surcharge": 10}
            ]},
            {"name": "Smartphone X10", "price": 1899.00, "attributes": [
                {"name": "Cor", "options": ["Preto", "Prata", "Azul"]},
                {"name": "Armazenamento", "options": ["128 GB", "256 GB", "512 GB"], "surcharge": 400}
            ]},
            {"name": "Notebook Pro 14", "price": 3999.00, "attributes": [
                {"name": "Memória", "options": ["8 GB", "16 GB", "32 GB"], "surcharge": 500},
                {"name": "Armazenamento", "options": ["256 GB", "512 GB", "1 TB"], "surcharge": 300}
            ]},
            {"name": "Fone Bluetooth Over-Ear", "price": 499.90, "attributes": [
                {"name": "Cor", "options": ["Preto", "Branco", "Azul"]}
            ]},
            {"name": "Garrafa Térmica", "price": 89.90, "attributes": [
                {"name": "Cor", "options": ["Preta", "Inox", "Verde"]},
                {"name": "Capacidade", "options": ["500 ml", "750 ml", "1 L"], "surcharge": 20}
            ]},
            {"name": "Café em Grãos Especial", "price": 39.90, "attributes": [
                {"name": "Moagem", "options": ["Grãos", "Moído"]},
                {"name": "Peso", "options": ["250 g", "500 g", "1 kg"], "surcharge": 35}
            ]},
            {"name": "Livro: Algoritmos em Java", "price": 79.90, "attributes": []}
        ]$json$::JSONB) WITH ORDINALITY
    LOOP
        product_id := pg_temp.seed_uuid(clock);
        clock := clock + 1;

        INSERT INTO products (id, name) VALUES (product_id, item.p ->> 'name');

        -- Produto cartesiano das opções: cada combinação é uma lista de escolhas
        -- {attribute, option, index, surcharge}. Começa com uma combinação vazia.
        combos := '[[]]';

        FOR attribute IN
            SELECT ordinality - 1 AS position, value AS a
            FROM jsonb_array_elements(item.p -> 'attributes') WITH ORDINALITY
        LOOP
            attr_id := pg_temp.seed_uuid(clock);
            clock := clock + 1;

            INSERT INTO product_attributes (id, product_id, name, position)
            VALUES (attr_id, product_id, attribute.a ->> 'name', attribute.position);

            choices := '[]';

            FOR option IN
                SELECT ordinality - 1 AS position, value AS label
                FROM jsonb_array_elements_text(attribute.a -> 'options') WITH ORDINALITY
            LOOP
                opt_id := pg_temp.seed_uuid(clock);
                clock := clock + 1;

                INSERT INTO product_attribute_options (id, attribute_id, label, position)
                VALUES (opt_id, attr_id, option.label, option.position);

                choices := choices || jsonb_build_array(jsonb_build_object(
                    'attribute', attr_id,
                    'option', opt_id,
                    'index', option.position,
                    'surcharge', coalesce((attribute.a ->> 'surcharge')::NUMERIC, 0)
                ));
            END LOOP;

            next_combos := '[]';

            FOR combo IN SELECT value FROM jsonb_array_elements(combos)
            LOOP
                FOR choice IN SELECT value FROM jsonb_array_elements(choices)
                LOOP
                    next_combos := next_combos || jsonb_build_array(combo || jsonb_build_array(choice));
                END LOOP;
            END LOOP;

            combos := next_combos;
        END LOOP;

        n := 0;

        FOR combo IN SELECT value FROM jsonb_array_elements(combos)
        LOOP
            n := n + 1;
            variant_id := pg_temp.seed_uuid(clock);
            clock := clock + 1;
            sku := format('SEED-%s-%s', lpad(item.idx::TEXT, 2, '0'), lpad(n::TEXT, 3, '0'));

            INSERT INTO product_variants (id, product_id, sku, price, stock)
            VALUES (
                variant_id,
                product_id,
                sku,
                (item.p ->> 'price')::NUMERIC + coalesce((
                    SELECT sum((c ->> 'surcharge')::NUMERIC * (c ->> 'index')::INT)
                    FROM jsonb_array_elements(combo) AS c
                ), 0),
                CASE WHEN abs(hashtext(sku || '-stock')) % 4 = 0 THEN 0 ELSE 1 + abs(hashtext(sku)) % 40 END
            );

            INSERT INTO product_variant_attributes (variant_id, attribute_id, option_id)
            SELECT variant_id, (c ->> 'attribute')::UUID, (c ->> 'option')::UUID
            FROM jsonb_array_elements(combo) AS c;
        END LOOP;
    END LOOP;
END
$$;

SELECT p.name                                    AS produto,
       (SELECT count(*) FROM product_attributes a WHERE a.product_id = p.id) AS atributos,
       count(v.id)                               AS variantes,
       count(v.id) FILTER (WHERE v.stock = 0)    AS sem_estoque,
       min(v.price)                              AS preco_min,
       max(v.price)                              AS preco_max
FROM products p
         JOIN product_variants v ON v.product_id = p.id
WHERE v.sku LIKE 'SEED-%'
GROUP BY p.id, p.name
ORDER BY p.id;
