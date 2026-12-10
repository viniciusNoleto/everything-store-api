# Everything Store API

API de uma loja: usuários com sessão por tokens opacos e catálogo de produtos com variações
(a mesma camiseta em várias cores e tamanhos, cada combinação com preço e estoque próprios).

Spring Boot 4 · Java 25 · PostgreSQL 17 · Flyway · Docker.

## Subindo

```bash
make install   # cria o .env, faz o build e sobe (a primeira subida baixa as dependências do Maven)
make up        # nas próximas vezes
make help      # todos os comandos
```

API em `http://localhost:${APP_PORT}` (8030 por padrão). As migrations (`src/main/resources/db/migration`)
rodam na subida. A conta admin vem de `SEED_ADMIN_*` no `.env` e é criada na subida (idempotente).

No dev o código fica montado no container e roda com `spring-boot:run`: depois de editar, `make compile`
e o devtools reinicia a API. Testes: `make test` (banco `${DB_DATABASE}_testing`, criado na primeira subida do Postgres).

## Arquitetura

Camadas organizadas por funcionalidade (package by feature). Cada operação é uma classe (use case),
separada em `commands` (escrita, `@Transactional`) e `queries` (leitura, `@Transactional(readOnly = true)`).
Controllers chamam os use cases direto, sem services intermediários; entrada e saída sempre por DTOs.

```
auth/      sessão: Register, Login, RefreshSession, Logout, ChangePassword, PruneExpiredTokens
user/      User (nome, e-mail, celular, CPF), CreateAdminUser, SetUserPassword, UpdateProfile
product/   Product, ProductAttribute, ProductAttributeOption, ProductVariant, CreateProduct, AddAttributeOption, ..., ListProducts
favorite/  Favorite, AddFavorite, RemoveFavorite, ListFavorites, ListFavoriteProductIds
cart/      CartItem, AddCartItem, UpdateCartItem, RemoveCartItem, GetCart
fulfillment/ PickupPoint, ListFulfillmentOptions (retirada na loja; entrega em casa desligada por flag)
order/     Order, OrderItem (foto do item na compra), PlaceOrder, Checkout, RetryOrderPayment, CancelOrder, GetOrder, ListOrders
inventory/ StockReservation, StockReservations (reservar, baixar, liberar), ExpireStockReservations
payment/   Payment, PixGateway (HTTP para o PSP), CreatePixCharge, ApplyChargeStatus, SyncPayment, ReconcilePayments, HandlePixWebhook
common/    erros, autenticação (interceptor + @Authenticated/@AdminOnly/@CurrentUser), paginação
```

## Sessão

Mesmo modelo do readit-api:

- Access token (15 min) e refresh token (30 dias) opacos, 32 bytes aleatórios; só o sha256 vai para o banco.
- Os dois tokens viajam só em cookies httpOnly (`SameSite=Lax`, `Secure` fora do dev) gravados pela própria API
  (`SessionCookies`): cadastro, login, refresh e troca de senha gravam os cookies e respondem só o usuário; o logout
  os apaga. Nomes em `AUTH_ACCESS_COOKIE_NAME`/`AUTH_REFRESH_COOKIE_NAME`, HTTPS em `AUTH_COOKIE_SECURE`.
- O front (everything-store-web) chama a API direto do navegador (CORS com credenciais, origens em
  `CORS_ALLOWED_ORIGINS`); no SSR, repassa o header `Cookie` da página e devolve o `Set-Cookie` como veio. Loja e API
  precisam ser do mesmo site (ex.: `loja.com` e `api.loja.com`), por causa do `SameSite=Lax`.
- Cada refresh revoga o token usado e emite outro na mesma família, com a linha travada (`SELECT ... FOR UPDATE`).
  Reapresentar um refresh já rotacionado revoga a família inteira e apaga os access tokens dela (log `auth.refresh_token_reused`).
- Login com custo constante: e-mail inexistente e senha errada dão a mesma resposta, com um BCrypt em todo caminho.
- Trocar a senha encerra todas as sessões e devolve uma nova para quem trocou.
- Tokens vencidos são apagados todo dia às 3h.

Ainda **não** implementado (do readit-api): rate limit e dedupe de refreshes simultâneos (precisam de cache compartilhado).

## Endpoints

| Método | Rota | Acesso |
|---|---|---|
| POST | `/api/auth/register` | público |
| POST | `/api/auth/login` | público |
| POST | `/api/auth/token/refresh` | público (cookie do refresh) |
| POST | `/api/auth/logout` | público (cookies da sessão) |
| GET | `/api/auth/me` | autenticado |
| PUT | `/api/auth/me` (nome, celular e CPF; o e-mail não muda) | autenticado |
| PUT | `/api/auth/password` | autenticado |
| GET | `/api/products?search=&page=1&size=20` (com estoque antes, depois mais novos primeiro) | público |
| GET | `/api/products/{id}` | público |
| POST | `/api/products` | admin |
| PUT / DELETE | `/api/products/{id}` | admin |
| POST | `/api/products/{id}/attributes/{attributeId}/options` | admin |
| POST | `/api/products/{id}/variants` | admin |
| PUT / DELETE | `/api/products/{id}/variants/{variantId}` | admin |
| GET | `/api/products/{id}/descriptions/{descriptionId}` (descrição longa de uma variante) | público |
| POST | `/api/products/{id}/descriptions` | admin |
| PUT / DELETE | `/api/products/{id}/descriptions/{descriptionId}` | admin |
| GET | `/api/favorites?page=1&size=20` (mesmo item da vitrine, com estoque antes e mais recentes primeiro) | autenticado |
| GET | `/api/favorites/ids` (só os IDs dos produtos, para marcar os cards) | autenticado |
| PUT / DELETE | `/api/favorites/{productId}` (idempotentes, 204) | autenticado |
| GET | `/api/cart` (preço e estoque de agora; `has_unavailable_items`) | autenticado |
| POST | `/api/cart/items` (`variant_id`, `quantity` soma ao que já tem; até 10 por item) | autenticado |
| PUT / DELETE | `/api/cart/items/{variantId}` (todas respondem o carrinho inteiro) | autenticado |
| GET | `/api/fulfillment-options` (retirada com as lojas; entrega com o motivo de estar indisponível) | público |
| GET | `/api/orders?page=1&size=10` (mais recentes primeiro) | autenticado |
| GET | `/api/orders/{id}` (aguardando o Pix, confere no PSP se a última conferência for antiga) | autenticado (dono) |
| POST | `/api/orders` (`fulfillment_method`, `pickup_point_id`: carrinho → pedido, reserva o estoque, gera o Pix; 201) | autenticado |
| POST | `/api/orders/{id}/payment` (gera de novo o Pix que não saiu; 503 se o PSP segue fora) | autenticado (dono) |
| POST | `/api/orders/{id}/cancel` (cancela no PSP antes; 409 se o Pix já foi pago) | autenticado (dono) |
| POST | `/api/payments/pix/webhook` (assinatura HMAC ou token do PSP; 204) | PSP |

JSON em snake_case. Erros: `{ "message": "...", "errors": { "campo": "..." } }` (`errors` só em validação, 422).

### Produto com variações

IDs do catálogo são UUID (v7). `attributes` são os eixos de variação (Cor, Tamanho...), cada um com as suas
`options`; ficam fixos depois da criação (só ganham opções novas). Cada variante escolhe uma opção de cada
atributo. Produto sem atributos tem uma única variante.

Na criação ainda não há IDs, então as variantes escolhem pelo nome do atributo e pelo rótulo da opção:

```json
POST /api/products
{
  "name": "Camiseta Básica",
  "attributes": [
    {"name": "Cor", "options": ["Azul", "Vermelho"]},
    {"name": "Tamanho", "options": ["M", "G"]}
  ],
  "variants": [
    {"attributes": {"Cor": "Azul", "Tamanho": "M"}, "price": 59.90, "stock": 10,
     "images": ["https://cdn.exemplo.com/camiseta-azul-1.webp", "https://cdn.exemplo.com/camiseta-azul-2.webp"]},
    {"attributes": {"Cor": "Vermelho", "Tamanho": "M"}, "price": 59.90, "stock": 0}
  ]
}
```

A resposta (e `GET /api/products/{id}`) segue este formato, com `variants[].attributes` = ID do atributo → ID da opção:

```ts
interface Product { id: string; name: string; attributes: Attribute[]; variants: Variant[] }
interface Attribute { id: string; name: string; position: number; options: Option[] }
interface Option { id: string; label: string }
interface Variant { id: string; attributes: Record<string, string>; price: number; stock: number; images: Image[]; description_id: string | null }
interface Image { id: string; url: string }
```

Depois da criação, tudo é por ID: `POST /api/products/{id}/attributes/{attributeId}/options` (`{"label": "Verde"}`)
acrescenta uma opção, e as variantes novas/editadas mandam `"attributes": {"<attributeId>": "<optionId>", ...}`.

### Imagens

Cada variante tem a sua galeria (`images`, na ordem de exibição; a primeira é a capa): só URLs http(s), até 20, o
arquivo fica fora da API. Vai em `images` (lista de URLs) na criação do produto e em `POST`/`PUT` de variante; no
`PUT`, sem `images` a galeria fica como está e `[]` a esvazia. Na vitrine e nos favoritos, `image_url` é a capa do
produto: a primeira imagem da primeira variante que tem imagem (`null` se nenhuma tem).

### Descrição

O texto longo da página do produto (resumo em destaques, descrição em seções, ficha técnica, conteúdo da embalagem,
garantia e peso bruto) não vem no `GET /api/products/{id}`: cada variante traz só o `description_id`, e a loja busca
o conteúdo em `GET /api/products/{id}/descriptions/{descriptionId}`. Variantes do mesmo produto podem dividir uma
descrição (a camiseta azul P, M e G) ou ter a sua (cada modelo de fone); `null` = sem descrição.

```ts
interface Description {
  id: string; title: string;
  highlights: { title: string; text: string }[];                               // "Sobre o produto"
  sections: { title: string | null; body: string }[];                          // null = abertura
  specifications: { title: string; items: { label: string; value: string }[] }[];
  package_contents: string[]; warranty: string | null; weight_grams: number | null;
  variant_ids: string[];                                                        // quem usa
}
```

Texto puro, sem HTML: o `body` separa parágrafos com linha em branco e marca o negrito com `**trecho**`. No `POST`/`PUT`
(o `PUT` substitui o conteúdo inteiro), `variant_ids` diz quais variantes do produto passam a usar a descrição (saem da
que usavam); no `PUT`, ausente mantém as atuais. Excluir a descrição deixa as variantes sem.

`make seed-products` cria 26 produtos de exemplo com fotos do catálogo de mentira do
[DummyJSON](https://dummyjson.com/docs/products) (cada cor com as fotos dela), descrições em alguns deles (cada modelo do fone e do notebook com a sua) e pode rodar de novo: refaz os
produtos do seed anterior.

## Pagamento Pix

O PSP é o [mocked-payment-gateway](../mocked-payment-gateway) (`PIX_GATEWAY_BASE_URL`, chave em
`PIX_GATEWAY_API_KEY`, segredo do webhook em `PIX_WEBHOOK_SECRET`). Valores em centavos no PSP, em reais aqui.

- **Checkout em duas fases.** `PlaceOrder` (uma transação) trava as variantes (`FOR UPDATE`, sempre na mesma ordem),
  confere o disponível, grava o pedido com a foto dos itens e o pagamento `creating`, **reserva** o estoque (ver
  [Estoque](#estoque-e-reserva)) e esvazia o carrinho. Só depois, fora da transação, `CreatePixCharge` chama o PSP: se
  ele falhar, o pedido existe, com o estoque reservado, e o cliente pode gerar o Pix de novo (`POST /api/orders/{id}/payment`).
- **Idempotência.** O txid é o UUID do pedido sem hífens (o mesmo pedido nunca gera duas cobranças); a criação vai
  com `Idempotency-Key`, e um 409 do PSP vira uma consulta da cobrança que já existe.
- **O PSP é a fonte da verdade.** O webhook só avisa: a API confere a assinatura (`X-Webhook-Signature`, HMAC de
  `t.corpo`, até 5 min; ou `X-Webhook-Token`), ignora o evento repetido (`payment_webhook_events`) e busca a cobrança
  no PSP (`GET /api/charges/{txid}`). `ApplyChargeStatus` trava o pagamento e só anda para a frente: pago → pedido
  pago, reserva baixada do estoque físico e separação começando; vencido ou cancelado → reserva liberada. Valor pago
  diferente do cobrado é logado e não confirma o pedido.
- **Webhook perdido.** `ReconcilePayments` confere os pagamentos pendentes de tempos em tempos
  (`PIX_RECONCILE_INTERVAL_MS`), e a leitura do pedido também confere se a última conferência for antiga.
- **Cancelar.** Primeiro no PSP; se ele disser que o Pix já foi pago, o pedido é atualizado como pago e a resposta é 409.

Cenários do PSP de mentira que dá para testar pela central (`http://localhost:3010`): pagar com webhook, sem
webhook (a reconciliação pega), com webhooks repetidos ou atrasados; vencer; cancelar pela central; PSP fora do ar,
lento ou falhando uma parte das chamadas (o pedido fica `creating` e o Pix é gerado de novo); webhook por token e
com o corpo mínimo.

## Estoque e reserva

`product_variants.stock` é o **estoque físico** (on hand). O que a loja mostra e vende é o **disponível**: o físico
menos as **reservas** (`stock_reservations`) ativas e ainda no prazo. É ele que sai em `stock` (produto, carrinho) e
em `total_stock`/`in_stock` (vitrine, favoritos), e é ele que o admin define no `POST`/`PUT` de variante (o físico
fica o valor enviado mais o que está reservado naquele momento).

| Momento | Reserva | Físico | Disponível |
|---|---|---|---|
| Checkout (`POST /api/orders`) | `active`, até o Pix vencer + `INVENTORY_RESERVATION_GRACE_SECONDS` | igual | − quantidade |
| Pagamento confirmado pelo PSP | `committed` | − quantidade | igual |
| Pedido cancelado | `released` | igual | + quantidade |
| Pix vencido (PSP) ou prazo da reserva passou | `expired` | igual | + quantidade |

- **Concorrência.** Reservar e baixar travam as variantes (`SELECT ... FOR UPDATE`, na ordem do ID: carrinhos com os
  mesmos itens em ordens diferentes não entram em deadlock) e só então leem físico e reservas, num segundo comando:
  no `READ COMMITTED`, o próprio `SELECT ... FOR UPDATE` que esperou a trava ainda enxergaria as reservas de antes
  da espera e venderia a mesma unidade duas vezes. O pedido, o pagamento, a reserva e o carrinho vazio entram na
  mesma transação: falhou qualquer passo, nada fica.
- **Abandono.** A reserva vencida para de contar na hora, sem depender de job: as unidades voltam ao disponível
  mesmo que o pedido ainda esteja `awaiting_payment`. `ExpireStockReservations` (a cada `INVENTORY_EXPIRE_INTERVAL_MS`)
  só marca o status `expired`, com `FOR UPDATE SKIP LOCKED` para não disputar com um pagamento em andamento.
- **Pagamento atrasado.** Se o PSP confirma depois do prazo da reserva, a baixa só acontece se as unidades ainda
  estão livres. Se outro cliente já as reservou, o pedido fica `expired`, o pagamento `paid` com
  `last_error = paid_without_stock` (log `payment.paid_without_stock`) para o estorno manual: nunca vende além do físico.
- **Pix criado depois.** Quando o PSP estava fora no checkout e a cobrança sai mais tarde, a reserva é estendida
  até o novo vencimento dela (mais a folga).
- Testes: `StockReservationApiTest` (cada transição) e `StockConcurrencyTest` (dezenas de clientes ao mesmo tempo
  sobre as mesmas unidades, clique duplo, webhooks fora de ordem, varredura disputando com pagamentos).
