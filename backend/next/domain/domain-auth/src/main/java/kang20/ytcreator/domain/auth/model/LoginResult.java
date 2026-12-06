package kang20.ytcreator.domain.auth.model;

import java.time.LocalDateTime;

public record LoginResult(boolean newUser, LocalDateTime registeredAt, Long userId, String nickname,
		String accessToken, String refreshToken) {

	public static LoginResult of(boolean newUser, AuthUser user, String accessToken, String refreshToken) {
		return new LoginResult(newUser, user.registeredAt(), user.id(), user.nickname(), accessToken, refreshToken);
	}
}
