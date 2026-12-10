package noleto.vinicius.a.everything.store.api.modules.order.commands;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import noleto.vinicius.a.everything.store.api.common.exception.ApiException;
import noleto.vinicius.a.everything.store.api.modules.order.Order;
import noleto.vinicius.a.everything.store.api.modules.order.OrderRepository;
import noleto.vinicius.a.everything.store.api.modules.order.OrderStatus;
import noleto.vinicius.a.everything.store.api.modules.order.queries.GetOrder;
import noleto.vinicius.a.everything.store.api.modules.payment.Payment;
import noleto.vinicius.a.everything.store.api.modules.payment.PaymentRepository;
import noleto.vinicius.a.everything.store.api.modules.payment.PaymentStatus;
import noleto.vinicius.a.everything.store.api.modules.payment.commands.ApplyChargeStatus;
import noleto.vinicius.a.everything.store.api.modules.payment.commands.SyncPayment;
import noleto.vinicius.a.everything.store.api.modules.payment.gateway.CancelChargeResult;
import noleto.vinicius.a.everything.store.api.modules.payment.gateway.PixGateway;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * O cliente desiste de um pedido que ainda espera o Pix. Primeiro cancela a cobrança no PSP (para ninguém conseguir
 * pagar depois) e só então encerra o pedido e libera a reserva de estoque. O PSP decide as corridas: se a cobrança já foi paga
 * ou expirou, aplica o que ele diz e avisa (409); se ela nunca chegou a ser criada, cancela só aqui.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CancelOrder {

    public static final String NOT_CANCELLABLE = "Este pedido não pode mais ser cancelado.";
    public static final String ALREADY_PAID = "O pagamento deste pedido já foi confirmado, então ele não pode ser cancelado.";

    private final OrderRepository orders;
    private final PaymentRepository payments;
    private final PixGateway gateway;
    private final ApplyChargeStatus applyChargeStatus;
    private final SyncPayment syncPayment;

    public void handle(Long userId, UUID orderId) {
        Order order = orders.findOwned(orderId, userId).orElseThrow(() -> ApiException.notFound(GetOrder.NOT_FOUND));

        if (!order.isAwaitingPayment()) {
            throw ApiException.conflict(NOT_CANCELLABLE);
        }

        Payment payment = payments.findByOrderId(orderId).orElseThrow(() -> ApiException.notFound(GetOrder.NOT_FOUND));
        // PSP fora do ar: a PixGatewayException vira 503 no GlobalExceptionHandler.
        CancelChargeResult result = gateway.cancelCharge(payment.getTxid());

        switch (result.outcome()) {
            case CANCELLED -> applyChargeStatus.handle(result.charge());
            case NOT_FOUND -> cancelLocally(payment.getTxid());
            case NOT_PENDING -> {
                syncPayment.handle(payment.getTxid());

                OrderStatus now = orders.findById(orderId).map(Order::getStatus).orElse(OrderStatus.CANCELLED);
                if (now == OrderStatus.PAID) {
                    throw ApiException.conflict(ALREADY_PAID);
                }
            }
        }
    }

    /** A cobrança não existe no PSP (a criação falhou): nada a cancelar lá. */
    private void cancelLocally(String txid) {
        if (applyChargeStatus.closeLocally(txid, Payment::isOpen, PaymentStatus.CANCELLED, OrderStatus.CANCELLED, null)) {
            log.info("order.cancelled_without_charge txid={}", txid);
        }
    }
}
