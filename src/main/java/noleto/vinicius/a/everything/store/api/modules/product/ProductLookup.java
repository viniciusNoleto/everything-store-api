package noleto.vinicius.a.everything.store.api.modules.product;

import noleto.vinicius.a.everything.store.api.common.exception.ApiException;

import java.util.UUID;

/** Buscas por ID dentro de um produto já carregado, com o 404 de cada caso. */
public final class ProductLookup {

    private ProductLookup() {
    }

    public static Product product(ProductRepository products, UUID productId) {
        return products.findById(productId).orElseThrow(() -> ApiException.notFound("Produto não encontrado."));
    }

    public static ProductVariant variant(Product product, UUID variantId) {
        return product.getVariants().stream()
            .filter(candidate -> candidate.getId().equals(variantId))
            .findFirst()
            .orElseThrow(() -> ApiException.notFound("Variante não encontrada."));
    }

    public static ProductAttribute attribute(Product product, UUID attributeId) {
        return product.getAttributes().stream()
            .filter(candidate -> candidate.getId().equals(attributeId))
            .findFirst()
            .orElseThrow(() -> ApiException.notFound("Atributo não encontrado."));
    }
}
