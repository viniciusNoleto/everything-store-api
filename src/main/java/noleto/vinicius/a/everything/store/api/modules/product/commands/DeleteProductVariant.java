package noleto.vinicius.a.everything.store.api.modules.product.commands;

import noleto.vinicius.a.everything.store.api.common.exception.ApiException;
import noleto.vinicius.a.everything.store.api.modules.product.Product;
import noleto.vinicius.a.everything.store.api.modules.product.ProductLookup;
import noleto.vinicius.a.everything.store.api.modules.product.ProductRepository;
import noleto.vinicius.a.everything.store.api.modules.product.ProductVariant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Remove uma variante. A última não sai: produto sem variante não tem o que vender (exclua o produto).
 */
@Component
@RequiredArgsConstructor
public class DeleteProductVariant {

    private final ProductRepository products;

    @Transactional
    public void handle(UUID productId, UUID variantId) {
        Product product = ProductLookup.product(products, productId);
        ProductVariant variant = ProductLookup.variant(product, variantId);

        if (product.getVariants().size() == 1) {
            throw ApiException.unprocessable("O produto precisa de ao menos uma variante; exclua o produto.");
        }

        product.removeVariant(variant);
    }
}
