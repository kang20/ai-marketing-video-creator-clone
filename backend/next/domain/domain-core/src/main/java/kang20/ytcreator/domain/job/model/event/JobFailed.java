package kang20.ytcreator.domain.job.model.event;

import kang20.ytcreator.domain.job.model.Job;
import kang20.ytcreator.model.job.FailureException;
import kang20.ytcreator.model.job.Fault;

public sealed interface JobFailed {

	Long jobId();

	Long userId();

	String product();

	FailureException failure();

	JobNotice notice();

	static JobFailed of(Job job, JobNotice notice) {
		FailureException failure = job.failure();
		if (failure.getFault() == Fault.ABANDONED) {
			return new Abandoned(job.id(), job.userId(), job.product(), failure, notice);
		}
		return new ServerFault(job.id(), job.userId(), job.product(), failure, notice);
	}

	record ServerFault(Long jobId, Long userId, String product, FailureException failure, JobNotice notice)
		implements JobFailed {
	}

	record Abandoned(Long jobId, Long userId, String product, FailureException failure, JobNotice notice)
		implements JobFailed {
	}
}
