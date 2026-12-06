package kang20.ytcreator.domain.alarm.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import kang20.ytcreator.domain.alarm.AlarmContextTest;
import kang20.ytcreator.domain.job.JobFixture;
import kang20.ytcreator.domain.job.NoticeChain;
import kang20.ytcreator.domain.job.NoticeChain.NoticeState;
import kang20.ytcreator.domain.job.model.TransitionResult;
import kang20.ytcreator.domain.job.model.chain.JobState;
import kang20.ytcreator.domain.job.service.JobScheduler;
import kang20.ytcreator.domain.job.service.JobTransitionService;
import kang20.ytcreator.model.alarm.DispatchOutcome;
import kang20.ytcreator.model.auth.UserContext;
import kang20.ytcreator.model.job.FailureException;
import kang20.ytcreator.model.job.Notice;
import kang20.ytcreator.storage.db.alarm.AlarmHistoryEntity;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class AlarmFlowTest extends AlarmContextTest {

	private static final Duration JUST_NOW = Duration.ofMinutes(1);

	private static final Duration OVERDUE = Duration.ofHours(2).plusMinutes(1);

	private static final Duration BACKFILL_RANGE = Duration.ofMinutes(30);

	private static final int WAIT_MILLIS = 5_000;

	@Autowired
	private JobTransitionService jobTransitionService;

	@Autowired
	private JobScheduler jobScheduler;

	@Autowired
	private AlarmBackfillScheduler alarmBackfillScheduler;

	private UserContext owner;

	@BeforeEach
	void owner() {
		owner = JobFixture.newUser();
	}

	@Test
	@Verification("alarm-033")
	@DisplayName("알림이 실린 완료 사건은 그 알림 키로 보낸다")
	void 완료_사건의_알림을_보낸다() {
		Long jobId = job(NoticeState.OPENED, JUST_NOW);

		jobTransitionService.fire(jobId, NoticeChain.DRAFT_DONE);

		assertAccepted(jobId, Notice.SCRIPT_READY);
	}

	@Test
	@Verification("alarm-034")
	@DisplayName("알림이 실린 실패 사건은 그 알림 키로 보낸다")
	void 실패_사건의_알림을_보낸다() {
		Long jobId = job(NoticeState.OPENED, OVERDUE);

		jobScheduler.closeOverdue();

		assertAccepted(jobId, Notice.JOB_FAILED);
	}

	@Test
	@Verification("alarm-019")
	@DisplayName("발송 처리가 실패해도 예외가 완료 사건을 낸 쪽으로 나가지 않는다")
	void 발송이_실패해도_전이는_성공한다() {
		Long jobId = job(NoticeState.OPENED, JUST_NOW);
		when(tossAlarmSender.send(anyString(), any())).thenThrow(new IllegalStateException("발송 장애"));

		TransitionResult result = jobTransitionService.fire(jobId, NoticeChain.DRAFT_DONE);

		assertThat(result.job().state()).isEqualTo(NoticeState.DRAFTED);
		verify(tossAlarmSender, timeout(WAIT_MILLIS)).send(anyString(), any());
	}

	@Test
	@Verification("alarm-038")
	@DisplayName("들어온 지 10분 넘고 1시간 안 된 작업 중 이력이 없는 알림을 보정으로 보낸다")
	void 사건을_받지_못한_완료_알림을_보정한다() {
		Long jobId = job(NoticeState.DRAFTED, BACKFILL_RANGE);

		alarmBackfillScheduler.backfill();

		assertAccepted(jobId, Notice.SCRIPT_READY);
	}

	@Test
	@Verification("alarm-041")
	@DisplayName("실패 알림도 같은 범위로 보정한다")
	void 사건을_받지_못한_실패_알림을_보정한다() {
		Long jobId = JobFixture.noticeFailed(jobRepository, owner, FailureException.WORK_FAILED, BACKFILL_RANGE)
			.getId();

		alarmBackfillScheduler.backfill();

		assertAccepted(jobId, Notice.JOB_FAILED);
	}

	private Long job(JobState state, Duration idle) {
		return JobFixture.notice(jobRepository, owner, state, idle).getId();
	}

	private void assertAccepted(Long jobId, Notice notice) {
		await().atMost(Duration.ofMillis(WAIT_MILLIS)).untilAsserted(() ->
			assertThat(stored(jobId, notice)).map(AlarmHistoryEntity::getOutcome).contains(DispatchOutcome.SENT));
	}
}
