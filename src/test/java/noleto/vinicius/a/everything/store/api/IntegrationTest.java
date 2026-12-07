package noleto.vinicius.a.everything.store.api;

import com.jayway.jsonpath.JsonPath;
import noleto.vinicius.a.everything.store.api.modules.user.commands.CreateAdminUser;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Base dos testes de API: sobe a aplicação inteira contra o Postgres de testes (`make test` aponta
 * DB_DATABASE para o banco _testing) e limpa as tabelas antes de cada teste.
 */
@SpringBootTest(properties = "app.seed.admin.email=")
@AutoConfigureMockMvc
public abstract class IntegrationTest {

    protected static final String PASSWORD = "secret-password";

    @Autowired
    protected MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private CreateAdminUser createAdminUser;

    @BeforeEach
    void cleanDatabase() {
        jdbc.execute("TRUNCATE users, access_tokens, refresh_tokens, products RESTART IDENTITY CASCADE");
    }

    protected ResultActions perform(MockHttpServletRequestBuilder request, String token, String json) throws Exception {
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }

        if (json != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json);
        }

        return mvc.perform(request);
    }

    /** Cadastra um usuário comum e devolve o corpo da sessão. */
    protected String register(String email) throws Exception {
        return perform(post("/api/auth/register"), null, """
            {"name": "Cliente", "email": "%s", "password": "%s"}
            """.formatted(email, PASSWORD))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
    }

    protected String customerToken() throws Exception {
        return JsonPath.read(register("cliente@example.com"), "$.access_token");
    }

    protected String adminToken() throws Exception {
        createAdminUser.handle("Admin", "admin@example.com", PASSWORD);

        String session = perform(post("/api/auth/login"), null, """
            {"email": "admin@example.com", "password": "%s"}
            """.formatted(PASSWORD))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();

        return JsonPath.read(session, "$.access_token");
    }
}
