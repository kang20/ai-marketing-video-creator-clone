package kang20.ytcreator.domain.job.model;

public record TransitionResult(boolean advanced, Job job) {

	public static TransitionResult advanced(Job job) {
		return new TransitionResult(true, job);
	}

	public static TransitionResult unchanged(Job job) {
		return new TransitionResult(false, job);
	}
}
