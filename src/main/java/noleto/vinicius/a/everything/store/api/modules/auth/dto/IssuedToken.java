package noleto.vinicius.a.everything.store.api.modules.auth.dto;

import java.time.Instant;
import java.util.UUID;

/** Token recém-emitido: o valor cru só existe aqui, nunca no banco. */
public record IssuedToken(String token, Instant expiresAt, UUID familyId) {
}
