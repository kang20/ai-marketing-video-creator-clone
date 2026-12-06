package kang20.ytcreator.domain.job.service;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.function.Supplier;
import kang20.ytcreator.domain.job.model.Job;
import kang20.ytcreator.domain.job.model.TransitionResult;
import kang20.ytcreator.domain.job.model.WorkOptions;
import kang20.ytcreator.domain.job.model.chain.Transition;
import kang20.ytcreator.domain.job.model.event.metric.WorkCompletionAcceptedMetricEvent;
import kang20.ytcreator.domain.job.model.event.metric.WorkCompletionIgnoredMetricEvent;
import kang20.ytcreator.domain.job.model.event.metric.WorkCompletionRejectedMetricEvent;
import kang20.ytcreator.domain.job.service.implement.JobChains;
import kang20.ytcreator.domain.job.service.implement.JobFollowUps;
import kang20.ytcreator.domain.job.service.implement.JobReader;
import kang20.ytcreator.domain.job.service.implement.JobWriter;
import kang20.ytcreator.model.auth.UserContext;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class JobTransitionService {
	private final JobReader jobReader;
	private final JobChains jobChains;
	private final JobWriter jobWriter;
	private final JobFollowUps jobFollowUps;
	private final ApplicationEventPublisher eventPublisher;

	public TransitionResult fire(Long jobId, Transition transition) {
		Job job = jobReader.find(jobId);
		return fire(job, transition, () -> jobWriter.transit(jobId, transition));
	}

	public TransitionResult fire(UserContext user, Long jobId, Transition transition) {
		return fire(user, jobId, transition, null);
	}

	public TransitionResult fire(UserContext user, Long jobId, Transition transition, WorkOptions options) {
		Job job = jobReader.owned(user.userId(), jobId);

		return fire(job, transition, () -> jobWriter.transit(user.userId(), jobId, transition, options));
	}

	private TransitionResult fire(Job job, Transition transition, Supplier<TransitionResult> transit) {
		JobChain chain = requireChainOf(job, transition);
		if (!job.state().equals(transition.from())) {
			countIgnored(job, transition);
			return TransitionResult.unchanged(job);
		}
		if (!transition.passes(chain, job)) { // 해당 상태의 가드를 확인함
			transition.completedStage().ifPresent(stage -> eventPublisher.publishEvent(
				new WorkCompletionRejectedMetricEvent(job.id(), job.product(), stage.name())));
			throw new CoreException(ErrorType.JOB_STATE_MISMATCH);
		}
		TransitionResult result = followUp(transit.get(), transition);
		countCompletion(job, transition, result);
		return result;
	}

	private void countCompletion(Job departed, Transition transition, TransitionResult result) {
		if (!result.advanced()) {
			countIgnored(departed, transition);
			return;
		}
		transition.completedStage().ifPresent(stage -> eventPublisher.publishEvent(
			new WorkCompletionAcceptedMetricEvent(departed.id(), departed.product(), stage.name(),
				departed.sinceStageRequested(LocalDateTime.now()).orElse(null))));
	}

	private void countIgnored(Job job, Transition transition) {
		transition.completedStage().ifPresent(stage -> eventPublisher.publishEvent(
			new WorkCompletionIgnoredMetricEvent(job.id(), job.product(), stage.name())));
	}

	public Optional<TransitionResult> fireIfReady(Job job) {
		JobChain chain = jobChains.of(job.product());
		return chain.spec().transitions().stream()
			.filter(transition -> transition.from().equals(job.state()))
			.filter(Transition::guarded)
			.filter(transition -> transition.passes(chain, job))
			.findFirst()
			.map(transition -> followUp(jobWriter.transit(job.id(), transition), transition));
	}


	private JobChain requireChainOf(Job job, Transition transition) {
		JobChain chain = jobChains.of(job.product());
		if (chain.spec().transitions().contains(transition)) {
			return chain;
		}
		if (jobChains.all().stream().anyMatch(other -> other.spec().transitions().contains(transition))) {
			throw new CoreException(ErrorType.JOB_NOT_FOUND);
		}
		throw new IllegalArgumentException(chain.spec().product() + " 체인에 없는 전이다 — " + transition.event());
	}

	private TransitionResult followUp(TransitionResult result, Transition transition) {
		if (result.advanced()) { // 이전 됐을 때만 후속 행위를 실행함
			jobFollowUps.afterTransition(result.job(), transition);
		}
		return result;
	}
}
