package kang20.ytcreator.api.payment.dto;

import jakarta.validation.constraints.NotBlank;

public record GrantRequest(@NotBlank String orderId) {
}
