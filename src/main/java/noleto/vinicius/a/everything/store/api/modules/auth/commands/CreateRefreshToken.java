package noleto.vinicius.a.everything.store.api.modules.auth.commands;

import noleto.vinicius.a.everything.store.api.modules.auth.AuthProperties;
import noleto.vinicius.a.everything.store.api.modules.auth.RefreshToken;
import noleto.vinicius.a.everything.store.api.modules.auth.RefreshTokenRepository;
import noleto.vinicius.a.everything.store.api.modules.auth.dto.IssuedToken;
import noleto.vinicius.a.everything.store.api.common.security.Tokens;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Emite um refresh token. Sem {@code familyId} abre uma família nova (login/cadastro); na rotação,
 * mantém a família do token anterior.
 */
@Component
@RequiredArgsConstructor
public class CreateRefreshToken {

    private final RefreshTokenRepository refreshTokens;
    private final AuthProperties properties;

    @Transactional(propagation = Propagation.MANDATORY)
    public IssuedToken handle(Long userId, UUID familyId) {
        String token = Tokens.generate();
        Instant expiresAt = Instant.now().plus(Duration.ofDays(properties.refreshTokenTtlDays()));
        UUID family = familyId != null ? familyId : UUID.randomUUID();

        refreshTokens.save(new RefreshToken(userId, Tokens.hash(token), family, expiresAt));

        return new IssuedToken(token, expiresAt, family);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public IssuedToken handle(Long userId) {
        return handle(userId, null);
    }
}
