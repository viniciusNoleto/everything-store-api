package noleto.vinicius.a.everything.store.api.modules.auth;

import com.jayway.jsonpath.JsonPath;
import noleto.vinicius.a.everything.store.api.IntegrationTest;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthApiTest extends IntegrationTest {

    @Test
    void registerReturnsASessionForACommonUser() throws Exception {
        perform(post("/api/auth/register"), null, """
            {"name": "Maria", "email": "Maria@Example.com", "password": "%s"}
            """.formatted(PASSWORD))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.user.email").value("maria@example.com"))
            .andExpect(jsonPath("$.user.is_admin").value(false))
            .andExpect(jsonPath("$.user.password").doesNotExist())
            .andExpect(jsonPath("$.access_token").isString())
            .andExpect(jsonPath("$.refresh_token").isString())
            .andExpect(jsonPath("$.expires_in").value(greaterThan(0)));
    }

    @Test
    void registerRejectsATakenEmailIgnoringCase() throws Exception {
        register("maria@example.com");

        perform(post("/api/auth/register"), null, """
            {"name": "Outra", "email": "MARIA@example.com", "password": "%s"}
            """.formatted(PASSWORD))
            .andExpect(status().isConflict());
    }

    @Test
    void registerValidatesTheBody() throws Exception {
        perform(post("/api/auth/register"), null, """
            {"name": "", "email": "invalido", "password": "123"}
            """)
            .andExpect(status().isUnprocessableContent())
            .andExpect(jsonPath("$.errors.name").exists())
            .andExpect(jsonPath("$.errors.email").exists())
            .andExpect(jsonPath("$.errors.password").exists());
    }

    @Test
    void loginGivesTheSameAnswerForUnknownEmailAndWrongPassword() throws Exception {
        register("maria@example.com");

        String wrongPassword = perform(post("/api/auth/login"), null, """
            {"email": "maria@example.com", "password": "errada-errada"}
            """).andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();

        String unknownEmail = perform(post("/api/auth/login"), null, """
            {"email": "ninguem@example.com", "password": "errada-errada"}
            """).andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();

        org.junit.jupiter.api.Assertions.assertEquals(wrongPassword, unknownEmail);
    }

    @Test
    void meRequiresAValidBearerToken() throws Exception {
        String token = customerToken();

        perform(get("/api/auth/me"), token, null)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value("cliente@example.com"));

        perform(get("/api/auth/me"), null, null).andExpect(status().isUnauthorized());
        perform(get("/api/auth/me"), "token-invalido", null).andExpect(status().isUnauthorized());
    }

    @Test
    void refreshRotatesTheRefreshToken() throws Exception {
        String session = register("maria@example.com");
        String refreshToken = JsonPath.read(session, "$.refresh_token");

        String refreshed = perform(post("/api/auth/token/refresh"), null, """
            {"refresh_token": "%s"}
            """.formatted(refreshToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.refresh_token").value(not(refreshToken)))
            .andReturn().getResponse().getContentAsString();

        perform(get("/api/auth/me"), JsonPath.read(refreshed, "$.access_token"), null).andExpect(status().isOk());
    }

    @Test
    void reusingARotatedRefreshTokenRevokesTheWholeFamily() throws Exception {
        String session = register("maria@example.com");
        String original = JsonPath.read(session, "$.refresh_token");

        String refreshed = perform(post("/api/auth/token/refresh"), null, """
            {"refresh_token": "%s"}
            """.formatted(original)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        String newRefresh = JsonPath.read(refreshed, "$.refresh_token");
        String newAccess = JsonPath.read(refreshed, "$.access_token");

        // Cópia antiga reapresentada: sinal de roubo.
        perform(post("/api/auth/token/refresh"), null, """
            {"refresh_token": "%s"}
            """.formatted(original)).andExpect(status().isUnauthorized());

        // A família inteira caiu: o refresh legítimo e o access emitido com ele.
        perform(post("/api/auth/token/refresh"), null, """
            {"refresh_token": "%s"}
            """.formatted(newRefresh)).andExpect(status().isUnauthorized());
        perform(get("/api/auth/me"), newAccess, null).andExpect(status().isUnauthorized());
    }

    @Test
    void logoutRevokesBothTokens() throws Exception {
        String session = register("maria@example.com");
        String access = JsonPath.read(session, "$.access_token");
        String refresh = JsonPath.read(session, "$.refresh_token");

        perform(post("/api/auth/logout"), access, """
            {"refresh_token": "%s"}
            """.formatted(refresh)).andExpect(status().isNoContent());

        perform(get("/api/auth/me"), access, null).andExpect(status().isUnauthorized());
        perform(post("/api/auth/token/refresh"), null, """
            {"refresh_token": "%s"}
            """.formatted(refresh)).andExpect(status().isUnauthorized());
    }

    @Test
    void changingThePasswordEndsOtherSessionsAndReturnsANewOne() throws Exception {
        String first = JsonPath.read(register("maria@example.com"), "$.access_token");

        String second = JsonPath.read(perform(post("/api/auth/login"), null, """
            {"email": "maria@example.com", "password": "%s"}
            """.formatted(PASSWORD)).andReturn().getResponse().getContentAsString(), "$.access_token");

        perform(put("/api/auth/password"), first, """
            {"current_password": "errada-errada", "password": "nova-senha-123"}
            """).andExpect(status().isUnprocessableContent());

        String changed = perform(put("/api/auth/password"), first, """
            {"current_password": "%s", "password": "nova-senha-123"}
            """.formatted(PASSWORD)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        perform(get("/api/auth/me"), first, null).andExpect(status().isUnauthorized());
        perform(get("/api/auth/me"), second, null).andExpect(status().isUnauthorized());
        perform(get("/api/auth/me"), JsonPath.read(changed, "$.access_token"), null).andExpect(status().isOk());

        perform(post("/api/auth/login"), null, """
            {"email": "maria@example.com", "password": "nova-senha-123"}
            """).andExpect(status().isOk());
    }
}
