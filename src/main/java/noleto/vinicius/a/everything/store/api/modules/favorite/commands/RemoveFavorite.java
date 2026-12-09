package noleto.vinicius.a.everything.store.api.modules.favorite.commands;

import noleto.vinicius.a.everything.store.api.modules.favorite.FavoriteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/** Tira o produto dos favoritos (idempotente: tirar o que não está lá não é erro). */
@Component
@RequiredArgsConstructor
public class RemoveFavorite {

    private final FavoriteRepository favorites;

    @Transactional
    public void handle(Long userId, UUID productId) {
        favorites.remove(userId, productId);
    }
}
