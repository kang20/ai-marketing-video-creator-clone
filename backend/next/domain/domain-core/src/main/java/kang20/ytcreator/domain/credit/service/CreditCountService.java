package kang20.ytcreator.domain.credit.service;

import kang20.ytcreator.domain.entitlement.service.EntitlementCreditCounter;
import kang20.ytcreator.storage.db.credit.CreditBalanceEntity;
import kang20.ytcreator.storage.db.credit.CreditBalanceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CreditCountService implements EntitlementCreditCounter {
	private final CreditBalanceRepository creditBalanceRepository;

	private static final Long UNIT = 1L;

	@Override
	@Transactional
	public boolean decrement(Long userId) {
		var creditBalance = lockBalance(userId);
		if (!creditBalance.covers(UNIT)) {
			return false;
		}

		creditBalance.minus(UNIT);
		return true;
	}

	@Override
	@Transactional
	public void increment(Long userId) {
		lockBalance(userId).plus(UNIT);
	}

	@Override
	@Transactional(readOnly = true)
	public long balance(Long userId) {
		return creditBalanceRepository.findByUserId(userId).map(CreditBalanceEntity::getBalance).orElse(0L);
	}

	private CreditBalanceEntity lockBalance(Long userId) {
		return creditBalanceRepository.findWithLockByUserId(userId)
			.orElseThrow(() -> new IllegalStateException("잔고 행이 없는 사용자다. userId=" + userId));
	}
}
