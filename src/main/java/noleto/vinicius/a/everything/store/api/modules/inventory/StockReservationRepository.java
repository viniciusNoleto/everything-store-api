package noleto.vinicius.a.everything.store.api.modules.inventory;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface StockReservationRepository extends JpaRepository<StockReservation, UUID> {

    /** Trava as variantes na ordem do ID: dois checkouts com os mesmos itens nunca se travam em ordens diferentes. */
    @Query(value = "select id from product_variants where id in (:variantIds) order by id for update", nativeQuery = true)
    List<UUID> lockVariants(Collection<UUID> variantIds);

    /**
     * Físico e reservado de cada variante: `[id, on_hand, reserved]`. Só conta a reserva ativa e no prazo, então a
     * vencida devolve as unidades ao disponível na hora, sem esperar a varredura.
     */
    @Query(value = """
        select v.id, v.stock,
               coalesce((select sum(r.quantity) from stock_reservations r
                         where r.variant_id = v.id and r.status = 'active' and r.expires_at > now()), 0)::int
        from product_variants v
        where v.id in (:variantIds)
        """, nativeQuery = true)
    List<Object[]> findStock(Collection<UUID> variantIds);

    @Query("select r.variantId from StockReservation r where r.orderId = :orderId")
    List<UUID> findVariantIdsByOrder(UUID orderId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from StockReservation r where r.orderId = :orderId order by r.id")
    List<StockReservation> lockByOrder(UUID orderId);

    /** As reservas do pedido que ainda seguram unidades (ativas e no prazo), pelo mesmo relógio do {@link #findStock}. */
    @Query(value = "select id from stock_reservations where order_id = :orderId and status = 'active' and expires_at > now()", nativeQuery = true)
    List<UUID> findHeldIdsByOrder(UUID orderId);

    @Modifying
    @Query(value = "update product_variants set stock = stock - :quantity, updated_at = now() where id = :variantId", nativeQuery = true)
    int takeFromStock(UUID variantId, int quantity);


    @Modifying
    @Query(value = """
        update stock_reservations set status = :status, updated_at = now()
        where order_id = :orderId and status = 'active'
        """, nativeQuery = true)
    int closeActiveByOrder(UUID orderId, String status);

    @Modifying
    @Query(value = """
        update stock_reservations set expires_at = :until, updated_at = now()
        where order_id = :orderId and status = 'active' and expires_at > now() and expires_at < :until
        """, nativeQuery = true)
    int extendByOrder(UUID orderId, Instant until);

    /**
     * Marca como `expired` um lote das reservas vencidas. `skip locked` pula as que um pagamento está confirmando agora:
     * a varredura nunca espera nem trava em ordem diferente de quem já as segura.
     */
    @Modifying
    @Query(value = """
        update stock_reservations set status = 'expired', updated_at = now()
        where id in (
            select id from stock_reservations
            where status = 'active' and expires_at <= now()
            order by id
            limit :limit
            for update skip locked
        )
        """, nativeQuery = true)
    int expireOverdue(int limit);
}
