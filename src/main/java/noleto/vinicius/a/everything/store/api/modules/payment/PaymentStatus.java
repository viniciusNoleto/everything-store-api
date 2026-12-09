package noleto.vinicius.a.everything.store.api.modules.payment;

import noleto.vinicius.a.everything.store.api.common.persistence.SlugEnum;
import noleto.vinicius.a.everything.store.api.common.persistence.SlugEnumConverter;

/** Espelho do status da cobrança no PSP. creating: a cobrança ainda não foi confirmada por ele (PSP fora do ar ou resposta perdida); a conciliação tenta de novo. */
public enum PaymentStatus implements SlugEnum {
    CREATING("creating"),
    PENDING("pending"),
    PAID("paid"),
    EXPIRED("expired"),
    CANCELLED("cancelled");

    private final String slug;

    PaymentStatus(String slug) {
        this.slug = slug;
    }

    @Override
    public String slug() {
        return slug;
    }

    @jakarta.persistence.Converter
    public static class Converter extends SlugEnumConverter<PaymentStatus> {
        public Converter() {
            super(PaymentStatus.class);
        }
    }
}
