package noleto.vinicius.a.everything.store.api.modules.payment.gateway;

/** Corpo do `POST /api/charges`. `payerDocument` só com dígitos (CPF), null quando o cliente não informou. */
public record CreateChargeCommand(
    String txid,
    long amount,
    int expiresIn,
    String description,
    String externalReference,
    String payerName,
    String payerDocument
) {
}
