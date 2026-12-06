package kang20.ytcreator.storage.db.subscription;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SubscriptionHistoryRepository extends JpaRepository<SubscriptionHistoryEntity, Long> {

	List<SubscriptionHistoryEntity> findAllByOrderIdOrderByIdAsc(String orderId);

	List<SubscriptionHistoryEntity> findAllByOrderIdInOrderByIdDesc(Collection<String> orderIds);
}
