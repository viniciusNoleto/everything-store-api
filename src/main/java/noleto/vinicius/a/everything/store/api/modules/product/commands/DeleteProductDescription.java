package noleto.vinicius.a.everything.store.api.modules.product.commands;

import lombok.RequiredArgsConstructor;
import noleto.vinicius.a.everything.store.api.modules.product.Product;
import noleto.vinicius.a.everything.store.api.modules.product.ProductDescription;
import noleto.vinicius.a.everything.store.api.modules.product.ProductDescriptionRepository;
import noleto.vinicius.a.everything.store.api.modules.product.ProductDescriptions;
import noleto.vinicius.a.everything.store.api.modules.product.ProductLookup;
import noleto.vinicius.a.everything.store.api.modules.product.ProductRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/** Apaga a descrição; as variantes que a usavam ficam sem. */
@Component
@RequiredArgsConstructor
public class DeleteProductDescription {

    private final ProductRepository products;
    private final ProductDescriptionRepository descriptions;

    @Transactional
    public void handle(UUID productId, UUID descriptionId) {
        Product product = ProductLookup.product(products, productId);
        ProductDescription description = ProductDescriptions.find(descriptions, productId, descriptionId);

        // Solta as variantes antes: a FK faria o mesmo no banco, mas as entidades carregadas ficariam com o ID velho.
        ProductDescriptions.assignVariants(product, description.getId(), List.of());
        products.flush();
        descriptions.delete(description);
    }
}
