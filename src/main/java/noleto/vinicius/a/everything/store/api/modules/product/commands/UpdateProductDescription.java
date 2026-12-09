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

/** Substitui o conteúdo inteiro; as variantes só mudam quando `variant_ids` vem. */
@Component
@RequiredArgsConstructor
public class UpdateProductDescription {

    private final ProductRepository products;
    private final ProductDescriptionRepository descriptions;

    @Transactional
    public ProductDescriptionResponse handle(UUID productId, UUID descriptionId, ProductDescriptionRequest request) {
        Product product = ProductLookup.product(products, productId);
        ProductDescription description = ProductDescriptions.find(descriptions, productId, descriptionId);

        fill(description, request);
        ProductDescriptions.assignVariants(product, description.getId(), request.variantIds());
        products.flush();

        return ProductDescriptionResponse.from(description, product);
    }

    static void fill(ProductDescription description, ProductDescriptionRequest request) {
        description.replaceContent(
            request.title(),
            request.highlights(),
            request.sections(),
            request.specifications(),
            request.packageContents(),
            request.warranty(),
            request.weightGrams()
        );
    }
}
