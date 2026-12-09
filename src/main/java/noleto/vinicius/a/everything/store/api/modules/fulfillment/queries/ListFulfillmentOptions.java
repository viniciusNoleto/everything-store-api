package noleto.vinicius.a.everything.store.api.modules.fulfillment.queries;

import noleto.vinicius.a.everything.store.api.modules.fulfillment.FulfillmentMethod;
import noleto.vinicius.a.everything.store.api.modules.fulfillment.FulfillmentProperties;
import noleto.vinicius.a.everything.store.api.modules.fulfillment.PickupPointRepository;
import noleto.vinicius.a.everything.store.api.modules.fulfillment.dto.FulfillmentOptionResponse;
import noleto.vinicius.a.everything.store.api.modules.fulfillment.dto.PickupPointResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/** Formas de entrega do checkout: retirada (grátis, nas lojas ativas) e entrega em casa (desligada por enquanto). */
@Component
@RequiredArgsConstructor
public class ListFulfillmentOptions {

    public static final String DELIVERY_UNAVAILABLE = "A entrega em casa está temporariamente indisponível. Por enquanto, retire o pedido na loja.";
    public static final String PICKUP_UNAVAILABLE = "Nenhuma loja disponível para retirada no momento.";

    private final PickupPointRepository pickupPoints;
    private final FulfillmentProperties properties;

    @Transactional(readOnly = true)
    public List<FulfillmentOptionResponse> handle() {
        List<PickupPointResponse> points = pickupPoints.findActive().stream().map(PickupPointResponse::from).toList();

        return List.of(
            new FulfillmentOptionResponse(
                FulfillmentMethod.PICKUP,
                !points.isEmpty(),
                points.isEmpty() ? PICKUP_UNAVAILABLE : null,
                BigDecimal.ZERO.setScale(2),
                points
            ),
            new FulfillmentOptionResponse(
                FulfillmentMethod.DELIVERY,
                properties.deliveryEnabled(),
                properties.deliveryEnabled() ? null : DELIVERY_UNAVAILABLE,
                null,
                List.of()
            )
        );
    }
}
