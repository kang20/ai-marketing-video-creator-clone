package kang20.ytcreator.api.admin.dto;

import java.time.LocalDateTime;
import java.util.List;
import kang20.ytcreator.domain.admin.model.AdminSubscription;
import kang20.ytcreator.domain.admin.model.AdminSubscriptionHistory;
import kang20.ytcreator.domain.admin.model.AdminSubscriptionStatus;
import kang20.ytcreator.model.subscription.SubscriptionHistoryResult;
import kang20.ytcreator.model.subscription.SubscriptionHistorySource;
import kang20.ytcreator.model.subscription.SubscriptionStatus;

public record AdminSubscriptionResponse(List<Subscription> subscriptions, List<History> histories) {

	public static AdminSubscriptionResponse of(AdminSubscriptionStatus status) {
		return new AdminSubscriptionResponse(
			status.subscriptions().stream().map(Subscription::of).toList(),
			status.histories().stream().map(History::of).toList());
	}

	public record Subscription(String orderId, SubscriptionStatus status, LocalDateTime expiresAt, boolean autoRenew,
			LocalDateTime lastWebhookOccurredAt) {

		static Subscription of(AdminSubscription subscription) {
			return new Subscription(subscription.orderId(), subscription.status(), subscription.expiresAt(),
				subscription.autoRenew(), subscription.lastWebhookOccurredAt());
		}
	}

	public record History(String orderId, SubscriptionHistorySource source, String changeReason, String beforeStatus,
			String afterStatus, SubscriptionHistoryResult result, LocalDateTime occurredAt, LocalDateTime recordedAt) {

		static History of(AdminSubscriptionHistory history) {
			return new History(history.orderId(), history.source(), history.changeReason(), history.beforeStatus(),
				history.afterStatus(), history.result(), history.occurredAt(), history.recordedAt());
		}
	}
}
