package noleto.vinicius.a.everything.store.api.modules.favorite;

import com.jayway.jsonpath.JsonPath;
import noleto.vinicius.a.everything.store.api.IntegrationTest;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class FavoriteApiTest extends IntegrationTest {

    private String createProduct(String adminToken, String name) throws Exception {
        return createProduct(adminToken, name, 2);
    }

    private String createProduct(String adminToken, String name, int stock) throws Exception {
        String json = perform(post("/api/products"), adminToken, """
            {"name": "%s", "attributes": [], "variants": [{"attributes": {}, "price": 10, "stock": %d}]}
            """.formatted(name, stock))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();

        return JsonPath.read(json, "$.id");
    }

    @Test
    void customerFavoritesAndUnfavoritesProducts() throws Exception {
        String admin = adminToken();
        String mug = createProduct(admin, "Caneca");
        String lamp = createProduct(admin, "Luminária");
        String customer = customerToken();

        perform(put("/api/favorites/" + mug), customer, null).andExpect(status().isNoContent());
        perform(put("/api/favorites/" + lamp), customer, null).andExpect(status().isNoContent());
        // Favoritar de novo não duplica.
        perform(put("/api/favorites/" + mug), customer, null).andExpect(status().isNoContent());

        perform(get("/api/favorites/ids"), customer, null)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(2)));

        perform(get("/api/favorites"), customer, null)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.total_items").value(2))
            .andExpect(jsonPath("$.items[*].name", contains("Luminária", "Caneca")))
            .andExpect(jsonPath("$.items[0].min_price").value(10.0))
            .andExpect(jsonPath("$.items[0].in_stock").value(true));

        perform(delete("/api/favorites/" + mug), customer, null).andExpect(status().isNoContent());
        // Remover de novo não é erro.
        perform(delete("/api/favorites/" + mug), customer, null).andExpect(status().isNoContent());

        perform(get("/api/favorites/ids"), customer, null)
            .andExpect(jsonPath("$", contains(lamp)));
    }

    @Test
    void favoritesArePerUser() throws Exception {
        String mug = createProduct(adminToken(), "Caneca");
        String customer = customerToken();
        String other = cookie(register("outra@example.com"), ACCESS_COOKIE);

        perform(put("/api/favorites/" + mug), customer, null).andExpect(status().isNoContent());

        perform(get("/api/favorites/ids"), other, null).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void favoritingAMissingProductIs404() throws Exception {
        perform(put("/api/favorites/0190a8d8-0000-7000-8000-000000000000"), customerToken(), null)
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.message").value("Produto não encontrado."));
    }

    @Test
    void favoritesRequireASession() throws Exception {
        perform(get("/api/favorites"), null, null).andExpect(status().isUnauthorized());
        perform(get("/api/favorites/ids"), null, null).andExpect(status().isUnauthorized());
        perform(put("/api/favorites/0190a8d8-0000-7000-8000-000000000000"), null, null).andExpect(status().isUnauthorized());
    }

    @Test
    void favoritesWithoutStockComeLast() throws Exception {
        String admin = adminToken();
        String mug = createProduct(admin, "Caneca", 2);
        String lamp = createProduct(admin, "Luminária", 0);
        String customer = customerToken();

        perform(put("/api/favorites/" + mug), customer, null).andExpect(status().isNoContent());
        perform(put("/api/favorites/" + lamp), customer, null).andExpect(status().isNoContent());

        // A luminária é o favorito mais recente, mas está sem estoque.
        perform(get("/api/favorites"), customer, null)
            .andExpect(jsonPath("$.items[*].name", contains("Caneca", "Luminária")));
    }

    @Test
    void deletingAProductRemovesItFromFavorites() throws Exception {
        String admin = adminToken();
        String mug = createProduct(admin, "Caneca");
        String customer = customerToken();

        perform(put("/api/favorites/" + mug), customer, null).andExpect(status().isNoContent());
        perform(delete("/api/products/" + mug), admin, null).andExpect(status().isNoContent());

        perform(get("/api/favorites"), customer, null).andExpect(jsonPath("$.total_items").value(0));
    }
}
