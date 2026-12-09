package noleto.vinicius.a.everything.store.api.common.config;

import noleto.vinicius.a.everything.store.api.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.TestPropertySource;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** A loja chama a API direto do navegador, com cookies: só as origens configuradas e com credenciais. */
@TestPropertySource(properties = "app.cors.allowed-origins=http://localhost:3000")
class CorsApiTest extends IntegrationTest {

    @Test
    void allowsTheStoreOriginWithCredentials() throws Exception {
        perform(options("/api/favorites/ids")
            .header(HttpHeaders.ORIGIN, "http://localhost:3000")
            .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "PUT"), null, null)
            .andExpect(status().isOk())
            .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:3000"))
            .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true"));

        // Também na resposta de erro (401): o navegador precisa ler o status para renovar a sessão.
        perform(get("/api/favorites/ids").header(HttpHeaders.ORIGIN, "http://localhost:3000"), null, null)
            .andExpect(status().isUnauthorized())
            .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:3000"));
    }

    @Test
    void rejectsOtherOrigins() throws Exception {
        perform(options("/api/products")
            .header(HttpHeaders.ORIGIN, "https://evil.example")
            .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"), null, null)
            .andExpect(status().isForbidden())
            .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }
}
