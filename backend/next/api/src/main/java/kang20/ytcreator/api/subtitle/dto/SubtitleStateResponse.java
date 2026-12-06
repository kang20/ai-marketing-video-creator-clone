package kang20.ytcreator.api.subtitle.dto;

import kang20.ytcreator.domain.job.model.chain.JobState;

public record SubtitleStateResponse(String state) {

	public static SubtitleStateResponse of(JobState state) {
		return new SubtitleStateResponse(state.name());
	}
}
