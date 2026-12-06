package kang20.ytcreator.domain.admin.model;

import java.time.LocalDateTime;
import kang20.ytcreator.model.entitlement.UsageState;

public record AdminCreditUsage(Long usageKey, UsageState state, LocalDateTime reservedAt) {
}
