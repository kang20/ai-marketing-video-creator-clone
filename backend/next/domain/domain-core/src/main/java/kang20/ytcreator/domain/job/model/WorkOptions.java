package kang20.ytcreator.domain.job.model;

import static java.util.Objects.requireNonNull;

import java.util.Map;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

public record WorkOptions(String json) {
	private static final JsonMapper MAPPER = JsonMapper.shared();

	public WorkOptions {
		requireNonNull(json);
		if (!isObject(json)) {
			throw new IllegalArgumentException("작업 옵션은 JSON 객체다");
		}
	}

	public static WorkOptions of(Map<String, ?> values) {
		return new WorkOptions(MAPPER.writeValueAsString(requireNonNull(values)));
	}

	private static boolean isObject(String json) {
		try {
			return MAPPER.readTree(json).isObject();
		} catch (JacksonException e) {
			return false;
		}
	}
}
