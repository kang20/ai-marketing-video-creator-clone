package kang20.ytcreator.domain.admin.service;

import java.util.UUID;
import kang20.ytcreator.domain.admin.model.AdminAccount;
import kang20.ytcreator.domain.admin.model.AdminCreditGrant;
import kang20.ytcreator.domain.admin.model.AdminCreditGrantResult;
import kang20.ytcreator.domain.admin.model.AdminCreditStatus;
import kang20.ytcreator.domain.admin.model.AdminCreditUsage;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.model.payment.ProductType;
import kang20.ytcreator.storage.db.credit.CreditBalanceEntity;
import kang20.ytcreator.storage.db.credit.CreditBalanceRepository;
import kang20.ytcreator.storage.db.credit.CreditHistoryEntity;
import kang20.ytcreator.storage.db.credit.CreditHistoryRepository;
import kang20.ytcreator.storage.db.entitlement.EntitlementUsageEntity;
import kang20.ytcreator.storage.db.entitlement.EntitlementUsageRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdminCreditService {

	public static final int MIN_GRANT_COUNT = 1;

	public static final int MAX_GRANT_COUNT = 10;

	static final String GRANT_ID_PREFIX = "admin-grant-";

	private final AdminUserReader userReader;

	private final CreditBalanceRepository balanceRepository;

	private final CreditHistoryRepository historyRepository;

	private final EntitlementUsageRepository usageRepository;

	@Transactional(readOnly = true)
	public AdminCreditStatus find(Long userId) {
		userReader.findById(userId);
		long balance = balanceRepository.findByUserId(userId).map(CreditBalanceEntity::getBalance).orElse(0L);
		return new AdminCreditStatus(balance,
			historyRepository.findTop50ByUserIdOrderByIdDesc(userId).stream()
				.map(AdminCreditService::toAdminCreditGrant)
				.toList(),
			usageRepository.findTop50ByUserIdAndProductTypeOrderByIdDesc(userId, ProductType.CREDIT.name()).stream()
				.map(AdminCreditService::toAdminCreditUsage)
				.toList());
	}

	@Transactional
	public AdminCreditGrantResult grant(AdminAccount admin, Long userId, int count) {
		if (count < MIN_GRANT_COUNT || count > MAX_GRANT_COUNT) {
			throw new CoreException(ErrorType.INVALID_REQUEST);
		}
		userReader.findById(userId);
		CreditBalanceEntity balance = balanceRepository.findWithLockByUserId(userId)
			.orElseThrow(() -> new IllegalStateException("잔고 행이 없는 사용자다. userId=" + userId));

		Long beforeBalance = balance.getBalance();
		balance.plus((long) count);
		String grantId = GRANT_ID_PREFIX + UUID.randomUUID();

		historyRepository.save(
			CreditHistoryEntity.manual(userId, grantId, beforeBalance, balance.getBalance(), admin.id()));

		log.info("[admin] 횟수권을 수동 지급했다. userId={}, count={}, adminAccountId={}, grantId={}",
			userId, count, admin.id(), grantId);
		return new AdminCreditGrantResult(grantId, balance.getBalance());
	}

	private static AdminCreditGrant toAdminCreditGrant(CreditHistoryEntity entity) {
		return new AdminCreditGrant(entity.getOrderId(), entity.getGrantType(), entity.getAdminAccountId(),
			entity.getBeforeBalance(), entity.getAfterBalance(), entity.getCreatedAt());
	}

	private static AdminCreditUsage toAdminCreditUsage(EntitlementUsageEntity entity) {
		return new AdminCreditUsage(entity.getUsageKey(), entity.getState(), entity.getCreatedAt());
	}
}
