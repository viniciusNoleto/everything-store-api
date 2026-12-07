package noleto.vinicius.a.everything.store.api.modules.product.dto;

import noleto.vinicius.a.everything.store.api.modules.product.ProductAttributeOption;

import java.util.UUID;

public record OptionResponse(UUID id, String label) {

    public static OptionResponse from(ProductAttributeOption option) {
        return new OptionResponse(option.getId(), option.getLabel());
    }
}
