package kang20.ytcreator.support.logging;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

class MdcTaskDecoratorTest {

	private final MdcTaskDecorator decorator = new MdcTaskDecorator();

	@AfterEach
	void 정리() {
		MDC.clear();
	}

	@Test
	@DisplayName("다른 스레드로 넘어가도 낸 쪽의 requestId 를 그대로 쓴다")
	void 스레드를_넘어도_같은_번호다() throws Exception {
		MDC.put(RequestId.MDC_KEY, "abc12345");

		String onWorker = requestIdSeenOnWorkerThread();

		assertThat(onWorker).isEqualTo("abc12345");
	}

	@Test
	@DisplayName("물려받을 번호가 없으면(스케줄러) 새로 하나 만든다")
	void 물려받을_번호가_없으면_새로_만든다() throws Exception {
		String onWorker = requestIdSeenOnWorkerThread();

		assertThat(onWorker).matches("[0-9a-f]{8}");
	}

	@Test
	@DisplayName("일이 끝나면 그 스레드의 원래 컨텍스트로 되돌린다 — 풀 스레드는 재사용된다")
	void 끝나면_되돌린다() {
		MDC.put(RequestId.MDC_KEY, "caller00");

		decorator.decorate(() -> MDC.put(RequestId.MDC_KEY, "worker00")).run();

		assertThat(MDC.get(RequestId.MDC_KEY)).isEqualTo("caller00");
	}

	@Test
	@DisplayName("비어 있던 스레드는 다시 비운다 — 남기면 다음 일이 남의 번호를 단다")
	void 비어_있던_스레드는_다시_비운다() {
		Runnable noop = () -> {
		};

		decorator.decorate(noop).run();

		assertThat(MDC.getCopyOfContextMap()).isNullOrEmpty();
	}

	private String requestIdSeenOnWorkerThread() throws Exception {
		AtomicReference<String> onWorker = new AtomicReference<>();
		Runnable decorated = decorator.decorate(() -> onWorker.set(MDC.get(RequestId.MDC_KEY)));
		ExecutorService pool = Executors.newSingleThreadExecutor();
		pool.submit(decorated).get();
		pool.shutdown();
		return onWorker.get();
	}
}
