package kang20.ytcreator.api.admin.controller;

import jakarta.validation.Valid;
import kang20.ytcreator.api.admin.dto.AdminCreditGrantRequest;
import kang20.ytcreator.api.admin.dto.AdminCreditGrantResponse;
import kang20.ytcreator.api.admin.dto.AdminCreditResponse;
import kang20.ytcreator.api.support.admin.AdminFeature;
import kang20.ytcreator.api.support.admin.CurrentAdmin;
import kang20.ytcreator.api.support.response.ApiResponse;
import kang20.ytcreator.domain.admin.model.AdminAccount;
import kang20.ytcreator.domain.admin.model.OperatorFeature;
import kang20.ytcreator.domain.admin.service.AdminCreditService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class AdminCreditController {

	private final AdminCreditService adminCreditService;

	@AdminFeature(OperatorFeature.CREDIT_VIEW)
	@GetMapping("/api/v1/admin/users/{userId}/credits")
	public ApiResponse<AdminCreditResponse> find(@PathVariable Long userId) {
		return ApiResponse.success(AdminCreditResponse.of(adminCreditService.find(userId)));
	}

	@AdminFeature(OperatorFeature.CREDIT_GRANT)
	@PostMapping("/api/v1/admin/users/{userId}/credits")
	public ApiResponse<AdminCreditGrantResponse> grant(@CurrentAdmin AdminAccount admin, @PathVariable Long userId,
			@Valid @RequestBody AdminCreditGrantRequest request) {
		return ApiResponse.success(AdminCreditGrantResponse.of(adminCreditService.grant(admin, userId, request.count())));
	}
}
