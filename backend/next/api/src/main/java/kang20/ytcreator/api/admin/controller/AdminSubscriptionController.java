package kang20.ytcreator.api.admin.controller;

import kang20.ytcreator.api.admin.dto.AdminSubscriptionResponse;
import kang20.ytcreator.api.support.admin.AdminFeature;
import kang20.ytcreator.api.support.response.ApiResponse;
import kang20.ytcreator.domain.admin.model.OperatorFeature;
import kang20.ytcreator.domain.admin.service.AdminSubscriptionService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class AdminSubscriptionController {

	private final AdminSubscriptionService adminSubscriptionService;

	@AdminFeature(OperatorFeature.SUBSCRIPTION_VIEW)
	@GetMapping("/api/v1/admin/users/{userId}/subscriptions")
	public ApiResponse<AdminSubscriptionResponse> find(@PathVariable Long userId) {
		return ApiResponse.success(AdminSubscriptionResponse.of(adminSubscriptionService.find(userId)));
	}
}
