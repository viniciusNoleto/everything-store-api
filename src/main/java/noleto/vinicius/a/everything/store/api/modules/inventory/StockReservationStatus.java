package noleto.vinicius.a.everything.store.api.modules.inventory;

import noleto.vinicius.a.everything.store.api.common.persistence.SlugEnum;
import noleto.vinicius.a.everything.store.api.common.persistence.SlugEnumConverter;

/**
 * active: separa as unidades (some do disponível, continua no físico) até `expires_at`. committed: o pagamento foi
 * confirmado e as unidades saíram do físico. released: o pedido foi cancelado. expired: o prazo passou sem pagamento.
 */
public enum StockReservationStatus implements SlugEnum {
    ACTIVE,
    COMMITTED,
    RELEASED,
    EXPIRED;

    @jakarta.persistence.Converter
    public static class Converter extends SlugEnumConverter<StockReservationStatus> {
        public Converter() {
            super(StockReservationStatus.class);
        }
    }
}
