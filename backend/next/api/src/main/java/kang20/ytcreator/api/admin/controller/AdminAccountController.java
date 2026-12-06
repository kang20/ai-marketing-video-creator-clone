package kang20.ytcreator.api.admin.controller;

import jakarta.validation.Valid;
import kang20.ytcreator.api.admin.dto.AdminAccountCreateRequest;
import kang20.ytcreator.api.admin.dto.AdminGradeChangeRequest;
import kang20.ytcreator.api.admin.dto.AdminKeyResponse;
import kang20.ytcreator.api.admin.dto.AdminReasonRequest;
import kang20.ytcreator.api.support.admin.AdminFeature;
import kang20.ytcreator.api.support.response.ApiResponse;
import kang20.ytcreator.domain.admin.model.MasterFeature;
import kang20.ytcreator.domain.admin.service.AdminAccountService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class AdminAccountController {

	private final AdminAccountService adminAccountService;

	@AdminFeature(MasterFeature.ACCOUNT_CREATE)
	@PostMapping("/api/v1/admin/accounts")
	public ApiResponse<AdminKeyResponse> create(@Valid @RequestBody AdminAccountCreateRequest request) {
		return ApiResponse.success(AdminKeyResponse.of(adminAccountService.create(request.toAdminAccountCreation())));
	}

	@AdminFeature(MasterFeature.ACCOUNT_KEY_REISSUE)
	@PostMapping("/api/v1/admin/accounts/{accountId}/key")
	public ApiResponse<AdminKeyResponse> reissueKey(@PathVariable Long accountId,
			@Valid @RequestBody AdminReasonRequest request) {
		return ApiResponse.success(AdminKeyResponse.of(adminAccountService.reissueKey(accountId)));
	}

	@AdminFeature(MasterFeature.ACCOUNT_REVOKE)
	@PostMapping("/api/v1/admin/accounts/{accountId}/revoke")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void revoke(@PathVariable Long accountId, @Valid @RequestBody AdminReasonRequest request) {
		adminAccountService.revoke(accountId);
	}

	@AdminFeature(MasterFeature.ACCOUNT_GRADE_CHANGE)
	@PutMapping("/api/v1/admin/accounts/{accountId}/grade")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void changeGrade(@PathVariable Long accountId, @Valid @RequestBody AdminGradeChangeRequest request) {
		adminAccountService.changeGrade(accountId, request.grade());
	}
}
