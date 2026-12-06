package kang20.ytcreator.domain.admin.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AdminKeyHasherTest {

	private static final String ABC_SHA256 = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";

	private final AdminKeyHasher hasher = new AdminKeyHasher();

	@Test
	@DisplayName("키 해시는 SHA-256 의 소문자 hex 64자다")
	void 키_해시는_SHA256_hex_다() {
		String hash = hasher.hash("abc");

		assertThat(hash).isEqualTo(ABC_SHA256);
	}

	@Test
	@DisplayName("저장된 해시와 같은 키면 일치한다")
	void 같은_키는_일치한다() {
		boolean matched = hasher.matches("abc", ABC_SHA256);

		assertThat(matched).isTrue();
	}

	@Test
	@DisplayName("저장된 해시와 다른 키면 일치하지 않는다")
	void 다른_키는_일치하지_않는다() {
		boolean matched = hasher.matches("abd", ABC_SHA256);

		assertThat(matched).isFalse();
	}
}
