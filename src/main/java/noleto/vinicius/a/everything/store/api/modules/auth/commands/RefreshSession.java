package noleto.vinicius.a.everything.store.api.modules.auth.commands;

import noleto.vinicius.a.everything.store.api.modules.auth.AccessTokenRepository;
import noleto.vinicius.a.everything.store.api.modules.auth.RefreshToken;
import noleto.vinicius.a.everything.store.api.modules.auth.RefreshTokenRepository;
import noleto.vinicius.a.everything.store.api.modules.auth.dto.IssuedToken;
import noleto.vinicius.a.everything.store.api.modules.auth.dto.SessionResponse;
import noleto.vinicius.a.everything.store.api.common.security.Tokens;
import noleto.vinicius.a.everything.store.api.modules.user.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * Troca um refresh token por uma sessão nova: revoga o token usado e emite outro na mesma família,
 * junto com um access token novo — tudo numa transação só. Se a emissão falhar, a rotação é desfeita
 * e o mesmo refresh token continua valendo (o cliente que tentar de novo não é confundido com roubo).
 *
 * Retorna vazio quando o token não existe, expirou ou já foi rotacionado. Neste último caso alguém ficou
 * com uma cópia antiga: revoga a família inteira (todas as sessões que dependem dela) e apaga os access
 * tokens dela — o acesso acaba na hora, não em até 15 min. Esse caminho retorna sem exceção para que a
 * revogação seja <b>commitada</b>; quem chama responde 401.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RefreshSession {

    private final RefreshTokenRepository refreshTokens;
    private final AccessTokenRepository accessTokens;
    private final UserRepository users;
    private final CreateRefreshToken createRefreshToken;
    private final CreateAccessToken createAccessToken;

    @Transactional
    public Optional<SessionResponse> handle(String token) {
        Optional<RefreshToken> found = refreshTokens.findByTokenHashForUpdate(Tokens.hash(token));

        if (found.isEmpty() || found.get().isExpired()) {
            return Optional.empty();
        }

        RefreshToken existing = found.get();

        if (existing.isRevoked()) {
            int revoked = refreshTokens.revokeFamily(existing.getFamilyId());
            int revokedAccess = accessTokens.deleteAllByFamilyId(existing.getFamilyId());

            // Evento de segurança: alguém apresentou um token já trocado (cópia antiga ou roubada).
            log.warn("auth.refresh_token_reused user_id={} family_id={} revoked_tokens={} revoked_access_tokens={}",
                existing.getUserId(), existing.getFamilyId(), revoked, revokedAccess);

            return Optional.empty();
        }

        existing.revoke();

        return users.findById(existing.getUserId()).map(user -> {
            IssuedToken refreshToken = createRefreshToken.handle(user.getId(), existing.getFamilyId());
            IssuedToken accessToken = createAccessToken.handle(user.getId(), existing.getFamilyId());

            return SessionResponse.of(user, accessToken, refreshToken);
        });
    }
}
