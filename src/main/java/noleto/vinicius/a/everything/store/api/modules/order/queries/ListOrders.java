package noleto.vinicius.a.everything.store.api.modules.order.queries;

import lombok.RequiredArgsConstructor;
import noleto.vinicius.a.everything.store.api.common.web.PageResponse;
import noleto.vinicius.a.everything.store.api.modules.order.OrderRepository;
import noleto.vinicius.a.everything.store.api.modules.order.dto.OrderSummaryResponse;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Histórico de compras do cliente, mais recentes primeiro. */
@Component
@RequiredArgsConstructor
public class ListOrders {

    public static final int MAX_PAGE_SIZE = 50;

    private final OrderRepository orders;

    @Transactional(readOnly = true)
    public PageResponse<OrderSummaryResponse> handle(Long userId, int page, int size) {
        return PageResponse.from(orders.findByUser(userId, PageResponse.request(page, size, MAX_PAGE_SIZE)).map(OrderSummaryResponse::from));
    }
}
