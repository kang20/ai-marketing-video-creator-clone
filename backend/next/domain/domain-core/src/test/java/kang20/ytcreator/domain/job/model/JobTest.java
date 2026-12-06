package kang20.ytcreator.domain.job.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.LocalDateTime;
import kang20.ytcreator.domain.job.SampleChain;
import kang20.ytcreator.domain.job.SampleChain.SampleState;
import kang20.ytcreator.domain.job.model.chain.Phase;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class JobTest {

	private static final LocalDateTime LAST_TRANSITIONED_AT = LocalDateTime.of(2026, 10, 11, 9, 0);

	private static final Duration STALL_TIME = Duration.ofMinutes(30);

	@Test
	@Verification("job-025")
	@DisplayName("마지막 전이 뒤 기준 시간을 넘기면 멈춘 것으로 본다")
	void 기준_시간을_넘기면_멈춘_것이다() {
		Job job = jobIn(SampleState.WORKING);

		boolean stalled = job.idleLongerThan(STALL_TIME, LAST_TRANSITIONED_AT.plus(STALL_TIME).plusSeconds(1));

		assertThat(stalled).isTrue();
	}

	@Test
	@Verification("job-026")
	@DisplayName("마지막 전이 뒤 기준 시간과 같으면 아직 멈추지 않았다 — 넘겨야 멈춘 것이다")
	void 기준_시간과_같으면_멈추지_않았다() {
		Job job = jobIn(SampleState.WORKING);

		boolean stalled = job.idleLongerThan(STALL_TIME, LAST_TRANSITIONED_AT.plus(STALL_TIME));

		assertThat(stalled).isFalse();
	}

	@Test
	@Verification("job-012")
	@DisplayName("작업의 구간 종류는 지금 상태의 구간 종류다")
	void 구간_종류는_상태를_따른다() {
		Job job = jobIn(SampleState.REVIEW);

		assertThat(job.phase()).isEqualTo(Phase.AWAITING_USER);
	}

	@Test
	@Verification("job-051")
	@DisplayName("이용 · 확정 · 반환은 작업 번호로 가리킨다")
	void 이용은_작업_번호로_가리킨다() {
		Job job = jobIn(SampleState.RECEIVED);

		assertThat(job.usageKey()).isEqualTo(17L);
	}

	@Test
	@DisplayName("단계를 처음 의뢰한 시각부터 지금까지가 단계 처리 시간이다")
	void 단계_처리_시간은_처음_의뢰부터다() {
		Job job = jobRequestedAt(LAST_TRANSITIONED_AT);

		assertThat(job.sinceStageRequested(LAST_TRANSITIONED_AT.plusMinutes(7))).contains(Duration.ofMinutes(7));
	}

	@Test
	@DisplayName("단계 의뢰 시각이 없는 작업은 단계 처리 시간이 없다")
	void 의뢰_시각이_없으면_처리_시간이_없다() {
		Job job = jobIn(SampleState.WORKING);

		assertThat(job.sinceStageRequested(LAST_TRANSITIONED_AT)).isEmpty();
	}

	private static Job jobRequestedAt(LocalDateTime stageRequestedAt) {
		return new Job(17L, 42L, SampleChain.PRODUCT, SampleState.WORKING, LAST_TRANSITIONED_AT, 0, null,
			LAST_TRANSITIONED_AT, null, stageRequestedAt, null);
	}

	private static Job jobIn(SampleState state) {
		return new Job(17L, 42L, SampleChain.PRODUCT, state, LAST_TRANSITIONED_AT, 0, null, LAST_TRANSITIONED_AT, null, null, null);
	}
}
