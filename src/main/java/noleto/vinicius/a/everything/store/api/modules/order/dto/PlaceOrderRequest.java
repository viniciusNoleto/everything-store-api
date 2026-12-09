package noleto.vinicius.a.everything.store.api.modules.order.dto;

import jakarta.validation.constraints.NotBlank;

import java.util.UUID;

/** Checkout: a forma de entrega (`pickup` ou `delivery`) e, na retirada, a loja. Os itens vêm do carrinho. */
public record PlaceOrderRequest(@NotBlank String fulfillmentMethod, UUID pickupPointId) {
}
