package noleto.vinicius.a.everything.store.api.modules.product.commands;

import noleto.vinicius.a.everything.store.api.common.exception.ApiException;
import noleto.vinicius.a.everything.store.api.modules.product.Product;
import noleto.vinicius.a.everything.store.api.modules.product.ProductAttribute;
import noleto.vinicius.a.everything.store.api.modules.product.ProductAttributeOption;
import noleto.vinicius.a.everything.store.api.modules.product.ProductLookup;
import noleto.vinicius.a.everything.store.api.modules.product.ProductRepository;
import noleto.vinicius.a.everything.store.api.modules.product.VariantAttributes;
import noleto.vinicius.a.everything.store.api.modules.product.dto.OptionRequest;
import noleto.vinicius.a.everything.store.api.modules.product.dto.OptionResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/** Nova opção no fim de um atributo existente (ex.: Cor ganha Verde), para depois criar variantes com ela. */
@Component
@RequiredArgsConstructor
public class AddAttributeOption {

    private final ProductRepository products;

    @Transactional
    public OptionResponse handle(UUID productId, UUID attributeId, OptionRequest request) {
        Product product = ProductLookup.product(products, productId);
        ProductAttribute attribute = ProductLookup.attribute(product, attributeId);
        String label = request.label().trim();

        boolean duplicated = attribute.getOptions().stream()
            .anyMatch(option -> VariantAttributes.key(option.getLabel()).equals(VariantAttributes.key(label)));

        if (duplicated) {
            throw ApiException.conflict("O atributo \"" + attribute.getName() + "\" já tem a opção " + label + ".");
        }

        ProductAttributeOption option = attribute.addOption(label);
        products.flush();

        return OptionResponse.from(option);
    }
}
