package kang20.ytcreator.domain.job.model;

public enum DispatchKind {
	FIRST("first"),
	RETRY("retry");

	private final String label;

	DispatchKind(String label) {
		this.label = label;
	}

	public String label() {
		return label;
	}
}
