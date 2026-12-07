package noleto.vinicius.a.everything.store.api.modules.user.commands;

import noleto.vinicius.a.everything.store.api.modules.auth.AccessTokenRepository;
import noleto.vinicius.a.everything.store.api.modules.auth.RefreshTokenRepository;
import noleto.vinicius.a.everything.store.api.modules.user.User;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Único ponto que troca a senha de uma conta existente: grava o hash novo e apaga todos os tokens
 * do usuário na mesma transação — "trocou a senha → todas as sessões caem" vale em todo caminho.
 */
@Component
@RequiredArgsConstructor
public class SetUserPassword {

    private final PasswordEncoder passwordEncoder;
    private final AccessTokenRepository accessTokens;
    private final RefreshTokenRepository refreshTokens;

    @Transactional(propagation = Propagation.MANDATORY)
    public void handle(User user, String newPassword) {
        user.setPassword(passwordEncoder.encode(newPassword));
        accessTokens.deleteAllByUserId(user.getId());
        refreshTokens.deleteAllByUserId(user.getId());
    }
}
