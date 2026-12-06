package kang20.ytcreator.api.admin.dto;

import jakarta.validation.constraints.NotNull;
import kang20.ytcreator.api.support.admin.AdminReasonedRequest;
import kang20.ytcreator.model.admin.AdminGrade;

public record AdminGradeChangeRequest(
		@NotNull AdminGrade grade,
		String reason) implements AdminReasonedRequest {

	@Override
	public String auditDetail() {
		return "grade=" + grade;
	}
}
