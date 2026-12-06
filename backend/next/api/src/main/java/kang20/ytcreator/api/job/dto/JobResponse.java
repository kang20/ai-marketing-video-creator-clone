package kang20.ytcreator.api.job.dto;

import java.time.LocalDateTime;
import java.util.List;
import kang20.ytcreator.domain.job.model.ArtifactLink;
import kang20.ytcreator.domain.job.model.Job;
import kang20.ytcreator.domain.job.model.JobDetail;
import kang20.ytcreator.model.job.FailureException;
import kang20.ytcreator.model.job.Fault;

public record JobResponse(
	Long jobId,
	String product,
	String state,
	Failure failure,
	LocalDateTime deadlineAt,
	List<Link> links
) {

	public static JobResponse of(JobDetail detail) {
		Job job = detail.job();
		return new JobResponse(job.id(), job.product(), job.state().name(),
			job.failure() == null ? null : Failure.of(job.failure()),
			job.deadlineAt(),
			detail.links().stream().map(Link::of).toList());
	}

	public record Failure(Fault fault, FailureException exception) {

		static Failure of(FailureException exception) {
			return new Failure(exception.getFault(), exception);
		}
	}

	public record Link(String artifact, String url) {

		static Link of(ArtifactLink link) {
			return new Link(link.artifact(), link.url());
		}
	}
}
