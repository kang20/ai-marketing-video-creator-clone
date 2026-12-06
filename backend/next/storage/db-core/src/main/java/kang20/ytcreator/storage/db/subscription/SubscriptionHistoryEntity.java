package kang20.ytcreator.storage.db.subscription;

import static java.util.Objects.requireNonNull;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import kang20.ytcreator.model.subscription.SubscriptionHistoryResult;
import kang20.ytcreator.model.subscription.SubscriptionHistorySource;
import kang20.ytcreator.storage.db.BaseEntity;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLRestriction;
import kang20.ytcreator.storage.db.EnumColumns;

@Entity
@SQLRestriction(BaseEntity.ACTIVE_ONLY)
@Table(
	name = "subscription_histories",
	indexes = @Index(name = "ix_subscription_histories_order_id", columnList = "order_id")
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SubscriptionHistoryEntity extends BaseEntity {

	private static final int ORDER_ID_LENGTH = 64;

	private static final int ENUM_LENGTH = 20;

	private static final int CHANGE_REASON_LENGTH = 40;

	@Column(name = "source", nullable = false, updatable = false, length = ENUM_LENGTH)
	private String source;

	@Column(name = "order_id", nullable = false, updatable = false, length = ORDER_ID_LENGTH)
	private String orderId;

	@Column(name = "user_id", updatable = false)
	private Long userId;

	@Column(name = "change_reason", updatable = false, length = CHANGE_REASON_LENGTH)
	private String changeReason;

	@Column(name = "occurred_at", updatable = false)
	private LocalDateTime occurredAt;

	@Embedded
	@AttributeOverrides({
		@AttributeOverride(name = "status", column = @Column(name = "before_status",
			length = SubscriptionSnapshot.STATUS_LENGTH, updatable = false)),
		@AttributeOverride(name = "expiresAt", column = @Column(name = "before_expires_at", updatable = false)),
		@AttributeOverride(name = "autoRenew", column = @Column(name = "before_auto_renew", updatable = false))
	})
	private SubscriptionSnapshot before;

	@Embedded
	@AttributeOverrides({
		@AttributeOverride(name = "status", column = @Column(name = "after_status",
			length = SubscriptionSnapshot.STATUS_LENGTH, updatable = false)),
		@AttributeOverride(name = "expiresAt", column = @Column(name = "after_expires_at", updatable = false)),
		@AttributeOverride(name = "autoRenew", column = @Column(name = "after_auto_renew", updatable = false))
	})
	private SubscriptionSnapshot after;

	@Column(name = "result", nullable = false, updatable = false, length = ENUM_LENGTH)
	private String result;

	private SubscriptionHistoryEntity(SubscriptionHistorySource source, String orderId, Long userId,
			String changeReason, LocalDateTime occurredAt, SubscriptionSnapshot before, SubscriptionSnapshot after,
			SubscriptionHistoryResult result) {
		this.source = requireNonNull(source).name();
		this.orderId = requireNonNull(orderId);
		this.userId = userId;
		this.changeReason = changeReason;
		this.occurredAt = occurredAt;
		this.before = before;
		this.after = requireNonNull(after);
		this.result = requireNonNull(result).name();
	}

	public static SubscriptionHistoryEntity webhook(String orderId, String changeReason, LocalDateTime occurredAt,
			SubscriptionSnapshot before, SubscriptionSnapshot after, SubscriptionHistoryResult result) {
		return new SubscriptionHistoryEntity(SubscriptionHistorySource.WEBHOOK, orderId, null, changeReason,
			occurredAt, before, after, result);
	}

	public static SubscriptionHistoryEntity recheck(String orderId, Long userId, SubscriptionSnapshot before,
			SubscriptionSnapshot after) {
		return new SubscriptionHistoryEntity(SubscriptionHistorySource.RECHECK, orderId, requireNonNull(userId),
			null, null, requireNonNull(before), after, SubscriptionHistoryResult.APPLIED);
	}

	public SubscriptionHistorySource getSource() {
		return EnumColumns.valueOf(SubscriptionHistorySource.class, source);
	}

	public SubscriptionHistoryResult getResult() {
		return EnumColumns.valueOf(SubscriptionHistoryResult.class, result);
	}
}
