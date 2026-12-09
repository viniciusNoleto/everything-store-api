package noleto.vinicius.a.everything.store.api.modules.payment;

import noleto.vinicius.a.everything.store.api.common.persistence.SlugEnum;
import noleto.vinicius.a.everything.store.api.common.persistence.SlugEnumConverter;

/** Meio de pagamento. Por enquanto só Pix. */
public enum PaymentMethod implements SlugEnum {
    PIX("pix");

    private final String slug;

    PaymentMethod(String slug) {
        this.slug = slug;
    }

    @Override
    public String slug() {
        return slug;
    }

    @jakarta.persistence.Converter
    public static class Converter extends SlugEnumConverter<PaymentMethod> {
        public Converter() {
            super(PaymentMethod.class);
        }
    }
}
