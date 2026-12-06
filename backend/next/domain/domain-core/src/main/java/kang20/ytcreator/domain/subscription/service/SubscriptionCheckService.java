package kang20.ytcreator.domain.subscription.service;

import java.time.LocalDateTime;
import java.util.Optional;
import kang20.ytcreator.domain.entitlement.model.SubscriptionAccess;
import kang20.ytcreator.domain.entitlement.service.EntitlementSubscriptionChecker;
import kang20.ytcreator.domain.subscription.model.Subscription;
import kang20.ytcreator.storage.db.subscription.SubscriptionEntity;
import kang20.ytcreator.storage.db.subscription.SubscriptionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SubscriptionCheckService implements EntitlementSubscriptionChecker {
	private final SubscriptionRepository subscriptionRepository;

	@Override
	@Transactional(readOnly = true)
	public SubscriptionAccess check(Long userId) {
		LocalDateTime now = LocalDateTime.now();

		return subscriptionRepository.findFirstByUserIdOrderByIdDesc(userId)
			.map(SubscriptionCheckService::toSubscription)
			.map(subscription -> accessOf(subscription, now))
			.orElseGet(SubscriptionAccess::none);
	}

	@Override
	@Transactional(readOnly = true)
	public Optional<LocalDateTime> expiresAt(Long userId) {
		return subscriptionRepository.findFirstByUserIdOrderByIdDesc(userId).map(SubscriptionEntity::getExpiresAt);
	}

	private static Subscription toSubscription(SubscriptionEntity entity) {
		return new Subscription(entity.getUserId(), entity.getOrderId(), entity.getSubscriptionStatus(),
			entity.getExpiresAt());
	}

	private static SubscriptionAccess accessOf(Subscription subscription, LocalDateTime now) {
		if (subscription.isAlive(now)) {
			return SubscriptionAccess.alive();
		}
		if (subscription.isStale(now)) {
			return SubscriptionAccess.stale(subscription.orderId());
		}
		return SubscriptionAccess.none();
	}
}
