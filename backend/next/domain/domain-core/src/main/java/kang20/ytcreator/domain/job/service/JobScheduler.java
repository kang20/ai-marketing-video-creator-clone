package kang20.ytcreator.domain.job.service;

import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;
import kang20.ytcreator.domain.job.model.Job;
import kang20.ytcreator.domain.job.model.chain.RedispatchCriteria;
import kang20.ytcreator.domain.job.service.implement.JobChains;
import kang20.ytcreator.domain.job.service.implement.JobFailureWriter;
import kang20.ytcreator.domain.job.service.implement.JobFollowUps;
import kang20.ytcreator.domain.job.service.implement.JobReader;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class JobScheduler {
	private final JobChains jobChains;
	private final JobReader jobReader;
	private final JobFailureWriter jobFailureWriter;
	private final JobTransitionService jobTransitionService;
	private final JobFollowUps jobFollowUps;

	@Scheduled(initialDelay = 10, fixedDelay = 10, timeUnit = TimeUnit.MINUTES)
	public void redispatchStalled() {
		LocalDateTime now = LocalDateTime.now();
		for (JobChain chain : jobChains.all()) {
			chain.spec().redispatchCriteria().forEach((state, criteria) -> jobReader
				.idleLongerThan(chain.spec().product(), state, criteria.stallTime(), now)
				.forEach(job -> isolate("재요청", job, () -> recover(job, criteria))));
		}
	}

	@Scheduled(initialDelay = 10, fixedDelay = 10, timeUnit = TimeUnit.MINUTES)
	public void closeOverdue() {
		LocalDateTime now = LocalDateTime.now();
		for (JobChain chain : jobChains.all()) {
			chain.spec().deadlineCriteria().forEach((state, criteria) -> jobReader
				.idleLongerThan(chain.spec().product(), state, criteria.deadline(), now)
				.forEach(job -> isolate("마감", job,
					() -> jobFailureWriter.close(job.id(), state, criteria).ifPresent(jobFollowUps::afterFailure))));
		}
	}

	private void recover(Job job, RedispatchCriteria criteria) {
		if (jobTransitionService.fireIfReady(job).isPresent()) {
			return;
		}
		jobFailureWriter.redispatch(job.id(), job.state(), criteria).ifPresent(changed -> {
			if (changed.failed()) {
				jobFollowUps.afterFailure(changed);
				return;
			}
			jobFollowUps.afterRedispatch(changed);
		});
	}

	private static void isolate(String action, Job job, Runnable work) {
		try {
			work.run();
		} catch (RuntimeException e) {
			log.error("[job] {} 실패 — 건너뛰고 다음 주기에 다시 본다. jobId={}, product={}, state={}",
				action, job.id(), job.product(), job.state().name(), e);
		}
	}
}
