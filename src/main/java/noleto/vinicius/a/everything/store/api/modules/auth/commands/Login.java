package noleto.vinicius.a.everything.store.api.modules.auth.commands;

import noleto.vinicius.a.everything.store.api.modules.auth.dto.IssuedToken;
import noleto.vinicius.a.everything.store.api.modules.auth.dto.LoginRequest;
import noleto.vinicius.a.everything.store.api.modules.auth.dto.SessionResponse;
import noleto.vinicius.a.everything.store.api.common.exception.ApiException;
import noleto.vinicius.a.everything.store.api.common.security.Tokens;
import noleto.vinicius.a.everything.store.api.modules.user.User;
import noleto.vinicius.a.everything.store.api.modules.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * E-mail inexistente e senha errada respondem a mesma mensagem <b>e levam o mesmo tempo</b>: todo
 * caminho faz exatamente uma verificação de BCrypt (com um hash descartável quando não há conta),
 * então o tempo de resposta não revela quais e-mails existem.
 */
@Component
public class Login {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final CreateAccessToken createAccessToken;
    private final CreateRefreshToken createRefreshToken;
    /** Hash descartável para gastar o mesmo BCrypt quando o e-mail não existe (calculado uma vez). */
    private final String dummyHash;

    public Login(
        UserRepository users,
        PasswordEncoder passwordEncoder,
        CreateAccessToken createAccessToken,
        CreateRefreshToken createRefreshToken
    ) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.createAccessToken = createAccessToken;
        this.createRefreshToken = createRefreshToken;
        this.dummyHash = passwordEncoder.encode(Tokens.generate());
    }

    @Transactional
    public SessionResponse handle(LoginRequest request) {
        Optional<User> found = users.findByEmail(request.email().trim());

        if (found.isEmpty()) {
            // Mesmo custo do caminho com conta: um BCrypt contra um hash descartável.
            passwordEncoder.matches(request.password(), dummyHash);
            throw invalidCredentials();
        }

        User user = found.get();

        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            throw invalidCredentials();
        }

        IssuedToken refreshToken = createRefreshToken.handle(user.getId());
        IssuedToken accessToken = createAccessToken.handle(user.getId(), refreshToken.familyId());

        return SessionResponse.of(user, accessToken, refreshToken);
    }

    private static ApiException invalidCredentials() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "E-mail ou senha inválidos.");
    }
}
