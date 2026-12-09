package noleto.vinicius.a.everything.store.api.modules.auth.dto;

import noleto.vinicius.a.everything.store.api.modules.user.User;
import noleto.vinicius.a.everything.store.api.modules.user.dto.UserResponse;

import java.time.Duration;
import java.time.Instant;

/**
 * Sessão emitida no cadastro, login, refresh e troca de senha. Não sai no corpo da resposta: o controller grava os
 * tokens em cookies httpOnly (`SessionCookies`) e responde só o `user`. `accessTtl`/`refreshTtl` são os segundos até
 * cada token expirar (viram o Max-Age de cada cookie).
 */
public record IssuedSession(
    UserResponse user,
    String accessToken,
    String refreshToken,
    long accessTtl,
    long refreshTtl
) {

    public static IssuedSession of(User user, IssuedToken accessToken, IssuedToken refreshToken) {
        return new IssuedSession(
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
