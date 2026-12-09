package noleto.vinicius.a.everything.store.api.modules.auth;

import jakarta.servlet.http.Cookie;
import noleto.vinicius.a.everything.store.api.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthApiTest extends IntegrationTest {

    @Test
    void registerSetsTheSessionCookiesAndReturnsOnlyTheUser() throws Exception {
        MvcResult result = perform(post("/api/auth/register"), null, """
            {"name": "Maria", "email": "Maria@Example.com", "password": "%s"}
            """.formatted(PASSWORD))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.email").value("maria@example.com"))
            .andExpect(jsonPath("$.is_admin").value(false))
            .andExpect(jsonPath("$.password").doesNotExist())
            .andExpect(jsonPath("$.access_token").doesNotExist())
            .andExpect(jsonPath("$.refresh_token").doesNotExist())
            .andReturn();

        List<String> setCookies = result.getResponse().getHeaders(HttpHeaders.SET_COOKIE);
        org.hamcrest.MatcherAssert.assertThat(setCookies, hasItem(allOf(
            containsString(ACCESS_COOKIE + "="), containsString("HttpOnly"), containsString("SameSite=Lax"), containsString("Path=/"))));
        org.hamcrest.MatcherAssert.assertThat(setCookies, hasItem(allOf(containsString(REFRESH_COOKIE + "="), containsString("HttpOnly"))));
        assertNotNull(cookie(result, ACCESS_COOKIE));
        assertNotNull(cookie(result, REFRESH_COOKIE));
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
            """).andExpect(status().isUnauthorized())
            .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE))
            .andReturn().getResponse().getContentAsString();

        String unknownEmail = perform(post("/api/auth/login"), null, """
            {"email": "ninguem@example.com", "password": "errada-errada"}
            """).andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();

        assertEquals(wrongPassword, unknownEmail);
    }

    @Test
    void meRequiresAValidAccessCookie() throws Exception {
        String token = customerToken();

        perform(get("/api/auth/me"), token, null)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value("cliente@example.com"));

        perform(get("/api/auth/me"), null, null).andExpect(status().isUnauthorized());
        perform(get("/api/auth/me"), "token-invalido", null).andExpect(status().isUnauthorized());
        // O header Authorization não é mais aceito: a sessão é só por cookie.
        mvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token)).andExpect(status().isUnauthorized());
    }

    @Test
    void refreshRotatesTheRefreshCookie() throws Exception {
        String refreshToken = cookie(register("maria@example.com"), REFRESH_COOKIE);

        MvcResult refreshed = refresh(refreshToken)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value("maria@example.com"))
            .andReturn();

        assertNotEquals(refreshToken, cookie(refreshed, REFRESH_COOKIE));
        perform(get("/api/auth/me"), cookie(refreshed, ACCESS_COOKIE), null).andExpect(status().isOk());
    }

    @Test
    void refreshWithoutCookieClearsTheSession() throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/token/refresh")).andExpect(status().isUnauthorized()).andReturn();

        org.hamcrest.MatcherAssert.assertThat(result.getResponse().getHeaders(HttpHeaders.SET_COOKIE),
            hasItem(allOf(containsString(ACCESS_COOKIE + "="), containsString("Max-Age=0"))));
    }

    @Test
    void reusingARotatedRefreshTokenRevokesTheWholeFamily() throws Exception {
        String original = cookie(register("maria@example.com"), REFRESH_COOKIE);

        MvcResult refreshed = refresh(original).andExpect(status().isOk()).andReturn();
        String newRefresh = cookie(refreshed, REFRESH_COOKIE);
        String newAccess = cookie(refreshed, ACCESS_COOKIE);

        // Cópia antiga reapresentada: sinal de roubo.
        refresh(original).andExpect(status().isUnauthorized());

        // A família inteira caiu: o refresh legítimo e o access emitido com ele.
        refresh(newRefresh).andExpect(status().isUnauthorized());
        perform(get("/api/auth/me"), newAccess, null).andExpect(status().isUnauthorized());
    }

    @Test
    void logoutRevokesBothTokensAndClearsTheCookies() throws Exception {
        MvcResult session = register("maria@example.com");
        String access = cookie(session, ACCESS_COOKIE);
        String refresh = cookie(session, REFRESH_COOKIE);

        MvcResult result = mvc.perform(post("/api/auth/logout").cookie(new Cookie(ACCESS_COOKIE, access), new Cookie(REFRESH_COOKIE, refresh)))
            .andExpect(status().isNoContent())
            .andReturn();

        org.hamcrest.MatcherAssert.assertThat(result.getResponse().getHeaders(HttpHeaders.SET_COOKIE),
            hasItem(allOf(containsString(REFRESH_COOKIE + "="), containsString("Max-Age=0"))));
        perform(get("/api/auth/me"), access, null).andExpect(status().isUnauthorized());
        refresh(refresh).andExpect(status().isUnauthorized());
    }

    @Test
    void changingThePasswordEndsOtherSessionsAndSetsANewOne() throws Exception {
        String first = cookie(register("maria@example.com"), ACCESS_COOKIE);

        String second = cookie(perform(post("/api/auth/login"), null, """
            {"email": "maria@example.com", "password": "%s"}
            """.formatted(PASSWORD)).andReturn(), ACCESS_COOKIE);

        perform(put("/api/auth/password"), first, """
            {"current_password": "errada-errada", "password": "nova-senha-123"}
            """).andExpect(status().isUnprocessableContent());

        MvcResult changed = perform(put("/api/auth/password"), first, """
            {"current_password": "%s", "password": "nova-senha-123"}
            """.formatted(PASSWORD))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value("maria@example.com"))
            .andReturn();

        perform(get("/api/auth/me"), first, null).andExpect(status().isUnauthorized());
        perform(get("/api/auth/me"), second, null).andExpect(status().isUnauthorized());
        perform(get("/api/auth/me"), cookie(changed, ACCESS_COOKIE), null).andExpect(status().isOk());

        perform(post("/api/auth/login"), null, """
            {"email": "maria@example.com", "password": "nova-senha-123"}
            """).andExpect(status().isOk());
    }

    private ResultActions refresh(String refreshToken) throws Exception {
        return mvc.perform(post("/api/auth/token/refresh").cookie(new Cookie(REFRESH_COOKIE, refreshToken)));
    }

    @Test
    void customerUpdatesTheProfileButNotTheEmail() throws Exception {
        String token = customerToken();

        perform(put("/api/auth/me"), token, """
            {"name": "  Maria Souza ", "phone": "(11) 98765-4321", "document": "529.982.247-25", "email": "outro@example.com"}
            """)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("Maria Souza"))
            .andExpect(jsonPath("$.phone").value("11987654321"))
            .andExpect(jsonPath("$.document").value("52998224725"))
            .andExpect(jsonPath("$.email").value("cliente@example.com"));

        // Vazio apaga os opcionais.
        perform(put("/api/auth/me"), token, """
            {"name": "Maria", "phone": "", "document": null}
            """)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.phone").doesNotExist())
            .andExpect(jsonPath("$.document").doesNotExist());
    }

    @Test
    void profileValidatesPhoneAndCpf() throws Exception {
        String token = customerToken();

        perform(put("/api/auth/me"), token, """
            {"name": "", "phone": null, "document": null}
            """)
            .andExpect(status().isUnprocessableContent())
            .andExpect(jsonPath("$.errors.name").exists());

        perform(put("/api/auth/me"), token, """
            {"name": "Maria", "phone": "1234"}
            """)
            .andExpect(status().isUnprocessableContent())
            .andExpect(jsonPath("$.errors.phone").exists());

        perform(put("/api/auth/me"), token, """
            {"name": "Maria", "document": "111.111.111-11"}
            """)
            .andExpect(status().isUnprocessableContent())
            .andExpect(jsonPath("$.errors.document").value("CPF inválido"));

        perform(put("/api/auth/me"), null, """
            {"name": "Maria"}
            """)
            .andExpect(status().isUnauthorized());
    }
}
