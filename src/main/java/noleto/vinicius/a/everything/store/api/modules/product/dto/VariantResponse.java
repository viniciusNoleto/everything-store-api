package noleto.vinicius.a.everything.store.api.modules.product.dto;

import noleto.vinicius.a.everything.store.api.modules.product.ProductAttribute;
import noleto.vinicius.a.everything.store.api.modules.product.ProductVariant;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** `attributes`: ID do atributo → ID da opção escolhida, na ordem dos atributos do produto. */
public record VariantResponse(UUID id, String sku, Map<UUID, UUID> attributes, BigDecimal price, int stock) {

    public static VariantResponse from(ProductVariant variant) {
        Map<UUID, UUID> attributes = new LinkedHashMap<>();

        for (ProductAttribute attribute : variant.getProduct().getAttributes()) {
            UUID optionId = variant.getAttributes().get(attribute.getId());

            if (optionId != null) {
                attributes.put(attribute.getId(), optionId);
            }
        }

        return new VariantResponse(variant.getId(), variant.getSku(), attributes, variant.getPrice(), variant.getStock());
    }
}
