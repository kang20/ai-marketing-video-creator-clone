package kang20.ytcreator.domain.entitlement.service;

import kang20.ytcreator.domain.entitlement.model.StaleSubscription;
import kang20.ytcreator.domain.entitlement.model.SubscriptionAccess;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.model.payment.ProductType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class EntitlementUsageReserver {
	private final EntitlementSubscriptionChecker subscriptionChecker;
	private final EntitlementCreditCounter creditCounter;

	public ProductType reserve(Long userId) {
		SubscriptionAccess subscription = subscriptionChecker.check(userId);
		if (subscription.isAlive()) {
			return ProductType.SUBSCRIPTION;
		}
		if (subscription.isStale()) {
			throw new CoreException(ErrorType.ENTITLEMENT_SUBSCRIPTION_STALE,
				new StaleSubscription(subscription.orderId()));
		}
		if (creditCounter.decrement(userId)) {
			return ProductType.CREDIT;
		}
		throw new CoreException(ErrorType.ENTITLEMENT_UNAVAILABLE);
	}
}
