package noleto.vinicius.a.everything.store.api.modules.fulfillment;

import noleto.vinicius.a.everything.store.api.common.persistence.SlugEnum;
import noleto.vinicius.a.everything.store.api.common.persistence.SlugEnumConverter;

import java.util.Arrays;
import java.util.Optional;

/** Forma de receber o pedido. */
public enum FulfillmentMethod implements SlugEnum {
    PICKUP("pickup"),
    DELIVERY("delivery");

    private final String slug;

    FulfillmentMethod(String slug) {
        this.slug = slug;
    }

    @Override
    public String slug() {
        return slug;
    }

    public static Optional<FulfillmentMethod> fromSlug(String slug) {
        return Arrays.stream(values()).filter(method -> method.slug.equals(slug)).findFirst();
    }

    @jakarta.persistence.Converter
    public static class Converter extends SlugEnumConverter<FulfillmentMethod> {
        public Converter() {
            super(FulfillmentMethod.class);
        }
    }
}
