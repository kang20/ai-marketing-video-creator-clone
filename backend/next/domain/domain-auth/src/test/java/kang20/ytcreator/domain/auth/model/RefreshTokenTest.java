package kang20.ytcreator.domain.auth.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RefreshTokenTest {

	private static final LocalDateTime EXPIRES = LocalDateTime.of(2026, 9, 27, 12, 0);

	@Test
	@DisplayName("폐기 시각이 없으면 활성이다")
	void 폐기_전은_활성이다() {
		RefreshToken token = tokenRevokedAt(null);

		boolean revoked = token.isRevoked();

		assertThat(revoked).isFalse();
	}

	@Test
	@Verification("auth-028")
	@DisplayName("폐기 시각이 있으면 폐기된 것이다")
	void 폐기_시각이_있으면_폐기다() {
		RefreshToken token = tokenRevokedAt(EXPIRES.minusDays(1));

		boolean revoked = token.isRevoked();

		assertThat(revoked).isTrue();
	}

	@Test
	@Verification("auth-026")
	@DisplayName("만료 판정은 expiresAt <= now 다 — 정각은 만료다")
	void 만료_경계() {
		RefreshToken token = tokenRevokedAt(null);

		boolean expired = token.isExpired(EXPIRES);

		assertThat(expired).isTrue();
	}

	@Test
	@Verification("auth-026")
	@DisplayName("만료 시각 1초 전은 만료가 아니다")
	void 만료_1초_전은_만료가_아니다() {
		RefreshToken token = tokenRevokedAt(null);

		boolean expired = token.isExpired(EXPIRES.minusSeconds(1));

		assertThat(expired).isFalse();
	}

	@Test
	@Verification("auth-026")
	@DisplayName("만료 시각 1초 뒤는 만료다")
	void 만료_1초_뒤는_만료다() {
		RefreshToken token = tokenRevokedAt(null);

		boolean expired = token.isExpired(EXPIRES.plusSeconds(1));

		assertThat(expired).isTrue();
	}

	private static RefreshToken tokenRevokedAt(LocalDateTime revokedAt) {
		return new RefreshToken(1L, 7L, "a".repeat(64), EXPIRES, revokedAt);
	}
}
