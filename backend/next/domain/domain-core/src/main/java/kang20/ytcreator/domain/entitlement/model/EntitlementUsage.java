package kang20.ytcreator.domain.entitlement.model;

import kang20.ytcreator.model.entitlement.UsageState;
import kang20.ytcreator.model.payment.ProductType;

public record EntitlementUsage(
	Long userId,
	Long usageKey,
	ProductType productType,
	UsageState state
) {

	public boolean isReserved() {
		return state == UsageState.RESERVED;
	}

	public boolean isConfirmed() {
		return state == UsageState.CONFIRMED;
	}

	public boolean isReleased() {
		return state == UsageState.RELEASED;
	}

	public boolean usesCredit() {
		return productType == ProductType.CREDIT;
	}
}
