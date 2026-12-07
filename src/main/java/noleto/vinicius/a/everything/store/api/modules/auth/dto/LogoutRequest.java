package noleto.vinicius.a.everything.store.api.modules.auth.dto;

/** O refresh token é opcional: com o access já vencido, o logout ainda revoga o refresh. */
public record LogoutRequest(String refreshToken) {
}
