package kang20.ytcreator.domain.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class NicknameGeneratorTest {

	private final NicknameGenerator generator = new NicknameGenerator();

	static boolean isNickname(String nickname, int digits) {
		if (!nickname.matches(".*[^0-9]\\d{" + digits + "}")) {
			return false;
		}
		String words = nickname.substring(0, nickname.length() - digits);
		return NicknameWords.ADJECTIVES.stream()
			.filter(words::startsWith)
			.anyMatch(adjective -> NicknameWords.NOUNS.contains(words.substring(adjective.length())));
	}

	@Test
	@Verification("auth-052")
	@DisplayName("첫 시도의 닉네임은 형용사 · 명사 · 숫자 4자리를 이어 붙인 형태다")
	void 첫_시도는_형용사_명사_숫자_4자리다() {
		String nickname = generator.generate(0);

		assertThat(isNickname(nickname, 4)).isTrue();
	}

	@ParameterizedTest
	@ValueSource(ints = {1, 2, 3, 4})
	@Verification("auth-054")
	@DisplayName("다시 만들 때마다 숫자가 한 자리씩 늘어난다")
	void 다시_만들_때마다_숫자가_한_자리씩_는다(int attempt) {
		String nickname = generator.generate(attempt);

		assertThat(isNickname(nickname, 4 + attempt)).isTrue();
	}

	@ParameterizedTest
	@ValueSource(ints = {-1, 5})
	@Verification("auth-055")
	@DisplayName("최대 5회를 벗어난 시도로는 닉네임을 만들지 않는다")
	void 최대_횟수를_벗어나면_만들지_않는다(int attempt) {
		assertThatThrownBy(() -> generator.generate(attempt)).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	@DisplayName("숫자는 앞자리 0 을 채워 자리 수를 지킨다")
	void 숫자는_자리_수를_지킨다() {
		List<String> nicknames = IntStream.range(0, 2_000).mapToObj(i -> generator.generate(0)).toList();

		assertThat(nicknames).allSatisfy(nickname -> assertThat(isNickname(nickname, 4)).isTrue());
	}

	@Test
	@DisplayName("만 번 뽑아도 겹치는 닉네임이 거의 없다")
	void 만_번_뽑아도_거의_겹치지_않는다() {
		Set<String> distinct = new HashSet<>();
		IntStream.range(0, 10_000).forEach(i -> distinct.add(generator.generate(0)));

		assertThat(distinct).hasSizeGreaterThan(9_990);
	}

	@Test
	@DisplayName("단어 목록에는 겹치는 단어가 없고 형용사 200개 · 명사 220개다")
	void 단어_목록은_겹치지_않는다() {
		assertThat(NicknameWords.ADJECTIVES).doesNotHaveDuplicates().hasSize(200);
		assertThat(NicknameWords.NOUNS).doesNotHaveDuplicates().hasSize(220);
	}
}
