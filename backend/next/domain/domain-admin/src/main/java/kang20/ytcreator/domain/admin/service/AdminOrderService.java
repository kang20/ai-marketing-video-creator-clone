package kang20.ytcreator.domain.admin.service;

import java.util.List;
import kang20.ytcreator.domain.admin.model.AdminOrder;
import kang20.ytcreator.storage.db.payment.PaymentEntity;
import kang20.ytcreator.storage.db.payment.PaymentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminOrderService {

	private final AdminUserReader userReader;

	private final PaymentRepository paymentRepository;

	@Transactional(readOnly = true)
	public List<AdminOrder> findAll(Long userId) {
		userReader.findById(userId);
		return paymentRepository.findAllByUserIdOrderByIdDesc(userId).stream()
			.map(AdminOrderService::toAdminOrder)
			.toList();
	}

	private static AdminOrder toAdminOrder(PaymentEntity entity) {
		return new AdminOrder(entity.getOrderId(), entity.getSku(), entity.getProductType(), entity.getCreatedAt());
	}
}
