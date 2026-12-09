package noleto.vinicius.a.everything.store.api.modules.favorite.commands;

import noleto.vinicius.a.everything.store.api.common.exception.ApiException;
import noleto.vinicius.a.everything.store.api.modules.favorite.FavoriteRepository;
import noleto.vinicius.a.everything.store.api.modules.product.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/** Favorita o produto (idempotente). 404 se o produto não existe. */
@Component
@RequiredArgsConstructor
public class AddFavorite {

    private final FavoriteRepository favorites;
    private final ProductRepository products;

    @Transactional
    public void handle(Long userId, UUID productId) {
        if (!products.existsById(productId)) {
            throw ApiException.notFound("Produto não encontrado.");
        }

        favorites.add(userId, productId);
    }
}
