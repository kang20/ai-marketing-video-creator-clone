package kang20.ytcreator.api.admin.dto;

import java.time.LocalDateTime;
import kang20.ytcreator.api.support.admin.AdminAuditTarget;
import kang20.ytcreator.domain.admin.model.AdminUser;

public record AdminUserResponse(Long userId, String nickname, LocalDateTime registeredAt,
		LocalDateTime lastAccessedAt) implements AdminAuditTarget {

	public static AdminUserResponse of(AdminUser user) {
		return new AdminUserResponse(user.userId(), user.nickname(), user.registeredAt(), user.lastAccessedAt());
	}

	@Override
	public String auditTarget() {
		return "userId=" + userId;
	}
}
