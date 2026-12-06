package kang20.ytcreator.domain.subtitle.model;

import kang20.ytcreator.domain.job.model.chain.JobState;
import kang20.ytcreator.domain.job.model.chain.Phase;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public enum SubtitleState implements JobState {
	CREATED(Phase.AWAITING_USER),
	REQUEST_SCRIPT(Phase.SYSTEM_PROCESSING),
	COMPLETED_SCRIPT(Phase.AWAITING_USER),
	REQUEST_SUBTITLE(Phase.SYSTEM_PROCESSING),
	COMPLETED_SUBTITLE(Phase.COMPLETED),
	FAILURE(Phase.FAILED);

	private final Phase phase;

	@Override
	public Phase phase() {
		return phase;
	}
}
