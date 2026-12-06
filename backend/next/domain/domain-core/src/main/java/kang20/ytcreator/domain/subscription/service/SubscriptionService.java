package kang20.ytcreator.domain.subscription.service;

import java.time.LocalDateTime;
import kang20.ytcreator.domain.entitlement.service.EntitlementProductGranter;
import kang20.ytcreator.model.payment.ProductType;
import kang20.ytcreator.storage.db.subscription.SubscriptionEntity;
import kang20.ytcreator.storage.db.subscription.SubscriptionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SubscriptionService implements EntitlementProductGranter {
	private final SubscriptionRepository subscriptionRepository;

	private static final long ESTIMATED_PERIOD_DAYS = 31L;

	@Override
	public ProductType supportedType() {
		return ProductType.SUBSCRIPTION;
	}

	@Override
	@Transactional
	public void grant(Long userId, String orderId) {
		var estimatedExpiresAt = LocalDateTime.now().plusDays(ESTIMATED_PERIOD_DAYS);

		subscriptionRepository.save(new SubscriptionEntity(userId, orderId, estimatedExpiresAt));
	}
}
