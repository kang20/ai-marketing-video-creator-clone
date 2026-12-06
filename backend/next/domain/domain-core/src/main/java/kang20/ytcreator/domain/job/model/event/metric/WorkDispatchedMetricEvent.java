package kang20.ytcreator.domain.job.model.event.metric;

import kang20.ytcreator.domain.job.model.DispatchKind;


public record WorkDispatchedMetricEvent(Long jobId, String product, String stage, DispatchKind kind) {
}
