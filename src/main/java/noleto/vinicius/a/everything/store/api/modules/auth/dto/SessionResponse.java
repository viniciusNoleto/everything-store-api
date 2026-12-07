package noleto.vinicius.a.everything.store.api.modules.auth.dto;

import noleto.vinicius.a.everything.store.api.modules.user.User;
import noleto.vinicius.a.everything.store.api.modules.user.dto.UserResponse;

import java.time.Duration;
import java.time.Instant;

/**
 * Sessão emitida no cadastro, login, refresh e troca de senha. Os tokens são opacos;
 * `expires_in`/`refresh_expires_in` são os segundos até cada um expirar (o cliente renova antes).
 */
public record SessionResponse(
    UserResponse user,
    String accessToken,
    String refreshToken,
    long expiresIn,
    long refreshExpiresIn
) {

    public static SessionResponse of(User user, IssuedToken accessToken, IssuedToken refreshToken) {
        return new SessionResponse(
            UserResponse.from(user),
            accessToken.token(),
            refreshToken.token(),
            secondsUntil(accessToken.expiresAt()),
            secondsUntil(refreshToken.expiresAt())
        );
    }

    private static long secondsUntil(Instant instant) {
        return Math.max(0, Duration.between(Instant.now(), instant).toSeconds());
    }
}
