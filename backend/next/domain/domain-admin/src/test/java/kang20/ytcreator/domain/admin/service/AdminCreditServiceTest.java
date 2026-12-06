package kang20.ytcreator.domain.admin.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.Assertions.tuple;

import java.util.List;
import kang20.ytcreator.ContextTest;
import kang20.ytcreator.domain.admin.AdminTargetFixture;
import kang20.ytcreator.domain.admin.model.AdminCreditGrant;
import kang20.ytcreator.domain.admin.model.AdminCreditGrantResult;
import kang20.ytcreator.domain.admin.model.AdminCreditStatus;
import kang20.ytcreator.domain.admin.model.AdminCreditUsage;
import kang20.ytcreator.model.credit.CreditGrantType;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.model.payment.ProductType;
import kang20.ytcreator.storage.db.auth.UserRepository;
import kang20.ytcreator.storage.db.credit.CreditBalanceEntity;
import kang20.ytcreator.storage.db.credit.CreditBalanceRepository;
import kang20.ytcreator.storage.db.credit.CreditHistoryEntity;
import kang20.ytcreator.storage.db.credit.CreditHistoryRepository;
import kang20.ytcreator.storage.db.entitlement.EntitlementUsageEntity;
import kang20.ytcreator.storage.db.entitlement.EntitlementUsageRepository;
import kang20.ytcreator.storage.db.payment.PaymentRepository;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class AdminCreditServiceTest extends ContextTest {

	private static final Long MISSING = Long.MAX_VALUE;

	private static final int MAX_ROWS = 50;

	@Autowired
	private AdminCreditService creditService;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private CreditBalanceRepository balanceRepository;

	@Autowired
	private CreditHistoryRepository historyRepository;

	@Autowired
	private EntitlementUsageRepository usageRepository;

	@Autowired
	private PaymentRepository paymentRepository;

	@BeforeEach
	void clean() {
		historyRepository.deleteAll();
		usageRepository.deleteAll();
		balanceRepository.deleteAll();
		paymentRepository.deleteAll();
		userRepository.deleteAll();
	}

	@Test
	@Verification("admin-044")
	@DisplayName("횟수권 조회는 그 사용자의 지금 잔고와 같은 잔고를 돌려준다")
	void 횟수권_조회는_지금_잔고를_돌려준다() {
		Long userId = userWithBalance(3L);
		userWithBalance(5L);

		AdminCreditStatus status = creditService.find(userId);

		assertThat(status.balance()).isEqualTo(3L).isEqualTo(balanceOf(userId));
	}

	@Test
	@DisplayName("잔고 행이 없는 사용자의 횟수권 잔고는 0 이다")
	void 잔고_행이_없으면_잔고는_0_이다() {
		Long userId = AdminTargetFixture.user(userRepository).getId();

		AdminCreditStatus status = creditService.find(userId);

		assertThat(status.balance()).isZero();
	}

	@Test
	@Verification({"admin-045", "credit-049"})
	@DisplayName("지급 이력은 최근 것부터 나오고 주문 지급과 수동 지급이 구분되며 수동 지급에는 지급한 운영자가 있다")
	void 지급_이력은_종류가_구분되고_최근_것부터_나온다() {
		Long userId = userWithBalance(0L);
		String orderId = AdminTargetFixture.orderId("credit");
		historyRepository.save(orderHistory(userId, orderId));
		AdminCreditGrantResult manual = creditService.grant(AdminTargetFixture.OPERATOR, userId, 2);

		List<AdminCreditGrant> grants = creditService.find(userId).grants();

		assertThat(grants).extracting(AdminCreditGrant::orderId, AdminCreditGrant::type, AdminCreditGrant::adminAccountId)
			.containsExactly(
				tuple(manual.grantId(), CreditGrantType.MANUAL, AdminTargetFixture.OPERATOR.id()),
				tuple(orderId, CreditGrantType.ORDER, null));
	}

	@Test
	@Verification("admin-066")
	@DisplayName("가입 지급의 지급 이력은 주문 지급 · 수동 지급과 구분되는 가입 지급으로 나오고 운영자가 없다")
	void 가입_지급_이력은_가입_지급으로_나온다() {
		Long userId = userWithBalance(0L);
		String signupGrantId = "signup-grant-" + AdminTargetFixture.newKey();
		historyRepository.save(CreditHistoryEntity.signup(userId, signupGrantId, 0L, 3L));
		String orderId = AdminTargetFixture.orderId("credit");
		historyRepository.save(orderHistory(userId, orderId));
		AdminCreditGrantResult manual = creditService.grant(AdminTargetFixture.OPERATOR, userId, 1);

		List<AdminCreditGrant> grants = creditService.find(userId).grants();

		assertThat(grants).extracting(AdminCreditGrant::orderId, AdminCreditGrant::type, AdminCreditGrant::adminAccountId)
			.containsExactly(
				tuple(manual.grantId(), CreditGrantType.MANUAL, AdminTargetFixture.OPERATOR.id()),
				tuple(orderId, CreditGrantType.ORDER, null),
				tuple(signupGrantId, CreditGrantType.SIGNUP, null));
	}

	@Test
	@Verification("admin-046")
	@DisplayName("이용 기록은 그 사용자의 것만 최근 것부터 나온다")
	void 이용_기록은_그_사용자의_것만_최근_것부터_나온다() {
		Long userId = userWithBalance(0L);
		Long other = userWithBalance(0L);
		Long firstKey = saveUsage(userId, ProductType.CREDIT);
		saveUsage(other, ProductType.CREDIT);
		Long lastKey = saveUsage(userId, ProductType.CREDIT);

		List<AdminCreditUsage> usages = creditService.find(userId).usages();

		assertThat(usages).extracting(AdminCreditUsage::usageKey).containsExactly(lastKey, firstKey);
	}

	@Test
	@DisplayName("횟수권 조회의 이용 기록에 기간권 이용 기록은 나오지 않는다")
	void 기간권_이용_기록은_나오지_않는다() {
		Long userId = userWithBalance(0L);
		Long creditKey = saveUsage(userId, ProductType.CREDIT);
		saveUsage(userId, ProductType.SUBSCRIPTION);

		List<AdminCreditUsage> usages = creditService.find(userId).usages();

		assertThat(usages).extracting(AdminCreditUsage::usageKey).containsExactly(creditKey);
	}

	@Test
	@Verification("admin-061")
	@DisplayName("지급 이력이 50건을 넘으면 최근 50건만 나온다")
	void 지급_이력은_최근_50건만_나온다() {
		Long userId = userWithBalance(0L);
		String oldest = AdminTargetFixture.orderId("oldest");
		historyRepository.save(orderHistory(userId, oldest));
		for (int i = 0; i < MAX_ROWS; i++) {
			historyRepository.save(orderHistory(userId, AdminTargetFixture.orderId("credit")));
		}

		List<AdminCreditGrant> grants = creditService.find(userId).grants();

		assertThat(grants).hasSize(MAX_ROWS).extracting(AdminCreditGrant::orderId).doesNotContain(oldest);
	}

	@Test
	@Verification("admin-061")
	@DisplayName("이용 기록이 50건을 넘으면 최근 50건만 나온다")
	void 이용_기록은_최근_50건만_나온다() {
		Long userId = userWithBalance(0L);
		Long oldest = saveUsage(userId, ProductType.CREDIT);
		for (int i = 0; i < MAX_ROWS; i++) {
			saveUsage(userId, ProductType.CREDIT);
		}

		List<AdminCreditUsage> usages = creditService.find(userId).usages();

		assertThat(usages).hasSize(MAX_ROWS).extracting(AdminCreditUsage::usageKey).doesNotContain(oldest);
	}

	@Test
	@DisplayName("없는 사용자의 횟수권을 조회하면 ADMIN_003 이다")
	void 없는_사용자의_횟수권_조회는_ADMIN_003_이다() {
		ThrowingCallable find = () -> creditService.find(MISSING);

		assertErrorType(find, ErrorType.ADMIN_USER_NOT_FOUND);
	}

	@Test
	@Verification("admin-047")
	@DisplayName("수동 지급하면 잔고가 지급한 개수만큼 오르고 지급 이력에 지급 전후 잔고와 지급한 운영자가 남는다")
	void 수동_지급하면_잔고가_오르고_운영자가_남는다() {
		Long userId = userWithBalance(2L);

		AdminCreditGrantResult result = creditService.grant(AdminTargetFixture.OPERATOR, userId, 3);

		assertThat(balanceOf(userId)).isEqualTo(5L).isEqualTo(result.balance());
		assertThat(historyRepository.findByOrderId(result.grantId())).hasValueSatisfying(history ->
			assertThat(history).extracting(CreditHistoryEntity::getUserId, CreditHistoryEntity::getBeforeBalance,
					CreditHistoryEntity::getAfterBalance, CreditHistoryEntity::getAdminAccountId)
				.containsExactly(userId, 2L, 5L, AdminTargetFixture.OPERATOR.id()));
	}

	@Test
	@Verification("credit-042")
	@DisplayName("수동 지급의 지급 식별자는 서버가 만들고 주문 식별자 자리의 길이 64자 안에 든다")
	void 지급_식별자는_서버가_만든다() {
		Long userId = userWithBalance(0L);

		AdminCreditGrantResult result = creditService.grant(AdminTargetFixture.OPERATOR, userId, 1);

		assertThat(result.grantId()).startsWith(AdminCreditService.GRANT_ID_PREFIX).hasSizeLessThanOrEqualTo(64);
	}

	@Test
	@Verification("admin-048")
	@DisplayName("같은 수동 지급 요청을 두 번 보내면 두 번 지급되고 지급 식별자가 다르다")
	void 같은_수동_지급을_두_번_하면_두_번_지급된다() {
		Long userId = userWithBalance(0L);
		AdminCreditGrantResult first = creditService.grant(AdminTargetFixture.OPERATOR, userId, 2);

		AdminCreditGrantResult second = creditService.grant(AdminTargetFixture.OPERATOR, userId, 2);

		assertThat(balanceOf(userId)).isEqualTo(4L);
		assertThat(historyRepository.findAllByUserId(userId)).extracting(CreditHistoryEntity::getOrderId)
			.containsExactlyInAnyOrder(first.grantId(), second.grantId()).doesNotHaveDuplicates();
	}

	@Test
	@Verification("admin-049")
	@DisplayName("없는 사용자에게 수동 지급하면 ADMIN_003 이고 지급 이력이 남지 않는다")
	void 없는_사용자에게_수동_지급하면_거부된다() {
		ThrowingCallable grant = () -> creditService.grant(AdminTargetFixture.OPERATOR, MISSING, 1);

		assertErrorType(grant, ErrorType.ADMIN_USER_NOT_FOUND);
		assertThat(historyRepository.count()).isZero();
	}

	@Test
	@Verification("admin-062")
	@DisplayName("1개 미만으로 수동 지급하면 COMMON_001 이고 잔고와 지급 이력이 그대로다")
	void 영_개_수동_지급은_거부된다() {
		Long userId = userWithBalance(1L);

		ThrowingCallable grant = () -> creditService.grant(AdminTargetFixture.OPERATOR, userId, 0);

		assertUnchanged(grant, userId);
	}

	@Test
	@Verification("admin-062")
	@DisplayName("10개 초과로 수동 지급하면 COMMON_001 이고 잔고와 지급 이력이 그대로다")
	void 열한_개_수동_지급은_거부된다() {
		Long userId = userWithBalance(1L);

		ThrowingCallable grant = () -> creditService.grant(AdminTargetFixture.OPERATOR, userId, 11);

		assertUnchanged(grant, userId);
	}

	@Test
	@Verification("admin-062")
	@DisplayName("1개와 10개는 수동 지급할 수 있다")
	void 경계_개수는_지급된다() {
		Long userId = userWithBalance(0L);

		creditService.grant(AdminTargetFixture.OPERATOR, userId, 1);
		creditService.grant(AdminTargetFixture.OPERATOR, userId, 10);

		assertThat(balanceOf(userId)).isEqualTo(11L);
	}

	@Test
	@Verification("admin-063")
	@DisplayName("수동 지급은 결제 도메인의 지급 기록을 남기지 않는다")
	void 수동_지급은_결제_지급_기록을_남기지_않는다() {
		Long userId = userWithBalance(0L);

		creditService.grant(AdminTargetFixture.OPERATOR, userId, 3);

		assertThat(paymentRepository.count()).isZero();
	}

	@Test
	@DisplayName("잔고 행이 없는 사용자에게는 수동 지급이 실패하고 지급 이력이 남지 않는다")
	void 잔고_행이_없으면_수동_지급이_실패한다() {
		Long userId = AdminTargetFixture.user(userRepository).getId();

		ThrowingCallable grant = () -> creditService.grant(AdminTargetFixture.OPERATOR, userId, 1);

		assertThat(catchThrowable(grant)).isInstanceOf(IllegalStateException.class);
		assertThat(historyRepository.count()).isZero();
	}

	private Long userWithBalance(long balance) {
		Long userId = AdminTargetFixture.userWithBalance(userRepository, balanceRepository);
		CreditBalanceEntity row = balanceRepository.findByUserId(userId).orElseThrow();
		row.plus(balance);
		balanceRepository.save(row);
		return userId;
	}

	private static CreditHistoryEntity orderHistory(Long userId, String orderId) {
		return CreditHistoryEntity.order(userId, orderId, 0L, 1L);
	}

	private Long saveUsage(Long userId, ProductType productType) {
		Long key = AdminTargetFixture.newKey();
		usageRepository.save(new EntitlementUsageEntity(userId, key, productType));
		return key;
	}

	private long balanceOf(Long userId) {
		return balanceRepository.findByUserId(userId).orElseThrow().getBalance();
	}

	private void assertUnchanged(ThrowingCallable grant, Long userId) {
		assertErrorType(grant, ErrorType.INVALID_REQUEST);
		assertThat(balanceOf(userId)).isEqualTo(1L);
		assertThat(historyRepository.findAllByUserId(userId)).isEmpty();
	}

	private static void assertErrorType(ThrowingCallable call, ErrorType type) {
		assertThat(catchThrowable(call)).isInstanceOfSatisfying(CoreException.class,
			e -> assertThat(e.getErrorType()).isEqualTo(type));
	}
}
