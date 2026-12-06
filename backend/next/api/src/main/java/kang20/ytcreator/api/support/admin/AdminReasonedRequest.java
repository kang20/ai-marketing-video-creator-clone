package kang20.ytcreator.api.support.admin;

public interface AdminReasonedRequest {

	String reason();

	default String auditDetail() {
		return null;
	}
}
