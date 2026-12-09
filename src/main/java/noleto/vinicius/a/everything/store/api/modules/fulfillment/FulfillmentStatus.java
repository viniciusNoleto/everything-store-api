package noleto.vinicius.a.everything.store.api.modules.fulfillment;

import noleto.vinicius.a.everything.store.api.common.persistence.SlugEnum;
import noleto.vinicius.a.everything.store.api.common.persistence.SlugEnumConverter;

/** Onde o pedido está no caminho até o cliente. Retirada: pending → preparing → ready_for_pickup → picked_up. Entrega: pending → preparing → shipped → out_for_delivery → delivered. Pedido não pago: cancelled. (Ainda não há tela/rota que avance o status depois de preparing.) */
public enum FulfillmentStatus implements SlugEnum {
    PENDING("pending"),
    PREPARING("preparing"),
    READY_FOR_PICKUP("ready_for_pickup"),
    PICKED_UP("picked_up"),
    SHIPPED("shipped"),
    OUT_FOR_DELIVERY("out_for_delivery"),
    DELIVERED("delivered"),
    CANCELLED("cancelled");

    private final String slug;

    FulfillmentStatus(String slug) {
        this.slug = slug;
    }

    @Override
    public String slug() {
        return slug;
    }

    @jakarta.persistence.Converter
    public static class Converter extends SlugEnumConverter<FulfillmentStatus> {
        public Converter() {
            super(FulfillmentStatus.class);
        }
    }
}
