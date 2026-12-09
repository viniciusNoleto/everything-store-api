package noleto.vinicius.a.everything.store.api.modules.cart;

import noleto.vinicius.a.everything.store.api.modules.product.ProductVariant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CartItemRepository extends JpaRepository<CartItem, CartItemId> {

    /** Itens do usuário na ordem em que entraram, com a variante e o produto (atributos e fotos vêm em lote). */
    @Query("""
        select c from CartItem c join fetch c.variant v join fetch v.product
        where c.id.userId = :userId
        order by c.createdAt, v.id
        """)
    List<CartItem> findByUser(Long userId);

    @Query("select c.id.variantId from CartItem c where c.id.userId = :userId")
    List<UUID> findVariantIds(Long userId);

    @Query("select v from ProductVariant v join fetch v.product where v.id = :variantId")
    Optional<ProductVariant> findVariant(UUID variantId);

    /** Idempotente: tirar o que não está lá não é erro. */
    @Modifying
    @Query("delete from CartItem c where c.id.userId = :userId and c.id.variantId = :variantId")
    void remove(Long userId, UUID variantId);

    @Modifying
    @Query("delete from CartItem c where c.id.userId = :userId")
    void clear(Long userId);
}
