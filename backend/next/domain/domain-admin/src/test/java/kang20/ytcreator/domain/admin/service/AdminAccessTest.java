package kang20.ytcreator.domain.admin.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import kang20.ytcreator.ContextTest;
import kang20.ytcreator.domain.admin.AdminFixture;
import kang20.ytcreator.domain.admin.TestAdminFeatureCatalog;
import kang20.ytcreator.domain.admin.model.AdminAccess;
import kang20.ytcreator.domain.admin.model.AdminAccessDecision;
import kang20.ytcreator.domain.admin.model.AdminAccount;
import kang20.ytcreator.domain.admin.model.AdminKeyIssueResult;
import kang20.ytcreator.domain.admin.model.MasterFeature;
import kang20.ytcreator.model.admin.AdminGrade;
import kang20.ytcreator.storage.db.admin.AdminAccountRepository;
import kang20.ytcreator.storage.db.admin.AdminPermissionRepository;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class AdminAccessTest extends ContextTest {

	private static final String FEATURE = TestAdminFeatureCatalog.MEMBER_VIEW;

	@Autowired
	private AdminAccessService accessService;

	@Autowired
	private AdminAccountService accountService;

	@Autowired
	private AdminPermissionService permissionService;

	@Autowired
	private AdminAccountRepository accountRepository;

	@Autowired
	private AdminPermissionRepository permissionRepository;

	@Autowired
	private TestAdminFeatureCatalog featureCatalog;

	@BeforeEach
	void clean() {
		permissionRepository.deleteAll();
		accountRepository.deleteAll();
	}

	@Test
	@Verification("admin-010")
	@DisplayName("유효한 운영자 키는 통과하고 그 키의 운영자로 식별된다")
	void 유효한_키는_그_운영자로_통과한다() {
		AdminKeyIssueResult master = AdminFixture.master(accountService);

		AdminAccess access = authenticate(master.key());

		assertThat(access.decision()).isEqualTo(AdminAccessDecision.GRANTED);
		assertThat(access.account().id()).isEqualTo(master.accountId());
	}

	@Test
	@Verification("admin-011")
	@DisplayName("키가 없으면 인증 실패다")
	void 키가_없으면_인증_실패다() {
		AdminAccess access = authenticate(null);

		assertUnauthenticated(access);
	}

	@Test
	@Verification("admin-011")
	@DisplayName("발급한 적 없는 키는 인증 실패다")
	void 모르는_키는_인증_실패다() {
		AdminFixture.master(accountService);

		AdminAccess access = authenticate("ytca_unknown0000000000000000000000000000000000");

		assertUnauthenticated(access);
	}

	@Test
	@Verification({"admin-004", "admin-011"})
	@DisplayName("폐기된 운영자 계정의 키는 인증 실패다")
	void 폐기된_계정의_키는_인증_실패다() {
		AdminFixture.master(accountService);
		AdminKeyIssueResult revoked = AdminFixture.master(accountService);
		accountService.revoke(revoked.accountId());

		AdminAccess access = authenticate(revoked.key());

		assertUnauthenticated(access);
	}

	@Test
	@Verification("admin-007")
	@DisplayName("키를 다시 발급하면 이전 키는 인증 실패다")
	void 재발급하면_이전_키는_인증_실패다() {
		AdminKeyIssueResult master = AdminFixture.master(accountService);
		accountService.reissueKey(master.accountId());

		AdminAccess access = authenticate(master.key());

		assertUnauthenticated(access);
	}

	@Test
	@Verification("admin-007")
	@DisplayName("다시 발급한 키는 인증을 통과한다")
	void 재발급한_키는_통과한다() {
		AdminKeyIssueResult master = AdminFixture.master(accountService);
		AdminKeyIssueResult reissued = accountService.reissueKey(master.accountId());

		AdminAccess access = authenticate(reissued.key());

		assertThat(access.decision()).isEqualTo(AdminAccessDecision.GRANTED);
	}

	@Test
	@Verification("admin-014")
	@DisplayName("기능 권한이 없는 운영자는 인증은 되지만 그 기능은 허용되지 않는다")
	void 기능_권한이_없으면_허용되지_않는다() {
		AdminKeyIssueResult operator = AdminFixture.operator(accountService);

		AdminAccess access = authenticate(operator.key());

		assertThat(access.decision()).isEqualTo(AdminAccessDecision.GRANTED);
		assertThat(accessService.isPermitted(access.account(), FEATURE)).isFalse();
	}

	@Test
	@Verification("admin-015")
	@DisplayName("같은 IP 에서 1분에 10회를 넘게 실패하면 맞는 키도 거부된다")
	void 실패가_많은_IP_는_맞는_키도_거부된다() {
		AdminKeyIssueResult master = AdminFixture.master(accountService);
		String ip = AdminFixture.newIp();
		LocalDateTime now = LocalDateTime.now();
		for (int i = 0; i < 11; i++) {
			accessService.authenticate("ytca_wrong", ip, now);
		}

		AdminAccess access = accessService.authenticate(master.key(), ip, now);

		assertThat(access.decision()).isEqualTo(AdminAccessDecision.BLOCKED);
	}

	@Test
	@Verification("admin-016")
	@DisplayName("MASTER 는 카탈로그의 모든 기능을 쓸 수 있다")
	void MASTER_는_모든_기능을_쓴다() {
		AdminAccount master = authenticate(AdminFixture.master(accountService).key()).account();

		assertThat(featureCatalog.features()).allMatch(feature -> accessService.isPermitted(master, feature));
	}

	@Test
	@Verification("admin-031")
	@DisplayName("새로 만든 OPERATOR 는 어떤 운영자 기능도 쓸 수 없다")
	void 새_OPERATOR_는_아무_기능도_못_쓴다() {
		AdminAccount operator = authenticate(AdminFixture.operator(accountService).key()).account();

		assertThat(featureCatalog.features()).noneMatch(feature -> accessService.isPermitted(operator, feature));
	}

	@Test
	@Verification("admin-003")
	@DisplayName("OPERATOR 를 MASTER 로 바꾸면 다음 요청부터 MASTER 전용 기능을 쓴다")
	void MASTER_로_바꾸면_다음_요청부터_MASTER_다() {
		AdminKeyIssueResult operator = AdminFixture.operator(accountService);
		accountService.changeGrade(operator.accountId(), AdminGrade.MASTER);

		boolean permitted = isPermitted(operator, MasterFeature.ACCOUNT_CREATE);

		assertThat(permitted).isTrue();
	}

	@Test
	@Verification("admin-003")
	@DisplayName("MASTER 를 OPERATOR 로 바꾸면 다음 요청부터 MASTER 전용 기능을 못 쓴다")
	void OPERATOR_로_바꾸면_다음_요청부터_OPERATOR_다() {
		AdminFixture.master(accountService);
		AdminKeyIssueResult demoted = AdminFixture.master(accountService);
		accountService.changeGrade(demoted.accountId(), AdminGrade.OPERATOR);

		boolean permitted = isPermitted(demoted, MasterFeature.ACCOUNT_CREATE);

		assertThat(permitted).isFalse();
	}

	@Test
	@Verification("admin-032")
	@DisplayName("MASTER 에서 OPERATOR 로 바뀐 계정은 예전에 켜져 있던 기능도 쓸 수 없다")
	void 강등되면_예전_기능이_꺼진다() {
		AdminFixture.master(accountService);
		AdminKeyIssueResult account = AdminFixture.operator(accountService);
		permissionService.change(account.accountId(), FEATURE, true);
		accountService.changeGrade(account.accountId(), AdminGrade.MASTER);

		accountService.changeGrade(account.accountId(), AdminGrade.OPERATOR);

		assertThat(isPermitted(account, FEATURE)).isFalse();
	}

	@Test
	@Verification("admin-032")
	@DisplayName("강등으로 꺼진 기능은 다시 켜 주면 쓸 수 있다")
	void 강등_뒤_다시_켜면_쓴다() {
		AdminFixture.master(accountService);
		AdminKeyIssueResult account = AdminFixture.operator(accountService);
		permissionService.change(account.accountId(), FEATURE, true);
		accountService.changeGrade(account.accountId(), AdminGrade.MASTER);
		accountService.changeGrade(account.accountId(), AdminGrade.OPERATOR);

		permissionService.change(account.accountId(), FEATURE, true);

		assertThat(isPermitted(account, FEATURE)).isTrue();
	}

	@Test
	@DisplayName("OPERATOR 를 OPERATOR 로 다시 지정해도 켜진 기능은 그대로다")
	void OPERATOR_재지정은_기능을_끄지_않는다() {
		AdminKeyIssueResult operator = AdminFixture.operator(accountService);
		permissionService.change(operator.accountId(), FEATURE, true);

		accountService.changeGrade(operator.accountId(), AdminGrade.OPERATOR);

		assertThat(isPermitted(operator, FEATURE)).isTrue();
	}

	@Test
	@DisplayName("켜 준 기능이라도 MASTER 전용 기능은 OPERATOR 가 쓸 수 없다")
	void OPERATOR_는_MASTER_전용_기능을_못_쓴다() {
		AdminKeyIssueResult operator = AdminFixture.operator(accountService);
		permissionService.change(operator.accountId(), FEATURE, true);

		boolean permitted = isPermitted(operator, MasterFeature.PERMISSION_CHANGE);

		assertThat(permitted).isFalse();
	}

	@Test
	@DisplayName("기능 키가 없는 운영자 경로는 MASTER 라도 허용되지 않는다")
	void 기능_키가_없으면_허용되지_않는다() {
		AdminKeyIssueResult master = AdminFixture.master(accountService);

		boolean permitted = isPermitted(master, null);

		assertThat(permitted).isFalse();
	}

	private AdminAccess authenticate(String key) {
		return accessService.authenticate(key, AdminFixture.newIp(), LocalDateTime.now());
	}

	private boolean isPermitted(AdminKeyIssueResult issued, String feature) {
		return accessService.isPermitted(authenticate(issued.key()).account(), feature);
	}

	private static void assertUnauthenticated(AdminAccess access) {
		assertThat(access).extracting(AdminAccess::decision, AdminAccess::account)
			.containsExactly(AdminAccessDecision.UNAUTHENTICATED, null);
	}
}
