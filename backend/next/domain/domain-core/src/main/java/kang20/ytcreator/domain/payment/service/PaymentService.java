package kang20.ytcreator.domain.payment.service;

import java.util.Optional;
import kang20.ytcreator.domain.payment.model.GrantResult;
import kang20.ytcreator.domain.payment.model.Payment;
import kang20.ytcreator.domain.payment.model.VerifiedPayment;
import kang20.ytcreator.model.auth.UserContext;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.model.payment.OrderIdFormat;
import kang20.ytcreator.storage.db.UniqueRace;
import kang20.ytcreator.storage.db.payment.PaymentEntity;
import kang20.ytcreator.storage.db.payment.PaymentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class PaymentService {
	private final PaymentRepository paymentRepository;
	private final PaymentVerifier paymentVerifier;
	private final PaymentWriter paymentWriter;

	public GrantResult grant(UserContext user, String orderId) {
		var existing = paymentRepository.findByOrderId(orderId)
			.map(PaymentService::toPayment);
		if (existing.isPresent()) {
			return replayOrReject(existing.get(), user.userId());
		}

		var verified = paymentVerifier.verify(orderId);

		return UniqueRace.firstWriterWins(
			() -> GrantResult.of(paymentWriter.record(verified, user.userId())),
			() -> findPayment(orderId).map(winner -> replayOrReject(winner, user.userId())),
			OrderIdFormat.mask(orderId));
	}

	static Payment toPayment(PaymentEntity entity) {
		return new Payment(entity.getOrderId(), entity.getUserId(), entity.getSku(), entity.getProductType(),
			entity.getCreatedAt());
	}

	private Optional<Payment> findPayment(String orderId) {
		return paymentRepository.findByOrderId(orderId).map(PaymentService::toPayment);
	}

	private static GrantResult replayOrReject(Payment payment, Long userId) {
		if (!payment.ownedBy(userId)) {
			throw new CoreException(ErrorType.ORDER_OWNED_BY_OTHER);
		}
		return GrantResult.of(payment);
	}
}
