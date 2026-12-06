package kang20.ytcreator.domain.admin.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.time.LocalDateTime;
import kang20.ytcreator.ContextTest;
import kang20.ytcreator.domain.admin.AdminFixture;
import kang20.ytcreator.domain.admin.TestAdminFeatureCatalog;
import kang20.ytcreator.domain.admin.model.AdminKeyIssueResult;
import kang20.ytcreator.domain.admin.model.MasterFeature;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.storage.db.admin.AdminAccountRepository;
import kang20.ytcreator.storage.db.admin.AdminPermissionRepository;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class AdminPermissionServiceTest extends ContextTest {

	private static final String FEATURE = TestAdminFeatureCatalog.MEMBER_VIEW;

	private static final String OTHER_FEATURE = TestAdminFeatureCatalog.TICKET_GRANT;

	private static final Long MISSING = Long.MAX_VALUE;

	@Autowired
	private AdminPermissionService permissionService;

	@Autowired
	private AdminAccountService accountService;

	@Autowired
	private AdminAccessService accessService;

	@Autowired
	private AdminAccountRepository accountRepository;

	@Autowired
	private AdminPermissionRepository permissionRepository;

	@BeforeEach
	void clean() {
		permissionRepository.deleteAll();
		accountRepository.deleteAll();
	}

	@Test
	@Verification("admin-017")
	@DisplayName("OPERATOR 에게 기능을 켜면 다음 요청부터 그 기능을 쓸 수 있다")
	void 켠_기능은_다음_요청부터_쓴다() {
		AdminKeyIssueResult operator = AdminFixture.operator(accountService);

		permissionService.change(operator.accountId(), FEATURE, true);

		assertThat(isPermitted(operator, FEATURE)).isTrue();
	}

	@Test
	@Verification("admin-017")
	@DisplayName("기능 하나를 켜도 켜지 않은 다른 기능은 쓸 수 없다")
	void 켠_기능만_쓴다() {
		AdminKeyIssueResult operator = AdminFixture.operator(accountService);

		permissionService.change(operator.accountId(), FEATURE, true);

		assertThat(isPermitted(operator, OTHER_FEATURE)).isFalse();
	}

	@Test
	@Verification("admin-018")
	@DisplayName("켰다가 끈 기능은 다음 요청부터 쓸 수 없다")
	void 끈_기능은_쓸_수_없다() {
		AdminKeyIssueResult operator = AdminFixture.operator(accountService);
		permissionService.change(operator.accountId(), FEATURE, true);

		permissionService.change(operator.accountId(), FEATURE, false);

		assertThat(isPermitted(operator, FEATURE)).isFalse();
	}

	@Test
	@Verification("admin-018")
	@DisplayName("켠 적 없는 기능을 꺼도 그 기능은 꺼진 채다")
	void 켠_적_없는_기능을_꺼도_꺼진_채다() {
		AdminKeyIssueResult operator = AdminFixture.operator(accountService);

		permissionService.change(operator.accountId(), FEATURE, false);

		assertThat(isPermitted(operator, FEATURE)).isFalse();
		assertThat(permissionRepository.count()).isZero();
	}

	@Test
	@Verification("admin-017")
	@DisplayName("끈 기능을 다시 켜면 다시 쓸 수 있다")
	void 끈_기능을_다시_켠다() {
		AdminKeyIssueResult operator = AdminFixture.operator(accountService);
		permissionService.change(operator.accountId(), FEATURE, true);
		permissionService.change(operator.accountId(), FEATURE, false);

		permissionService.change(operator.accountId(), FEATURE, true);

		assertThat(isPermitted(operator, FEATURE)).isTrue();
	}

	@Test
	@Verification("admin-019")
	@DisplayName("MASTER 전용 기능은 OPERATOR 에게 켤 수 없고 아무것도 남지 않는다")
	void MASTER_전용_기능은_켤_수_없다() {
		AdminKeyIssueResult operator = AdminFixture.operator(accountService);

		assertThat(MasterFeature.KEYS).allSatisfy(feature ->
			assertErrorType(() -> permissionService.change(operator.accountId(), feature, true),
				ErrorType.INVALID_REQUEST));
		assertThat(permissionRepository.count()).isZero();
	}

	@Test
	@Verification("admin-020")
	@DisplayName("한 OPERATOR 에게 켠 기능은 다른 OPERATOR 에게 적용되지 않는다")
	void 기능_권한은_OPERATOR_마다_따로다() {
		AdminKeyIssueResult granted = AdminFixture.operator(accountService);
		AdminKeyIssueResult other = AdminFixture.operator(accountService);

		permissionService.change(granted.accountId(), FEATURE, true);

		assertThat(isPermitted(other, FEATURE)).isFalse();
	}

	@Test
	@Verification("admin-020")
	@DisplayName("한 OPERATOR 의 기능을 꺼도 다른 OPERATOR 의 기능은 켜진 채다")
	void 한_OPERATOR_를_꺼도_다른_OPERATOR_는_그대로다() {
		AdminKeyIssueResult revoked = AdminFixture.operator(accountService);
		AdminKeyIssueResult kept = AdminFixture.operator(accountService);
		permissionService.change(revoked.accountId(), FEATURE, true);
		permissionService.change(kept.accountId(), FEATURE, true);

		permissionService.change(revoked.accountId(), FEATURE, false);

		assertThat(isPermitted(kept, FEATURE)).isTrue();
	}

	@Test
	@DisplayName("카탈로그에 없는 기능은 켤 수 없다")
	void 모르는_기능은_켤_수_없다() {
		AdminKeyIssueResult operator = AdminFixture.operator(accountService);

		ThrowingCallable enable = () -> permissionService.change(operator.accountId(), "no.such.feature", true);

		assertErrorType(enable, ErrorType.INVALID_REQUEST);
	}

	@Test
	@DisplayName("MASTER 에게는 기능을 켜고 끄지 않는다 — MASTER 는 항상 전부 쓴다")
	void MASTER_에게는_기능을_켜지_않는다() {
		AdminKeyIssueResult master = AdminFixture.master(accountService);

		ThrowingCallable enable = () -> permissionService.change(master.accountId(), FEATURE, true);

		assertErrorType(enable, ErrorType.INVALID_REQUEST);
	}

	@Test
	@DisplayName("없는 운영자 계정의 기능은 바꿀 수 없다")
	void 없는_계정은_ADMIN_002_다() {
		ThrowingCallable enable = () -> permissionService.change(MISSING, FEATURE, true);

		assertErrorType(enable, ErrorType.ADMIN_ACCOUNT_NOT_FOUND);
	}

	private boolean isPermitted(AdminKeyIssueResult account, String feature) {
		return accessService.isPermitted(
			accessService.authenticate(account.key(), AdminFixture.newIp(), LocalDateTime.now()).account(), feature);
	}

	private static void assertErrorType(ThrowingCallable call, ErrorType expected) {
		Throwable thrown = catchThrowable(call);

		assertThat(thrown).isInstanceOf(CoreException.class);
		assertThat(((CoreException) thrown).getErrorType()).isEqualTo(expected);
	}
}
