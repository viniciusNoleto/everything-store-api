package noleto.vinicius.a.everything.store.api.modules.cart.dto;

import jakarta.validation.constraints.Max;
import noleto.vinicius.a.everything.store.api.modules.cart.CartItem;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/** Soma `quantity` ao que já está no carrinho (1 se não vier). */
public record AddCartItemRequest(@NotNull UUID variantId, @Min(1) @Max(CartItem.MAX_QUANTITY) Integer quantity) {
}
