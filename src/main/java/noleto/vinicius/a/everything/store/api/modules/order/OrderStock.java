package noleto.vinicius.a.everything.store.api.modules.order;

import lombok.RequiredArgsConstructor;
import noleto.vinicius.a.everything.store.api.modules.inventory.StockReservationStatus;
import noleto.vinicius.a.everything.store.api.modules.inventory.StockReservations;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/** Status do pedido e reserva de estoque mudam juntos, na transação de quem chama (com o pagamento travado). */
@Component
@RequiredArgsConstructor
public class OrderStock {

    private final StockReservations stockReservations;

    /** Encerrar um pedido não pago libera a reserva: as unidades voltam ao disponível. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void closeAndRelease(Order order, OrderStatus closedStatus, Instant at) {
        if (!order.isAwaitingPayment()) {
            return;
        }

        order.close(closedStatus, at);
        stockReservations.release(order.getId(), closedStatus == OrderStatus.EXPIRED
            ? StockReservationStatus.EXPIRED
            : StockReservationStatus.RELEASED);
    }

    /**
     * Pagamento confirmado: baixa a reserva do estoque físico e o pedido vai para a separação. false quando a reserva
     * venceu e outro cliente levou as unidades: o pedido não muda e quem chama decide (estorno).
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean payAndCommit(Order order, Instant paidAt) {
        if (!stockReservations.commit(order.getId())) {
            return false;
        }

        order.markPaid(paidAt);
        return true;
    }
}
