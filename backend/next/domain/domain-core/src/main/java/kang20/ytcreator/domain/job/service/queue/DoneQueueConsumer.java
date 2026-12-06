package kang20.ytcreator.domain.job.service.queue;

import java.util.Map;
import kang20.ytcreator.domain.job.model.chain.ChainSpec;
import kang20.ytcreator.domain.job.model.chain.JobState;
import kang20.ytcreator.domain.job.model.event.metric.DoneMessageDiscardedMetricEvent;
import kang20.ytcreator.domain.job.service.WorkResultService;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.storage.redis.RedisStreamHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;

@Slf4j
@RequiredArgsConstructor
public class DoneQueueConsumer implements RedisStreamHandler {
	static final String FIELD_JOB_ID = "jobId";
	static final String FIELD_STAGE = "stage";
	static final String FIELD_RESULT = "result";
	static final String FIELD_REASON = "reason";
	static final String RESULT_DONE = "done";
	static final String RESULT_FAILED = "failed";
	private static final int REASON_LOG_LIMIT = 64;

	private final ChainSpec spec;
	private final WorkResultService workResultService;
	private final ApplicationEventPublisher eventPublisher;

	@Override
	public void handle(String messageId, Map<String, String> fields) {
		String product = spec.product();
		try {
			Long jobId = Long.parseLong(required(fields, FIELD_JOB_ID));
			String stage = stageOf(required(fields, FIELD_STAGE));
			String result = fields.getOrDefault(FIELD_RESULT, RESULT_DONE);
			switch (result) {
				case RESULT_DONE -> completed(product, jobId, stage);
				case RESULT_FAILED -> failed(product, jobId, stage, fields.get(FIELD_REASON));
				default -> throw new IllegalArgumentException(FIELD_RESULT + " 는 done · failed 중 하나");
			}
		} catch (CoreException rejected) {
			log.warn("[job] 완료 통지 거절 — 재요청이 회수한다. product={}, id={}, code={}",
				product, messageId, rejected.getErrorType().getCode());
		} catch (IllegalArgumentException malformed) {
			eventPublisher.publishEvent(new DoneMessageDiscardedMetricEvent(product));
			log.warn("[job] 형식이 어긋난 완료 통지 — 버린다. product={}, id={}, fields={}", product, messageId, fields.keySet());
		} catch (RuntimeException e) {
			log.error("[job] 완료 통지 처리 실패 — 재요청이 회수한다. product={}, id={}", product, messageId, e);
		}
	}

	private void completed(String product, Long jobId, String stage) {
		JobState state = workResultService.done(product, jobId, stage);
		log.info("[job] 완료 통지 반영 — product={}, jobId={}, stage={}, state={}", product, jobId, stage, state.name());
	}

	private void failed(String product, Long jobId, String stage, String reason) {
		boolean failed = workResultService.failed(product, jobId, stage);
		if (failed) {
			log.warn("[job] 실패 통지 반영 — 작업을 실패시키고 이용을 반환했다. product={}, jobId={}, stage={}, reason={}",
				product, jobId, stage, reasonOf(reason));
			return;
		}
		log.info("[job] 실패 통지 무시 — 그 단계의 요청 상태가 아니다. product={}, jobId={}, stage={}, reason={}",
			product, jobId, stage, reasonOf(reason));
	}

	private static String reasonOf(String reason) {
		if (reason == null) {
			return "-";
		}
		String safe = reason.replaceAll("[^A-Za-z0-9_.-]", "_");
		return safe.length() > REASON_LOG_LIMIT ? safe.substring(0, REASON_LOG_LIMIT) : safe;
	}

	private String stageOf(String stage) {
		if (spec.completionTransitionOf(stage).isEmpty()) {
			throw new IllegalArgumentException(stage + " 는 없는 워커 단계");
		}
		return stage;
	}

	private static String required(Map<String, String> fields, String name) {
		String value = fields.get(name);
		if (value == null) {
			throw new IllegalArgumentException(name + " 없음");
		}
		return value;
	}
}
