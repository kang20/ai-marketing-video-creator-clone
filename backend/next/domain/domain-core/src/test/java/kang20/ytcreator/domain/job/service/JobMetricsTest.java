package kang20.ytcreator.domain.job.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;

import java.time.Duration;
import java.time.temporal.ChronoUnit;
import kang20.ytcreator.domain.job.JobContextTest;
import kang20.ytcreator.domain.job.JobFixture;
import kang20.ytcreator.domain.job.SampleChain.SampleState;
import kang20.ytcreator.domain.job.SampleChain;
import kang20.ytcreator.domain.job.model.DispatchKind;
import kang20.ytcreator.domain.job.model.event.JobFailed;
import kang20.ytcreator.domain.job.model.event.metric.WorkCompletionAcceptedMetricEvent;
import kang20.ytcreator.domain.job.model.event.metric.WorkCompletionIgnoredMetricEvent;
import kang20.ytcreator.domain.job.model.event.metric.WorkCompletionRejectedMetricEvent;
import kang20.ytcreator.domain.job.model.event.metric.WorkDispatchFailedMetricEvent;
import kang20.ytcreator.domain.job.model.event.metric.WorkDispatchedMetricEvent;
import kang20.ytcreator.model.auth.UserContext;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.model.job.FailureException;
import kang20.ytcreator.storage.db.job.JobEntity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;

@RecordApplicationEvents
class JobMetricsTest extends JobContextTest {

	private static final String PRODUCT = SampleChain.PRODUCT;

	private static final String STAGE = SampleChain.SampleStage.WORK.name();

	private static final Duration STALLED = Duration.ofMinutes(31);

	private static final Duration REQUESTED_AGO = Duration.ofMinutes(5);

	@Autowired
	private ApplicationEvents events;

	@Autowired
	private JobTransitionService jobTransitionService;

	@Autowired
	private WorkResultService workResultService;

	@Autowired
	private JobScheduler jobScheduler;

	private UserContext owner;

	@BeforeEach
	void owner() {
		owner = JobFixture.newUser();
	}

	@Test
	@DisplayName("워커 처리 실패로 실패 상태에 들어간 작업은 상품 · 실패 예외 · 서버 귀책으로 센다")
	void 워커_실패는_서버_귀책_실패로_센다() {
		JobEntity saved = JobFixture.sample(jobRepository, owner, SampleState.WORKING, Duration.ZERO);

		workResultService.failed(PRODUCT, saved.getId(), STAGE);

		assertThat(events.stream(JobFailed.class))
			.singleElement()
			.satisfies(failed -> assertThat(failed)
				.extracting(JobFailed::jobId, JobFailed::product, JobFailed::failure)
				.containsExactly(saved.getId(), PRODUCT, FailureException.WORK_FAILED))
			.isInstanceOf(JobFailed.ServerFault.class);
	}

	@Test
	@DisplayName("사용자 응답이 없어 마감된 작업은 방치 귀책 실패로 센다")
	void 응답_없음_마감은_방치_실패로_센다() {
		JobEntity saved = JobFixture.sample(jobRepository, owner, SampleState.REVIEW, Duration.ofHours(25));

		jobScheduler.closeOverdue();

		assertThat(events.stream(JobFailed.class))
			.singleElement()
			.satisfies(failed -> assertThat(failed)
				.extracting(JobFailed::jobId, JobFailed::product, JobFailed::failure)
				.containsExactly(saved.getId(), PRODUCT, FailureException.NO_USER_RESPONSE))
			.isInstanceOf(JobFailed.Abandoned.class);
	}

	@Test
	@DisplayName("요청 상태가 아니라 무시된 실패 통지는 실패로 세지 않는다")
	void 무시된_실패_통지는_세지_않는다() {
		JobEntity saved = JobFixture.sample(jobRepository, owner, SampleState.REVIEW, Duration.ZERO);

		workResultService.failed(PRODUCT, saved.getId(), STAGE);

		assertThat(events.stream(JobFailed.class)).isEmpty();
	}

	@Test
	@DisplayName("단계 요청 상태로 전이해 큐에 넣은 의뢰는 첫 의뢰로 센다")
	void 전이로_넣은_의뢰는_첫_의뢰로_센다() {
		JobEntity saved = JobFixture.sample(jobRepository, owner, SampleState.RECEIVED, Duration.ZERO);

		jobTransitionService.fire(owner, saved.getId(), SampleChain.START);

		assertThat(events.stream(WorkDispatchedMetricEvent.class))
			.containsExactly(new WorkDispatchedMetricEvent(saved.getId(), PRODUCT, STAGE, DispatchKind.FIRST));
	}

	@Test
	@DisplayName("단계 요청 상태가 아닌 곳으로의 전이는 의뢰로 세지 않는다")
	void 요청_상태가_아닌_전이는_의뢰로_세지_않는다() {
		JobEntity saved = JobFixture.sample(jobRepository, owner, SampleState.REVIEW, Duration.ZERO);

		jobTransitionService.fire(owner, saved.getId(), SampleChain.APPROVE);

		assertThat(events.stream(WorkDispatchedMetricEvent.class)).isEmpty();
	}

	@Test
	@DisplayName("멈춘 단계를 다시 맡긴 의뢰는 재요청으로 센다")
	void 재요청은_재요청으로_센다() {
		doReturn(false).when(sampleChain).outputReady(any());
		JobEntity saved = JobFixture.sample(jobRepository, owner, SampleState.WORKING, STALLED);

		jobScheduler.redispatchStalled();

		assertThat(events.stream(WorkDispatchedMetricEvent.class))
			.containsExactly(new WorkDispatchedMetricEvent(saved.getId(), PRODUCT, STAGE, DispatchKind.RETRY));
	}

	@Test
	@DisplayName("큐에 넘기지 못한 의뢰는 넘기기 실패로 세고 의뢰로 세지 않는다")
	void 큐_넘기기_실패는_따로_센다() {
		doThrow(new IllegalStateException("큐 연결 실패")).when(workDispatcher).dispatch(any(), any());
		JobEntity saved = JobFixture.sample(jobRepository, owner, SampleState.RECEIVED, Duration.ZERO);

		jobTransitionService.fire(owner, saved.getId(), SampleChain.START);

		assertThat(events.stream(WorkDispatchFailedMetricEvent.class))
			.containsExactly(new WorkDispatchFailedMetricEvent(saved.getId(), PRODUCT));
		assertThat(events.stream(WorkDispatchedMetricEvent.class)).isEmpty();
	}

	@Test
	@DisplayName("단계 요청 상태에 들어가면 단계 의뢰 시각을 찍는다")
	void 요청_상태에_들어가면_의뢰_시각을_찍는다() {
		JobEntity saved = JobFixture.sample(jobRepository, owner, SampleState.RECEIVED, Duration.ZERO);

		jobTransitionService.fire(owner, saved.getId(), SampleChain.START);

		JobEntity requested = reload(saved);
		assertThat(requested.getStageRequestedAt()).isEqualTo(requested.getLastTransitionedAt());
	}

	@Test
	@DisplayName("재요청은 단계 의뢰 시각을 덮어쓰지 않는다")
	void 재요청은_의뢰_시각을_덮어쓰지_않는다() {
		doReturn(false).when(sampleChain).outputReady(any());
		JobEntity saved = JobFixture.sampleRequested(jobRepository, owner, STALLED);

		jobScheduler.redispatchStalled();

		JobEntity redispatched = reload(saved);
		assertThat(redispatched.getRedispatchCount()).isEqualTo(1);
		assertThat(redispatched.getStageRequestedAt()).isCloseTo(saved.getStageRequestedAt(), within(1, ChronoUnit.MILLIS));
	}

	@Test
	@DisplayName("받아들인 워커 완료는 상품 · 단계별 완료로 센다")
	void 받아들인_완료를_센다() {
		JobEntity saved = JobFixture.sampleRequested(jobRepository, owner, REQUESTED_AGO);

		workResultService.done(PRODUCT, saved.getId(), STAGE);

		assertThat(events.stream(WorkCompletionAcceptedMetricEvent.class))
			.singleElement()
			.extracting(WorkCompletionAcceptedMetricEvent::jobId, WorkCompletionAcceptedMetricEvent::product,
				WorkCompletionAcceptedMetricEvent::stage)
			.containsExactly(saved.getId(), PRODUCT, STAGE);
	}

	@Test
	@DisplayName("받아들인 워커 완료는 처음 의뢰한 시각부터 완료를 받은 시각까지를 처리 시간으로 남긴다")
	void 받아들인_완료는_처리_시간을_남긴다() {
		JobEntity saved = JobFixture.sampleRequested(jobRepository, owner, REQUESTED_AGO);

		workResultService.done(PRODUCT, saved.getId(), STAGE);

		assertThat(events.stream(WorkCompletionAcceptedMetricEvent.class))
			.singleElement()
			.extracting(WorkCompletionAcceptedMetricEvent::stageElapsed)
			.satisfies(elapsed -> assertThat(elapsed)
				.isGreaterThanOrEqualTo(REQUESTED_AGO)
				.isLessThan(REQUESTED_AGO.plusMinutes(1)));
	}

	@Test
	@DisplayName("단계 의뢰 시각이 없는 작업의 완료는 세지만 처리 시간은 남기지 않는다")
	void 의뢰_시각이_없으면_처리_시간을_남기지_않는다() {
		JobEntity saved = JobFixture.sample(jobRepository, owner, SampleState.WORKING, Duration.ZERO);

		workResultService.done(PRODUCT, saved.getId(), STAGE);

		assertThat(events.stream(WorkCompletionAcceptedMetricEvent.class))
			.containsExactly(new WorkCompletionAcceptedMetricEvent(saved.getId(), PRODUCT, STAGE, null));
	}

	@Test
	@DisplayName("출발 상태가 아닌 작업에 온 완료는 무시한 완료로 세고 받아들인 완료로 세지 않는다")
	void 출발_상태가_아니면_무시한_완료로_센다() {
		JobEntity saved = JobFixture.sample(jobRepository, owner, SampleState.REVIEW, Duration.ZERO);

		workResultService.done(PRODUCT, saved.getId(), STAGE);

		assertThat(events.stream(WorkCompletionIgnoredMetricEvent.class))
			.containsExactly(new WorkCompletionIgnoredMetricEvent(saved.getId(), PRODUCT, STAGE));
		assertThat(events.stream(WorkCompletionAcceptedMetricEvent.class)).isEmpty();
	}

	@Test
	@DisplayName("가드가 거절한 워커 완료는 거절한 완료로 센다")
	void 가드가_거절한_완료를_센다() {
		doReturn(false).when(sampleChain).outputReady(any());
		JobEntity saved = JobFixture.sample(jobRepository, owner, SampleState.WORKING, Duration.ZERO);

		Throwable rejected = catchThrowable(() -> workResultService.done(PRODUCT, saved.getId(), STAGE));

		assertThat(rejected).isInstanceOf(CoreException.class);
		assertThat(events.stream(WorkCompletionRejectedMetricEvent.class))
			.containsExactly(new WorkCompletionRejectedMetricEvent(saved.getId(), PRODUCT, STAGE));
	}

	@Test
	@DisplayName("없는 작업에 온 완료는 거절한 완료로 세지 않는다")
	void 없는_작업의_완료는_거절로_세지_않는다() {
		Throwable notFound = catchThrowable(() -> workResultService.done(PRODUCT, Long.MAX_VALUE, STAGE));

		assertThat(((CoreException) notFound).getErrorType()).isEqualTo(ErrorType.JOB_NOT_FOUND);
		assertThat(events.stream(WorkCompletionRejectedMetricEvent.class)).isEmpty();
	}

	private JobEntity reload(JobEntity saved) {
		return jobRepository.findById(saved.getId()).orElseThrow();
	}
}
