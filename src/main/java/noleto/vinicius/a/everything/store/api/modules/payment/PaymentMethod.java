package noleto.vinicius.a.everything.store.api.modules.payment;

import noleto.vinicius.a.everything.store.api.common.persistence.SlugEnum;
import noleto.vinicius.a.everything.store.api.common.persistence.SlugEnumConverter;

/** Meio de pagamento. Por enquanto só Pix. */
public enum PaymentMethod implements SlugEnum {
    PIX;

    @jakarta.persistence.Converter
    public static class Converter extends SlugEnumConverter<PaymentMethod> {
        public Converter() {
            super(PaymentMethod.class);
        }
    }
}
