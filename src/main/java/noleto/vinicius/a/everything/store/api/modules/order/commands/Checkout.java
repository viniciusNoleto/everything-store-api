package noleto.vinicius.a.everything.store.api.modules.order.commands;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import noleto.vinicius.a.everything.store.api.modules.order.dto.OrderResponse;
import noleto.vinicius.a.everything.store.api.modules.order.dto.PlaceOrderRequest;
import noleto.vinicius.a.everything.store.api.modules.order.queries.GetOrder;
import noleto.vinicius.a.everything.store.api.modules.payment.PaymentRepository;
import noleto.vinicius.a.everything.store.api.modules.payment.commands.CreatePixCharge;
import noleto.vinicius.a.everything.store.api.modules.payment.gateway.PixGatewayException;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Finaliza a compra: cria o pedido (transação própria, {@link PlaceOrder}) e, já com ele gravado, a cobrança Pix no PSP.
 * Se o PSP falhar, o pedido existe mesmo assim com o pagamento `creating`: a página do pedido oferece tentar de novo e
 * a conciliação também tenta. Sem transação aqui: o banco não fica preso esperando o PSP.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class Checkout {

    private final PlaceOrder placeOrder;
    private final PaymentRepository payments;
    private final CreatePixCharge createPixCharge;
    private final GetOrder getOrder;

    public OrderResponse handle(Long userId, PlaceOrderRequest request) {
        UUID orderId = placeOrder.handle(userId, request);

        payments.findByOrderId(orderId).ifPresent(payment -> {
            try {
                createPixCharge.handle(payment);
            } catch (PixGatewayException exception) {
                log.warn("order.checkout_without_charge order={} error={}", orderId, exception.summary());
            }
        });

        return getOrder.handle(userId, orderId);
    }
}
