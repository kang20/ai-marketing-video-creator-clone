package kang20.ytcreator.domain.job.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import kang20.ytcreator.domain.job.JobContextTest;
import kang20.ytcreator.domain.job.JobFixture;
import kang20.ytcreator.domain.job.NoticeChain;
import kang20.ytcreator.domain.job.NoticeChain.NoticeState;
import kang20.ytcreator.domain.job.model.NoticedJob;
import kang20.ytcreator.domain.job.model.chain.JobState;
import kang20.ytcreator.domain.job.model.event.JobNotice;
import kang20.ytcreator.model.auth.UserContext;
import kang20.ytcreator.model.job.FailureException;
import kang20.ytcreator.model.job.Notice;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class JobNoticeServiceTest extends JobContextTest {

	private static final Duration IN_RANGE = Duration.ofMinutes(30);

	private static final Duration TOO_RECENT = Duration.ofMinutes(5);

	private static final Duration TOO_OLD = Duration.ofHours(2);

	@Autowired
	private JobNoticeService jobNoticeService;

	private UserContext owner;

	@BeforeEach
	void owner() {
		owner = JobFixture.newUser();
	}

	@Test
	@Verification("job-128")
	@DisplayName("알림을 붙인 전이가 도착한 상태에 범위 안에 들어온 작업을 작업 번호 · 사용자 식별자 · 상품 · 알림으로 돌려준다")
	void 알림을_붙인_상태의_작업을_돌려준다() {
		Long jobId = job(NoticeState.DRAFTED, IN_RANGE);

		List<NoticedJob> found = entered();

		assertThat(found).containsExactly(new NoticedJob(jobId, owner.userId(), NoticeChain.PRODUCT,
			new JobNotice(Notice.SCRIPT_READY, Map.of(NoticeChain.TITLE, "작업 " + jobId))));
	}

	@Test
	@Verification("job-128")
	@DisplayName("알림을 정한 귀책으로 범위 안에 실패한 작업을 실패 알림과 함께 돌려준다")
	void 알림을_정한_귀책으로_실패한_작업을_돌려준다() {
		Long jobId = failedJob(FailureException.WORK_FAILED, IN_RANGE);

		List<NoticedJob> found = entered();

		assertThat(found).containsExactly(
			new NoticedJob(jobId, owner.userId(), NoticeChain.PRODUCT, JobNotice.of(Notice.JOB_FAILED)));
	}

	@Test
	@Verification("job-129")
	@DisplayName("범위보다 늦게 들어온 작업은 돌려주지 않는다")
	void 범위보다_늦게_들어온_작업은_돌려주지_않는다() {
		job(NoticeState.DRAFTED, TOO_RECENT);

		List<NoticedJob> found = entered();

		assertThat(found).isEmpty();
	}

	@Test
	@Verification("job-129")
	@DisplayName("범위보다 먼저 들어온 작업은 돌려주지 않는다")
	void 범위보다_먼저_들어온_작업은_돌려주지_않는다() {
		job(NoticeState.PUBLISHED, TOO_OLD);

		List<NoticedJob> found = entered();

		assertThat(found).isEmpty();
	}

	@Test
	@Verification("job-129")
	@DisplayName("알림을 붙이지 않은 전이가 도착한 상태의 작업은 돌려주지 않는다")
	void 알림을_붙이지_않은_상태의_작업은_돌려주지_않는다() {
		job(NoticeState.CHECKED, IN_RANGE);

		List<NoticedJob> found = entered();

		assertThat(found).isEmpty();
	}

	@Test
	@Verification("job-129")
	@DisplayName("알림을 정하지 않은 귀책으로 실패한 작업은 돌려주지 않는다")
	void 알림을_정하지_않은_귀책의_실패는_돌려주지_않는다() {
		failedJob(FailureException.NO_USER_RESPONSE, IN_RANGE);

		List<NoticedJob> found = entered();

		assertThat(found).isEmpty();
	}

	@Test
	@Verification("job-126")
	@DisplayName("템플릿 변수를 채우다 실패한 작업은 돌려주지 않는다")
	void 변수를_채우다_실패한_작업은_돌려주지_않는다() {
		job(NoticeState.DRAFTED, IN_RANGE);
		doThrow(new IllegalStateException("상품 데이터 조회 실패")).when(noticeChain).draftVariables(any());

		List<NoticedJob> found = entered();

		assertThat(found).isEmpty();
	}

	private List<NoticedJob> entered() {
		LocalDateTime now = LocalDateTime.now();
		return jobNoticeService.enteredBetween(now.minusHours(1), now.minusMinutes(10));
	}

	private Long job(JobState state, Duration idle) {
		return JobFixture.notice(jobRepository, owner, state, idle).getId();
	}

	private Long failedJob(FailureException failure, Duration idle) {
		return JobFixture.noticeFailed(jobRepository, owner, failure, idle).getId();
	}
}
