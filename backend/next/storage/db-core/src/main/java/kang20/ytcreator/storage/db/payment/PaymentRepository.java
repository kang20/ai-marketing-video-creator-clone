package kang20.ytcreator.storage.db.payment;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentRepository extends JpaRepository<PaymentEntity, Long> {

	Optional<PaymentEntity> findByOrderId(String orderId);

	List<PaymentEntity> findAllByUserIdOrderByIdDesc(Long userId);
}
