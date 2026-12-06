package kang20.ytcreator.domain.job.model;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;
import kang20.ytcreator.domain.job.model.chain.JobState;
import kang20.ytcreator.domain.job.model.chain.Phase;
import kang20.ytcreator.model.job.FailureException;

public record Job(
	Long id,
	Long userId,
	String product,
	JobState state,
	LocalDateTime lastTransitionedAt,
	int redispatchCount,
	FailureException failure,
	LocalDateTime createdAt,
	LocalDateTime deadlineAt,
	LocalDateTime stageRequestedAt,
	WorkOptions options
) {

	public Phase phase() {
		return state.phase();
	}

	public boolean idleLongerThan(Duration duration, LocalDateTime now) {
		return Duration.between(lastTransitionedAt, now).compareTo(duration) > 0;
	}

	public Optional<Duration> sinceStageRequested(LocalDateTime now) {
		return Optional.ofNullable(stageRequestedAt).map(requestedAt -> Duration.between(requestedAt, now));
	}

	public Long usageKey() {
		return id;
	}

	public boolean failed() {
		return failure != null;
	}
}
