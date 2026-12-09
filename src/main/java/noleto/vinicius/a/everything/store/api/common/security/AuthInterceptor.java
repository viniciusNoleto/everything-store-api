package noleto.vinicius.a.everything.store.api.common.security;

import noleto.vinicius.a.everything.store.api.modules.auth.SessionCookies;
import noleto.vinicius.a.everything.store.api.modules.auth.queries.FindUserByAccessToken;
import noleto.vinicius.a.everything.store.api.common.exception.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Protege os handlers marcados com {@link Authenticated}/{@link AdminOnly}: lê o access token do cookie da sessão
 * ({@link SessionCookies}). Sem token válido responde 401 — o cliente entende como "renove a sessão em
 * `POST /api/auth/token/refresh` e repita".
 */
@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {

    public static final String ATTRIBUTE = AuthUser.class.getName();

    private final FindUserByAccessToken findUserByAccessToken;
    private final SessionCookies sessionCookies;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod method)) {
            return true;
        }

        boolean adminOnly = has(method, AdminOnly.class);

        if (!adminOnly && !has(method, Authenticated.class)) {
            return true;
        }

        AuthUser user = findUserByAccessToken.handle(sessionCookies.accessToken(request)).orElseThrow(ApiException::unauthorized);

        if (adminOnly && !user.admin()) {
            throw ApiException.forbidden();
        }

        request.setAttribute(ATTRIBUTE, user);
        return true;
    }

    private static boolean has(HandlerMethod method, Class<? extends java.lang.annotation.Annotation> annotation) {
        return method.hasMethodAnnotation(annotation)
            || AnnotatedElementUtils.hasAnnotation(method.getBeanType(), annotation);
    }
}
