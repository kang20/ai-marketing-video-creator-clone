package kang20.ytcreator.domain.job.service;

import kang20.ytcreator.domain.job.model.WorkOrder;

public interface WorkDispatcher {
	void dispatch(String product, WorkOrder order);
}
