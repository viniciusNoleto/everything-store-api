package noleto.vinicius.a.everything.store.api.modules.product;

import com.jayway.jsonpath.JsonPath;
import noleto.vinicius.a.everything.store.api.IntegrationTest;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ProductDescriptionApiTest extends IntegrationTest {

    private static final String CHAIR = """
        {
          "name": "Cadeira Gamer",
          "attributes": [{"name": "Cor", "options": ["Preta", "Cinza"]}],
          "variants": [
            {"attributes": {"Cor": "Preta"}, "price": 1299.90, "stock": 4},
            {"attributes": {"Cor": "Cinza"}, "price": 1349.90, "stock": 2}
          ]
        }
        """;

    private static String description(String title, String variantIds) {
        return """
            {
              "title": "%s",
              "highlights": [{"title": "Conforto", "text": "Espuma de alta densidade."}],
              "sections": [
                {"title": null, "body": "Feita para **longas** sessões."},
                {"title": "Mecanismo", "body": "Reclina até 135°.\\n\\nBraços 4D."}
              ],
              "specifications": [{"title": "Dimensões", "items": [{"label": "Altura", "value": "132 cm"}]}],
              "package_contents": ["1 cadeira", "1 kit de montagem"],
              "warranty": "1 ano",
              "weight_grams": 29527,
              "variant_ids": %s
            }
            """.formatted(title, variantIds);
    }

    private static String read(String json, String path) {
        return JsonPath.read(json, path);
    }

    @Test
    void eachVariantPointsToItsDescriptionFetchedApart() throws Exception {
        String admin = adminToken();
        String product = perform(post("/api/products"), admin, CHAIR).andReturn().getResponse().getContentAsString();
        String productId = read(product, "$.id");
        String black = read(product, "$.variants[0].id");
        String grey = read(product, "$.variants[1].id");

        String created = perform(post("/api/products/" + productId + "/descriptions"), admin, description("Cadeira preta", "[\"%s\"]".formatted(black)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.title").value("Cadeira preta"))
            .andExpect(jsonPath("$.highlights[0].title").value("Conforto"))
            .andExpect(jsonPath("$.sections[0].title").value(nullValue()))
            .andExpect(jsonPath("$.sections[1].body").value("Reclina até 135°.\n\nBraços 4D."))
            .andExpect(jsonPath("$.specifications[0].items[0].value").value("132 cm"))
            .andExpect(jsonPath("$.package_contents", contains("1 cadeira", "1 kit de montagem")))
            .andExpect(jsonPath("$.warranty").value("1 ano"))
            .andExpect(jsonPath("$.weight_grams").value(29527))
            .andExpect(jsonPath("$.variant_ids", contains(black)))
            .andReturn().getResponse().getContentAsString();
        String descriptionId = read(created, "$.id");

        // O produto só leva o ID; o conteúdo sai no GET da descrição, que é público.
        perform(get("/api/products/" + productId), null, null)
            .andExpect(jsonPath("$.variants[0].description_id").value(descriptionId))
            .andExpect(jsonPath("$.variants[1].description_id").value(nullValue()))
            .andExpect(jsonPath("$.variants[0].highlights").doesNotExist());

        perform(get("/api/products/" + productId + "/descriptions/" + descriptionId), null, null)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.title").value("Cadeira preta"));

        // PUT com variant_ids troca quem usa; sem variant_ids mantém.
        perform(put("/api/products/" + productId + "/descriptions/" + descriptionId), admin, description("Cadeira", "[\"%s\"]".formatted(grey)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.variant_ids", contains(grey)));

        perform(put("/api/products/" + productId + "/descriptions/" + descriptionId), admin, description("Cadeira", "null"))
            .andExpect(jsonPath("$.variant_ids", contains(grey)));

        perform(get("/api/products/" + productId), null, null)
            .andExpect(jsonPath("$.variants[0].description_id").value(nullValue()))
            .andExpect(jsonPath("$.variants[1].description_id").value(descriptionId));

        perform(delete("/api/products/" + productId + "/descriptions/" + descriptionId), admin, null)
            .andExpect(status().isNoContent());

        perform(get("/api/products/" + productId), null, null)
            .andExpect(jsonPath("$.variants[*].description_id", hasSize(2)))
            .andExpect(jsonPath("$.variants[1].description_id").value(nullValue()));

        perform(get("/api/products/" + productId + "/descriptions/" + descriptionId), null, null)
            .andExpect(status().isNotFound());
    }

    @Test
    void aDescriptionOnlyServesVariantsOfItsOwnProduct() throws Exception {
        String admin = adminToken();
        String chair = perform(post("/api/products"), admin, CHAIR).andReturn().getResponse().getContentAsString();
        String other = perform(post("/api/products"), admin, CHAIR.replace("Cadeira Gamer", "Outra")).andReturn().getResponse().getContentAsString();
        String chairId = read(chair, "$.id");

        perform(post("/api/products/" + chairId + "/descriptions"), admin, description("Cadeira", "[\"%s\"]".formatted(read(other, "$.variants[0].id"))))
            .andExpect(status().isUnprocessableContent());

        String created = perform(post("/api/products/" + chairId + "/descriptions"), admin, description("Cadeira", "[]"))
            .andReturn().getResponse().getContentAsString();

        perform(get("/api/products/" + read(other, "$.id") + "/descriptions/" + read(created, "$.id")), null, null)
            .andExpect(status().isNotFound());
    }

    @Test
    void onlyAdminsWriteAndTheContentIsValidated() throws Exception {
        String admin = adminToken();
        String productId = read(perform(post("/api/products"), admin, CHAIR).andReturn().getResponse().getContentAsString(), "$.id");
        String path = "/api/products/" + productId + "/descriptions";

        perform(post(path), null, description("Cadeira", "[]")).andExpect(status().isUnauthorized());
        perform(post(path), customerToken(), description("Cadeira", "[]")).andExpect(status().isForbidden());

        perform(post(path), admin, """
            {"title": " ", "specifications": [{"title": "Dimensões", "items": []}], "weight_grams": 0}
            """)
            .andExpect(status().isUnprocessableContent())
            .andExpect(jsonPath("$.errors.title").exists())
            .andExpect(jsonPath("$.errors.weightGrams").exists());
    }
}
