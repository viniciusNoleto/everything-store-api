-- Popula o catálogo com 26 produtos de exemplo, cada variante com a sua galeria de fotos.
-- Uso: make seed-products   (só no ambiente local). Pode rodar de novo: apaga os produtos com o mesmo nome dos da
-- lista (e com eles os favoritos desses produtos) e cria tudo outra vez.
--
-- Uma variante por combinação de opções. O "Tênis de Corrida Pro" tem 4 atributos com 3 opções cada (81 variantes);
-- os produtos com `"attributes": []` têm variante única. Preço = preço base + `surcharge` do atributo × índice da
-- opção escolhida (0, 1, 2...). Estoque pseudoaleatório e determinístico, com cerca de 1 variante em 4 zerada.
--
-- Fotos: o catálogo de mentira do DummyJSON (https://dummyjson.com/docs/products), servido pelo CDN dele.
-- "pasta#n" vira as n URLs https://cdn.dummyjson.com/product-images/pasta/1.webp ... n.webp.
-- `gallery` é uma pasta para todas as variantes, ou {"attribute": ..., "options": {rótulo: pasta}}: a variante leva
-- as fotos da opção que escolheu naquele atributo (a camiseta azul mostra fotos azuis em todos os tamanhos).
--
-- `description` (opcional) é a descrição longa (`product_descriptions`): um objeto para todas as variantes, ou
-- {"attribute": ..., "options": {rótulo: descrição}}, como a galeria (cada modelo de fone com a sua).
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

-- "pasta#n" → as n URLs da pasta, na ordem.
CREATE FUNCTION pg_temp.seed_photos(ref TEXT) RETURNS TEXT[]
    LANGUAGE sql AS
$fn$
SELECT array_agg(format('https://cdn.dummyjson.com/product-images/%s/%s.webp', split_part(ref, '#', 1), n) ORDER BY n)
FROM generate_series(1, split_part(ref, '#', 2)::INT) AS n
$fn$;

CREATE FUNCTION pg_temp.seed_description(id UUID, product_id UUID, d JSONB) RETURNS UUID
    LANGUAGE sql AS
$fn$
INSERT INTO product_descriptions (id, product_id, title, highlights, sections, specifications, package_contents, warranty, weight_grams)
VALUES (id, product_id, d ->> 'title', coalesce(d -> 'highlights', '[]'), coalesce(d -> 'sections', '[]'),
        coalesce(d -> 'specifications', '[]'), coalesce(d -> 'package_contents', '[]'), d ->> 'warranty',
        (d ->> 'weight_grams')::INT)
RETURNING id
$fn$;

-- Produtos criados nesta execução, para o resumo do fim.
CREATE TEMP TABLE seeded_products (product_id UUID PRIMARY KEY);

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
    seed_key    TEXT;
    combos      JSONB;
    next_combos JSONB;
    choices     JSONB;
    combo       JSONB;
    choice      JSONB;
    photos      TEXT[];
    n           INT;
    descs       JSONB;
    description RECORD;
BEGIN
    FOR item IN
        SELECT ordinality AS idx, value AS p
        FROM jsonb_array_elements($json$[
            {"name": "Tênis de Corrida Pro", "price": 399.90, "attributes": [
                {"name": "Cor", "options": ["Multicolor", "Branco e Vermelho", "Vermelho e Preto"]},
                {"name": "Tamanho", "options": ["39", "40", "41"]},
                {"name": "Largura", "options": ["Normal", "Larga", "Extra Larga"], "surcharge": 15},
                {"name": "Solado", "options": ["Asfalto", "Trilha", "Misto"], "surcharge": 30}
             ],
             "gallery": {"attribute": "Cor", "options": {
                 "Multicolor": "mens-shoes/puma-future-rider-trainers#4",
                 "Branco e Vermelho": "mens-shoes/sports-sneakers-off-white-&-red#4",
                 "Vermelho e Preto": "mens-shoes/nike-air-jordan-1-red-and-black#4"
             }}},
            {"name": "Camisa Xadrez Manga Longa", "price": 139.90, "attributes": [
                {"name": "Estampa", "options": ["Azul e Preto", "Vermelha", "Clássica"]},
                {"name": "Tamanho", "options": ["P", "M", "G", "GG"]}
             ],
             "gallery": {"attribute": "Estampa", "options": {
                 "Azul e Preto": "mens-shirts/blue-&-black-check-shirt#4",
                 "Vermelha": "mens-shirts/man-plaid-shirt#4",
                 "Clássica": "mens-shirts/men-check-shirt#4"
             }}},
            {"name": "Camiseta Manga Curta", "price": 49.90, "attributes": [
                {"name": "Modelo", "options": ["Estampada", "Lisa"]},
                {"name": "Tamanho", "options": ["P", "M", "G", "GG"]}
             ],
             "gallery": {"attribute": "Modelo", "options": {
                 "Estampada": "mens-shirts/gigabyte-aorus-men-tshirt#4",
                 "Lisa": "mens-shirts/man-short-sleeve-shirt#4"
             }}},
            {"name": "Óculos de Sol", "price": 249.90, "attributes": [
                {"name": "Modelo", "options": ["Preto", "Clássico", "Verde e Preto", "Aviador"]}
             ],
             "gallery": {"attribute": "Modelo", "options": {
                 "Preto": "sunglasses/black-sun-glasses#3",
                 "Clássico": "sunglasses/classic-sun-glasses#3",
                 "Verde e Preto": "sunglasses/green-and-black-glasses#3",
                 "Aviador": "sunglasses/sunglasses#3"
             }}},
            {"name": "Bolsa de Mão", "price": 289.90, "attributes": [
                {"name": "Cor", "options": ["Azul", "Caramelo", "Preta"]}
             ],
             "gallery": {"attribute": "Cor", "options": {
                 "Azul": "womens-bags/blue-women's-handbag#3",
                 "Caramelo": "womens-bags/heshe-women's-leather-bag#3",
                 "Preta": "womens-bags/women-handbag-black#3"
             }}},
            {"name": "Mochila de Couro Sintético", "price": 219.90, "attributes": [], "gallery": "womens-bags/white-faux-leather-backpack#3"},
            {"name": "Relógio Clássico", "price": 899.00, "attributes": [
                {"name": "Pulseira", "options": ["Couro Marrom", "Aço com Mostrador Preto", "Aço Mergulho"], "surcharge": 150}
             ],
             "gallery": {"attribute": "Pulseira", "options": {
                 "Couro Marrom": "mens-watches/brown-leather-belt-watch#3",
                 "Aço com Mostrador Preto": "mens-watches/rolex-cellini-date-black-dial#3",
                 "Aço Mergulho": "mens-watches/rolex-submariner-watch#3"
             }}},
            {"name": "Relógio Feminino", "price": 699.00, "attributes": [
                {"name": "Acabamento", "options": ["Dourado", "Aço", "Clássico"]}
             ],
             "gallery": {"attribute": "Acabamento", "options": {
                 "Dourado": "womens-watches/watch-gold-for-women#3",
                 "Aço": "womens-watches/iwc-ingenieur-automatic-steel#3",
                 "Clássico": "womens-watches/women's-wrist-watch#3"
             }}},
            {"name": "Notebook Pro 14", "price": 3999.00, "attributes": [
                {"name": "Cor", "options": ["Cinza Espacial", "Prata"]},
                {"name": "Memória", "options": ["8 GB", "16 GB", "32 GB"], "surcharge": 500},
                {"name": "Armazenamento", "options": ["256 GB", "512 GB", "1 TB"], "surcharge": 300}
             ],
             "gallery": {"attribute": "Cor", "options": {
                 "Cinza Espacial": "laptops/apple-macbook-pro-14-inch-space-grey#3",
                 "Prata": "laptops/new-dell-xps-13-9300-laptop#3"
             }},
             "description": {"attribute": "Cor", "options": {"Cinza Espacial": {"title": "Notebook Pro 14 Cinza Espacial - Desempenho para Criar e Trabalhar", "highlights": [{"title": "Tela que impressiona", "text": "Retina de 14,2 polegadas com cores fiéis para editar fotos e vídeos."}, {"title": "Bateria para o dia todo", "text": "Até 18 horas de uso longe da tomada."}, {"title": "Leve de verdade", "text": "Só 1,6 kg em um corpo de alumínio reciclado."}], "sections": [{"title": null, "body": "O **Notebook Pro 14 Cinza Espacial** foi feito para quem cria: o processador **Octa-core de 3,5 GHz** abre projetos pesados em segundos e não esquenta no colo."}, {"title": "Tela e som", "body": "A tela Retina de 14,2 polegadas chega a **1.000 nits** de brilho, e os seis alto-falantes com cancelamento de vibração deixam a chamada de vídeo com som de estúdio."}, {"title": "Conexões", "body": "Duas portas **USB-C/Thunderbolt**, HDMI, leitor de cartão SD e saída de fone. Carregamento rápido: 50% em 30 minutos."}], "specifications": [{"title": "Características", "items": [{"label": "Marca", "value": "Everything Tech"}, {"label": "Modelo", "value": "Pro 14"}, {"label": "Cor", "value": "Cinza Espacial"}]}, {"title": "Especificações técnicas", "items": [{"label": "Processador", "value": "Octa-core de 3,5 GHz"}, {"label": "Tela", "value": "Retina de 14,2 polegadas"}, {"label": "Bateria", "value": "Até 18 horas"}, {"label": "Sistema", "value": "Pré-instalado, em português"}, {"label": "Conectividade", "value": "Wi-Fi 6E e Bluetooth 5.3"}]}, {"title": "Dimensões", "items": [{"label": "Largura", "value": "31,3 cm"}, {"label": "Profundidade", "value": "22,1 cm"}, {"label": "Espessura", "value": "1,55 cm"}, {"label": "Peso", "value": "1,6 kg"}]}], "package_contents": ["1 notebook", "1 carregador USB-C de 70 W", "1 cabo USB-C"], "warranty": "1 ano de garantia do fabricante", "weight_grams": 2300}, "Prata": {"title": "Notebook Pro 14 Prata - Desempenho para Criar e Trabalhar", "highlights": [{"title": "Tela que impressiona", "text": "OLED de 13,4 polegadas com cores fiéis para editar fotos e vídeos."}, {"title": "Bateria para o dia todo", "text": "Até 18 horas de uso longe da tomada."}, {"title": "Leve de verdade", "text": "Só 1,2 kg em um corpo de alumínio reciclado."}], "sections": [{"title": null, "body": "O **Notebook Pro 14 Prata** foi feito para quem cria: o processador **Core de 13ª geração, 10 núcleos** abre projetos pesados em segundos e não esquenta no colo."}, {"title": "Tela e som", "body": "A tela OLED de 13,4 polegadas chega a **1.000 nits** de brilho, e os seis alto-falantes com cancelamento de vibração deixam a chamada de vídeo com som de estúdio."}, {"title": "Conexões", "body": "Duas portas **USB-C/Thunderbolt**, HDMI, leitor de cartão SD e saída de fone. Carregamento rápido: 50% em 30 minutos."}], "specifications": [{"title": "Características", "items": [{"label": "Marca", "value": "Everything Tech"}, {"label": "Modelo", "value": "Pro 14"}, {"label": "Cor", "value": "Prata"}]}, {"title": "Especificações técnicas", "items": [{"label": "Processador", "value": "Core de 13ª geração, 10 núcleos"}, {"label": "Tela", "value": "OLED de 13,4 polegadas"}, {"label": "Bateria", "value": "Até 18 horas"}, {"label": "Sistema", "value": "Pré-instalado, em português"}, {"label": "Conectividade", "value": "Wi-Fi 6E e Bluetooth 5.3"}]}, {"title": "Dimensões", "items": [{"label": "Largura", "value": "31,3 cm"}, {"label": "Profundidade", "value": "22,1 cm"}, {"label": "Espessura", "value": "1,55 cm"}, {"label": "Peso", "value": "1,2 kg"}]}], "package_contents": ["1 notebook", "1 carregador USB-C de 70 W", "1 cabo USB-C"], "warranty": "1 ano de garantia do fabricante", "weight_grams": 1900}}}},
            {"name": "Smartphone X10", "price": 1899.00, "attributes": [
                {"name": "Cor", "options": ["Azul", "Preto", "Roxo"]},
                {"name": "Armazenamento", "options": ["128 GB", "256 GB", "512 GB"], "surcharge": 400}
             ],
             "gallery": {"attribute": "Cor", "options": {
                 "Azul": "smartphones/iphone-13-pro#3",
                 "Preto": "smartphones/samsung-galaxy-s10#3",
                 "Roxo": "smartphones/realme-x#3"
             }}},
            {"name": "Tablet 11", "price": 2499.00, "attributes": [
                {"name": "Cor", "options": ["Estelar", "Grafite", "Branco"]},
                {"name": "Armazenamento", "options": ["64 GB", "128 GB", "256 GB"], "surcharge": 300}
             ],
             "gallery": {"attribute": "Cor", "options": {
                 "Estelar": "tablets/ipad-mini-2021-starlight#4",
                 "Grafite": "tablets/samsung-galaxy-tab-s8-plus-grey#4",
                 "Branco": "tablets/samsung-galaxy-tab-white#4"
             }}},
            {"name": "Fone Bluetooth", "price": 499.90, "attributes": [
                {"name": "Estilo", "options": ["Over-Ear", "Intra-Auricular", "Esportivo"]}
             ],
             "gallery": {"attribute": "Estilo", "options": {
                 "Over-Ear": "mobile-accessories/apple-airpods-max-silver#1",
                 "Intra-Auricular": "mobile-accessories/apple-airpods#3",
                 "Esportivo": "mobile-accessories/beats-flex-wireless-earphones#1"
             }},
             "description": {"attribute": "Estilo", "options": {"Over-Ear": {"title": "Fone Bluetooth Over-Ear", "highlights": [{"title": "Silêncio sob medida", "text": "Cancelamento de ruído ativo com modo ambiente para ouvir o que importa."}, {"title": "Conforto prolongado", "text": "Almofadas de espuma com memória e arco em malha respirável."}], "sections": [{"title": null, "body": "O **Fone Bluetooth Over-Ear** envolve as orelhas e isola o barulho da rua: o **cancelamento de ruído ativo** faz a viagem de ônibus virar estúdio."}, {"title": "Conexão sem complicação", "body": "Pareia com o celular em um toque e alterna entre dois aparelhos sem desconectar. O **Bluetooth 5.3** mantém o som estável até 10 metros."}], "specifications": [{"title": "Características", "items": [{"label": "Marca", "value": "Everything Sound"}, {"label": "Estilo", "value": "Over-Ear"}]}, {"title": "Especificações técnicas", "items": [{"label": "Bateria", "value": "Até 20 horas"}, {"label": "Cancelamento de ruído", "value": "Ativo"}, {"label": "Driver", "value": "40 mm"}, {"label": "Peso", "value": "385 g"}]}], "package_contents": ["1 fone Bluetooth", "1 cabo USB-C", "1 guia rápido"], "warranty": "1 ano de garantia do fabricante", "weight_grams": 620}, "Intra-Auricular": {"title": "Fone Bluetooth Intra-Auricular", "highlights": [{"title": "Cabe no bolso", "text": "Estojo compacto que carrega os fones três vezes."}, {"title": "Toque inteligente", "text": "Pause, pule e atenda chamadas com um toque na haste."}], "sections": [{"title": null, "body": "O **Fone Bluetooth Intra-Auricular** some na orelha e no bolso: com o estojo, são **24 horas** de música."}, {"title": "Conexão sem complicação", "body": "Pareia com o celular em um toque e alterna entre dois aparelhos sem desconectar. O **Bluetooth 5.3** mantém o som estável até 10 metros."}], "specifications": [{"title": "Características", "items": [{"label": "Marca", "value": "Everything Sound"}, {"label": "Estilo", "value": "Intra-Auricular"}]}, {"title": "Especificações técnicas", "items": [{"label": "Bateria", "value": "5 horas (24 horas com o estojo)"}, {"label": "Resistência", "value": "IPX4 (suor e respingos)"}, {"label": "Peso", "value": "4 g cada fone"}]}], "package_contents": ["1 fone Bluetooth", "1 cabo USB-C", "1 guia rápido"], "warranty": "1 ano de garantia do fabricante", "weight_grams": 120}, "Esportivo": {"title": "Fone Bluetooth Esportivo", "highlights": [{"title": "Não cai no treino", "text": "Ganchos flexíveis que prendem atrás da orelha."}, {"title": "Aguenta o suor", "text": "Certificação IPX5 contra suor e chuva."}], "sections": [{"title": null, "body": "O **Fone Bluetooth Esportivo** foi feito para correr: os **ganchos flexíveis** seguram firme, e o cabo magnético vira colar quando você não está ouvindo."}, {"title": "Conexão sem complicação", "body": "Pareia com o celular em um toque e alterna entre dois aparelhos sem desconectar. O **Bluetooth 5.3** mantém o som estável até 10 metros."}], "specifications": [{"title": "Características", "items": [{"label": "Marca", "value": "Everything Sound"}, {"label": "Estilo", "value": "Esportivo"}]}, {"title": "Especificações técnicas", "items": [{"label": "Bateria", "value": "Até 12 horas"}, {"label": "Resistência", "value": "IPX5"}, {"label": "Carga rápida", "value": "10 min = 1,5 hora de uso"}, {"label": "Peso", "value": "25 g"}]}], "package_contents": ["1 fone Bluetooth", "1 cabo USB-C", "1 guia rápido"], "warranty": "1 ano de garantia do fabricante", "weight_grams": 150}}}},
            {"name": "Capa para Celular com Ímã", "price": 129.90, "attributes": [], "gallery": "mobile-accessories/iphone-12-silicone-case-with-magsafe-plum#4"},
            {"name": "Cadeira de Escritório Executiva", "price": 1299.00, "attributes": [], "gallery": "furniture/knoll-saarinen-executive-conference-chair#3",
             "description": {"title": "Cadeira de Escritório Executiva - Conforto para o Dia Inteiro", "highlights": [{"title": "Ergonomia de verdade", "text": "Apoio lombar ajustável e assento com espuma de alta densidade para longas jornadas."}, {"title": "Estrutura robusta", "text": "Base em alumínio polido e pistão classe 4: suporta até 130 kg com segurança."}, {"title": "Ajuste fino", "text": "Altura, inclinação e braços 3D para encaixar a cadeira no seu corpo, não o contrário."}], "sections": [{"title": null, "body": "A **Cadeira de Escritório Executiva** une o visual clássico das salas de reunião ao conforto que o trabalho de hoje exige. O revestimento em **couro sintético** é fácil de limpar e mantém a aparência por anos."}, {"title": "Conforto que acompanha você", "body": "O encosto em tela respirável evita o calor nas costas, e o **apoio lombar ajustável** mantém a postura correta mesmo depois de horas sentado.\n\nO assento com **espuma de 50 kg/m³** não deforma com o uso."}, {"title": "Pensada para durar", "body": "A base de **alumínio polido** e os rodízios de nylon de 60 mm deslizam sem riscar o piso. O pistão **classe 4** tem certificação do Inmetro."}], "specifications": [{"title": "Características", "items": [{"label": "Marca", "value": "Everything Office"}, {"label": "Modelo", "value": "EX-500"}, {"label": "Cor", "value": "Preto"}]}, {"title": "Especificações técnicas", "items": [{"label": "Revestimento", "value": "Couro sintético"}, {"label": "Encosto", "value": "Tela respirável"}, {"label": "Base", "value": "Alumínio polido, 680 mm"}, {"label": "Mecanismo", "value": "Relax com trava"}, {"label": "Cilindro de gás", "value": "Classe 4"}, {"label": "Rodízios", "value": "Nylon, 60 mm"}, {"label": "Densidade da espuma", "value": "50 kg/m³"}, {"label": "Peso máximo suportado", "value": "130 kg"}]}, {"title": "Dimensões", "items": [{"label": "Assento", "value": "52 × 50 cm"}, {"label": "Altura total", "value": "112 a 122 cm"}, {"label": "Largura total", "value": "66 cm"}, {"label": "Peso", "value": "18,5 kg"}]}], "package_contents": ["1 cadeira de escritório", "1 kit de montagem", "1 manual de instruções"], "warranty": "1 ano (3 meses de garantia legal + 9 meses de garantia contratual junto ao fabricante)", "weight_grams": 21300}},
            {"name": "Sofá de Três Lugares", "price": 4599.00, "attributes": [], "gallery": "furniture/annibale-colombo-sofa#3"},
            {"name": "Criado-Mudo de Cerejeira", "price": 799.00, "attributes": [], "gallery": "furniture/bedside-table-african-cherry#3"},
            {"name": "Vaso com Planta", "price": 89.90, "attributes": [
                {"name": "Tamanho", "options": ["P", "M", "G"], "surcharge": 30}
             ],
             "gallery": "home-decoration/plant-pot#4"},
            {"name": "Luminária de Mesa", "price": 189.90, "attributes": [], "gallery": "home-decoration/table-lamp#1"},
            {"name": "Liquidificador", "price": 299.90, "attributes": [
                {"name": "Voltagem", "options": ["127 V", "220 V"]}
             ],
             "gallery": "kitchen-accessories/boxed-blender#4",
             "description": {"title": "Liquidificador 1.200 W - Potência para Gelo e Vitaminas", "highlights": [{"title": "Tritura gelo", "text": "Lâminas em aço inox com 6 pontas e motor de 1.200 W."}, {"title": "Jarra resistente", "text": "2,4 litros em copolímero que não mancha nem guarda cheiro."}], "sections": [{"title": null, "body": "O **Liquidificador 1.200 W** prepara sucos, vitaminas e massas em segundos. As **12 velocidades** e a função pulsar dão o ponto certo para cada receita."}, {"title": "Segurança", "body": "Só liga com a jarra bem encaixada, e o **sistema de travamento** impede acidentes na hora de servir."}], "specifications": [{"title": "Especificações técnicas", "items": [{"label": "Potência", "value": "1.200 W"}, {"label": "Velocidades", "value": "12 + pulsar"}, {"label": "Jarra", "value": "2,4 L, copolímero"}, {"label": "Lâminas", "value": "Aço inox, 6 pontas"}]}, {"title": "Dimensões", "items": [{"label": "Altura", "value": "42 cm"}, {"label": "Largura", "value": "22 cm"}, {"label": "Peso", "value": "3,1 kg"}]}], "package_contents": ["1 liquidificador", "1 jarra com tampa", "1 filtro", "1 manual de instruções"], "warranty": "1 ano de garantia do fabricante", "weight_grams": 3800}},
            {"name": "Micro-ondas 20 L", "price": 699.00, "attributes": [
                {"name": "Voltagem", "options": ["127 V", "220 V"]}
             ],
             "gallery": "kitchen-accessories/microwave-oven#4"},
            {"name": "Perfume Eau de Parfum", "price": 349.90, "attributes": [
                {"name": "Fragrância", "options": ["Floral", "Cítrica", "Oriental"]},
                {"name": "Volume", "options": ["50 ml", "100 ml"], "surcharge": 150}
             ],
             "gallery": {"attribute": "Fragrância", "options": {
                 "Floral": "fragrances/gucci-bloom-eau-de#3",
                 "Cítrica": "fragrances/calvin-klein-ck-one#3",
                 "Oriental": "fragrances/chanel-coco-noir-eau-de#3"
             }}},
            {"name": "Vestido Midi", "price": 189.90, "attributes": [
                {"name": "Modelo", "options": ["Azul", "Cinza", "Xadrez"]},
                {"name": "Tamanho", "options": ["P", "M", "G"]}
             ],
             "gallery": {"attribute": "Modelo", "options": {
                 "Azul": "tops/blue-frock#4",
                 "Cinza": "tops/gray-dress#4",
                 "Xadrez": "tops/tartan-dress#4"
             }}},
            {"name": "Sandália de Salto", "price": 259.90, "attributes": [
                {"name": "Cor", "options": ["Preta", "Vermelha", "Dourada"]},
                {"name": "Tamanho", "options": ["34", "35", "36", "37"]}
             ],
             "gallery": {"attribute": "Cor", "options": {
                 "Preta": "womens-shoes/calvin-klein-heel-shoes#4",
                 "Vermelha": "womens-shoes/red-shoes#4",
                 "Dourada": "womens-shoes/golden-shoes-woman#4"
             }}},
            {"name": "Brinco Artesanal", "price": 79.90, "attributes": [
                {"name": "Modelo", "options": ["Cristal Verde", "Oval Verde", "Tropical"]}
             ],
             "gallery": {"attribute": "Modelo", "options": {
                 "Cristal Verde": "womens-jewellery/green-crystal-earring#3",
                 "Oval Verde": "womens-jewellery/green-oval-earring#3",
                 "Tropical": "womens-jewellery/tropical-earring#3"
             }}},
            {"name": "Copo Térmico de Alumínio", "price": 69.90, "attributes": [], "gallery": "kitchen-accessories/black-aluminium-cup#2"},
            {"name": "Mel Puro", "price": 34.90, "attributes": [
                {"name": "Peso", "options": ["500 g", "1 kg"], "surcharge": 25}
             ],
             "gallery": "groceries/honey-jar#1"}
        ]$json$::JSONB) WITH ORDINALITY
    LOOP
        product_id := pg_temp.seed_uuid(clock);
        clock := clock + 1;

        DELETE FROM products WHERE name = item.p ->> 'name';
        INSERT INTO products (id, name) VALUES (product_id, item.p ->> 'name');
        INSERT INTO seeded_products VALUES (product_id);

        -- Produto cartesiano das opções: cada combinação é uma lista de escolhas
        -- {attribute, option, name, label, index, surcharge}. Começa com uma combinação vazia.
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
                    'name', attribute.a ->> 'name',
                    'label', option.label,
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

        -- Rótulo da opção (ou '*', para todas as variantes) → ID da descrição criada.
        descs := '{}';

        IF item.p ? 'description' AND item.p -> 'description' ? 'attribute' THEN
            FOR description IN SELECT key, value FROM jsonb_each(item.p -> 'description' -> 'options')
            LOOP
                descs := descs || jsonb_build_object(description.key, pg_temp.seed_description(pg_temp.seed_uuid(clock), product_id, description.value));
                clock := clock + 1;
            END LOOP;
        ELSIF item.p ? 'description' THEN
            descs := jsonb_build_object('*', pg_temp.seed_description(pg_temp.seed_uuid(clock), product_id, item.p -> 'description'));
            clock := clock + 1;
        END IF;

        n := 0;

        FOR combo IN SELECT value FROM jsonb_array_elements(combos)
        LOOP
            n := n + 1;
            variant_id := pg_temp.seed_uuid(clock);
            clock := clock + 1;
            seed_key := format('SEED-%s-%s', lpad(item.idx::TEXT, 2, '0'), lpad(n::TEXT, 3, '0'));

            INSERT INTO product_variants (id, product_id, price, stock, description_id)
            VALUES (
                variant_id,
                product_id,
                (item.p ->> 'price')::NUMERIC + coalesce((
                    SELECT sum((c ->> 'surcharge')::NUMERIC * (c ->> 'index')::INT)
                    FROM jsonb_array_elements(combo) AS c
                ), 0),
                CASE WHEN abs(hashtext(seed_key || '-stock')) % 4 = 0 THEN 0 ELSE 1 + abs(hashtext(seed_key)) % 40 END,
                coalesce(descs ->> '*', descs ->> (
                    SELECT c ->> 'label'
                    FROM jsonb_array_elements(combo) AS c
                    WHERE c ->> 'name' = item.p -> 'description' ->> 'attribute'
                ))::UUID
            );

            INSERT INTO product_variant_attributes (variant_id, attribute_id, option_id)
            SELECT variant_id, (c ->> 'attribute')::UUID, (c ->> 'option')::UUID
            FROM jsonb_array_elements(combo) AS c;

            -- Fotos da variante: as do produto, ou as da opção escolhida no atributo da galeria.
            IF jsonb_typeof(item.p -> 'gallery') = 'string' THEN
                photos := pg_temp.seed_photos(item.p ->> 'gallery');
            ELSE
                photos := pg_temp.seed_photos(item.p -> 'gallery' -> 'options' ->> (
                    SELECT c ->> 'label'
                    FROM jsonb_array_elements(combo) AS c
                    WHERE c ->> 'name' = item.p -> 'gallery' ->> 'attribute'
                ));
            END IF;

            INSERT INTO product_variant_images (id, variant_id, url, position)
            SELECT pg_temp.seed_uuid(clock + photo.position), variant_id, photo.url, photo.position - 1
            FROM unnest(photos) WITH ORDINALITY AS photo (url, position);

            clock := clock + cardinality(photos);
        END LOOP;
    END LOOP;
END
$$;

SELECT p.name                                    AS produto,
       (SELECT count(*) FROM product_attributes a WHERE a.product_id = p.id) AS atributos,
       count(v.id)                               AS variantes,
       count(v.id) FILTER (WHERE v.stock = 0)    AS sem_estoque,
       min(v.price)                              AS preco_min,
       max(v.price)                              AS preco_max,
       (SELECT count(*) FROM product_variant_images i JOIN product_variants iv ON iv.id = i.variant_id
        WHERE iv.product_id = p.id)              AS imagens
FROM products p
         JOIN seeded_products s ON s.product_id = p.id
         JOIN product_variants v ON v.product_id = p.id
GROUP BY p.id, p.name
ORDER BY p.id;
