package kang20.ytcreator.domain.subtitle.service;

import static kang20.ytcreator.domain.subtitle.model.SubtitleState.COMPLETED_SCRIPT;
import static kang20.ytcreator.domain.subtitle.model.SubtitleState.COMPLETED_SUBTITLE;
import static kang20.ytcreator.domain.subtitle.model.SubtitleState.CREATED;
import static kang20.ytcreator.domain.subtitle.model.SubtitleState.REQUEST_SCRIPT;
import static kang20.ytcreator.domain.subtitle.model.SubtitleState.REQUEST_SUBTITLE;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import kang20.ytcreator.domain.job.model.Job;
import kang20.ytcreator.domain.job.model.chain.Actor;
import kang20.ytcreator.domain.job.model.chain.ChainSpec;
import kang20.ytcreator.domain.job.model.chain.DeadlineCriteria;
import kang20.ytcreator.domain.job.model.chain.NoticeSpec;
import kang20.ytcreator.domain.job.model.chain.RedispatchCriteria;
import kang20.ytcreator.domain.job.model.chain.Transition;
import kang20.ytcreator.domain.job.service.JobChain;
import kang20.ytcreator.domain.job.service.implement.ArtifactStorage;
import kang20.ytcreator.domain.subtitle.model.CompletionMilestone;
import kang20.ytcreator.domain.subtitle.model.SubtitleArtifact;
import kang20.ytcreator.domain.subtitle.model.SubtitleState;
import kang20.ytcreator.domain.subtitle.model.SubtitleWorkerStage;
import kang20.ytcreator.model.job.FailureException;
import kang20.ytcreator.model.job.Fault;
import kang20.ytcreator.model.job.Notice;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class SubtitleChain implements JobChain {

	public static final String PRODUCT = "SUBTITLE";

	public static final Transition UPLOADED =
		Transition.of(CREATED, "업로드 완료", Actor.USER, REQUEST_SCRIPT)
			.guardedBy(SubtitleChain::sourceStored);

	public static final Transition SCRIPT_DONE =
		Transition.of(REQUEST_SCRIPT, "대본 워커 완료", Actor.WORKER, COMPLETED_SCRIPT)
			.guardedBy(SubtitleChain::scriptStored)
			.completesStage(SubtitleWorkerStage.SCRIPT)
			.withMilestone(CompletionMilestone.SCRIPT_READY.name())
			.notifying(Notice.SCRIPT_READY);

	public static final Transition CONFIRMED =
		Transition.of(COMPLETED_SCRIPT, "확정", Actor.USER, REQUEST_SUBTITLE);

	public static final Transition SUBTITLE_DONE =
		Transition.of(REQUEST_SUBTITLE, "자막 워커 완료", Actor.WORKER, COMPLETED_SUBTITLE)
			.guardedBy(SubtitleChain::subtitleAndVideoStored)
			.completesStage(SubtitleWorkerStage.SUBTITLE)
			.withMilestone(CompletionMilestone.SUBTITLE_READY.name())
			.notifying(Notice.VIDEO_READY);

	public static final RedispatchCriteria REDISPATCH = new RedispatchCriteria(Duration.ofMinutes(30), 3);

	public static final DeadlineCriteria SYSTEM_DEADLINE =
		new DeadlineCriteria(Duration.ofHours(24), FailureException.PROCESSING_TIMEOUT);

	public static final DeadlineCriteria USER_DEADLINE =
		new DeadlineCriteria(Duration.ofHours(24), FailureException.NO_USER_RESPONSE);

	public static final ChainSpec SPEC = ChainSpec.builder()
		.product(PRODUCT)
		.states(List.of(SubtitleState.values()))
		.initialState(CREATED)
		.transitions(List.of(UPLOADED, SCRIPT_DONE, CONFIRMED, SUBTITLE_DONE))
		.redispatchCriteria(Map.of(
			REQUEST_SCRIPT, REDISPATCH,
			REQUEST_SUBTITLE, REDISPATCH))
		.deadlineCriteria(Map.of(
			CREATED, USER_DEADLINE,
			REQUEST_SCRIPT, SYSTEM_DEADLINE,
			COMPLETED_SCRIPT, USER_DEADLINE,
			REQUEST_SUBTITLE, SYSTEM_DEADLINE))
		.linkTargets(Map.of(
			CREATED, List.of(SubtitleArtifact.SOURCE.writable()),
			COMPLETED_SCRIPT, List.of(SubtitleArtifact.SCRIPT.editable()),
			COMPLETED_SUBTITLE, List.of(SubtitleArtifact.SUBTITLE.readable(), SubtitleArtifact.VIDEO.readable())))
		.failureNotices(Map.of(Fault.SERVER_FAULT, NoticeSpec.of(Notice.JOB_FAILED)))
		.build();

	private final ArtifactStorage artifactStorage;

	@Override
	public ChainSpec spec() {
		return SPEC;
	}

	private boolean sourceStored(Job job) {
		return stored(job, SubtitleArtifact.SOURCE);
	}

	private boolean scriptStored(Job job) {
		return stored(job, SubtitleArtifact.SCRIPT);
	}

	private boolean subtitleAndVideoStored(Job job) {
		return stored(job, SubtitleArtifact.SUBTITLE) && stored(job, SubtitleArtifact.VIDEO);
	}

	private boolean stored(Job job, SubtitleArtifact artifact) {
		return artifactStorage.exists(artifactStorage.locationOf(job.id(), artifact.artifactName()));
	}
}
