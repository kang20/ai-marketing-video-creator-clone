package kang20.ytcreator.api.admin.dto;

import kang20.ytcreator.api.support.admin.AdminReasonedRequest;

public record AdminReasonRequest(String reason) implements AdminReasonedRequest {
}
