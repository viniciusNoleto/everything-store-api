package noleto.vinicius.a.everything.store.api.modules.fulfillment;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PickupPointRepository extends JpaRepository<PickupPoint, UUID> {

    @Query("select p from PickupPoint p where p.active = true order by p.name")
    List<PickupPoint> findActive();

    @Query("select p from PickupPoint p where p.id = :id and p.active = true")
    Optional<PickupPoint> findActiveById(UUID id);
}
