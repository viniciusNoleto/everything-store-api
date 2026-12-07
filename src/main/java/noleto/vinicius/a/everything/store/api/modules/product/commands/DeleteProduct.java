package noleto.vinicius.a.everything.store.api.modules.product.commands;

import noleto.vinicius.a.everything.store.api.common.exception.ApiException;
import noleto.vinicius.a.everything.store.api.modules.product.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/** Exclui o produto com atributos, opções e variantes. */
@Component
@RequiredArgsConstructor
public class DeleteProduct {

    private final ProductRepository products;

    @Transactional
    public void handle(UUID productId) {
        if (!products.existsById(productId)) {
            throw ApiException.notFound("Produto não encontrado.");
        }

        products.deleteById(productId);
    }
}
