package noleto.vinicius.a.everything.store.api.modules.cart;

import noleto.vinicius.a.everything.store.api.IntegrationTest;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CartApiTest extends IntegrationTest {

    @Test
    void customerAddsUpdatesAndRemovesItems() throws Exception {
        String variant = createSimpleProduct(adminToken(), "Caneca", "19.90", 5);
        String customer = customerToken();

        perform(post("/api/cart/items"), customer, """
            {"variant_id": "%s", "quantity": 2}
            """.formatted(variant))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items", hasSize(1)))
            .andExpect(jsonPath("$.items[0].product_name").value("Caneca"))
            .andExpect(jsonPath("$.items[0].variant_label").value(""))
            .andExpect(jsonPath("$.item_count").value(2))
            .andExpect(jsonPath("$.subtotal").value(39.8));

        // Adicionar de novo soma.
        perform(post("/api/cart/items"), customer, """
            {"variant_id": "%s"}
            """.formatted(variant))
            .andExpect(jsonPath("$.items[0].quantity").value(3));

        perform(put("/api/cart/items/" + variant), customer, """
            {"quantity": 1}
            """)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].quantity").value(1))
            .andExpect(jsonPath("$.items[0].line_total").value(19.9));

        perform(delete("/api/cart/items/" + variant), customer, null)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items", hasSize(0)))
            .andExpect(jsonPath("$.item_count").value(0));
    }

    @Test
    void cartRespectsTheStock() throws Exception {
        String admin = adminToken();
        String mug = createSimpleProduct(admin, "Caneca", "19.90", 2);
        String soldOut = createSimpleProduct(admin, "Luminária", "99.00", 0);
        String customer = customerToken();

        perform(post("/api/cart/items"), customer, """
            {"variant_id": "%s", "quantity": 3}
            """.formatted(mug))
            .andExpect(status().isUnprocessableContent())
            .andExpect(jsonPath("$.message").value("Só há 2 unidades disponíveis desta opção."));

        perform(post("/api/cart/items"), customer, """
            {"variant_id": "%s"}
            """.formatted(soldOut))
            .andExpect(status().isUnprocessableContent())
            .andExpect(jsonPath("$.message").value("Esta opção está esgotada."));

        perform(post("/api/cart/items"), customer, """
            {"variant_id": "0190a8d8-0000-7000-8000-000000000000"}
            """)
            .andExpect(status().isNotFound());
    }

    @Test
    void cartIsPerUserAndRequiresASession() throws Exception {
        String variant = createSimpleProduct(adminToken(), "Caneca", "19.90", 5);
        String customer = customerToken();
        String other = cookie(register("outra@example.com"), ACCESS_COOKIE);

        perform(post("/api/cart/items"), customer, """
            {"variant_id": "%s"}
            """.formatted(variant));

        perform(get("/api/cart"), other, null).andExpect(jsonPath("$.items", hasSize(0)));
        perform(get("/api/cart"), null, null).andExpect(status().isUnauthorized());
    }
}
