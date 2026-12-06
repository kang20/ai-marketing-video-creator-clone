package kang20.ytcreator.api.tts.dto;

import kang20.ytcreator.domain.tts.model.BurnSubtitle;

public record TtsConfirmRequest(Boolean burnSubtitle) {

	public static BurnSubtitle burnSubtitleOf(TtsConfirmRequest request) {
		return BurnSubtitle.of(request == null ? null : request.burnSubtitle());
	}
}
