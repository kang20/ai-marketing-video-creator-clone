package kang20.ytcreator.domain.entitlement.service;

import kang20.ytcreator.domain.entitlement.model.EntitlementUsage;
import kang20.ytcreator.domain.job.service.EntitlementUsagePort;
import kang20.ytcreator.model.payment.ProductType;
import kang20.ytcreator.storage.db.entitlement.EntitlementUsageEntity;
import kang20.ytcreator.storage.db.entitlement.EntitlementUsageRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class EntitlementUsageService implements EntitlementUsagePort {
	private final EntitlementUsageReserver usageReserver;
	private final EntitlementCreditCounter creditCounter;
	private final EntitlementUsageRepository usageRepository;

	@Override
	@Transactional
	public void reserve(Long userId, Long usageKey) {
		ProductType productType = usageReserver.reserve(userId);

		usageRepository.save(new EntitlementUsageEntity(userId, usageKey, productType));
	}

	@Override
	@Transactional
	public void confirm(Long usageKey) {
		var found = usageRepository.findWithLockByUsageKey(usageKey);
		if (found.isEmpty()) { // NOTE : 예외를 반환안하는 이유는 보통의 경우에는 발생하지 않기 때문에 상위 호출의 롤백을 유도하지 않게 하기 위함
			log.warn("[entitlement-usage] 이용 기록이 없는 이용 키로 확정이 왔다. usageKey={}", usageKey);
			return;
		}

		var entity = found.get();
		EntitlementUsage usage = toUsage(entity);

		if (usage.isReleased()) {
			log.warn("[entitlement-usage] 반환한 이용에 확정이 왔다. usageKey={}", usageKey);
			return;
		}
		if (usage.isReserved()) {
			entity.confirm();
		}
	}

	@Override
	@Transactional
	public void release(Long usageKey) {
		var found = usageRepository.findWithLockByUsageKey(usageKey);
		if (found.isEmpty()) {
			log.warn("[entitlement-usage] 이용 기록이 없는 이용 키로 반환이 왔다. usageKey={}", usageKey);
			return;
		}

		var entity = found.get();
		EntitlementUsage usage = toUsage(entity);
		if (usage.isConfirmed()) {
			log.warn("[entitlement-usage] 확정한 이용에 반환이 왔다. usageKey={}", usageKey);
			return;
		}
		if (usage.isReserved()) {
			entity.release();
			if (usage.usesCredit()) {
				creditCounter.increment(usage.userId());
			}
		}
	}

	private EntitlementUsage toUsage(EntitlementUsageEntity entity) {
		return new EntitlementUsage(entity.getUserId(), entity.getUsageKey(), entity.getProductType(), entity.getState());
	}
}
