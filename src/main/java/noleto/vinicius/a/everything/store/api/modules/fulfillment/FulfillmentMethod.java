package noleto.vinicius.a.everything.store.api.modules.fulfillment;

import noleto.vinicius.a.everything.store.api.common.persistence.SlugEnum;
import noleto.vinicius.a.everything.store.api.common.persistence.SlugEnumConverter;

import java.util.Optional;

/** Forma de receber o pedido. */
public enum FulfillmentMethod implements SlugEnum {
    PICKUP,
    DELIVERY;

    public static Optional<FulfillmentMethod> fromSlug(String slug) {
        return SlugEnum.fromSlug(FulfillmentMethod.class, slug);
    }

    @jakarta.persistence.Converter
    public static class Converter extends SlugEnumConverter<FulfillmentMethod> {
        public Converter() {
            super(FulfillmentMethod.class);
        }
    }
}
