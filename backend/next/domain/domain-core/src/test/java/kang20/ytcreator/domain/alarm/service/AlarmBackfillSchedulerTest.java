package kang20.ytcreator.domain.alarm.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;
import kang20.ytcreator.domain.alarm.AlarmFixture;
import kang20.ytcreator.domain.job.model.NoticedJob;
import kang20.ytcreator.domain.job.service.JobNoticeService;
import kang20.ytcreator.model.job.Notice;
import kang20.ytcreator.storage.db.alarm.AlarmHistoryRepository;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.scheduling.annotation.Scheduled;

class AlarmBackfillSchedulerTest {

	private static final Long JOB = 4242L;

	private static final Long NEXT_JOB = 4343L;

	private static final Long USER = 7L;

	private static final NoticedJob NOTICED = new NoticedJob(JOB, USER, "SUBTITLE", AlarmFixture.SCRIPT_READY);

	private final JobNoticeService jobNoticeService = mock();

	private final AlarmHistoryRepository alarmHistoryRepository = mock();

	private final AlarmDispatchService alarmDispatchService = mock();

	private final AlarmBackfillScheduler scheduler =
		new AlarmBackfillScheduler(jobNoticeService, alarmHistoryRepository, alarmDispatchService);

	@BeforeEach
	void candidates() {
		when(jobNoticeService.enteredBetween(any(), any())).thenReturn(List.of(NOTICED));
	}

	@Test
	@Verification("alarm-038")
	@DisplayName("보정은 이력이 없는 알림을 발송으로 넘긴다")
	void 이력이_없는_알림을_넘긴다() {
		when(alarmHistoryRepository.existsBySubjectAndNotice("4242", Notice.SCRIPT_READY.name())).thenReturn(false);

		scheduler.backfill();

		verify(alarmDispatchService).dispatch(JOB, USER, AlarmFixture.SCRIPT_READY);
	}

	@Test
	@Verification("alarm-039")
	@DisplayName("이력이 있는 알림은 접수 여부와 상관없이 보정하지 않는다")
	void 이력이_있는_알림은_보정하지_않는다() {
		when(alarmHistoryRepository.existsBySubjectAndNotice("4242", Notice.SCRIPT_READY.name())).thenReturn(true);

		scheduler.backfill();

		verify(alarmDispatchService, never()).dispatch(any(), any(), any());
	}

	@Test
	@Verification("alarm-040")
	@DisplayName("들어온 지 10분이 안 된 작업은 찾지 않는다")
	void 들어온_지_10분이_안_된_작업은_찾지_않는다() {
		LocalDateTime before = LocalDateTime.now();

		scheduler.backfill();

		assertThat(searchedUntil()).isBetween(before.minusMinutes(10), LocalDateTime.now().minusMinutes(10));
	}

	@Test
	@Verification("alarm-040")
	@DisplayName("들어온 지 1시간이 지난 작업은 찾지 않는다")
	void 들어온_지_1시간이_지난_작업은_찾지_않는다() {
		LocalDateTime before = LocalDateTime.now();

		scheduler.backfill();

		assertThat(searchedFrom()).isBetween(before.minusHours(1), LocalDateTime.now().minusHours(1));
	}

	@Test
	@Verification("alarm-038")
	@DisplayName("보정은 10분마다 한다")
	void 보정은_10분마다다() throws NoSuchMethodException {
		Scheduled scheduled = AlarmBackfillScheduler.class.getMethod("backfill").getAnnotation(Scheduled.class);

		assertThat(scheduled).extracting(Scheduled::fixedDelay, Scheduled::timeUnit)
			.containsExactly(10L, TimeUnit.MINUTES);
	}

	@Test
	@Verification("alarm-019")
	@DisplayName("보정 발송을 넘기지 못한 알림이 있어도 나머지 알림은 넘긴다")
	void 넘기지_못한_알림이_있어도_나머지는_넘긴다() {
		NoticedJob next = new NoticedJob(NEXT_JOB, USER, "SUBTITLE", AlarmFixture.SCRIPT_READY);
		when(jobNoticeService.enteredBetween(any(), any())).thenReturn(List.of(NOTICED, next));
		doThrow(new TaskRejectedException("대기열이 찼다"))
			.when(alarmDispatchService).dispatch(JOB, USER, AlarmFixture.SCRIPT_READY);

		scheduler.backfill();

		verify(alarmDispatchService).dispatch(NEXT_JOB, USER, AlarmFixture.SCRIPT_READY);
	}

	private LocalDateTime searchedFrom() {
		ArgumentCaptor<LocalDateTime> from = ArgumentCaptor.forClass(LocalDateTime.class);
		verify(jobNoticeService).enteredBetween(from.capture(), any());
		return from.getValue();
	}

	private LocalDateTime searchedUntil() {
		ArgumentCaptor<LocalDateTime> until = ArgumentCaptor.forClass(LocalDateTime.class);
		verify(jobNoticeService).enteredBetween(any(), until.capture());
		return until.getValue();
	}
}
