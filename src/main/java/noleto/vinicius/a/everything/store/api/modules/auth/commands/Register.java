package noleto.vinicius.a.everything.store.api.modules.auth.commands;

import noleto.vinicius.a.everything.store.api.modules.auth.dto.IssuedToken;
import noleto.vinicius.a.everything.store.api.modules.auth.dto.RegisterRequest;
import noleto.vinicius.a.everything.store.api.modules.auth.dto.SessionResponse;
import noleto.vinicius.a.everything.store.api.common.exception.ApiException;
import noleto.vinicius.a.everything.store.api.modules.user.User;
import noleto.vinicius.a.everything.store.api.modules.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cadastro público: cria a conta (usuário comum, sem confirmação de e-mail por enquanto) e já devolve
 * a sessão, como o login. Conta e tokens na mesma transação: se a emissão falhar, a conta não fica
 * criada e a nova tentativa do cliente não esbarra em "e-mail já cadastrado".
 *
 * E-mail repetido → 409. Dois cadastros simultâneos com o mesmo e-mail passam pela checagem, mas o
 * índice único decide e o segundo também recebe 409 (GlobalExceptionHandler). Nunca cria admin.
 */
@Component
@RequiredArgsConstructor
public class Register {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final CreateAccessToken createAccessToken;
    private final CreateRefreshToken createRefreshToken;

    @Transactional
    public SessionResponse handle(RegisterRequest request) {
        String email = request.email().trim().toLowerCase();

        if (users.existsByEmail(email)) {
            throw ApiException.conflict("E-mail já cadastrado.");
        }

        User user = users.saveAndFlush(new User(request.name().trim(), email, passwordEncoder.encode(request.password())));

        IssuedToken refreshToken = createRefreshToken.handle(user.getId());
        IssuedToken accessToken = createAccessToken.handle(user.getId(), refreshToken.familyId());

        return SessionResponse.of(user, accessToken, refreshToken);
    }
}
