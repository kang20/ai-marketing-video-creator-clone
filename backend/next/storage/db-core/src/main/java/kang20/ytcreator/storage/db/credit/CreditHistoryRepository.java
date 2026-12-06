package kang20.ytcreator.storage.db.credit;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CreditHistoryRepository extends JpaRepository<CreditHistoryEntity, Long> {

	Optional<CreditHistoryEntity> findByOrderId(String orderId);

	List<CreditHistoryEntity> findAllByUserId(Long userId);

	List<CreditHistoryEntity> findTop50ByUserIdOrderByIdDesc(Long userId);
}
