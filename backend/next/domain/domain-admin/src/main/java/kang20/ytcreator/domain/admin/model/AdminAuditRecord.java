package kang20.ytcreator.domain.admin.model;

import java.time.LocalDateTime;
import kang20.ytcreator.model.admin.AdminAuditResult;
import lombok.Builder;

@Builder
public record AdminAuditRecord(Long accountId, String feature, String target, String requestPath,
		AdminAuditResult result, int httpStatus, String reason, String clientIp, LocalDateTime requestedAt) {
}
