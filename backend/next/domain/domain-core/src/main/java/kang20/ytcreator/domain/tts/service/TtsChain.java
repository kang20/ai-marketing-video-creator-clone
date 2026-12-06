package kang20.ytcreator.domain.tts.service;

import static kang20.ytcreator.domain.tts.model.TtsState.COMPLETED_SCRIPT;
import static kang20.ytcreator.domain.tts.model.TtsState.COMPLETED_VOICE;
import static kang20.ytcreator.domain.tts.model.TtsState.NEW_VOICE;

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
import kang20.ytcreator.domain.tts.model.CompletionMilestone;
import kang20.ytcreator.domain.tts.model.TtsArtifact;
import kang20.ytcreator.domain.tts.model.TtsState;
import kang20.ytcreator.domain.tts.model.TtsWorkerStage;
import kang20.ytcreator.model.job.FailureException;
import kang20.ytcreator.model.job.Fault;
import kang20.ytcreator.model.job.Notice;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class TtsChain implements JobChain {

	public static final String PRODUCT = "VOICE";

	public static final Transition CONFIRMED =
		Transition.of(NEW_VOICE, "확정", Actor.USER, COMPLETED_SCRIPT)
			.guardedBy(TtsChain::sourceAndScriptStored);

	public static final Transition VOICE_DONE =
		Transition.of(COMPLETED_SCRIPT, "목소리 워커 완료", Actor.WORKER, COMPLETED_VOICE)
			.guardedBy(TtsChain::subtitleAndVideoStored)
			.completesStage(TtsWorkerStage.VOICE)
			.withMilestone(CompletionMilestone.COMPLETED_VOICE.name())
			.notifying(Notice.VIDEO_READY);

	public static final RedispatchCriteria REDISPATCH = new RedispatchCriteria(Duration.ofMinutes(30), 3);

	public static final DeadlineCriteria SYSTEM_DEADLINE =
		new DeadlineCriteria(Duration.ofHours(24), FailureException.PROCESSING_TIMEOUT);

	public static final DeadlineCriteria USER_DEADLINE =
		new DeadlineCriteria(Duration.ofHours(24), FailureException.NO_USER_RESPONSE);

	public static final ChainSpec SPEC = ChainSpec.builder()
		.product(PRODUCT)
		.states(List.of(TtsState.values()))
		.initialState(NEW_VOICE)
		.transitions(List.of(CONFIRMED, VOICE_DONE))
		.redispatchCriteria(Map.of(COMPLETED_SCRIPT, REDISPATCH))
		.deadlineCriteria(Map.of(
			NEW_VOICE, USER_DEADLINE,
			COMPLETED_SCRIPT, SYSTEM_DEADLINE))
		.linkTargets(Map.of(
			NEW_VOICE, List.of(TtsArtifact.SOURCE.writable(), TtsArtifact.SCRIPT.editable()),
			COMPLETED_VOICE, List.of(TtsArtifact.SUBTITLE.readable(), TtsArtifact.VIDEO.readable())))
		.failureNotices(Map.of(Fault.SERVER_FAULT, NoticeSpec.of(Notice.JOB_FAILED)))
		.build();

	private final ArtifactStorage artifactStorage;

	@Override
	public ChainSpec spec() {
		return SPEC;
	}

	private boolean sourceAndScriptStored(Job job) {
		return stored(job, TtsArtifact.SOURCE) && stored(job, TtsArtifact.SCRIPT);
	}

	private boolean subtitleAndVideoStored(Job job) {
		return stored(job, TtsArtifact.SUBTITLE) && stored(job, TtsArtifact.VIDEO);
	}

	private boolean stored(Job job, TtsArtifact artifact) {
		return artifactStorage.exists(artifactStorage.locationOf(job.id(), artifact.artifactName()));
	}
}
