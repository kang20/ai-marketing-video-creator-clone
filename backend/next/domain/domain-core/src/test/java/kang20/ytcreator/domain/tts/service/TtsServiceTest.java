package kang20.ytcreator.domain.tts.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.List;
import kang20.ytcreator.domain.job.JobFixture;
import kang20.ytcreator.domain.job.SampleChain;
import kang20.ytcreator.domain.job.SampleChain.SampleState;
import kang20.ytcreator.domain.job.model.ArtifactLink;
import kang20.ytcreator.domain.job.model.Job;
import kang20.ytcreator.domain.job.model.chain.ArtifactAccess;
import kang20.ytcreator.domain.job.model.chain.JobState;
import kang20.ytcreator.domain.job.service.JobService;
import kang20.ytcreator.domain.tts.TtsContextTest;
import kang20.ytcreator.domain.tts.TtsFixture;
import kang20.ytcreator.domain.tts.model.BurnSubtitle;
import kang20.ytcreator.domain.tts.model.TtsArtifact;
import kang20.ytcreator.domain.tts.model.TtsOpened;
import kang20.ytcreator.domain.tts.model.TtsState;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.model.job.FailureException;
import kang20.ytcreator.storage.db.job.JobEntity;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;

class TtsServiceTest extends TtsContextTest {

	@Autowired
	private TtsService ttsService;

	@Autowired
	private JobService jobService;

	@Test
	@Verification("tts-019")
	@DisplayName("작업을 열면 작업 번호와 원본 업로드 링크를 답하고 이용을 예약한다")
	void 열기는_작업_번호와_원본_업로드_링크를_답한다() {
		TtsOpened opened = ttsService.open(owner);

		assertThat(opened.uploadUrl()).isEqualTo(STORAGE_HOST + location(opened.jobId(), TtsArtifact.SOURCE) + "?write");
		verify(entitlementUsagePort).reserve(owner.userId(), opened.jobId());
	}

	@Test
	@Verification("tts-003")
	@DisplayName("새 목소리 작업은 생성 상태로 상품 VOICE 에 연 사용자의 작업으로 시작한다")
	void 새_목소리_작업은_생성_상태다() {
		TtsOpened opened = ttsService.open(owner);

		assertThat(reload(opened.jobId()))
			.extracting(JobEntity::getState, JobEntity::getProduct, JobEntity::getUserId, JobEntity::getOptions)
			.containsExactly(TtsState.NEW_VOICE.name(), TtsChain.PRODUCT, owner.userId(), null);
	}

	@Test
	@DisplayName("이용이 거부되면 목소리 작업을 만들지 않는다")
	void 이용이_거부되면_작업을_만들지_않는다() {
		doThrow(new CoreException(ErrorType.ENTITLEMENT_UNAVAILABLE)).when(entitlementUsagePort)
			.reserve(any(), any());

		ThrowingCallable open = () -> ttsService.open(owner);

		assertThatThrownBy(open).isInstanceOf(CoreException.class)
			.extracting("errorType").isEqualTo(ErrorType.ENTITLEMENT_UNAVAILABLE);
		assertThat(jobRepository.count()).isZero();
	}

	@Test
	@Verification({"tts-007", "tts-020"})
	@DisplayName("원본과 대본이 있는 생성 상태 작업을 확정하면 워커를 기다리지 않고 대본 업로드 완료를 답한다")
	void 확정은_대본_업로드_완료를_답한다() {
		Long jobId = confirmable();

		JobState state = ttsService.confirm(owner, jobId, BurnSubtitle.of(true));

		assertThat(state).isEqualTo(TtsState.COMPLETED_SCRIPT);
		assertThat(reload(jobId).getState()).isEqualTo(TtsState.COMPLETED_SCRIPT.name());
	}

	@Test
	@Verification("tts-007")
	@DisplayName("확정하면 목소리 영상 제작을 워커에게 맡기고 이용을 다시 따지지 않는다")
	void 확정하면_목소리_영상_제작을_맡긴다() {
		Long jobId = confirmable();

		ttsService.confirm(owner, jobId, BurnSubtitle.of(true));

		verify(workDispatcher).dispatch(TtsChain.PRODUCT, voiceOrder(jobId, BURN));
		verifyNoInteractions(entitlementUsagePort);
	}

	@Test
	@Verification("tts-010")
	@DisplayName("원본이 저장소에 없는 확정은 JOB_002 로 거부하고 생성 상태에 머물며 워커에게 맡기지 않는다")
	void 원본이_없으면_확정을_거부한다() {
		Long jobId = ttsJob(TtsState.NEW_VOICE).getId();
		stored(jobId, TtsArtifact.SCRIPT);

		ThrowingCallable confirm = () -> ttsService.confirm(owner, jobId, BurnSubtitle.of(true));

		assertJob002(confirm);
		assertThat(reload(jobId)).extracting(JobEntity::getState, JobEntity::getOptions)
			.containsExactly(TtsState.NEW_VOICE.name(), null);
		verifyNoInteractions(workDispatcher);
	}

	@Test
	@Verification("tts-010")
	@DisplayName("대본이 저장소에 없는 확정은 JOB_002 로 거부하고 생성 상태에 머물며 워커에게 맡기지 않는다")
	void 대본이_없으면_확정을_거부한다() {
		Long jobId = ttsJob(TtsState.NEW_VOICE).getId();
		stored(jobId, TtsArtifact.SOURCE);

		ThrowingCallable confirm = () -> ttsService.confirm(owner, jobId, BurnSubtitle.of(true));

		assertJob002(confirm);
		assertThat(reload(jobId).getState()).isEqualTo(TtsState.NEW_VOICE.name());
		verifyNoInteractions(workDispatcher);
	}

	@Test
	@Verification("tts-026")
	@DisplayName("확정할 때 서버는 대본의 존재만 확인하고 대본을 읽지 않는다")
	void 확정할_때_대본을_읽지_않는다() {
		Long jobId = confirmable();

		ttsService.confirm(owner, jobId, BurnSubtitle.of(true));

		verify(artifactStorage).exists(location(jobId, TtsArtifact.SCRIPT));
		verify(artifactStorage, never()).signedUrl(anyString(), any(ArtifactAccess.class));
	}

	@Test
	@Verification("tts-027")
	@DisplayName("저장소 확인에 실패하면 확정은 전이하지 않고 오류가 올라간다")
	void 저장소_확인_실패는_확정을_막는다() {
		Long jobId = ttsJob(TtsState.NEW_VOICE).getId();
		doThrow(new IllegalStateException("storage unavailable")).when(artifactStorage).exists(anyString());

		ThrowingCallable confirm = () -> ttsService.confirm(owner, jobId, BurnSubtitle.of(true));

		assertThatThrownBy(confirm).isInstanceOf(IllegalStateException.class);
		assertThat(reload(jobId).getState()).isEqualTo(TtsState.NEW_VOICE.name());
		verifyNoInteractions(workDispatcher);
	}

	@Test
	@Verification("tts-028")
	@DisplayName("목소리 행이 없는 대본이 올라온 확정도 대본이 있으므로 통과한다")
	void 목소리_행이_없는_대본도_확정된다() {
		Long jobId = confirmable();

		JobState state = ttsService.confirm(owner, jobId, BurnSubtitle.of(true));

		assertThat(state).isEqualTo(TtsState.COMPLETED_SCRIPT);
	}

	@Test
	@Verification("tts-033")
	@DisplayName("모르는 목소리 값이 든 대본도 확정되고 워커에게 맡겨진다")
	void 모르는_목소리_값이_든_대본도_맡겨진다() {
		Long jobId = confirmable();

		ttsService.confirm(owner, jobId, BurnSubtitle.of(true));

		assertThat(reload(jobId).getState()).isEqualTo(TtsState.COMPLETED_SCRIPT.name());
		verify(workDispatcher).dispatch(TtsChain.PRODUCT, voiceOrder(jobId, BURN));
	}

	@Test
	@Verification("tts-029")
	@DisplayName("자막 굽기를 켜고 확정하면 작업 옵션 {\"burnSubtitle\": true} 로 워커에게 맡긴다")
	void 자막_굽기를_켜면_true_로_맡긴다() {
		Long jobId = confirmable();

		ttsService.confirm(owner, jobId, BurnSubtitle.of(true));

		assertThat(reload(jobId).getOptions()).isEqualTo("{\"burnSubtitle\":true}");
		verify(workDispatcher).dispatch(TtsChain.PRODUCT, voiceOrder(jobId, BURN));
	}

	@Test
	@Verification({"tts-030", "tts-005"})
	@DisplayName("자막 굽기를 끄고 확정하면 작업 옵션 {\"burnSubtitle\": false} 로 같은 입력 · 산출물을 맡긴다")
	void 자막_굽기를_끄면_false_로_맡긴다() {
		Long jobId = confirmable();

		ttsService.confirm(owner, jobId, BurnSubtitle.of(false));

		assertThat(reload(jobId).getOptions()).isEqualTo("{\"burnSubtitle\":false}");
		verify(workDispatcher).dispatch(TtsChain.PRODUCT, voiceOrder(jobId, NO_BURN));
	}

	@Test
	@Verification("tts-031")
	@DisplayName("선택 없이 확정하면 작업 옵션 {\"burnSubtitle\": true} 로 맡긴다")
	void 선택이_없으면_굽는_것으로_맡긴다() {
		Long jobId = confirmable();

		ttsService.confirm(owner, jobId, BurnSubtitle.of(null));

		verify(workDispatcher).dispatch(TtsChain.PRODUCT, voiceOrder(jobId, BURN));
	}

	@Test
	@DisplayName("확정을 다시 보내면 현재 상태를 답하고 처음 고른 자막 굽기 선택이 남는다")
	void 다시_확정해도_처음_선택이_남는다() {
		Long jobId = confirmable();
		ttsService.confirm(owner, jobId, BurnSubtitle.of(false));

		JobState state = ttsService.confirm(owner, jobId, BurnSubtitle.of(true));

		assertThat(state).isEqualTo(TtsState.COMPLETED_SCRIPT);
		assertThat(reload(jobId).getOptions()).isEqualTo("{\"burnSubtitle\":false}");
	}

	@Test
	@DisplayName("남의 목소리 작업은 확정할 수 없고 없는 작업과 같이 SUBTITLE_001 이다")
	void 남의_작업은_확정할_수_없다() {
		Long jobId = confirmable();

		ThrowingCallable confirm = () -> ttsService.confirm(JobFixture.newUser(), jobId, BurnSubtitle.of(true));

		assertThatThrownBy(confirm).isInstanceOf(CoreException.class)
			.extracting("errorType").isEqualTo(ErrorType.JOB_NOT_FOUND);
		assertThat(reload(jobId).getState()).isEqualTo(TtsState.NEW_VOICE.name());
	}

	@Test
	@Verification("tts-021")
	@DisplayName("생성 상태 작업의 조회는 원본 업로드 링크와 대본 편집 링크를 준다")
	void 생성_상태의_조회는_업로드와_대본_편집_링크를_준다() {
		Long jobId = ttsJob(TtsState.NEW_VOICE).getId();

		List<ArtifactLink> links = jobService.detail(owner, jobId).links();

		assertThat(links).containsExactly(
			new ArtifactLink("source", STORAGE_HOST + location(jobId, TtsArtifact.SOURCE) + "?write"),
			new ArtifactLink("script", STORAGE_HOST + location(jobId, TtsArtifact.SCRIPT) + "?read_write"));
	}

	@Test
	@Verification("tts-022")
	@DisplayName("목소리 영상 제작 완료 작업의 조회는 자막 파일 링크와 완성 영상 링크를 준다")
	void 완료_작업의_조회는_자막_파일과_완성_영상_링크를_준다() {
		Long jobId = ttsJob(TtsState.COMPLETED_VOICE).getId();

		List<ArtifactLink> links = jobService.detail(owner, jobId).links();

		assertThat(links).containsExactly(
			new ArtifactLink("subtitle", STORAGE_HOST + location(jobId, TtsArtifact.SUBTITLE) + "?read"),
			new ArtifactLink("video", STORAGE_HOST + location(jobId, TtsArtifact.VIDEO) + "?read"));
	}

	@ParameterizedTest
	@EnumSource(value = TtsState.class, names = {"COMPLETED_SCRIPT", "FAILURE"})
	@Verification("tts-023")
	@DisplayName("대본 업로드 완료 · 작업 실패 작업의 조회에는 링크가 없다")
	void 처리_중과_실패_작업의_조회에는_링크가_없다(TtsState state) {
		Long jobId = state == TtsState.FAILURE
			? TtsFixture.failed(jobRepository, owner, FailureException.WORK_FAILED, JUST_NOW).getId()
			: ttsJob(state).getId();

		List<ArtifactLink> links = jobService.detail(owner, jobId).links();

		assertThat(links).isEmpty();
	}

	@Test
	@Verification("tts-025")
	@DisplayName("목소리 작업은 작업 목록에 상품 VOICE 로 다른 상품의 작업과 함께 담긴다")
	void 목소리_작업은_작업_목록에_VOICE_로_담긴다() {
		ttsJob(TtsState.NEW_VOICE);
		JobFixture.sample(jobRepository, owner, SampleState.RECEIVED, JUST_NOW);

		List<Job> jobs = jobService.list(owner);

		assertThat(jobs).extracting(Job::product).containsExactly(SampleChain.PRODUCT, TtsChain.PRODUCT);
	}

	private Long confirmable() {
		Long jobId = ttsJob(TtsState.NEW_VOICE).getId();
		stored(jobId, TtsArtifact.SOURCE, TtsArtifact.SCRIPT);
		return jobId;
	}

	private static void assertJob002(ThrowingCallable callable) {
		assertThatThrownBy(callable).isInstanceOf(CoreException.class)
			.extracting("errorType").isEqualTo(ErrorType.JOB_STATE_MISMATCH);
	}
}
