package kang20.ytcreator.domain.job.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

import java.time.Duration;
import java.util.Map;
import kang20.ytcreator.domain.job.JobContextTest;
import kang20.ytcreator.domain.job.JobFixture;
import kang20.ytcreator.domain.job.NoticeChain;
import kang20.ytcreator.domain.job.NoticeChain.NoticeState;
import kang20.ytcreator.domain.job.model.chain.JobState;
import kang20.ytcreator.domain.job.model.event.JobCompleted;
import kang20.ytcreator.domain.job.model.event.JobFailed;
import kang20.ytcreator.domain.job.model.event.JobNotice;
import kang20.ytcreator.model.auth.UserContext;
import kang20.ytcreator.model.job.Notice;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;

class JobNoticeDeclarationTest extends JobContextTest {

	private static final Duration JUST_NOW = Duration.ofMinutes(1);

	private static final Duration SYSTEM_OVERDUE = Duration.ofHours(2).plusMinutes(1);

	private static final Duration USER_OVERDUE = Duration.ofHours(24).plusMinutes(1);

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
	@Verification("job-120")
	@DisplayName("알림을 붙인 전이의 완료 사건은 그 알림 키와 상품이 채운 템플릿 변수를 싣는다")
	void 완료_사건은_알림_키와_템플릿_변수를_싣는다() {
		Long jobId = job(NoticeState.OPENED, JUST_NOW);

		jobTransitionService.fire(jobId, NoticeChain.DRAFT_DONE);

		assertThat(completed().notice())
			.isEqualTo(new JobNotice(Notice.SCRIPT_READY, Map.of(NoticeChain.TITLE, "작업 " + jobId)));
	}

	@Test
	@Verification("job-121")
	@DisplayName("템플릿 변수를 정하지 않은 알림은 변수 없이 싣는다")
	void 변수를_정하지_않은_알림은_변수가_없다() {
		Long jobId = job(NoticeState.CHECKED, JUST_NOW);

		jobTransitionService.fire(owner, jobId, NoticeChain.PUBLISH);

		assertThat(completed().notice()).isEqualTo(new JobNotice(Notice.VIDEO_READY, Map.of()));
	}

	@Test
	@Verification("job-122")
	@DisplayName("알림을 붙이지 않은 전이의 완료 사건은 알림이 없다")
	void 알림을_붙이지_않은_전이는_알림이_없다() {
		Long jobId = job(NoticeState.DRAFTED, JUST_NOW);

		jobTransitionService.fire(owner, jobId, NoticeChain.CHECK);

		assertThat(completed().notice()).isNull();
	}

	@Test
	@Verification("job-123")
	@DisplayName("실패 사건은 체인 명세가 그 귀책에 정한 알림을 싣는다")
	void 실패_사건은_귀책에_정한_알림을_싣는다() {
		job(NoticeState.OPENED, SYSTEM_OVERDUE);

		jobScheduler.closeOverdue();

		assertThat(failed()).isInstanceOf(JobFailed.ServerFault.class)
			.extracting(JobFailed::notice).isEqualTo(JobNotice.of(Notice.JOB_FAILED));
	}

	@Test
	@Verification("job-124")
	@DisplayName("그 귀책에 알림을 정하지 않았으면 실패 사건은 알림이 없다")
	void 알림을_정하지_않은_귀책의_실패_사건은_알림이_없다() {
		job(NoticeState.DRAFTED, USER_OVERDUE);

		jobScheduler.closeOverdue();

		assertThat(failed()).isInstanceOf(JobFailed.Abandoned.class)
			.extracting(JobFailed::notice).isNull();
	}

	@Test
	@Verification("job-126")
	@DisplayName("템플릿 변수를 채우다 실패하면 완료 사건을 알림 없이 낸다")
	void 변수를_채우다_실패하면_알림_없이_낸다() {
		Long jobId = job(NoticeState.OPENED, JUST_NOW);
		doThrow(new IllegalStateException("상품 데이터 조회 실패")).when(noticeChain).draftVariables(any());

		jobTransitionService.fire(jobId, NoticeChain.DRAFT_DONE);

		assertThat(completed().notice()).isNull();
	}

	@Test
	@Verification("job-126")
	@DisplayName("템플릿 변수를 채우다 실패해도 작업은 전이한 그대로다")
	void 변수를_채우다_실패해도_전이는_유지된다() {
		Long jobId = job(NoticeState.OPENED, JUST_NOW);
		doThrow(new IllegalStateException("상품 데이터 조회 실패")).when(noticeChain).draftVariables(any());

		jobTransitionService.fire(jobId, NoticeChain.DRAFT_DONE);

		assertThat(jobRepository.findById(jobId).orElseThrow().getState()).isEqualTo(NoticeState.DRAFTED.name());
	}

	private Long job(JobState state, Duration idle) {
		return JobFixture.notice(jobRepository, owner, state, idle).getId();
	}

	private JobCompleted completed() {
		ArgumentCaptor<JobCompleted> captor = ArgumentCaptor.forClass(JobCompleted.class);
		verify(completedListener).on(captor.capture());
		return captor.getValue();
	}

	private JobFailed failed() {
		ArgumentCaptor<JobFailed> captor = ArgumentCaptor.forClass(JobFailed.class);
		verify(failedListener).on(captor.capture());
		return captor.getValue();
	}
}
