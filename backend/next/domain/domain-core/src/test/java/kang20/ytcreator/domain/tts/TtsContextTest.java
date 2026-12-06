package kang20.ytcreator.domain.tts;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;

import java.time.Duration;
import java.util.List;
import kang20.ytcreator.domain.job.JobContextTest;
import kang20.ytcreator.domain.job.JobFixture;
import kang20.ytcreator.domain.job.model.WorkOptions;
import kang20.ytcreator.domain.job.model.WorkOrder;
import kang20.ytcreator.domain.tts.model.TtsArtifact;
import kang20.ytcreator.domain.tts.model.TtsState;
import kang20.ytcreator.domain.tts.model.TtsWorkerStage;
import kang20.ytcreator.model.auth.UserContext;
import kang20.ytcreator.storage.db.job.JobEntity;
import org.junit.jupiter.api.BeforeEach;

public abstract class TtsContextTest extends JobContextTest {

	protected static final Duration JUST_NOW = Duration.ofMinutes(1);

	protected static final WorkOptions BURN = new WorkOptions("{\"burnSubtitle\":true}");

	protected static final WorkOptions NO_BURN = new WorkOptions("{\"burnSubtitle\":false}");

	protected UserContext owner;

	@BeforeEach
	void prepareTts() {
		owner = JobFixture.newUser();
		doReturn(false).when(artifactStorage).exists(anyString());
	}

	protected JobEntity ttsJob(TtsState state) {
		return TtsFixture.job(jobRepository, owner, state, JUST_NOW);
	}

	protected JobEntity ttsJob(TtsState state, Duration idle) {
		return TtsFixture.job(jobRepository, owner, state, idle);
	}

	protected void stored(Long jobId, TtsArtifact... artifacts) {
		for (TtsArtifact artifact : artifacts) {
			doReturn(true).when(artifactStorage).exists(location(jobId, artifact));
		}
	}

	protected String location(Long jobId, TtsArtifact artifact) {
		return "jobs/" + jobId + "/" + artifact.artifactName();
	}

	protected JobEntity reload(Long jobId) {
		return jobRepository.findById(jobId).orElseThrow();
	}

	protected WorkOrder voiceOrder(Long jobId, WorkOptions options) {
		TtsWorkerStage stage = TtsWorkerStage.VOICE;
		return new WorkOrder(jobId, stage, locations(jobId, stage.inputs()), locations(jobId, stage.outputs()), options);
	}

	private List<String> locations(Long jobId, List<String> artifacts) {
		return artifacts.stream().map(artifact -> "jobs/" + jobId + "/" + artifact).toList();
	}
}
