package noleto.vinicius.a.everything.store.api.modules.payment.gateway;

/**
 * O PSP não respondeu o que se esperava: fora do ar (503), falha (500), tempo esgotado ou sem conexão (`status` 0),
 * ou recusa inesperada. `code` é o código do envelope do PSP (`gateway_unavailable`...), quando veio.
 */
public class PixGatewayException extends RuntimeException {

    private final int status;
    private final String code;

    public PixGatewayException(int status, String code, Throwable cause) {
        super("PSP respondeu " + status + (code == null ? "" : " (" + code + ")"), cause);
        this.status = status;
        this.code = code;
    }

    public int status() {
        return status;
    }

    public String code() {
        return code;
    }

    /** Para `payments.last_error`: "http_503:gateway_unavailable", "network". */
    public String summary() {
        return status == 0 ? "network" : "http_" + status + (code == null ? "" : ":" + code);
    }
}
