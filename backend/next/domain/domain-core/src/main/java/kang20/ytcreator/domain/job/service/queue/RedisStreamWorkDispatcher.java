package kang20.ytcreator.domain.job.service.queue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import kang20.ytcreator.domain.job.model.WorkOrder;
import kang20.ytcreator.domain.job.service.WorkDispatcher;
import kang20.ytcreator.storage.redis.RedisStreamClient;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = WorkQueueConfig.ENABLED, havingValue = "true")
public class RedisStreamWorkDispatcher implements WorkDispatcher {
	static final String FIELD_JOB_ID = "jobId";
	static final String FIELD_STAGE = "stage";
	static final String FIELD_INPUT_KEYS = "inputKeys";
	static final String FIELD_OUTPUT_KEYS = "outputKeys";
	static final String FIELD_OPTIONS = "options";
	static final String KEY_SEPARATOR = ",";

	private final RedisStreamClient streamClient;
	private final WorkStreams workStreams;

	@Override
	public void dispatch(String product, WorkOrder order) {
		Map<String, String> fields = new HashMap<>(Map.of(
			FIELD_JOB_ID, String.valueOf(order.jobId()),
			FIELD_STAGE, order.stage().name(),
			FIELD_INPUT_KEYS, join(order.inputs()),
			FIELD_OUTPUT_KEYS, join(order.outputs())));
		if (order.options() != null) {
			fields.put(FIELD_OPTIONS, order.options().json());
		}
		streamClient.add(workStreams.workOf(product), fields, workStreams.workMaxLength());
	}

	private static String join(List<String> locations) {
		return String.join(KEY_SEPARATOR, locations);
	}
}
