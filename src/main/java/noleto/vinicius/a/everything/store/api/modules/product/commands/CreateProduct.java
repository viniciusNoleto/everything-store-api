package noleto.vinicius.a.everything.store.api.modules.product.commands;

import noleto.vinicius.a.everything.store.api.common.exception.ApiException;
import noleto.vinicius.a.everything.store.api.modules.product.Product;
import noleto.vinicius.a.everything.store.api.modules.product.ProductAttribute;
import noleto.vinicius.a.everything.store.api.modules.product.ProductRepository;
import noleto.vinicius.a.everything.store.api.modules.product.ProductVariant;
import noleto.vinicius.a.everything.store.api.modules.product.VariantAttributes;
import noleto.vinicius.a.everything.store.api.modules.product.dto.AttributeRequest;
import noleto.vinicius.a.everything.store.api.modules.product.dto.CreateProductRequest;
import noleto.vinicius.a.everything.store.api.modules.product.dto.NewVariantRequest;
import noleto.vinicius.a.everything.store.api.modules.product.dto.ProductResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Cria o produto com atributos, opções e variantes de uma vez. Cada variante escolhe uma opção de cada
 * atributo (por nome e rótulo); a combinação não se repete no produto.
 */
@Component
@RequiredArgsConstructor
public class CreateProduct {

    private final ProductRepository products;

    @Transactional
    public ProductResponse handle(CreateProductRequest request) {
        List<AttributeRequest> attributes = VariantAttributes.normalizeAttributes(request.attributes());

        if (attributes.isEmpty() && request.variants().size() > 1) {
            throw ApiException.unprocessable("Produto sem atributos tem uma única variante.");
        }

        Product product = new Product(request.name().trim());

        for (AttributeRequest attributeRequest : attributes) {
            ProductAttribute attribute = product.addAttribute(attributeRequest.name());
            attributeRequest.options().forEach(attribute::addOption);
        }

        // persist já gera os UUIDs de atributos e opções, que as variantes referenciam.
        products.save(product);

        Set<Map<UUID, UUID>> combinations = new HashSet<>();
        List<ProductVariant> newVariants = new ArrayList<>();

        for (NewVariantRequest variantRequest : request.variants()) {
            Map<UUID, UUID> chosen = VariantAttributes.resolveByName(product.getAttributes(), variantRequest.attributes());

            if (!combinations.add(chosen)) {
                throw ApiException.unprocessable("Combinação de opções repetida: " + variantRequest.attributes() + ".");
            }

            newVariants.add(new ProductVariant(chosen, variantRequest.price(), variantRequest.stock(), imageUrls(variantRequest.images())));
        }

        newVariants.forEach(product::addVariant);

        products.flush();

        return ProductResponse.from(product);
    }

    static List<String> imageUrls(List<String> images) {
        return images == null ? List.of() : images;
    }
}
