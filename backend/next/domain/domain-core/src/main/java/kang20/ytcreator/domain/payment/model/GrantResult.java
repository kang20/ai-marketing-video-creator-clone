package kang20.ytcreator.domain.payment.model;

import kang20.ytcreator.model.payment.ProductType;

public record GrantResult(boolean granted, String orderId, ProductType productType) {

	public static GrantResult of(Payment payment) {
		return new GrantResult(true, payment.orderId(), payment.productType());
	}
}
