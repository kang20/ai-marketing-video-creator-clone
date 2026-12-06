package kang20.ytcreator.api.mypage.controller;

import kang20.ytcreator.api.mypage.dto.MypageResponse;
import kang20.ytcreator.api.support.auth.CurrentUser;
import kang20.ytcreator.api.support.response.ApiResponse;
import kang20.ytcreator.domain.auth.service.MyInfoService;
import kang20.ytcreator.domain.entitlement.service.EntitlementQueryService;
import kang20.ytcreator.domain.job.service.JobService;
import kang20.ytcreator.model.auth.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class MypageController {
	private final MyInfoService myInfoService;
	private final JobService jobService;
	private final EntitlementQueryService entitlementQueryService;

	@GetMapping("/api/v1/mypage")
	public ApiResponse<MypageResponse> find(@CurrentUser UserContext user) {
		return ApiResponse.success(MypageResponse.of(
			myInfoService.find(user), jobService.count(user), entitlementQueryService.find(user)));
	}
}
