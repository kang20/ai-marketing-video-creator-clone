package kang20.ytcreator.api.admin.dto;

import jakarta.validation.constraints.NotNull;
import kang20.ytcreator.api.support.admin.AdminReasonedRequest;

public record AdminCreditGrantRequest(
		@NotNull Integer count,
		String reason) implements AdminReasonedRequest {

	@Override
	public String auditDetail() {
		return "count=" + count;
	}
}
