package kang20.ytcreator.domain.job.model.event;

import static java.util.Objects.requireNonNull;

import java.util.Map;
import kang20.ytcreator.model.job.Notice;

public record JobNotice(Notice key, Map<String, String> variables) {

	public JobNotice {
		requireNonNull(key);
		variables = variables == null ? Map.of() : Map.copyOf(variables);
	}

	public static JobNotice of(Notice key) {
		return new JobNotice(key, Map.of());
	}
}
