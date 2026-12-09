package noleto.vinicius.a.everything.store.api.modules.favorite.queries;

import noleto.vinicius.a.everything.store.api.common.web.PageResponse;
import noleto.vinicius.a.everything.store.api.modules.favorite.FavoriteRepository;
import noleto.vinicius.a.everything.store.api.modules.product.dto.ProductSummaryResponse;
import noleto.vinicius.a.everything.store.api.modules.product.queries.ListProducts;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Favoritos do usuário, paginados como a vitrine (com estoque antes, mais recentes primeiro). */
@Component
@RequiredArgsConstructor
public class ListFavorites {

    private final FavoriteRepository favorites;

    @Transactional(readOnly = true)
    public PageResponse<ProductSummaryResponse> handle(Long userId, int page, int size) {
        int safePage = Math.max(page, 1) - 1;
        int safeSize = Math.clamp(size, 1, ListProducts.MAX_PAGE_SIZE);

        return PageResponse.from(favorites.findSummaries(userId, PageRequest.of(safePage, safeSize)));
    }
}
