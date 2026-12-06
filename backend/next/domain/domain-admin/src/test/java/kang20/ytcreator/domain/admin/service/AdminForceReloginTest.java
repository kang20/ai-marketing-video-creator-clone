package kang20.ytcreator.domain.admin.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import kang20.ytcreator.ContextTest;
import kang20.ytcreator.domain.auth.model.LoginResult;
import kang20.ytcreator.domain.auth.model.TokenPair;
import kang20.ytcreator.domain.auth.service.AuthService;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.storage.db.auth.RefreshTokenRepository;
import kang20.ytcreator.storage.db.auth.UserRepository;
import kang20.ytcreator.testing.AnonymousKeyFixture;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class AdminForceReloginTest extends ContextTest {

	private static final Long MISSING = Long.MAX_VALUE;

	@Autowired
	private AdminUserService userService;

	@Autowired
	private AuthService authService;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private RefreshTokenRepository refreshTokenRepository;

	@BeforeEach
	void clean() {
		refreshTokenRepository.deleteAll();
		userRepository.deleteAll();
	}

	@Test
	@Verification("admin-041")
	@DisplayName("강제 재로그인 뒤 그 사용자의 refresh 토큰은 모두 갱신에 실패한다")
	void 강제_재로그인_뒤_모든_refresh_가_실패한다() {
		String anonymousKey = AnonymousKeyFixture.unique("force-relogin");
		LoginResult first = authService.loginByCode(anonymousKey);
		LoginResult second = authService.loginByCode(anonymousKey);

		userService.forceRelogin(first.userId());

		assertInvalidRefresh(() -> authService.refresh(first.refreshToken()));
		assertInvalidRefresh(() -> authService.refresh(second.refreshToken()));
	}

	@Test
	@Verification("admin-042")
	@DisplayName("강제 재로그인은 다른 사용자의 refresh 토큰을 바꾸지 않는다")
	void 다른_사용자의_refresh_는_그대로다() {
		LoginResult target = authService.loginByCode(AnonymousKeyFixture.unique("force-relogin-target"));
		LoginResult other = authService.loginByCode(AnonymousKeyFixture.unique("force-relogin-other"));

		userService.forceRelogin(target.userId());

		TokenPair refreshed = authService.refresh(other.refreshToken());
		assertThat(refreshed.refreshToken()).isNotBlank();
	}

	@Test
	@Verification("admin-043")
	@DisplayName("강제 재로그인 뒤 그 사용자는 로그인으로 새 토큰 쌍을 받고 그 refresh 로 갱신할 수 있다")
	void 강제_재로그인_뒤_다시_로그인할_수_있다() {
		String anonymousKey = AnonymousKeyFixture.unique("force-relogin-again");
		LoginResult before = authService.loginByCode(anonymousKey);
		userService.forceRelogin(before.userId());

		LoginResult again = authService.loginByCode(anonymousKey);

		assertThat(again.userId()).isEqualTo(before.userId());
		assertThat(authService.refresh(again.refreshToken()).refreshToken()).isNotBlank();
	}

	@Test
	@DisplayName("없는 사용자를 강제 재로그인하면 ADMIN_003 이다")
	void 없는_사용자의_강제_재로그인은_ADMIN_003_이다() {
		ThrowingCallable relogin = () -> userService.forceRelogin(MISSING);

		assertThat(catchThrowable(relogin)).isInstanceOfSatisfying(CoreException.class,
			e -> assertThat(e.getErrorType()).isEqualTo(ErrorType.ADMIN_USER_NOT_FOUND));
	}

	private static void assertInvalidRefresh(ThrowingCallable call) {
		assertThat(catchThrowable(call)).isInstanceOfSatisfying(CoreException.class,
			e -> assertThat(e.getErrorType()).isEqualTo(ErrorType.INVALID_REFRESH_TOKEN));
	}
}
