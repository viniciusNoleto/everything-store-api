package noleto.vinicius.a.everything.store.api.modules.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app.auth")
public record AuthProperties(int accessTokenTtlMinutes, int refreshTokenTtlDays) {
}
