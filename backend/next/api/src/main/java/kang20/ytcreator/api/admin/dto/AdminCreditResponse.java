package kang20.ytcreator.api.admin.dto;

import java.time.LocalDateTime;
import java.util.List;
import kang20.ytcreator.domain.admin.model.AdminCreditGrant;
import kang20.ytcreator.domain.admin.model.AdminCreditStatus;
import kang20.ytcreator.domain.admin.model.AdminCreditUsage;
import kang20.ytcreator.model.credit.CreditGrantType;
import kang20.ytcreator.model.entitlement.UsageState;

public record AdminCreditResponse(long balance, List<Grant> grants, List<Usage> usages) {

	public static AdminCreditResponse of(AdminCreditStatus status) {
		return new AdminCreditResponse(status.balance(),
			status.grants().stream().map(Grant::of).toList(),
			status.usages().stream().map(Usage::of).toList());
	}

	public record Grant(String orderId, CreditGrantType type, Long adminAccountId, long beforeBalance,
			long afterBalance, LocalDateTime grantedAt) {

		static Grant of(AdminCreditGrant grant) {
			return new Grant(grant.orderId(), grant.type(), grant.adminAccountId(), grant.beforeBalance(),
				grant.afterBalance(), grant.grantedAt());
		}
	}

	public record Usage(Long usageKey, UsageState state, LocalDateTime reservedAt) {

		static Usage of(AdminCreditUsage usage) {
			return new Usage(usage.usageKey(), usage.state(), usage.reservedAt());
		}
	}
}
