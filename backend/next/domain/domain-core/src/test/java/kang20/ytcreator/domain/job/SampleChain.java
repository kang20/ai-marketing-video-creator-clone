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
import kang20.ytcreator.domain.job.model.chain.RedispatchCriteria;
import kang20.ytcreator.domain.job.model.chain.Transition;
import kang20.ytcreator.domain.job.model.chain.WorkerStage;
import kang20.ytcreator.domain.job.service.JobChain;
import kang20.ytcreator.model.job.FailureException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
public class SampleChain implements JobChain {

	public static final String PRODUCT = "SAMPLE";

	public static final Transition START =
		Transition.of(SampleState.RECEIVED, "접수 확인", Actor.USER, SampleState.WORKING);

	public static final Transition WORK_DONE =
		Transition.of(SampleState.WORKING, "워커 완료", Actor.WORKER, SampleState.REVIEW)
			.guardedBy(SampleChain::outputReady)
			.completesStage(SampleStage.WORK)
			.accompaniedBy(SampleChain::accompanyWorkDone)
			.followedBy(SampleChain::followUpWorkDone)
			.withMilestone("REVIEW_READY");

	public static final Transition APPROVE =
		Transition.of(SampleState.REVIEW, "승인", Actor.USER, SampleState.DONE).withMilestone("DONE");

	@RequiredArgsConstructor
	public enum SampleStage implements WorkerStage {
		WORK(List.of("source"), List.of("result"));

		private final List<String> inputs;

		private final List<String> outputs;

		@Override
		public List<String> inputs() {
			return inputs;
		}

		@Override
		public List<String> outputs() {
			return outputs;
		}
	}

	public static final RedispatchCriteria WORKING_REDISPATCH = new RedispatchCriteria(Duration.ofMinutes(30), 2);

	public static final DeadlineCriteria SYSTEM_DEADLINE =
		new DeadlineCriteria(Duration.ofHours(2), FailureException.PROCESSING_TIMEOUT);

	public static final DeadlineCriteria REVIEW_DEADLINE =
		new DeadlineCriteria(Duration.ofHours(24), FailureException.NO_USER_RESPONSE);

	public static final ChainSpec SPEC = ChainSpec.builder()
		.product(PRODUCT)
		.states(List.of(SampleState.values()))
		.initialState(SampleState.RECEIVED)
		.transitions(List.of(START, WORK_DONE, APPROVE))
		.redispatchCriteria(Map.of(SampleState.WORKING, WORKING_REDISPATCH))
		.deadlineCriteria(Map.of(
			SampleState.RECEIVED, SYSTEM_DEADLINE,
			SampleState.WORKING, SYSTEM_DEADLINE,
			SampleState.REVIEW, REVIEW_DEADLINE))
		.linkTargets(Map.of(
			SampleState.REVIEW, List.of(LinkTarget.writable("draft")),
			SampleState.DONE, List.of(LinkTarget.readable("result"), LinkTarget.readable("source"))))
		.build();

	@RequiredArgsConstructor
	public enum SampleState implements JobState {
		RECEIVED(Phase.SYSTEM_PROCESSING),
		WORKING(Phase.SYSTEM_PROCESSING),
		REVIEW(Phase.AWAITING_USER),
		DONE(Phase.COMPLETED),
		FAILED(Phase.FAILED);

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

	public boolean outputReady(Job job) {
		return true;
	}

	public void accompanyWorkDone(Job job) {
	}

	public void followUpWorkDone(Job job) {
	}
}
