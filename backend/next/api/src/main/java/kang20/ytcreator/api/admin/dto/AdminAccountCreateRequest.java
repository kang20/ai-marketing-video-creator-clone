package kang20.ytcreator.api.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import kang20.ytcreator.api.support.admin.AdminReasonedRequest;
import kang20.ytcreator.domain.admin.model.AdminAccountCreation;
import kang20.ytcreator.model.admin.AdminGrade;

public record AdminAccountCreateRequest(
		@NotBlank @Size(max = 50) String name,
		@NotNull AdminGrade grade,
		String reason) implements AdminReasonedRequest {

	@Override
	public String auditDetail() {
		return "grade=" + grade;
	}

	public AdminAccountCreation toAdminAccountCreation() {
		return new AdminAccountCreation(name, grade);
	}
}
