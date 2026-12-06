package kang20.ytcreator.model.error;

import lombok.Getter;
@Getter
public class CoreException extends RuntimeException {

	private final transient ErrorType errorType;
	private final transient Object data;

	public CoreException(ErrorType errorType) {
		this(errorType, null);
	}

	public CoreException(ErrorType errorType, Object data) {
		super(errorType.getMessage());
		this.errorType = errorType;
		this.data = data;
	}
}
