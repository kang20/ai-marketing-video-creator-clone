package kang20.ytcreator.domain.job.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.Duration;
import java.util.List;
import kang20.ytcreator.domain.job.JobContextTest;
import kang20.ytcreator.domain.job.JobFixture;
import kang20.ytcreator.domain.job.SampleChain;
import kang20.ytcreator.domain.job.SampleChain.SampleState;
import kang20.ytcreator.domain.job.model.WorkOptions;
import kang20.ytcreator.domain.job.model.WorkOrder;
import kang20.ytcreator.model.auth.UserContext;
import kang20.ytcreator.storage.db.job.JobEntity;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class JobWorkOptionsTest extends JobContextTest {

	private static final Duration JUST_NOW = Duration.ofMinutes(1);

	private static final Duration STALLED = Duration.ofMinutes(31);

	private static final WorkOptions OPTIONS = new WorkOptions("{\"burnSubtitle\":false}");

	@Autowired
	private JobTransitionService jobTransitionService;

	@Autowired
	private JobScheduler jobScheduler;

	private UserContext owner;

	@BeforeEach
	void owner() {
		owner = JobFixture.newUser();
	}

	@Test
	@Verification("job-130")
	@DisplayName("전이와 함께 정한 작업 옵션은 작업에 남는다")
	void 전이와_함께_정한_작업_옵션은_남는다() {
		Long jobId = received().getId();

		jobTransitionService.fire(owner, jobId, SampleChain.START, OPTIONS);

		assertThat(reload(jobId).getOptions()).isEqualTo(OPTIONS.json());
	}

	@Test
	@Verification("job-130")
	@DisplayName("작업 옵션을 정한 작업은 워커에게 맡길 때 그 옵션을 함께 싣는다")
	void 작업_옵션을_실어_맡긴다() {
		Long jobId = received().getId();

		jobTransitionService.fire(owner, jobId, SampleChain.START, OPTIONS);

		verify(workDispatcher).dispatch(SampleChain.PRODUCT, order(jobId, OPTIONS));
	}

	@Test
	@Verification("job-131")
	@DisplayName("재요청으로 다시 맡길 때도 처음 맡길 때와 같은 작업 옵션을 싣는다")
	void 재요청도_같은_작업_옵션을_싣는다() {
		doReturn(false).when(sampleChain).outputReady(any());
		Long jobId = JobFixture.sampleWithOptions(jobRepository, owner, SampleState.WORKING, OPTIONS.json(), STALLED)
			.getId();

		jobScheduler.redispatchStalled();

		verify(workDispatcher).dispatch(SampleChain.PRODUCT, order(jobId, OPTIONS));
	}

	@Test
	@Verification("job-132")
	@DisplayName("작업 옵션이 없는 작업은 옵션 없이 맡긴다")
	void 작업_옵션이_없으면_옵션_없이_맡긴다() {
		Long jobId = received().getId();

		jobTransitionService.fire(owner, jobId, SampleChain.START);

		verify(workDispatcher).dispatch(SampleChain.PRODUCT, order(jobId, null));
	}

	@Test
	@Verification("job-134")
	@DisplayName("이미 작업 옵션을 정한 작업에는 다시 정할 수 없고 처음 값이 남는다 — 전이도 일어나지 않는다")
	void 작업_옵션은_다시_정할_수_없다() {
		Long jobId = JobFixture.sampleWithOptions(jobRepository, owner, SampleState.RECEIVED, OPTIONS.json(), JUST_NOW)
			.getId();

		ThrowingCallable again = () -> jobTransitionService.fire(owner, jobId, SampleChain.START,
			new WorkOptions("{\"burnSubtitle\":true}"));

		assertThatThrownBy(again).isInstanceOf(IllegalStateException.class);
		assertThat(reload(jobId)).extracting(JobEntity::getOptions, JobEntity::getState)
			.containsExactly(OPTIONS.json(), SampleState.RECEIVED.name());
		verify(workDispatcher, never()).dispatch(eq(SampleChain.PRODUCT), any());
	}

	@Test
	@DisplayName("출발 상태가 아닌 작업에 온 이벤트는 작업 옵션을 정하지 않는다")
	void 출발_상태가_아니면_작업_옵션을_정하지_않는다() {
		Long jobId = JobFixture.sample(jobRepository, owner, SampleState.REVIEW, JUST_NOW).getId();

		jobTransitionService.fire(owner, jobId, SampleChain.START, OPTIONS);

		assertThat(reload(jobId).getOptions()).isNull();
	}

	private JobEntity received() {
		return JobFixture.sample(jobRepository, owner, SampleState.RECEIVED, JUST_NOW);
	}

	private JobEntity reload(Long jobId) {
		return jobRepository.findById(jobId).orElseThrow();
	}

	private static WorkOrder order(Long jobId, WorkOptions options) {
		return new WorkOrder(jobId, SampleChain.SampleStage.WORK, List.of("jobs/" + jobId + "/source"),
			List.of("jobs/" + jobId + "/result"), options);
	}
}
