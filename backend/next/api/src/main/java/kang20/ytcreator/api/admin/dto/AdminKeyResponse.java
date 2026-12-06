package kang20.ytcreator.api.admin.dto;

import kang20.ytcreator.api.support.admin.AdminAuditTarget;
import kang20.ytcreator.domain.admin.model.AdminKeyIssueResult;

public record AdminKeyResponse(Long accountId, String key) implements AdminAuditTarget {

	public static AdminKeyResponse of(AdminKeyIssueResult result) {
		return new AdminKeyResponse(result.accountId(), result.key());
	}

	@Override
	public String auditTarget() {
		return "accountId=" + accountId;
	}

	@Override
	public String toString() {
		return "AdminKeyResponse[accountId=" + accountId + "]";
	}
}
