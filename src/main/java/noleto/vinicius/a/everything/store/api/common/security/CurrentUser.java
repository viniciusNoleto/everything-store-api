package noleto.vinicius.a.everything.store.api.common.security;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Injeta o {@link AuthUser} da requisição num parâmetro do controller. O método precisa de
 * {@link Authenticated} ou {@link AdminOnly}.
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
public @interface CurrentUser {
}
