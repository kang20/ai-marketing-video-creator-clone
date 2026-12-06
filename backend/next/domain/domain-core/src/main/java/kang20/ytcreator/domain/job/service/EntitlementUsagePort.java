package kang20.ytcreator.domain.job.service;

public interface EntitlementUsagePort {

	void reserve(Long userId, Long usageKey);

	void confirm(Long usageKey);

	void release(Long usageKey);
}
