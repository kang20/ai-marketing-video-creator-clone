package kang20.ytcreator.api.auth.controller;

import kang20.ytcreator.api.auth.dto.CodeLoginRequest;
import kang20.ytcreator.api.auth.dto.LoginResponse;
import kang20.ytcreator.api.auth.dto.MyInfoResponse;
import kang20.ytcreator.api.auth.dto.RefreshRequest;
import kang20.ytcreator.api.auth.dto.TokenResponse;
import jakarta.validation.Valid;
import kang20.ytcreator.domain.auth.service.AuthService;
import kang20.ytcreator.domain.auth.service.MyInfoService;
import kang20.ytcreator.api.support.auth.CurrentUser;
import kang20.ytcreator.model.auth.UserContext;
import kang20.ytcreator.model.auth.AnonymousKeyFormat;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.api.support.response.ApiResponse;
import lombok.RequiredArgsConstructor;

import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class AuthController {
	public static final String ANONYMOUS_KEY_HEADER = "X-Anonymous-Key";

	private final AuthService authService;
	private final MyInfoService myInfoService;

	@PostMapping("/api/v1/auth/login")
	public ApiResponse<LoginResponse> login(
			@RequestHeader(name = ANONYMOUS_KEY_HEADER, required = false) String anonymousKey) {
		if (!StringUtils.hasText(anonymousKey)) {
			throw new CoreException(ErrorType.UNAUTHORIZED);
		}
		if (!AnonymousKeyFormat.isValid(anonymousKey)) {
			throw new CoreException(ErrorType.INVALID_TOKEN);
		}
		return ApiResponse.success(LoginResponse.of(authService.loginByAnonymousKey(anonymousKey)));
	}

	@PostMapping("/api/v2/auth/login")
	public ApiResponse<LoginResponse> loginByCode(@Valid @RequestBody CodeLoginRequest request) {
		return ApiResponse.success(LoginResponse.of(authService.loginByCode(request.code())));
	}

	@PostMapping("/api/v1/auth/refresh")
	public ApiResponse<TokenResponse> refresh(@Valid @RequestBody RefreshRequest request) {
		return ApiResponse
			.success(
				TokenResponse.of(authService.refresh(request.refreshToken())));
	}

	@GetMapping("/api/v1/users/me")
	public ApiResponse<MyInfoResponse> findMe(@CurrentUser UserContext user) {
		return ApiResponse.success(MyInfoResponse.of(myInfoService.find(user)));
	}
}
