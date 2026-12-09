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

/** Nova combinação para um produto existente (ex.: a camiseta Verde P). */
@Component
@RequiredArgsConstructor
public class AddProductVariant {

    private final ProductRepository products;

    @Transactional
    public VariantResponse handle(UUID productId, VariantRequest request) {
        Product product = ProductLookup.product(products, productId);

        if (product.getAttributes().isEmpty()) {
            throw ApiException.unprocessable("Produto sem atributos tem uma única variante.");
        }

        Map<UUID, UUID> chosen = VariantAttributes.validateIds(product.getAttributes(), request.attributes());

        boolean duplicated = product.getVariants().stream().anyMatch(variant -> variant.getAttributes().equals(chosen));

        if (duplicated) {
            throw ApiException.conflict("O produto já tem uma variante com essa combinação de opções.");
        }

        ProductVariant variant = new ProductVariant(chosen, request.price(), request.stock(), CreateProduct.imageUrls(request.images()));
        product.addVariant(variant);
        products.flush();

        return VariantResponse.from(variant);
    }
}
