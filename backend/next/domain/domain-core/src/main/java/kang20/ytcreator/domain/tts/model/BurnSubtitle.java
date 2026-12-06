package kang20.ytcreator.domain.tts.model;

import java.util.Map;
import kang20.ytcreator.domain.job.model.WorkOptions;

public record BurnSubtitle(boolean burn) {
	public static final String OPTION_KEY = "burnSubtitle";

	public static BurnSubtitle of(Boolean chosen) {
		return new BurnSubtitle(chosen == null || chosen);
	}

	public WorkOptions toWorkOptions() {
		return WorkOptions.of(Map.of(OPTION_KEY, burn));
	}
}
