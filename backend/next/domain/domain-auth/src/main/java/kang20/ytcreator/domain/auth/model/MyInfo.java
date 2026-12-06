package kang20.ytcreator.domain.auth.model;

import java.time.LocalDateTime;

public record MyInfo(String nickname, LocalDateTime registeredAt) {
}
