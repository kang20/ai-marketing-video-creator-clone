package kang20.ytcreator.domain.admin.model;

import java.time.LocalDateTime;
import kang20.ytcreator.model.credit.CreditGrantType;

public record AdminCreditGrant(String orderId, CreditGrantType type, Long adminAccountId, long beforeBalance,
		long afterBalance, LocalDateTime grantedAt) {
}
