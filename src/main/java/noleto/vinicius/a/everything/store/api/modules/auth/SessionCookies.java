package noleto.vinicius.a.everything.store.api.modules.auth;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import noleto.vinicius.a.everything.store.api.modules.auth.dto.IssuedSession;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * A sessão viaja só em cookies httpOnly: a API grava os dois tokens no login, cadastro, refresh e troca de senha, e os
 * apaga no logout. O JavaScript da página nunca vê um token. O front (Nuxt) repassa o header `Cookie` do navegador e
 * devolve o `Set-Cookie` daqui como veio: sem `Domain`, o cookie fica no host da loja.
 *
 * SameSite=Lax: um POST vindo de outro site não leva os cookies (proteção de CSRF).
 */
@Component
@RequiredArgsConstructor
public class SessionCookies {

    private final AuthProperties properties;

    public String accessToken(HttpServletRequest request) {
        return read(request, properties.cookie().accessName());
    }

    public String refreshToken(HttpServletRequest request) {
        return read(request, properties.cookie().refreshName());
    }

    /** Cada cookie vence junto com o seu token. */
    public void write(HttpServletResponse response, IssuedSession session) {
        add(response, properties.cookie().accessName(), session.accessToken(), Duration.ofSeconds(session.accessTtl()));
        add(response, properties.cookie().refreshName(), session.refreshToken(), Duration.ofSeconds(session.refreshTtl()));
    }

    public void clear(HttpServletResponse response) {
        add(response, properties.cookie().accessName(), "", Duration.ZERO);
        add(response, properties.cookie().refreshName(), "", Duration.ZERO);
    }

    private void add(HttpServletResponse response, String name, String value, Duration maxAge) {
        ResponseCookie cookie = ResponseCookie.from(name, value)
            .httpOnly(true)
            .secure(properties.cookie().secure())
            .sameSite("Lax")
            .path("/")
            .maxAge(maxAge)
            .build();

        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private static String read(HttpServletRequest request, String name) {
        Cookie[] cookies = request.getCookies();

        if (cookies == null) {
            return null;
        }

        for (Cookie cookie : cookies) {
            if (name.equals(cookie.getName()) && cookie.getValue() != null && !cookie.getValue().isBlank()) {
                return cookie.getValue();
            }
        }

        return null;
    }
}
