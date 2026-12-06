package kang20.ytcreator.domain.alarm.model;

import static java.util.Objects.requireNonNull;

public record AlarmSubject(String value) {

	public AlarmSubject {
		requireNonNull(value, "알림 대상이 없다");
		if (value.isBlank()) {
			throw new IllegalArgumentException("알림 대상이 비었다");
		}
	}

	public static AlarmSubject of(Long jobId) {
		return new AlarmSubject(String.valueOf(requireNonNull(jobId, "작업 번호가 없다")));
	}
}
