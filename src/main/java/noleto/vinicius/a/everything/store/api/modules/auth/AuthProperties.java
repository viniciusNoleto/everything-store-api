package noleto.vinicius.a.everything.store.api.modules.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Sessão: validade dos tokens e os cookies onde eles viajam.
 *
 * @param cookie nomes dos cookies e se exigem HTTPS ({@code secure=false} só em desenvolvimento local, por http)
 */
@ConfigurationProperties("app.auth")
public record AuthProperties(int accessTokenTtlSeconds, int refreshTokenTtlDays, Cookie cookie) {

    public record Cookie(String accessName, String refreshName, boolean secure) {
    }
}
