package noleto.vinicius.a.everything.store.api.modules.product.queries;

import lombok.RequiredArgsConstructor;
import noleto.vinicius.a.everything.store.api.modules.product.ProductDescriptionRepository;
import noleto.vinicius.a.everything.store.api.modules.product.ProductDescriptions;
import noleto.vinicius.a.everything.store.api.modules.product.ProductLookup;
import noleto.vinicius.a.everything.store.api.modules.product.ProductRepository;
import noleto.vinicius.a.everything.store.api.modules.product.dto.ProductDescriptionResponse;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Component
@RequiredArgsConstructor
public class GetProductDescription {

    private final ProductRepository products;
    private final ProductDescriptionRepository descriptions;

    @Transactional(readOnly = true)
    public ProductDescriptionResponse handle(UUID productId, UUID descriptionId) {
        var product = ProductLookup.product(products, productId);
        return ProductDescriptionResponse.from(ProductDescriptions.find(descriptions, productId, descriptionId), product);
    }
}
