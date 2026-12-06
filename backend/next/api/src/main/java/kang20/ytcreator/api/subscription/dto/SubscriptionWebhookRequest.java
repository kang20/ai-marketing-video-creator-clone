package kang20.ytcreator.api.subscription.dto;

import java.time.LocalDateTime;
import kang20.ytcreator.domain.subscription.model.SubscriptionWebhook;

public record SubscriptionWebhookRequest(
	String eventType,
	LocalDateTime occurredAt,
	String orderId,
	String changeReason,
	Change subscription
) {

	public record Change(Snapshot previous, Snapshot current) {
	}

	public record Snapshot(String status, LocalDateTime expiresAt, Boolean autoRenew) {

		private SubscriptionWebhook.Snapshot toSnapshot() {
			return new SubscriptionWebhook.Snapshot(status, expiresAt, autoRenew);
		}
	}

	public SubscriptionWebhook toSubscriptionWebhook() {
		return new SubscriptionWebhook(eventType, occurredAt, orderId, changeReason,
			snapshotOf(subscription == null ? null : subscription.previous()),
			snapshotOf(subscription == null ? null : subscription.current()));
	}

	private static SubscriptionWebhook.Snapshot snapshotOf(Snapshot snapshot) {
		return snapshot == null ? null : snapshot.toSnapshot();
	}
}
