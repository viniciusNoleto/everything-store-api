package noleto.vinicius.a.everything.store.api.modules.order.queries;

import lombok.RequiredArgsConstructor;
import noleto.vinicius.a.everything.store.api.common.web.PageResponse;
import noleto.vinicius.a.everything.store.api.modules.order.OrderRepository;
import noleto.vinicius.a.everything.store.api.modules.order.dto.OrderSummaryResponse;
import org.springframework.data.domain.PageRequest;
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
        int safePage = Math.max(page, 1) - 1;
        int safeSize = Math.clamp(size, 1, MAX_PAGE_SIZE);

        return PageResponse.from(orders.findByUser(userId, PageRequest.of(safePage, safeSize)).map(OrderSummaryResponse::from));
    }
}
