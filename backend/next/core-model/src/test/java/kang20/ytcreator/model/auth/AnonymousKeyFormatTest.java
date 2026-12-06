package kang20.ytcreator.model.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import java.lang.reflect.Constructor;
import java.lang.reflect.Modifier;
import kang20.ytcreator.testing.AnonymousKeyFixture;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class AnonymousKeyFormatTest {

	private static final String MASK = "***";

	@Nested
	@DisplayName("isValid — U5 형식 사전 검증 (외부 검증이 없으므로 유일한 입력 방어선)")
	class IsValid {

		@ParameterizedTest(name = "[{index}] \"{0}\" → false")
		@NullAndEmptySource
		@ValueSource(strings = {" ", "   ", "\t", "\n"})
		@Verification("auth-011")
		@DisplayName("null·빈 문자열·공백뿐인 값은 형식 위반이다")
		void 빈_값은_거부한다(String raw) {
			boolean valid = AnonymousKeyFormat.isValid(raw);

			assertThat(valid).isFalse();
		}

		@ParameterizedTest(name = "[{index}] \"{0}\" → true")
		@ValueSource(strings = {AnonymousKeyFixture.VALID, "a"})
		@Verification("auth-013")
		@DisplayName("공백이 아니고 길이 상한 안이면 통과한다")
		void 정상_값은_통과한다(String raw) {
			boolean valid = AnonymousKeyFormat.isValid(raw);

			assertThat(valid).isTrue();
		}

		@Test
		@Verification({"auth-012", "auth-013"})
		@DisplayName("길이 상한 경계 — MAX_LENGTH 는 통과, MAX_LENGTH + 1 은 거부")
		void 길이_상한_경계() {
			String raw = AnonymousKeyFixture.atMaxLength();

			boolean valid = AnonymousKeyFormat.isValid(raw);

			assertThat(raw).hasSize(AnonymousKeyFormat.MAX_LENGTH);
			assertThat(valid).isTrue();
		}

		@Test
		@Verification("auth-012")
		@DisplayName("길이 상한을 한 자 넘긴 값은 형식 위반이다")
		void 길이_상한_초과는_거부한다() {
			String raw = AnonymousKeyFixture.tooLong();

			boolean valid = AnonymousKeyFormat.isValid(raw);

			assertThat(raw).hasSize(AnonymousKeyFormat.MAX_LENGTH + 1);
			assertThat(valid).isFalse();
		}

		@ParameterizedTest(name = "[{index}] \"{0}\" → true")
		@ValueSource(strings = {"AbC-123_x", "a+b/c=", "한글키", "key.with.dots", "{\"json\":true}"})
		@Verification("auth-013")
		@DisplayName("문자셋은 아직 좁히지 않는다 — 공백/길이 외의 이유로 거부하지 않는다")
		void 문자셋은_제한하지_않는다(String raw) {
			boolean valid = AnonymousKeyFormat.isValid(raw);

			assertThat(valid).isTrue();
		}
	}

	@Nested
	@DisplayName("mask — U6 익명키 비노출 (앞 4자 + \"***\")")
	class Mask {

		@Test
		@Verification("auth-014")
		@DisplayName("앞 4자만 남기고 나머지를 가린다 — 원문이 남지 않는다")
		void 앞_4자만_남긴다() {
			String raw = AnonymousKeyFixture.VALID;

			String masked = AnonymousKeyFormat.mask(raw);

			assertThat(masked).isEqualTo(raw.substring(0, 4) + MASK);
		}

		@Test
		@Verification("auth-015")
		@DisplayName("가린 값에는 원문 전체가 들어 있지 않다")
		void 가린_값에_원문이_없다() {
			String raw = AnonymousKeyFixture.VALID;

			String masked = AnonymousKeyFormat.mask(raw);

			assertThat(masked).doesNotContain(raw);
		}

		@Test
		@Verification("auth-014")
		@DisplayName("가린 값의 앞 4자는 원문에서 온 것이다")
		void 가린_값의_앞_4자는_원문이다() {
			String raw = AnonymousKeyFixture.VALID;

			String masked = AnonymousKeyFormat.mask(raw);

			assertThat(raw).contains(masked.substring(0, 4));
		}

		@ParameterizedTest(name = "[{index}] \"{0}\" → \"***\"")
		@NullAndEmptySource
		@ValueSource(strings = {"a", "ab", "abc"})
		@Verification("auth-015")
		@DisplayName("4자 미만·null 은 원문을 전혀 남기지 않는다")
		void 짧은_값은_전부_가린다(String raw) {
			String masked = AnonymousKeyFormat.mask(raw);

			assertThat(masked).isEqualTo(MASK);
		}

		@Test
		@Verification("auth-014")
		@DisplayName("정확히 4자는 앞 4자 규칙을 그대로 적용한다")
		void 정확히_4자_경계() {
			String masked = AnonymousKeyFormat.mask("abcd");

			assertThat(masked).isEqualTo("abcd" + MASK);
		}
	}

	@Test
	@DisplayName("유틸 클래스라 인스턴스화 경로를 열어 두지 않는다")
	void 인스턴스화할_수_없다() throws Exception {
		Constructor<AnonymousKeyFormat> constructor = AnonymousKeyFormat.class.getDeclaredConstructor();

		int modifiers = constructor.getModifiers();

		assertThat(Modifier.isPrivate(modifiers)).isTrue();
	}

	@Test
	@DisplayName("유틸 클래스는 상속할 수 없다")
	void 상속할_수_없다() {
		int modifiers = AnonymousKeyFormat.class.getModifiers();

		assertThat(Modifier.isFinal(modifiers)).isTrue();
	}

	@Test
	@DisplayName("숨긴 생성자를 강제로 호출해도 예외 없이 끝난다")
	void 숨긴_생성자는_예외를_던지지_않는다() throws Exception {
		Constructor<AnonymousKeyFormat> constructor = AnonymousKeyFormat.class.getDeclaredConstructor();
		constructor.setAccessible(true);

		assertThatCode(constructor::newInstance).doesNotThrowAnyException();
	}
}
