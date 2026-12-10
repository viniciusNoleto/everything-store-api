package noleto.vinicius.a.everything.store.api.modules.order;

import noleto.vinicius.a.everything.store.api.common.persistence.SlugEnum;
import noleto.vinicius.a.everything.store.api.common.persistence.SlugEnumConverter;

/** Situação do pedido: awaiting_payment até o PSP confirmar o Pix; depois paid, ou cancelled (cliente/PSP) / expired (o Pix venceu), que liberam a reserva de estoque. */
public enum OrderStatus implements SlugEnum {
    AWAITING_PAYMENT,
    PAID,
    CANCELLED,
    EXPIRED;

    @jakarta.persistence.Converter
    public static class Converter extends SlugEnumConverter<OrderStatus> {
        public Converter() {
            super(OrderStatus.class);
        }
    }
}
