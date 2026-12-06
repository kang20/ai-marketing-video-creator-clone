package kang20.ytcreator.api.support.error;

import kang20.ytcreator.model.error.ErrorType;

public record ErrorMessage(String code, String message, Object data) {

	public static ErrorMessage of(ErrorType errorType) {
		return new ErrorMessage(errorType.getCode(), errorType.getMessage(), null);
	}

	public static ErrorMessage of(ErrorType errorType, Object data) {
		return new ErrorMessage(errorType.getCode(), errorType.getMessage(), data);
	}
}
