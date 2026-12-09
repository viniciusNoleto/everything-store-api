package noleto.vinicius.a.everything.store.api.modules.order.dto;

import noleto.vinicius.a.everything.store.api.modules.fulfillment.FulfillmentMethod;
import noleto.vinicius.a.everything.store.api.modules.fulfillment.FulfillmentStatus;
import noleto.vinicius.a.everything.store.api.modules.fulfillment.dto.PickupPointResponse;
import noleto.vinicius.a.everything.store.api.modules.order.Order;

/** Como o pedido chega ao cliente e onde ele está no caminho. `pickup_point` só na retirada. */
public record OrderFulfillmentResponse(FulfillmentMethod method, FulfillmentStatus status, PickupPointResponse pickupPoint) {

    public static OrderFulfillmentResponse from(Order order) {
        return new OrderFulfillmentResponse(
            order.getFulfillmentMethod(),
            order.getFulfillmentStatus(),
            order.getPickupPoint() == null ? null : PickupPointResponse.from(order.getPickupPoint())
        );
    }
}
