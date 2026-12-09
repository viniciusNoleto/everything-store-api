package noleto.vinicius.a.everything.store.api.modules.auth;

import noleto.vinicius.a.everything.store.api.modules.auth.commands.ChangePassword;
import noleto.vinicius.a.everything.store.api.modules.auth.commands.Login;
import noleto.vinicius.a.everything.store.api.modules.auth.commands.Logout;
import noleto.vinicius.a.everything.store.api.modules.auth.commands.RefreshSession;
import noleto.vinicius.a.everything.store.api.modules.auth.commands.Register;
import noleto.vinicius.a.everything.store.api.modules.auth.dto.ChangePasswordRequest;
import noleto.vinicius.a.everything.store.api.modules.auth.dto.IssuedSession;
import noleto.vinicius.a.everything.store.api.modules.auth.dto.LoginRequest;
import noleto.vinicius.a.everything.store.api.modules.auth.dto.RegisterRequest;
import noleto.vinicius.a.everything.store.api.modules.auth.queries.GetAuthenticatedUser;
import noleto.vinicius.a.everything.store.api.common.exception.ApiException;
import noleto.vinicius.a.everything.store.api.common.security.AuthUser;
import noleto.vinicius.a.everything.store.api.common.security.Authenticated;
import noleto.vinicius.a.everything.store.api.common.security.CurrentUser;
import noleto.vinicius.a.everything.store.api.modules.user.commands.UpdateProfile;
import noleto.vinicius.a.everything.store.api.modules.user.dto.UpdateProfileRequest;
import noleto.vinicius.a.everything.store.api.modules.user.dto.UserResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Optional;

/**
 * Sessão por cookies httpOnly (`SessionCookies`): as rotas que abrem ou renovam a sessão gravam os tokens nos cookies
 * e respondem só o usuário; o logout apaga os cookies.
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final Register register;
    private final Login login;
    private final RefreshSession refreshSession;
    private final Logout logout;
    private final ChangePassword changePassword;
    private final GetAuthenticatedUser getAuthenticatedUser;
    private final UpdateProfile updateProfile;
    private final SessionCookies sessionCookies;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest request, HttpServletResponse response) {
        return open(response, register.handle(request));
    }

    @PostMapping("/login")
    public UserResponse login(@Valid @RequestBody LoginRequest request, HttpServletResponse response) {
        return open(response, login.handle(request));
    }

    /** Troca o refresh token do cookie por uma sessão nova. Token inválido: apaga os cookies e responde 401. */
    @PostMapping("/token/refresh")
    public UserResponse refresh(HttpServletRequest request, HttpServletResponse response) {
        Optional<IssuedSession> session = Optional.ofNullable(sessionCookies.refreshToken(request)).flatMap(refreshSession::handle);

        if (session.isEmpty()) {
            sessionCookies.clear(response);
            throw ApiException.unauthorized();
        }

        return open(response, session.get());
    }

    /** Pública: com o access já vencido, ainda revoga o refresh. Apaga os cookies mesmo sem sessão. */
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(HttpServletRequest request, HttpServletResponse response) {
        logout.handle(sessionCookies.accessToken(request), sessionCookies.refreshToken(request));
        sessionCookies.clear(response);
    }

    @Authenticated
    @GetMapping("/me")
    public UserResponse me(@CurrentUser AuthUser user) {
        return getAuthenticatedUser.handle(user.id());
    }

    /** O próprio cliente edita nome, telefone e CPF (o e-mail não muda por aqui). */
    @Authenticated
    @PutMapping("/me")
    public UserResponse updateProfile(@CurrentUser AuthUser user, @Valid @RequestBody UpdateProfileRequest request) {
        return updateProfile.handle(user.id(), request);
    }

    @Authenticated
    @PutMapping("/password")
    public UserResponse changePassword(@CurrentUser AuthUser user, @Valid @RequestBody ChangePasswordRequest request, HttpServletResponse response) {
        return open(response, changePassword.handle(user.id(), request));
    }

    private UserResponse open(HttpServletResponse response, IssuedSession session) {
        sessionCookies.write(response, session);
        return session.user();
    }
}
