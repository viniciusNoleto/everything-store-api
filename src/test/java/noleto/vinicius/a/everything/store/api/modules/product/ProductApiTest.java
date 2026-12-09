package noleto.vinicius.a.everything.store.api.modules.product;

import com.jayway.jsonpath.JsonPath;
import noleto.vinicius.a.everything.store.api.IntegrationTest;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ProductApiTest extends IntegrationTest {

    private static final String T_SHIRT = """
        {
          "name": "Camiseta Básica",
          "attributes": [
            {"name": "Cor", "options": ["Azul", "Vermelho"]},
            {"name": "Tamanho", "options": ["M", "G"]}
          ],
          "variants": [
            {"attributes": {"Cor": "Azul", "Tamanho": "M"}, "price": 59.9, "stock": 10},
            {"attributes": {"cor": "azul", "tamanho": "G"}, "price": 64.90, "stock": 0},
            {"attributes": {"Cor": "Vermelho", "Tamanho": "M"}, "price": 59.90, "stock": 3}
          ]
        }
        """;

    private String createTShirt(String adminToken) throws Exception {
        return perform(post("/api/products"), adminToken, T_SHIRT)
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
    }

    private static String id(String json, String path) {
        return JsonPath.read(json, path);
    }

    @Test
    void adminCreatesAProductWithAttributesAndVariants() throws Exception {
        String product = perform(post("/api/products"), adminToken(), T_SHIRT)
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").isString())
            .andExpect(jsonPath("$.name").value("Camiseta Básica"))
            .andExpect(jsonPath("$.attributes", hasSize(2)))
            .andExpect(jsonPath("$.attributes[0].name").value("Cor"))
            .andExpect(jsonPath("$.attributes[0].position").value(0))
            .andExpect(jsonPath("$.attributes[0].options[*].label", contains("Azul", "Vermelho")))
            .andExpect(jsonPath("$.attributes[1].name").value("Tamanho"))
            .andExpect(jsonPath("$.attributes[1].position").value(1))
            .andExpect(jsonPath("$.attributes[1].options[*].label", contains("M", "G")))
            .andExpect(jsonPath("$.variants", hasSize(3)))
            .andExpect(jsonPath("$.variants[*].stock", contains(10, 0, 3)))
            .andExpect(jsonPath("$.variants[1].stock").value(0))
            // Preço sempre com 2 casas, mesmo enviado como 59.9.
            .andExpect(content().string(containsString("\"price\":59.90")))
            .andReturn().getResponse().getContentAsString();

        // attributes da variante: ID do atributo → ID da opção (casado sem diferenciar maiúsculas).
        Map<String, String> blueG = JsonPath.read(product, "$.variants[1].attributes");
        String color = id(product, "$.attributes[0].id");
        String size = id(product, "$.attributes[1].id");

        assertThat(blueG).containsExactly(
            Map.entry(color, id(product, "$.attributes[0].options[0].id")),
            Map.entry(size, id(product, "$.attributes[1].options[1].id"))
        );

        // Leitura pública devolve o mesmo formato.
        perform(get("/api/products/" + id(product, "$.id")), null, null)
            .andExpect(status().isOk())
            .andExpect(content().json(product));
    }

    @Test
    void onlyAdminsWriteTheCatalog() throws Exception {
        perform(post("/api/products"), null, T_SHIRT).andExpect(status().isUnauthorized());
        perform(post("/api/products"), customerToken(), T_SHIRT).andExpect(status().isForbidden());
    }

    @Test
    void everyVariantPicksAnExistingOptionOfEachAttribute() throws Exception {
        String admin = adminToken();

        perform(post("/api/products"), admin, """
            {"name": "Tênis", "attributes": [{"name": "Cor", "options": ["Preto"]}, {"name": "Tamanho", "options": ["40"]}],
             "variants": [{"attributes": {"Cor": "Preto"}, "price": 199.90, "stock": 1}]}
            """).andExpect(status().isUnprocessableContent());

        perform(post("/api/products"), admin, """
            {"name": "Tênis", "attributes": [{"name": "Cor", "options": ["Preto"]}],
             "variants": [{"attributes": {"Cor": "Branco"}, "price": 199.90, "stock": 1}]}
            """).andExpect(status().isUnprocessableContent());

        perform(post("/api/products"), admin, """
            {"name": "Tênis", "attributes": [{"name": "Cor", "options": []}],
             "variants": [{"price": 199.90, "stock": 1}]}
            """).andExpect(status().isUnprocessableContent());
    }

    @Test
    void rejectsRepeatedAttributesOptionsAndCombinations() throws Exception {
        String admin = adminToken();

        perform(post("/api/products"), admin, """
            {"name": "Tênis", "attributes": [{"name": "Cor", "options": ["Preto"]}, {"name": "cor", "options": ["Azul"]}],
             "variants": [{"attributes": {"Cor": "Preto"}, "price": 199.90, "stock": 1}]}
            """).andExpect(status().isUnprocessableContent());

        perform(post("/api/products"), admin, """
            {"name": "Tênis", "attributes": [{"name": "Cor", "options": ["Preto", "PRETO"]}],
             "variants": [{"attributes": {"Cor": "Preto"}, "price": 199.90, "stock": 1}]}
            """).andExpect(status().isUnprocessableContent());

        perform(post("/api/products"), admin, """
            {"name": "Tênis", "attributes": [{"name": "Cor", "options": ["Preto"]}],
             "variants": [
               {"attributes": {"Cor": "Preto"}, "price": 199.90, "stock": 1},
               {"attributes": {"Cor": "preto"}, "price": 199.90, "stock": 1}
             ]}
            """).andExpect(status().isUnprocessableContent());
    }

    @Test
    void productWithoutAttributesHasASingleVariant() throws Exception {
        String admin = adminToken();

        perform(post("/api/products"), admin, """
            {"name": "Livro", "variants": [{"price": 49.90, "stock": 5}]}
            """)
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.attributes", hasSize(0)))
            .andExpect(jsonPath("$.variants[0].attributes").isEmpty());

        perform(post("/api/products"), admin, """
            {"name": "Livro 2", "variants": [{"price": 1, "stock": 1}, {"price": 1, "stock": 1}]}
            """).andExpect(status().isUnprocessableContent());
    }

    @Test
    void listsProductsWithPriceRangeAndSearch() throws Exception {
        String admin = adminToken();
        createTShirt(admin);
        perform(post("/api/products"), admin, """
            {"name": "Caneca 100%", "variants": [{"price": 30, "stock": 0}]}
            """).andExpect(status().isCreated());

        // A caneca é a mais nova, mas está sem estoque: vai para o fim.
        perform(get("/api/products"), null, null)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.total_items").value(2))
            .andExpect(jsonPath("$.items[0].min_price").value(59.90))
            .andExpect(jsonPath("$.items[0].max_price").value(64.90))
            .andExpect(jsonPath("$.items[0].total_stock").value(13))
            .andExpect(jsonPath("$.items[0].variant_count").value(3))
            .andExpect(jsonPath("$.items[1].name").value("Caneca 100%"))
            .andExpect(jsonPath("$.items[1].in_stock").value(false));

        perform(get("/api/products?search=camis"), null, null)
            .andExpect(jsonPath("$.total_items").value(1))
            .andExpect(jsonPath("$.items[0].name").value("Camiseta Básica"));

        // `%` na busca é literal, não curinga.
        perform(get("/api/products?search=100%"), null, null)
            .andExpect(jsonPath("$.total_items").value(1))
            .andExpect(jsonPath("$.items[0].name").value("Caneca 100%"));
    }

    @Test
    void everyVariantHasItsOwnOrderedGalleryAndTheListShowsTheCover() throws Exception {
        String admin = adminToken();
        String product = perform(post("/api/products"), admin, """
            {
              "name": "Caneca",
              "attributes": [{"name": "Cor", "options": ["Branca", "Preta"]}],
              "variants": [
                {"attributes": {"Cor": "Branca"}, "price": 30, "stock": 1},
                {"attributes": {"Cor": "Preta"}, "price": 30, "stock": 1,
                 "images": ["https://cdn.example.com/mug/black-1.webp", "https://cdn.example.com/mug/black-2.webp"]}
              ]
            }
            """)
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.variants[0].images", hasSize(0)))
            .andExpect(jsonPath("$.variants[1].images[*].url", contains(
                "https://cdn.example.com/mug/black-1.webp", "https://cdn.example.com/mug/black-2.webp"
            )))
            .andExpect(jsonPath("$.variants[1].images[0].id").isString())
            .andReturn().getResponse().getContentAsString();

        String productId = id(product, "$.id");
        String color = id(product, "$.attributes[0].id");
        String black = id(product, "$.attributes[0].options[1].id");
        String blackVariant = id(product, "$.variants[1].id");

        // Capa da vitrine: a primeira imagem da primeira variante que tem imagem.
        perform(get("/api/products"), null, null)
            .andExpect(jsonPath("$.items[0].image_url").value("https://cdn.example.com/mug/black-1.webp"));

        String update = """
            {"attributes": {"%s": "%s"}, "price": 30, "stock": 1%s}
            """;

        // Sem `images`, a galeria fica como está.
        perform(put("/api/products/" + productId + "/variants/" + blackVariant), admin, update.formatted(color, black, ""))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.images", hasSize(2)));

        // Com `images`, troca a galeria inteira (reordenando as mesmas URLs inclusive).
        perform(put("/api/products/" + productId + "/variants/" + blackVariant), admin, update.formatted(color, black,
            ", \"images\": [\"https://cdn.example.com/mug/black-2.webp\", \"https://cdn.example.com/mug/black-1.webp\"]"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.images[*].url", contains(
                "https://cdn.example.com/mug/black-2.webp", "https://cdn.example.com/mug/black-1.webp"
            )));

        perform(put("/api/products/" + productId + "/variants/" + blackVariant), admin, update.formatted(color, black, ", \"images\": []"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.images", hasSize(0)));

        perform(get("/api/products"), null, null).andExpect(jsonPath("$.items[0].image_url").value(nullValue()));

        // Só URL http(s).
        perform(put("/api/products/" + productId + "/variants/" + blackVariant), admin, update.formatted(color, black,
            ", \"images\": [\"javascript:alert(1)\"]"))
            .andExpect(status().isUnprocessableContent())
            .andExpect(jsonPath("$.errors['images[0]']").exists());
    }

    @Test
    void unknownOrMalformedIdsAre404() throws Exception {
        perform(get("/api/products/0190c0de-0000-7000-8000-000000000000"), null, null).andExpect(status().isNotFound());
        perform(get("/api/products/abc"), null, null).andExpect(status().isNotFound());
    }

    @Test
    void managesOptionsAndVariantsOfAnExistingProduct() throws Exception {
        String admin = adminToken();
        String product = createTShirt(admin);
        String productId = id(product, "$.id");
        String color = id(product, "$.attributes[0].id");
        String size = id(product, "$.attributes[1].id");
        String blue = id(product, "$.attributes[0].options[0].id");
        String sizeM = id(product, "$.attributes[1].options[0].id");
        String sizeG = id(product, "$.attributes[1].options[1].id");
        String firstVariant = id(product, "$.variants[0].id");

        String green = id(perform(post("/api/products/" + productId + "/attributes/" + color + "/options"), admin, """
            {"label": "Verde"}
            """)
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.label").value("Verde"))
            .andReturn().getResponse().getContentAsString(), "$.id");

        perform(post("/api/products/" + productId + "/attributes/" + color + "/options"), admin, """
            {"label": "verde"}
            """).andExpect(status().isConflict());

        String added = perform(post("/api/products/" + productId + "/variants"), admin, """
            {"attributes": {"%s": "%s", "%s": "%s"}, "price": 54.90, "stock": 7}
            """.formatted(color, green, size, sizeG))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.attributes['" + color + "']").value(green))
            .andReturn().getResponse().getContentAsString();

        // Mesma combinação.
        perform(post("/api/products/" + productId + "/variants"), admin, """
            {"attributes": {"%s": "%s", "%s": "%s"}, "price": 54.90, "stock": 7}
            """.formatted(color, green, size, sizeG)).andExpect(status().isConflict());

        // Opção de outro atributo.
        perform(post("/api/products/" + productId + "/variants"), admin, """
            {"attributes": {"%s": "%s", "%s": "%s"}, "price": 54.90, "stock": 7}
            """.formatted(color, sizeM, size, sizeG)).andExpect(status().isUnprocessableContent());

        // Faltando um atributo.
        perform(post("/api/products/" + productId + "/variants"), admin, """
            {"attributes": {"%s": "%s"}, "price": 54.90, "stock": 7}
            """.formatted(color, green)).andExpect(status().isUnprocessableContent());

        perform(put("/api/products/" + productId + "/variants/" + firstVariant), admin, """
            {"attributes": {"%s": "%s", "%s": "%s"}, "price": 49.90, "stock": 2}
            """.formatted(color, green, size, sizeM))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.attributes['" + color + "']").value(green))
            .andExpect(jsonPath("$.price").value(49.90))
            .andExpect(jsonPath("$.stock").value(2));

        perform(get("/api/products/" + productId), null, null)
            .andExpect(jsonPath("$.variants", hasSize(4)))
            .andExpect(jsonPath("$.attributes[0].options[*].label", contains("Azul", "Vermelho", "Verde")))
            .andExpect(jsonPath("$.variants[0].attributes['" + color + "']").value(green));

        perform(delete("/api/products/" + productId + "/variants/" + id(added, "$.id")), admin, null)
            .andExpect(status().isNoContent());

        perform(get("/api/products/" + productId), null, null).andExpect(jsonPath("$.variants", hasSize(3)));

        // Variante e atributo inexistentes no produto.
        perform(delete("/api/products/" + productId + "/variants/" + blue), admin, null).andExpect(status().isNotFound());
        perform(post("/api/products/" + productId + "/attributes/" + blue + "/options"), admin, """
            {"label": "X"}
            """).andExpect(status().isNotFound());
    }

    @Test
    void theLastVariantCannotBeDeleted() throws Exception {
        String admin = adminToken();
        String product = perform(post("/api/products"), admin, """
            {"name": "Livro", "variants": [{"price": 49.90, "stock": 5}]}
            """).andReturn().getResponse().getContentAsString();

        perform(delete("/api/products/" + id(product, "$.id") + "/variants/" + id(product, "$.variants[0].id")), admin, null)
            .andExpect(status().isUnprocessableContent());
    }

    @Test
    void updatesAndDeletesAProduct() throws Exception {
        String admin = adminToken();
        String id = id(createTShirt(admin), "$.id");

        perform(put("/api/products/" + id), admin, """
            {"name": "Camiseta Premium"}
            """)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("Camiseta Premium"))
            .andExpect(jsonPath("$.attributes", hasSize(2)))
            .andExpect(jsonPath("$.variants", hasSize(3)));

        perform(delete("/api/products/" + id), admin, null).andExpect(status().isNoContent());
        perform(get("/api/products/" + id), null, null).andExpect(status().isNotFound());
    }
}
