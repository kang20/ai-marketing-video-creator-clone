package kang20.ytcreator.domain.auth.model;

import java.time.LocalDateTime;

public record RefreshToken(Long id, Long userId, String tokenHash, LocalDateTime expiresAt, LocalDateTime revokedAt) {

	public boolean isRevoked() {
		return revokedAt != null;
	}

	public boolean isExpired(LocalDateTime now) {
		return !expiresAt.isAfter(now);
	}
}
