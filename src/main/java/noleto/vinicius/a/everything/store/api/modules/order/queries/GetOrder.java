package noleto.vinicius.a.everything.store.api.modules.order.queries;

import lombok.RequiredArgsConstructor;
import noleto.vinicius.a.everything.store.api.common.exception.ApiException;
import noleto.vinicius.a.everything.store.api.modules.order.OrderRepository;
import noleto.vinicius.a.everything.store.api.modules.order.dto.OrderResponse;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/** Um pedido do próprio cliente; de outro cliente (ou inexistente) é 404. */
@Component
@RequiredArgsConstructor
public class GetOrder {

    public static final String NOT_FOUND = "Pedido não encontrado.";

    private final OrderRepository orders;

    @Transactional(readOnly = true)
    public OrderResponse handle(Long userId, UUID orderId) {
        return orders.findOwned(orderId, userId)
            .map(OrderResponse::from)
            .orElseThrow(() -> ApiException.notFound(NOT_FOUND));
    }
}
