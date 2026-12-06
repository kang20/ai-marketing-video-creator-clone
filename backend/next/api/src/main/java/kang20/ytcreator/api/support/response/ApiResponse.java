package kang20.ytcreator.api.support.response;

import kang20.ytcreator.api.support.error.ErrorMessage;
import kang20.ytcreator.model.error.ErrorType;

public record ApiResponse<T>(ResultType result, T data, ErrorMessage error) {

	public static ApiResponse<Void> success() {
		return new ApiResponse<>(ResultType.SUCCESS, null, null);
	}

	public static <S> ApiResponse<S> success(S data) {
		return new ApiResponse<>(ResultType.SUCCESS, data, null);
	}

	public static <S> ApiResponse<S> error(ErrorType errorType) {
		return new ApiResponse<>(ResultType.ERROR, null, ErrorMessage.of(errorType));
	}

	public static <S> ApiResponse<S> error(ErrorType errorType, Object errorData) {
		return new ApiResponse<>(ResultType.ERROR, null, ErrorMessage.of(errorType, errorData));
	}
}
