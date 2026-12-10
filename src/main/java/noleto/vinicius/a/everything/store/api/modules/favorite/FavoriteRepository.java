package noleto.vinicius.a.everything.store.api.modules.favorite;

import noleto.vinicius.a.everything.store.api.modules.product.dto.ProductSummaryResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface FavoriteRepository extends JpaRepository<Favorite, FavoriteId> {

    /** Idempotente: favoritar de novo não muda nada (nem a data). */
    @Modifying
    @Query(
        value = "insert into product_favorites (user_id, product_id) values (:userId, :productId) on conflict do nothing",
        nativeQuery = true
    )
    void add(Long userId, UUID productId);

    /** Idempotente: remover o que não existe não é erro. */
    @Modifying
    @Query("delete from Favorite f where f.id.userId = :userId and f.id.productId = :productId")
    void remove(Long userId, UUID productId);

    @Query("select f.id.productId from Favorite f where f.id.userId = :userId order by f.createdAt desc")
    List<UUID> findProductIds(Long userId);

    /** Os favoritos no mesmo formato da vitrine ({@code ProductRepository#findSummaries}), sem estoque no fim e, em cada grupo, mais recentes primeiro. */
    @Query(
        value = """
            select new noleto.vinicius.a.everything.store.api.modules.product.dto.ProductSummaryResponse(
                p.id, p.name,
                (select i.url from ProductVariantImage i join i.variant iv where iv.product = p order by iv.id, i.position limit 1),
                min(v.price), max(v.price), coalesce(sum(v.availableStock), 0), count(v)
            )
            from Favorite f join Product p on p.id = f.id.productId left join p.variants v
            where f.id.userId = :userId
            group by p.id, p.name, f.createdAt
            order by case when coalesce(sum(v.availableStock), 0) > 0 then 0 else 1 end, f.createdAt desc, p.id desc
            """,
        countQuery = "select count(f) from Favorite f where f.id.userId = :userId"
    )
    Page<ProductSummaryResponse> findSummaries(Long userId, Pageable pageable);
}
