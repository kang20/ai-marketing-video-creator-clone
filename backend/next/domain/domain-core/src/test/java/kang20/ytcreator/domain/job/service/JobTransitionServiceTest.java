package kang20.ytcreator.domain.job.service;

import static org.assertj.core.api.Assertions.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import kang20.ytcreator.domain.job.JobContextTest;
import kang20.ytcreator.domain.job.JobFixture;
import kang20.ytcreator.domain.job.PlainChain;
import kang20.ytcreator.domain.job.SampleChain.SampleState;
import kang20.ytcreator.domain.job.SampleChain;
import kang20.ytcreator.domain.job.model.Job;
import kang20.ytcreator.domain.job.model.TransitionResult;
import kang20.ytcreator.domain.job.model.WorkOrder;
import kang20.ytcreator.domain.job.model.chain.Actor;
import kang20.ytcreator.domain.job.model.chain.Transition;
import kang20.ytcreator.domain.job.model.event.JobCompleted;
import kang20.ytcreator.model.auth.UserContext;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.storage.db.job.JobEntity;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionSynchronizationManager;

class JobTransitionServiceTest extends JobContextTest {

	private static final Duration TEN_MINUTES = Duration.ofMinutes(10);

	@Autowired
	private JobTransitionService jobTransitionService;

	private UserContext owner;

	@BeforeEach
	void owner() {
		owner = JobFixture.newUser();
	}

	@Test
	@Verification("job-001")
	@DisplayName("전이는 출발 상태의 작업을 도착 상태로 옮긴다")
	void 전이는_도착_상태로_옮긴다() {
		Long jobId = working().getId();

		TransitionResult result = jobTransitionService.fire(jobId, SampleChain.WORK_DONE);

		assertThat(result).extracting(TransitionResult::advanced, r -> r.job().state())
			.containsExactly(true, SampleState.REVIEW);
	}

	@Test
	@Verification("job-001")
	@DisplayName("전이하면 마지막 전이 시각을 새로 찍는다")
	void 전이하면_마지막_전이_시각을_새로_찍는다() {
		JobEntity saved = working();

		jobTransitionService.fire(saved.getId(), SampleChain.WORK_DONE);
		JobEntity jobEntity = jobRepository.findById(saved.getId()).get();

		assertThat(reload(saved).getLastTransitionedAt()).isAfter(saved.getLastTransitionedAt());
	}

	@Test
	@Verification("job-028")
	@DisplayName("새 상태에 들어가면 재요청 횟수를 0 부터 다시 센다")
	void 새_상태에서는_재요청_횟수를_다시_센다() {
		JobEntity saved = JobFixture.redispatched(jobRepository, owner, 2, TEN_MINUTES);

		TransitionResult result = jobTransitionService.fire(saved.getId(), SampleChain.WORK_DONE);

		JobEntity jobEntity = jobRepository.findById(saved.getId()).get();
		assertThat(result.job().redispatchCount()).isZero();
		assertThat(jobEntity.getRedispatchCount()).isZero();
	}

	@Test
	@Verification("job-009")
	@DisplayName("지나간 단계의 이벤트는 작업을 되돌리지 않고 현재 상태로 답한다 — 체인은 앞으로만 나아간다")
	void 지나간_단계의_이벤트는_현재_상태로_답한다() {
		Long jobId = JobFixture.sample(jobRepository, owner, SampleState.REVIEW, TEN_MINUTES).getId();

		TransitionResult result = jobTransitionService.fire(jobId, SampleChain.START);

		assertThat(result).extracting(TransitionResult::advanced, r -> r.job().state())
			.containsExactly(false, SampleState.REVIEW);
	}

	@Test
	@Verification("job-003")
	@DisplayName("체인에 없는 전이는 일으킬 수 없다 — 상품은 처리 흐름을 체인 하나로 명세한다")
	void 체인에_없는_전이는_일으킬_수_없다() {
		Long jobId = working().getId();

		Transition unregistered = Transition.of(SampleState.WORKING, "등록 안 된 전이", Actor.WORKER, SampleState.REVIEW);

		ThrowingCallable foreign = () -> jobTransitionService.fire(jobId, unregistered);

		assertThatThrownBy(foreign).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	@DisplayName("다른 상품 체인의 전이는 없는 작업과 같은 답이다")
	void 다른_상품_체인의_전이는_없는_작업이다() {
		Long jobId = working().getId();

		ThrowingCallable foreign = () -> jobTransitionService.fire(jobId, PlainChain.FINISH);

		assertJobNotFound(foreign);
	}

	@Test
	@DisplayName("가드를 통과하지 못한 이벤트는 JOB_002 로 거부하고 상태를 그대로 둔다")
	void 가드를_통과하지_못하면_거부한다() {
		JobEntity saved = working();
		doReturn(false).when(sampleChain).outputReady(any());

		ThrowingCallable fire = () -> jobTransitionService.fire(saved.getId(), SampleChain.WORK_DONE);

		assertThatThrownBy(fire).isInstanceOfSatisfying(CoreException.class,
			e -> assertThat(e.getErrorType()).isEqualTo(ErrorType.JOB_STATE_MISMATCH));
		assertThat(reload(saved).getState()).isEqualTo(SampleState.WORKING.name());
	}

	@Test
	@DisplayName("가드를 통과하지 못한 이벤트는 동반 행위도 후속 행위도 하지 않는다")
	void 가드를_통과하지_못하면_행위가_없다() {
		Long jobId = working().getId();
		doReturn(false).when(sampleChain).outputReady(any());

		assertThatThrownBy(() -> jobTransitionService.fire(jobId, SampleChain.WORK_DONE))
			.isInstanceOf(CoreException.class);

		verify(sampleChain, never()).accompanyWorkDone(any());
		verify(sampleChain, never()).followUpWorkDone(any());
	}

	@Test
	@Verification("job-104")
	@DisplayName("워커 단계의 요청 상태로 들어간 작업은 그 단계를 입력 · 산출물 위치와 함께 그 상품의 작업 큐에 맡긴다")
	void 요청_상태로_들어가면_워커에게_맡긴다() {
		Long jobId = JobFixture.sample(jobRepository, owner, SampleState.RECEIVED, TEN_MINUTES).getId();

		jobTransitionService.fire(owner, jobId, SampleChain.START);

		verify(workDispatcher).dispatch(SampleChain.PRODUCT, new WorkOrder(jobId, SampleChain.SampleStage.WORK,
			List.of("jobs/" + jobId + "/source"), List.of("jobs/" + jobId + "/result"), null));
	}

	@Test
	@DisplayName("워커 단계의 요청 상태가 아닌 곳으로 들어가면 워커에게 맡기지 않는다")
	void 요청_상태가_아니면_맡기지_않는다() {
		Long jobId = working().getId();

		jobTransitionService.fire(jobId, SampleChain.WORK_DONE);

		verify(workDispatcher, never()).dispatch(any(), any());
	}

	@Test
	@DisplayName("워커 의뢰가 실패해도 전이는 유지된다 — 재요청이 다시 맡긴다")
	void 워커_의뢰가_실패해도_전이는_유지된다() {
		JobEntity saved = JobFixture.sample(jobRepository, owner, SampleState.RECEIVED, TEN_MINUTES);
		doThrow(new IllegalStateException("큐 연결 실패")).when(workDispatcher).dispatch(any(), any());

		TransitionResult result = jobTransitionService.fire(owner, saved.getId(), SampleChain.START);

		assertThat(result.advanced()).isTrue();
		assertThat(reload(saved).getState()).isEqualTo(SampleState.WORKING.name());
	}

	@Test
	@Verification("job-093")
	@DisplayName("가드는 상태 변경 트랜잭션 밖에서 판정한다")
	void 가드는_트랜잭션_밖에서_판정한다() {
		Long jobId = working().getId();
		AtomicReference<Boolean> inTransaction = new AtomicReference<>();
		doAnswer(invocation -> {
			inTransaction.set(TransactionSynchronizationManager.isActualTransactionActive());
			return true;
		}).when(sampleChain).outputReady(any());

		jobTransitionService.fire(jobId, SampleChain.WORK_DONE);

		assertThat(inTransaction.get()).isFalse();
	}

	@Test
	@Verification("job-009")
	@DisplayName("출발 상태가 아닌 작업에 온 이벤트는 가드를 판정하지 않는다")
	void 출발_상태가_아니면_가드를_보지_않는다() {
		Long jobId = review().getId();

		jobTransitionService.fire(jobId, SampleChain.WORK_DONE);

		verify(sampleChain, never()).outputReady(any());
	}

	@Test
	@Verification("job-075")
	@DisplayName("없는 작업의 이벤트는 SUBTITLE_001 이다")
	void 없는_작업의_이벤트는_SUBTITLE_001_이다() {
		ThrowingCallable fire = () -> jobTransitionService.fire(Long.MAX_VALUE, SampleChain.WORK_DONE);

		assertJobNotFound(fire);
	}

	@Test
	@Verification("job-073")
	@DisplayName("사용자 이벤트는 자기 작업을 옮긴다")
	void 사용자_이벤트는_자기_작업을_옮긴다() {
		Long jobId = JobFixture.sample(jobRepository, owner, SampleState.RECEIVED, TEN_MINUTES).getId();

		TransitionResult result = jobTransitionService.fire(owner, jobId, SampleChain.START);

		assertThat(result.job().state()).isEqualTo(SampleState.WORKING);
	}

	@Test
	@Verification("job-075")
	@DisplayName("남의 작업에 대한 사용자 이벤트는 없는 작업과 같은 응답으로 거부한다")
	void 남의_작업에_대한_사용자_이벤트는_거부한다() {
		Long jobId = JobFixture.sample(jobRepository, owner, SampleState.RECEIVED, TEN_MINUTES).getId();

		ThrowingCallable fire = () -> jobTransitionService.fire(JobFixture.newUser(), jobId, SampleChain.START);

		assertJobNotFound(fire);
	}

	@Test
	@Verification("job-045")
	@DisplayName("완료 상태로 들어가면 이용을 확정한다")
	void 완료_상태로_들어가면_이용을_확정한다() {
		Long jobId = review().getId();

		jobTransitionService.fire(owner, jobId, SampleChain.APPROVE);

		verify(entitlementUsagePort).confirm(jobId);
	}

	@Test
	@Verification("job-046")
	@DisplayName("완료가 아닌 상태로 들어가면 이용을 확정하지 않는다")
	void 완료가_아니면_확정하지_않는다() {
		Long jobId = working().getId();

		jobTransitionService.fire(jobId, SampleChain.WORK_DONE);

		verify(entitlementUsagePort, never()).confirm(anyLong());
	}

	@Test
	@Verification("job-049")
	@DisplayName("확정이 실패하면 그 전이도 일어나지 않는다")
	void 확정이_실패하면_전이도_일어나지_않는다() {
		JobEntity saved = review();
		doThrow(new IllegalStateException("확정 실패")).when(entitlementUsagePort).confirm(anyLong());

		assertThatThrownBy(() -> jobTransitionService.fire(owner, saved.getId(), SampleChain.APPROVE))
			.isInstanceOf(IllegalStateException.class);

		assertThat(reload(saved).getState()).isEqualTo(SampleState.REVIEW.name());
	}

	@Test
	@Verification("job-013")
	@DisplayName("동반 행위는 전이 안에서 도착 상태의 작업으로 부른다")
	void 동반_행위는_도착_상태의_작업으로_부른다() {
		Long jobId = working().getId();
		ArgumentCaptor<Job> accompanied = ArgumentCaptor.forClass(Job.class);

		jobTransitionService.fire(jobId, SampleChain.WORK_DONE);

		verify(sampleChain).accompanyWorkDone(accompanied.capture());
		assertThat(accompanied.getValue().state()).isEqualTo(SampleState.REVIEW);
	}

	@Test
	@Verification("job-014")
	@DisplayName("동반 행위가 실패하면 전이도 일어나지 않는다")
	void 동반_행위가_실패하면_전이도_일어나지_않는다() {
		JobEntity saved = working();
		failAccompany();

		assertThatThrownBy(() -> jobTransitionService.fire(saved.getId(), SampleChain.WORK_DONE))
			.isInstanceOf(IllegalStateException.class);

		assertThat(reload(saved).getState()).isEqualTo(SampleState.WORKING.name());
	}

	@Test
	@Verification("job-084")
	@DisplayName("전이가 일어나지 않으면 후속 행위를 하지 않는다")
	void 전이가_일어나지_않으면_후속_행위를_하지_않는다() {
		Long jobId = working().getId();
		failAccompany();

		assertThatThrownBy(() -> jobTransitionService.fire(jobId, SampleChain.WORK_DONE))
			.isInstanceOf(IllegalStateException.class);

		verify(sampleChain, never()).followUpWorkDone(any());
	}

	@Test
	@Verification("job-015")
	@DisplayName("후속 행위는 전이가 확정된 뒤에 따라 한다")
	void 후속_행위는_전이가_확정된_뒤에_한다() {
		JobEntity saved = working();
		AtomicReference<String> storedDuringFollowUp = new AtomicReference<>();
		doAnswer(invocation -> {
			storedDuringFollowUp.set(reload(saved).getState());
			return null;
		}).when(sampleChain).followUpWorkDone(any());

		jobTransitionService.fire(saved.getId(), SampleChain.WORK_DONE);

		assertThat(storedDuringFollowUp.get()).isEqualTo(SampleState.REVIEW.name());
	}

	@Test
	@Verification("job-016")
	@DisplayName("후속 행위가 실패해도 전이는 유지된다")
	void 후속_행위가_실패해도_전이는_유지된다() {
		JobEntity saved = working();
		failFollowUp();

		jobTransitionService.fire(saved.getId(), SampleChain.WORK_DONE);

		assertThat(reload(saved).getState()).isEqualTo(SampleState.REVIEW.name());
	}

	@Test
	@Verification("job-016")
	@DisplayName("후속 행위가 실패해도 이벤트를 보낸 쪽에는 전이한 결과로 답한다")
	void 후속_행위가_실패해도_전이한_결과로_답한다() {
		Long jobId = working().getId();
		failFollowUp();

		TransitionResult result = jobTransitionService.fire(jobId, SampleChain.WORK_DONE);

		assertThat(result.advanced()).isTrue();
	}

	@Test
	@Verification("job-053")
	@DisplayName("완료 사건을 붙인 전이는 전이가 확정된 뒤 완료 사건을 낸다")
	void 완료_사건을_붙인_전이는_완료_사건을_낸다() {
		Long jobId = working().getId();

		jobTransitionService.fire(jobId, SampleChain.WORK_DONE);

		verify(completedListener).on(any(JobCompleted.class));
	}

	@Test
	@Verification("job-053")
	@DisplayName("완료 사건에는 작업 번호 · 사용자 식별자 · 상품 · 완료 지점을 싣는다")
	void 완료_사건의_내용() {
		Long jobId = working().getId();

		jobTransitionService.fire(jobId, SampleChain.WORK_DONE);

		verify(completedListener)
			.on(new JobCompleted(jobId, owner.userId(), SampleChain.PRODUCT, "REVIEW_READY", null));
	}

	@Test
	@Verification("job-054")
	@DisplayName("완료 사건을 붙이지 않은 전이는 완료 사건을 내지 않는다")
	void 완료_사건이_없는_전이는_내지_않는다() {
		Long jobId = JobFixture.sample(jobRepository, owner, SampleState.RECEIVED, TEN_MINUTES).getId();

		jobTransitionService.fire(owner, jobId, SampleChain.START);

		verify(completedListener, never()).on(any());
	}

	@Test
	@Verification("job-058")
	@DisplayName("같은 전이의 완료 사건을 다시 내지 않는다")
	void 같은_전이의_완료_사건은_한_번이다() {
		Long jobId = working().getId();
		jobTransitionService.fire(jobId, SampleChain.WORK_DONE);

		jobTransitionService.fire(jobId, SampleChain.WORK_DONE);

		verify(completedListener, times(1)).on(any());
	}

	@Test
	@Verification("job-056")
	@DisplayName("완료 사건을 받는 쪽이 실패해도 작업에는 영향이 없다")
	void 받는_쪽이_실패해도_영향이_없다() {
		JobEntity saved = working();
		doThrow(new IllegalStateException("알림 실패")).when(completedListener).on(any());

		TransitionResult result = jobTransitionService.fire(saved.getId(), SampleChain.WORK_DONE);

		assertThat(result.advanced()).isTrue();
		assertThat(reload(saved).getState()).isEqualTo(SampleState.REVIEW.name());
	}

	@Test
	@Verification("job-002")
	@DisplayName("다른 상품의 전이는 그 상품의 체인으로 한다")
	void 다른_상품은_그_상품의_체인으로_한다() {
		Long jobId = JobFixture.plain(jobRepository, owner, PlainChain.PlainState.QUEUED, TEN_MINUTES).getId();

		TransitionResult result = jobTransitionService.fire(jobId, PlainChain.FINISH);

		assertThat(result.job().state()).isEqualTo(PlainChain.PlainState.READY);
		verify(plainChain).followUpFinish(any());
	}

	@Test
	@Verification("job-052")
	@DisplayName("작업을 연 뒤의 전이는 이용권이 없어져도 이용 요청을 다시 하지 않고 진행한다")
	void 작업을_연_뒤의_전이는_이용권을_다시_따지지_않는다() {
		doThrow(new CoreException(ErrorType.ENTITLEMENT_UNAVAILABLE)).when(entitlementUsagePort).reserve(anyLong(), anyLong());
		Long jobId = working().getId();

		jobTransitionService.fire(jobId, SampleChain.WORK_DONE);
		TransitionResult approved = jobTransitionService.fire(owner, jobId, SampleChain.APPROVE);

		assertThat(approved.job().state()).isEqualTo(SampleState.DONE);
		verify(entitlementUsagePort, never()).reserve(anyLong(), anyLong());
	}

	private JobEntity working() {
		return JobFixture.sample(jobRepository, owner, SampleState.WORKING, TEN_MINUTES);
	}

	private JobEntity review() {
		return JobFixture.sample(jobRepository, owner, SampleState.REVIEW, TEN_MINUTES);
	}

	private JobEntity reload(JobEntity saved) {
		return jobRepository.findById(saved.getId()).orElseThrow();
	}

	private void failAccompany() {
		doThrow(new IllegalStateException("동반 행위 실패")).when(sampleChain).accompanyWorkDone(any());
	}

	private void failFollowUp() {
		doThrow(new IllegalStateException("후속 행위 실패")).when(sampleChain).followUpWorkDone(any());
	}

	private static void assertJobNotFound(ThrowingCallable call) {
		assertThatThrownBy(call).isInstanceOfSatisfying(CoreException.class,
			e -> assertThat(e.getErrorType()).isEqualTo(ErrorType.JOB_NOT_FOUND));
	}
}
