package noleto.vinicius.a.everything.store.api.modules.fulfillment.dto;

import noleto.vinicius.a.everything.store.api.modules.fulfillment.PickupPoint;

import java.util.UUID;

/** Endereço da loja para retirada. `postal_code` só com dígitos; `ready_in_days`: dias úteis após o pagamento. */
public record PickupPointResponse(
    UUID id,
    String name,
    String street,
    String number,
    String complement,
    String district,
    String city,
    String state,
    String postalCode,
    String openingHours,
    int readyInDays
) {

    public static PickupPointResponse from(PickupPoint point) {
        return new PickupPointResponse(
            point.getId(),
            point.getName(),
            point.getStreet(),
            point.getNumber(),
            point.getComplement(),
            point.getDistrict(),
            point.getCity(),
            point.getState(),
            point.getPostalCode(),
            point.getOpeningHours(),
            point.getReadyInDays()
        );
    }
}
