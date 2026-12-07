package noleto.vinicius.a.everything.store.api.modules.product.queries;

import noleto.vinicius.a.everything.store.api.modules.product.ProductLookup;
import noleto.vinicius.a.everything.store.api.modules.product.ProductRepository;
import noleto.vinicius.a.everything.store.api.modules.product.dto.ProductResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Component
@RequiredArgsConstructor
public class GetProductById {

    private final ProductRepository products;

    @Transactional(readOnly = true)
    public ProductResponse handle(UUID productId) {
        return ProductResponse.from(ProductLookup.product(products, productId));
    }
}
