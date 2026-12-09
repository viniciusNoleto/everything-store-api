package noleto.vinicius.a.everything.store.api.modules.favorite.queries;

import noleto.vinicius.a.everything.store.api.modules.favorite.FavoriteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/** Só os IDs dos produtos favoritados: o front marca o coração de cada card sem pedir produto a produto. */
@Component
@RequiredArgsConstructor
public class ListFavoriteProductIds {

    private final FavoriteRepository favorites;

    @Transactional(readOnly = true)
    public List<UUID> handle(Long userId) {
        return favorites.findProductIds(userId);
    }
}
