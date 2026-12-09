package noleto.vinicius.a.everything.store.api.common.config;

import noleto.vinicius.a.everything.store.api.common.security.AuthInterceptor;
import noleto.vinicius.a.everything.store.api.common.security.CurrentUserArgumentResolver;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final AuthInterceptor authInterceptor;
    private final CurrentUserArgumentResolver currentUserArgumentResolver;
    private final List<String> allowedOrigins;

    public WebConfig(
        AuthInterceptor authInterceptor,
        CurrentUserArgumentResolver currentUserArgumentResolver,
        @Value("${app.cors.allowed-origins:}") List<String> allowedOrigins
    ) {
        this.authInterceptor = authInterceptor;
        this.currentUserArgumentResolver = currentUserArgumentResolver;
        this.allowedOrigins = allowedOrigins.stream().map(String::trim).filter(origin -> !origin.isEmpty()).toList();
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(authInterceptor).addPathPatterns("/api/**");
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(currentUserArgumentResolver);
    }

    /**
     * O navegador chama a API direto da loja (everything-store-web), com os cookies da sessão: só as origens de
     * `CORS_ALLOWED_ORIGINS` e com credenciais. Os cookies são `SameSite=Lax`, então a loja e a API precisam ser do
     * mesmo site (ex.: `loja.com` e `api.loja.com`; `localhost:3000` e `localhost:8030` no dev).
     */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        if (allowedOrigins.isEmpty()) {
            return;
        }

        registry.addMapping("/api/**")
            .allowedOrigins(allowedOrigins.toArray(String[]::new))
            .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
            .allowedHeaders("Content-Type", "Accept")
            .allowCredentials(true)
            .maxAge(3600);
    }
}
