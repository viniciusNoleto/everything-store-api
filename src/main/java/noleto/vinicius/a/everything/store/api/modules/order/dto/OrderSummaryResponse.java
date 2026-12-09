package noleto.vinicius.a.everything.store.api.modules.order.dto;

import noleto.vinicius.a.everything.store.api.modules.fulfillment.FulfillmentMethod;
import noleto.vinicius.a.everything.store.api.modules.fulfillment.FulfillmentStatus;
import noleto.vinicius.a.everything.store.api.modules.order.Order;
import noleto.vinicius.a.everything.store.api.modules.order.OrderStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Linha do histórico de compras: status, entrega, total e uma prévia dos itens. */
public record OrderSummaryResponse(
    UUID id,
    String code,
    OrderStatus status,
    FulfillmentMethod fulfillmentMethod,
    FulfillmentStatus fulfillmentStatus,
    BigDecimal total,
    int itemCount,
    List<OrderItemResponse> items,
    Instant createdAt,
    Instant paidAt
) {

    public static OrderSummaryResponse from(Order order) {
        return new OrderSummaryResponse(
            order.getId(),
            order.code(),
            order.getStatus(),
            order.getFulfillmentMethod(),
            order.getFulfillmentStatus(),
            order.getTotal(),
            order.getItems().stream().mapToInt(item -> item.getQuantity()).sum(),
            order.getItems().stream().map(OrderItemResponse::from).toList(),
            order.getCreatedAt(),
            order.getPaidAt()
        );
    }
}
