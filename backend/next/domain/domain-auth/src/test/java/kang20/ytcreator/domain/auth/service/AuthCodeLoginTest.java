package kang20.ytcreator.domain.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import kang20.ytcreator.ContextTest;
import kang20.ytcreator.domain.auth.model.ExchangeResult;
import kang20.ytcreator.domain.auth.model.LoginResult;
import kang20.ytcreator.domain.auth.model.TokenPair;
import kang20.ytcreator.model.auth.UserRegistered;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.model.error.RetryAfter;
import kang20.ytcreator.storage.db.auth.RefreshTokenRepository;
import kang20.ytcreator.storage.db.auth.UserRepository;
import kang20.ytcreator.testing.AnonymousKeyFixture;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;

@RecordApplicationEvents
class AuthCodeLoginTest extends ContextTest {

	private static final String CODE = "toss-auth-code";

	@Autowired
	private AuthService authService;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private RefreshTokenRepository refreshTokenRepository;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private ApplicationEvents events;

	@BeforeEach
	void clean() {
		refreshTokenRepository.deleteAll();
		userRepository.deleteAll();
	}

	@Test
	@Verification("auth-063")
	@DisplayName("유효한 인증 코드로 로그인하면 토스가 교환해 준 익명키의 사용자로 등록된다")
	void 인증_코드는_교환된_익명키의_사용자로_등록된다() {
		String exchanged = AnonymousKeyFixture.unique("code-exchanged");
		exchangeAs(CODE, ExchangeResult.exchanged(exchanged));

		LoginResult login = authService.loginByCode(CODE);

		assertThat(login.newUser()).isTrue();
		assertThat(userRepository.findByAnonymousKey(exchanged))
			.hasValueSatisfying(user -> assertThat(user.getId()).isEqualTo(login.userId()));
		assertThat(userRepository.findByAnonymousKey(CODE)).isEmpty();
	}

	@Test
	@Verification("auth-063")
	@DisplayName("인증 코드 로그인은 access 와 refresh 를 발급한다")
	void 인증_코드_로그인은_토큰을_발급한다() {
		exchangeAs(CODE, ExchangeResult.exchanged(AnonymousKeyFixture.unique("code-token")));

		LoginResult login = authService.loginByCode(CODE);

		assertThat(login.accessToken()).isNotBlank();
		assertThat(refreshTokenRepository.count()).isEqualTo(1);
	}

	@Test
	@Verification("auth-064")
	@DisplayName("다른 인증 코드라도 교환된 익명키가 같으면 같은 사용자로 로그인된다")
	void 다른_코드라도_같은_익명키면_같은_사용자다() {
		String exchanged = AnonymousKeyFixture.unique("code-same-user");
		exchangeAs("code-first", ExchangeResult.exchanged(exchanged));
		exchangeAs("code-second", ExchangeResult.exchanged(exchanged));

		LoginResult first = authService.loginByCode("code-first");
		LoginResult second = authService.loginByCode("code-second");

		assertThat(second.userId()).isEqualTo(first.userId());
		assertThat(second.newUser()).isFalse();
		assertThat(userRepository.count()).isEqualTo(1);
	}

	@Test
	@Verification("auth-077")
	@DisplayName("인증 코드 로그인과 익명키 원문 로그인은 같은 익명키면 같은 사용자로 로그인된다")
	void 두_로그인은_같은_익명키면_같은_사용자다() {
		String key = AnonymousKeyFixture.unique("both-logins");
		exchangeAs(CODE, ExchangeResult.exchanged(key));

		LoginResult byCode = authService.loginByCode(CODE);
		LoginResult byKey = authService.loginByAnonymousKey(key);

		assertThat(byKey.userId()).isEqualTo(byCode.userId());
		assertThat(byKey.newUser()).isFalse();
	}

	@Test
	@Verification("auth-079")
	@DisplayName("익명키 원문 로그인은 그 익명키의 사용자로 로그인되고 토큰을 발급한다")
	void 원문_로그인은_그_익명키의_사용자로_로그인된다() {
		String key = AnonymousKeyFixture.unique("raw-login");
		Long userId = authService.loginByCode(key).userId();

		LoginResult login = authService.loginByAnonymousKey(key);

		assertThat(login.userId()).isEqualTo(userId);
		assertThat(login.refreshToken()).isNotBlank();
	}

	@Test
	@Verification("auth-080")
	@DisplayName("익명키 원문 로그인에 처음 보는 익명키가 오면 AUTH_009 로 거부된다")
	void 원문_로그인의_처음_보는_익명키는_거부된다() {
		ThrowingCallable login = () -> authService.loginByAnonymousKey(AnonymousKeyFixture.unique("raw-unknown"));

		assertErrorType(login, ErrorType.UNKNOWN_ANONYMOUS_KEY);
	}

	@Test
	@Verification("auth-080")
	@DisplayName("원문 로그인이 거부되면 사용자 · 토큰 · 등록 사실 알림이 생기지 않는다")
	void 원문_로그인_거부는_흔적을_남기지_않는다() {
		catchThrowable(() -> authService.loginByAnonymousKey(AnonymousKeyFixture.unique("raw-unknown-trace")));

		assertNothingCreated();
		assertThat(events.stream(UserRegistered.class)).isEmpty();
	}

	@Test
	@Verification("auth-050")
	@DisplayName("삭제 상태인 사용자의 익명키로 원문 로그인하면 그 사용자가 다시 활성이 되고 newUser=false 다")
	void 원문_로그인도_삭제_상태_사용자를_다시_활성으로_되돌린다() {
		String key = AnonymousKeyFixture.unique("raw-deleted");
		LoginResult first = authService.loginByCode(key);
		jdbcTemplate.update("update users set status = 'DELETED' where id = ?", first.userId());

		LoginResult relogin = authService.loginByAnonymousKey(key);

		assertThat(relogin).extracting(LoginResult::userId, LoginResult::newUser)
			.containsExactly(first.userId(), false);
		assertThat(userRepository.findByAnonymousKey(key)).isPresent();
	}

	@Test
	@Verification("auth-067")
	@DisplayName("토스가 코드 무효로 답하면 AUTH_007 로 거부된다")
	void 코드_무효는_AUTH_007_이다() {
		exchangeAs(CODE, ExchangeResult.invalidCode());

		ThrowingCallable login = () -> authService.loginByCode(CODE);

		assertErrorType(login, ErrorType.INVALID_AUTH_CODE);
	}

	@Test
	@Verification("auth-067")
	@DisplayName("코드 무효로 거부되면 사용자 · 토큰이 생기지 않는다")
	void 코드_무효는_흔적을_남기지_않는다() {
		exchangeAs(CODE, ExchangeResult.invalidCode());

		catchThrowable(() -> authService.loginByCode(CODE));

		assertNothingCreated();
	}

	@Test
	@Verification({"auth-068", "auth-072", "auth-073"})
	@DisplayName("토스 사정으로 교환에 실패하면 코드 무효와 다른 AUTH_008 로 거부된다")
	void 토스_사정_실패는_AUTH_008_이다() {
		exchangeAs(CODE, ExchangeResult.unavailable());

		ThrowingCallable login = () -> authService.loginByCode(CODE);

		assertErrorType(login, ErrorType.AUTH_CODE_EXCHANGE_UNAVAILABLE);
		assertThat(ErrorType.AUTH_CODE_EXCHANGE_UNAVAILABLE.getCode()).isNotEqualTo(ErrorType.INVALID_AUTH_CODE.getCode());
	}

	@Test
	@Verification({"auth-068", "auth-072", "auth-073"})
	@DisplayName("토스 사정으로 교환에 실패하면 사용자 · 토큰이 생기지 않는다")
	void 토스_사정_실패는_흔적을_남기지_않는다() {
		exchangeAs(CODE, ExchangeResult.unavailable());

		catchThrowable(() -> authService.loginByCode(CODE));

		assertNothingCreated();
	}

	@Test
	@Verification({"auth-068", "auth-074"})
	@DisplayName("한도 초과로 교환에 실패해도 오류 · 무응답과 같은 AUTH_008 이고 사용자 · 토큰이 생기지 않는다")
	void 한도_초과도_같은_AUTH_008_이다() {
		exchangeAs(CODE, ExchangeResult.rateLimited(30L));

		Throwable thrown = catchThrowable(() -> authService.loginByCode(CODE));

		assertThat(thrown).isInstanceOfSatisfying(CoreException.class,
			e -> assertThat(e.getErrorType()).isEqualTo(ErrorType.AUTH_CODE_EXCHANGE_UNAVAILABLE));
		assertNothingCreated();
	}

	@Test
	@Verification("auth-075")
	@DisplayName("토스가 한도 초과로 재시도 시간을 주면 거부에 그 시간이 담긴다")
	void 한도_초과의_재시도_시간이_담긴다() {
		exchangeAs(CODE, ExchangeResult.rateLimited(30L));

		Throwable thrown = catchThrowable(() -> authService.loginByCode(CODE));

		assertThat(thrown).isInstanceOfSatisfying(CoreException.class,
			e -> assertThat(e.getData()).isEqualTo(new RetryAfter(30L)));
	}

	@Test
	@Verification("auth-075")
	@DisplayName("재시도 시간이 없는 실패에는 재시도 시간이 담기지 않는다")
	void 그_밖의_실패에는_재시도_시간이_없다() {
		exchangeAs(CODE, ExchangeResult.unavailable());

		Throwable thrown = catchThrowable(() -> authService.loginByCode(CODE));

		assertThat(thrown).isInstanceOfSatisfying(CoreException.class, e -> assertThat(e.getData()).isNull());
	}

	@ParameterizedTest
	@ValueSource(strings = {"", " ", "\t\n"})
	@Verification("auth-070")
	@DisplayName("비어 있거나 공백뿐인 인증 코드는 토스에 묻지 않고 COMMON_001 로 거부된다")
	void 빈_인증_코드는_토스에_묻지_않는다(String code) {
		Throwable thrown = catchThrowable(() -> authService.loginByCode(code));

		assertThat(thrown).isInstanceOfSatisfying(CoreException.class,
			e -> assertThat(e.getErrorType()).isEqualTo(ErrorType.INVALID_REQUEST));
		verify(tossAnonymousKeyClient, never()).exchange(anyString());
		assertNothingCreated();
	}

	@Test
	@Verification("auth-070")
	@DisplayName("인증 코드가 null 이면 토스에 묻지 않고 거부된다")
	void 인증_코드가_없으면_토스에_묻지_않는다() {
		ThrowingCallable login = () -> authService.loginByCode(null);

		assertErrorType(login, ErrorType.INVALID_REQUEST);
		verify(tossAnonymousKeyClient, never()).exchange(anyString());
	}

	@Test
	@Verification("auth-071")
	@DisplayName("교환으로 받은 익명키가 255자를 넘으면 AUTH_008 로 로그인이 실패하고 사용자 · 토큰이 생기지 않는다")
	void 교환된_익명키가_상한을_넘으면_실패한다() {
		exchangeAs(CODE, ExchangeResult.exchanged(AnonymousKeyFixture.tooLong()));

		ThrowingCallable login = () -> authService.loginByCode(CODE);

		assertErrorType(login, ErrorType.AUTH_CODE_EXCHANGE_UNAVAILABLE);
		assertNothingCreated();
	}

	@Test
	@Verification("auth-071")
	@DisplayName("교환으로 받은 익명키가 비어 있으면 로그인이 실패하고 사용자 · 토큰이 생기지 않는다")
	void 교환된_익명키가_비면_실패한다() {
		exchangeAs(CODE, ExchangeResult.exchanged(AnonymousKeyFixture.BLANK));

		ThrowingCallable login = () -> authService.loginByCode(CODE);

		assertErrorType(login, ErrorType.AUTH_CODE_EXCHANGE_UNAVAILABLE);
		assertNothingCreated();
	}

	@Test
	@Verification("auth-069")
	@DisplayName("토큰 갱신은 토스를 부르지 않고, 토스가 응답하지 않아도 새 쌍을 준다")
	void 갱신은_토스를_부르지_않는다() {
		LoginResult login = authService.loginByCode(AnonymousKeyFixture.unique("refresh-no-toss"));
		clearInvocations(tossAnonymousKeyClient);
		when(tossAnonymousKeyClient.exchange(anyString())).thenReturn(ExchangeResult.unavailable());

		TokenPair rotated = authService.refresh(login.refreshToken());

		assertThat(rotated.refreshToken()).isNotBlank();
		verify(tossAnonymousKeyClient, never()).exchange(anyString());
	}

	private void exchangeAs(String code, ExchangeResult result) {
		when(tossAnonymousKeyClient.exchange(code)).thenReturn(result);
	}

	private void assertNothingCreated() {
		assertThat(userRepository.count()).isZero();
		assertThat(refreshTokenRepository.count()).isZero();
	}

	private static void assertErrorType(ThrowingCallable call, ErrorType expected) {
		assertThat(catchThrowable(call)).isInstanceOfSatisfying(CoreException.class,
			e -> assertThat(e.getErrorType()).isEqualTo(expected));
	}
}
