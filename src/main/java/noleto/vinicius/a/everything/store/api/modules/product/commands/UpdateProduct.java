package noleto.vinicius.a.everything.store.api.modules.product.commands;

import noleto.vinicius.a.everything.store.api.modules.product.Product;
import noleto.vinicius.a.everything.store.api.modules.product.ProductLookup;
import noleto.vinicius.a.everything.store.api.modules.product.ProductRepository;
import noleto.vinicius.a.everything.store.api.modules.product.dto.ProductResponse;
import noleto.vinicius.a.everything.store.api.modules.product.dto.UpdateProductRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Edita o nome. Os atributos ficam fixos (mudar os eixos invalidaria as variantes existentes);
 * opções novas entram por {@link AddAttributeOption}.
 */
@Component
@RequiredArgsConstructor
public class UpdateProduct {

    private final ProductRepository products;

    @Transactional
    public ProductResponse handle(UUID productId, UpdateProductRequest request) {
        Product product = ProductLookup.product(products, productId);

        product.setName(request.name().trim());
        products.flush();

        return ProductResponse.from(product);
    }
}
