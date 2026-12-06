package kang20.ytcreator.storage.db.payment;

import static java.util.Objects.requireNonNull;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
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
	name = "payments",
	uniqueConstraints = @UniqueConstraint(name = "uk_payments_order_id", columnNames = "order_id"),
	indexes = @Index(name = "ix_payments_user_id", columnList = "user_id")
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PaymentEntity extends BaseEntity {

	private static final int ORDER_ID_LENGTH = 64;

	private static final int SKU_LENGTH = 128;

	private static final int PRODUCT_TYPE_LENGTH = 16;

	@Column(name = "order_id", nullable = false, updatable = false, length = ORDER_ID_LENGTH)
	private String orderId;

	@Column(name = "user_id", nullable = false, updatable = false)
	private Long userId;

	@Column(name = "sku", nullable = false, updatable = false, length = SKU_LENGTH)
	private String sku;

	@Column(name = "product_type", nullable = false, updatable = false, length = PRODUCT_TYPE_LENGTH)
	private String productType;

	public PaymentEntity(String orderId, Long userId, String sku, ProductType productType) {
		this.orderId = requireNonNull(orderId);
		this.userId = requireNonNull(userId);
		this.sku = requireNonNull(sku);
		this.productType = requireNonNull(productType).name();
	}

	public ProductType getProductType() {
		return EnumColumns.valueOf(ProductType.class, productType);
	}

	public boolean ownedBy(Long userId) {
		return this.userId.equals(userId);
	}
}
