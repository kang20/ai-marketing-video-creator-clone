package kang20.ytcreator.domain.job.model;

import java.util.List;

public record JobDetail(Job job, List<ArtifactLink> links) {

	public JobDetail {
		links = List.copyOf(links);
	}
}
