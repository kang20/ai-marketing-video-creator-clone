package kang20.ytcreator.domain.subscription.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import kang20.ytcreator.domain.subscription.model.SubscriptionRecheck;
import kang20.ytcreator.domain.subscription.model.SubscriptionWebhook;
import kang20.ytcreator.model.auth.UserContext;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.model.payment.OrderIdFormat;
import kang20.ytcreator.model.subscription.SubscriptionStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class SubscriptionStatusService {
	private final WebhookInspector webhookInspector;
	private final WebhookApplier webhookApplier;
	private final RecheckTargetFinder recheckTargetFinder;
	private final SubscriptionHistoryRecorder subscriptionHistoryRecorder;

	@Transactional
	public void handleWebhook(String authorization, SubscriptionWebhook webhook) {
		if (!webhookInspector.shouldApply(authorization, webhook)) {
			log.info("[subscription] 콜백 URL 등록 검증 웹훅을 받았다");
			return;
		}

		var historyResult = webhookApplier.apply(webhook);
		subscriptionHistoryRecorder.recordWebhook(webhook, historyResult);
	}

	@Transactional
	public void recheck(UserContext user, SubscriptionRecheck recheck) {
		SubscriptionStatus status = SubscriptionStatus.from(recheck.status())
			.orElseThrow(() -> new CoreException(ErrorType.INVALID_REQUEST));

		var target = recheckTargetFinder.find(user, recheck);
		if (target.isEmpty()) {
			return;
		}

		var subscription = target.get();
		var before = subscription.snapshot();

		subscription.applyClientSnapshot(status, recheck.expiresAt(), recheck.autoRenew());
		subscriptionHistoryRecorder.recordRecheck(user, recheck, before);
		log.warn("[subscription] 클라이언트 값으로 구독을 임시 보정했다. userId={}, orderId={}, status={}",
			user.userId(), OrderIdFormat.mask(recheck.orderId()), status);
	}
}
