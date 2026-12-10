package noleto.vinicius.a.everything.store.api.modules.auth.dto;

import java.time.Instant;

/** Token recém-emitido: o valor cru só existe aqui, nunca no banco. */
public record IssuedToken(String token, Instant expiresAt) {
}
