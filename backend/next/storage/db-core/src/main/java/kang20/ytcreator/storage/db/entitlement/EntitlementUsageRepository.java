package kang20.ytcreator.storage.db.entitlement;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface EntitlementUsageRepository extends JpaRepository<EntitlementUsageEntity, Long> {

	Optional<EntitlementUsageEntity> findByUsageKey(Long usageKey);

	List<EntitlementUsageEntity> findAllByUserId(Long userId);

	List<EntitlementUsageEntity> findTop50ByUserIdAndProductTypeOrderByIdDesc(Long userId, String productType);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<EntitlementUsageEntity> findWithLockByUsageKey(Long usageKey);
}
