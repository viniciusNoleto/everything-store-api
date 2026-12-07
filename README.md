# Everything Store API

API de uma loja: usuários com sessão por tokens opacos e catálogo de produtos com variações
(a mesma camiseta em várias cores e tamanhos, cada combinação com SKU, preço e estoque próprios).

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
user/      User, CreateAdminUser, SetUserPassword
product/   Product, ProductAttribute, ProductAttributeOption, ProductVariant, CreateProduct, AddAttributeOption, ..., ListProducts
common/    erros, autenticação (interceptor + @Authenticated/@AdminOnly/@CurrentUser), paginação
```

## Sessão

Mesmo modelo do readit-api:

- Access token (15 min) e refresh token (30 dias) opacos, 32 bytes aleatórios; só o sha256 vai para o banco.
- Access no header `Authorization: Bearer`; refresh só no corpo de `POST /api/auth/token/refresh` e do logout.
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
| POST | `/api/auth/token/refresh` | público (`refresh_token` no corpo) |
| POST | `/api/auth/logout` | público (Bearer e/ou `refresh_token`) |
| GET | `/api/auth/me` | autenticado |
| PUT | `/api/auth/password` | autenticado |
| GET | `/api/products?search=&page=1&size=20` | público |
| GET | `/api/products/{id}` | público |
| POST | `/api/products` | admin |
| PUT / DELETE | `/api/products/{id}` | admin |
| POST | `/api/products/{id}/attributes/{attributeId}/options` | admin |
| POST | `/api/products/{id}/variants` | admin |
| PUT / DELETE | `/api/products/{id}/variants/{variantId}` | admin |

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
    {"sku": "TSHIRT-BLUE-M", "attributes": {"Cor": "Azul", "Tamanho": "M"}, "price": 59.90, "stock": 10},
    {"sku": "TSHIRT-RED-M", "attributes": {"Cor": "Vermelho", "Tamanho": "M"}, "price": 59.90, "stock": 0}
  ]
}
```

A resposta (e `GET /api/products/{id}`) segue este formato, com `variants[].attributes` = ID do atributo → ID da opção:

```ts
interface Product { id: string; name: string; attributes: Attribute[]; variants: Variant[] }
interface Attribute { id: string; name: string; position: number; options: Option[] }
interface Option { id: string; label: string }
interface Variant { id: string; sku: string; attributes: Record<string, string>; price: number; stock: number }
```

Depois da criação, tudo é por ID: `POST /api/products/{id}/attributes/{attributeId}/options` (`{"label": "Verde"}`)
acrescenta uma opção, e as variantes novas/editadas mandam `"attributes": {"<attributeId>": "<optionId>", ...}`.
