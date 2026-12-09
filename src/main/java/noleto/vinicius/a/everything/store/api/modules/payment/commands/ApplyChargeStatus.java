package noleto.vinicius.a.everything.store.api.modules.payment.commands;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import noleto.vinicius.a.everything.store.api.modules.order.Order;
import noleto.vinicius.a.everything.store.api.modules.order.OrderStatus;
import noleto.vinicius.a.everything.store.api.modules.order.OrderStock;
import noleto.vinicius.a.everything.store.api.modules.payment.Payment;
import noleto.vinicius.a.everything.store.api.modules.payment.PaymentRepository;
import noleto.vinicius.a.everything.store.api.modules.payment.PaymentStatus;
import noleto.vinicius.a.everything.store.api.modules.payment.gateway.GatewayCharge;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * Aplica o que o PSP diz da cobrança (a fonte da verdade) ao pagamento e ao pedido, com a linha do pagamento travada.
 * É idempotente e aceita qualquer ordem de chegada: webhook duplicado, atrasado, conciliação e tela podem chamar com o
 * mesmo status sem efeito repetido. Estado final não volta a pendente.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ApplyChargeStatus {

    private final PaymentRepository payments;
    private final OrderStock orderStock;

    /** `false` se a cobrança não é de nenhum pedido da loja. */
    @Transactional
    public boolean handle(GatewayCharge charge) {
        Payment payment = payments.lockByTxid(charge.txid()).orElse(null);

        if (payment == null) {
            log.warn("payment.unknown_txid txid={} status={}", charge.txid(), charge.status());
            return false;
        }

        Order order = payment.getOrder();
        Instant now = Instant.now();

        switch (charge.status()) {
            case "pending" -> {
                if (payment.getStatus() == PaymentStatus.CREATING) {
                    payment.markPending(charge.qrCode(), charge.expiresAt());
                }
            }
            case "paid" -> applyPaid(payment, order, charge);
            case "expired" -> close(payment, order, PaymentStatus.EXPIRED, OrderStatus.EXPIRED, now);
            case "cancelled" -> close(payment, order, PaymentStatus.CANCELLED, OrderStatus.CANCELLED, now);
            default -> log.warn("payment.unknown_status txid={} status={}", charge.txid(), charge.status());
        }

        payment.synced(now, payment.getLastError());
        return true;
    }

    private void applyPaid(Payment payment, Order order, GatewayCharge charge) {
        if (payment.getStatus() == PaymentStatus.PAID) {
            return;
        }

        // O PSP só aceita o valor exato; outro valor aqui é bug de integração: não libera o pedido.
        if (charge.amount() != payment.getAmountCents()) {
            log.error("payment.amount_mismatch txid={} expected={} received={}", payment.getTxid(), payment.getAmountCents(), charge.amount());
            payment.synced(Instant.now(), "amount_mismatch");
            return;
        }

        Instant paidAt = charge.paidAt() == null ? Instant.now() : charge.paidAt();

        if (!payment.isOpen()) {
            // Encerrado aqui (expirado/cancelado) mas pago no PSP: o estoque já voltou. Registra para o estorno manual.
            log.error("payment.paid_after_close txid={} local_status={}", payment.getTxid(), payment.getStatus().slug());
            payment.markPaid(paidAt, charge.e2eId(), charge.qrCode());
            payment.synced(Instant.now(), "paid_after_close");
            return;
        }

        payment.markPaid(paidAt, charge.e2eId(), charge.qrCode());
        order.markPaid(paidAt);
        log.info("payment.paid txid={} order={}", payment.getTxid(), order.getId());
    }

    private void close(Payment payment, Order order, PaymentStatus paymentStatus, OrderStatus orderStatus, Instant now) {
        if (!payment.isOpen()) {
            return;
        }

        payment.close(paymentStatus);
        orderStock.closeAndRestock(order, orderStatus, now);
        log.info("payment.closed txid={} status={}", payment.getTxid(), paymentStatus.slug());
    }
}
