package kang20.ytcreator.domain.subscription.service;

import java.time.LocalDateTime;
import java.util.Optional;
import kang20.ytcreator.domain.subscription.model.Subscription;
import kang20.ytcreator.domain.subscription.model.SubscriptionRecheck;
import kang20.ytcreator.model.auth.UserContext;
import kang20.ytcreator.model.payment.OrderIdFormat;
import kang20.ytcreator.storage.db.subscription.SubscriptionEntity;
import kang20.ytcreator.storage.db.subscription.SubscriptionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class RecheckTargetFinder {
	private final SubscriptionRepository subscriptionRepository;

	public Optional<SubscriptionEntity> find(UserContext user, SubscriptionRecheck recheck) {
		var found = subscriptionRepository.findWithLockByOrderId(recheck.orderId());
		if (found.isEmpty()) {
			log.info("[subscription] 모르는 주문의 재확인이라 보정하지 않는다. userId={}, orderId={}",
				user.userId(), OrderIdFormat.mask(recheck.orderId()));
			return Optional.empty();
		}
		if (!found.get().getUserId().equals(user.userId())) {
			log.warn("[subscription] 남의 주문의 재확인이라 보정하지 않는다. userId={}, orderId={}",
				user.userId(), OrderIdFormat.mask(recheck.orderId()));
			return Optional.empty();
		}
		return found
			.filter(subscription -> toSubscription(subscription).isStale(LocalDateTime.now()));
	}

	private static Subscription toSubscription(SubscriptionEntity entity) {
		return new Subscription(entity.getUserId(), entity.getOrderId(), entity.getSubscriptionStatus(),
			entity.getExpiresAt());
	}
}
