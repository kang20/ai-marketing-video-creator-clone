package kang20.ytcreator.domain.auth.model;

import java.time.LocalDateTime;

public record AuthUser(Long id, String anonymousKey, String nickname, LocalDateTime registeredAt) {
}
