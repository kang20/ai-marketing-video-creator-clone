package kang20.ytcreator.domain.subtitle.service;

import org.springframework.stereotype.Service;

import kang20.ytcreator.domain.job.model.chain.ArtifactAccess;
import kang20.ytcreator.domain.job.model.chain.JobState;
import kang20.ytcreator.domain.job.service.JobService;
import kang20.ytcreator.domain.job.service.JobTransitionService;
import kang20.ytcreator.domain.job.service.implement.ArtifactStorage;
import kang20.ytcreator.domain.subtitle.model.SubtitleArtifact;
import kang20.ytcreator.domain.subtitle.model.SubtitleOpened;
import kang20.ytcreator.model.auth.UserContext;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class SubtitleService {
	private final JobService jobService;
	private final JobTransitionService jobTransitionService;
	private final ArtifactStorage artifactStorage;

	public SubtitleOpened open(UserContext user) {
		var job = jobService.open(user, SubtitleChain.PRODUCT);

		var sourcePath = artifactStorage.locationOf(job.id(), SubtitleArtifact.SOURCE.artifactName());

		var preSignedUrl = artifactStorage.signedUrl(sourcePath, ArtifactAccess.WRITE);

		return new SubtitleOpened(job.id(), preSignedUrl);
	}

	public JobState completeUpload(UserContext user, Long jobId) {
		return jobTransitionService.fire(user, jobId, SubtitleChain.UPLOADED).job().state();
	}

	public JobState confirm(UserContext user, Long jobId) {
		return jobTransitionService.fire(user, jobId, SubtitleChain.CONFIRMED).job().state();
	}
}
