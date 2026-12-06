package kang20.ytcreator.api.entitlement.controller;

import kang20.ytcreator.api.entitlement.dto.EntitlementResponse;
import kang20.ytcreator.api.support.auth.CurrentUser;
import kang20.ytcreator.api.support.response.ApiResponse;
import kang20.ytcreator.domain.entitlement.service.EntitlementQueryService;
import kang20.ytcreator.model.auth.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class EntitlementController {
	private final EntitlementQueryService entitlementQueryService;

	@GetMapping("/api/v1/entitlements")
	public ApiResponse<EntitlementResponse> find(@CurrentUser UserContext user) {
		return ApiResponse.success(EntitlementResponse.of(entitlementQueryService.find(user)));
	}
}
