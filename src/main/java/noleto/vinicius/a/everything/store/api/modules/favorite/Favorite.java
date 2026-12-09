package noleto.vinicius.a.everything.store.api.modules.favorite;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Produto favoritado por um usuário. Só guarda os IDs: a vitrine dos favoritos junta com {@code Product} na consulta
 * ({@link FavoriteRepository#findSummaries}). Gravação e remoção por SQL direto, idempotentes.
 */
@Entity
@Table(name = "product_favorites")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Favorite {

    @EmbeddedId
    private FavoriteId id;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;
}
