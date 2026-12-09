package noleto.vinicius.a.everything.store.api.modules.product;

import noleto.vinicius.a.everything.store.api.common.exception.ApiException;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Busca de uma descrição do produto (com o 404) e a troca das variantes que a usam. */
public final class ProductDescriptions {

    private ProductDescriptions() {
    }

    public static ProductDescription find(ProductDescriptionRepository descriptions, UUID productId, UUID descriptionId) {
        return descriptions.findByIdAndProductId(descriptionId, productId)
            .orElseThrow(() -> ApiException.notFound("Descrição não encontrada."));
    }

    /**
     * As variantes de `variantIds` passam a usar a descrição; as que a usavam e não estão na lista ficam sem.
     * `null` não mexe em nada. ID que não é variante do produto → 422.
     */
    public static void assignVariants(Product product, UUID descriptionId, List<UUID> variantIds) {
        if (variantIds == null) {
            return;
        }

        Set<UUID> chosen = new HashSet<>(variantIds);
        Set<UUID> known = new HashSet<>(product.getVariants().stream().map(ProductVariant::getId).toList());

        if (!known.containsAll(chosen)) {
            throw ApiException.unprocessable("Só variantes do próprio produto usam a descrição.");
        }

        for (ProductVariant variant : product.getVariants()) {
            if (chosen.contains(variant.getId())) {
                variant.setDescriptionId(descriptionId);
            } else if (Objects.equals(variant.getDescriptionId(), descriptionId)) {
                variant.setDescriptionId(null);
            }
        }
    }
}
