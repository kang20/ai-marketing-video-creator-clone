package kang20.ytcreator.domain.subtitle.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import kang20.ytcreator.domain.job.model.Job;
import kang20.ytcreator.domain.job.model.chain.JobState;
import kang20.ytcreator.domain.job.model.chain.LinkTarget;
import kang20.ytcreator.domain.job.model.chain.NoticeSpec;
import kang20.ytcreator.domain.job.model.chain.Phase;
import kang20.ytcreator.domain.job.model.chain.Transition;
import kang20.ytcreator.domain.job.model.WorkOrder;
import kang20.ytcreator.domain.job.model.event.JobNotice;
import kang20.ytcreator.domain.job.service.implement.ArtifactStorage;
import kang20.ytcreator.domain.job.service.implement.WorkRequester;
import kang20.ytcreator.domain.job.service.WorkDispatcher;
import kang20.ytcreator.domain.subtitle.model.CompletionMilestone;
import kang20.ytcreator.domain.subtitle.model.SubtitleArtifact;
import kang20.ytcreator.domain.subtitle.model.SubtitleState;
import kang20.ytcreator.domain.subtitle.model.SubtitleWorkerStage;
import kang20.ytcreator.model.job.FailureException;
import kang20.ytcreator.model.job.Fault;
import kang20.ytcreator.model.job.Notice;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class SubtitleChainTest {

	private static final Long JOB_ID = 7L;

	private static final LocalDateTime NOW = LocalDateTime.of(2026, 10, 13, 12, 0);

	private final ArtifactStorage artifactStorage = mock();

	private final WorkDispatcher workDispatcher = mock();

	private final SubtitleChain chain = new SubtitleChain(artifactStorage);

	private final WorkRequester works = new WorkRequester(artifactStorage, workDispatcher);

	@Test
	@Verification("subtitle-001")
	@DisplayName("작업 진행 상태는 6값이고 이름이 계약이다 — 확정과 만료는 값이 아니다")
	void 상태는_6값이다() {
		assertThat(chain.spec().states()).extracting(JobState::name).containsExactly(
			"CREATED", "REQUEST_SCRIPT", "COMPLETED_SCRIPT", "REQUEST_SUBTITLE", "COMPLETED_SUBTITLE", "FAILURE");
	}

	@Test
	@Verification("subtitle-002")
	@DisplayName("상태마다 구간 종류 하나를 붙인다 — 생성 · 대본 생성 완료는 사용자 대기")
	void 상태마다_구간_종류가_있다() {
		assertThat(chain.spec().states()).extracting(JobState::phase).containsExactly(
			Phase.AWAITING_USER, Phase.SYSTEM_PROCESSING, Phase.AWAITING_USER,
			Phase.SYSTEM_PROCESSING, Phase.COMPLETED, Phase.FAILED);
	}

	@Test
	@Verification("subtitle-003")
	@DisplayName("자막 상품의 시작 상태는 CREATED 다")
	void 시작_상태는_CREATED_다() {
		assertThat(chain.spec().initialState()).isEqualTo(SubtitleState.CREATED);
	}

	@Test
	@Verification("subtitle-013")
	@DisplayName("체인은 업로드 완료 · 대본 워커 완료 · 확정 · 자막 워커 완료 네 전이다")
	void 체인은_네_전이다() {
		assertThat(chain.spec().transitions()).extracting(Transition::from, Transition::event, Transition::to).containsExactly(
			tuple(SubtitleState.CREATED, "업로드 완료", SubtitleState.REQUEST_SCRIPT),
			tuple(SubtitleState.REQUEST_SCRIPT, "대본 워커 완료", SubtitleState.COMPLETED_SCRIPT),
			tuple(SubtitleState.COMPLETED_SCRIPT, "확정", SubtitleState.REQUEST_SUBTITLE),
			tuple(SubtitleState.REQUEST_SUBTITLE, "자막 워커 완료", SubtitleState.COMPLETED_SUBTITLE));
	}

	@Test
	@Verification("subtitle-054")
	@DisplayName("완료 지점은 SCRIPT_READY·SUBTITLE_READY 둘뿐이다")
	void 완료_지점은_둘이다() {
		assertThat(CompletionMilestone.values()).extracting(Enum::name).containsExactly("SCRIPT_READY", "SUBTITLE_READY");
	}

	@Test
	@Verification("subtitle-054")
	@DisplayName("대본 생성 완료의 완료 지점은 SCRIPT_READY, 자막 생성 완료의 완료 지점은 SUBTITLE_READY 다")
	void 완료_지점은_워커_완료_전이에_붙는다() {
		assertThat(chain.spec().transitions()).extracting(Transition::milestone).containsExactly(
			Optional.empty(), Optional.of("SCRIPT_READY"), Optional.empty(), Optional.of("SUBTITLE_READY"));
	}

	@Test
	@Verification("subtitle-061")
	@DisplayName("대본 완료는 대본 알림으로, 자막 완료는 영상 알림으로 옮긴다")
	void 완료_전이는_알림을_변수_없이_붙인다() {
		Job job = job(SubtitleState.COMPLETED_SCRIPT, NOW);

		assertThat(chain.spec().transitions())
			.extracting(transition -> transition.notice().map(notice -> notice.resolve(chain, job)))
			.containsExactly(Optional.empty(), Optional.of(JobNotice.of(Notice.SCRIPT_READY)),
				Optional.empty(), Optional.of(JobNotice.of(Notice.VIDEO_READY)));
	}

	@Test
	@Verification("subtitle-062")
	@DisplayName("서버 귀책 실패의 알림은 변수 없는 실패 알림이다")
	void 서버_귀책_실패의_알림은_실패_알림이다() {
		Job job = job(SubtitleState.FAILURE, NOW);

		Optional<NoticeSpec> notice = chain.spec().failureNoticeOf(Fault.SERVER_FAULT);

		assertThat(notice).map(spec -> spec.resolve(chain, job)).contains(JobNotice.of(Notice.JOB_FAILED));
	}

	@Test
	@Verification("subtitle-063")
	@DisplayName("방치 실패에는 알림을 정하지 않는다")
	void 방치_실패에는_알림이_없다() {
		Optional<NoticeSpec> notice = chain.spec().failureNoticeOf(Fault.ABANDONED);

		assertThat(notice).isEmpty();
	}

	@Test
	@DisplayName("실패 사유는 두 값뿐이다 — USER_FAULT 는 없다")
	void 귀책은_두_값이다() {
		assertThat(Fault.values()).extracting(Enum::name).containsExactly("SERVER_FAULT", "ABANDONED");
	}

	@Test
	@Verification({"subtitle-051", "subtitle-056"})
	@DisplayName("워커 의뢰 단계는 SCRIPT·SUBTITLE 둘이고, 완성 영상을 만드는 작업의 자막 단계는 입력·산출물이 둘씩이다")
	void 워커_단계_계약() {
		assertThat(SubtitleWorkerStage.values()).extracting(Enum::name).containsExactly("SCRIPT", "SUBTITLE");
		assertThat(SubtitleWorkerStage.SCRIPT.inputs()).containsExactly("source");
		assertThat(SubtitleWorkerStage.SCRIPT.outputs()).containsExactly("script");
		assertThat(SubtitleWorkerStage.SUBTITLE.inputs()).containsExactly("script", "source");
		assertThat(SubtitleWorkerStage.SUBTITLE.outputs()).containsExactly("subtitle", "video");
	}

	@Test
	@Verification("subtitle-057")
	@DisplayName("산출물 이름은 source · script · subtitle · video 다")
	void 산출물_이름() {
		assertThat(SubtitleArtifact.values()).extracting(SubtitleArtifact::artifactName)
			.containsExactly("source", "script", "subtitle", "video");
	}

	@Test
	@Verification("subtitle-020")
	@DisplayName("재요청 기준은 대본 생성 요청 · 자막 생성 요청에 30분 · 3회다")
	void 재요청_기준() {
		assertThat(chain.spec().redispatchCriteria()).containsOnlyKeys(SubtitleState.REQUEST_SCRIPT, SubtitleState.REQUEST_SUBTITLE);
		assertThat(chain.spec().redispatchCriteria().values()).allSatisfy(criteria ->
			assertThat(criteria).extracting(c -> c.stallTime(), c -> c.limit()).containsExactly(Duration.ofMinutes(30), 3));
	}

	@Test
	@DisplayName("사용자 대기 구간은 멈춤 판정 대상이 아니다")
	void 사용자_대기_구간은_재요청하지_않는다() {
		assertThat(chain.spec().redispatchCriteria()).doesNotContainKey(SubtitleState.COMPLETED_SCRIPT);
	}

	@Test
	@DisplayName("종결 상태는 멈춤·방치 판정 대상이 아니다")
	void 종결_상태는_판정하지_않는다() {
		assertThat(chain.spec().redispatchCriteria()).doesNotContainKeys(SubtitleState.COMPLETED_SUBTITLE, SubtitleState.FAILURE);
		assertThat(chain.spec().deadlineCriteria()).doesNotContainKeys(SubtitleState.COMPLETED_SUBTITLE, SubtitleState.FAILURE);
	}

	@Test
	@Verification("subtitle-028")
	@DisplayName("마감 기준은 네 상태 모두 24시간이다")
	void 마감_기준() {
		assertThat(chain.spec().deadlineCriteria()).hasSize(4).allSatisfy((state, criteria) ->
			assertThat(criteria.deadline()).isEqualTo(Duration.ofHours(24)));
	}

	@ParameterizedTest
	@EnumSource(value = SubtitleState.class, names = {"CREATED", "COMPLETED_SCRIPT"})
	@Verification("subtitle-028")
	@DisplayName("사용자 대기 상태의 마감 실패 예외는 사용자 응답 없음이다")
	void 사용자_대기_상태의_마감은_사용자_응답_없음이다(SubtitleState state) {
		assertThat(chain.spec().deadlineCriteria().get(state).failure()).isEqualTo(FailureException.NO_USER_RESPONSE);
	}

	@ParameterizedTest
	@EnumSource(value = SubtitleState.class, names = {"REQUEST_SCRIPT", "REQUEST_SUBTITLE"})
	@Verification("subtitle-028")
	@DisplayName("시스템 처리 상태의 마감 실패 예외는 처리 시간 초과다")
	void 시스템_처리_상태의_마감은_처리_시간_초과다(SubtitleState state) {
		assertThat(chain.spec().deadlineCriteria().get(state).failure()).isEqualTo(FailureException.PROCESSING_TIMEOUT);
	}

	@Test
	@DisplayName("시스템 구간은 임계를 넘겨야 멈춘 것이다 — 경계 포함 안 함")
	void 임계는_경계를_포함하지_않는다() {
		Job job = job(SubtitleState.REQUEST_SCRIPT, NOW.minusMinutes(30));

		assertThat(job.idleLongerThan(SubtitleChain.REDISPATCH.stallTime(), NOW)).isFalse();
		assertThat(job.idleLongerThan(SubtitleChain.REDISPATCH.stallTime(), NOW.plusSeconds(1))).isTrue();
	}

	@Test
	@Verification("subtitle-011")
	@DisplayName("자막 상품이 정하는 동반 행위는 없다")
	void 동반_행위는_없다() {
		assertThat(chain.spec().transitions()).extracting(Transition::accompanyAction).containsOnlyNulls();
	}

	@Test
	@Verification("subtitle-004")
	@DisplayName("업로드 완료의 후속 행위는 대본 생성 의뢰다")
	void 업로드_완료의_후속_행위() {
		locations();

		works.request(SubtitleChain.SPEC, job((SubtitleState) SubtitleChain.UPLOADED.to(), NOW));

		verify(workDispatcher).dispatch(SubtitleChain.PRODUCT, new WorkOrder(JOB_ID, SubtitleWorkerStage.SCRIPT, List.of("jobs/7/source"), List.of("jobs/7/script"), null));
	}

	@Test
	@Verification({"subtitle-006", "subtitle-051"})
	@DisplayName("확정의 후속 행위는 자막 생성 의뢰다")
	void 확정의_후속_행위() {
		locations();

		works.request(SubtitleChain.SPEC, job((SubtitleState) SubtitleChain.CONFIRMED.to(), NOW));

		verify(workDispatcher).dispatch(SubtitleChain.PRODUCT, new WorkOrder(JOB_ID, SubtitleWorkerStage.SUBTITLE,
			List.of("jobs/7/script", "jobs/7/source"), List.of("jobs/7/subtitle", "jobs/7/video"), null));
	}

	@Test
	@Verification("subtitle-012")
	@DisplayName("대본 워커 완료 · 자막 워커 완료에는 후속 행위가 없다")
	void 그_밖의_전이에는_후속_행위가_없다() {
		works.request(SubtitleChain.SPEC, job((SubtitleState) SubtitleChain.SCRIPT_DONE.to(), NOW));
		works.request(SubtitleChain.SPEC, job((SubtitleState) SubtitleChain.SUBTITLE_DONE.to(), NOW));

		verifyNoInteractions(workDispatcher);
	}

	@Test
	@Verification("subtitle-020")
	@DisplayName("워커 의뢰 구간의 작업은 시켜 둔 단계를 답하고, 그 밖은 거부한다")
	void 재요청은_시켜_둔_단계를_다시_맡긴다() {
		locations();

		works.request(SubtitleChain.SPEC, job(SubtitleState.REQUEST_SCRIPT, NOW));
		works.request(SubtitleChain.SPEC, job(SubtitleState.REQUEST_SUBTITLE, NOW));
		works.request(SubtitleChain.SPEC, job(SubtitleState.COMPLETED_SCRIPT, NOW));

		verify(workDispatcher).dispatch(SubtitleChain.PRODUCT,
			new WorkOrder(JOB_ID, SubtitleWorkerStage.SCRIPT, List.of("jobs/7/source"), List.of("jobs/7/script"), null));
		verify(workDispatcher).dispatch(SubtitleChain.PRODUCT, new WorkOrder(JOB_ID, SubtitleWorkerStage.SUBTITLE,
			List.of("jobs/7/script", "jobs/7/source"), List.of("jobs/7/subtitle", "jobs/7/video"), null));
		verify(workDispatcher, times(2)).dispatch(any(), any());
	}

	@Test
	@DisplayName("워커 의뢰 구간 밖의 재개는 거부된다")
	void 의뢰_구간_밖의_재요청은_아무것도_하지_않는다() {
		works.request(SubtitleChain.SPEC, job(SubtitleState.COMPLETED_SCRIPT, NOW));

		verifyNoInteractions(workDispatcher, artifactStorage);
	}

	@Test
	@DisplayName("워커 단계마다 떠나는 전이가 하나씩이다 — SCRIPT 는 대본 워커 완료, SUBTITLE 은 자막 워커 완료")
	void 워커_단계의_완료_전이() {
		assertThat(SubtitleChain.SPEC.completionTransitionOf("SCRIPT")).contains(SubtitleChain.SCRIPT_DONE);
		assertThat(SubtitleChain.SPEC.completionTransitionOf("SUBTITLE")).contains(SubtitleChain.SUBTITLE_DONE);
	}

	@Test
	@Verification({"subtitle-004", "subtitle-017"})
	@DisplayName("업로드 완료의 가드는 원본이 저장소에 있는 것이다")
	void 업로드_완료의_가드는_원본이다() {
		Job created = job(SubtitleState.CREATED, NOW);
		locations();
		assertThat(SubtitleChain.UPLOADED.passes(chain, created)).isFalse();

		when(artifactStorage.exists("jobs/7/source")).thenReturn(true);

		assertThat(SubtitleChain.UPLOADED.passes(chain, created)).isTrue();
	}

	@Test
	@Verification({"subtitle-005", "subtitle-018"})
	@DisplayName("대본 워커 완료의 가드는 대본이 저장소에 있는 것이다")
	void 대본_워커_완료의_가드는_대본이다() {
		Job requested = job(SubtitleState.REQUEST_SCRIPT, NOW);
		locations();
		assertThat(SubtitleChain.SCRIPT_DONE.passes(chain, requested)).isFalse();

		when(artifactStorage.exists("jobs/7/script")).thenReturn(true);

		assertThat(SubtitleChain.SCRIPT_DONE.passes(chain, requested)).isTrue();
	}

	@Test
	@Verification({"subtitle-008", "subtitle-009"})
	@DisplayName("자막 워커 완료의 가드는 자막 파일과 완성 영상이 저장소에 있는 것이다")
	void 자막_워커_완료의_가드는_자막_파일과_완성_영상이다() {
		Job requested = job(SubtitleState.REQUEST_SUBTITLE, NOW);
		locations();
		when(artifactStorage.exists("jobs/7/subtitle")).thenReturn(true);

		assertThat(SubtitleChain.SUBTITLE_DONE.passes(chain, requested)).isFalse();

		when(artifactStorage.exists("jobs/7/video")).thenReturn(true);

		assertThat(SubtitleChain.SUBTITLE_DONE.passes(chain, requested)).isTrue();
	}

	@Test
	@Verification("subtitle-058")
	@DisplayName("확정에는 가드가 없다 — 확정할 때 저장소를 보지 않는다")
	void 확정에는_가드가_없다() {
		assertThat(SubtitleChain.CONFIRMED.guarded()).isFalse();
	}

	@Test
	@Verification("subtitle-035")
	@DisplayName("대본 생성 완료 상태의 조회 링크는 대본 편집 링크다")
	void 대본_생성_완료의_링크() {
		List<LinkTarget> links = chain.spec().linkTargetsOf(SubtitleState.COMPLETED_SCRIPT);

		assertThat(links).containsExactly(LinkTarget.editable("script"));
		verifyNoInteractions(artifactStorage);
	}

	private void locations() {
		when(artifactStorage.locationOf(any(), any()))
			.thenAnswer(invocation -> "jobs/" + invocation.getArgument(0) + "/" + invocation.getArgument(1));
	}

	private static Job job(SubtitleState state, LocalDateTime lastTransitionedAt) {
		return new Job(JOB_ID, 42L, SubtitleChain.PRODUCT, state, lastTransitionedAt, 0, null, lastTransitionedAt, null, null, null);
	}
}
