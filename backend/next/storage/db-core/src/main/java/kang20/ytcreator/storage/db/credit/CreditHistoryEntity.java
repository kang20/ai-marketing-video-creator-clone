package kang20.ytcreator.storage.db.credit;

import static java.util.Objects.requireNonNull;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.PostLoad;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import kang20.ytcreator.model.credit.CreditGrantType;
import kang20.ytcreator.storage.db.BaseEntity;
import kang20.ytcreator.storage.db.EnumColumns;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLRestriction;

@Entity
@SQLRestriction(BaseEntity.ACTIVE_ONLY)
@Table(
	name = "credit_histories",
	uniqueConstraints = @UniqueConstraint(name = "uk_credit_histories_order_id", columnNames = "order_id"),
	indexes = @Index(name = "ix_credit_histories_user_id", columnList = "user_id")
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CreditHistoryEntity extends BaseEntity {

	private static final int ORDER_ID_LENGTH = 64;

	private static final int GRANT_TYPE_LENGTH = 16;

	@Column(name = "user_id", nullable = false, updatable = false)
	private Long userId;

	@Column(name = "order_id", nullable = false, updatable = false, length = ORDER_ID_LENGTH)
	private String orderId;

	@Column(name = "grant_type", updatable = false, length = GRANT_TYPE_LENGTH)
	private String grantType;

	@Column(name = "before_balance", nullable = false, updatable = false)
	private Long beforeBalance;

	@Column(name = "after_balance", nullable = false, updatable = false)
	private Long afterBalance;

	@Column(name = "admin_account_id", updatable = false)
	private Long adminAccountId;

	private CreditHistoryEntity(Long userId, String orderId, CreditGrantType grantType, Long beforeBalance,
			Long afterBalance, Long adminAccountId) {
		this.userId = requireNonNull(userId);
		this.orderId = requireNonNull(orderId);
		this.grantType = grantType.name();
		this.beforeBalance = requireNonNegative(beforeBalance);
		this.afterBalance = requireNonNegative(afterBalance);
		this.adminAccountId = adminAccountId;
	}

	public static CreditHistoryEntity order(Long userId, String orderId, Long beforeBalance, Long afterBalance) {
		return new CreditHistoryEntity(userId, orderId, CreditGrantType.ORDER, beforeBalance, afterBalance, null);
	}

	public static CreditHistoryEntity manual(Long userId, String grantId, Long beforeBalance, Long afterBalance,
			Long adminAccountId) {
		return new CreditHistoryEntity(userId, grantId, CreditGrantType.MANUAL, beforeBalance, afterBalance,
			requireNonNull(adminAccountId, "운영자 수동 지급에는 지급한 운영자가 있어야 한다"));
	}

	public static CreditHistoryEntity signup(Long userId, String grantId, Long beforeBalance, Long afterBalance) {
		return new CreditHistoryEntity(userId, grantId, CreditGrantType.SIGNUP, beforeBalance, afterBalance, null);
	}

	public CreditGrantType getGrantType() {
		return EnumColumns.valueOf(CreditGrantType.class, grantType);
	}

	@PostLoad
	private void validate() {
		getGrantType();
	}

	private static Long requireNonNegative(Long balance) {
		requireNonNull(balance, "잔고는 비어 있을 수 없다");
		if (balance < 0) {
			throw new IllegalArgumentException("잔고는 음수가 될 수 없다");
		}
		return balance;
	}
}
