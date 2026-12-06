package kang20.ytcreator.domain.job.model.chain;

import static java.util.Objects.requireNonNull;

import java.time.Duration;
import kang20.ytcreator.model.job.FailureException;

public record DeadlineCriteria(Duration deadline, FailureException failure) {

	public DeadlineCriteria {
		requireNonNull(deadline);
		requireNonNull(failure);
		if (!deadline.isPositive()) {
			throw new IllegalArgumentException("마감 시간은 0 보다 길어야 한다");
		}
	}
}
