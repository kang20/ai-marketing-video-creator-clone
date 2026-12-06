package kang20.ytcreator.support.monitoring.job;

import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public enum WorkQueue {
	WORK("work"),
	DONE("done");

	private final String label;

	public String label() {
		return label;
	}
}
