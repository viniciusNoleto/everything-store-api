package noleto.vinicius.a.everything.store.api.modules.order;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/** Encerrar um pedido não pago sempre devolve o estoque reservado: os dois juntos, na transação de quem chama. */
@Component
@RequiredArgsConstructor
public class OrderStock {

    private final OrderRepository orders;

    @Transactional(propagation = Propagation.MANDATORY)
    public void closeAndRestock(Order order, OrderStatus closedStatus, Instant at) {
        if (!order.isAwaitingPayment()) {
            return;
        }

        order.close(closedStatus, at);

        for (OrderItem item : order.getItems()) {
            if (item.getVariantId() != null) {
                orders.restock(item.getVariantId(), item.getQuantity());
            }
        }
    }
}
