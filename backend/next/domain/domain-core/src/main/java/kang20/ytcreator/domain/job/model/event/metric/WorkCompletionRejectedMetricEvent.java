package kang20.ytcreator.domain.job.model.event.metric;

public record WorkCompletionRejectedMetricEvent(Long jobId, String product, String stage) {
}
