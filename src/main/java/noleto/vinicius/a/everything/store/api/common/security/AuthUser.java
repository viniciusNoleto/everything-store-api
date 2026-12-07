package noleto.vinicius.a.everything.store.api.common.security;

/**
 * Quem fez a requisição, resolvido pelo access token. Os controllers recebem como parâmetro
 * (`@CurrentUser AuthUser user`); os casos de uso carregam a entidade quando precisam.
 */
public record AuthUser(Long id, String email, boolean admin) {
}
