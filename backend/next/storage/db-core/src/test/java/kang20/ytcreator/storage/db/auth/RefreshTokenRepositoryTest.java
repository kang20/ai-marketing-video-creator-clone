package kang20.ytcreator.storage.db.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

@Tag("context")
@DataJpaTest
class RefreshTokenRepositoryTest {

	private static final LocalDateTime NOW = LocalDateTime.of(2026, 9, 13, 12, 0);
	private static final LocalDateTime EARLIER = NOW.minusHours(1);

	@Autowired
	private RefreshTokenRepository repository;

	@Test
	@Verification("auth-031")
	@DisplayName("활성 토큰의 회전은 1행이고 두 번째는 0행이다 — 이 숫자가 동시 갱신 경쟁의 판정이다")
	void 회전은_한_번만_성공한다() {
		active(1L, "hash-1");

		int first = repository.revokeIfActive("hash-1", NOW);
		int second = repository.revokeIfActive("hash-1", NOW);

		assertThat(first).isEqualTo(1);
		assertThat(second).isEqualTo(0);
	}

	@Test
	@Verification("auth-025")
	@DisplayName("회전된 토큰에는 폐기 시각이 기록된다")
	void 회전된_토큰에_폐기_시각이_남는다() {
		active(1L, "hash-1");

		repository.revokeIfActive("hash-1", NOW);

		assertRevokedAt("hash-1", NOW);
	}

	@Test
	@Verification({"auth-029", "auth-030"})
	@DisplayName("전체 폐기는 그 사용자의 활성 토큰만 건드린다 — 남의 것과 이미 죽은 것은 그대로다")
	void 전체_폐기는_사용자_단위다() {
		seedOneRevokedOneActiveAndBystander();

		int revoked = repository.revokeAllByUserId(1L, NOW);

		assertThat(revoked).isEqualTo(1);
	}

	@Test
	@Verification("auth-029")
	@DisplayName("전체 폐기는 그 사용자의 활성 토큰에 폐기 시각을 기록한다")
	void 전체_폐기는_활성_토큰을_폐기한다() {
		seedOneRevokedOneActiveAndBystander();

		repository.revokeAllByUserId(1L, NOW);

		assertRevokedAt("victim-b", NOW);
	}

	@Test
	@Verification("auth-029")
	@DisplayName("전체 폐기는 이미 폐기된 토큰의 폐기 시각을 바꾸지 않는다")
	void 전체_폐기는_이미_죽은_토큰을_건드리지_않는다() {
		seedOneRevokedOneActiveAndBystander();

		repository.revokeAllByUserId(1L, NOW);

		assertRevokedAt("victim-a", EARLIER);
	}

	@Test
	@Verification("auth-030")
	@DisplayName("전체 폐기는 다른 사용자의 토큰을 건드리지 않는다")
	void 전체_폐기는_남의_토큰을_건드리지_않는다() {
		seedOneRevokedOneActiveAndBystander();

		repository.revokeAllByUserId(1L, NOW);

		assertNotRevoked("bystander");
	}

	private RefreshTokenEntity active(Long userId, String hash) {
		return repository.saveAndFlush(new RefreshTokenEntity(userId, hash, NOW.plusDays(14)));
	}

	private void seedOneRevokedOneActiveAndBystander() {
		active(1L, "victim-a");
		active(1L, "victim-b");
		active(2L, "bystander");
		repository.revokeIfActive("victim-a", EARLIER);
	}

	private void assertRevokedAt(String hash, LocalDateTime revokedAt) {
		assertThat(repository.findByTokenHash(hash))
			.hasValueSatisfying(row -> {
				assertThat(row.getRevokedAt()).isNotNull();
				assertThat(row.getRevokedAt()).isEqualTo(revokedAt);
			});
	}

	private void assertNotRevoked(String hash) {
		assertThat(repository.findByTokenHash(hash))
			.hasValueSatisfying(row -> assertThat(row.getRevokedAt()).isNull());
	}
}
