package noleto.vinicius.a.everything.store.api.modules.payment.gateway;

/**
 * Resposta do PSP ao cancelamento: cancelou (`charge` preenchida), a cobrança não existe (nunca foi criada) ou ela
 * já não está pendente (paga ou expirada: consulte e aplique).
 */
public record CancelChargeResult(Outcome outcome, GatewayCharge charge) {

    public enum Outcome { CANCELLED, NOT_FOUND, NOT_PENDING }

    public static CancelChargeResult cancelled(GatewayCharge charge) {
        return new CancelChargeResult(Outcome.CANCELLED, charge);
    }

    public static CancelChargeResult notFound() {
        return new CancelChargeResult(Outcome.NOT_FOUND, null);
    }

    public static CancelChargeResult notPending() {
        return new CancelChargeResult(Outcome.NOT_PENDING, null);
    }
}
