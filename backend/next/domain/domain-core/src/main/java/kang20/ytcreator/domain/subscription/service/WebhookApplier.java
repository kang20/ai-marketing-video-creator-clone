package kang20.ytcreator.domain.subscription.service;

import kang20.ytcreator.domain.subscription.model.SubscriptionWebhook;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.model.payment.OrderIdFormat;
import kang20.ytcreator.model.subscription.SubscriptionHistoryResult;
import kang20.ytcreator.model.subscription.SubscriptionStatus;
import kang20.ytcreator.storage.db.subscription.SubscriptionEntity;
import kang20.ytcreator.storage.db.subscription.SubscriptionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class WebhookApplier {
	private final SubscriptionRepository subscriptionRepository;

	// NOTE : 웹훅을 적용가능한 웹훅인지 검증한다
	public SubscriptionHistoryResult apply(SubscriptionWebhook webhook) {
		var found = subscriptionRepository.findWithLockByOrderId(webhook.orderId());
		if (found.isEmpty()) {
			log.info("[subscription] 모르는 주문의 웹훅이라 반영하지 않는다. orderId={}, changeReason={}",
				OrderIdFormat.mask(webhook.orderId()), webhook.changeReason());
			return SubscriptionHistoryResult.UNKNOWN_ORDER;
		}

		var subscription = found.get();
		var current = webhook.current();
		SubscriptionStatus status = statusOf(current.status());
		warnIfMissed(subscription, webhook); // 웹훅 놓침을 감지하면 로그

		if (!subscription.applyWebhook(status, current.expiresAt(), current.autoRenew(), webhook.occurredAt())) {
			log.info("[subscription] 이미 반영한 웹훅보다 이르거나 같은 웹훅이라 반영하지 않는다. orderId={}, occurredAt={}",
				OrderIdFormat.mask(webhook.orderId()), webhook.occurredAt());
			return SubscriptionHistoryResult.OUTDATED;
		}
		return SubscriptionHistoryResult.APPLIED;
	}

	private static void warnIfMissed(SubscriptionEntity subscription, SubscriptionWebhook webhook) {
		if (subscription.hasMissedWebhook(webhook.previousStatus())) {
			log.warn("[subscription] 웹훅 직전 상태가 우리 상태와 달라 웹훅을 놓쳤다. orderId={}, previous={}, ours={}, changeReason={}",
				OrderIdFormat.mask(webhook.orderId()), webhook.previousStatus(), subscription.getSubscriptionStatus(),
				webhook.changeReason());
		}
	}

	private static SubscriptionStatus statusOf(String raw) {
		return SubscriptionStatus.from(raw).orElseThrow(() -> new CoreException(ErrorType.INVALID_REQUEST));
	}
}
