package kang20.ytcreator.domain.job.model;

import kang20.ytcreator.domain.job.model.event.JobNotice;

public record NoticedJob(Long jobId, Long userId, String product, JobNotice notice) {

	public static NoticedJob of(Job job, JobNotice notice) {
		return new NoticedJob(job.id(), job.userId(), job.product(), notice);
	}
}
