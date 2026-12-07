package noleto.vinicius.a.everything.store.api.modules.product.commands;

import noleto.vinicius.a.everything.store.api.common.exception.ApiException;
import noleto.vinicius.a.everything.store.api.modules.product.Product;
import noleto.vinicius.a.everything.store.api.modules.product.ProductLookup;
import noleto.vinicius.a.everything.store.api.modules.product.ProductRepository;
import noleto.vinicius.a.everything.store.api.modules.product.ProductVariant;
import noleto.vinicius.a.everything.store.api.modules.product.ProductVariantRepository;
import noleto.vinicius.a.everything.store.api.modules.product.VariantAttributes;
import noleto.vinicius.a.everything.store.api.modules.product.dto.VariantRequest;
import noleto.vinicius.a.everything.store.api.modules.product.dto.VariantResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Substitui SKU, opções escolhidas, preço e estoque de uma variante. */
@Component
@RequiredArgsConstructor
public class UpdateProductVariant {

    private final ProductRepository products;
    private final ProductVariantRepository variants;

    @Transactional
    public VariantResponse handle(UUID productId, UUID variantId, VariantRequest request) {
        Product product = ProductLookup.product(products, productId);
        ProductVariant variant = ProductLookup.variant(product, variantId);

        Map<UUID, UUID> chosen = VariantAttributes.validateIds(product.getAttributes(), request.attributes());
        String sku = request.sku().trim();

        boolean duplicated = product.getVariants().stream()
            .filter(other -> !other.getId().equals(variantId))
            .anyMatch(other -> other.getAttributes().equals(chosen));

        if (duplicated) {
            throw ApiException.conflict("O produto já tem uma variante com essa combinação de opções.");
        }

        if (!variants.findTakenSkus(List.of(sku.toLowerCase(Locale.ROOT)), variantId).isEmpty()) {
            throw ApiException.conflict("SKU já usado por outra variante: " + sku + ".");
        }

        variant.setSku(sku);
        variant.replaceAttributes(chosen);
        variant.setPrice(request.price());
        variant.setStock(request.stock());
        products.flush();

        return VariantResponse.from(variant);
    }
}
