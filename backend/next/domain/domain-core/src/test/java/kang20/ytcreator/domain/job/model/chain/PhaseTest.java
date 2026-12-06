package kang20.ytcreator.domain.job.model.chain;

import static org.assertj.core.api.Assertions.assertThat;

import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PhaseTest {

	@Test
	@Verification("job-011")
	@DisplayName("구간 종류는 시스템 처리 · 사용자 대기 · 완료 · 실패 넷이다")
	void 구간_종류는_넷이다() {
		Phase[] phases = Phase.values();

		assertThat(phases).containsExactly(Phase.SYSTEM_PROCESSING, Phase.AWAITING_USER, Phase.COMPLETED, Phase.FAILED);
	}

	@Test
	@DisplayName("완료와 실패는 닫힌 구간이다 — 떠나는 전이가 없다")
	void 완료와_실패는_닫힌_구간이다() {
		assertThat(Phase.COMPLETED.terminal()).isTrue();
		assertThat(Phase.FAILED.terminal()).isTrue();
	}

	@Test
	@DisplayName("시스템 처리와 사용자 대기는 열린 구간이다")
	void 시스템_처리와_사용자_대기는_열린_구간이다() {
		assertThat(Phase.SYSTEM_PROCESSING.terminal()).isFalse();
		assertThat(Phase.AWAITING_USER.terminal()).isFalse();
	}
}
