package kang20.ytcreator.storage.db.admin;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AdminPermissionRepository extends JpaRepository<AdminPermissionEntity, Long> {

	Optional<AdminPermissionEntity> findByAccountIdAndFeature(Long accountId, String feature);

	boolean existsByAccountIdAndFeatureAndEnabledTrue(Long accountId, String feature);

	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("update AdminPermissionEntity p set p.enabled = false where p.accountId = :accountId and p.enabled = true")
	int disableAllByAccountId(@Param("accountId") Long accountId);
}
