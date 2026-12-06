package kang20.ytcreator.storage.db.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RefreshTokenEntityTest {

	private static final Long USER_ID = 7L;
	private static final String HASH = "a".repeat(64);
	private static final LocalDateTime EXPIRES = LocalDateTime.of(2026, 9, 27, 12, 0);

	@Test
	@DisplayName("생성자에 준 사용자·해시·만료 시각을 그대로 갖는다")
	void 생성자_값을_그대로_갖는다() {
		RefreshTokenEntity token = newToken();

		assertThat(token.getUserId()).isEqualTo(USER_ID);
		assertThat(token.getTokenHash()).isEqualTo(HASH);
		assertThat(token.getExpiresAt()).isEqualTo(EXPIRES);
	}

	@Test
	@DisplayName("새 refresh 토큰은 저장 전 기본키가 비어 있다")
	void 새_토큰은_기본키가_비어_있다() {
		RefreshTokenEntity token = newToken();

		Long id = token.getId();

		assertThat(id).isNull();
	}

	@Test
	@DisplayName("해시와 만료 시각은 필수다")
	void 해시는_필수다() {
		ThrowingCallable create = () -> new RefreshTokenEntity(USER_ID, null, EXPIRES);

		assertRequired(create);
	}

	@Test
	@DisplayName("만료 시각 없이는 refresh 토큰을 만들 수 없다")
	void 만료_시각은_필수다() {
		ThrowingCallable create = () -> new RefreshTokenEntity(USER_ID, "h", null);

		assertRequired(create);
	}

	private static RefreshTokenEntity newToken() {
		return new RefreshTokenEntity(USER_ID, HASH, EXPIRES);
	}

	private static void assertRequired(ThrowingCallable create) {
		assertThatThrownBy(create).isInstanceOf(NullPointerException.class);
	}
}
