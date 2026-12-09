package noleto.vinicius.a.everything.store.api.modules.order.dto;

import noleto.vinicius.a.everything.store.api.modules.order.OrderItem;

import java.math.BigDecimal;
import java.util.UUID;

/** Item como foi comprado. `product_id` null quando o produto saiu do catálogo. */
public record OrderItemResponse(
    UUID id,
    UUID productId,
    UUID variantId,
    String productName,
    String variantLabel,
    String imageUrl,
    BigDecimal unitPrice,
    int quantity,
    BigDecimal lineTotal
) {

    public static OrderItemResponse from(OrderItem item) {
        return new OrderItemResponse(
            item.getId(),
            item.getProductId(),
            item.getVariantId(),
            item.getProductName(),
            item.getVariantLabel(),
            item.getImageUrl(),
            item.getUnitPrice(),
            item.getQuantity(),
            item.lineTotal()
        );
    }
}
