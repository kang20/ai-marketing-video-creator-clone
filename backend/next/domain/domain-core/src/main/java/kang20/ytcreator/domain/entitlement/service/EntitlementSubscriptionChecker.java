package kang20.ytcreator.domain.entitlement.service;

import java.time.LocalDateTime;
import java.util.Optional;
import kang20.ytcreator.domain.entitlement.model.SubscriptionAccess;

public interface EntitlementSubscriptionChecker {

	SubscriptionAccess check(Long userId);

	Optional<LocalDateTime> expiresAt(Long userId);
}
