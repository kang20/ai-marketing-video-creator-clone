package kang20.ytcreator.model.job;

import static org.assertj.core.api.Assertions.assertThat;

import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class FaultTest {

	@Test
	@Verification("job-039")
	@DisplayName("귀책은 서버 귀책과 방치 둘이다")
	void 귀책은_둘이다() {
		Fault[] faults = Fault.values();

		assertThat(faults).containsExactly(Fault.SERVER_FAULT, Fault.ABANDONED);
	}
}
