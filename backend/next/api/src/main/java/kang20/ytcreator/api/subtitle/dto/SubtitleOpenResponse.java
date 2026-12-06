package kang20.ytcreator.api.subtitle.dto;

import kang20.ytcreator.domain.subtitle.model.SubtitleOpened;

public record SubtitleOpenResponse(Long jobId, String uploadUrl) {

	public static SubtitleOpenResponse of(SubtitleOpened opened) {
		return new SubtitleOpenResponse(opened.jobId(), opened.uploadUrl());
	}
}
