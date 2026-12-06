package kang20.ytcreator.domain.job.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class WorkOptionsTest {

	@Test
	@Verification("job-130")
	@DisplayName("작업 옵션은 JSON 객체 하나를 문자열로 들고 있다")
	void 작업_옵션은_JSON_객체_문자열이다() {
		WorkOptions options = new WorkOptions("{\"burnSubtitle\":true}");

		assertThat(options.json()).isEqualTo("{\"burnSubtitle\":true}");
	}

	@Test
	@Verification("job-130")
	@DisplayName("키와 값으로 만든 작업 옵션은 공백 없는 JSON 문자열이다")
	void 키와_값으로_만든_작업_옵션은_JSON_문자열이다() {
		WorkOptions options = WorkOptions.of(Map.of("burnSubtitle", false));

		assertThat(options.json()).isEqualTo("{\"burnSubtitle\":false}");
	}

	@ParameterizedTest
	@ValueSource(strings = {"[1]", "true", "\"burnSubtitle\"", "1", "null", "{\"burnSubtitle\":", "burnSubtitle=true", ""})
	@Verification("job-133")
	@DisplayName("JSON 객체가 아닌 작업 옵션은 정할 수 없다")
	void JSON_객체가_아닌_작업_옵션은_만들_수_없다(String json) {
		ThrowingCallable create = () -> new WorkOptions(json);

		assertThatThrownBy(create).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	@Verification("job-133")
	@DisplayName("빈 작업 옵션은 만들 수 없다")
	void 빈_작업_옵션은_만들_수_없다() {
		ThrowingCallable create = () -> new WorkOptions(null);

		assertThatThrownBy(create).isInstanceOf(NullPointerException.class);
	}
}
