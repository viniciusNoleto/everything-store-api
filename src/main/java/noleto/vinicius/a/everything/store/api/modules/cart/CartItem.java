package noleto.vinicius.a.everything.store.api.modules.cart;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import noleto.vinicius.a.everything.store.api.modules.product.ProductVariant;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

/** Uma variante no carrinho do usuário, com a quantidade. O preço é sempre o atual da variante. */
@Entity
@Table(name = "cart_items")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CartItem {

    /** Limite por item: o carrinho não vira atacado. */
    public static final int MAX_QUANTITY = 10;

    @EmbeddedId
    private CartItemId id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "variant_id", nullable = false, insertable = false, updatable = false)
    private ProductVariant variant;

    @Setter
    @Column(nullable = false)
    private int quantity;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public CartItem(Long userId, ProductVariant variant, int quantity) {
        this.id = new CartItemId(userId, variant.getId());
        this.variant = variant;
        this.quantity = quantity;
    }
}
