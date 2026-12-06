package kang20.ytcreator.api.tts.controller;

import kang20.ytcreator.api.support.auth.CurrentUser;
import kang20.ytcreator.api.support.response.ApiResponse;
import kang20.ytcreator.api.tts.dto.TtsConfirmRequest;
import kang20.ytcreator.api.tts.dto.TtsOpenResponse;
import kang20.ytcreator.api.tts.dto.TtsStateResponse;
import kang20.ytcreator.domain.tts.service.TtsService;
import kang20.ytcreator.model.auth.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class TtsController {
	private final TtsService ttsService;

	@PostMapping("/api/v1/jobs/voices")
	public ApiResponse<TtsOpenResponse> open(@CurrentUser UserContext user) {
		return ApiResponse.success(TtsOpenResponse.of(ttsService.open(user)));
	}

	@PostMapping("/api/v1/jobs/voices/{jobId}/confirm")
	public ApiResponse<TtsStateResponse> confirm(@CurrentUser UserContext user, @PathVariable Long jobId,
			@RequestBody(required = false) TtsConfirmRequest request) {
		return ApiResponse.success(TtsStateResponse.of(
			ttsService.confirm(user, jobId, TtsConfirmRequest.burnSubtitleOf(request))));
	}
}
