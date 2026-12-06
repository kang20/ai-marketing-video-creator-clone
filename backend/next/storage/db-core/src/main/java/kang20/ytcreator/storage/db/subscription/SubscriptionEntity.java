package kang20.ytcreator.storage.db.subscription;

import static java.util.Objects.requireNonNull;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;
import kang20.ytcreator.model.subscription.SubscriptionStatus;
import kang20.ytcreator.storage.db.BaseEntity;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLRestriction;
import kang20.ytcreator.storage.db.EnumColumns;

@Entity
@SQLRestriction(BaseEntity.ACTIVE_ONLY)
@Table(
	name = "subscriptions",
	uniqueConstraints = @UniqueConstraint(name = "uk_subscriptions_order_id", columnNames = "order_id"),
	indexes = @Index(name = "ix_subscriptions_user_id", columnList = "user_id")
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SubscriptionEntity extends BaseEntity {

	private static final int ORDER_ID_LENGTH = 64;

	private static final int STATUS_LENGTH = 20;

	@Column(name = "user_id", nullable = false, updatable = false)
	private Long userId;

	@Column(name = "order_id", nullable = false, updatable = false, length = ORDER_ID_LENGTH)
	private String orderId;

	@Column(name = "subscription_status", nullable = false, length = STATUS_LENGTH)
	private String subscriptionStatus;

	@Column(name = "expires_at", nullable = false)
	private LocalDateTime expiresAt;

	@Column(name = "auto_renew", nullable = false)
	private boolean autoRenew;

	@Column(name = "last_webhook_occurred_at")
	private LocalDateTime lastWebhookOccurredAt;

	public SubscriptionEntity(Long userId, String orderId, LocalDateTime estimatedExpiresAt) {
		this.userId = requireNonNull(userId);
		this.orderId = requireNonNull(orderId);
		this.subscriptionStatus = SubscriptionStatus.ACTIVE.name();
		this.expiresAt = requireNonNull(estimatedExpiresAt);
		this.autoRenew = true;
	}

	public boolean applyWebhook(SubscriptionStatus status, LocalDateTime expiresAt, Boolean autoRenew,
			LocalDateTime occurredAt) {
		if (isOutdated(occurredAt)) {
			return false;
		}

		this.subscriptionStatus = requireNonNull(status).name();
		if (expiresAt != null) {
			this.expiresAt = expiresAt;
		}
		if (autoRenew != null) {
			this.autoRenew = autoRenew;
		}
		if (occurredAt != null) {
			this.lastWebhookOccurredAt = occurredAt;
		}
		return true;
	}

	public void applyClientSnapshot(SubscriptionStatus status, LocalDateTime expiresAt, boolean autoRenew) {
		this.subscriptionStatus = requireNonNull(status).name();
		if (expiresAt != null) {
			this.expiresAt = expiresAt;
		}
		this.autoRenew = autoRenew;
	}

	public SubscriptionSnapshot snapshot() {
		return new SubscriptionSnapshot(subscriptionStatus, expiresAt, autoRenew);
	}

	public boolean hasMissedWebhook(String previousStatus) {
		return previousStatus != null && !subscriptionStatus.equals(previousStatus);
	}

	public SubscriptionStatus getSubscriptionStatus() {
		return EnumColumns.valueOf(SubscriptionStatus.class, subscriptionStatus);
	}

	private boolean isOutdated(LocalDateTime occurredAt) {
		return occurredAt != null && lastWebhookOccurredAt != null && !lastWebhookOccurredAt.isBefore(occurredAt);
	}
}
