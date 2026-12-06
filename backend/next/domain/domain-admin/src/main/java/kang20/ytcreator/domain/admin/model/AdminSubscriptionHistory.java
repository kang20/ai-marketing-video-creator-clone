package kang20.ytcreator.domain.admin.model;

import java.time.LocalDateTime;
import kang20.ytcreator.model.subscription.SubscriptionHistoryResult;
import kang20.ytcreator.model.subscription.SubscriptionHistorySource;

public record AdminSubscriptionHistory(String orderId, SubscriptionHistorySource source, String changeReason,
		String beforeStatus, String afterStatus, SubscriptionHistoryResult result, LocalDateTime occurredAt,
		LocalDateTime recordedAt) {
}
