package noleto.vinicius.a.everything.store.api.modules.cart.dto;

import jakarta.validation.constraints.Max;
import noleto.vinicius.a.everything.store.api.modules.cart.CartItem;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** A quantidade final do item. */
public record UpdateCartItemRequest(@NotNull @Min(1) @Max(CartItem.MAX_QUANTITY) Integer quantity) {
}
