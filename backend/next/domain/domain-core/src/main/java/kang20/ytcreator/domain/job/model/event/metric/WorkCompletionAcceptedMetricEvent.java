package kang20.ytcreator.domain.job.model.event.metric;

import java.time.Duration;

public record WorkCompletionAcceptedMetricEvent(Long jobId, String product, String stage, Duration stageElapsed) {
}
