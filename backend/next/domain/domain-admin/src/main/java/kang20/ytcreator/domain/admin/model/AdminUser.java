package kang20.ytcreator.domain.admin.model;

import java.time.LocalDateTime;

public record AdminUser(Long userId, String nickname, LocalDateTime registeredAt, LocalDateTime lastAccessedAt) {
}
