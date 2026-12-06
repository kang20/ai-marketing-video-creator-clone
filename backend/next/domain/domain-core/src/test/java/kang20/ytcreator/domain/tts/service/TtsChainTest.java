package kang20.ytcreator.domain.tts.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import kang20.ytcreator.domain.job.model.Job;
import kang20.ytcreator.domain.job.model.WorkOrder;
import kang20.ytcreator.domain.job.model.chain.Actor;
import kang20.ytcreator.domain.job.model.chain.DeadlineCriteria;
import kang20.ytcreator.domain.job.model.chain.JobState;
import kang20.ytcreator.domain.job.model.chain.LinkTarget;
import kang20.ytcreator.domain.job.model.chain.NoticeSpec;
import kang20.ytcreator.domain.job.model.chain.Phase;
import kang20.ytcreator.domain.job.model.chain.RedispatchCriteria;
import kang20.ytcreator.domain.job.model.chain.Transition;
import kang20.ytcreator.domain.job.model.chain.WorkerStage;
import kang20.ytcreator.domain.job.model.event.JobNotice;
import kang20.ytcreator.domain.job.service.WorkDispatcher;
import kang20.ytcreator.domain.job.service.implement.ArtifactStorage;
import kang20.ytcreator.domain.job.service.implement.WorkRequester;
import kang20.ytcreator.domain.tts.model.CompletionMilestone;
import kang20.ytcreator.domain.tts.model.TtsArtifact;
import kang20.ytcreator.domain.tts.model.TtsState;
import kang20.ytcreator.domain.tts.model.TtsWorkerStage;
import kang20.ytcreator.model.job.FailureException;
import kang20.ytcreator.model.job.Fault;
import kang20.ytcreator.model.job.Notice;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TtsChainTest {

	private static final Long JOB_ID = 7L;

	private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 6, 12, 0);

	private final ArtifactStorage artifactStorage = mock();

	private final WorkDispatcher workDispatcher = mock();

	private final TtsChain chain = new TtsChain(artifactStorage);

	private final WorkRequester works = new WorkRequester(artifactStorage, workDispatcher);

	@Test
	@Verification("tts-001")
	@DisplayName("목소리 작업의 상태는 NEW_VOICE · COMPLETED_SCRIPT · COMPLETED_VOICE · FAILURE 네 값이다")
	void 상태는_네_값이다() {
		assertThat(chain.spec().states()).extracting(JobState::name)
			.containsExactly("NEW_VOICE", "COMPLETED_SCRIPT", "COMPLETED_VOICE", "FAILURE");
	}

	@Test
	@Verification("tts-002")
	@DisplayName("생성은 사용자 대기, 대본 업로드 완료는 시스템 처리, 목소리 영상 제작 완료는 완료, 작업 실패는 실패 구간이다")
	void 상태마다_구간_종류가_있다() {
		assertThat(chain.spec().states()).extracting(JobState::phase).containsExactly(
			Phase.AWAITING_USER, Phase.SYSTEM_PROCESSING, Phase.COMPLETED, Phase.FAILED);
	}

	@Test
	@Verification("tts-003")
	@DisplayName("목소리 상품의 시작 상태는 NEW_VOICE 다")
	void 시작_상태는_NEW_VOICE_다() {
		assertThat(chain.spec().initialState()).isEqualTo(TtsState.NEW_VOICE);
	}

	@Test
	@Verification("tts-004")
	@DisplayName("워커 단계는 VOICE 하나이고 대본과 원본을 입력으로, 자막 파일과 완성 영상을 산출물로 맡긴다")
	void 워커_단계는_VOICE_하나다() {
		assertThat(TtsWorkerStage.values()).extracting(Enum::name).containsExactly("VOICE");
		assertThat(TtsWorkerStage.VOICE.inputs()).containsExactly("script", "source");
		assertThat(TtsWorkerStage.VOICE.outputs()).containsExactly("subtitle", "video");
	}

	@Test
	@Verification("tts-004")
	@DisplayName("목소리 워커 완료가 VOICE 단계를 닫는 유일한 전이다")
	void VOICE_단계의_완료_전이() {
		assertThat(chain.spec().transitions()).extracting(Transition::completedStage)
			.containsExactly(Optional.empty(), Optional.<WorkerStage>of(TtsWorkerStage.VOICE));
		assertThat(TtsChain.SPEC.completionTransitionOf("VOICE")).contains(TtsChain.VOICE_DONE);
	}

	@Test
	@Verification({"tts-004", "tts-007"})
	@DisplayName("대본 업로드 완료에 들어간 작업은 목소리 영상 제작을 대본 · 원본 위치와 자막 파일 · 완성 영상 위치로 맡긴다")
	void 대본_업로드_완료는_목소리_영상_제작을_맡긴다() {
		locations();

		works.request(TtsChain.SPEC, job((TtsState) TtsChain.CONFIRMED.to()));

		verify(workDispatcher).dispatch(TtsChain.PRODUCT, new WorkOrder(JOB_ID, TtsWorkerStage.VOICE,
			List.of("jobs/7/script", "jobs/7/source"), List.of("jobs/7/subtitle", "jobs/7/video"), null));
	}

	@Test
	@Verification("tts-006")
	@DisplayName("체인의 전이는 확정 · 목소리 워커 완료 둘이다")
	void 체인은_두_전이다() {
		assertThat(chain.spec().transitions())
			.extracting(Transition::from, Transition::event, Transition::actor, Transition::to)
			.containsExactly(
				tuple(TtsState.NEW_VOICE, "확정", Actor.USER, TtsState.COMPLETED_SCRIPT),
				tuple(TtsState.COMPLETED_SCRIPT, "목소리 워커 완료", Actor.WORKER, TtsState.COMPLETED_VOICE));
	}

	@Test
	@Verification("tts-006")
	@DisplayName("작업 실패로 가는 체인 전이는 없다")
	void 실패로_가는_체인_전이는_없다() {
		assertThat(chain.spec().transitions()).extracting(Transition::to).doesNotContain(TtsState.FAILURE);
	}

	@Test
	@DisplayName("목소리 상품이 체인에 붙이는 동반 행위 · 후속 행위는 없다 — 작업 옵션은 확정 이벤트가 싣는다")
	void 동반_행위와_후속_행위는_없다() {
		assertThat(chain.spec().transitions()).extracting(Transition::accompanyAction, Transition::followUpAction)
			.containsOnly(tuple(null, null));
	}

	@Test
	@Verification({"tts-007", "tts-010"})
	@DisplayName("확정의 가드는 원본과 대본이 모두 저장소에 있는 것이다")
	void 확정의_가드는_원본과_대본이다() {
		Job created = job(TtsState.NEW_VOICE);
		locations();
		when(artifactStorage.exists("jobs/7/source")).thenReturn(true);
		assertThat(TtsChain.CONFIRMED.passes(chain, created)).isFalse();

		when(artifactStorage.exists("jobs/7/script")).thenReturn(true);

		assertThat(TtsChain.CONFIRMED.passes(chain, created)).isTrue();
	}

	@Test
	@Verification("tts-010")
	@DisplayName("원본이 없으면 대본이 있어도 확정의 가드를 통과하지 못한다")
	void 원본이_없으면_확정할_수_없다() {
		Job created = job(TtsState.NEW_VOICE);
		locations();
		when(artifactStorage.exists("jobs/7/script")).thenReturn(true);

		assertThat(TtsChain.CONFIRMED.passes(chain, created)).isFalse();
	}

	@Test
	@Verification({"tts-008", "tts-011"})
	@DisplayName("목소리 워커 완료의 가드는 자막 파일과 완성 영상이 모두 저장소에 있는 것이다")
	void 목소리_워커_완료의_가드는_자막_파일과_완성_영상이다() {
		Job confirmed = job(TtsState.COMPLETED_SCRIPT);
		locations();
		when(artifactStorage.exists("jobs/7/subtitle")).thenReturn(true);
		assertThat(TtsChain.VOICE_DONE.passes(chain, confirmed)).isFalse();

		when(artifactStorage.exists("jobs/7/video")).thenReturn(true);

		assertThat(TtsChain.VOICE_DONE.passes(chain, confirmed)).isTrue();
	}

	@Test
	@Verification("tts-011")
	@DisplayName("자막 파일이 없으면 완성 영상이 있어도 목소리 워커 완료의 가드를 통과하지 못한다")
	void 자막_파일이_없으면_완료할_수_없다() {
		Job confirmed = job(TtsState.COMPLETED_SCRIPT);
		locations();
		when(artifactStorage.exists("jobs/7/video")).thenReturn(true);

		assertThat(TtsChain.VOICE_DONE.passes(chain, confirmed)).isFalse();
	}

	@Test
	@Verification("tts-009")
	@DisplayName("완료 사건은 목소리 워커 완료에만 붙고 완료 지점은 COMPLETED_VOICE 다")
	void 완료_지점은_COMPLETED_VOICE_다() {
		assertThat(CompletionMilestone.values()).extracting(Enum::name).containsExactly("COMPLETED_VOICE");
		assertThat(chain.spec().transitions()).extracting(Transition::milestone)
			.containsExactly(Optional.empty(), Optional.of("COMPLETED_VOICE"));
	}

	@Test
	@Verification("tts-012")
	@DisplayName("목소리 영상 제작 완료에 들어간 작업은 워커에게 아무것도 맡기지 않는다")
	void 목소리_워커_완료_뒤에는_맡기지_않는다() {
		works.request(TtsChain.SPEC, job((TtsState) TtsChain.VOICE_DONE.to()));

		verifyNoInteractions(workDispatcher);
	}

	@Test
	@DisplayName("생성 상태의 작업은 워커에게 맡기지 않는다")
	void 생성_상태는_맡기지_않는다() {
		works.request(TtsChain.SPEC, job(TtsState.NEW_VOICE));

		verifyNoInteractions(workDispatcher, artifactStorage);
	}

	@Test
	@Verification("tts-013")
	@DisplayName("재요청 기준은 대본 업로드 완료에만 있고 30분 · 3회다")
	void 재요청_기준() {
		assertThat(chain.spec().redispatchCriteria()).containsOnlyKeys(TtsState.COMPLETED_SCRIPT);
		assertThat(chain.spec().redispatchCriteria().get(TtsState.COMPLETED_SCRIPT))
			.extracting(RedispatchCriteria::stallTime, RedispatchCriteria::limit)
			.containsExactly(Duration.ofMinutes(30), 3);
	}

	@Test
	@Verification("tts-015")
	@DisplayName("마감 기준은 두 상태 모두 24시간이고, 생성은 사용자 응답 없음 · 대본 업로드 완료는 처리 시간 초과다")
	void 마감_기준() {
		assertThat(chain.spec().deadlineCriteria()).containsOnlyKeys(TtsState.NEW_VOICE, TtsState.COMPLETED_SCRIPT);
		assertThat(chain.spec().deadlineCriteria().get(TtsState.NEW_VOICE))
			.extracting(DeadlineCriteria::deadline, DeadlineCriteria::failure)
			.containsExactly(Duration.ofHours(24), FailureException.NO_USER_RESPONSE);
		assertThat(chain.spec().deadlineCriteria().get(TtsState.COMPLETED_SCRIPT))
			.extracting(DeadlineCriteria::deadline, DeadlineCriteria::failure)
			.containsExactly(Duration.ofHours(24), FailureException.PROCESSING_TIMEOUT);
	}

	@Test
	@Verification("tts-016")
	@DisplayName("목소리 영상 제작 완료의 완료 사건은 VIDEO_READY 알림을 템플릿 변수 없이 싣는다")
	void 완료_알림은_VIDEO_READY_다() {
		Job job = job(TtsState.COMPLETED_VOICE);

		assertThat(chain.spec().transitions())
			.extracting(transition -> transition.notice().map(notice -> notice.resolve(chain, job)))
			.containsExactly(Optional.empty(), Optional.of(JobNotice.of(Notice.VIDEO_READY)));
	}

	@Test
	@Verification("tts-017")
	@DisplayName("서버 귀책 실패 사건은 JOB_FAILED 알림을 템플릿 변수 없이 싣는다")
	void 서버_귀책_실패의_알림은_JOB_FAILED_다() {
		Job job = job(TtsState.FAILURE);

		Optional<NoticeSpec> notice = chain.spec().failureNoticeOf(Fault.SERVER_FAULT);

		assertThat(notice).map(spec -> spec.resolve(chain, job)).contains(JobNotice.of(Notice.JOB_FAILED));
	}

	@Test
	@Verification("tts-018")
	@DisplayName("방치 실패 사건에는 알림을 정하지 않는다")
	void 방치_실패에는_알림이_없다() {
		Optional<NoticeSpec> notice = chain.spec().failureNoticeOf(Fault.ABANDONED);

		assertThat(notice).isEmpty();
	}

	@Test
	@Verification("tts-021")
	@DisplayName("생성 상태의 조회 링크는 원본 업로드 링크와 대본 편집 링크다")
	void 생성_상태의_링크() {
		List<LinkTarget> links = chain.spec().linkTargetsOf(TtsState.NEW_VOICE);

		assertThat(links).containsExactly(LinkTarget.writable("source"), LinkTarget.editable("script"));
	}

	@Test
	@Verification("tts-022")
	@DisplayName("목소리 영상 제작 완료 상태의 조회 링크는 자막 파일 링크와 완성 영상 링크다")
	void 완료_상태의_링크() {
		List<LinkTarget> links = chain.spec().linkTargetsOf(TtsState.COMPLETED_VOICE);

		assertThat(links).containsExactly(LinkTarget.readable("subtitle"), LinkTarget.readable("video"));
	}

	@Test
	@Verification("tts-023")
	@DisplayName("대본 업로드 완료 · 작업 실패 상태에는 조회 링크를 정하지 않는다")
	void 처리_중과_실패에는_링크가_없다() {
		assertThat(chain.spec().linkTargetsOf(TtsState.COMPLETED_SCRIPT)).isEmpty();
		assertThat(chain.spec().linkTargetsOf(TtsState.FAILURE)).isEmpty();
	}

	@Test
	@Verification("tts-035")
	@DisplayName("원본 · 대본 · 자막 파일 · 완성 영상의 산출물 이름은 source · script · subtitle · video 다")
	void 산출물_이름() {
		assertThat(TtsArtifact.values()).extracting(TtsArtifact::artifactName)
			.containsExactly("source", "script", "subtitle", "video");
	}

	@Test
	@DisplayName("목소리 상품의 이름은 VOICE 다")
	void 상품_이름은_VOICE_다() {
		assertThat(TtsChain.PRODUCT).isEqualTo("VOICE");
	}

	private void locations() {
		when(artifactStorage.locationOf(any(), any()))
			.thenAnswer(invocation -> "jobs/" + invocation.getArgument(0) + "/" + invocation.getArgument(1));
	}

	private static Job job(TtsState state) {
		return new Job(JOB_ID, 42L, TtsChain.PRODUCT, state, NOW, 0, null, NOW, null, null, null);
	}
}
