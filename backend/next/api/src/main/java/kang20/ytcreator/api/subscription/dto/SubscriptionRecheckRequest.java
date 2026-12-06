package kang20.ytcreator.api.subscription.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;
import kang20.ytcreator.domain.subscription.model.SubscriptionRecheck;

public record SubscriptionRecheckRequest(
	@NotBlank String orderId,
	@NotBlank String status,
	LocalDateTime expiresAt,
	@NotNull Boolean autoRenew
) {

	public SubscriptionRecheck toSubscriptionRecheck() {
		return new SubscriptionRecheck(orderId, status, expiresAt, autoRenew);
	}
}
