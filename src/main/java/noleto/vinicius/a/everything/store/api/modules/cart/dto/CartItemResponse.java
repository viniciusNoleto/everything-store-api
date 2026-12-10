package noleto.vinicius.a.everything.store.api.modules.cart.dto;

import noleto.vinicius.a.everything.store.api.modules.cart.CartItem;
import noleto.vinicius.a.everything.store.api.modules.product.ProductVariant;
import noleto.vinicius.a.everything.store.api.modules.product.VariantDescription;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Item do carrinho com o preço atual da variante. `available`: o estoque de agora cobre a quantidade (senão o checkout
 * recusa); `variant_label` são as opções ("Azul, M"), vazio em produto sem atributos.
 */
public record CartItemResponse(
    UUID variantId,
    UUID productId,
    String productName,
    String variantLabel,
    String imageUrl,
    BigDecimal unitPrice,
    int quantity,
    int stock,
    boolean available,
    BigDecimal lineTotal
) {

    public static CartItemResponse from(CartItem item) {
        ProductVariant variant = item.getVariant();

        return new CartItemResponse(
            variant.getId(),
            variant.getProduct().getId(),
            variant.getProduct().getName(),
            VariantDescription.label(variant),
            VariantDescription.imageUrl(variant),
            variant.getPrice(),
            item.getQuantity(),
            variant.getAvailableStock(),
            variant.getAvailableStock() >= item.getQuantity(),
            variant.getPrice().multiply(BigDecimal.valueOf(item.getQuantity()))
        );
    }
}
