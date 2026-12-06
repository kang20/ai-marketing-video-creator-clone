package kang20.ytcreator.api.subscription.controller;

import jakarta.validation.Valid;
import kang20.ytcreator.api.subscription.dto.SubscriptionRecheckRequest;
import kang20.ytcreator.api.subscription.dto.SubscriptionWebhookRequest;
import kang20.ytcreator.api.support.auth.CurrentUser;
import kang20.ytcreator.domain.subscription.service.SubscriptionStatusService;
import kang20.ytcreator.model.auth.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class SubscriptionController {
	private final SubscriptionStatusService subscriptionStatusService;

	@PostMapping("/api/v1/webhooks/toss/subscription")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void receiveWebhook(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
			@RequestBody SubscriptionWebhookRequest request) {
		subscriptionStatusService.handleWebhook(authorization, request.toSubscriptionWebhook());
	}

	@PostMapping("/api/v1/subscriptions/recheck")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void recheck(@CurrentUser UserContext user, @Valid @RequestBody SubscriptionRecheckRequest request) {
		subscriptionStatusService.recheck(user, request.toSubscriptionRecheck());
	}
}
