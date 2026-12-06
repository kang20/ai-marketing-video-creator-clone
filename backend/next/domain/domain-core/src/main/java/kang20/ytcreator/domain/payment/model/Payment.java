package kang20.ytcreator.domain.payment.model;

import java.time.LocalDateTime;
import kang20.ytcreator.model.payment.ProductType;

public record Payment(String orderId, Long userId, String sku, ProductType productType, LocalDateTime grantedAt) {

	public boolean ownedBy(Long userId) {
		return this.userId.equals(userId);
	}
}
