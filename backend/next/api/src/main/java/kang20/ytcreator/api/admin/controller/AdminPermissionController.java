package kang20.ytcreator.api.admin.controller;

import jakarta.validation.Valid;
import kang20.ytcreator.api.admin.dto.AdminPermissionChangeRequest;
import kang20.ytcreator.api.support.admin.AdminFeature;
import kang20.ytcreator.domain.admin.model.MasterFeature;
import kang20.ytcreator.domain.admin.service.AdminPermissionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class AdminPermissionController {

	private final AdminPermissionService adminPermissionService;

	@AdminFeature(MasterFeature.PERMISSION_CHANGE)
	@PutMapping("/api/v1/admin/accounts/{accountId}/permissions/{feature}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void change(@PathVariable Long accountId, @PathVariable String feature,
			@Valid @RequestBody AdminPermissionChangeRequest request) {
		adminPermissionService.change(accountId, feature, request.enabled());
	}
}
