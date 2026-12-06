package kang20.ytcreator.storage.db.subscription;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Embeddable
@Getter
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SubscriptionSnapshot {

	public static final int STATUS_LENGTH = 40;

	@Column(name = "status", length = STATUS_LENGTH, updatable = false)
	private String status;

	@Column(name = "expires_at", updatable = false)
	private LocalDateTime expiresAt;

	@Column(name = "auto_renew", updatable = false)
	private Boolean autoRenew;
}
