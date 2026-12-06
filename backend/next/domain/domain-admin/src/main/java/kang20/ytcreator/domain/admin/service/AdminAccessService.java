package kang20.ytcreator.domain.admin.service;

import java.time.LocalDateTime;
import java.util.Optional;
import kang20.ytcreator.domain.admin.model.AdminAccess;
import kang20.ytcreator.domain.admin.model.AdminAccount;
import kang20.ytcreator.domain.admin.model.MasterFeature;
import kang20.ytcreator.storage.db.admin.AdminAccountEntity;
import kang20.ytcreator.storage.db.admin.AdminAccountRepository;
import kang20.ytcreator.storage.db.admin.AdminPermissionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdminAccessService {

	private final AdminAccountRepository accountRepository;

	private final AdminPermissionRepository permissionRepository;

	private final AdminKeyHasher keyHasher;

	private final AdminKeyFailureLimiter failureLimiter;

	@Transactional(readOnly = true)
	public AdminAccess authenticate(String key, String clientIp, LocalDateTime now) {
		if (failureLimiter.isBlocked(clientIp, now)) {
			log.warn("[admin] 인증 실패가 많은 IP 의 요청을 거부했다. clientIp={}", clientIp);
			return AdminAccess.blocked();
		}

		Optional<AdminAccount> account = findByKey(key);
		if (account.isEmpty()) {
			failureLimiter.recordFailure(clientIp, now);
			log.warn("[admin] 운영자 키 인증에 실패했다. clientIp={}", clientIp);
			return AdminAccess.unauthenticated();
		}
		return AdminAccess.granted(account.get());
	}

	@Transactional(readOnly = true)
	public boolean isPermitted(AdminAccount account, String feature) {
		if (feature == null) {
			return false;
		}
		if (account.isMaster()) {
			return true;
		}
		return !MasterFeature.KEYS.contains(feature)
			&& permissionRepository.existsByAccountIdAndFeatureAndEnabledTrue(account.id(), feature);
	}

	private Optional<AdminAccount> findByKey(String key) {
		if (!StringUtils.hasText(key)) {
			return Optional.empty();
		}
		return accountRepository.findByKeyHash(keyHasher.hash(key))
			.filter(entity -> keyHasher.matches(key, entity.getKeyHash()))
			.map(AdminAccessService::toAdminAccount);
	}

	private static AdminAccount toAdminAccount(AdminAccountEntity entity) {
		return new AdminAccount(entity.getId(), entity.getName(), entity.getGrade());
	}
}
