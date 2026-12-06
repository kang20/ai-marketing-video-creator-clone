package kang20.ytcreator.domain.subtitle;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;

import java.time.Duration;
import java.util.List;
import kang20.ytcreator.domain.job.JobContextTest;
import kang20.ytcreator.domain.job.JobFixture;
import kang20.ytcreator.domain.job.model.WorkOrder;
import kang20.ytcreator.domain.subtitle.model.SubtitleArtifact;
import kang20.ytcreator.domain.subtitle.model.SubtitleState;
import kang20.ytcreator.domain.subtitle.model.SubtitleWorkerStage;
import kang20.ytcreator.model.auth.UserContext;
import kang20.ytcreator.model.job.FailureException;
import kang20.ytcreator.storage.db.job.JobEntity;
import org.junit.jupiter.api.BeforeEach;

public abstract class SubtitleContextTest extends JobContextTest {

	protected static final Duration JUST_NOW = Duration.ofMinutes(1);

	protected UserContext owner;

	@BeforeEach
	void prepareSubtitle() {
		owner = JobFixture.newUser();
		doReturn(false).when(artifactStorage).exists(anyString());
	}

	protected JobEntity subtitleJob(SubtitleState state) {
		return SubtitleFixture.job(jobRepository, owner, state, JUST_NOW);
	}

	protected JobEntity subtitleJob(SubtitleState state, Duration idle) {
		return SubtitleFixture.job(jobRepository, owner, state, idle);
	}

	protected JobEntity failedSubtitleJob(FailureException failure) {
		return SubtitleFixture.failed(jobRepository, owner, failure, JUST_NOW);
	}

	protected void stored(Long jobId, SubtitleArtifact... artifacts) {
		for (SubtitleArtifact artifact : artifacts) {
			doReturn(true).when(artifactStorage).exists(location(jobId, artifact));
		}
	}

	protected String location(Long jobId, SubtitleArtifact artifact) {
		return "jobs/" + jobId + "/" + artifact.artifactName();
	}

	protected JobEntity reload(Long jobId) {
		return jobRepository.findById(jobId).orElseThrow();
	}

	protected WorkOrder order(Long jobId, SubtitleWorkerStage stage) {
		return new WorkOrder(jobId, stage, locations(jobId, stage.inputs()), locations(jobId, stage.outputs()), null);
	}

	private List<String> locations(Long jobId, List<String> artifacts) {
		return artifacts.stream().map(artifact -> "jobs/" + jobId + "/" + artifact).toList();
	}
}
