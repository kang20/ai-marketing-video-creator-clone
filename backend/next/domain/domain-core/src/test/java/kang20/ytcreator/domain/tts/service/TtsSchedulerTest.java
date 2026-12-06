package kang20.ytcreator.domain.tts.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.Duration;
import kang20.ytcreator.domain.job.service.JobScheduler;
import kang20.ytcreator.domain.tts.TtsContextTest;
import kang20.ytcreator.domain.tts.TtsFixture;
import kang20.ytcreator.domain.tts.model.TtsArtifact;
import kang20.ytcreator.domain.tts.model.TtsState;
import kang20.ytcreator.model.job.FailureException;
import kang20.ytcreator.storage.db.job.JobEntity;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class TtsSchedulerTest extends TtsContextTest {

	private static final Duration STALLED = Duration.ofMinutes(31);

	private static final Duration NOT_STALLED = Duration.ofMinutes(29);

	private static final Duration OVERDUE = Duration.ofHours(25);

	@Autowired
	private JobScheduler jobScheduler;

	@Test
	@Verification("tts-014")
	@DisplayName("대본 업로드 완료에 멈춘 작업은 자막 파일과 완성 영상이 있으면 재요청 때 목소리 영상 제작 완료로 넘어간다")
	void 산출물이_있으면_완료로_넘어간다() {
		Long jobId = confirmed(STALLED).getId();
		stored(jobId, TtsArtifact.SUBTITLE, TtsArtifact.VIDEO);

		jobScheduler.redispatchStalled();

		assertThat(reload(jobId).getState()).isEqualTo(TtsState.COMPLETED_VOICE.name());
		verify(entitlementUsagePort).confirm(jobId);
		verify(workDispatcher, never()).dispatch(any(), any());
	}

	@Test
	@Verification("tts-014")
	@DisplayName("대본 업로드 완료에 멈춘 작업은 산출물이 없으면 목소리 영상 제작을 워커에게 다시 맡긴다")
	void 산출물이_없으면_다시_맡긴다() {
		JobEntity saved = confirmed(STALLED);

		jobScheduler.redispatchStalled();

		assertThat(reload(saved.getId())).extracting(JobEntity::getState, JobEntity::getRedispatchCount)
			.containsExactly(TtsState.COMPLETED_SCRIPT.name(), 1);
		verify(workDispatcher).dispatch(TtsChain.PRODUCT, voiceOrder(saved.getId(), NO_BURN));
	}

	@Test
	@Verification("tts-032")
	@DisplayName("재요청으로 다시 맡길 때 확정 때의 자막 굽기 선택을 그대로 전한다")
	void 재요청은_확정_때의_선택을_전한다() {
		Long jobId = confirmed(STALLED).getId();

		jobScheduler.redispatchStalled();

		verify(workDispatcher).dispatch(TtsChain.PRODUCT, voiceOrder(jobId, NO_BURN));
	}

	@Test
	@Verification("tts-013")
	@DisplayName("멈춤 시간 30분을 넘기지 않은 대본 업로드 완료 작업은 다시 맡기지 않는다")
	void 멈춤_시간_이내면_다시_맡기지_않는다() {
		confirmed(NOT_STALLED);

		jobScheduler.redispatchStalled();

		verify(workDispatcher, never()).dispatch(any(), any());
	}

	@Test
	@Verification("tts-013")
	@DisplayName("생성 상태 작업은 오래 멈춰도 재요청하지 않는다")
	void 생성_상태는_재요청하지_않는다() {
		Long jobId = ttsJob(TtsState.NEW_VOICE, STALLED).getId();

		jobScheduler.redispatchStalled();

		assertThat(reload(jobId).getRedispatchCount()).isZero();
		verify(workDispatcher, never()).dispatch(any(), any());
	}

	@Test
	@Verification("tts-015")
	@DisplayName("확정하지 않고 마감을 넘긴 작업은 사용자 응답 없음으로 닫히고 이용권을 돌려주지 않는다")
	void 확정하지_않은_작업은_방치로_닫힌다() {
		Long jobId = ttsJob(TtsState.NEW_VOICE, OVERDUE).getId();

		jobScheduler.closeOverdue();

		assertThat(reload(jobId)).extracting(JobEntity::getState, JobEntity::getFailureException)
			.containsExactly(TtsState.FAILURE.name(), FailureException.NO_USER_RESPONSE);
		verify(entitlementUsagePort).confirm(jobId);
		verify(entitlementUsagePort, never()).release(anyLong());
	}

	@Test
	@Verification("tts-015")
	@DisplayName("대본 업로드 완료에서 마감을 넘긴 작업은 처리 시간 초과로 닫히고 이용을 반환한다")
	void 처리_중_마감은_처리_시간_초과다() {
		Long jobId = confirmed(OVERDUE).getId();

		jobScheduler.closeOverdue();

		assertThat(reload(jobId)).extracting(JobEntity::getState, JobEntity::getFailureException)
			.containsExactly(TtsState.FAILURE.name(), FailureException.PROCESSING_TIMEOUT);
		verify(entitlementUsagePort).release(jobId);
	}

	private JobEntity confirmed(Duration idle) {
		return TtsFixture.confirmed(jobRepository, owner, NO_BURN.json(), idle);
	}
}
