package kang20.ytcreator.domain.payment.service;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import kang20.ytcreator.domain.entitlement.service.EntitlementService;
import kang20.ytcreator.domain.payment.model.Payment;
import kang20.ytcreator.domain.payment.model.VerifiedPayment;
import kang20.ytcreator.storage.db.payment.PaymentEntity;
import kang20.ytcreator.storage.db.payment.PaymentRepository;
import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class PaymentWriter {
	private final PaymentRepository paymentRepository;
	private final EntitlementService entitlementService;

	@Transactional
	public Payment record(VerifiedPayment verified, Long userId) {
		PaymentEntity saved = paymentRepository.saveAndFlush(
			new PaymentEntity(verified.orderId(), userId, verified.sku(), verified.productType()));

		entitlementService.grant(userId, verified.productType(), verified.orderId());
		return PaymentService.toPayment(saved);
	}
}
