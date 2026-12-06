package kang20.ytcreator.domain.entitlement.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import kang20.ytcreator.ContextTest;
import kang20.ytcreator.domain.credit.CreditFixture;
import kang20.ytcreator.domain.entitlement.EntitlementFixture;
import kang20.ytcreator.model.entitlement.UsageState;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.model.payment.ProductType;
import kang20.ytcreator.storage.db.credit.CreditBalanceRepository;
import kang20.ytcreator.storage.db.credit.CreditHistoryRepository;
import kang20.ytcreator.storage.db.entitlement.EntitlementUsageEntity;
import kang20.ytcreator.storage.db.entitlement.EntitlementUsageRepository;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.DataIntegrityViolationException;

@ExtendWith(OutputCaptureExtension.class)
class EntitlementUsageServiceTest extends ContextTest {

	@Autowired
	private EntitlementUsageService usageService;

	@Autowired
	private EntitlementUsageRepository usageRepository;

	@Autowired
	private CreditBalanceRepository creditBalanceRepository;

	@Autowired
	private CreditHistoryRepository creditHistoryRepository;

	private Long user;

	private Long usageKey;

	@BeforeEach
	void clean() {
		usageRepository.deleteAll();
		creditHistoryRepository.deleteAll();
		creditBalanceRepository.deleteAll();
		user = CreditFixture.newUserId();
		CreditFixture.openBalance(creditBalanceRepository, user);
		usageKey = EntitlementFixture.newUsageKey();
	}

	@Test
	@Verification("entitlement-014")
	@DisplayName("구독 계약이 없으면 횟수권 하나를 예약한다 — 잔고가 1 줄어든다")
	void 횟수권_하나를_예약한다() {
		chargeCredit(2L);

		usageService.reserve(user, usageKey);

		assertThat(balanceOf(user)).isEqualTo(1L);
	}

	@Test
	@Verification("entitlement-027")
	@DisplayName("이용하면 누가 · 어떤 이용 키로 · 어떤 이용권으로 이용했는지 예약 상태로 기록한다")
	void 이용을_기록한다() {
		chargeCredit(1L);

		usageService.reserve(user, usageKey);

		assertThat(usageOf(usageKey))
			.extracting(EntitlementUsageEntity::getUserId, EntitlementUsageEntity::getUsageKey,
				EntitlementUsageEntity::getProductType, EntitlementUsageEntity::getState)
			.containsExactly(user, usageKey, ProductType.CREDIT, UsageState.RESERVED);
	}

	@Test
	@Verification("entitlement-006")
	@DisplayName("기간권도 횟수권도 없으면 ENTITLEMENT_UNAVAILABLE 로 거부한다")
	void 이용권이_없으면_거부한다() {
		ThrowingCallable reserve = () -> usageService.reserve(user, usageKey);

		assertThatThrownBy(reserve).isInstanceOfSatisfying(CoreException.class,
			rejected -> assertThat(rejected.getErrorType()).isEqualTo(ErrorType.ENTITLEMENT_UNAVAILABLE));
	}

	@Test
	@Verification("entitlement-007")
	@DisplayName("거부된 이용은 이용 기록을 남기지 않는다")
	void 거부된_이용은_기록을_남기지_않는다() {
		failQuietly(() -> usageService.reserve(user, usageKey));

		assertThat(usageRepository.findByUsageKey(usageKey)).isEmpty();
	}

	@Test
	@Verification("entitlement-007")
	@DisplayName("거부된 이용은 잔고를 바꾸지 않는다")
	void 거부된_이용은_잔고를_바꾸지_않는다() {
		failQuietly(() -> usageService.reserve(user, usageKey));

		assertThat(balanceOf(user)).isZero();
	}

	@Test
	@Verification("entitlement-009")
	@DisplayName("이미 이용 기록이 있는 이용 키로 이용하면 실패한다")
	void 같은_이용_키의_재이용은_실패한다() {
		chargeCredit(2L);
		usageService.reserve(user, usageKey);

		ThrowingCallable again = () -> usageService.reserve(user, usageKey);

		assertThatThrownBy(again).isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	@Verification("entitlement-009")
	@DisplayName("같은 이용 키의 재이용이 실패하면 잔고를 더 차감하지 않는다")
	void 같은_이용_키의_재이용은_잔고를_차감하지_않는다() {
		chargeCredit(2L);
		usageService.reserve(user, usageKey);

		failQuietly(() -> usageService.reserve(user, usageKey));

		assertThat(balanceOf(user)).isEqualTo(1L);
	}

	@Test
	@Verification("credit-027")
	@DisplayName("잔고 행이 없는 사용자의 이용은 실패한다")
	void 잔고_행이_없으면_이용하지_못한다() {
		Long unregistered = CreditFixture.newUserId();

		ThrowingCallable reserve = () -> usageService.reserve(unregistered, usageKey);

		assertThatThrownBy(reserve).isInstanceOf(IllegalStateException.class);
	}

	@Test
	@Verification("entitlement-016")
	@DisplayName("횟수권 이용을 확정하면 확정 상태가 되고 잔고는 다시 바뀌지 않는다")
	void 확정은_잔고를_바꾸지_않는다() {
		chargeCredit(1L);
		usageService.reserve(user, usageKey);

		usageService.confirm(usageKey);

		assertThat(usageOf(usageKey).getState()).isEqualTo(UsageState.CONFIRMED);
		assertThat(balanceOf(user)).isZero();
	}

	@Test
	@Verification("entitlement-017")
	@DisplayName("같은 이용 키를 다시 확정하면 아무것도 하지 않고 성공한다")
	void 재확정은_아무것도_하지_않는다() {
		chargeCredit(1L);
		usageService.reserve(user, usageKey);
		usageService.confirm(usageKey);

		ThrowingCallable again = () -> usageService.confirm(usageKey);

		assertThatCode(again).doesNotThrowAnyException();
		assertThat(usageOf(usageKey).getState()).isEqualTo(UsageState.CONFIRMED);
	}

	@Test
	@Verification("entitlement-020")
	@DisplayName("횟수권 이용을 반환하면 예약한 횟수권을 잔고에 돌려준다")
	void 반환은_잔고에_돌려준다() {
		chargeCredit(1L);
		usageService.reserve(user, usageKey);

		usageService.release(usageKey);

		assertThat(balanceOf(user)).isEqualTo(1L);
	}

	@Test
	@Verification("entitlement-020")
	@DisplayName("이용을 반환하면 반환 상태가 된다")
	void 반환_상태가_된다() {
		chargeCredit(1L);
		usageService.reserve(user, usageKey);

		usageService.release(usageKey);

		assertThat(usageOf(usageKey).getState()).isEqualTo(UsageState.RELEASED);
	}

	@Test
	@Verification("entitlement-022")
	@DisplayName("같은 이용 키를 다시 반환해도 잔고는 한 번만 돌려준다")
	void 재반환은_한_번만_돌려준다() {
		chargeCredit(1L);
		usageService.reserve(user, usageKey);
		usageService.release(usageKey);

		usageService.release(usageKey);

		assertThat(balanceOf(user)).isEqualTo(1L);
	}

	@Test
	@Verification("entitlement-024")
	@DisplayName("이용 기록이 없는 이용 키의 확정은 아무것도 바꾸지 않고 성공한다")
	void 기록_없는_키의_확정은_성공한다() {
		ThrowingCallable confirm = () -> usageService.confirm(usageKey);

		assertThatCode(confirm).doesNotThrowAnyException();
		assertThat(usageRepository.findByUsageKey(usageKey)).isEmpty();
	}

	@Test
	@Verification("entitlement-024")
	@DisplayName("이용 기록이 없는 이용 키의 반환은 아무것도 바꾸지 않고 성공한다")
	void 기록_없는_키의_반환은_성공한다() {
		ThrowingCallable release = () -> usageService.release(usageKey);

		assertThatCode(release).doesNotThrowAnyException();
		assertThat(balanceOf(user)).isZero();
	}

	@Test
	@Verification("entitlement-025")
	@DisplayName("이용 기록이 없는 이용 키로 확정이 오면 경고 로그를 남긴다")
	void 기록_없는_키의_확정은_경고한다(CapturedOutput output) {
		usageService.confirm(usageKey);

		assertWarned(output, "이용 기록이 없는 이용 키로 확정이 왔다");
	}

	@Test
	@Verification("entitlement-025")
	@DisplayName("이용 기록이 없는 이용 키로 반환이 오면 경고 로그를 남긴다")
	void 기록_없는_키의_반환은_경고한다(CapturedOutput output) {
		usageService.release(usageKey);

		assertWarned(output, "이용 기록이 없는 이용 키로 반환이 왔다");
	}

	@Test
	@Verification("entitlement-018")
	@DisplayName("반환한 이용에 확정이 오면 아무것도 바꾸지 않고 성공한다")
	void 반환한_이용의_확정은_바꾸지_않는다() {
		chargeCredit(1L);
		usageService.reserve(user, usageKey);
		usageService.release(usageKey);

		ThrowingCallable confirm = () -> usageService.confirm(usageKey);

		assertThatCode(confirm).doesNotThrowAnyException();
		assertThat(usageOf(usageKey).getState()).isEqualTo(UsageState.RELEASED);
	}

	@Test
	@Verification("entitlement-026")
	@DisplayName("반환한 이용에 확정이 오면 경고 로그를 남긴다")
	void 반환한_이용의_확정은_경고한다(CapturedOutput output) {
		chargeCredit(1L);
		usageService.reserve(user, usageKey);
		usageService.release(usageKey);

		usageService.confirm(usageKey);

		assertWarned(output, "반환한 이용에 확정이 왔다");
	}

	@Test
	@Verification("entitlement-023")
	@DisplayName("확정한 이용에 반환이 오면 아무것도 바꾸지 않고 성공한다 — 잔고도 돌려주지 않는다")
	void 확정한_이용의_반환은_바꾸지_않는다() {
		chargeCredit(1L);
		usageService.reserve(user, usageKey);
		usageService.confirm(usageKey);

		ThrowingCallable release = () -> usageService.release(usageKey);

		assertThatCode(release).doesNotThrowAnyException();
		assertThat(usageOf(usageKey).getState()).isEqualTo(UsageState.CONFIRMED);
		assertThat(balanceOf(user)).isZero();
	}

	@Test
	@Verification("entitlement-026")
	@DisplayName("확정한 이용에 반환이 오면 경고 로그를 남긴다")
	void 확정한_이용의_반환은_경고한다(CapturedOutput output) {
		chargeCredit(1L);
		usageService.reserve(user, usageKey);
		usageService.confirm(usageKey);

		usageService.release(usageKey);

		assertWarned(output, "확정한 이용에 반환이 왔다");
	}

	@Test
	@Verification("entitlement-030")
	@DisplayName("이용 기록은 확정 · 반환 뒤에도 지우지 않는다")
	void 이용_기록은_지우지_않는다() {
		chargeCredit(2L);
		Long other = EntitlementFixture.newUsageKey();
		usageService.reserve(user, usageKey);
		usageService.reserve(user, other);

		usageService.confirm(usageKey);
		usageService.release(other);

		assertThat(usageRepository.findAllByUserId(user)).hasSize(2);
	}

	@Test
	@DisplayName("횟수권 예약과 반환은 지급 이력을 남기지 않는다")
	void 예약과_반환은_지급_이력을_남기지_않는다() {
		chargeCredit(1L);
		usageService.reserve(user, usageKey);

		usageService.release(usageKey);

		assertThat(creditHistoryRepository.findAllByUserId(user)).isEmpty();
	}

	private void chargeCredit(Long amount) {
		var balance = creditBalanceRepository.findByUserId(user).orElseThrow();
		balance.plus(amount);
		creditBalanceRepository.save(balance);
	}

	private Long balanceOf(Long userId) {
		return creditBalanceRepository.findByUserId(userId).orElseThrow().getBalance();
	}

	private EntitlementUsageEntity usageOf(Long key) {
		return usageRepository.findByUsageKey(key).orElseThrow();
	}

	private static void assertWarned(CapturedOutput output, String message) {
		assertThat(output.getOut()).contains("WARN").contains(message);
	}

	private static void failQuietly(ThrowingCallable call) {
		assertThatThrownBy(call).isInstanceOf(RuntimeException.class);
	}
}
