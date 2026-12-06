package kang20.ytcreator.domain.admin.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.List;
import java.util.Map;
import kang20.ytcreator.ContextTest;
import kang20.ytcreator.domain.admin.AdminFixture;
import kang20.ytcreator.domain.admin.model.AdminAccountCreation;
import kang20.ytcreator.domain.admin.model.AdminKeyIssueResult;
import kang20.ytcreator.model.admin.AdminGrade;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.storage.db.admin.AdminAccountEntity;
import kang20.ytcreator.storage.db.admin.AdminAccountRepository;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

class AdminAccountServiceTest extends ContextTest {

	private static final Long MISSING = Long.MAX_VALUE;

	@Autowired
	private AdminAccountService accountService;

	@Autowired
	private AdminAccountRepository accountRepository;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@BeforeEach
	void clean() {
		accountRepository.deleteAll();
	}

	@Test
	@Verification("admin-001")
	@DisplayName("운영자 계정을 만들면 지정한 이름과 등급의 계정이 생긴다")
	void 지정한_등급의_계정이_생긴다() {
		AdminKeyIssueResult created = accountService.create(new AdminAccountCreation("partner", AdminGrade.OPERATOR));

		assertThat(accountRepository.findById(created.accountId())).hasValueSatisfying(account ->
			assertThat(account).extracting(AdminAccountEntity::getName, AdminAccountEntity::getGrade)
				.containsExactly("partner", AdminGrade.OPERATOR));
	}

	@Test
	@Verification("admin-005")
	@DisplayName("발급한 키 원문은 발급 결과에만 있고 운영자 계정 저장소 어디에도 없다")
	void 키_원문은_저장소에_없다() {
		AdminKeyIssueResult created = AdminFixture.master(accountService);

		List<Map<String, Object>> rows = jdbcTemplate.queryForList("select * from admin_accounts");

		assertThat(created.key()).startsWith("ytca_");
		assertThat(rows).isNotEmpty().allSatisfy(row -> assertThat(row.values())
			.noneMatch(value -> String.valueOf(value).contains(created.key().substring("ytca_".length()))));
	}

	@Test
	@Verification("admin-005")
	@DisplayName("다시 발급한 키 원문도 저장소에 남지 않는다")
	void 재발급한_키_원문도_저장소에_없다() {
		AdminKeyIssueResult master = AdminFixture.master(accountService);

		AdminKeyIssueResult reissued = accountService.reissueKey(master.accountId());

		assertThat(jdbcTemplate.queryForList("select * from admin_accounts")).allSatisfy(row -> assertThat(row.values())
			.noneMatch(value -> String.valueOf(value).contains(reissued.key().substring("ytca_".length()))));
	}

	@Test
	@Verification("admin-006")
	@DisplayName("계정마다 발급한 키는 서로 다르다")
	void 계정마다_키가_다르다() {
		AdminKeyIssueResult first = AdminFixture.master(accountService);

		AdminKeyIssueResult second = AdminFixture.operator(accountService);

		assertThat(first.key()).isNotEqualTo(second.key());
	}

	@Test
	@DisplayName("다시 발급한 키는 이전 키와 다르다")
	void 재발급한_키는_이전_키와_다르다() {
		AdminKeyIssueResult master = AdminFixture.master(accountService);

		AdminKeyIssueResult reissued = accountService.reissueKey(master.accountId());

		assertThat(reissued).extracting(AdminKeyIssueResult::accountId).isEqualTo(master.accountId());
		assertThat(reissued.key()).isNotEqualTo(master.key());
	}

	@Test
	@DisplayName("MASTER 가 둘 이상이면 MASTER 하나를 폐기할 수 있다")
	void MASTER_가_남으면_폐기된다() {
		AdminFixture.master(accountService);
		AdminKeyIssueResult other = AdminFixture.master(accountService);

		accountService.revoke(other.accountId());

		assertThat(accountRepository.findById(other.accountId())).isEmpty();
	}

	@Test
	@DisplayName("OPERATOR 는 MASTER 가 하나뿐이어도 폐기할 수 있다")
	void OPERATOR_는_폐기된다() {
		AdminFixture.master(accountService);
		AdminKeyIssueResult operator = AdminFixture.operator(accountService);

		accountService.revoke(operator.accountId());

		assertThat(accountRepository.findById(operator.accountId())).isEmpty();
	}

	@Test
	@Verification("admin-030")
	@DisplayName("마지막 남은 MASTER 를 폐기하면 거부되고 그 계정은 그대로다")
	void 마지막_MASTER_는_폐기되지_않는다() {
		AdminKeyIssueResult last = AdminFixture.master(accountService);
		AdminFixture.operator(accountService);

		ThrowingCallable revoke = () -> accountService.revoke(last.accountId());

		assertErrorType(revoke, ErrorType.ADMIN_LAST_MASTER);
		assertThat(accountRepository.findById(last.accountId())).isPresent();
	}

	@Test
	@Verification("admin-030")
	@DisplayName("마지막 남은 MASTER 를 OPERATOR 로 바꾸면 거부되고 그 계정은 MASTER 그대로다")
	void 마지막_MASTER_는_강등되지_않는다() {
		AdminKeyIssueResult last = AdminFixture.master(accountService);

		ThrowingCallable demote = () -> accountService.changeGrade(last.accountId(), AdminGrade.OPERATOR);

		assertErrorType(demote, ErrorType.ADMIN_LAST_MASTER);
		assertThat(accountRepository.findById(last.accountId()))
			.map(AdminAccountEntity::getGrade).contains(AdminGrade.MASTER);
	}

	@Test
	@DisplayName("마지막 남은 MASTER 를 MASTER 로 다시 지정하는 것은 막지 않는다")
	void 마지막_MASTER_를_MASTER_로_지정한다() {
		AdminKeyIssueResult last = AdminFixture.master(accountService);

		accountService.changeGrade(last.accountId(), AdminGrade.MASTER);

		assertThat(accountRepository.findById(last.accountId()))
			.map(AdminAccountEntity::getGrade).contains(AdminGrade.MASTER);
	}

	@Test
	@DisplayName("폐기된 운영자 계정은 다시 폐기 · 재발급 · 등급 변경할 수 없다")
	void 폐기된_계정은_다시_쓸_수_없다() {
		AdminFixture.master(accountService);
		AdminKeyIssueResult operator = AdminFixture.operator(accountService);
		accountService.revoke(operator.accountId());

		assertErrorType(() -> accountService.revoke(operator.accountId()), ErrorType.ADMIN_ACCOUNT_NOT_FOUND);
		assertErrorType(() -> accountService.reissueKey(operator.accountId()), ErrorType.ADMIN_ACCOUNT_NOT_FOUND);
		assertErrorType(() -> accountService.changeGrade(operator.accountId(), AdminGrade.MASTER),
			ErrorType.ADMIN_ACCOUNT_NOT_FOUND);
	}

	@Test
	@DisplayName("없는 운영자 계정은 ADMIN_002 다")
	void 없는_계정은_ADMIN_002_다() {
		ThrowingCallable reissue = () -> accountService.reissueKey(MISSING);

		assertErrorType(reissue, ErrorType.ADMIN_ACCOUNT_NOT_FOUND);
	}

	private static void assertErrorType(ThrowingCallable call, ErrorType expected) {
		Throwable thrown = catchThrowable(call);

		assertThat(thrown).isInstanceOf(CoreException.class);
		assertThat(((CoreException) thrown).getErrorType()).isEqualTo(expected);
	}
}
