package kang20.ytcreator.domain.subtitle.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.time.LocalDateTime;
import kang20.ytcreator.domain.job.JobFixture;
import kang20.ytcreator.domain.job.SampleChain.SampleState;
import kang20.ytcreator.domain.job.model.chain.JobState;
import kang20.ytcreator.domain.job.model.event.JobCompleted;
import kang20.ytcreator.domain.job.model.event.JobNotice;
import kang20.ytcreator.domain.job.service.WorkResultService;
import kang20.ytcreator.domain.subtitle.SubtitleContextTest;
import kang20.ytcreator.domain.subtitle.model.CompletionMilestone;
import kang20.ytcreator.domain.subtitle.model.SubtitleArtifact;
import kang20.ytcreator.domain.subtitle.model.SubtitleState;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.model.job.Notice;
import kang20.ytcreator.storage.db.job.JobEntity;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;

class SubtitleWorkCompletionTest extends SubtitleContextTest {

	@Autowired
	private WorkResultService workResultService;

	@Test
	@Verification("subtitle-005")
	@DisplayName("대본 통지로 작업 번호의 대본 위치가 달리고 사용자 확정 대기로 넘어간다")
	void 대본_통지는_사용자_확정_대기로_넘어간다() {
		Long jobId = subtitleJob(SubtitleState.REQUEST_SCRIPT).getId();
		stored(jobId, SubtitleArtifact.SCRIPT);

		JobState state = workResultService.done(SubtitleChain.PRODUCT, jobId, "SCRIPT");

		assertThat(state).isEqualTo(SubtitleState.COMPLETED_SCRIPT);
		verify(artifactStorage).exists(location(jobId, SubtitleArtifact.SCRIPT));
	}

	@Test
	@Verification("subtitle-005")
	@DisplayName("대본 통지는 작업 번호로 정해진 대본 위치를 달고 COMPLETED_SCRIPT 로 전이한다")
	void 대본_통지는_COMPLETED_SCRIPT_로_전이한다() {
		Long jobId = subtitleJob(SubtitleState.REQUEST_SCRIPT).getId();
		stored(jobId, SubtitleArtifact.SCRIPT);

		workResultService.done(SubtitleChain.PRODUCT, jobId, "SCRIPT");

		assertThat(reload(jobId).getState()).isEqualTo(SubtitleState.COMPLETED_SCRIPT.name());
	}

	@Test
	@Verification("subtitle-046")
	@DisplayName("0행 대본이 올라온 대본 통지도 COMPLETED_SCRIPT 로 전이한다")
	void 빈_대본_통지도_대본_생성_완료다() {
		Long jobId = subtitleJob(SubtitleState.REQUEST_SCRIPT).getId();
		stored(jobId, SubtitleArtifact.SCRIPT);

		JobState state = workResultService.done(SubtitleChain.PRODUCT, jobId, "SCRIPT");

		assertThat(state).isEqualTo(SubtitleState.COMPLETED_SCRIPT);
		assertThat(reload(jobId).getState()).isEqualTo(SubtitleState.COMPLETED_SCRIPT.name());
	}

	@Test
	@Verification({"subtitle-054", "subtitle-061"})
	@DisplayName("대본 통지는 SCRIPT_READY 완료 사건을 등록하고 받는 사람을 싣는다")
	void 대본_통지는_SCRIPT_READY_완료_사건을_낸다() {
		Long jobId = subtitleJob(SubtitleState.REQUEST_SCRIPT).getId();
		stored(jobId, SubtitleArtifact.SCRIPT);

		workResultService.done(SubtitleChain.PRODUCT, jobId, "SCRIPT");

		verify(completedListener).on(new JobCompleted(jobId, owner.userId(), SubtitleChain.PRODUCT,
			CompletionMilestone.SCRIPT_READY.name(), JobNotice.of(Notice.SCRIPT_READY)));
	}

	@Test
	@Verification("subtitle-018")
	@DisplayName("대본 실물이 없는 완료 통지는 거절되고 상태는 그대로다")
	void 대본이_없는_통지는_거절된다() {
		Long jobId = subtitleJob(SubtitleState.REQUEST_SCRIPT).getId();

		ThrowingCallable complete = () -> workResultService.done(SubtitleChain.PRODUCT, jobId, "SCRIPT");

		assertJob002(complete);
		assertThat(reload(jobId).getState()).isEqualTo(SubtitleState.REQUEST_SCRIPT.name());
	}

	@Test
	@DisplayName("중복 대본 통지는 한 번만 나아간다")
	void 중복_대본_통지는_한_번만_나아간다() {
		Long jobId = subtitleJob(SubtitleState.REQUEST_SCRIPT).getId();
		stored(jobId, SubtitleArtifact.SCRIPT);
		workResultService.done(SubtitleChain.PRODUCT, jobId, "SCRIPT");

		JobState retried = workResultService.done(SubtitleChain.PRODUCT, jobId, "SCRIPT");

		assertThat(retried).isEqualTo(SubtitleState.COMPLETED_SCRIPT);
		verify(completedListener, times(1)).on(any());
	}

	@Test
	@DisplayName("중복 대본 통지는 무시되고 첫 전이 시각이 남는다")
	void 중복_대본_통지는_첫_전이_시각을_남긴다() {
		Long jobId = subtitleJob(SubtitleState.REQUEST_SCRIPT).getId();
		stored(jobId, SubtitleArtifact.SCRIPT);
		workResultService.done(SubtitleChain.PRODUCT, jobId, "SCRIPT");
		LocalDateTime first = reload(jobId).getLastTransitionedAt();

		workResultService.done(SubtitleChain.PRODUCT, jobId, "SCRIPT");

		assertThat(reload(jobId).getLastTransitionedAt()).isEqualTo(first);
	}

	@Test
	@DisplayName("생성 상태에 온 대본 워커 완료는 오류 없이 현재 상태를 돌려준다")
	void 생성_상태의_대본_통지는_현재_상태다() {
		Long jobId = subtitleJob(SubtitleState.CREATED).getId();

		JobState state = workResultService.done(SubtitleChain.PRODUCT, jobId, "SCRIPT");

		assertThat(state).isEqualTo(SubtitleState.CREATED);
	}

	@ParameterizedTest
	@EnumSource(value = SubtitleState.class, names = {"COMPLETED_SCRIPT", "REQUEST_SUBTITLE", "COMPLETED_SUBTITLE", "FAILURE"})
	@DisplayName("지난 단계·닫힌 작업의 대본 통지는 무시된다")
	void 지난_단계의_대본_통지는_무시된다(SubtitleState current) {
		Long jobId = subtitleJob(current).getId();

		JobState state = workResultService.done(SubtitleChain.PRODUCT, jobId, "SCRIPT");

		assertThat(state).isEqualTo(current);
	}

	@ParameterizedTest
	@EnumSource(value = SubtitleState.class, names = {"REQUEST_SUBTITLE", "FAILURE"})
	@DisplayName("지난 단계·닫힌 작업의 대본 통지는 무시된다 — 상태가 되돌아가지 않는다")
	void 지난_단계의_대본_통지는_상태를_되돌리지_않는다(SubtitleState current) {
		Long jobId = subtitleJob(current).getId();
		stored(jobId, SubtitleArtifact.SCRIPT);

		workResultService.done(SubtitleChain.PRODUCT, jobId, "SCRIPT");

		assertThat(reload(jobId).getState()).isEqualTo(current.name());
	}

	@Test
	@DisplayName("없는 작업의 통지는 없는 작업 답이다")
	void 없는_작업의_통지는_없는_작업이다() {
		ThrowingCallable complete = () -> workResultService.done(SubtitleChain.PRODUCT, 987654321L, "SCRIPT");

		assertThatThrownBy(complete).isInstanceOf(CoreException.class)
			.extracting("errorType").isEqualTo(ErrorType.JOB_NOT_FOUND);
	}

	@Test
	@DisplayName("다른 상품의 작업에 온 워커 완료는 없는 작업 답이다")
	void 다른_상품의_작업의_통지는_없는_작업이다() {
		Long jobId = JobFixture.sample(jobRepository, owner, SampleState.WORKING, JUST_NOW).getId();

		ThrowingCallable complete = () -> workResultService.done(SubtitleChain.PRODUCT, jobId, "SCRIPT");

		assertThatThrownBy(complete).isInstanceOf(CoreException.class)
			.extracting("errorType").isEqualTo(ErrorType.JOB_NOT_FOUND);
	}

	@Test
	@Verification("subtitle-008")
	@DisplayName("자막 통지는 자막과 완성 영상 실물을 둘 다 확인하고 완료로 닫으며 소모를 확정한다")
	void 자막_통지는_둘_다_확인하고_완료한다() {
		Long jobId = subtitleJob(SubtitleState.REQUEST_SUBTITLE).getId();
		stored(jobId, SubtitleArtifact.SUBTITLE, SubtitleArtifact.VIDEO);

		JobState state = workResultService.done(SubtitleChain.PRODUCT, jobId, "SUBTITLE");

		assertThat(state).isEqualTo(SubtitleState.COMPLETED_SUBTITLE);
		verify(artifactStorage).exists(location(jobId, SubtitleArtifact.SUBTITLE));
		verify(artifactStorage).exists(location(jobId, SubtitleArtifact.VIDEO));
		verify(entitlementUsagePort).confirm(jobId);
	}

	@Test
	@Verification("subtitle-008")
	@DisplayName("자막 통지는 작업 번호로 정해진 자막 위치와 완성 영상 위치를 함께 달고 완료로 전이한다")
	void 자막_통지는_완료로_전이한다() {
		Long jobId = subtitleJob(SubtitleState.REQUEST_SUBTITLE).getId();
		stored(jobId, SubtitleArtifact.SUBTITLE, SubtitleArtifact.VIDEO);

		workResultService.done(SubtitleChain.PRODUCT, jobId, "SUBTITLE");

		assertThat(reload(jobId).getState()).isEqualTo(SubtitleState.COMPLETED_SUBTITLE.name());
	}

	@Test
	@Verification({"subtitle-054", "subtitle-061"})
	@DisplayName("자막 통지는 SUBTITLE_READY 완료 사건을 등록한다")
	void 자막_통지는_SUBTITLE_READY_완료_사건을_낸다() {
		Long jobId = subtitleJob(SubtitleState.REQUEST_SUBTITLE).getId();
		stored(jobId, SubtitleArtifact.SUBTITLE, SubtitleArtifact.VIDEO);

		workResultService.done(SubtitleChain.PRODUCT, jobId, "SUBTITLE");

		verify(completedListener).on(new JobCompleted(jobId, owner.userId(), SubtitleChain.PRODUCT,
			CompletionMilestone.SUBTITLE_READY.name(), JobNotice.of(Notice.VIDEO_READY)));
	}

	@Test
	@Verification("subtitle-009")
	@DisplayName("자막 실물이 없는 완료 통지는 거절되고 소모도 확정되지 않는다")
	void 자막이_없는_통지는_거절된다() {
		Long jobId = subtitleJob(SubtitleState.REQUEST_SUBTITLE).getId();
		stored(jobId, SubtitleArtifact.VIDEO);

		ThrowingCallable complete = () -> workResultService.done(SubtitleChain.PRODUCT, jobId, "SUBTITLE");

		assertJob002(complete);
		verify(entitlementUsagePort, never()).confirm(anyLong());
	}

	@Test
	@Verification("subtitle-009")
	@DisplayName("자막만 있고 완성 영상이 없으면 거절된다 — 반쪽으로 종결되지 않는다")
	void 완성_영상이_없으면_거절된다() {
		Long jobId = subtitleJob(SubtitleState.REQUEST_SUBTITLE).getId();
		stored(jobId, SubtitleArtifact.SUBTITLE);

		ThrowingCallable complete = () -> workResultService.done(SubtitleChain.PRODUCT, jobId, "SUBTITLE");

		assertJob002(complete);
		assertThat(reload(jobId).getState()).isEqualTo(SubtitleState.REQUEST_SUBTITLE.name());
	}

	@Test
	@DisplayName("중복 자막 통지에 소모 확정은 두 번 불리지 않는다")
	void 중복_자막_통지에_확정은_한_번이다() {
		Long jobId = subtitleJob(SubtitleState.REQUEST_SUBTITLE).getId();
		stored(jobId, SubtitleArtifact.SUBTITLE, SubtitleArtifact.VIDEO);
		workResultService.done(SubtitleChain.PRODUCT, jobId, "SUBTITLE");

		workResultService.done(SubtitleChain.PRODUCT, jobId, "SUBTITLE");

		verify(entitlementUsagePort, times(1)).confirm(jobId);
	}

	@Test
	@DisplayName("중복·닫힌 작업의 자막 통지는 무시된다")
	void 닫힌_작업의_자막_통지는_무시된다() {
		Long jobId = subtitleJob(SubtitleState.COMPLETED_SUBTITLE).getId();

		JobState state = workResultService.done(SubtitleChain.PRODUCT, jobId, "SUBTITLE");

		assertThat(state).isEqualTo(SubtitleState.COMPLETED_SUBTITLE);
		verify(completedListener, never()).on(any());
	}

	@ParameterizedTest
	@EnumSource(value = SubtitleState.class, names = {"CREATED", "REQUEST_SCRIPT", "COMPLETED_SCRIPT"})
	@DisplayName("자막 생성 요청 이전 상태에 온 자막 워커 완료는 오류 없이 현재 상태를 돌려준다")
	void 의뢰_전_자막_통지는_현재_상태다(SubtitleState current) {
		Long jobId = subtitleJob(current).getId();

		JobState state = workResultService.done(SubtitleChain.PRODUCT, jobId, "SUBTITLE");

		assertThat(state).isEqualTo(current);
	}

	@Test
	@DisplayName("닫힌 작업의 자막 통지는 무시되고 확정도 없다")
	void 실패한_작업의_자막_통지는_확정이_없다() {
		Long jobId = subtitleJob(SubtitleState.FAILURE).getId();

		JobState state = workResultService.done(SubtitleChain.PRODUCT, jobId, "SUBTITLE");

		assertThat(state).isEqualTo(SubtitleState.FAILURE);
		verify(entitlementUsagePort, never()).confirm(anyLong());
	}

	@Test
	@DisplayName("소모 확정 실패는 완료 전이를 되돌린다 — 재전송이 다시 기회를 가진다")
	void 확정_실패는_전이를_되돌린다() {
		Long jobId = subtitleJob(SubtitleState.REQUEST_SUBTITLE).getId();
		stored(jobId, SubtitleArtifact.SUBTITLE, SubtitleArtifact.VIDEO);
		doThrow(new IllegalStateException("entitlement unavailable")).when(entitlementUsagePort).confirm(jobId);

		ThrowingCallable complete = () -> workResultService.done(SubtitleChain.PRODUCT, jobId, "SUBTITLE");

		assertThatThrownBy(complete).isInstanceOf(IllegalStateException.class);
		assertThat(reload(jobId).getState()).isEqualTo(SubtitleState.REQUEST_SUBTITLE.name());
	}

	@Test
	@Verification("subtitle-019")
	@DisplayName("워커 완료는 저장소 확인에 실패하면 전이하지 않는다")
	void 저장소_확인_실패는_전이하지_않는다() {
		JobEntity job = subtitleJob(SubtitleState.REQUEST_SCRIPT);
		doThrow(new IllegalStateException("storage unavailable")).when(artifactStorage)
			.exists(location(job.getId(), SubtitleArtifact.SCRIPT));

		ThrowingCallable complete = () -> workResultService.done(SubtitleChain.PRODUCT, job.getId(), "SCRIPT");

		assertThatThrownBy(complete).isInstanceOf(IllegalStateException.class);
		assertThat(reload(job.getId()).getState()).isEqualTo(SubtitleState.REQUEST_SCRIPT.name());
	}

	private static void assertJob002(ThrowingCallable callable) {
		assertThatThrownBy(callable).isInstanceOf(CoreException.class)
			.extracting("errorType").isEqualTo(ErrorType.JOB_STATE_MISMATCH);
	}
}
