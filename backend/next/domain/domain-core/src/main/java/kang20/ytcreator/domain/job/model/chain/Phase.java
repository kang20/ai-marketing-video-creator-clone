package kang20.ytcreator.domain.job.model.chain;

public enum Phase {
	SYSTEM_PROCESSING,
	AWAITING_USER,
	COMPLETED,
	FAILED;

	public boolean terminal() {
		return this == COMPLETED || this == FAILED;
	}
}
