package noleto.vinicius.a.everything.store.api.modules.product.dto;

import java.math.BigDecimal;
import java.util.UUID;

/** Item da vitrine: faixa de preço e estoque somado das variantes. */
public record ProductSummaryResponse(
    UUID id,
    String name,
    BigDecimal minPrice,
    BigDecimal maxPrice,
    long totalStock,
    long variantCount,
    boolean inStock
) {

    /** Usado pela consulta JPQL da vitrine. */
    public ProductSummaryResponse(UUID id, String name, BigDecimal minPrice, BigDecimal maxPrice, Long totalStock, Long variantCount) {
        this(id, name, minPrice, maxPrice, totalStock, variantCount, totalStock > 0);
    }
}
