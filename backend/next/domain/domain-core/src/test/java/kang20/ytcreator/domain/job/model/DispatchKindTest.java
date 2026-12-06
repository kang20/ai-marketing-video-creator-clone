package kang20.ytcreator.domain.job.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DispatchKindTest {

	@Test
	@DisplayName("의뢰 종류는 첫 의뢰 · 재요청 둘이다")
	void 의뢰_종류는_둘이다() {
		DispatchKind[] kinds = DispatchKind.values();

		assertThat(kinds).extracting(Enum::name).containsExactly("FIRST", "RETRY");
	}

	@Test
	@DisplayName("의뢰 종류의 라벨 값은 소문자 first · retry 다")
	void 의뢰_종류_라벨은_소문자다() {
		DispatchKind[] kinds = DispatchKind.values();

		assertThat(kinds).extracting(DispatchKind::label).containsExactly("first", "retry");
	}
}
