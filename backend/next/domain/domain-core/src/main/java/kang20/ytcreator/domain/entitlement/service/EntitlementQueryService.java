package kang20.ytcreator.domain.entitlement.service;

import java.time.LocalDateTime;
import kang20.ytcreator.domain.entitlement.model.EntitlementStatus;
import kang20.ytcreator.domain.entitlement.model.SubscriptionAccess;
import kang20.ytcreator.model.auth.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class EntitlementQueryService {
	private final EntitlementSubscriptionChecker subscriptionChecker;
	private final EntitlementCreditCounter creditCounter;

	@Transactional(readOnly = true)
	public EntitlementStatus find(UserContext user) {
		Long userId = user.userId();
		SubscriptionAccess subscription = subscriptionChecker.check(userId);
		LocalDateTime expiresAt = subscription.standing() == SubscriptionAccess.Standing.NONE
			? null
			: subscriptionChecker.expiresAt(userId).orElse(null);
		return new EntitlementStatus(creditCounter.balance(userId), subscription, expiresAt);
	}
}
