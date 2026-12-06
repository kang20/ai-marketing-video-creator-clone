package kang20.ytcreator.domain.tts.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.util.List;
import kang20.ytcreator.domain.job.model.ArtifactLink;
import kang20.ytcreator.domain.job.model.WorkOrder;
import kang20.ytcreator.domain.job.model.chain.JobState;
import kang20.ytcreator.domain.job.model.event.JobCompleted;
import kang20.ytcreator.domain.job.model.event.JobNotice;
import kang20.ytcreator.domain.job.service.JobService;
import kang20.ytcreator.domain.job.service.WorkResultService;
import kang20.ytcreator.domain.tts.TtsContextTest;
import kang20.ytcreator.domain.tts.model.BurnSubtitle;
import kang20.ytcreator.domain.tts.model.CompletionMilestone;
import kang20.ytcreator.domain.tts.model.TtsArtifact;
import kang20.ytcreator.domain.tts.model.TtsState;
import kang20.ytcreator.domain.tts.model.TtsWorkerStage;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.model.job.FailureException;
import kang20.ytcreator.model.job.Notice;
import kang20.ytcreator.storage.db.job.JobEntity;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class TtsWorkCompletionTest extends TtsContextTest {

	private static final String VOICE = TtsWorkerStage.VOICE.name();

	@Autowired
	private WorkResultService workResultService;

	@Autowired
	private TtsService ttsService;

	@Autowired
	private JobService jobService;

	@Test
	@Verification("tts-008")
	@DisplayName("자막 파일과 완성 영상이 있는 목소리 워커 완료는 목소리 영상 제작 완료가 되고 이용을 확정한다")
	void 목소리_워커_완료는_완료가_되고_이용을_확정한다() {
		Long jobId = ttsJob(TtsState.COMPLETED_SCRIPT).getId();
		stored(jobId, TtsArtifact.SUBTITLE, TtsArtifact.VIDEO);

		JobState state = workResultService.done(TtsChain.PRODUCT, jobId, VOICE);

		assertThat(state).isEqualTo(TtsState.COMPLETED_VOICE);
		assertThat(reload(jobId).getState()).isEqualTo(TtsState.COMPLETED_VOICE.name());
		verify(entitlementUsagePort).confirm(jobId);
	}

	@Test
	@Verification({"tts-009", "tts-016"})
	@DisplayName("목소리 영상 제작 완료가 되면 COMPLETED_VOICE 완료 사건을 VIDEO_READY 알림과 함께 낸다")
	void 완료되면_COMPLETED_VOICE_완료_사건을_낸다() {
		Long jobId = ttsJob(TtsState.COMPLETED_SCRIPT).getId();
		stored(jobId, TtsArtifact.SUBTITLE, TtsArtifact.VIDEO);

		workResultService.done(TtsChain.PRODUCT, jobId, VOICE);

		verify(completedListener).on(new JobCompleted(jobId, owner.userId(), TtsChain.PRODUCT,
			CompletionMilestone.COMPLETED_VOICE.name(), JobNotice.of(Notice.VIDEO_READY)));
	}

	@Test
	@Verification("tts-011")
	@DisplayName("완성 영상이 없는 목소리 워커 완료는 JOB_002 로 거절하고 대본 업로드 완료에 머물며 이용을 확정하지 않는다")
	void 완성_영상이_없으면_거절한다() {
		Long jobId = ttsJob(TtsState.COMPLETED_SCRIPT).getId();
		stored(jobId, TtsArtifact.SUBTITLE);

		ThrowingCallable complete = () -> workResultService.done(TtsChain.PRODUCT, jobId, VOICE);

		assertJob002(complete);
		assertThat(reload(jobId).getState()).isEqualTo(TtsState.COMPLETED_SCRIPT.name());
		verify(entitlementUsagePort, never()).confirm(anyLong());
	}

	@Test
	@Verification("tts-011")
	@DisplayName("자막 파일이 없는 목소리 워커 완료는 JOB_002 로 거절하고 대본 업로드 완료에 머물며 이용을 확정하지 않는다")
	void 자막_파일이_없으면_거절한다() {
		Long jobId = ttsJob(TtsState.COMPLETED_SCRIPT).getId();
		stored(jobId, TtsArtifact.VIDEO);

		ThrowingCallable complete = () -> workResultService.done(TtsChain.PRODUCT, jobId, VOICE);

		assertJob002(complete);
		assertThat(reload(jobId).getState()).isEqualTo(TtsState.COMPLETED_SCRIPT.name());
		verify(entitlementUsagePort, never()).confirm(anyLong());
	}

	@Test
	@Verification("tts-012")
	@DisplayName("목소리 워커 완료 뒤에는 워커에게 아무것도 맡기지 않는다")
	void 목소리_워커_완료_뒤에는_맡기지_않는다() {
		Long jobId = ttsJob(TtsState.COMPLETED_SCRIPT).getId();
		stored(jobId, TtsArtifact.SUBTITLE, TtsArtifact.VIDEO);

		workResultService.done(TtsChain.PRODUCT, jobId, VOICE);

		verify(workDispatcher, never()).dispatch(any(), any());
	}

	@Test
	@DisplayName("같은 목소리 워커 완료가 다시 와도 이용은 한 번만 확정하고 완료 사건도 한 번이다")
	void 중복_완료는_한_번만_나아간다() {
		Long jobId = ttsJob(TtsState.COMPLETED_SCRIPT).getId();
		stored(jobId, TtsArtifact.SUBTITLE, TtsArtifact.VIDEO);
		workResultService.done(TtsChain.PRODUCT, jobId, VOICE);

		JobState again = workResultService.done(TtsChain.PRODUCT, jobId, VOICE);

		assertThat(again).isEqualTo(TtsState.COMPLETED_VOICE);
		verify(entitlementUsagePort, times(1)).confirm(jobId);
		verify(completedListener, times(1)).on(any());
	}

	@Test
	@Verification("tts-027")
	@DisplayName("저장소 확인에 실패하면 목소리 워커 완료는 전이하지 않고 오류가 올라간다")
	void 저장소_확인_실패는_완료를_막는다() {
		Long jobId = ttsJob(TtsState.COMPLETED_SCRIPT).getId();
		doThrow(new IllegalStateException("storage unavailable")).when(artifactStorage)
			.exists(location(jobId, TtsArtifact.SUBTITLE));

		ThrowingCallable complete = () -> workResultService.done(TtsChain.PRODUCT, jobId, VOICE);

		assertThatThrownBy(complete).isInstanceOf(IllegalStateException.class);
		assertThat(reload(jobId).getState()).isEqualTo(TtsState.COMPLETED_SCRIPT.name());
		verify(entitlementUsagePort, never()).confirm(anyLong());
	}

	@Test
	@Verification("tts-034")
	@DisplayName("목소리 워커의 실패 통지를 받으면 대본 업로드 완료 작업이 워커 처리 실패로 실패하고 이용을 반환한다")
	void 실패_통지는_워커_처리_실패로_실패시키고_반환한다() {
		Long jobId = ttsJob(TtsState.COMPLETED_SCRIPT).getId();

		boolean failed = workResultService.failed(TtsChain.PRODUCT, jobId, VOICE);

		assertThat(failed).isTrue();
		assertThat(reload(jobId)).extracting(JobEntity::getState, JobEntity::getFailureException)
			.containsExactly(TtsState.FAILURE.name(), FailureException.WORK_FAILED);
		verify(entitlementUsagePort).release(jobId);
		verify(entitlementUsagePort, never()).confirm(anyLong());
	}

	@Test
	@Verification("tts-022")
	@DisplayName("자막 굽기를 끄고 확정한 작업도 완료되면 조회에 자막 파일 링크와 완성 영상 링크를 준다")
	void 자막을_굽지_않은_작업도_자막_파일_링크를_준다() {
		Long jobId = ttsJob(TtsState.NEW_VOICE).getId();
		stored(jobId, TtsArtifact.SOURCE, TtsArtifact.SCRIPT);
		ttsService.confirm(owner, jobId, BurnSubtitle.of(false));
		stored(jobId, TtsArtifact.SUBTITLE, TtsArtifact.VIDEO);

		workResultService.done(TtsChain.PRODUCT, jobId, VOICE);

		List<ArtifactLink> links = jobService.detail(owner, jobId).links();
		assertThat(links).extracting(ArtifactLink::artifact).containsExactly("subtitle", "video");
	}

	@Test
	@Verification("tts-005")
	@DisplayName("자막 굽기를 끈 작업도 자막 파일과 완성 영상을 산출물로 맡긴다")
	void 자막_굽기를_끈_작업도_자막_파일과_완성_영상을_맡긴다() {
		Long jobId = ttsJob(TtsState.NEW_VOICE).getId();
		stored(jobId, TtsArtifact.SOURCE, TtsArtifact.SCRIPT);

		ttsService.confirm(owner, jobId, BurnSubtitle.of(false));

		verify(workDispatcher).dispatch(TtsChain.PRODUCT, new WorkOrder(jobId, TtsWorkerStage.VOICE,
			List.of(location(jobId, TtsArtifact.SCRIPT), location(jobId, TtsArtifact.SOURCE)),
			List.of(location(jobId, TtsArtifact.SUBTITLE), location(jobId, TtsArtifact.VIDEO)), NO_BURN));
	}

	private static void assertJob002(ThrowingCallable callable) {
		assertThatThrownBy(callable).isInstanceOf(CoreException.class)
			.extracting("errorType").isEqualTo(ErrorType.JOB_STATE_MISMATCH);
	}
}
