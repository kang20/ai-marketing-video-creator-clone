package kang20.ytcreator.domain.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import kang20.ytcreator.storage.db.auth.RefreshTokenRepository;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

class RefreshTokenWriterTest {

	private static final String SECRET_RAW = "refresh-SECRET-MARKER-0123456789";

	private final RefreshTokenWriter writer =
		new RefreshTokenWriter(Mockito.mock(RefreshTokenRepository.class));

	@Test
	@Verification("auth-023")
	@DisplayName("해시는 SHA-256 소문자 hex 64자이고 표준 벡터와 일치한다")
	void 해시는_SHA_256_표준_벡터와_일치한다() {
		String raw = "abc";

		String hash = writer.hash(raw);

		assertThat(hash)
			.isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad")
			.hasSize(64)
			.matches("[0-9a-f]{64}");
	}

	@Test
	@Verification("auth-023")
	@DisplayName("같은 입력의 해시는 항상 같다")
	void 같은_입력의_해시는_같다() {
		String raw = "abc";

		String first = writer.hash(raw);
		String second = writer.hash(raw);

		assertThat(first).isEqualTo(second);
	}

	@Test
	@DisplayName("SHA-256 을 못 찾으면 감싸서 던지되, 예외 메시지에 refresh 원문을 넣지 않는다")
	void 알고리즘이_없으면_원문_없이_실패한다() {
		String raw = SECRET_RAW;

		Throwable thrown = hashWithoutSha256(raw);

		assertThat(thrown)
			.hasMessageNotContaining(raw)
			.hasMessageNotContaining("SECRET");
	}

	@Test
	@DisplayName("SHA-256 을 못 찾으면 원인을 감싼 IllegalStateException 을 던진다")
	void 알고리즘이_없으면_원인을_감싸_던진다() {
		String raw = SECRET_RAW;

		Throwable thrown = hashWithoutSha256(raw);

		assertThat(thrown)
			.isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("SHA-256")
			.hasCauseInstanceOf(NoSuchAlgorithmException.class);
	}

	private Throwable hashWithoutSha256(String raw) {
		try (MockedStatic<MessageDigest> messageDigest = Mockito.mockStatic(MessageDigest.class)) {
			messageDigest.when(() -> MessageDigest.getInstance("SHA-256"))
				.thenThrow(new NoSuchAlgorithmException("SHA-256 unavailable"));
			return catchThrowable(() -> writer.hash(raw));
		}
	}
}
