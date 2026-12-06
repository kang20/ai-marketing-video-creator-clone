package kang20.ytcreator.api.auth.dto;

import java.time.LocalDateTime;

import kang20.ytcreator.domain.auth.model.LoginResult;

public record LoginResponse(boolean newUser, LocalDateTime registeredAt, String nickname, TokenResponse auth) {

	public static LoginResponse of(LoginResult result) {
		return new LoginResponse(result.newUser(), result.registeredAt(), result.nickname(),
			new TokenResponse(result.accessToken(), result.refreshToken()));
	}
}
