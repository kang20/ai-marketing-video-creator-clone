package kang20.ytcreator.api.job.dto;

import java.time.LocalDateTime;
import java.util.List;
import kang20.ytcreator.domain.job.model.Job;

public record JobListResponse(List<Item> jobs) {

	public static JobListResponse of(List<Job> jobs) {
		return new JobListResponse(jobs.stream().map(Item::of).toList());
	}

	public record Item(Long jobId, String product, String state, LocalDateTime createdAt, LocalDateTime deadlineAt) {

		static Item of(Job job) {
			return new Item(job.id(), job.product(), job.state().name(), job.createdAt(), job.deadlineAt());
		}
	}
}
