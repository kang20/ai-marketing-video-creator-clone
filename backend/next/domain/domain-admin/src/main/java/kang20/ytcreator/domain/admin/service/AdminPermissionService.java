package kang20.ytcreator.domain.admin.service;

import java.util.Optional;
import kang20.ytcreator.domain.admin.model.MasterFeature;
import kang20.ytcreator.model.admin.AdminGrade;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.storage.db.admin.AdminAccountEntity;
import kang20.ytcreator.storage.db.admin.AdminAccountRepository;
import kang20.ytcreator.storage.db.admin.AdminPermissionEntity;
import kang20.ytcreator.storage.db.admin.AdminPermissionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdminPermissionService {

	private final AdminAccountRepository accountRepository;

	private final AdminPermissionRepository permissionRepository;

	private final AdminFeatureCatalog featureCatalog;

	@Transactional
	public void change(Long accountId, String feature, boolean enabled) {
		AdminAccountEntity account = accountRepository.findWithLockById(accountId)
			.orElseThrow(() -> new CoreException(ErrorType.ADMIN_ACCOUNT_NOT_FOUND));
		if (account.getGrade() != AdminGrade.OPERATOR || !isGrantable(feature)) {
			throw new CoreException(ErrorType.INVALID_REQUEST);
		}

		Optional<AdminPermissionEntity> existing = permissionRepository.findByAccountIdAndFeature(accountId, feature);
		if (existing.isPresent()) {
			apply(existing.get(), enabled);
		} else if (enabled) {
			permissionRepository.save(new AdminPermissionEntity(accountId, feature));
		}
		log.info("[admin] 기능 권한을 바꿨다. accountId={}, feature={}, enabled={}", accountId, feature, enabled);
	}

	private boolean isGrantable(String feature) {
		return !MasterFeature.KEYS.contains(feature) && featureCatalog.features().contains(feature);
	}

	private static void apply(AdminPermissionEntity permission, boolean enabled) {
		if (enabled) {
			permission.enable();
		} else {
			permission.disable();
		}
	}
}
