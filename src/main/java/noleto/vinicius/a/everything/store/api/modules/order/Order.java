package noleto.vinicius.a.everything.store.api.modules.order;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import noleto.vinicius.a.everything.store.api.modules.fulfillment.FulfillmentMethod;
import noleto.vinicius.a.everything.store.api.modules.fulfillment.FulfillmentStatus;
import noleto.vinicius.a.everything.store.api.modules.fulfillment.PickupPoint;
import noleto.vinicius.a.everything.store.api.modules.payment.Payment;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Pedido de um cliente. Nasce `awaiting_payment` com o estoque reservado ({@code StockReservations}); o PSP decide o
 * resto (pago, expirado, cancelado) e só {@code ApplyChargeStatus} e {@code CancelOrder} mudam o status, sempre por
 * {@link OrderStock}.
 */
@Entity
@Table(name = "orders")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Order {

    @Id
    @GeneratedValue
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Convert(converter = OrderStatus.Converter.class)
    @Column(nullable = false)
    private OrderStatus status;

    @Convert(converter = FulfillmentMethod.Converter.class)
    @Column(name = "fulfillment_method", nullable = false)
    private FulfillmentMethod fulfillmentMethod;

    @Convert(converter = FulfillmentStatus.Converter.class)
    @Column(name = "fulfillment_status", nullable = false)
    private FulfillmentStatus fulfillmentStatus;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pickup_point_id")
    private PickupPoint pickupPoint;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal subtotal;

    @Column(name = "shipping_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal shippingPrice;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal total;

    @Column(name = "paid_at")
    private Instant paidAt;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position")
    private List<OrderItem> items = new ArrayList<>();

    @OneToOne(mappedBy = "order", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private Payment payment;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Order(Long userId, FulfillmentMethod method, PickupPoint pickupPoint, BigDecimal shippingPrice) {
        this.userId = userId;
        this.status = OrderStatus.AWAITING_PAYMENT;
        this.fulfillmentMethod = method;
        this.fulfillmentStatus = FulfillmentStatus.PENDING;
        this.pickupPoint = pickupPoint;
        this.subtotal = BigDecimal.ZERO.setScale(2);
        this.shippingPrice = shippingPrice.setScale(2);
        this.total = this.shippingPrice;
    }

    /** Acrescenta o item no fim e atualiza os totais. */
    public void addItem(OrderItem item) {
        item.attach(this, items.size());
        items.add(item);
        subtotal = subtotal.add(item.lineTotal());
        total = subtotal.add(shippingPrice);
    }

    public void attachPayment(Payment payment) {
        this.payment = payment;
    }

    /** Código curto para a tela e o atendimento ("A1B2C3D4"): o fim do UUID, que é a parte aleatória do v7. */
    public String code() {
        return codeOf(id);
    }

    /** {@link #code()} só pelo ID (serve com o pedido ainda não carregado, um proxy LAZY). */
    public static String codeOf(UUID orderId) {
        String hex = orderId.toString().replace("-", "");
        return hex.substring(hex.length() - 8).toUpperCase(Locale.ROOT);
    }

    /** Soma das quantidades dos itens. */
    public int itemCount() {
        return items.stream().mapToInt(OrderItem::getQuantity).sum();
    }

    public boolean isAwaitingPayment() {
        return status == OrderStatus.AWAITING_PAYMENT;
    }

    /** O PSP confirmou o Pix: o pedido vai para a separação. */
    public void markPaid(Instant at) {
        status = OrderStatus.PAID;
        paidAt = at;
        fulfillmentStatus = FulfillmentStatus.PREPARING;
    }

    /** Encerrado sem pagamento (`cancelled` ou `expired`). Quem chama libera a reserva. */
    public void close(OrderStatus closedStatus, Instant at) {
        if (closedStatus != OrderStatus.CANCELLED && closedStatus != OrderStatus.EXPIRED) {
            throw new IllegalArgumentException("Status de encerramento inválido: " + closedStatus);
        }

        status = closedStatus;
        cancelledAt = at;
        fulfillmentStatus = FulfillmentStatus.CANCELLED;
    }
}
