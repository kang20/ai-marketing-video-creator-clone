package kang20.ytcreator.api.auth.dto;

import kang20.ytcreator.domain.auth.model.TokenPair;

public record TokenResponse(String accessToken, String refreshToken) {

	public static TokenResponse of(TokenPair pair) {
		return new TokenResponse(pair.accessToken(), pair.refreshToken());
	}
}
