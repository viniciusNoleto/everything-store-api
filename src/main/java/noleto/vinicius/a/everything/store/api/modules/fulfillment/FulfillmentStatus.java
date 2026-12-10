package noleto.vinicius.a.everything.store.api.modules.fulfillment;

import noleto.vinicius.a.everything.store.api.common.persistence.SlugEnum;
import noleto.vinicius.a.everything.store.api.common.persistence.SlugEnumConverter;

/** Onde o pedido está no caminho até o cliente. Retirada: pending → preparing → ready_for_pickup → picked_up. Entrega: pending → preparing → shipped → out_for_delivery → delivered. Pedido não pago: cancelled. (Ainda não há tela/rota que avance o status depois de preparing.) */
public enum FulfillmentStatus implements SlugEnum {
    PENDING,
    PREPARING,
    READY_FOR_PICKUP,
    PICKED_UP,
    SHIPPED,
    OUT_FOR_DELIVERY,
    DELIVERED,
    CANCELLED;

    @jakarta.persistence.Converter
    public static class Converter extends SlugEnumConverter<FulfillmentStatus> {
        public Converter() {
            super(FulfillmentStatus.class);
        }
    }
}
