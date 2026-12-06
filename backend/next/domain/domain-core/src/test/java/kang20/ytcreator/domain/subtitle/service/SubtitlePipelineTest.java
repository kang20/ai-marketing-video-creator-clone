package kang20.ytcreator.domain.subtitle.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import kang20.ytcreator.domain.job.model.ArtifactLink;
import kang20.ytcreator.domain.job.service.JobService;
import kang20.ytcreator.domain.job.service.WorkResultService;
import kang20.ytcreator.domain.subtitle.SubtitleContextTest;
import kang20.ytcreator.domain.subtitle.model.SubtitleArtifact;
import kang20.ytcreator.domain.subtitle.model.SubtitleOpened;
import kang20.ytcreator.domain.subtitle.model.SubtitleState;
import kang20.ytcreator.domain.subtitle.model.SubtitleWorkerStage;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class SubtitlePipelineTest extends SubtitleContextTest {

	@Autowired
	private SubtitleService subtitleService;

	@Autowired
	private WorkResultService workResultService;

	@Autowired
	private JobService jobService;

	@Test
	@Verification({"subtitle-004", "subtitle-005", "subtitle-006", "subtitle-008", "subtitle-036"})
	@DisplayName("열기부터 자막 완성까지 실배선으로 이어지고, 소모는 한 번 잡혀 한 번 확정된다")
	void 열기부터_자막_완성까지_이어진다() {
		SubtitleOpened opened = subtitleService.open(owner);
		Long jobId = opened.jobId();
		stored(jobId, SubtitleArtifact.SOURCE);
		subtitleService.completeUpload(owner, jobId);
		stored(jobId, SubtitleArtifact.SCRIPT);
		workResultService.done(SubtitleChain.PRODUCT, jobId, "SCRIPT");
		subtitleService.confirm(owner, jobId);
		stored(jobId, SubtitleArtifact.SUBTITLE, SubtitleArtifact.VIDEO);

		workResultService.done(SubtitleChain.PRODUCT, jobId, "SUBTITLE");

		assertThat(reload(jobId).getState()).isEqualTo(SubtitleState.COMPLETED_SUBTITLE.name());
		verify(entitlementUsagePort, times(1)).reserve(owner.userId(), jobId);
		verify(entitlementUsagePort, times(1)).confirm(jobId);
		verify(workDispatcher).dispatch(SubtitleChain.PRODUCT, order(jobId, SubtitleWorkerStage.SCRIPT));
		verify(workDispatcher).dispatch(SubtitleChain.PRODUCT, order(jobId, SubtitleWorkerStage.SUBTITLE));
		assertThat(jobService.detail(owner, jobId).links()).extracting(ArtifactLink::artifact)
			.containsExactly("subtitle", "video");
	}

	@Test
	@Verification({"subtitle-006", "subtitle-008"})
	@DisplayName("빈 대본도 확정하면 자막 워커를 거쳐 완성되고, 소모는 자막 워커 완료에서 확정된다")
	void 빈_대본도_자막_워커를_거쳐_완성된다() {
		Long jobId = subtitleService.open(owner).jobId();
		stored(jobId, SubtitleArtifact.SOURCE);
		subtitleService.completeUpload(owner, jobId);
		stored(jobId, SubtitleArtifact.SCRIPT);
		workResultService.done(SubtitleChain.PRODUCT, jobId, "SCRIPT");

		subtitleService.confirm(owner, jobId);
		verify(entitlementUsagePort, never()).confirm(jobId);
		stored(jobId, SubtitleArtifact.SUBTITLE, SubtitleArtifact.VIDEO);
		workResultService.done(SubtitleChain.PRODUCT, jobId, "SUBTITLE");

		assertThat(reload(jobId).getState()).isEqualTo(SubtitleState.COMPLETED_SUBTITLE.name());
		verify(entitlementUsagePort).confirm(jobId);
		verify(workDispatcher).dispatch(SubtitleChain.PRODUCT, order(jobId, SubtitleWorkerStage.SUBTITLE));
	}

	@Test
	@Verification("subtitle-005")
	@DisplayName("워커가 붙기 전 단계에서는 어떤 소모도 확정되지 않는다")
	void 워커_전_단계에서는_확정이_없다() {
		Long jobId = subtitleService.open(owner).jobId();
		stored(jobId, SubtitleArtifact.SOURCE);
		subtitleService.completeUpload(owner, jobId);
		stored(jobId, SubtitleArtifact.SCRIPT);

		workResultService.done(SubtitleChain.PRODUCT, jobId, "SCRIPT");

		verify(entitlementUsagePort, never()).confirm(anyLong());
		verify(entitlementUsagePort, never()).release(anyLong());
	}
}
