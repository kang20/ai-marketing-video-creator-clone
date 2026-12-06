package kang20.ytcreator.domain.job.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;
import kang20.ytcreator.domain.job.JobContextTest;
import kang20.ytcreator.domain.job.JobFixture;
import kang20.ytcreator.domain.job.SampleChain;
import kang20.ytcreator.domain.job.SampleChain.SampleState;
import kang20.ytcreator.domain.job.SampleChain.SampleStage;
import kang20.ytcreator.domain.job.model.event.JobFailed;
import kang20.ytcreator.model.auth.UserContext;
import kang20.ytcreator.model.job.FailureException;
import kang20.ytcreator.storage.db.job.JobEntity;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionSynchronizationManager;

class JobFailedTest extends JobContextTest {

	private static final Duration JUST_NOW = Duration.ofMinutes(1);

	private static final Duration STALLED = Duration.ofMinutes(31);

	private static final Duration OVERDUE = Duration.ofHours(2).plusMinutes(1);

	private static final Duration NOT_YET = Duration.ofHours(1).plusMinutes(59);

	private static final Duration REVIEW_OVERDUE = Duration.ofHours(24).plusMinutes(1);

	private static final String WORK = SampleStage.WORK.name();

	@Autowired
	private WorkResultService workResultService;

	@Autowired
	private JobScheduler jobScheduler;

	private UserContext owner;

	@BeforeEach
	void owner() {
		owner = JobFixture.newUser();
		doReturn(false).when(sampleChain).outputReady(any());
	}

	@Test
	@Verification("job-115")
	@DisplayName("작업이 실패하면 작업 번호 · 사용자 식별자 · 상품 · 실패 예외를 실은 실패 사건을 낸다")
	void 실패하면_실패_사건을_낸다() {
		JobEntity saved = sample(SampleState.WORKING, JUST_NOW);

		workResultService.failed(SampleChain.PRODUCT, saved.getId(), WORK);

		assertThat(published()).extracting(JobFailed::jobId, JobFailed::userId, JobFailed::product, JobFailed::failure)
			.containsExactly(saved.getId(), owner.userId(), SampleChain.PRODUCT, FailureException.WORK_FAILED);
	}

	@Test
	@Verification("job-115")
	@DisplayName("실패 사건은 실패 전이가 확정된 뒤 트랜잭션 밖에서 낸다")
	void 실패_사건은_전이가_확정된_뒤에_낸다() {
		JobEntity saved = sample(SampleState.WORKING, JUST_NOW);
		AtomicReference<Boolean> inTransaction = new AtomicReference<>();
		AtomicReference<String> stateSeen = new AtomicReference<>();
		doAnswer(invocation -> {
			inTransaction.set(TransactionSynchronizationManager.isActualTransactionActive());
			stateSeen.set(reload(saved).getState());
			return null;
		}).when(failedListener).on(any());

		workResultService.failed(SampleChain.PRODUCT, saved.getId(), WORK);

		assertThat(inTransaction.get()).isFalse();
		assertThat(stateSeen.get()).isEqualTo(SampleState.FAILED.name());
	}

	@Test
	@Verification("job-116")
	@DisplayName("재요청 한도 소진으로 실패해도 실패 사건을 낸다")
	void 재요청_한도_소진도_실패_사건을_낸다() {
		JobEntity saved = JobFixture.redispatched(jobRepository, owner, SampleChain.WORKING_REDISPATCH.limit(), STALLED);

		jobScheduler.redispatchStalled();

		assertThat(published()).extracting(JobFailed::jobId, JobFailed::failure)
			.containsExactly(saved.getId(), FailureException.REDISPATCH_EXHAUSTED);
	}

	@Test
	@Verification("job-116")
	@DisplayName("마감으로 실패해도 실패 사건을 낸다")
	void 마감도_실패_사건을_낸다() {
		JobEntity saved = sample(SampleState.WORKING, OVERDUE);

		jobScheduler.closeOverdue();

		assertThat(published()).extracting(JobFailed::jobId, JobFailed::failure)
			.containsExactly(saved.getId(), FailureException.PROCESSING_TIMEOUT);
	}

	@Test
	@Verification("job-117")
	@DisplayName("서버 귀책 실패 예외로 실패하면 서버 귀책 실패 사건을 낸다")
	void 서버_귀책이면_서버_귀책_실패_사건이다() {
		sample(SampleState.WORKING, OVERDUE);

		jobScheduler.closeOverdue();

		assertThat(published()).isInstanceOf(JobFailed.ServerFault.class);
	}

	@Test
	@Verification("job-117")
	@DisplayName("방치 실패 예외로 실패하면 방치 실패 사건을 낸다")
	void 방치면_방치_실패_사건이다() {
		sample(SampleState.REVIEW, REVIEW_OVERDUE);

		jobScheduler.closeOverdue();

		assertThat(published()).isInstanceOf(JobFailed.Abandoned.class)
			.extracting(JobFailed::failure).isEqualTo(FailureException.NO_USER_RESPONSE);
	}

	@Test
	@Verification("job-118")
	@DisplayName("실패 사건을 받는 쪽이 실패해도 작업은 실패한 그대로다")
	void 받는_쪽이_실패해도_실패는_유지된다() {
		JobEntity saved = sample(SampleState.WORKING, JUST_NOW);
		doThrow(new IllegalStateException("알림 실패")).when(failedListener).on(any());

		boolean failed = workResultService.failed(SampleChain.PRODUCT, saved.getId(), WORK);

		assertThat(failed).isTrue();
		assertThat(reload(saved)).extracting(JobEntity::getState, JobEntity::getFailureException)
			.containsExactly(SampleState.FAILED.name(), FailureException.WORK_FAILED);
	}

	@Test
	@Verification("job-118")
	@DisplayName("마감의 실패 사건을 받는 쪽이 실패해도 마감은 유지된다")
	void 받는_쪽이_실패해도_마감은_유지된다() {
		JobEntity saved = sample(SampleState.WORKING, OVERDUE);
		doThrow(new IllegalStateException("알림 실패")).when(failedListener).on(any());

		jobScheduler.closeOverdue();

		assertThat(reload(saved).getFailureException()).isEqualTo(FailureException.PROCESSING_TIMEOUT);
	}

	@Test
	@Verification("job-119")
	@DisplayName("그 단계의 요청 상태가 아닌 작업에 온 실패 통지는 실패 사건을 내지 않는다")
	void 요청_상태가_아니면_실패_사건이_없다() {
		JobEntity saved = sample(SampleState.REVIEW, JUST_NOW);

		workResultService.failed(SampleChain.PRODUCT, saved.getId(), WORK);

		verify(failedListener, never()).on(any());
	}

	@Test
	@Verification("job-119")
	@DisplayName("마감 시간을 넘기지 않은 작업에는 실패 사건을 내지 않는다")
	void 마감_전이면_실패_사건이_없다() {
		sample(SampleState.WORKING, NOT_YET);

		jobScheduler.closeOverdue();

		verify(failedListener, never()).on(any());
	}

	@Test
	@Verification("job-119")
	@DisplayName("이미 실패한 작업에는 실패 사건을 다시 내지 않는다")
	void 이미_실패한_작업은_다시_내지_않는다() {
		JobFixture.failed(jobRepository, owner, FailureException.REDISPATCH_EXHAUSTED, Duration.ofDays(3));

		jobScheduler.closeOverdue();
		jobScheduler.redispatchStalled();

		verify(failedListener, never()).on(any());
	}

	@Test
	@Verification("job-119")
	@DisplayName("한도 안의 재요청에는 실패 사건을 내지 않는다")
	void 재요청에는_실패_사건이_없다() {
		sample(SampleState.WORKING, STALLED);

		jobScheduler.redispatchStalled();

		verify(failedListener, never()).on(any());
	}

	private JobFailed published() {
		ArgumentCaptor<JobFailed> captor = ArgumentCaptor.forClass(JobFailed.class);
		verify(failedListener).on(captor.capture());
		return captor.getValue();
	}

	private JobEntity sample(SampleState state, Duration idle) {
		return JobFixture.sample(jobRepository, owner, state, idle);
	}

	private JobEntity reload(JobEntity saved) {
		return jobRepository.findById(saved.getId()).orElseThrow();
	}
}
