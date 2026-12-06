package kang20.ytcreator.model.alarm;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DispatchOutcomeTest {

	@Test
	@DisplayName("발송 결과는 접수 · 접수 안 됨 둘이다")
	void 발송_결과는_둘이다() {
		DispatchOutcome[] outcomes = DispatchOutcome.values();

		assertThat(outcomes).containsExactly(DispatchOutcome.SENT, DispatchOutcome.FAILED);
	}
}
