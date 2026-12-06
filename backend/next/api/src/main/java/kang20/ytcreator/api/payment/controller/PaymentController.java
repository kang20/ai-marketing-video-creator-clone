package kang20.ytcreator.api.payment.controller;

import jakarta.validation.Valid;
import kang20.ytcreator.api.payment.dto.GrantRequest;
import kang20.ytcreator.api.payment.dto.GrantResponse;
import kang20.ytcreator.api.support.auth.CurrentUser;
import kang20.ytcreator.api.support.response.ApiResponse;
import kang20.ytcreator.domain.payment.service.PaymentService;
import kang20.ytcreator.model.auth.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class PaymentController {
	private final PaymentService paymentService;

	@PostMapping("/api/v1/payments/grant")
	public ApiResponse<GrantResponse> grant(@CurrentUser UserContext user, @Valid @RequestBody GrantRequest request) {
		return ApiResponse.success(GrantResponse.of(paymentService.grant(user, request.orderId())));
	}
}
