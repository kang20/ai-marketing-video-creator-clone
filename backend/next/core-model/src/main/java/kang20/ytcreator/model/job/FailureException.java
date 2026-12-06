package kang20.ytcreator.model.job;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum FailureException {
	PROCESSING_TIMEOUT(Fault.SERVER_FAULT),
	REDISPATCH_EXHAUSTED(Fault.SERVER_FAULT),
	WORK_FAILED(Fault.SERVER_FAULT),
	NO_USER_RESPONSE(Fault.ABANDONED);

	private final Fault fault;
}
