package kang20.ytcreator.domain.entitlement.service;

import kang20.ytcreator.model.payment.ProductType;

public interface EntitlementProductGranter {

	ProductType supportedType();

	void grant(Long userId, String orderId);
}
