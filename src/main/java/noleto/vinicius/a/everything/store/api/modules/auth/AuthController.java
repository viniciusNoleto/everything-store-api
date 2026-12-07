package noleto.vinicius.a.everything.store.api.modules.auth;

import noleto.vinicius.a.everything.store.api.modules.auth.commands.ChangePassword;
import noleto.vinicius.a.everything.store.api.modules.auth.commands.Login;
import noleto.vinicius.a.everything.store.api.modules.auth.commands.Logout;
import noleto.vinicius.a.everything.store.api.modules.auth.commands.RefreshSession;
import noleto.vinicius.a.everything.store.api.modules.auth.commands.Register;
import noleto.vinicius.a.everything.store.api.modules.auth.dto.ChangePasswordRequest;
import noleto.vinicius.a.everything.store.api.modules.auth.dto.LoginRequest;
import noleto.vinicius.a.everything.store.api.modules.auth.dto.LogoutRequest;
import noleto.vinicius.a.everything.store.api.modules.auth.dto.RefreshTokenRequest;
import noleto.vinicius.a.everything.store.api.modules.auth.dto.RegisterRequest;
import noleto.vinicius.a.everything.store.api.modules.auth.dto.SessionResponse;
import noleto.vinicius.a.everything.store.api.modules.auth.queries.GetAuthenticatedUser;
import noleto.vinicius.a.everything.store.api.common.exception.ApiException;
import noleto.vinicius.a.everything.store.api.common.security.AuthInterceptor;
import noleto.vinicius.a.everything.store.api.common.security.AuthUser;
import noleto.vinicius.a.everything.store.api.common.security.Authenticated;
import noleto.vinicius.a.everything.store.api.common.security.CurrentUser;
import noleto.vinicius.a.everything.store.api.modules.user.dto.UserResponse;
import jakarta.servlet.http.HttpServletRequest;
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

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public SessionResponse register(@Valid @RequestBody RegisterRequest request) {
        return register.handle(request);
    }

    @PostMapping("/login")
    public SessionResponse login(@Valid @RequestBody LoginRequest request) {
        return login.handle(request);
    }

    @PostMapping("/token/refresh")
    public SessionResponse refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return refreshSession.handle(request.refreshToken()).orElseThrow(ApiException::unauthorized);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(HttpServletRequest httpRequest, @RequestBody(required = false) LogoutRequest request) {
        logout.handle(AuthInterceptor.bearerToken(httpRequest), request == null ? null : request.refreshToken());
    }

    @Authenticated
    @GetMapping("/me")
    public UserResponse me(@CurrentUser AuthUser user) {
        return getAuthenticatedUser.handle(user.id());
    }

    @Authenticated
    @PutMapping("/password")
    public SessionResponse changePassword(@CurrentUser AuthUser user, @Valid @RequestBody ChangePasswordRequest request) {
        return changePassword.handle(user.id(), request);
    }
}
