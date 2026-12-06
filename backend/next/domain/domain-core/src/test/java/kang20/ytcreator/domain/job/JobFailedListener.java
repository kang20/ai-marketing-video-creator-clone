package kang20.ytcreator.domain.job;

import kang20.ytcreator.domain.job.model.event.JobFailed;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class JobFailedListener {

	@EventListener
	public void on(JobFailed failed) {
	}
}
