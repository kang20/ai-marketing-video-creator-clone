package kang20.ytcreator.domain.admin.model;

public record AdminAccess(AdminAccessDecision decision, AdminAccount account) {

	public static AdminAccess granted(AdminAccount account) {
		return new AdminAccess(AdminAccessDecision.GRANTED, account);
	}

	public static AdminAccess unauthenticated() {
		return new AdminAccess(AdminAccessDecision.UNAUTHENTICATED, null);
	}

	public static AdminAccess blocked() {
		return new AdminAccess(AdminAccessDecision.BLOCKED, null);
	}

	public boolean isGranted() {
		return decision == AdminAccessDecision.GRANTED;
	}
}
