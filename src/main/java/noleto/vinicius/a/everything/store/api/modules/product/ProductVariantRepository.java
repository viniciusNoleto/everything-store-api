package noleto.vinicius.a.everything.store.api.modules.product;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ProductVariantRepository extends JpaRepository<ProductVariant, UUID> {

    /** SKUs (em minúsculas) já usados por variantes de qualquer produto. */
    @Query("select lower(v.sku) from ProductVariant v where lower(v.sku) in :skus")
    List<String> findTakenSkus(Collection<String> skus);

    /** Idem, ignorando a própria variante (na edição). */
    @Query("select lower(v.sku) from ProductVariant v where lower(v.sku) in :skus and v.id <> :exceptId")
    List<String> findTakenSkus(Collection<String> skus, UUID exceptId);
}
