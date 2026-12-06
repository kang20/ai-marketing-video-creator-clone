package kang20.ytcreator.domain.auth.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import kang20.ytcreator.ContextTest;
import kang20.ytcreator.storage.db.auth.RefreshTokenRepository;
import kang20.ytcreator.storage.db.auth.UserRepository;
import kang20.ytcreator.testing.AnonymousKeyFixture;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class AnonymousKeyServiceTest extends ContextTest {

	@Autowired
	private AnonymousKeyService anonymousKeyService;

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
	@Verification("auth-008")
	@DisplayName("저장된 사용자의 익명키 원문을 돌려준다 — 알림 발송이 이 값을 그대로 토스에 싣는다")
	void 저장된_사용자의_익명키_원문을_돌려준다() {
		String key = AnonymousKeyFixture.unique("lookup");
		Long userId = authService.loginByCode(key).userId();

		Optional<String> found = anonymousKeyService.findAnonymousKey(userId);

		assertThat(found).contains(key);
	}

	@Test
	@DisplayName("없는 사용자는 비어 있다 — 예외가 아니다. 발송 쪽이 '받는 사람 없음'으로 이력을 남긴다")
	void 없는_사용자는_비어_있다() {
		Long missingUserId = 999_999L;

		Optional<String> found = anonymousKeyService.findAnonymousKey(missingUserId);

		assertThat(found).isEmpty();
	}
}
