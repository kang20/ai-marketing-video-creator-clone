package kang20.ytcreator.api.admin.dto;

import kang20.ytcreator.api.support.admin.AdminAuditTarget;
import kang20.ytcreator.domain.admin.model.AdminCreditGrantResult;

public record AdminCreditGrantResponse(String grantId, long balance) implements AdminAuditTarget {

	public static AdminCreditGrantResponse of(AdminCreditGrantResult result) {
		return new AdminCreditGrantResponse(result.grantId(), result.balance());
	}

	@Override
	public String auditTarget() {
		return "grantId=" + grantId;
	}
}
