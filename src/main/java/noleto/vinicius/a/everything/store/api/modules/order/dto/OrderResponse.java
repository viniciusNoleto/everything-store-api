package noleto.vinicius.a.everything.store.api.modules.order.dto;

import noleto.vinicius.a.everything.store.api.modules.order.Order;
import noleto.vinicius.a.everything.store.api.modules.order.OrderStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** O pedido completo (página do pedido): itens, totais, entrega e o Pix. `code` é o número curto para a tela. */
public record OrderResponse(
    UUID id,
    String code,
    OrderStatus status,
    List<OrderItemResponse> items,
    int itemCount,
    BigDecimal subtotal,
    BigDecimal shippingPrice,
    BigDecimal total,
    OrderFulfillmentResponse fulfillment,
    OrderPaymentResponse payment,
    Instant createdAt,
    Instant paidAt,
    Instant cancelledAt
) {

    public static OrderResponse from(Order order) {
        return new OrderResponse(
            order.getId(),
            order.code(),
            order.getStatus(),
            order.getItems().stream().map(OrderItemResponse::from).toList(),
            order.getItems().stream().mapToInt(item -> item.getQuantity()).sum(),
            order.getSubtotal(),
            order.getShippingPrice(),
            order.getTotal(),
            OrderFulfillmentResponse.from(order),
            order.getPayment() == null ? null : OrderPaymentResponse.from(order.getPayment()),
            order.getCreatedAt(),
            order.getPaidAt(),
            order.getCancelledAt()
        );
    }
}
