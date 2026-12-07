package noleto.vinicius.a.everything.store.api.modules.auth.queries;

import noleto.vinicius.a.everything.store.api.modules.auth.AccessToken;
import noleto.vinicius.a.everything.store.api.modules.auth.AccessTokenRepository;
import noleto.vinicius.a.everything.store.api.common.security.AuthUser;
import noleto.vinicius.a.everything.store.api.common.security.Tokens;
import noleto.vinicius.a.everything.store.api.modules.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;

/**
 * Resolve o dono de um access token válido (existe e não venceu).
 */
@Component
@RequiredArgsConstructor
public class FindUserByAccessToken {

    private final AccessTokenRepository accessTokens;
    private final UserRepository users;

    @Transactional(readOnly = true)
    public Optional<AuthUser> handle(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }

        return accessTokens.findByTokenHash(Tokens.hash(token))
            .filter(accessToken -> accessToken.getExpiresAt().isAfter(Instant.now()))
            .map(AccessToken::getUserId)
            .flatMap(users::findById)
            .map(user -> new AuthUser(user.getId(), user.getEmail(), user.isAdmin()));
    }
}
