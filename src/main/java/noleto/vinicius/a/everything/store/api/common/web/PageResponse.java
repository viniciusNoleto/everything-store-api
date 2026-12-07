package noleto.vinicius.a.everything.store.api.common.web;

import org.springframework.data.domain.Page;

import java.util.List;

/** Página de resultados. `page` começa em 1. */
public record PageResponse<T>(List<T> items, int page, int size, long totalItems, int totalPages) {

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
