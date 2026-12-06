package kang20.ytcreator.domain.auth.model;

public record ExchangeResult(Outcome outcome, String anonymousKey, Long retryAfterSeconds) {

	public enum Outcome {
		EXCHANGED,
		INVALID_CODE,
		UNAVAILABLE
	}

	public static ExchangeResult exchanged(String anonymousKey) {
		return new ExchangeResult(Outcome.EXCHANGED, anonymousKey, null);
	}

	public static ExchangeResult invalidCode() {
		return new ExchangeResult(Outcome.INVALID_CODE, null, null);
	}

	public static ExchangeResult unavailable() {
		return new ExchangeResult(Outcome.UNAVAILABLE, null, null);
	}

	public static ExchangeResult rateLimited(Long retryAfterSeconds) {
		return new ExchangeResult(Outcome.UNAVAILABLE, null, retryAfterSeconds);
	}
}
