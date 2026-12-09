package noleto.vinicius.a.everything.store.api.modules.payment;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PaymentRepository extends JpaRepository<Payment, UUID> {

    Optional<Payment> findByTxid(String txid);

    @Query("select p from Payment p where p.order.id = :orderId")
    Optional<Payment> findByOrderId(UUID orderId);

    /** A linha travada até o commit: webhook, conciliação e cancelamento da mesma cobrança passam um de cada vez. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p join fetch p.order where p.txid = :txid")
    Optional<Payment> lockByTxid(String txid);

    /** Cobranças nos `statuses` (as em aberto) sem consulta ao PSP desde `before` (as mais antigas primeiro). */
    @Query("""
        select p.txid from Payment p
        where p.status in :statuses
          and (p.lastSyncedAt is null or p.lastSyncedAt < :before)
        order by p.createdAt
        """)
    List<String> findTxidsSyncedBefore(Collection<PaymentStatus> statuses, Instant before, Pageable pageable);

    /** Webhook já processado? Grava o ID (X-Webhook-Id) uma vez só; 0 quando ele já estava lá. */
    @Modifying
    @Query(
        value = "insert into payment_webhook_events (id, event, txid) values (:id, :event, :txid) on conflict do nothing",
        nativeQuery = true
    )
    int recordWebhookEvent(String id, String event, String txid);

    @Query(value = "select count(*) > 0 from payment_webhook_events where id = :id", nativeQuery = true)
    boolean webhookEventExists(String id);
}
