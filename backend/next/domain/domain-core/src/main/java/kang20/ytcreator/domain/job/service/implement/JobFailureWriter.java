package kang20.ytcreator.domain.job.service.implement;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import kang20.ytcreator.domain.job.model.Job;
import kang20.ytcreator.domain.job.model.chain.DeadlineCriteria;
import kang20.ytcreator.domain.job.model.chain.JobState;
import kang20.ytcreator.domain.job.model.chain.RedispatchCriteria;
import kang20.ytcreator.domain.job.service.EntitlementUsagePort;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.model.job.FailureException;
import kang20.ytcreator.model.job.Fault;
import kang20.ytcreator.storage.db.job.JobEntity;
import kang20.ytcreator.storage.db.job.JobRepository;
import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class JobFailureWriter {
	private final JobRepository jobRepository;
	private final JobChains jobChains;
	private final EntitlementUsagePort entitlementUsagePort;

	@Transactional
	public Optional<Job> redispatch(Long jobId, JobState state, RedispatchCriteria criteria) {
		JobEntity entity = findEntity(jobId);
		LocalDateTime now = LocalDateTime.now();
		Job job = jobChains.toJob(entity);
		if (!job.state().equals(state) || !job.idleLongerThan(criteria.stallTime(), now)) {
			return Optional.empty();
		}
		if (job.redispatchCount() >= criteria.limit()) {
			return Optional.of(fail(entity, FailureException.REDISPATCH_EXHAUSTED, now));
		}

		entity.redispatch(now);
		return Optional.of(jobChains.toJob(entity));
	}

	@Transactional
	public Optional<Job> close(Long jobId, JobState state, DeadlineCriteria criteria) {
		var jobEntity = findEntity(jobId);
		var now = LocalDateTime.now();

		Job job = jobChains.toJob(jobEntity);

		if (!job.state().equals(state) || !job.idleLongerThan(criteria.deadline(), now)) {
			return Optional.empty();
		}

		return Optional.of(fail(jobEntity, criteria.failure(), now));
	}

	@Transactional
	public Optional<Job> failWork(Long jobId, JobState requestState) {
		JobEntity entity = findEntity(jobId);
		if (!jobChains.toJob(entity).state().equals(requestState)) {
			return Optional.empty();
		}
		return Optional.of(fail(entity, FailureException.WORK_FAILED, LocalDateTime.now()));
	}

	private Job fail(JobEntity entity, FailureException failure, LocalDateTime now) {
		var chain = jobChains.of(entity.getProduct());
		entity.fail(chain.spec().failureState().name(), failure, now);

		Long usageKey = entity.getId();
		if (failure.getFault() == Fault.ABANDONED) {
			entitlementUsagePort.confirm(usageKey);
		} else {
			entitlementUsagePort.release(usageKey);
		}
		return jobChains.toJob(entity);
	}

	private JobEntity findEntity(Long jobId) {
		return jobRepository.findWithLockById(jobId)
			.orElseThrow(() -> new CoreException(ErrorType.JOB_NOT_FOUND));
	}
}
