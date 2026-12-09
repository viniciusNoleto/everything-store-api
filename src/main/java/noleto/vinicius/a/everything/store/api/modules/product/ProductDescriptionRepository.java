package noleto.vinicius.a.everything.store.api.modules.product;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ProductDescriptionRepository extends JpaRepository<ProductDescription, UUID> {

    Optional<ProductDescription> findByIdAndProductId(UUID id, UUID productId);
}
