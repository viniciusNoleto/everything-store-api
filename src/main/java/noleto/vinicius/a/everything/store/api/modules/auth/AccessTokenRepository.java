package noleto.vinicius.a.everything.store.api.modules.auth;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface AccessTokenRepository extends JpaRepository<AccessToken, Long> {

    Optional<AccessToken> findByTokenHash(String tokenHash);

    @Modifying
    @Query("delete from AccessToken t where t.tokenHash = :tokenHash")
    int deleteByTokenHash(String tokenHash);

    @Modifying
    @Query("delete from AccessToken t where t.familyId = :familyId")
    int deleteAllByFamilyId(UUID familyId);

    @Modifying
    @Query("delete from AccessToken t where t.userId = :userId")
    int deleteAllByUserId(Long userId);

    @Modifying
    @Query("delete from AccessToken t where t.expiresAt <= :now")
    int deleteExpired(Instant now);
}
