package kang20.ytcreator.domain.entitlement.service;

public interface EntitlementCreditCounter {

	boolean decrement(Long userId);

	void increment(Long userId);

	long balance(Long userId);
}
