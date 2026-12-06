package kang20.ytcreator.storage.db.auth;

import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RefreshTokenRepository extends JpaRepository<RefreshTokenEntity, Long> {

	Optional<RefreshTokenEntity> findByTokenHash(String tokenHash);

	Optional<RefreshTokenEntity> findFirstByUserIdOrderByIdDesc(Long userId);

	@Modifying(clearAutomatically = true)
	@Query("update RefreshTokenEntity r set r.revokedAt = :now"
		+ " where r.tokenHash = :tokenHash and r.revokedAt is null")
	int revokeIfActive(@Param("tokenHash") String tokenHash, @Param("now") LocalDateTime now);

	@Modifying(clearAutomatically = true)
	@Query("update RefreshTokenEntity r set r.revokedAt = :now"
		+ " where r.userId = :userId and r.revokedAt is null")
	int revokeAllByUserId(@Param("userId") Long userId, @Param("now") LocalDateTime now);
}
