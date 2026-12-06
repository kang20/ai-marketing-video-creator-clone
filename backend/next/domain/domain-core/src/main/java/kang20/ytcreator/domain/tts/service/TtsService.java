package kang20.ytcreator.domain.tts.service;

import kang20.ytcreator.domain.job.model.chain.ArtifactAccess;
import kang20.ytcreator.domain.job.model.chain.JobState;
import kang20.ytcreator.domain.job.service.JobService;
import kang20.ytcreator.domain.job.service.JobTransitionService;
import kang20.ytcreator.domain.job.service.implement.ArtifactStorage;
import kang20.ytcreator.domain.tts.model.BurnSubtitle;
import kang20.ytcreator.domain.tts.model.TtsArtifact;
import kang20.ytcreator.domain.tts.model.TtsOpened;
import kang20.ytcreator.model.auth.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class TtsService {
	private final JobService jobService;
	private final JobTransitionService jobTransitionService;
	private final ArtifactStorage artifactStorage;

	public TtsOpened open(UserContext user) {
		var job = jobService.open(user, TtsChain.PRODUCT);

		var sourcePath = artifactStorage.locationOf(job.id(), TtsArtifact.SOURCE.artifactName());

		return new TtsOpened(job.id(), artifactStorage.signedUrl(sourcePath, ArtifactAccess.WRITE));
	}

	public JobState confirm(UserContext user, Long jobId, BurnSubtitle burnSubtitle) {
		return jobTransitionService.fire(user, jobId, TtsChain.CONFIRMED, burnSubtitle.toWorkOptions()).job().state();
	}
}
