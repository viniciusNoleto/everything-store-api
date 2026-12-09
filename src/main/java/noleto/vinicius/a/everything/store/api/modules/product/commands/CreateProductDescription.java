package noleto.vinicius.a.everything.store.api.modules.product.commands;

import lombok.RequiredArgsConstructor;
import noleto.vinicius.a.everything.store.api.modules.product.Product;
import noleto.vinicius.a.everything.store.api.modules.product.ProductDescription;
import noleto.vinicius.a.everything.store.api.modules.product.ProductDescriptionRepository;
import noleto.vinicius.a.everything.store.api.modules.product.ProductDescriptions;
import noleto.vinicius.a.everything.store.api.modules.product.ProductLookup;
import noleto.vinicius.a.everything.store.api.modules.product.ProductRepository;
import noleto.vinicius.a.everything.store.api.modules.product.dto.ProductDescriptionRequest;
import noleto.vinicius.a.everything.store.api.modules.product.dto.ProductDescriptionResponse;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Component
@RequiredArgsConstructor
public class CreateProductDescription {

    private final ProductRepository products;
    private final ProductDescriptionRepository descriptions;

    @Transactional
    public ProductDescriptionResponse handle(UUID productId, ProductDescriptionRequest request) {
        Product product = ProductLookup.product(products, productId);

        ProductDescription description = new ProductDescription(product.getId());
        UpdateProductDescription.fill(description, request);
        descriptions.saveAndFlush(description);

        ProductDescriptions.assignVariants(product, description.getId(), request.variantIds());
        products.flush();

        return ProductDescriptionResponse.from(description, product);
    }
}
