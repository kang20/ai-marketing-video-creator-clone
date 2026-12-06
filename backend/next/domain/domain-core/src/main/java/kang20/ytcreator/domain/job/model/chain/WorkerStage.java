package kang20.ytcreator.domain.job.model.chain;

import java.util.List;

public interface WorkerStage {
	String name();

	List<String> inputs();

	List<String> outputs();
}
