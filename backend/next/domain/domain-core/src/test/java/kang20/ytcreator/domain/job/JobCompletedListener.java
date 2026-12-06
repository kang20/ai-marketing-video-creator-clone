package kang20.ytcreator.domain.job;

import kang20.ytcreator.domain.job.model.event.JobCompleted;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class JobCompletedListener {

	@EventListener
	public void on(JobCompleted completed) {
	}
}
