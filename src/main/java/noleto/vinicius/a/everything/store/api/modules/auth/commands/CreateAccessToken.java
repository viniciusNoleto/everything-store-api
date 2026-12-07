package noleto.vinicius.a.everything.store.api.modules.auth.commands;

import noleto.vinicius.a.everything.store.api.modules.auth.AccessToken;
import noleto.vinicius.a.everything.store.api.modules.auth.AccessTokenRepository;
import noleto.vinicius.a.everything.store.api.modules.auth.AuthProperties;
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
 * Emite um access token. Roda sempre dentro da transação de quem emite a sessão (MANDATORY):
 * access e refresh nascem juntos ou não nascem.
 */
@Component
@RequiredArgsConstructor
public class CreateAccessToken {

    private final AccessTokenRepository accessTokens;
    private final AuthProperties properties;

    /**
     * @param familyId família do refresh token emitido junto (a detecção de reuso derruba os dois)
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public IssuedToken handle(Long userId, UUID familyId) {
        String token = Tokens.generate();
        Instant expiresAt = Instant.now().plus(Duration.ofMinutes(properties.accessTokenTtlMinutes()));

        accessTokens.save(new AccessToken(userId, Tokens.hash(token), familyId, expiresAt));

        return new IssuedToken(token, expiresAt, familyId);
    }
}
