package kang20.ytcreator.api.tts.dto;

import kang20.ytcreator.domain.tts.model.TtsOpened;

public record TtsOpenResponse(Long jobId, String uploadUrl) {

	public static TtsOpenResponse of(TtsOpened opened) {
		return new TtsOpenResponse(opened.jobId(), opened.uploadUrl());
	}
}
