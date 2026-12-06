package kang20.ytcreator.domain.admin.service;

import java.util.List;
import kang20.ytcreator.domain.admin.model.AdminSubscription;
import kang20.ytcreator.domain.admin.model.AdminSubscriptionHistory;
import kang20.ytcreator.domain.admin.model.AdminSubscriptionStatus;
import kang20.ytcreator.storage.db.subscription.SubscriptionEntity;
import kang20.ytcreator.storage.db.subscription.SubscriptionHistoryEntity;
import kang20.ytcreator.storage.db.subscription.SubscriptionHistoryRepository;
import kang20.ytcreator.storage.db.subscription.SubscriptionRepository;
import kang20.ytcreator.storage.db.subscription.SubscriptionSnapshot;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminSubscriptionService {

	private final AdminUserReader userReader;

	private final SubscriptionRepository subscriptionRepository;

	private final SubscriptionHistoryRepository historyRepository;

	@Transactional(readOnly = true)
	public AdminSubscriptionStatus find(Long userId) {
		userReader.findById(userId);
		List<SubscriptionEntity> subscriptions = subscriptionRepository.findAllByUserIdOrderByIdDesc(userId);
		if (subscriptions.isEmpty()) {
			return new AdminSubscriptionStatus(List.of(), List.of());
		}
		List<String> orderIds = subscriptions.stream().map(SubscriptionEntity::getOrderId).toList();
		return new AdminSubscriptionStatus(
			subscriptions.stream().map(AdminSubscriptionService::toAdminSubscription).toList(),
			historyRepository.findAllByOrderIdInOrderByIdDesc(orderIds).stream()
				.map(AdminSubscriptionService::toAdminSubscriptionHistory)
				.toList());
	}

	private static AdminSubscription toAdminSubscription(SubscriptionEntity entity) {
		return new AdminSubscription(entity.getOrderId(), entity.getSubscriptionStatus(), entity.getExpiresAt(),
			entity.isAutoRenew(), entity.getLastWebhookOccurredAt());
	}

	private static AdminSubscriptionHistory toAdminSubscriptionHistory(SubscriptionHistoryEntity entity) {
		return new AdminSubscriptionHistory(entity.getOrderId(), entity.getSource(), entity.getChangeReason(),
			statusOf(entity.getBefore()), statusOf(entity.getAfter()), entity.getResult(), entity.getOccurredAt(),
			entity.getCreatedAt());
	}

	private static String statusOf(SubscriptionSnapshot snapshot) {
		return snapshot == null ? null : snapshot.getStatus();
	}
}
