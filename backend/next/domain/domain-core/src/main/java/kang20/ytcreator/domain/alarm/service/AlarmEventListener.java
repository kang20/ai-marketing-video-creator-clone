package kang20.ytcreator.domain.alarm.service;

import kang20.ytcreator.domain.job.model.event.JobCompleted;
import kang20.ytcreator.domain.job.model.event.JobFailed;
import kang20.ytcreator.domain.job.model.event.JobNotice;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class AlarmEventListener {
	private final AlarmDispatchService alarmDispatchService;

	@EventListener
	public void on(JobCompleted completed) {
		submit(completed.jobId(), completed.userId(), completed.notice());
	}

	@EventListener
	public void on(JobFailed failed) {
		submit(failed.jobId(), failed.userId(), failed.notice());
	}

	private void submit(Long jobId, Long userId, JobNotice notice) {
		if (notice == null) {
			return;
		}
		try {
			alarmDispatchService.dispatch(jobId, userId, notice);
		} catch (RuntimeException e) {
			log.error("[alarm] 발송을 넘기지 못했다 — 작업은 그대로다. jobId={}, notice={}", jobId, notice.key(), e);
		}
	}
}
