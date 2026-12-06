package kang20.ytcreator.domain.credit.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import kang20.ytcreator.domain.entitlement.service.EntitlementProductGranter;
import kang20.ytcreator.model.payment.ProductType;
import kang20.ytcreator.storage.db.credit.CreditBalanceRepository;
import kang20.ytcreator.storage.db.credit.CreditHistoryEntity;
import kang20.ytcreator.storage.db.credit.CreditHistoryRepository;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class CreditService implements EntitlementProductGranter {
	private final CreditBalanceRepository creditBalanceRepository;
	private final CreditHistoryRepository creditHistoryRepository;

	private static final Long GRANT_NUMBER = 1L;

	@Override
	public ProductType supportedType() {
		return ProductType.CREDIT;
	}

	@Override
	@Transactional
	public void grant(Long userId, String orderId) {
		// NOTE : 이미 사용자 등록시 creditBalance 데이터 생성 가정
		var creditBalance = creditBalanceRepository.findWithLockByUserId(userId)
			.orElseThrow(() -> new IllegalStateException("잔고 행이 없는 사용자다. userId=" + userId));

		Long beforeBalance = creditBalance.getBalance();

		creditBalance.plus(GRANT_NUMBER);

		creditHistoryRepository.save(
			CreditHistoryEntity.order(userId, orderId, beforeBalance, creditBalance.getBalance()));
	}
}
