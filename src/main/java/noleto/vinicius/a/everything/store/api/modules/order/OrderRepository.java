package noleto.vinicius.a.everything.store.api.modules.order;

import jakarta.persistence.LockModeType;
import noleto.vinicius.a.everything.store.api.modules.product.ProductVariant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrderRepository extends JpaRepository<Order, UUID> {

    @Query("select o from Order o where o.id = :orderId and o.userId = :userId")
    Optional<Order> findOwned(UUID orderId, Long userId);

    /** Histórico do cliente, mais recentes primeiro (IDs v7 desempatam). */
    @Query(
        value = "select o from Order o where o.userId = :userId order by o.createdAt desc, o.id desc",
        countQuery = "select count(o) from Order o where o.userId = :userId"
    )
    Page<Order> findByUser(Long userId, Pageable pageable);

    /**
     * Trava as variantes (`SELECT ... FOR UPDATE`) na ordem do ID, para dois checkouts com os mesmos itens não se
     * travarem em ordens diferentes. O estoque lido aqui é o de verdade até o commit.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from ProductVariant v where v.id in :variantIds order by v.id")
    List<ProductVariant> lockVariants(Collection<UUID> variantIds);

    /** Devolve ao estoque o que um pedido não pago tinha reservado (a variante pode ter sido apagada: 0 linhas). */
    @Modifying
    @Query(value = "update product_variants set stock = stock + :quantity, updated_at = now() where id = :variantId", nativeQuery = true)
    int restock(UUID variantId, int quantity);
}
