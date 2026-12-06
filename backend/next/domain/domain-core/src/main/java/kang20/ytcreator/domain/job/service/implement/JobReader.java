package kang20.ytcreator.domain.job.service.implement;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import kang20.ytcreator.domain.job.model.Job;
import kang20.ytcreator.domain.job.model.chain.JobState;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.storage.db.job.JobRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class JobReader {
	private final JobRepository jobRepository;
	private final JobChains jobChains;

	public Job find(Long jobId) {
		return jobRepository.findById(jobId)
			.map(jobChains::toJob)
			.orElseThrow(() -> new CoreException(ErrorType.JOB_NOT_FOUND));
	}

	public Job owned(Long userId, Long jobId) {
		return jobRepository.findByIdAndUserId(jobId, userId)
			.map(jobChains::toJob)
			.orElseThrow(() -> new CoreException(ErrorType.JOB_NOT_FOUND));
	}

	public List<Job> ownedList(Long userId) {
		return jobRepository.findByUserIdOrderByIdDesc(userId).stream()
			.map(jobChains::toJob)
			.toList();
	}

	public long ownedCount(Long userId) {
		return jobRepository.countByUserId(userId);
	}

	public List<Job> idleLongerThan(String product, JobState state, Duration duration, LocalDateTime now) {
		return jobRepository
			.findByProductAndStateAndLastTransitionedAtBefore(product, state.name(), now.minus(duration)).stream()
			.map(jobChains::toJob)
			.toList();
	}

	public List<Job> enteredBetween(String product, JobState state, LocalDateTime from, LocalDateTime to) {
		return jobRepository
			.findByProductAndStateAndLastTransitionedAtBetween(product, state.name(), from, to).stream()
			.map(jobChains::toJob)
			.toList();
	}
}
