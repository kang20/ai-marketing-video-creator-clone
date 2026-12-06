package kang20.ytcreator.domain.job.service;

import java.util.List;
import kang20.ytcreator.domain.job.model.ArtifactLink;
import kang20.ytcreator.domain.job.model.Job;
import kang20.ytcreator.domain.job.model.JobDetail;
import kang20.ytcreator.domain.job.model.chain.LinkTarget;
import kang20.ytcreator.domain.job.service.implement.ArtifactStorage;
import kang20.ytcreator.domain.job.service.implement.JobChains;
import kang20.ytcreator.domain.job.service.implement.JobReader;
import kang20.ytcreator.domain.job.service.implement.JobWriter;
import kang20.ytcreator.model.auth.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class JobService {
	private final JobChains jobChains;
	private final JobReader jobReader;
	private final JobWriter jobWriter;
	private final ArtifactStorage artifactStorage;

	public Job open(UserContext user, String product) {
		return jobWriter.open(user.userId(), jobChains.of(product));
	}

	public JobDetail detail(UserContext user, Long jobId) {
		Job job = jobReader.owned(user.userId(), jobId);
		List<ArtifactLink> links = jobChains.of(job.product()).spec().linkTargetsOf(job.state()).stream()
			.map(artifact -> link(job, artifact))
			.toList();
		return new JobDetail(job, links);
	}

	public List<Job> list(UserContext user) {
		return jobReader.ownedList(user.userId());
	}

	public long count(UserContext user) {
		return jobReader.ownedCount(user.userId());
	}

	private ArtifactLink link(Job job, LinkTarget artifact) {
		return new ArtifactLink(artifact.name(), artifactStorage.signedUrl(locationOf(job, artifact), artifact.access()));
	}

	private String locationOf(Job job, LinkTarget artifact) {
		return artifactStorage.locationOf(job.id(), artifact.name());
	}
}
