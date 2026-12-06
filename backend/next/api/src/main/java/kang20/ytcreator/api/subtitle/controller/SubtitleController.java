package kang20.ytcreator.api.subtitle.controller;

import kang20.ytcreator.api.subtitle.dto.SubtitleOpenResponse;
import kang20.ytcreator.api.subtitle.dto.SubtitleStateResponse;
import kang20.ytcreator.api.support.auth.CurrentUser;
import kang20.ytcreator.api.support.response.ApiResponse;
import kang20.ytcreator.domain.subtitle.service.SubtitleService;
import kang20.ytcreator.model.auth.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class SubtitleController {
	private final SubtitleService subtitleService;

	@PostMapping("/api/v1/jobs/subtitles")
	public ApiResponse<SubtitleOpenResponse> open(@CurrentUser UserContext user) {
		return ApiResponse.success(SubtitleOpenResponse.of(subtitleService.open(user)));
	}

	@PostMapping("/api/v1/jobs/subtitles/{jobId}/source")
	public ApiResponse<SubtitleStateResponse> completeUpload(@CurrentUser UserContext user, @PathVariable Long jobId) {
		return ApiResponse.success(SubtitleStateResponse.of(subtitleService.completeUpload(user, jobId)));
	}

	@PostMapping("/api/v1/jobs/subtitles/{jobId}/confirm")
	public ApiResponse<SubtitleStateResponse> confirm(@CurrentUser UserContext user, @PathVariable Long jobId) {
		return ApiResponse.success(SubtitleStateResponse.of(subtitleService.confirm(user, jobId)));
	}
}
