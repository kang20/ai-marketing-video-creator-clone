package kang20.ytcreator.storage.db.entitlement;

import static java.util.Objects.requireNonNull;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import kang20.ytcreator.model.entitlement.UsageState;
import kang20.ytcreator.model.payment.ProductType;
import kang20.ytcreator.storage.db.BaseEntity;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLRestriction;
import kang20.ytcreator.storage.db.EnumColumns;

@Entity
@SQLRestriction(BaseEntity.ACTIVE_ONLY)
@Table(
	name = "entitlement_usages",
	uniqueConstraints = @UniqueConstraint(name = "uk_entitlement_usages_usage_key", columnNames = "usage_key"),
	indexes = @Index(name = "ix_entitlement_usages_user_id", columnList = "user_id")
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class EntitlementUsageEntity extends BaseEntity {

	private static final int PRODUCT_TYPE_LENGTH = 16;

	private static final int STATE_LENGTH = 16;

	@Column(name = "user_id", nullable = false, updatable = false)
	private Long userId;

	@Column(name = "usage_key", nullable = false, updatable = false)
	private Long usageKey;

	@Column(name = "product_type", nullable = false, updatable = false, length = PRODUCT_TYPE_LENGTH)
	private String productType;

	@Column(name = "state", nullable = false, length = STATE_LENGTH)
	private String state;

	public EntitlementUsageEntity(Long userId, Long usageKey, ProductType productType) {
		this.userId = requireNonNull(userId);
		this.usageKey = requireNonNull(usageKey);
		this.productType = requireNonNull(productType).name();
		this.state = UsageState.RESERVED.name();
	}

	public ProductType getProductType() {
		return EnumColumns.valueOf(ProductType.class, productType);
	}

	public UsageState getState() {
		return EnumColumns.valueOf(UsageState.class, state);
	}

	public void confirm() {
		requireReserved();
		state = UsageState.CONFIRMED.name();
	}

	public void release() {
		requireReserved();
		state = UsageState.RELEASED.name();
	}

	private void requireReserved() {
		if (getState() != UsageState.RESERVED) {
			throw new IllegalStateException("예약 상태의 이용만 확정하거나 반환한다. state=" + state);
		}
	}
}
