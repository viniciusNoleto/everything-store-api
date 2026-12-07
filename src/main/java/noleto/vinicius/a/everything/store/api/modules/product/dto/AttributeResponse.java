package noleto.vinicius.a.everything.store.api.modules.product.dto;

import noleto.vinicius.a.everything.store.api.modules.product.ProductAttribute;

import java.util.List;
import java.util.UUID;

public record AttributeResponse(UUID id, String name, int position, List<OptionResponse> options) {

    public static AttributeResponse from(ProductAttribute attribute) {
        return new AttributeResponse(
            attribute.getId(),
            attribute.getName(),
            attribute.getPosition(),
            attribute.getOptions().stream().map(OptionResponse::from).toList()
        );
    }
}
