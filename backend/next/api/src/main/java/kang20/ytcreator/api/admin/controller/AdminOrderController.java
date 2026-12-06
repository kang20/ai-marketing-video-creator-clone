package kang20.ytcreator.api.admin.controller;

import kang20.ytcreator.api.admin.dto.AdminOrderResponse;
import kang20.ytcreator.api.support.admin.AdminFeature;
import kang20.ytcreator.api.support.response.ApiResponse;
import kang20.ytcreator.domain.admin.model.OperatorFeature;
import kang20.ytcreator.domain.admin.service.AdminOrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class AdminOrderController {

	private final AdminOrderService adminOrderService;

	@AdminFeature(OperatorFeature.ORDER_VIEW)
	@GetMapping("/api/v1/admin/users/{userId}/orders")
	public ApiResponse<AdminOrderResponse> findAll(@PathVariable Long userId) {
		return ApiResponse.success(AdminOrderResponse.of(adminOrderService.findAll(userId)));
	}
}
