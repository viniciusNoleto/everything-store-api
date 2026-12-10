package noleto.vinicius.a.everything.store.api.modules.inventory;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.UUID;

/** Unidades de uma variante separadas para um pedido enquanto o pagamento não sai. Só {@link StockReservations} muda. */
@Entity
@Table(name = "stock_reservations")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StockReservation {

    @Id
    @GeneratedValue
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "order_id", nullable = false)
    private UUID orderId;

    @Column(name = "variant_id", nullable = false)
    private UUID variantId;

    @Column(nullable = false)
    private int quantity;

    @Convert(converter = StockReservationStatus.Converter.class)
    @Column(nullable = false)
    private StockReservationStatus status;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    StockReservation(UUID orderId, UUID variantId, int quantity, Instant expiresAt) {
        this.orderId = orderId;
        this.variantId = variantId;
        this.quantity = quantity;
        this.status = StockReservationStatus.ACTIVE;
        this.expiresAt = expiresAt;
    }

    void commit() {
        status = StockReservationStatus.COMMITTED;
    }
}
