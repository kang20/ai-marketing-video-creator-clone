package kang20.ytcreator.domain.job.model.event.metric;

public record WorkCompletionIgnoredMetricEvent(Long jobId, String product, String stage) {
}
