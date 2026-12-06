package kang20.ytcreator.api.admin.controller;

import jakarta.validation.Valid;
import kang20.ytcreator.api.admin.dto.AdminReasonRequest;
import kang20.ytcreator.api.admin.dto.AdminUserResponse;
import kang20.ytcreator.api.support.admin.AdminFeature;
import kang20.ytcreator.api.support.response.ApiResponse;
import kang20.ytcreator.domain.admin.model.AdminUserSearch;
import kang20.ytcreator.domain.admin.model.MasterFeature;
import kang20.ytcreator.domain.admin.model.OperatorFeature;
import kang20.ytcreator.domain.admin.service.AdminUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class AdminUserController {

	private final AdminUserService adminUserService;

	@AdminFeature(OperatorFeature.USER_VIEW)
	@GetMapping("/api/v1/admin/users")
	public ApiResponse<AdminUserResponse> find(@RequestParam(required = false) Long userId,
			@RequestParam(required = false) String nickname) {
		return ApiResponse.success(AdminUserResponse.of(adminUserService.find(new AdminUserSearch(userId, nickname))));
	}

	@AdminFeature(MasterFeature.USER_FORCE_RELOGIN)
	@PostMapping("/api/v1/admin/users/{userId}/force-relogin")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void forceRelogin(@PathVariable Long userId, @Valid @RequestBody AdminReasonRequest request) {
		adminUserService.forceRelogin(userId);
	}
}
