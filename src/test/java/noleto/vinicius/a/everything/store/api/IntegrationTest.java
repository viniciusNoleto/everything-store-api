package noleto.vinicius.a.everything.store.api;

import jakarta.servlet.http.Cookie;
import noleto.vinicius.a.everything.store.api.modules.user.commands.CreateAdminUser;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Base dos testes de API: sobe a aplicação inteira contra o Postgres de testes (`make test` aponta
 * DB_DATABASE para o banco _testing) e limpa as tabelas antes de cada teste.
 */
@SpringBootTest(properties = {"app.seed.admin.email=", "app.pix.reconcile-enabled=false", "app.inventory.expire-enabled=false", "app.pix.webhook-secret=" + IntegrationTest.WEBHOOK_SECRET})
@AutoConfigureMockMvc
public abstract class IntegrationTest {

    protected static final String PASSWORD = "secret-password";
    public static final String WEBHOOK_SECRET = "whsec_test_secret";
    protected static final String ACCESS_COOKIE = "es_access";
    protected static final String REFRESH_COOKIE = "es_refresh";

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected JdbcTemplate jdbc;

    @Autowired
    private CreateAdminUser createAdminUser;

    @BeforeEach
    void cleanDatabase() {
        jdbc.execute("TRUNCATE users, access_tokens, refresh_tokens, products, payment_webhook_events RESTART IDENTITY CASCADE");
    }

    /** `token`: access token enviado no cookie da sessão, como o navegador faz. */
    protected ResultActions perform(MockHttpServletRequestBuilder request, String token, String json) throws Exception {
        if (token != null) {
            request.cookie(new Cookie(ACCESS_COOKIE, token));
        }

        if (json != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json);
        }

        return mvc.perform(request);
    }

    /** Cadastra um usuário comum; a resposta traz os cookies da sessão. */
    protected MvcResult register(String email) throws Exception {
        return perform(post("/api/auth/register"), null, """
            {"name": "Cliente", "email": "%s", "password": "%s"}
            """.formatted(email, PASSWORD))
            .andExpect(status().isCreated())
            .andReturn();
    }

    /** Valor de um cookie gravado pela resposta (`null` se ela não o gravou). */
    protected static String cookie(MvcResult result, String name) {
        Cookie cookie = result.getResponse().getCookie(name);
        return cookie == null ? null : cookie.getValue();
    }

    protected String customerToken() throws Exception {
        return cookie(register("cliente@example.com"), ACCESS_COOKIE);
    }

    /** Cria um produto de variante única (sem atributos) e devolve o ID da variante. */
    protected String createSimpleProduct(String adminToken, String name, String price, int stock) throws Exception {
        String json = perform(post("/api/products"), adminToken, """
            {"name": "%s", "attributes": [], "variants": [{"attributes": {}, "price": %s, "stock": %d}]}
            """.formatted(name, price, stock))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();

        return com.jayway.jsonpath.JsonPath.read(json, "$.variants[0].id");
    }

    /** Estoque físico da variante (a coluna `stock`): só baixa quando o pagamento é confirmado. */
    protected int onHandStock(String variantId) {
        return jdbc.queryForObject("select stock from product_variants where id = ?::uuid", Integer.class, variantId);
    }

    /** Estoque disponível como a loja vê (`GET /api/products/{id}`): o físico menos as reservas ativas no prazo. */
    protected int availableStock(String variantId) throws Exception {
        String productId = jdbc.queryForObject("select product_id::text from product_variants where id = ?::uuid", String.class, variantId);
        String json = perform(get("/api/products/" + productId), null, null)
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();

        java.util.List<Integer> stock = com.jayway.jsonpath.JsonPath.read(json, "$.variants[?(@.id == '" + variantId + "')].stock");
        return stock.getFirst();
    }

    protected String adminToken() throws Exception {
        createAdminUser.handle("Admin", "admin@example.com", PASSWORD);

        MvcResult session = perform(post("/api/auth/login"), null, """
            {"email": "admin@example.com", "password": "%s"}
            """.formatted(PASSWORD))
            .andExpect(status().isOk())
            .andReturn();

        return cookie(session, ACCESS_COOKIE);
    }
}
