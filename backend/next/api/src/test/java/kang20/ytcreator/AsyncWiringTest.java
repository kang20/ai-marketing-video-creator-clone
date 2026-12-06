package kang20.ytcreator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import kang20.ytcreator.domain.alarm.config.AlarmConfig;
import kang20.ytcreator.domain.alarm.model.SendResult;
import kang20.ytcreator.domain.alarm.service.AlarmDispatchService;
import kang20.ytcreator.domain.alarm.service.TossAlarmSender;
import kang20.ytcreator.domain.auth.service.AnonymousKeyService;
import kang20.ytcreator.domain.job.model.event.JobNotice;
import kang20.ytcreator.model.job.Notice;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

class AsyncWiringTest extends ContextTest {

	private static final Long USER = 7L;

	private static final JobNotice NOTICE = JobNotice.of(Notice.SCRIPT_READY);

	private static final int WAIT_MILLIS = 5_000;

	@Autowired
	@Qualifier(AlarmConfig.ALARM_EXECUTOR)
	private ThreadPoolTaskExecutor alarmExecutor;

	@Autowired
	@Qualifier("applicationTaskExecutor")
	private ThreadPoolTaskExecutor applicationTaskExecutor;

	@Autowired
	private AlarmDispatchService alarmDispatchService;

	@MockitoBean
	private AnonymousKeyService anonymousKeyService;

	@MockitoBean
	private TossAlarmSender tossAlarmSender;

	private final CountDownLatch release = new CountDownLatch(1);

	private final CountDownLatch sending = new CountDownLatch(1);

	private final AtomicReference<String> sender = new AtomicReference<>();

	@BeforeEach
	void sendingUntilReleased() {
		when(anonymousKeyService.findAnonymousKey(USER)).thenReturn(Optional.of("anon-key"));
		when(tossAlarmSender.send(anyString(), any())).thenAnswer(invocation -> {
			sender.set(Thread.currentThread().getName());
			sending.countDown();
			release.await(WAIT_MILLIS, TimeUnit.MILLISECONDS);
			return SendResult.accepted("ytc-script-ready");
		});
	}

	@AfterEach
	void releaseSending() {
		release.countDown();
	}

	@Test
	@Verification("alarm-043")
	@DisplayName("알림 발송 실행기는 스레드 4 · 대기열 200 · 이름 alarm- 으로 뜬다")
	void 발송_실행기는_기본값대로_뜬다() {
		assertThat(alarmExecutor)
			.extracting(ThreadPoolTaskExecutor::getCorePoolSize, ThreadPoolTaskExecutor::getMaxPoolSize,
				ThreadPoolTaskExecutor::getQueueCapacity, ThreadPoolTaskExecutor::getThreadNamePrefix)
			.containsExactly(4, 4, 200, "alarm-");
	}

	@Test
	@Verification("alarm-043")
	@DisplayName("알림 발송 실행기는 앱 기본 실행기와 따로 뜬다")
	void 발송_실행기는_앱_기본_실행기와_따로다() {
		assertThat(applicationTaskExecutor).isNotSameAs(alarmExecutor)
			.extracting(ThreadPoolTaskExecutor::getThreadNamePrefix)
			.isNotEqualTo("alarm-");
	}

	@Test
	@Verification("alarm-043")
	@DisplayName("사건을 낸 스레드는 토스 응답을 기다리지 않고 돌아온다")
	void 넘긴_스레드는_발송을_기다리지_않는다() throws InterruptedException {
		alarmDispatchService.dispatch(newJobId(), USER, NOTICE);

		assertThat(sending.await(WAIT_MILLIS, TimeUnit.MILLISECONDS)).isTrue();
	}

	@Test
	@Verification("alarm-043")
	@DisplayName("발송은 사건을 낸 스레드가 아닌 별도 실행기에서 한다")
	void 발송은_별도_실행기에서_한다() throws InterruptedException {
		alarmDispatchService.dispatch(newJobId(), USER, NOTICE);

		assertThat(sending.await(WAIT_MILLIS, TimeUnit.MILLISECONDS)).isTrue();
		assertThat(sender.get()).startsWith("alarm-");
	}

	private static Long newJobId() {
		return System.nanoTime();
	}
}
