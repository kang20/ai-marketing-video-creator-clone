package kang20.ytcreator.domain.job;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import kang20.ytcreator.domain.job.model.Job;
import kang20.ytcreator.domain.job.model.chain.Actor;
import kang20.ytcreator.domain.job.model.chain.ChainSpec;
import kang20.ytcreator.domain.job.model.chain.DeadlineCriteria;
import kang20.ytcreator.domain.job.model.chain.JobState;
import kang20.ytcreator.domain.job.model.chain.NoticeSpec;
import kang20.ytcreator.domain.job.model.chain.Phase;
import kang20.ytcreator.domain.job.model.chain.Transition;
import kang20.ytcreator.domain.job.service.JobChain;
import kang20.ytcreator.model.job.FailureException;
import kang20.ytcreator.model.job.Fault;
import kang20.ytcreator.model.job.Notice;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
public class NoticeChain implements JobChain {

	public static final String PRODUCT = "NOTICE";

	public static final String TITLE = "title";

	public static final Transition DRAFT_DONE =
		Transition.of(NoticeState.OPENED, "초안 완료", Actor.WORKER, NoticeState.DRAFTED)
			.withMilestone("DRAFT_READY")
			.notifying(Notice.SCRIPT_READY, NoticeChain::draftVariables);

	public static final Transition CHECK =
		Transition.of(NoticeState.DRAFTED, "확인", Actor.USER, NoticeState.CHECKED)
			.withMilestone("CHECKED");

	public static final Transition PUBLISH =
		Transition.of(NoticeState.CHECKED, "게시", Actor.USER, NoticeState.PUBLISHED)
			.withMilestone("PUBLISHED")
			.notifying(Notice.VIDEO_READY);

	public static final DeadlineCriteria SYSTEM_DEADLINE =
		new DeadlineCriteria(Duration.ofHours(2), FailureException.PROCESSING_TIMEOUT);

	public static final DeadlineCriteria USER_DEADLINE =
		new DeadlineCriteria(Duration.ofHours(24), FailureException.NO_USER_RESPONSE);

	public static final ChainSpec SPEC = ChainSpec.builder()
		.product(PRODUCT)
		.states(List.of(NoticeState.values()))
		.initialState(NoticeState.OPENED)
		.transitions(List.of(DRAFT_DONE, CHECK, PUBLISH))
		.deadlineCriteria(Map.of(
			NoticeState.OPENED, SYSTEM_DEADLINE,
			NoticeState.DRAFTED, USER_DEADLINE))
		.failureNotices(Map.of(Fault.SERVER_FAULT, NoticeSpec.of(Notice.JOB_FAILED)))
		.build();

	@RequiredArgsConstructor
	public enum NoticeState implements JobState {
		OPENED(Phase.SYSTEM_PROCESSING),
		DRAFTED(Phase.AWAITING_USER),
		CHECKED(Phase.AWAITING_USER),
		PUBLISHED(Phase.COMPLETED),
		CLOSED(Phase.FAILED);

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

	public Map<String, String> draftVariables(Job job) {
		return Map.of(TITLE, "작업 " + job.id());
	}
}
