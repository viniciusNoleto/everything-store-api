package noleto.vinicius.a.everything.store.api.modules.auth.commands;

import noleto.vinicius.a.everything.store.api.modules.auth.AccessTokenRepository;
import noleto.vinicius.a.everything.store.api.modules.auth.RefreshTokenRepository;
import noleto.vinicius.a.everything.store.api.common.security.Tokens;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Apaga os tokens apresentados. Fica fora da exigência de autenticação: com o access já vencido,
 * ainda revoga o refresh.
 */
@Component
@RequiredArgsConstructor
public class Logout {

    private final AccessTokenRepository accessTokens;
    private final RefreshTokenRepository refreshTokens;

    @Transactional
    public void handle(String accessToken, String refreshToken) {
        if (accessToken != null && !accessToken.isBlank()) {
            accessTokens.deleteByTokenHash(Tokens.hash(accessToken));
        }

        if (refreshToken != null && !refreshToken.isBlank()) {
            refreshTokens.deleteByTokenHash(Tokens.hash(refreshToken));
        }
    }
}
