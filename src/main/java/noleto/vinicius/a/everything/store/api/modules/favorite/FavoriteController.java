package noleto.vinicius.a.everything.store.api.modules.favorite;

import noleto.vinicius.a.everything.store.api.common.security.AuthUser;
import noleto.vinicius.a.everything.store.api.common.security.Authenticated;
import noleto.vinicius.a.everything.store.api.common.security.CurrentUser;
import noleto.vinicius.a.everything.store.api.common.web.PageResponse;
import noleto.vinicius.a.everything.store.api.modules.favorite.commands.AddFavorite;
import noleto.vinicius.a.everything.store.api.modules.favorite.commands.RemoveFavorite;
import noleto.vinicius.a.everything.store.api.modules.favorite.queries.ListFavoriteProductIds;
import noleto.vinicius.a.everything.store.api.modules.favorite.queries.ListFavorites;
import noleto.vinicius.a.everything.store.api.modules.product.dto.ProductSummaryResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Favoritos do usuário logado. Favoritar e desfavoritar são idempotentes (PUT/DELETE no mesmo recurso). */
@Authenticated
@RestController
@RequestMapping("/api/favorites")
@RequiredArgsConstructor
public class FavoriteController {

    private final ListFavorites listFavorites;
    private final ListFavoriteProductIds listFavoriteProductIds;
    private final AddFavorite addFavorite;
    private final RemoveFavorite removeFavorite;

    @GetMapping
    public PageResponse<ProductSummaryResponse> index(
        @CurrentUser AuthUser user,
        @RequestParam(defaultValue = "1") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return listFavorites.handle(user.id(), page, size);
    }

    @GetMapping("/ids")
    public List<UUID> ids(@CurrentUser AuthUser user) {
        return listFavoriteProductIds.handle(user.id());
    }

    @PutMapping("/{productId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void store(@CurrentUser AuthUser user, @PathVariable UUID productId) {
        addFavorite.handle(user.id(), productId);
    }

    @DeleteMapping("/{productId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void destroy(@CurrentUser AuthUser user, @PathVariable UUID productId) {
        removeFavorite.handle(user.id(), productId);
    }
}
