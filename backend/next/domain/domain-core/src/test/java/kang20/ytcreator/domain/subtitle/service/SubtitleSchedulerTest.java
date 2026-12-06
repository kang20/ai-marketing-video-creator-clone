package kang20.ytcreator.domain.subtitle.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;
import kang20.ytcreator.domain.job.model.Job;
import kang20.ytcreator.domain.job.model.event.JobCompleted;
import kang20.ytcreator.domain.job.model.event.JobNotice;
import kang20.ytcreator.domain.job.service.JobScheduler;
import kang20.ytcreator.domain.job.service.implement.JobFailureWriter;
import kang20.ytcreator.domain.subtitle.SubtitleContextTest;
import kang20.ytcreator.domain.subtitle.SubtitleFixture;
import kang20.ytcreator.domain.subtitle.model.CompletionMilestone;
import kang20.ytcreator.domain.subtitle.model.SubtitleArtifact;
import kang20.ytcreator.domain.subtitle.model.SubtitleState;
import kang20.ytcreator.domain.subtitle.model.SubtitleWorkerStage;
import kang20.ytcreator.model.job.FailureException;
import kang20.ytcreator.model.job.Notice;
import kang20.ytcreator.storage.db.job.JobEntity;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;

class SubtitleSchedulerTest extends SubtitleContextTest {

	private static final Duration STALLED = Duration.ofMinutes(31);

	private static final Duration NOT_STALLED = Duration.ofMinutes(10);

	private static final Duration OVERDUE = Duration.ofHours(25);

	private static final Duration NOT_OVERDUE = Duration.ofHours(23);

	@Autowired
	private JobScheduler jobScheduler;

	@Autowired
	private JobFailureWriter jobFailureWriter;

	@Test
	@DisplayName("방치된 대기 작업은 ABANDONED 로 닫고 소모를 확정한다 — 되돌리지 않는다")
	void 방치된_대기_작업은_확정하고_닫는다() {
		Long jobId = subtitleJob(SubtitleState.COMPLETED_SCRIPT, OVERDUE).getId();

		jobScheduler.closeOverdue();

		assertThat(reload(jobId)).extracting(JobEntity::getState, JobEntity::getFailureException)
			.containsExactly(SubtitleState.FAILURE.name(), FailureException.NO_USER_RESPONSE);
		verify(entitlementUsagePort).confirm(jobId);
		verify(entitlementUsagePort, never()).release(anyLong());
	}

	@Test
	@Verification("subtitle-028")
	@DisplayName("시스템 구간의 상한 초과는 SERVER_FAULT 로 닫고 이용권을 되돌린다")
	void 시스템_구간_초과는_반환하고_닫는다() {
		Long jobId = subtitleJob(SubtitleState.REQUEST_SCRIPT, OVERDUE).getId();

		jobScheduler.closeOverdue();

		assertThat(reload(jobId)).extracting(JobEntity::getState, JobEntity::getFailureException)
			.containsExactly(SubtitleState.FAILURE.name(), FailureException.PROCESSING_TIMEOUT);
		verify(entitlementUsagePort).release(jobId);
	}

	@ParameterizedTest
	@EnumSource(value = SubtitleState.class, names = {"CREATED", "REQUEST_SCRIPT", "COMPLETED_SCRIPT", "REQUEST_SUBTITLE"})
	@Verification("subtitle-028")
	@DisplayName("실패는 진행 중 어느 상태에서든 사유와 함께 닫는다")
	void 진행_중_어느_상태든_마감된다(SubtitleState current) {
		Long jobId = subtitleJob(current, OVERDUE).getId();

		jobScheduler.closeOverdue();

		assertThat(reload(jobId).getState()).isEqualTo(SubtitleState.FAILURE.name());
		assertThat(reload(jobId).getFailureException()).isNotNull();
	}

	@Test
	@Verification("subtitle-028")
	@DisplayName("방치는 대기 구간에서 상한(24h)을 넘긴 것만이다")
	void 방치는_대기_구간만이다() {
		Long jobId = subtitleJob(SubtitleState.REQUEST_SUBTITLE, OVERDUE).getId();

		jobScheduler.closeOverdue();

		assertThat(reload(jobId).getFailureException()).isEqualTo(FailureException.PROCESSING_TIMEOUT);
	}

	@Test
	@DisplayName("상한 이내의 작업은 건드리지 않는다")
	void 상한_이내는_건드리지_않는다() {
		Long jobId = subtitleJob(SubtitleState.COMPLETED_SCRIPT, NOT_OVERDUE).getId();

		jobScheduler.closeOverdue();

		assertThat(reload(jobId).getState()).isEqualTo(SubtitleState.COMPLETED_SCRIPT.name());
		verifyNoInteractions(entitlementUsagePort);
	}

	@Test
	@DisplayName("완료된 작업은 실패로 가지 않는다")
	void 완료된_작업은_실패로_가지_않는다() {
		Long jobId = subtitleJob(SubtitleState.COMPLETED_SUBTITLE, OVERDUE).getId();

		jobScheduler.closeOverdue();

		assertThat(reload(jobId).getState()).isEqualTo(SubtitleState.COMPLETED_SUBTITLE.name());
	}

	@Test
	@DisplayName("종결된 작업은 마감 대상이 아니라 이용권 보상이 반복되지 않는다")
	void 종결된_작업은_보상이_반복되지_않는다() {
		subtitleJob(SubtitleState.COMPLETED_SUBTITLE, OVERDUE);
		failedSubtitleJob(FailureException.PROCESSING_TIMEOUT);

		jobScheduler.closeOverdue();

		verifyNoInteractions(entitlementUsagePort);
	}

	@Test
	@DisplayName("실패 재호출은 무시되고 첫 사유가 남는다")
	void 실패한_작업은_첫_사유를_남긴다() {
		Long jobId = SubtitleFixture.failed(jobRepository, owner, FailureException.REDISPATCH_EXHAUSTED, OVERDUE).getId();

		jobScheduler.closeOverdue();
		jobScheduler.redispatchStalled();

		assertThat(reload(jobId).getFailureException()).isEqualTo(FailureException.REDISPATCH_EXHAUSTED);
	}

	@Test
	@DisplayName("보상 호출 실패는 마감을 되돌려 다음 배치가 다시 시도한다 — 한 작업의 실패가 다른 작업을 막지 않는다")
	void 보상_실패는_마감을_되돌린다() {
		Long broken = subtitleJob(SubtitleState.REQUEST_SCRIPT, OVERDUE).getId();
		Long healthy = subtitleJob(SubtitleState.REQUEST_SUBTITLE, OVERDUE).getId();
		doThrow(new IllegalStateException("entitlement unavailable")).when(entitlementUsagePort).release(broken);

		jobScheduler.closeOverdue();

		assertThat(reload(broken).getState()).isEqualTo(SubtitleState.REQUEST_SCRIPT.name());
		assertThat(reload(healthy).getState()).isEqualTo(SubtitleState.FAILURE.name());
	}

	@Test
	@DisplayName("마감 실패는 다른 작업의 마감을 막지 않는다")
	void 마감_실패는_다른_마감을_막지_않는다() {
		Long broken = subtitleJob(SubtitleState.COMPLETED_SCRIPT, OVERDUE).getId();
		Long healthy = subtitleJob(SubtitleState.COMPLETED_SCRIPT, OVERDUE).getId();
		doThrow(new IllegalStateException("entitlement unavailable")).when(entitlementUsagePort).confirm(broken);

		jobScheduler.closeOverdue();

		assertThat(reload(healthy).getState()).isEqualTo(SubtitleState.FAILURE.name());
	}

	@Test
	@Verification("subtitle-020")
	@DisplayName("산출물 없이 멈춘 작업은 같은 단계로 다시 의뢰된다 — 재개 창을 새로 연다")
	void 멈춘_작업은_같은_단계로_다시_의뢰된다() {
		JobEntity job = subtitleJob(SubtitleState.REQUEST_SCRIPT, STALLED);
		LocalDateTime before = job.getLastTransitionedAt();

		jobScheduler.redispatchStalled();

		verify(workDispatcher).dispatch(SubtitleChain.PRODUCT, order(job.getId(), SubtitleWorkerStage.SCRIPT));
		assertThat(reload(job.getId()).getLastTransitionedAt()).isAfter(before);
	}

	@Test
	@Verification("subtitle-020")
	@DisplayName("재개는 멈춘 그 단계의 의뢰 사건을 다시 등록한다")
	void 재요청은_멈춘_단계를_다시_맡긴다() {
		Long jobId = subtitleJob(SubtitleState.REQUEST_SCRIPT, STALLED).getId();

		jobScheduler.redispatchStalled();

		verify(workDispatcher).dispatch(SubtitleChain.PRODUCT, order(jobId, SubtitleWorkerStage.SCRIPT));
		assertThat(reload(jobId).getState()).isEqualTo(SubtitleState.REQUEST_SCRIPT.name());
	}

	@Test
	@Verification("subtitle-020")
	@DisplayName("자막 단계의 멈춤도 그 단계로 다시 의뢰된다")
	void 자막_단계의_멈춤도_다시_의뢰된다() {
		Long jobId = subtitleJob(SubtitleState.REQUEST_SUBTITLE, STALLED).getId();

		jobScheduler.redispatchStalled();

		verify(workDispatcher).dispatch(SubtitleChain.PRODUCT, order(jobId, SubtitleWorkerStage.SUBTITLE));
	}

	@Test
	@Verification("subtitle-020")
	@DisplayName("재개는 한계까지만 허용되고 시각을 새로 찍는다")
	void 재요청은_한계까지만_허용된다() {
		JobEntity job = SubtitleFixture.redispatched(jobRepository, owner, SubtitleState.REQUEST_SCRIPT, 2, STALLED);

		jobScheduler.redispatchStalled();

		assertThat(reload(job.getId())).extracting(JobEntity::getRedispatchCount, JobEntity::getState)
			.containsExactly(3, SubtitleState.REQUEST_SCRIPT.name());
		assertThat(reload(job.getId()).getLastTransitionedAt()).isAfter(job.getLastTransitionedAt());
	}

	@Test
	@DisplayName("재개 한계를 다 쓰면 SERVER_FAULT 로 닫고 이용권을 되돌린다")
	void 한계를_다_쓰면_반환하고_닫는다() {
		Long jobId = SubtitleFixture.redispatched(jobRepository, owner, SubtitleState.REQUEST_SUBTITLE, 3, STALLED).getId();

		jobScheduler.redispatchStalled();

		assertThat(reload(jobId)).extracting(JobEntity::getState, JobEntity::getFailureException)
			.containsExactly(SubtitleState.FAILURE.name(), FailureException.REDISPATCH_EXHAUSTED);
		verify(entitlementUsagePort).release(jobId);
		verifyNoInteractions(workDispatcher);
	}

	@Test
	@DisplayName("재요청 한도는 상태마다 센다 — 대본 생성 요청에서 쓴 횟수는 자막 생성 요청으로 넘어가지 않는다")
	void 재요청_한도는_상태마다_센다() {
		JobEntity job = SubtitleFixture.redispatched(jobRepository, owner, SubtitleState.REQUEST_SCRIPT, 3, STALLED);
		job.moveTo(SubtitleState.REQUEST_SUBTITLE.name(), LocalDateTime.now().minus(STALLED));
		jobRepository.saveAndFlush(job);

		jobScheduler.redispatchStalled();

		verify(workDispatcher).dispatch(SubtitleChain.PRODUCT, order(job.getId(), SubtitleWorkerStage.SUBTITLE));
		assertThat(reload(job.getId()).getRedispatchCount()).isEqualTo(1);
	}

	@Test
	@Verification({"subtitle-054", "subtitle-061"})
	@DisplayName("대본이 이미 있는 멈춘 작업은 워커 없이 사용자 확정 대기로 전진한다")
	void 대본이_있으면_확정_대기로_전진한다() {
		Long jobId = subtitleJob(SubtitleState.REQUEST_SCRIPT, STALLED).getId();
		stored(jobId, SubtitleArtifact.SCRIPT);

		jobScheduler.redispatchStalled();

		assertThat(reload(jobId).getState()).isEqualTo(SubtitleState.COMPLETED_SCRIPT.name());
		verifyNoInteractions(workDispatcher);
		verify(completedListener).on(new JobCompleted(jobId, owner.userId(), SubtitleChain.PRODUCT,
			CompletionMilestone.SCRIPT_READY.name(), JobNotice.of(Notice.SCRIPT_READY)));
	}

	@Test
	@DisplayName("자막과 완성 영상이 다 있는 멈춘 작업은 워커 없이 완료로 닫고 소모를 확정한다")
	void 산출물이_다_있으면_완료로_닫는다() {
		Long jobId = subtitleJob(SubtitleState.REQUEST_SUBTITLE, STALLED).getId();
		stored(jobId, SubtitleArtifact.SUBTITLE, SubtitleArtifact.VIDEO);

		jobScheduler.redispatchStalled();

		assertThat(reload(jobId).getState()).isEqualTo(SubtitleState.COMPLETED_SUBTITLE.name());
		verify(entitlementUsagePort).confirm(jobId);
		verifyNoInteractions(workDispatcher);
	}

	@Test
	@DisplayName("자막만 있고 완성 영상이 없는 멈춘 작업은 조정하지 않고 그 단계를 다시 시킨다")
	void 반쪽_산출물은_다시_시킨다() {
		Long jobId = subtitleJob(SubtitleState.REQUEST_SUBTITLE, STALLED).getId();
		stored(jobId, SubtitleArtifact.SUBTITLE);

		jobScheduler.redispatchStalled();

		assertThat(reload(jobId).getState()).isEqualTo(SubtitleState.REQUEST_SUBTITLE.name());
		verify(workDispatcher).dispatch(SubtitleChain.PRODUCT, order(jobId, SubtitleWorkerStage.SUBTITLE));
	}

	@Test
	@DisplayName("저장소 확인 실패는 그 작업만 건너뛰고 다른 작업의 재개를 막지 않는다")
	void 저장소_확인_실패는_그_작업만_건너뛴다() {
		Long broken = subtitleJob(SubtitleState.REQUEST_SCRIPT, STALLED).getId();
		Long healthy = subtitleJob(SubtitleState.REQUEST_SCRIPT, STALLED).getId();
		doThrow(new IllegalStateException("storage unavailable")).when(artifactStorage)
			.exists(location(broken, SubtitleArtifact.SCRIPT));

		jobScheduler.redispatchStalled();

		verify(workDispatcher).dispatch(SubtitleChain.PRODUCT, order(healthy, SubtitleWorkerStage.SCRIPT));
		assertThat(reload(broken).getRedispatchCount()).isZero();
	}

	@Test
	@DisplayName("재개 실패는 다른 작업의 재개를 막지 않는다")
	void 재개_실패는_다른_재개를_막지_않는다() {
		Long broken = subtitleJob(SubtitleState.REQUEST_SCRIPT, STALLED).getId();
		Long healthy = subtitleJob(SubtitleState.REQUEST_SCRIPT, STALLED).getId();
		doThrow(new IllegalStateException("storage unavailable")).when(artifactStorage)
			.exists(location(broken, SubtitleArtifact.SCRIPT));

		jobScheduler.redispatchStalled();

		assertThat(reload(healthy).getRedispatchCount()).isEqualTo(1);
	}

	@Test
	@DisplayName("임계 이내면 재개하지 않는다 — 저장소도 묻지 않는다")
	void 임계_이내면_재개하지_않는다() {
		subtitleJob(SubtitleState.REQUEST_SCRIPT, NOT_STALLED);

		jobScheduler.redispatchStalled();

		verifyNoInteractions(workDispatcher);
		verify(artifactStorage, never()).exists(anyString());
	}

	@Test
	@DisplayName("사용자 대기 구간은 재개 대상이 아니다")
	void 사용자_대기_구간은_재개하지_않는다() {
		Long jobId = subtitleJob(SubtitleState.COMPLETED_SCRIPT, STALLED).getId();

		jobScheduler.redispatchStalled();

		assertThat(reload(jobId).getRedispatchCount()).isZero();
		verifyNoInteractions(workDispatcher);
	}

	@Test
	@DisplayName("재개 의뢰가 큐에 닿지 못해도 작업을 닫지 않는다")
	void 큐에_닿지_못해도_닫지_않는다() {
		Long jobId = subtitleJob(SubtitleState.REQUEST_SCRIPT, STALLED).getId();
		doThrow(new IllegalStateException("queue unavailable")).when(workDispatcher).dispatch(any(), any());

		jobScheduler.redispatchStalled();

		assertThat(reload(jobId)).extracting(JobEntity::getState, JobEntity::getRedispatchCount)
			.containsExactly(SubtitleState.REQUEST_SCRIPT.name(), 1);
	}

	@Test
	@DisplayName("마감 재판정은 그새 나아간 작업을 닫지 않는다")
	void 마감_재판정은_나아간_작업을_닫지_않는다() {
		Long jobId = subtitleJob(SubtitleState.COMPLETED_SCRIPT, OVERDUE).getId();

		jobFailureWriter.close(jobId, SubtitleState.REQUEST_SCRIPT, SubtitleChain.SYSTEM_DEADLINE);

		assertThat(reload(jobId).getState()).isEqualTo(SubtitleState.COMPLETED_SCRIPT.name());
		verifyNoInteractions(entitlementUsagePort);
	}

	@Test
	@DisplayName("재개 재판정은 그새 나아간 작업을 다시 시키지 않는다")
	void 재개_재판정은_나아간_작업을_다시_시키지_않는다() {
		Long jobId = subtitleJob(SubtitleState.COMPLETED_SCRIPT, STALLED).getId();

		jobFailureWriter.redispatch(jobId, SubtitleState.REQUEST_SCRIPT, SubtitleChain.REDISPATCH);

		assertThat(reload(jobId).getRedispatchCount()).isZero();
	}

	@Test
	@DisplayName("그새 워커 통지가 먼저 닿은 작업의 조정은 아무것도 하지 않는다")
	void 먼저_나아간_작업의_조정은_아무것도_하지_않는다() {
		Long jobId = subtitleJob(SubtitleState.COMPLETED_SCRIPT, STALLED).getId();
		LocalDateTime before = reload(jobId).getLastTransitionedAt();

		jobFailureWriter.redispatch(jobId, SubtitleState.REQUEST_SCRIPT, SubtitleChain.REDISPATCH);

		assertThat(reload(jobId).getLastTransitionedAt()).isEqualTo(before);
	}

	@Test
	@DisplayName("재판정에서 밀린 재개는 의뢰를 내지 않는다")
	void 밀린_재개는_의뢰를_내지_않는다() {
		Long jobId = subtitleJob(SubtitleState.COMPLETED_SCRIPT, STALLED).getId();

		Optional<Job> redispatched = jobFailureWriter.redispatch(jobId, SubtitleState.REQUEST_SCRIPT, SubtitleChain.REDISPATCH);

		assertThat(redispatched).isEmpty();
		verifyNoInteractions(workDispatcher);
	}

	@Test
	@DisplayName("원본 수신·재개·실패는 완료 사건을 등록하지 않는다")
	void 재개와_실패는_완료_사건이_없다() {
		subtitleJob(SubtitleState.REQUEST_SCRIPT, STALLED);
		subtitleJob(SubtitleState.COMPLETED_SCRIPT, OVERDUE);

		jobScheduler.redispatchStalled();
		jobScheduler.closeOverdue();

		verify(completedListener, never()).on(any());
	}
}
