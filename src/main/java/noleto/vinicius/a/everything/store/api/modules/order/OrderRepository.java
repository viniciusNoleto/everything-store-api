package noleto.vinicius.a.everything.store.api.modules.order;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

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
}
