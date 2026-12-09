package noleto.vinicius.a.everything.store.api.modules.cart.dto;

import java.math.BigDecimal;
import java.util.List;

/** O carrinho: `item_count` soma as quantidades; `subtotal` é a soma dos itens a preço de hoje. */
public record CartResponse(List<CartItemResponse> items, int itemCount, BigDecimal subtotal, boolean hasUnavailableItems) {

    public static CartResponse of(List<CartItemResponse> items) {
        return new CartResponse(
            items,
            items.stream().mapToInt(CartItemResponse::quantity).sum(),
            items.stream().map(CartItemResponse::lineTotal).reduce(BigDecimal.ZERO, BigDecimal::add),
            items.stream().anyMatch(item -> !item.available())
        );
    }
}
