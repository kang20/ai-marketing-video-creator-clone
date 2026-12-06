package kang20.ytcreator.storage.db.auth;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<UserEntity, Long> {

	Optional<UserEntity> findByAnonymousKey(String anonymousKey);

	Optional<UserEntity> findByNickname(String nickname);

	@Modifying(clearAutomatically = true)
	@Query(value = "update users set status = 'ACTIVE', updated_at = :now"
		+ " where anonymous_key = :anonymousKey and status = 'DELETED'", nativeQuery = true)
	int reactivate(@Param("anonymousKey") String anonymousKey, @Param("now") LocalDateTime now);

	@Query(value = "select id from users where nickname is null order by id", nativeQuery = true)
	List<Long> findIdsWithoutNickname();

	@Modifying(clearAutomatically = true)
	@Query(value = "update users set nickname = :nickname, updated_at = :now"
		+ " where id = :id and nickname is null", nativeQuery = true)
	int fillNickname(@Param("id") Long id, @Param("nickname") String nickname, @Param("now") LocalDateTime now);
}
