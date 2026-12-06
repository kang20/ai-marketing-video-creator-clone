package kang20.ytcreator.domain.alarm.service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;
import kang20.ytcreator.domain.alarm.model.AlarmSubject;
import kang20.ytcreator.domain.job.model.NoticedJob;
import kang20.ytcreator.domain.job.service.JobNoticeService;
import kang20.ytcreator.storage.db.alarm.AlarmHistoryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class AlarmBackfillScheduler {

	static final Duration SETTLING_TIME = Duration.ofMinutes(10);

	static final Duration BACKFILL_LIMIT = Duration.ofHours(1);

	private final JobNoticeService jobNoticeService;
	private final AlarmHistoryRepository alarmHistoryRepository;
	private final AlarmDispatchService alarmDispatchService;

	@Scheduled(initialDelay = 10, fixedDelay = 10, timeUnit = TimeUnit.MINUTES)
	public void backfill() {
		LocalDateTime now = LocalDateTime.now();
		jobNoticeService.enteredBetween(now.minus(BACKFILL_LIMIT), now.minus(SETTLING_TIME)).stream()
			.filter(this::notDispatched)
			.forEach(this::submit);
	}

	private boolean notDispatched(NoticedJob noticed) {
		return !alarmHistoryRepository.existsBySubjectAndNotice(
			AlarmSubject.of(noticed.jobId()).value(), noticed.notice().key().name());
	}

	private void submit(NoticedJob noticed) {
		try {
			alarmDispatchService.dispatch(noticed.jobId(), noticed.userId(), noticed.notice());
		} catch (RuntimeException e) {
			log.error("[alarm] 보정 발송을 넘기지 못했다 — 다음 보정에서 다시 찾는다. jobId={}, notice={}",
				noticed.jobId(), noticed.notice().key(), e);
		}
	}
}
