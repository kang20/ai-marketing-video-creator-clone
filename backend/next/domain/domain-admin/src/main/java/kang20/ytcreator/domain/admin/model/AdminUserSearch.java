package kang20.ytcreator.domain.admin.model;

import org.springframework.util.StringUtils;

public record AdminUserSearch(Long userId, String nickname) {

	public boolean isByUserId() {
		return userId != null && !StringUtils.hasText(nickname);
	}

	public boolean isByNickname() {
		return userId == null && StringUtils.hasText(nickname);
	}
}
