package kang20.ytcreator.domain.alarm.service;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.Map;
import kang20.ytcreator.domain.alarm.AlarmFixture;
import kang20.ytcreator.domain.job.model.event.JobCompleted;
import kang20.ytcreator.domain.job.model.event.JobFailed;
import kang20.ytcreator.domain.job.model.event.JobNotice;
import kang20.ytcreator.model.job.FailureException;
import kang20.ytcreator.model.job.Notice;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.task.TaskRejectedException;

class AlarmEventListenerTest {

	private static final Long JOB = 4242L;

	private static final Long USER = 7L;

	private static final String PRODUCT = "SUBTITLE";

	private final AlarmDispatchService alarmDispatchService = mock();

	private final AlarmEventListener listener = new AlarmEventListener(alarmDispatchService);

	@Test
	@Verification("alarm-033")
	@DisplayName("알림이 실린 완료 사건은 실린 알림 키와 템플릿 변수 그대로 발송으로 넘긴다")
	void 완료_사건의_알림을_넘긴다() {
		JobNotice notice = new JobNotice(Notice.SCRIPT_READY, Map.of("title", "여행 브이로그"));

		listener.on(new JobCompleted(JOB, USER, PRODUCT, "SCRIPT_READY", notice));

		verify(alarmDispatchService).dispatch(JOB, USER, notice);
	}

	@Test
	@Verification("alarm-034")
	@DisplayName("알림이 실린 실패 사건은 실린 알림 키 그대로 발송으로 넘긴다")
	void 실패_사건의_알림을_넘긴다() {
		listener.on(
			new JobFailed.ServerFault(JOB, USER, PRODUCT, FailureException.WORK_FAILED, AlarmFixture.JOB_FAILED));

		verify(alarmDispatchService).dispatch(JOB, USER, AlarmFixture.JOB_FAILED);
	}

	@Test
	@Verification("alarm-035")
	@DisplayName("알림이 없는 완료 사건은 보내지도 이력을 남기지도 않는다")
	void 알림이_없는_완료_사건은_넘기지_않는다() {
		listener.on(new JobCompleted(JOB, USER, PRODUCT, "CHECKED", null));

		verifyNoInteractions(alarmDispatchService);
	}

	@Test
	@Verification("alarm-035")
	@DisplayName("알림이 없는 실패 사건은 보내지도 이력을 남기지도 않는다")
	void 알림이_없는_실패_사건은_넘기지_않는다() {
		listener.on(new JobFailed.Abandoned(JOB, USER, PRODUCT, FailureException.NO_USER_RESPONSE, null));

		verifyNoInteractions(alarmDispatchService);
	}

	@Test
	@Verification("alarm-019")
	@DisplayName("발송이 터져도 밖으로 던지지 않는다 — 던지면 작업 처리가 되돌아간다")
	void 발송이_터져도_던지지_않는다() {
		doThrow(new IllegalStateException("발송 장애"))
			.when(alarmDispatchService).dispatch(JOB, USER, AlarmFixture.SCRIPT_READY);

		ThrowingCallable on = () -> listener.on(
			new JobCompleted(JOB, USER, PRODUCT, "SCRIPT_READY", AlarmFixture.SCRIPT_READY));

		assertThatCode(on).doesNotThrowAnyException();
	}

	@Test
	@Verification("alarm-019")
	@DisplayName("발송을 넘기지 못해도 밖으로 던지지 않는다")
	void 넘기지_못해도_던지지_않는다() {
		doThrow(new TaskRejectedException("대기열이 찼다"))
			.when(alarmDispatchService).dispatch(JOB, USER, AlarmFixture.SCRIPT_READY);

		ThrowingCallable on = () -> listener.on(
			new JobCompleted(JOB, USER, PRODUCT, "SCRIPT_READY", AlarmFixture.SCRIPT_READY));

		assertThatCode(on).doesNotThrowAnyException();
	}
}
