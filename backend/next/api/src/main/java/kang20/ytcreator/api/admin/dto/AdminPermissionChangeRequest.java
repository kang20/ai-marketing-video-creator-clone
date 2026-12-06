package kang20.ytcreator.api.admin.dto;

import jakarta.validation.constraints.NotNull;
import kang20.ytcreator.api.support.admin.AdminReasonedRequest;

public record AdminPermissionChangeRequest(
		@NotNull Boolean enabled,
		String reason) implements AdminReasonedRequest {

	@Override
	public String auditDetail() {
		return "enabled=" + enabled;
	}
}
