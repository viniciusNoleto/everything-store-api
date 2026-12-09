package noleto.vinicius.a.everything.store.api.modules.fulfillment.dto;

import noleto.vinicius.a.everything.store.api.modules.fulfillment.FulfillmentMethod;

import java.math.BigDecimal;
import java.util.List;

/**
 * Uma forma de receber o pedido no checkout. Indisponível → `available` false e o motivo em `unavailable_reason`
 * (pt-BR, para a tela). `price` null quando ainda não há preço; `pickup_points` só na retirada.
 */
public record FulfillmentOptionResponse(
    FulfillmentMethod method,
    boolean available,
    String unavailableReason,
    BigDecimal price,
    List<PickupPointResponse> pickupPoints
) {
}
