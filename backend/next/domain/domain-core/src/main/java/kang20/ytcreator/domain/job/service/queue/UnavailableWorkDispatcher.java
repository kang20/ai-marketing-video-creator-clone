package kang20.ytcreator.domain.job.service.queue;

import kang20.ytcreator.domain.job.model.WorkOrder;
import kang20.ytcreator.domain.job.service.WorkDispatcher;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = WorkQueueConfig.ENABLED, havingValue = "false", matchIfMissing = true)
public class UnavailableWorkDispatcher implements WorkDispatcher {
	@Override
	public void dispatch(String product, WorkOrder order) {
		throw new UnsupportedOperationException("워커 큐가 꺼져 있다 — 작업을 넘길 곳이 없다");
	}
}
