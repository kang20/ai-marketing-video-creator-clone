package kang20.ytcreator.domain.job.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.Duration;
import kang20.ytcreator.domain.job.JobContextTest;
import kang20.ytcreator.domain.job.JobFixture;
import kang20.ytcreator.domain.job.SampleChain;
import kang20.ytcreator.domain.job.SampleChain.SampleState;
import kang20.ytcreator.domain.job.SampleChain.SampleStage;
import kang20.ytcreator.model.auth.UserContext;
import kang20.ytcreator.model.job.FailureException;
import kang20.ytcreator.storage.db.job.JobEntity;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class JobWorkFailureTest extends JobContextTest {

	private static final Duration JUST_NOW = Duration.ofMinutes(1);

	private static final String WORK = SampleStage.WORK.name();

	@Autowired
	private WorkResultService workResultService;

	private UserContext owner;

	@BeforeEach
	void owner() {
		owner = JobFixture.newUser();
	}

	@Test
	@Verification("job-110")
	@DisplayName("실패 통지를 받으면 그 단계의 요청 상태에 있는 작업을 워커 처리 실패 예외로 실패 상태에 옮긴다")
	void 실패_통지는_작업을_실패시킨다() {
		JobEntity saved = sample(SampleState.WORKING);

		boolean failed = workResultService.failed(SampleChain.PRODUCT, saved.getId(), WORK);

		assertThat(failed).isTrue();
		assertThat(reload(saved)).extracting(JobEntity::getState, JobEntity::getFailureException)
			.containsExactly(SampleState.FAILED.name(), FailureException.WORK_FAILED);
	}

	@Test
	@Verification("job-110")
	@DisplayName("워커 처리 실패는 서버 귀책이라 이용을 반환하고 확정하지 않는다")
	void 실패_통지는_이용을_반환한다() {
		JobEntity saved = sample(SampleState.WORKING);

		workResultService.failed(SampleChain.PRODUCT, saved.getId(), WORK);

		verify(entitlementUsagePort).release(saved.getId());
		verify(entitlementUsagePort, never()).confirm(anyLong());
	}

	@Test
	@Verification("job-111")
	@DisplayName("그 단계의 요청 상태가 아닌 작업에 온 실패 통지는 작업을 바꾸지 않는다")
	void 요청_상태가_아니면_무시한다() {
		JobEntity saved = sample(SampleState.REVIEW);

		boolean failed = workResultService.failed(SampleChain.PRODUCT, saved.getId(), WORK);

		assertThat(failed).isFalse();
		assertThat(reload(saved)).extracting(JobEntity::getState, JobEntity::getFailureException)
			.containsExactly(SampleState.REVIEW.name(), null);
		verify(entitlementUsagePort, never()).release(anyLong());
	}

	@Test
	@Verification("job-112")
	@DisplayName("실패 통지로 실패한 작업에는 완료 사건을 내지 않는다")
	void 실패_통지에는_완료_사건이_없다() {
		JobEntity saved = sample(SampleState.WORKING);

		workResultService.failed(SampleChain.PRODUCT, saved.getId(), WORK);

		verify(completedListener, never()).on(any());
	}

	@Test
	@DisplayName("체인에 없는 워커 단계의 실패 통지는 작업을 찾기 전에 거부한다")
	void 없는_워커_단계는_거부한다() {
		JobEntity saved = sample(SampleState.WORKING);

		assertThatThrownBy(() -> workResultService.failed(SampleChain.PRODUCT, saved.getId(), "ENCODE"))
			.isInstanceOf(IllegalArgumentException.class);
		assertThat(reload(saved).getState()).isEqualTo(SampleState.WORKING.name());
	}

	private JobEntity sample(SampleState state) {
		return JobFixture.sample(jobRepository, owner, state, JUST_NOW);
	}

	private JobEntity reload(JobEntity saved) {
		return jobRepository.findById(saved.getId()).orElseThrow();
	}
}
