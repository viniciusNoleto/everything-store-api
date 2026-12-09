package noleto.vinicius.a.everything.store.api.modules.order.dto;

import noleto.vinicius.a.everything.store.api.modules.payment.Payment;
import noleto.vinicius.a.everything.store.api.modules.payment.PaymentMethod;
import noleto.vinicius.a.everything.store.api.modules.payment.PaymentStatus;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;

/**
 * O Pix do pedido. `qr_code` é o BR Code (copia e cola; a imagem do QR é gerada pela loja), null enquanto o PSP não
 * confirmou a cobrança (`creating`). `amount` em reais.
 */
public record OrderPaymentResponse(
    PaymentMethod method,
    PaymentStatus status,
    BigDecimal amount,
    String qrCode,
    Instant expiresAt,
    Instant paidAt
) {

    public static OrderPaymentResponse from(Payment payment) {
        return new OrderPaymentResponse(
            payment.getMethod(),
            payment.getStatus(),
            BigDecimal.valueOf(payment.getAmountCents()).divide(BigDecimal.valueOf(100), 2, RoundingMode.UNNECESSARY),
            payment.getQrCode(),
            payment.getExpiresAt(),
            payment.getPaidAt()
        );
    }
}
