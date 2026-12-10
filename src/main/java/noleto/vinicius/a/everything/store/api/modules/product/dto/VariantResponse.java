package noleto.vinicius.a.everything.store.api.modules.product.dto;

import noleto.vinicius.a.everything.store.api.modules.product.ProductAttribute;
import noleto.vinicius.a.everything.store.api.modules.product.ProductVariant;

import java.math.BigDecimal;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * `attributes`: ID do atributo → ID da opção escolhida, na ordem dos atributos do produto. `images`: a galeria da
 * variante, na ordem de exibição (vazia quando não tem). `stock`: o disponível para venda (físico menos reservas). `description_id`: a descrição longa, buscada à parte em
 * `GET /api/products/{id}/descriptions/{descriptionId}` (null quando a variante não tem).
 */
public record VariantResponse(
    UUID id,
    Map<UUID, UUID> attributes,
    BigDecimal price,
    int stock,
    List<ImageResponse> images,
    UUID descriptionId
) {

    public static VariantResponse from(ProductVariant variant) {
        Map<UUID, UUID> attributes = new LinkedHashMap<>();

        for (ProductAttribute attribute : variant.getProduct().getAttributes()) {
            UUID optionId = variant.getAttributes().get(attribute.getId());

            if (optionId != null) {
                attributes.put(attribute.getId(), optionId);
            }
        }

        return new VariantResponse(
            variant.getId(),
            attributes,
            variant.getPrice(),
            variant.getAvailableStock(),
            variant.getImages().stream().map(ImageResponse::from).toList(),
            variant.getDescriptionId()
        );
    }
}
