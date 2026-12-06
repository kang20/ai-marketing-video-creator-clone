package kang20.ytcreator.domain.subscription.model;

import java.time.LocalDateTime;

public record SubscriptionWebhook(
	String eventType,
	LocalDateTime occurredAt,
	String orderId,
	String changeReason,
	Snapshot previous,
	Snapshot current
) {

	public static final String REGISTRATION_VERIFICATION = "callback.registration_verification";

	public record Snapshot(String status, LocalDateTime expiresAt, Boolean autoRenew) {
	}

	public boolean isRegistrationVerification() {
		return REGISTRATION_VERIFICATION.equals(eventType);
	}

	public String previousStatus() {
		return previous == null ? null : previous.status();
	}
}
