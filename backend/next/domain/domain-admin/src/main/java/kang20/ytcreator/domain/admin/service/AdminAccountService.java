package kang20.ytcreator.domain.admin.service;

import java.util.List;
import kang20.ytcreator.domain.admin.model.AdminAccountCreation;
import kang20.ytcreator.domain.admin.model.AdminKeyIssueResult;
import kang20.ytcreator.model.admin.AdminGrade;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.storage.db.admin.AdminAccountEntity;
import kang20.ytcreator.storage.db.admin.AdminAccountRepository;
import kang20.ytcreator.storage.db.admin.AdminPermissionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdminAccountService {

	private final AdminAccountRepository accountRepository;

	private final AdminPermissionRepository permissionRepository;

	private final AdminKeyGenerator keyGenerator;

	private final AdminKeyHasher keyHasher;

	@Transactional
	public AdminKeyIssueResult create(AdminAccountCreation creation) {
		String key = keyGenerator.generate();
		AdminAccountEntity saved = accountRepository.save(
			new AdminAccountEntity(creation.name(), creation.grade(), keyHasher.hash(key)));
		log.info("[admin] 운영자 계정을 만들었다. accountId={}, grade={}", saved.getId(), saved.getGrade());
		return new AdminKeyIssueResult(saved.getId(), key);
	}

	@Transactional
	public AdminKeyIssueResult reissueKey(Long accountId) {
		AdminAccountEntity account = findWithLock(accountId);
		String key = keyGenerator.generate();
		account.replaceKeyHash(keyHasher.hash(key));
		log.info("[admin] 운영자 키를 다시 발급했다 — 이전 키는 쓸 수 없다. accountId={}", accountId);
		return new AdminKeyIssueResult(account.getId(), key);
	}

	@Transactional
	public void revoke(Long accountId) {
		List<AdminAccountEntity> masters = lockMasters();
		AdminAccountEntity account = findWithLock(accountId);
		requireAnotherMaster(account, masters);
		account.delete();
		log.info("[admin] 운영자 계정을 폐기했다. accountId={}", accountId);
	}

	@Transactional
	public void changeGrade(Long accountId, AdminGrade grade) {
		List<AdminAccountEntity> masters = lockMasters();
		AdminAccountEntity account = findWithLock(accountId);
		boolean demoted = grade == AdminGrade.OPERATOR && account.getGrade() == AdminGrade.MASTER;
		if (demoted) {
			requireAnotherMaster(account, masters);
		}
		account.changeGrade(grade);
		if (demoted) {
			permissionRepository.disableAllByAccountId(accountId);
		}
		log.info("[admin] 운영자 등급을 바꿨다. accountId={}, grade={}", accountId, grade);
	}

	private List<AdminAccountEntity> lockMasters() {
		return accountRepository.findWithLockByGrade(AdminGrade.MASTER.name());
	}

	private AdminAccountEntity findWithLock(Long accountId) {
		return accountRepository.findWithLockById(accountId)
			.orElseThrow(() -> new CoreException(ErrorType.ADMIN_ACCOUNT_NOT_FOUND));
	}

	private static void requireAnotherMaster(AdminAccountEntity account, List<AdminAccountEntity> masters) {
		if (account.getGrade() == AdminGrade.MASTER && masters.size() <= 1) {
			throw new CoreException(ErrorType.ADMIN_LAST_MASTER);
		}
	}
}
