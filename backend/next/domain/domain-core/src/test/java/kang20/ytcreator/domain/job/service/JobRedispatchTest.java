package kang20.ytcreator.domain.job.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.Duration;
import kang20.ytcreator.domain.job.JobContextTest;
import kang20.ytcreator.domain.job.JobFixture;
import kang20.ytcreator.domain.job.PlainChain;
import kang20.ytcreator.domain.job.SampleChain.SampleState;
import kang20.ytcreator.domain.job.SampleChain;
import kang20.ytcreator.domain.job.model.Job;
import kang20.ytcreator.model.auth.UserContext;
import kang20.ytcreator.model.job.FailureException;
import kang20.ytcreator.storage.db.job.JobEntity;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class JobRedispatchTest extends JobContextTest {

	private static final Duration STALLED = Duration.ofMinutes(31);

	private static final Duration NOT_YET = Duration.ofMinutes(29);

	@Autowired
	private JobScheduler jobScheduler;

	private UserContext owner;

	@BeforeEach
	void owner() {
		owner = JobFixture.newUser();
		doReturn(false).when(sampleChain).outputReady(any());
	}

	@Test
	@Verification("job-025")
	@DisplayName("멈춤 시간을 넘긴 작업의 멈춘 단계를 다시 맡긴다")
	void 멈춘_작업을_다시_맡긴다() {
		Long jobId = working(STALLED).getId();

		jobScheduler.redispatchStalled();

		verify(workDispatcher).dispatch(eq(SampleChain.PRODUCT), argThat(order -> order.jobId().equals(jobId)));
	}

	@Test
	@Verification("job-026")
	@DisplayName("멈춤 시간을 넘기지 않은 작업은 다시 맡기지 않는다")
	void 멈추지_않은_작업은_다시_맡기지_않는다() {
		working(NOT_YET);

		jobScheduler.redispatchStalled();

		verify(workDispatcher, never()).dispatch(any(), any());
	}

	@Test
	@Verification("job-027")
	@DisplayName("재요청하면 재요청 횟수가 하나 오른다")
	void 재요청하면_횟수가_오른다() {
		JobEntity saved = working(STALLED);

		jobScheduler.redispatchStalled();

		assertThat(reload(saved).getRedispatchCount()).isEqualTo(1);
	}

	@Test
	@Verification("job-027")
	@DisplayName("재요청하면 마지막 전이 시각을 새로 찍는다")
	void 재요청하면_마지막_전이_시각을_새로_찍는다() {
		JobEntity saved = working(STALLED);

		jobScheduler.redispatchStalled();

		assertThat(reload(saved).getLastTransitionedAt()).isAfter(saved.getLastTransitionedAt());
	}

	@Test
	@Verification("job-027")
	@DisplayName("재요청의 출발 상태와 도착 상태는 같다 — 같은 상태에 머무는 전이다")
	void 재요청은_상태를_바꾸지_않는다() {
		JobEntity saved = working(STALLED);

		jobScheduler.redispatchStalled();

		assertThat(reload(saved).getState()).isEqualTo(SampleState.WORKING.name());
	}

	@Test
	@Verification("job-029")
	@DisplayName("상품이 재요청할 상태로 정하지 않은 상태의 작업은 다시 맡기지 않는다")
	void 재요청_기준이_없는_상태는_다시_맡기지_않는다() {
		JobFixture.sample(jobRepository, owner, SampleState.RECEIVED, STALLED);
		JobFixture.sample(jobRepository, owner, SampleState.REVIEW, Duration.ofHours(3));

		jobScheduler.redispatchStalled();

		verify(workDispatcher, never()).dispatch(any(), any());
	}

	@Test
	@Verification("job-025")
	@DisplayName("재요청 횟수가 한도보다 적으면 다시 맡긴다")
	void 한도보다_적으면_다시_맡긴다() {
		JobEntity saved = JobFixture.redispatched(jobRepository, owner, 1, STALLED);

		jobScheduler.redispatchStalled();

		assertThat(reload(saved).getRedispatchCount()).isEqualTo(2);
	}

	@Test
	@Verification("job-032")
	@DisplayName("한도를 다 쓴 작업이 다시 멈추면 재요청 한도 소진 예외로 실패시킨다")
	void 한도를_다_쓰면_재요청_한도_소진으로_실패한다() {
		JobEntity saved = exhausted();

		jobScheduler.redispatchStalled();

		assertThat(reload(saved)).extracting(JobEntity::getState, JobEntity::getFailureException)
			.containsExactly(SampleState.FAILED.name(), FailureException.REDISPATCH_EXHAUSTED);
	}

	@Test
	@Verification("job-047")
	@DisplayName("재요청 한도 소진은 서버 귀책이라 이용을 반환한다")
	void 재요청_한도_소진은_이용을_반환한다() {
		Long jobId = exhausted().getId();

		jobScheduler.redispatchStalled();

		verify(entitlementUsagePort).release(jobId);
	}

	@Test
	@Verification("job-032")
	@DisplayName("재요청 한도를 다 써 실패한 작업은 다시 맡기지 않는다")
	void 한도_소진으로_실패하면_다시_맡기지_않는다() {
		exhausted();

		jobScheduler.redispatchStalled();

		verify(workDispatcher, never()).dispatch(any(), any());
	}

	@Test
	@Verification("job-030")
	@DisplayName("다시 맡기기 전에 그 상태를 떠나는 전이의 가드를 확인하고, 통과하면 재요청 대신 그 전이를 일으킨다")
	void 가드를_통과하면_재요청_대신_전이한다() {
		JobEntity saved = working(STALLED);
		passWorkDone();

		jobScheduler.redispatchStalled();

		assertThat(reload(saved).getState()).isEqualTo(SampleState.REVIEW.name());
	}

	@Test
	@Verification("job-031")
	@DisplayName("재요청이 대신 일으킨 전이는 원래 전이와 같은 후속 행위를 한다")
	void 대신_일으킨_전이도_후속_행위를_한다() {
		working(STALLED);
		passWorkDone();

		jobScheduler.redispatchStalled();

		verify(sampleChain).followUpWorkDone(any());
	}

	@Test
	@Verification("job-031")
	@DisplayName("재요청이 대신 일으킨 전이는 원래 전이와 같은 완료 사건을 낸다")
	void 대신_일으킨_전이도_완료_사건을_낸다() {
		Long jobId = working(STALLED).getId();
		passWorkDone();

		jobScheduler.redispatchStalled();

		verify(completedListener).on(argThat(completed ->
			completed.jobId().equals(jobId) && completed.milestone().equals("REVIEW_READY")));
	}

	@Test
	@Verification("job-030")
	@DisplayName("재요청이 대신 전이를 일으키면 멈춘 단계를 다시 맡기지 않는다")
	void 대신_전이하면_다시_맡기지_않는다() {
		working(STALLED);
		passWorkDone();

		jobScheduler.redispatchStalled();

		verify(workDispatcher, never()).dispatch(any(), any());
	}

	@Test
	@Verification("job-030")
	@DisplayName("한도를 다 쓴 작업도 떠나는 전이의 가드를 통과하면 실패 대신 그 전이를 일으킨다")
	void 한도를_다_써도_가드를_통과하면_전이한다() {
		JobEntity saved = exhausted();
		passWorkDone();

		jobScheduler.redispatchStalled();

		assertThat(reload(saved)).extracting(JobEntity::getState, JobEntity::getFailureException)
			.containsExactly(SampleState.REVIEW.name(), null);
	}

	@Test
	@Verification("job-057")
	@DisplayName("재요청에는 완료 사건을 붙이지 않는다")
	void 재요청에는_완료_사건이_없다() {
		working(STALLED);

		jobScheduler.redispatchStalled();

		verify(completedListener, never()).on(any());
	}

	@Test
	@Verification("job-057")
	@DisplayName("재요청 한도 소진 실패에는 완료 사건을 붙이지 않는다")
	void 재요청_한도_소진에는_완료_사건이_없다() {
		exhausted();

		jobScheduler.redispatchStalled();

		verify(completedListener, never()).on(any());
	}

	@Test
	@Verification({"job-016", "job-085"})
	@DisplayName("다시 맡기기가 실패해도 재요청은 유지된다 — 후속 행위는 전이가 확정된 뒤에 한다")
	void 다시_맡기기가_실패해도_재요청은_유지된다() {
		JobEntity saved = working(STALLED);
		doThrow(new IllegalStateException("큐 연결 실패")).when(workDispatcher).dispatch(any(), any());

		jobScheduler.redispatchStalled();

		assertThat(reload(saved).getRedispatchCount()).isEqualTo(1);
	}

	@Test
	@Verification("job-094")
	@DisplayName("한 작업의 재요청이 실패해도 다른 작업은 다시 맡긴다")
	void 한_작업의_실패가_다른_작업을_막지_않는다() {
		Long broken = working(STALLED).getId();
		JobEntity healthy = working(STALLED);
		doAnswer(invocation -> {
			if (invocation.<Job>getArgument(0).id().equals(broken)) {
				throw new IllegalStateException("저장소 확인 실패");
			}
			return false;
		}).when(sampleChain).outputReady(any());

		jobScheduler.redispatchStalled();

		assertThat(reload(healthy).getRedispatchCount()).isEqualTo(1);
	}

	@Test
	@Verification("job-029")
	@DisplayName("재요청한 상태가 없는 상품의 작업은 오래 멈춰도 다시 맡기지 않는다")
	void 재요청_상태가_없는_상품은_다시_맡기지_않는다() {
		JobFixture.plain(jobRepository, owner, PlainChain.PlainState.QUEUED, Duration.ofMinutes(50));

		jobScheduler.redispatchStalled();

		verify(workDispatcher, never()).dispatch(eq(PlainChain.PRODUCT), any());
	}

	private JobEntity working(Duration idle) {
		return JobFixture.sample(jobRepository, owner, SampleState.WORKING, idle);
	}

	private JobEntity exhausted() {
		return JobFixture.redispatched(jobRepository, owner, SampleChain.WORKING_REDISPATCH.limit(), STALLED);
	}

	private void passWorkDone() {
		doReturn(true).when(sampleChain).outputReady(any());
	}

	private JobEntity reload(JobEntity saved) {
		return jobRepository.findById(saved.getId()).orElseThrow();
	}
}
