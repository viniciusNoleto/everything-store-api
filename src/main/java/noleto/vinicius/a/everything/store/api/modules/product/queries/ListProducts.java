package noleto.vinicius.a.everything.store.api.modules.product.queries;

import noleto.vinicius.a.everything.store.api.common.web.PageResponse;
import noleto.vinicius.a.everything.store.api.modules.product.ProductRepository;
import noleto.vinicius.a.everything.store.api.modules.product.dto.ProductSummaryResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/** Vitrine paginada (com estoque antes, mais novos primeiro), com busca opcional pelo nome. */
@Component
@RequiredArgsConstructor
public class ListProducts {

    public static final int MAX_PAGE_SIZE = 100;

    private final ProductRepository products;

    @Transactional(readOnly = true)
    public PageResponse<ProductSummaryResponse> handle(String search, int page, int size) {
        int safePage = Math.max(page, 1) - 1;
        int safeSize = Math.clamp(size, 1, MAX_PAGE_SIZE);

        return PageResponse.from(products.findSummaries(pattern(search), PageRequest.of(safePage, safeSize)));
    }

    private static String pattern(String search) {
        if (search == null || search.isBlank()) {
            return "%";
        }

        String escaped = search.trim().toLowerCase(Locale.ROOT)
            .replace("!", "!!")
            .replace("%", "!%")
            .replace("_", "!_");

        return "%" + escaped + "%";
    }
}
