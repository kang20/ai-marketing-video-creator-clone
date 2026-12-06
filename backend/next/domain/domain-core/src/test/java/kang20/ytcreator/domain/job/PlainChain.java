package kang20.ytcreator.domain.job;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import kang20.ytcreator.domain.job.model.Job;
import kang20.ytcreator.domain.job.model.chain.Actor;
import kang20.ytcreator.domain.job.model.chain.ChainSpec;
import kang20.ytcreator.domain.job.model.chain.DeadlineCriteria;
import kang20.ytcreator.domain.job.model.chain.JobState;
import kang20.ytcreator.domain.job.model.chain.LinkTarget;
import kang20.ytcreator.domain.job.model.chain.Phase;
import kang20.ytcreator.domain.job.model.chain.Transition;
import kang20.ytcreator.domain.job.service.JobChain;
import kang20.ytcreator.model.job.FailureException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
public class PlainChain implements JobChain {

	public static final String PRODUCT = "PLAIN";

	public static final Transition FINISH =
		Transition.of(PlainState.QUEUED, "워커 완료", Actor.WORKER, PlainState.READY)
			.followedBy(PlainChain::followUpFinish)
			.withMilestone("READY");

	public static final DeadlineCriteria QUEUED_DEADLINE =
		new DeadlineCriteria(Duration.ofHours(1), FailureException.PROCESSING_TIMEOUT);

	public static final ChainSpec SPEC = ChainSpec.builder()
		.product(PRODUCT)
		.states(List.of(PlainState.values()))
		.initialState(PlainState.QUEUED)
		.transitions(List.of(FINISH))
		.deadlineCriteria(Map.of(PlainState.QUEUED, QUEUED_DEADLINE))
		.linkTargets(Map.of(PlainState.READY, List.of(LinkTarget.readable("output"))))
		.build();

	@RequiredArgsConstructor
	public enum PlainState implements JobState {
		QUEUED(Phase.SYSTEM_PROCESSING),
		READY(Phase.COMPLETED),
		BROKEN(Phase.FAILED);

		private final Phase phase;

		@Override
		public Phase phase() {
			return phase;
		}
	}

	@Override
	public ChainSpec spec() {
		return SPEC;
	}

	public void followUpFinish(Job job) {
	}
}
