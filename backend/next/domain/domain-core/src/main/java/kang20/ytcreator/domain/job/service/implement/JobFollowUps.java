package kang20.ytcreator.domain.job.service.implement;

import kang20.ytcreator.domain.job.model.DispatchKind;
import kang20.ytcreator.domain.job.model.Job;
import kang20.ytcreator.domain.job.model.chain.Transition;
import kang20.ytcreator.domain.job.model.event.JobCompleted;
import kang20.ytcreator.domain.job.model.event.JobFailed;
import kang20.ytcreator.domain.job.model.event.metric.WorkDispatchFailedMetricEvent;
import kang20.ytcreator.domain.job.model.event.metric.WorkDispatchedMetricEvent;
import kang20.ytcreator.domain.job.service.JobChain;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class JobFollowUps {
	private final JobChains jobChains;
	private final ApplicationEventPublisher eventPublisher;
	private final WorkRequester workRequester;
	private final JobNoticeResolver jobNoticeResolver;

	// 전이가 커밋된 뒤에 하는 세 가지 일을 정해진 순서로 실행함
	public void afterTransition(Job job, Transition transition) {
		JobChain chain = jobChains.of(job.product());
		run(job, "후속 행위", () -> transition.followUp(chain, job));
		request(job, "워커 의뢰", DispatchKind.FIRST);
		transition.milestone().ifPresent(milestone ->
			run(job, "완료 사건", () -> eventPublisher.publishEvent(
				JobCompleted.of(job, milestone, jobNoticeResolver.ofCompletion(job, transition).orElse(null)))));
	}

	public void afterFailure(Job job) {
		run(job, "실패 사건", () -> eventPublisher.publishEvent(
			JobFailed.of(job, jobNoticeResolver.ofFailure(job).orElse(null))));
	}

	public void afterRedispatch(Job job) {
		request(job, "재요청", DispatchKind.RETRY);
	}

	private void request(Job job, String action, DispatchKind kind) {
		try {
			workRequester.request(jobChains.of(job.product()).spec(), job)
				.ifPresent(stage -> eventPublisher.publishEvent(
					new WorkDispatchedMetricEvent(job.id(), job.product(), stage.name(), kind)));
		} catch (RuntimeException e) {
			eventPublisher.publishEvent(new WorkDispatchFailedMetricEvent(job.id(), job.product()));
			logFailure(job, action, e);
		}
	}

	private static void run(Job job, String action, Runnable followUp) {
		try {
			followUp.run();
		} catch (RuntimeException e) {
			logFailure(job, action, e);
		}
	}

	private static void logFailure(Job job, String action, RuntimeException e) {
		log.error("[job] {} 실패 — 전이는 유지한다. jobId={}, product={}, state={}",
			action, job.id(), job.product(), job.state().name(), e);
	}
}
