package kang20.ytcreator.api.payment.dto;

import kang20.ytcreator.domain.payment.model.GrantResult;
import kang20.ytcreator.model.payment.ProductType;

public record GrantResponse(boolean granted, String orderId, ProductType productType) {

	public static GrantResponse of(GrantResult result) {
		return new GrantResponse(result.granted(), result.orderId(), result.productType());
	}
}
