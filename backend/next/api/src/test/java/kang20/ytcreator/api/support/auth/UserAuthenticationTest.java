package kang20.ytcreator.api.support.auth;

import static org.assertj.core.api.Assertions.assertThat;

import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class UserAuthenticationTest {

	private static final Long USER = 42L;

	@Test
	@DisplayName("사용자 인증에는 권한 값이 없다")
	void 사용자_인증에는_권한이_없다() {
		UserAuthentication authentication = new UserAuthentication(USER);

		assertThat(authentication.getAuthorities()).isEmpty();
	}

	@Test
	@DisplayName("생성 즉시 인증된 상태다")
	void 생성_즉시_인증된_상태다() {
		UserAuthentication authentication = new UserAuthentication(USER);

		boolean authenticated = authentication.isAuthenticated();

		assertThat(authenticated).isTrue();
	}

	@Test
	@Verification("auth-015")
	@DisplayName("principal 은 익명키가 아니라 UserId 다 — 마스킹 면제의 전제")
	void principal_은_userId_다() {
		UserAuthentication authentication = new UserAuthentication(USER);

		Object principal = authentication.getPrincipal();

		assertThat(principal).isEqualTo(USER);
	}

	@Test
	@Verification("auth-048")
	@DisplayName("getUserId 는 생성에 쓴 userId 를 돌려준다")
	void getUserId_는_userId_를_돌려준다() {
		UserAuthentication authentication = new UserAuthentication(USER);

		Long userId = authentication.getUserId();

		assertThat(userId).isEqualTo(USER);
	}

	@Test
	@Verification("auth-015")
	@DisplayName("로그에 찍히는 principal 문자열은 식별자 숫자뿐이다")
	void principal_문자열은_식별자_숫자뿐이다() {
		UserAuthentication authentication = new UserAuthentication(USER);

		String logged = String.valueOf(authentication.getPrincipal());

		assertThat(logged).isEqualTo("42");
	}

	@Test
	@DisplayName("credentials 는 null 이다 — 토큰은 검증 후 버린다")
	void credentials_는_null_이다() {
		UserAuthentication authentication = new UserAuthentication(USER);

		Object credentials = authentication.getCredentials();

		assertThat(credentials).isNull();
	}
}
