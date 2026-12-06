package kang20.ytcreator.domain.auth.service;

import kang20.ytcreator.domain.auth.model.LoginResult;
import kang20.ytcreator.domain.auth.model.TokenPair;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.time.LocalDateTime;
import kang20.ytcreator.ContextTest;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.storage.db.auth.RefreshTokenEntity;
import kang20.ytcreator.storage.db.auth.RefreshTokenRepository;
import kang20.ytcreator.storage.db.auth.UserRepository;
import kang20.ytcreator.testing.AnonymousKeyFixture;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class RefreshRotationTest extends ContextTest {

	@Autowired
	private AuthService authService;

	@Autowired
	private RefreshTokenRepository refreshTokenRepository;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private RefreshTokenWriter refreshTokenWriter;

	@Autowired
	private JwtSupport jwtSupport;

	@BeforeEach
	void clean() {
		refreshTokenRepository.deleteAll();
		userRepository.deleteAll();
	}

	@Test
	@Verification("auth-025")
	@DisplayName("refresh 는 새 쌍을 발급하고 요청에 쓴 refresh 를 그 순간 폐기한다")
	void 회전은_요청한_refresh_를_그_순간_폐기한다() {
		LoginResult login = login("rotate");
		LocalDateTime before = LocalDateTime.now();

		authService.refresh(login.refreshToken());

		assertThat(storedRowOf(login.refreshToken()).getRevokedAt()).isBetween(before, LocalDateTime.now());
	}

	@Test
	@Verification("auth-024")
	@DisplayName("refresh 는 access 와 요청한 것과 다른 새 refresh 를 돌려준다")
	void 회전은_새_쌍을_돌려준다() {
		LoginResult login = login("rotate-pair");

		TokenPair rotated = authService.refresh(login.refreshToken());

		assertThat(rotated.accessToken()).isNotBlank();
		assertThat(rotated.refreshToken()).isNotBlank().isNotEqualTo(login.refreshToken());
	}

	@Test
	@Verification("auth-024")
	@DisplayName("회전으로 받은 access 의 주체는 원래 사용자다")
	void 회전한_access_의_주체는_원래_사용자다() {
		LoginResult login = login("rotate-subject");

		TokenPair rotated = authService.refresh(login.refreshToken());

		assertThat(jwtSupport.parse(rotated.accessToken()).userId()).isEqualTo(login.userId());
	}

	@Test
	@Verification("auth-024")
	@DisplayName("회전으로 받은 새 refresh 는 구 행과 다른 행에 활성 상태로 저장된다")
	void 새_refresh_는_별도_행에_활성으로_저장된다() {
		LoginResult login = login("rotate-new-row");

		TokenPair rotated = authService.refresh(login.refreshToken());

		RefreshTokenEntity newRow = storedRowOf(rotated.refreshToken());
		assertThat(newRow.getRevokedAt()).isNull();
		assertThat(newRow.getId()).isNotEqualTo(storedRowOf(login.refreshToken()).getId());
	}

	@Test
	@Verification("auth-028")
	@DisplayName("회전된 구 refresh 의 재제출은 AUTH_005 다")
	void 회전된_구_토큰_재제출은_거부된다() {
		LoginResult login = login("stale-after-rotate");
		authService.refresh(login.refreshToken());

		ThrowingCallable resubmit = () -> authService.refresh(login.refreshToken());

		assertAuth005(resubmit);
	}

	@Test
	@Verification("auth-029")
	@DisplayName("폐기된 refresh 재사용은 그 사용자의 refresh 전부를 폐기한다 — 다기기·새 쌍 포함")
	void 재사용_감지는_사용자의_refresh_를_전부_폐기한다() {
		String key = AnonymousKeyFixture.unique("reuse");
		LoginResult deviceA = authService.loginByCode(key);
		authService.loginByCode(key);
		authService.refresh(deviceA.refreshToken());

		catchThrowable(() -> authService.refresh(deviceA.refreshToken()));

		assertThat(refreshTokenRepository.findAll())
			.filteredOn(token -> token.getUserId().equals(deviceA.userId()))
			.hasSize(3)
			.allSatisfy(token -> assertThat(token.getRevokedAt()).isNotNull());
	}

	@Test
	@Verification("auth-029")
	@DisplayName("재사용 감지 뒤에는 같은 사용자의 다른 기기 refresh 도 AUTH_005 다")
	void 재사용_감지_뒤_다른_기기_refresh_는_거부된다() {
		String key = AnonymousKeyFixture.unique("reuse-other-device");
		LoginResult deviceA = authService.loginByCode(key);
		LoginResult deviceB = authService.loginByCode(key);
		authService.refresh(deviceA.refreshToken());
		detectReuse(deviceA.refreshToken());

		ThrowingCallable otherDevice = () -> authService.refresh(deviceB.refreshToken());

		assertAuth005(otherDevice);
	}

	@Test
	@Verification("auth-029")
	@DisplayName("재사용 감지 뒤에는 회전으로 받은 새 refresh 도 AUTH_005 다")
	void 재사용_감지_뒤_회전으로_받은_refresh_는_거부된다() {
		LoginResult login = login("reuse-rotated");
		TokenPair rotated = authService.refresh(login.refreshToken());
		detectReuse(login.refreshToken());

		ThrowingCallable rotatedRefresh = () -> authService.refresh(rotated.refreshToken());

		assertAuth005(rotatedRefresh);
	}

	@Test
	@Verification("auth-030")
	@DisplayName("전체 폐기는 그 사용자만이다 — 남의 refresh 는 살아 있다")
	void 전체_폐기는_사용자_단위다() {
		LoginResult victim = login("victim");
		LoginResult bystander = login("bystander");
		authService.refresh(victim.refreshToken());
		detectReuse(victim.refreshToken());

		TokenPair rotated = authService.refresh(bystander.refreshToken());

		assertThat(rotated.refreshToken()).isNotBlank();
	}

	@Test
	@Verification("auth-027")
	@DisplayName("발급된 적 없는 refresh 는 AUTH_005 다")
	void 발급된_적_없는_refresh_는_거부된다() {
		String neverIssued = "never-issued-token";

		ThrowingCallable submit = () -> authService.refresh(neverIssued);

		assertAuth005(submit);
	}

	@Test
	@DisplayName("사용자 행이 사라진 refresh 는 AUTH_005 다 — 주체 없는 토큰에 권한을 실어 발급하지 않는다")
	void 사용자_행이_없는_refresh_는_거부된다() {
		LoginResult login = login("orphan");
		userRepository.deleteById(login.userId());

		ThrowingCallable submit = () -> authService.refresh(login.refreshToken());

		assertAuth005(submit);
	}

	@Test
	@DisplayName("사용자 행이 사라진 refresh 를 제출하면 그 refresh 는 폐기된 채 남는다")
	void 사용자_행이_없는_refresh_는_폐기된다() {
		LoginResult login = login("orphan-revoked");
		userRepository.deleteById(login.userId());

		catchThrowable(() -> authService.refresh(login.refreshToken()));

		assertThat(storedRowOf(login.refreshToken()).getRevokedAt()).isNotNull();
	}

	@Test
	@Verification("auth-026")
	@DisplayName("만료 시각이 지난 refresh 는 AUTH_005 다")
	void 만료된_refresh_는_거부된다() {
		String expired = expiredRefreshOf(login("expired"));

		ThrowingCallable submit = () -> authService.refresh(expired);

		assertAuth005(submit);
	}

	@Test
	@Verification("auth-026")
	@DisplayName("만료로 거부된 refresh 의 행은 폐기되지 않는다")
	void 만료_거부는_행을_폐기하지_않는다() {
		String expired = expiredRefreshOf(login("expired-not-revoked"));

		catchThrowable(() -> authService.refresh(expired));

		assertThat(storedRowOf(expired).getRevokedAt()).isNull();
	}

	@Test
	@Verification("auth-023")
	@DisplayName("DB 에는 refresh 원문이 없다 — SHA-256 hex 해시만 저장된다")
	void 저장된_refresh_는_SHA256_hex_해시다() {
		LoginResult login = login("hash-only");

		TokenPair rotated = authService.refresh(login.refreshToken());

		assertStoredAsSha256Hex(login.refreshToken());
		assertStoredAsSha256Hex(rotated.refreshToken());
	}

	@Test
	@Verification("auth-023")
	@DisplayName("refresh 원문으로는 저장된 행을 찾을 수 없다")
	void refresh_원문으로는_행이_찾히지_않는다() {
		LoginResult login = login("hash-lookup");

		TokenPair rotated = authService.refresh(login.refreshToken());

		assertThat(refreshTokenRepository.findByTokenHash(login.refreshToken())).isEmpty();
		assertThat(refreshTokenRepository.findByTokenHash(rotated.refreshToken())).isEmpty();
	}

	@Test
	@Verification("auth-023")
	@DisplayName("어느 저장 행의 해시 값에도 refresh 원문이 들어 있지 않다")
	void 저장_행_어디에도_refresh_원문이_없다() {
		LoginResult login = login("hash-scan");

		TokenPair rotated = authService.refresh(login.refreshToken());

		assertThat(refreshTokenRepository.findAll())
			.allSatisfy(row -> assertThat(row.getTokenHash())
				.doesNotContain(login.refreshToken())
				.doesNotContain(rotated.refreshToken()));
	}

	@Test
	@Verification("auth-022")
	@DisplayName("refresh 만료 시각은 발급 +30일이다")
	void 만료_시각은_발급_30일_뒤다() {
		LocalDateTime before = LocalDateTime.now();

		LoginResult login = login("ttl");

		assertThat(storedRowOf(login.refreshToken()).getExpiresAt())
			.isBetween(before.plusDays(30), LocalDateTime.now().plusDays(30));
	}

	private LoginResult login(String label) {
		return authService.loginByCode(AnonymousKeyFixture.unique(label));
	}

	private String expiredRefreshOf(LoginResult login) {
		String raw = "expired-" + login.refreshToken();
		refreshTokenRepository.save(
			new RefreshTokenEntity(login.userId(), refreshTokenWriter.hash(raw), LocalDateTime.now().minusSeconds(1)));
		return raw;
	}

	private void detectReuse(String rotatedRefreshToken) {
		catchThrowable(() -> authService.refresh(rotatedRefreshToken));
	}

	private RefreshTokenEntity storedRowOf(String rawToken) {
		return refreshTokenRepository.findByTokenHash(refreshTokenWriter.hash(rawToken)).orElseThrow();
	}

	private void assertStoredAsSha256Hex(String rawToken) {
		assertThat(storedRowOf(rawToken).getTokenHash())
			.isEqualTo(refreshTokenWriter.hash(rawToken))
			.isNotEqualTo(rawToken)
			.hasSize(64)
			.matches("[0-9a-f]{64}");
	}

	private static void assertAuth005(ThrowingCallable call) {
		assertAuth005(catchThrowable(call));
	}

	private static void assertAuth005(Throwable thrown) {
		assertThat(thrown)
			.isInstanceOf(CoreException.class)
			.extracting(error -> ((CoreException) error).getErrorType())
			.isEqualTo(ErrorType.INVALID_REFRESH_TOKEN);
	}
}
