package kang20.ytcreator.domain.subscription.service;

import kang20.ytcreator.domain.subscription.model.SubscriptionRecheck;
import kang20.ytcreator.domain.subscription.model.SubscriptionWebhook;
import kang20.ytcreator.model.auth.UserContext;
import kang20.ytcreator.model.subscription.SubscriptionHistoryResult;
import kang20.ytcreator.storage.db.subscription.SubscriptionHistoryEntity;
import kang20.ytcreator.storage.db.subscription.SubscriptionHistoryRepository;
import kang20.ytcreator.storage.db.subscription.SubscriptionSnapshot;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class SubscriptionHistoryRecorder {
	private final SubscriptionHistoryRepository subscriptionHistoryRepository;

	public void recordWebhook(SubscriptionWebhook webhook, SubscriptionHistoryResult result) {
		subscriptionHistoryRepository.save(SubscriptionHistoryEntity.webhook(webhook.orderId(), webhook.changeReason(),
			webhook.occurredAt(), snapshotOf(webhook.previous()), snapshotOf(webhook.current()), result));
	}

	public void recordRecheck(UserContext user, SubscriptionRecheck recheck, SubscriptionSnapshot before) {
		var after = new SubscriptionSnapshot(recheck.status(), recheck.expiresAt(), recheck.autoRenew());
		subscriptionHistoryRepository.save(SubscriptionHistoryEntity.recheck(recheck.orderId(), user.userId(), before,
			after));
	}

	private static SubscriptionSnapshot snapshotOf(SubscriptionWebhook.Snapshot snapshot) {
		if (snapshot == null) {
			return null;
		}
		return new SubscriptionSnapshot(snapshot.status(), snapshot.expiresAt(), snapshot.autoRenew());
	}
}
