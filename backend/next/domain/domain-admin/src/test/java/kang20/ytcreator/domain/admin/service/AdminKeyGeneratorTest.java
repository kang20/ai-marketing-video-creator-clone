package kang20.ytcreator.domain.admin.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AdminKeyGeneratorTest {

	private final AdminKeyGenerator generator = new AdminKeyGenerator();

	@Test
	@Verification("admin-006")
	@DisplayName("운영자 키는 ytca_ 접두어로 시작한다")
	void 키는_접두어로_시작한다() {
		String key = generator.generate();

		assertThat(key).startsWith("ytca_");
	}

	@Test
	@Verification("admin-006")
	@DisplayName("운영자 키는 발급할 때마다 다른 값이다")
	void 키는_발급마다_다르다() {
		Set<String> keys = IntStream.range(0, 100).mapToObj(i -> generator.generate()).collect(Collectors.toSet());

		assertThat(keys).hasSize(100);
	}

	@Test
	@DisplayName("접두어 뒤 임의 부분은 Base62 43자로 256비트 이상이다")
	void 임의_부분은_256비트_이상이다() {
		String random = generator.generate().substring("ytca_".length());

		assertThat(random).hasSize(43).matches("[0-9A-Za-z]+");
		assertThat(43 * Math.log(62) / Math.log(2)).isGreaterThanOrEqualTo(256);
	}
}
