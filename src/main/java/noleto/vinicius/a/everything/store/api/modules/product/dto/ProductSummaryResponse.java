package noleto.vinicius.a.everything.store.api.modules.product.dto;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Item da vitrine: faixa de preço, estoque disponível somado das variantes e a capa (primeira imagem da primeira variante que
 * tem imagem; null quando nenhuma tem).
 */
public record ProductSummaryResponse(
    UUID id,
    String name,
    String imageUrl,
    BigDecimal minPrice,
    BigDecimal maxPrice,
    long totalStock,
    long variantCount,
    boolean inStock
) {

    /** Usado pela consulta JPQL da vitrine. */
    public ProductSummaryResponse(
        UUID id,
        String name,
        String imageUrl,
        BigDecimal minPrice,
        BigDecimal maxPrice,
        Long totalStock,
        Long variantCount
    ) {
        this(id, name, imageUrl, minPrice, maxPrice, totalStock, variantCount, totalStock > 0);
    }
}
