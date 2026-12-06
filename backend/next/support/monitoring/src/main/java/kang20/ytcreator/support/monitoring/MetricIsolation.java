package kang20.ytcreator.support.monitoring;

import lombok.extern.slf4j.Slf4j;

@Slf4j
public final class MetricIsolation {

	private MetricIsolation() {
	}

	public static void record(String metric, Runnable recording) {
		try {
			recording.run();
		} catch (RuntimeException e) {
			log.warn("[metrics] 지표를 남기지 못했다 — 처리는 계속한다. metric={}", metric, e);
		}
	}
}
