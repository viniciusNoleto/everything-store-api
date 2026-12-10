package noleto.vinicius.a.everything.store.api.modules.auth.commands;

import noleto.vinicius.a.everything.store.api.common.security.Tokens;
import noleto.vinicius.a.everything.store.api.modules.auth.AccessToken;
import noleto.vinicius.a.everything.store.api.modules.auth.AccessTokenRepository;
import noleto.vinicius.a.everything.store.api.modules.auth.AuthProperties;
import noleto.vinicius.a.everything.store.api.modules.auth.RefreshToken;
import noleto.vinicius.a.everything.store.api.modules.auth.RefreshTokenRepository;
import noleto.vinicius.a.everything.store.api.modules.auth.dto.IssuedSession;
import noleto.vinicius.a.everything.store.api.modules.auth.dto.IssuedToken;
import noleto.vinicius.a.everything.store.api.modules.user.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Emite um par refresh + access na mesma família. Roda sempre dentro da transação de quem emite a sessão (MANDATORY):
 * os dois nascem juntos ou não nascem. Sem {@code familyId} abre uma família nova (login/cadastro/troca de senha); na
 * rotação mantém a do token anterior, e a detecção de reuso derruba os dois.
 */
@Component
@RequiredArgsConstructor
public class IssueSession {

    private final AccessTokenRepository accessTokens;
    private final RefreshTokenRepository refreshTokens;
    private final AuthProperties properties;

    @Transactional(propagation = Propagation.MANDATORY)
    public IssuedSession handle(User user, UUID familyId) {
        UUID family = familyId != null ? familyId : UUID.randomUUID();

        String refresh = Tokens.generate();
        Instant refreshExpiresAt = Instant.now().plus(Duration.ofDays(properties.refreshTokenTtlDays()));
        refreshTokens.save(new RefreshToken(user.getId(), Tokens.hash(refresh), family, refreshExpiresAt));

        String access = Tokens.generate();
        Instant accessExpiresAt = Instant.now().plus(Duration.ofSeconds(properties.accessTokenTtlSeconds()));
        accessTokens.save(new AccessToken(user.getId(), Tokens.hash(access), family, accessExpiresAt));

        return IssuedSession.of(user, new IssuedToken(access, accessExpiresAt), new IssuedToken(refresh, refreshExpiresAt));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public IssuedSession handle(User user) {
        return handle(user, null);
    }
}
