package kang20.ytcreator.domain.job.model.event;

import kang20.ytcreator.domain.job.model.Job;

public record JobCompleted(Long jobId, Long userId, String product, String milestone, JobNotice notice) {

	public static JobCompleted of(Job job, String milestone, JobNotice notice) {
		return new JobCompleted(job.id(), job.userId(), job.product(), milestone, notice);
	}
}
