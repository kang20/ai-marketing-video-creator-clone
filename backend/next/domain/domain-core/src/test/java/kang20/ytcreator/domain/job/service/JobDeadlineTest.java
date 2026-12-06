package kang20.ytcreator.domain.job.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.Duration;
import kang20.ytcreator.domain.job.JobContextTest;
import kang20.ytcreator.domain.job.JobFixture;
import kang20.ytcreator.domain.job.PlainChain;
import kang20.ytcreator.domain.job.PlainChain.PlainState;
import kang20.ytcreator.domain.job.SampleChain.SampleState;
import kang20.ytcreator.model.auth.UserContext;
import kang20.ytcreator.model.job.FailureException;
import kang20.ytcreator.storage.db.job.JobEntity;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class JobDeadlineTest extends JobContextTest {

	private static final Duration OVERDUE = Duration.ofHours(2).plusMinutes(1);

	private static final Duration NOT_YET = Duration.ofHours(1).plusMinutes(59);

	private static final Duration REVIEW_OVERDUE = Duration.ofHours(24).plusMinutes(1);

	@Autowired
	private JobScheduler jobScheduler;

	private UserContext owner;

	@BeforeEach
	void owner() {
		owner = JobFixture.newUser();
	}

	@Test
	@Verification("job-036")
	@DisplayName("마감 시간을 넘긴 작업은 그 상태에 상품이 정한 실패 예외로 실패시킨다")
	void 마감_시간을_넘기면_정한_실패_예외로_실패한다() {
		JobEntity saved = sample(SampleState.WORKING, OVERDUE);

		jobScheduler.closeOverdue();

		assertThat(reload(saved).getFailureException()).isEqualTo(FailureException.PROCESSING_TIMEOUT);
	}

	@Test
	@Verification({"job-036", "job-042"})
	@DisplayName("마감은 체인의 실패 상태로 옮긴다")
	void 마감은_실패_상태로_옮긴다() {
		JobEntity saved = sample(SampleState.RECEIVED, OVERDUE);

		jobScheduler.closeOverdue();

		assertThat(reload(saved).getState()).isEqualTo(SampleState.FAILED.name());
	}

	@Test
	@Verification("job-037")
	@DisplayName("마감 시간을 넘기지 않은 작업은 마감하지 않는다")
	void 마감_시간_전에는_마감하지_않는다() {
		JobEntity saved = sample(SampleState.WORKING, NOT_YET);

		jobScheduler.closeOverdue();

		assertThat(reload(saved).getState()).isEqualTo(SampleState.WORKING.name());
	}

	@Test
	@Verification("job-036")
	@DisplayName("상태마다 마감 시간과 실패 예외를 따로 정한다 — 사용자 대기의 마감은 사용자 응답 없음이다")
	void 상태마다_마감_기준이_다르다() {
		JobEntity saved = sample(SampleState.REVIEW, REVIEW_OVERDUE);

		jobScheduler.closeOverdue();

		assertThat(reload(saved).getFailureException()).isEqualTo(FailureException.NO_USER_RESPONSE);
	}

	@Test
	@Verification("job-037")
	@DisplayName("사용자 대기 상태는 자기 마감 시간 전에는 마감하지 않는다")
	void 사용자_대기는_자기_마감_시간을_따른다() {
		JobEntity saved = sample(SampleState.REVIEW, OVERDUE);

		jobScheduler.closeOverdue();

		assertThat(reload(saved).getState()).isEqualTo(SampleState.REVIEW.name());
	}

	@Test
	@Verification("job-047")
	@DisplayName("서버 귀책 실패 예외로 마감하면 이용을 반환한다")
	void 서버_귀책_마감은_이용을_반환한다() {
		Long jobId = sample(SampleState.WORKING, OVERDUE).getId();

		jobScheduler.closeOverdue();

		verify(entitlementUsagePort).release(jobId);
	}

	@Test
	@Verification("job-047")
	@DisplayName("서버 귀책 마감은 이용을 확정하지 않는다")
	void 서버_귀책_마감은_확정하지_않는다() {
		sample(SampleState.WORKING, OVERDUE);

		jobScheduler.closeOverdue();

		verify(entitlementUsagePort, never()).confirm(anyLong());
	}

	@Test
	@Verification("job-048")
	@DisplayName("방치 실패 예외로 마감하면 이용을 확정한다")
	void 방치_마감은_이용을_확정한다() {
		Long jobId = sample(SampleState.REVIEW, REVIEW_OVERDUE).getId();

		jobScheduler.closeOverdue();

		verify(entitlementUsagePort).confirm(jobId);
	}

	@Test
	@Verification("job-048")
	@DisplayName("방치 마감은 이용을 반환하지 않는다")
	void 방치_마감은_반환하지_않는다() {
		sample(SampleState.REVIEW, REVIEW_OVERDUE);

		jobScheduler.closeOverdue();

		verify(entitlementUsagePort, never()).release(anyLong());
	}

	@Test
	@Verification("job-038")
	@DisplayName("상품이 마감할 상태로 정하지 않은 상태의 작업은 마감하지 않는다")
	void 마감_기준이_없는_상태는_마감하지_않는다() {
		JobEntity saved = sample(SampleState.DONE, Duration.ofDays(3));

		jobScheduler.closeOverdue();

		assertThat(reload(saved).getState()).isEqualTo(SampleState.DONE.name());
	}

	@Test
	@Verification("job-040")
	@DisplayName("이미 실패한 작업은 마감이 다시 실패시키지 않고 처음 사유를 남긴다")
	void 이미_실패한_작업은_처음_사유를_남긴다() {
		JobEntity saved = JobFixture.failed(jobRepository, owner, FailureException.REDISPATCH_EXHAUSTED, Duration.ofDays(3));

		jobScheduler.closeOverdue();

		assertThat(reload(saved).getFailureException()).isEqualTo(FailureException.REDISPATCH_EXHAUSTED);
	}

	@Test
	@Verification("job-057")
	@DisplayName("마감에는 완료 사건을 붙이지 않는다")
	void 마감에는_완료_사건이_없다() {
		sample(SampleState.WORKING, OVERDUE);

		jobScheduler.closeOverdue();

		verify(completedListener, never()).on(any());
	}

	@Test
	@Verification("job-049")
	@DisplayName("반환이 실패하면 마감도 일어나지 않는다")
	void 반환이_실패하면_마감도_일어나지_않는다() {
		JobEntity saved = sample(SampleState.WORKING, OVERDUE);
		doThrow(new IllegalStateException("반환 실패")).when(entitlementUsagePort).release(anyLong());

		jobScheduler.closeOverdue();

		assertThat(reload(saved)).extracting(JobEntity::getState, JobEntity::getFailureException)
			.containsExactly(SampleState.WORKING.name(), null);
	}

	@Test
	@Verification({"job-049", "job-094"})
	@DisplayName("반환이 실패한 마감은 다음 주기가 다시 시도한다")
	void 반환이_실패한_마감은_다음_주기가_다시_한다() {
		JobEntity saved = sample(SampleState.WORKING, OVERDUE);
		doThrow(new IllegalStateException("반환 실패")).when(entitlementUsagePort).release(anyLong());
		jobScheduler.closeOverdue();
		doNothing().when(entitlementUsagePort).release(anyLong());

		jobScheduler.closeOverdue();

		assertThat(reload(saved).getFailureException()).isEqualTo(FailureException.PROCESSING_TIMEOUT);
	}

	@Test
	@Verification("job-094")
	@DisplayName("한 작업의 마감이 실패해도 다른 작업은 마감한다")
	void 한_작업의_실패가_다른_작업을_막지_않는다() {
		Long broken = sample(SampleState.WORKING, OVERDUE).getId();
		JobEntity healthy = sample(SampleState.WORKING, OVERDUE);
		doThrow(new IllegalStateException("반환 실패")).when(entitlementUsagePort).release(eq(broken));

		jobScheduler.closeOverdue();

		assertThat(reload(healthy).getState()).isEqualTo(SampleState.FAILED.name());
	}

	@Test
	@Verification("job-036")
	@DisplayName("다른 상품의 작업은 그 상품의 마감 기준과 실패 상태를 따른다")
	void 다른_상품은_그_상품의_마감_기준을_따른다() {
		JobEntity plain = JobFixture.plain(jobRepository, owner, PlainState.QUEUED, Duration.ofMinutes(61));

		jobScheduler.closeOverdue();

		assertThat(reload(plain)).extracting(JobEntity::getProduct, JobEntity::getState)
			.containsExactly(PlainChain.PRODUCT, PlainState.BROKEN.name());
	}

	private JobEntity sample(SampleState state, Duration idle) {
		return JobFixture.sample(jobRepository, owner, state, idle);
	}

	private JobEntity reload(JobEntity saved) {
		return jobRepository.findById(saved.getId()).orElseThrow();
	}
}
