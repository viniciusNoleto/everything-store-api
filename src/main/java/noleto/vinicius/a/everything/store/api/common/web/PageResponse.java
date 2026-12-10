package noleto.vinicius.a.everything.store.api.common.web;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import java.util.List;

/** Página de resultados. `page` começa em 1. */
public record PageResponse<T>(List<T> items, int page, int size, long totalItems, int totalPages) {

    /** Página pedida pelo cliente (`page` a partir de 1), presa entre 1 e `maxSize` itens. */
    public static PageRequest request(int page, int size, int maxSize) {
        return PageRequest.of(Math.max(page, 1) - 1, Math.clamp(size, 1, maxSize));
    }

    public static <T> PageResponse<T> from(Page<T> page) {
        return new PageResponse<>(
            page.getContent(),
            page.getNumber() + 1,
            page.getSize(),
            page.getTotalElements(),
            page.getTotalPages()
        );
    }
}
