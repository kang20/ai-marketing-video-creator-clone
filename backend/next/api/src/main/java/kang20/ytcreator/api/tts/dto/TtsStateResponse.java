package kang20.ytcreator.api.tts.dto;

import kang20.ytcreator.domain.job.model.chain.JobState;

public record TtsStateResponse(String state) {

	public static TtsStateResponse of(JobState state) {
		return new TtsStateResponse(state.name());
	}
}
