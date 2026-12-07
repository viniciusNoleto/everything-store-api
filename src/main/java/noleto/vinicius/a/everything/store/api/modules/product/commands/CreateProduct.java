package noleto.vinicius.a.everything.store.api.modules.product.commands;

import noleto.vinicius.a.everything.store.api.common.exception.ApiException;
import noleto.vinicius.a.everything.store.api.modules.product.Product;
import noleto.vinicius.a.everything.store.api.modules.product.ProductAttribute;
import noleto.vinicius.a.everything.store.api.modules.product.ProductRepository;
import noleto.vinicius.a.everything.store.api.modules.product.ProductVariant;
import noleto.vinicius.a.everything.store.api.modules.product.ProductVariantRepository;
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
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Cria o produto com atributos, opções e variantes de uma vez. Cada variante escolhe uma opção de cada
 * atributo (por nome e rótulo); SKU e combinação não se repetem (SKU é único em toda a loja).
 */
@Component
@RequiredArgsConstructor
public class CreateProduct {

    private final ProductRepository products;
    private final ProductVariantRepository variants;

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
        Set<String> skus = new HashSet<>();
        List<ProductVariant> newVariants = new ArrayList<>();

        for (NewVariantRequest variantRequest : request.variants()) {
            Map<UUID, UUID> chosen = VariantAttributes.resolveByName(product.getAttributes(), variantRequest.attributes());
            String sku = variantRequest.sku().trim();

            if (!combinations.add(chosen)) {
                throw ApiException.unprocessable("Combinação de opções repetida: " + variantRequest.attributes() + ".");
            }

            if (!skus.add(sku.toLowerCase(Locale.ROOT))) {
                throw ApiException.unprocessable("SKU repetido: " + sku + ".");
            }

            newVariants.add(new ProductVariant(sku, chosen, variantRequest.price(), variantRequest.stock()));
        }

        // Antes de anexar as variantes: a consulta dá flush automático e acharia os SKUs delas mesmas.
        List<String> taken = variants.findTakenSkus(skus);

        if (!taken.isEmpty()) {
            throw ApiException.conflict("SKU já usado por outra variante: " + String.join(", ", taken) + ".");
        }

        newVariants.forEach(product::addVariant);

        products.flush();

        return ProductResponse.from(product);
    }
}
