package noleto.vinicius.a.everything.store.api.modules.product.queries;

import noleto.vinicius.a.everything.store.api.common.web.PageResponse;
import noleto.vinicius.a.everything.store.api.modules.product.ProductRepository;
import noleto.vinicius.a.everything.store.api.modules.product.dto.ProductSummaryResponse;
import lombok.RequiredArgsConstructor;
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
        return PageResponse.from(products.findSummaries(pattern(search), PageResponse.request(page, size, MAX_PAGE_SIZE)));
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
