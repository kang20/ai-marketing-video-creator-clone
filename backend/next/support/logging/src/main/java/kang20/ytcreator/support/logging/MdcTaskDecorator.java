package kang20.ytcreator.support.logging;

import java.util.Map;
import org.slf4j.MDC;
import org.springframework.core.task.TaskDecorator;

public class MdcTaskDecorator implements TaskDecorator {

	@Override
	public Runnable decorate(Runnable runnable) {
		Map<String, String> submitted = MDC.getCopyOfContextMap();
		return () -> {
			Map<String, String> restored = MDC.getCopyOfContextMap();
			apply(submitted);
			if (MDC.get(RequestId.MDC_KEY) == null) {
				MDC.put(RequestId.MDC_KEY, RequestId.next());
			}
			try {
				runnable.run();
			} finally {
				apply(restored);
			}
		};
	}

	private static void apply(Map<String, String> context) {
		if (context == null) {
			MDC.clear();
			return;
		}
		MDC.setContextMap(context);
	}
}
