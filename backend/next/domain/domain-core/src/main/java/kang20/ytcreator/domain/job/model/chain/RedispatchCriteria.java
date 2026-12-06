package kang20.ytcreator.domain.job.model.chain;

import static java.util.Objects.requireNonNull;

import java.time.Duration;

public record RedispatchCriteria(Duration stallTime, int limit) {

	public RedispatchCriteria {
		requireNonNull(stallTime);
		if (!stallTime.isPositive()) {
			throw new IllegalArgumentException("멈춤 시간은 0 보다 길어야 한다");
		}
		if (limit < 1) {
			throw new IllegalArgumentException("재요청 한도는 1 이상이다");
		}
	}
}
