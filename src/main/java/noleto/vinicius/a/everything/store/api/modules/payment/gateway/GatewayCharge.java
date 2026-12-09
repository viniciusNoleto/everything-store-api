package noleto.vinicius.a.everything.store.api.modules.payment.gateway;

import java.time.Instant;

/**
 * Cobrança como o PSP a devolve (`GET /api/charges/:txid`), só com o que a loja usa. `status`: pending, paid,
 * expired ou cancelled; `amount` em centavos.
 */
public record GatewayCharge(
    String txid,
    String status,
    long amount,
    String qrCode,
    Instant expiresAt,
    Instant paidAt,
    String e2eId
) {
}
