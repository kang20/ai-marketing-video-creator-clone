package kang20.ytcreator.domain.auth.service;

import kang20.ytcreator.domain.auth.model.LoginResult;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.temporal.ChronoUnit;
import java.util.List;
import kang20.ytcreator.ContextTest;
import kang20.ytcreator.storage.db.auth.RefreshTokenRepository;
import kang20.ytcreator.storage.db.auth.UserEntity;
import kang20.ytcreator.storage.db.auth.UserRepository;
import kang20.ytcreator.testing.AnonymousKeyFixture;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

class AuthServiceTest extends ContextTest {

	@Autowired
	private AuthService authService;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private RefreshTokenRepository refreshTokenRepository;

	@Autowired
	private JwtSupport jwtSupport;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@BeforeEach
	void clean() {
		refreshTokenRepository.deleteAll();
		userRepository.deleteAll();
	}

	@Test
	@Verification("auth-001")
	@DisplayName("처음 보는 익명키는 사용자로 등록되고 newUser=true 다")
	void 처음_보는_익명키는_등록된다() {
		String key = AnonymousKeyFixture.unique("first");

		LoginResult login = authService.loginByCode(key);

		assertThat(login.newUser()).isTrue();
		assertThat(login.registeredAt()).isNotNull();
		assertThat(userRepository.count()).isEqualTo(1);
		assertStoredAsRaw(key);
	}

	@Test
	@Verification("auth-017")
	@DisplayName("login 은 access·refresh 를 발급하고 access 의 주체는 그 사용자다")
	void 로그인은_토큰을_발급한다() {
		String key = AnonymousKeyFixture.unique("issue");

		LoginResult login = authService.loginByCode(key);

		assertThat(login.accessToken()).isNotBlank();
		assertThat(login.refreshToken()).isNotBlank();
	}

	@Test
	@Verification("auth-017")
	@DisplayName("login 이 발급한 access 를 파싱하면 로그인한 사용자의 userId 가 나온다")
	void 발급한_access_의_주체는_로그인한_사용자다() {
		LoginResult login = authService.loginByCode(AnonymousKeyFixture.unique("issue-subject"));

		Long subject = jwtSupport.parse(login.accessToken()).userId();

		assertThat(subject).isEqualTo(login.userId());
	}

	@Test
	@Verification("auth-008")
	@DisplayName("저장되는 값은 익명키 원문이다 — 알림 발송이 이 값을 그대로 토스에 싣는다")
	void 저장_값은_익명키_원문이다() {
		String key = AnonymousKeyFixture.unique("raw-kept");

		authService.loginByCode(key);

		assertStoredAsRaw(key);
	}

	@Test
	@Verification("auth-002")
	@DisplayName("같은 익명키로 여러 번 호출해도 사용자는 하나이고, 토큰만 호출마다 새로 발급된다")
	void 같은_익명키_재호출은_사용자를_늘리지_않는다() {
		String key = AnonymousKeyFixture.unique("idempotent");

		List<LoginResult> logins = loginThreeTimes(key);

		assertThat(logins).extracting(LoginResult::newUser).containsExactly(true, false, false);
		assertThat(userRepository.count()).isEqualTo(1);
	}

	@Test
	@Verification("auth-002")
	@DisplayName("같은 익명키로 다시 로그인하면 처음과 같은 userId 를 받는다")
	void 재로그인은_같은_userId_를_받는다() {
		String key = AnonymousKeyFixture.unique("idempotent-user-id");

		List<LoginResult> logins = loginThreeTimes(key);

		assertThat(logins).extracting(LoginResult::userId).containsOnly(logins.getFirst().userId());
	}

	@Test
	@Verification("auth-018")
	@DisplayName("같은 익명키로 로그인할 때마다 서로 다른 refresh 가 발급된다")
	void 재로그인마다_새_refresh_가_발급된다() {
		String key = AnonymousKeyFixture.unique("idempotent-refresh");

		List<LoginResult> logins = loginThreeTimes(key);

		assertThat(logins).extracting(LoginResult::refreshToken).doesNotHaveDuplicates();
	}

	@Test
	@Verification("auth-019")
	@DisplayName("재로그인은 이전에 발급한 refresh 를 폐기하지 않는다")
	void 재로그인은_이전_refresh_를_폐기하지_않는다() {
		String key = AnonymousKeyFixture.unique("idempotent-keep-refresh");

		loginThreeTimes(key);

		assertThat(refreshTokenRepository.findAll())
			.hasSize(3)
			.allSatisfy(token -> assertThat(token.getRevokedAt()).isNull());
	}

	@Test
	@Verification("auth-005")
	@DisplayName("registeredAt 은 저장된 행의 createdAt 이다 — 별도 시각을 만들어 내지 않는다")
	void registeredAt_은_행의_createdAt_이다() {
		String key = AnonymousKeyFixture.unique("registered-at");

		LoginResult created = authService.loginByCode(key);

		assertThat(created.registeredAt().truncatedTo(ChronoUnit.MILLIS))
			.isEqualTo(storedFor(key).getCreatedAt().truncatedTo(ChronoUnit.MILLIS));
	}

	@Test
	@Verification("auth-004")
	@DisplayName("익명키가 다르면 각각 별도의 사용자로 등록된다")
	void 익명키가_다르면_사용자도_다르다() {
		String one = AnonymousKeyFixture.unique("multi-a");
		String two = AnonymousKeyFixture.unique("multi-b");

		LoginResult first = authService.loginByCode(one);
		LoginResult second = authService.loginByCode(two);

		assertThat(first.userId()).isNotEqualTo(second.userId());
		assertThat(userRepository.count()).isEqualTo(2);
		assertThat(userRepository.findByAnonymousKey(one)).isPresent();
		assertThat(userRepository.findByAnonymousKey(two)).isPresent();
	}

	@Test
	@Verification("auth-004")
	@DisplayName("서로 다른 익명키로 처음 로그인하면 둘 다 newUser=true 다")
	void 서로_다른_익명키는_둘_다_신규다() {
		String one = AnonymousKeyFixture.unique("multi-new-a");
		String two = AnonymousKeyFixture.unique("multi-new-b");

		LoginResult first = authService.loginByCode(one);
		LoginResult second = authService.loginByCode(two);

		assertThat(first.newUser()).isTrue();
		assertThat(second.newUser()).isTrue();
	}

	@Test
	@Verification("auth-008")
	@DisplayName("상한 길이 익명키도 잘리지 않고 원문 그대로 저장된다")
	void 상한_길이_익명키는_잘리지_않는다() {
		String key = AnonymousKeyFixture.atMaxLength();

		authService.loginByCode(key);

		assertThat(storedFor(key).getAnonymousKey())
			.isEqualTo(key)
			.hasSameSizeAs(key);
	}

	@Test
	@Verification("auth-001")
	@DisplayName("상한 길이 익명키로 처음 로그인하면 newUser=true 다")
	void 상한_길이_익명키도_신규_등록된다() {
		String key = AnonymousKeyFixture.atMaxLength();

		LoginResult login = authService.loginByCode(key);

		assertThat(login.newUser()).isTrue();
	}

	@Test
	@Verification("auth-006")
	@DisplayName("LoginResult 는 newUser·registeredAt·userId·accessToken·refreshToken 이고 userId 는 저장 행의 id 다")
	void 로그인_결과의_userId_는_저장_행의_id_다() {
		String key = AnonymousKeyFixture.unique("public-api");

		LoginResult login = authService.loginByCode(key);

		assertThat(login.userId()).isEqualTo(storedFor(key).getId());
	}

	@Test
	@Verification("auth-006")
	@DisplayName("LoginResult 의 구성 요소는 newUser·registeredAt·userId·accessToken·refreshToken 순서이고 userId 는 Long 이다")
	void 로그인_결과의_구성_요소() {
		Class<LoginResult> type = LoginResult.class;

		var components = type.getRecordComponents();

		assertThat(components)
			.extracting(component -> component.getName())
			.containsSubsequence("newUser", "registeredAt", "userId", "accessToken", "refreshToken");
		assertThat(components[2].getType()).isEqualTo(Long.class);
	}

	@Test
	@Verification("auth-057")
	@DisplayName("LoginResult 는 사용자 식별자 다음에 닉네임을 담는다")
	void 로그인_결과는_닉네임을_담는다() {
		var components = LoginResult.class.getRecordComponents();

		assertThat(components[3].getName()).isEqualTo("nickname");
		assertThat(components[3].getType()).isEqualTo(String.class);
	}

	@Test
	@Verification("auth-050")
	@DisplayName("삭제 상태인 사용자의 익명키로 로그인하면 그 사용자가 다시 활성이 되고 같은 userId · registeredAt 과 newUser=false 를 받는다")
	void 삭제_상태_사용자는_다시_활성이_된다() {
		String key = AnonymousKeyFixture.unique("deleted-relogin");
		LoginResult first = authService.loginByCode(key);
		jdbcTemplate.update("update users set status = 'DELETED' where id = ?", first.userId());

		LoginResult relogin = authService.loginByCode(key);

		assertThat(relogin).extracting(LoginResult::userId, LoginResult::newUser)
			.containsExactly(first.userId(), false);
		assertThat(relogin.registeredAt().truncatedTo(ChronoUnit.MILLIS))
			.isEqualTo(first.registeredAt().truncatedTo(ChronoUnit.MILLIS));
		assertThat(userRepository.count()).isEqualTo(1);
		assertThat(storedFor(key).isActive()).isTrue();
	}

	private List<LoginResult> loginThreeTimes(String key) {
		LoginResult first = authService.loginByCode(key);
		LoginResult second = authService.loginByCode(key);
		LoginResult third = authService.loginByCode(key);
		return List.of(first, second, third);
	}

	private UserEntity storedFor(String rawKey) {
		return userRepository.findByAnonymousKey(rawKey).orElseThrow();
	}

	private void assertStoredAsRaw(String rawKey) {
		assertThat(userRepository.findByAnonymousKey(rawKey))
			.hasValueSatisfying(user -> assertThat(user.getAnonymousKey()).isEqualTo(rawKey));
	}
}
