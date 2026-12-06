package kang20.ytcreator.storage.db.subscription;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface SubscriptionRepository extends JpaRepository<SubscriptionEntity, Long> {

	Optional<SubscriptionEntity> findByOrderId(String orderId);

	List<SubscriptionEntity> findAllByUserId(Long userId);

	List<SubscriptionEntity> findAllByUserIdOrderByIdDesc(Long userId);

	Optional<SubscriptionEntity> findFirstByUserIdOrderByIdDesc(Long userId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<SubscriptionEntity> findWithLockByOrderId(String orderId);
}
