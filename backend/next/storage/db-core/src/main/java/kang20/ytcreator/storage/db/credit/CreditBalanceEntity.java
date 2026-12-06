package kang20.ytcreator.storage.db.credit;

import static java.util.Objects.requireNonNull;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.PostLoad;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import kang20.ytcreator.storage.db.BaseEntity;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLRestriction;

@Entity
@SQLRestriction(BaseEntity.ACTIVE_ONLY)
@Table(
	name = "credit_balances",
	uniqueConstraints = @UniqueConstraint(name = "uk_credit_balances_user_id", columnNames = "user_id")
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CreditBalanceEntity extends BaseEntity {

	public static final Long OPENING_BALANCE = 0L;

	@Column(name = "user_id", nullable = false, updatable = false)
	private Long userId;

	@Column(name = "balance", nullable = false)
	private Long balance;

	private CreditBalanceEntity(Long userId, Long balance) {
		this.userId = requireNonNull(userId);
		this.balance = requireNonNegative(balance);
	}

	public static CreditBalanceEntity open(Long userId) {
		return new CreditBalanceEntity(userId, OPENING_BALANCE);
	}

	public static CreditBalanceEntity signup(Long userId, Long grantAmount) {
		return new CreditBalanceEntity(userId, OPENING_BALANCE + grantAmount);
	}

	public void plus(Long balance) {
		this.balance = requireNonNegative(this.balance + balance);
	}

	public boolean covers(Long amount) {
		return this.balance >= amount;
	}

	public void minus(Long amount) {
		this.balance = requireNonNegative(this.balance - amount);
	}

	@PostLoad
	private void validate() {
		requireNonNegative(balance);
	}

	private static Long requireNonNegative(Long balance) {
		requireNonNull(balance, "잔고는 비어 있을 수 없다");
		if (balance < 0) {
			throw new IllegalArgumentException("잔고는 음수가 될 수 없다");
		}
		return balance;
	}
}
