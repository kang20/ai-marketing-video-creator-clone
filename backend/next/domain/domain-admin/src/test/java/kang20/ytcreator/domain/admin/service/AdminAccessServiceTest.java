package kang20.ytcreator.domain.admin.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Optional;
import kang20.ytcreator.domain.admin.model.AdminAccess;
import kang20.ytcreator.domain.admin.model.AdminAccessDecision;
import kang20.ytcreator.model.admin.AdminGrade;
import kang20.ytcreator.storage.db.admin.AdminAccountEntity;
import kang20.ytcreator.storage.db.admin.AdminAccountRepository;
import kang20.ytcreator.storage.db.admin.AdminPermissionRepository;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AdminAccessServiceTest {

	private static final String KEY = "ytca_presented";

	private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 13, 12, 0);

	private final AdminAccountRepository accountRepository = mock(AdminAccountRepository.class);

	private final AdminKeyHasher keyHasher = mock(AdminKeyHasher.class);

	private final AdminAccessService service = new AdminAccessService(accountRepository,
		mock(AdminPermissionRepository.class), keyHasher, new AdminKeyFailureLimiter());

	@Test
	@Verification("admin-011")
	@DisplayName("저장소가 돌려준 계정이라도 상수 시간 대조가 맞지 않으면 인증하지 않는다")
	void 상수_시간_대조가_틀리면_인증하지_않는다() {
		AdminAccountEntity stored = new AdminAccountEntity("kang", AdminGrade.MASTER, "stored-hash");
		when(keyHasher.hash(KEY)).thenReturn("stored-hash");
		when(accountRepository.findByKeyHash("stored-hash")).thenReturn(Optional.of(stored));
		when(keyHasher.matches(KEY, "stored-hash")).thenReturn(false);

		AdminAccess access = service.authenticate(KEY, "203.0.113.9", NOW);

		assertThat(access.decision()).isEqualTo(AdminAccessDecision.UNAUTHENTICATED);
	}
}
