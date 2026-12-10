package noleto.vinicius.a.everything.store.api.modules.order.commands;

import lombok.RequiredArgsConstructor;
import noleto.vinicius.a.everything.store.api.common.exception.ApiException;
import noleto.vinicius.a.everything.store.api.modules.order.OrderRepository;
import noleto.vinicius.a.everything.store.api.modules.order.queries.GetOrder;
import noleto.vinicius.a.everything.store.api.modules.payment.PaymentRepository;
import noleto.vinicius.a.everything.store.api.modules.payment.PaymentStatus;
import noleto.vinicius.a.everything.store.api.modules.payment.commands.SyncPayment;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * "Tentar gerar o Pix de novo": para o pedido cujo pagamento ainda está `creating` (o PSP estava fora no checkout).
 * Consulta e, se a cobrança não existe, cria (a mesma Idempotency-Key). PSP ainda fora → 503 com a mensagem.
 */
@Component
@RequiredArgsConstructor
public class RetryOrderPayment {

    private final OrderRepository orders;
    private final PaymentRepository payments;
    private final SyncPayment syncPayment;

    public void handle(Long userId, UUID orderId) {
        orders.findOwned(orderId, userId).orElseThrow(() -> ApiException.notFound(GetOrder.NOT_FOUND));

        var payment = payments.findByOrderId(orderId).orElseThrow(() -> ApiException.notFound(GetOrder.NOT_FOUND));

        if (payment.getStatus() != PaymentStatus.CREATING) {
            return;
        }

        syncPayment.handle(payment.getTxid());
    }
}
