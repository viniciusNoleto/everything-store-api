package noleto.vinicius.a.everything.store.api.modules.product.commands;

import noleto.vinicius.a.everything.store.api.common.exception.ApiException;
import noleto.vinicius.a.everything.store.api.modules.product.Product;
import noleto.vinicius.a.everything.store.api.modules.product.ProductLookup;
import noleto.vinicius.a.everything.store.api.modules.product.ProductRepository;
import noleto.vinicius.a.everything.store.api.modules.product.ProductVariant;
import noleto.vinicius.a.everything.store.api.modules.product.VariantAttributes;
import noleto.vinicius.a.everything.store.api.modules.product.dto.VariantRequest;
import noleto.vinicius.a.everything.store.api.modules.product.dto.VariantResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;

/** Substitui opções escolhidas, preço e estoque de uma variante; e a galeria, quando `images` vem. */
@Component
@RequiredArgsConstructor
public class UpdateProductVariant {

    private final ProductRepository products;

    @Transactional
    public VariantResponse handle(UUID productId, UUID variantId, VariantRequest request) {
        Product product = ProductLookup.product(products, productId);
        ProductVariant variant = ProductLookup.variant(product, variantId);

        Map<UUID, UUID> chosen = VariantAttributes.validateIds(product.getAttributes(), request.attributes());

        boolean duplicated = product.getVariants().stream()
            .filter(other -> !other.getId().equals(variantId))
            .anyMatch(other -> other.getAttributes().equals(chosen));

        if (duplicated) {
            throw ApiException.conflict("O produto já tem uma variante com essa combinação de opções.");
        }

        variant.replaceAttributes(chosen);
        variant.setPrice(request.price());
        variant.setStock(request.stock());

        if (request.images() != null) {
            variant.replaceImages(request.images());
        }

        products.flush();

        return VariantResponse.from(variant);
    }
}
