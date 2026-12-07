package noleto.vinicius.a.everything.store.api.modules.auth.commands;

import noleto.vinicius.a.everything.store.api.modules.auth.dto.ChangePasswordRequest;
import noleto.vinicius.a.everything.store.api.modules.auth.dto.IssuedToken;
import noleto.vinicius.a.everything.store.api.modules.auth.dto.SessionResponse;
import noleto.vinicius.a.everything.store.api.common.exception.ApiException;
import noleto.vinicius.a.everything.store.api.modules.user.User;
import noleto.vinicius.a.everything.store.api.modules.user.UserRepository;
import noleto.vinicius.a.everything.store.api.modules.user.commands.SetUserPassword;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Troca de senha do próprio usuário: confere a senha atual (422 se errada), grava a nova, encerra todas
 * as sessões e devolve uma sessão nova para quem trocou — as outras abas e aparelhos precisam entrar de novo.
 */
@Component
@RequiredArgsConstructor
public class ChangePassword {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final SetUserPassword setUserPassword;
    private final CreateAccessToken createAccessToken;
    private final CreateRefreshToken createRefreshToken;

    @Transactional
    public SessionResponse handle(Long userId, ChangePasswordRequest request) {
        User user = users.findById(userId).orElseThrow(ApiException::unauthorized);

        if (!passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
            throw ApiException.unprocessable("Senha atual incorreta.");
        }

        setUserPassword.handle(user, request.password());

        IssuedToken refreshToken = createRefreshToken.handle(user.getId());
        IssuedToken accessToken = createAccessToken.handle(user.getId(), refreshToken.familyId());

        return SessionResponse.of(user, accessToken, refreshToken);
    }
}
