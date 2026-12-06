package kang20.ytcreator.api.auth.dto;

import jakarta.validation.constraints.NotBlank;

public record CodeLoginRequest(@NotBlank String code) {
}
