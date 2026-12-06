package kang20.ytcreator.domain.subtitle.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import kang20.ytcreator.domain.job.model.chain.ArtifactAccess;
import kang20.ytcreator.domain.job.JobFixture;
import kang20.ytcreator.domain.job.SampleChain.SampleState;
import kang20.ytcreator.domain.job.SampleChain;
import kang20.ytcreator.domain.job.model.ArtifactLink;
import kang20.ytcreator.domain.job.model.Job;
import kang20.ytcreator.domain.job.model.JobDetail;
import kang20.ytcreator.domain.job.model.chain.JobState;
import kang20.ytcreator.domain.job.model.WorkOrder;
import kang20.ytcreator.domain.job.service.JobService;
import kang20.ytcreator.domain.job.service.JobTransitionService;
import kang20.ytcreator.domain.subtitle.SubtitleContextTest;
import kang20.ytcreator.domain.subtitle.model.SubtitleArtifact;
import kang20.ytcreator.domain.subtitle.model.SubtitleOpened;
import kang20.ytcreator.domain.subtitle.model.SubtitleState;
import kang20.ytcreator.domain.subtitle.model.SubtitleWorkerStage;
import kang20.ytcreator.model.auth.UserContext;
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

class SubtitleServiceTest extends SubtitleContextTest {

	@Autowired
	private SubtitleService subtitleService;

	@Autowired
	private JobService jobService;

	@Autowired
	private JobTransitionService jobTransitionService;

	@Test
	@Verification("subtitle-034")
	@DisplayName("작업 열기는 소모와 한 호출로 묶여 업로드 링크를 돌려준다")
	void 열기는_예약과_함께_업로드_링크를_돌려준다() {
		SubtitleOpened opened = subtitleService.open(owner);

		assertThat(opened.uploadUrl()).isEqualTo(STORAGE_HOST + location(opened.jobId(), SubtitleArtifact.SOURCE) + "?write");
		verify(entitlementUsagePort).reserve(owner.userId(), opened.jobId());
	}

	@Test
	@Verification("subtitle-003")
	@DisplayName("열린 작업은 CREATED 로 태어나고 소유자와 전이 시각이 기록된다")
	void 열린_작업은_CREATED_다() {
		SubtitleOpened opened = subtitleService.open(owner);

		JobEntity saved = reload(opened.jobId());

		assertThat(saved).extracting(JobEntity::getState, JobEntity::getUserId, JobEntity::getProduct)
			.containsExactly(SubtitleState.CREATED.name(), owner.userId(), SubtitleChain.PRODUCT);
		assertThat(saved.getLastTransitionedAt()).isNotNull();
	}

	@Test
	@DisplayName("소모가 거부되면 작업도 태어나지 않는다 — 결제 계열의 코드가 그대로 답이다")
	void 예약이_거부되면_작업도_태어나지_않는다() {
		doThrow(new CoreException(ErrorType.ENTITLEMENT_UNAVAILABLE)).when(entitlementUsagePort).reserve(anyLong(), anyLong());

		ThrowingCallable open = () -> subtitleService.open(owner);

		assertThatThrownBy(open).isInstanceOf(CoreException.class)
			.extracting("errorType").isEqualTo(ErrorType.ENTITLEMENT_UNAVAILABLE);
		assertThat(jobRepository.count()).isZero();
	}

	@Test
	@Verification({"subtitle-004", "subtitle-014"})
	@DisplayName("원본 실물이 확인되면 대본 생성 의뢰가 발행되고 큐로 넘어간다 — 소모를 다시 판정하지 않는다")
	void 원본이_있으면_대본_생성을_의뢰한다() {
		Long jobId = subtitleJob(SubtitleState.CREATED).getId();
		stored(jobId, SubtitleArtifact.SOURCE);

		JobState state = subtitleService.completeUpload(owner, jobId);

		assertThat(state).isEqualTo(SubtitleState.REQUEST_SCRIPT);
		verify(workDispatcher).dispatch(SubtitleChain.PRODUCT, order(jobId, SubtitleWorkerStage.SCRIPT));
		verifyNoInteractions(entitlementUsagePort);
	}

	@Test
	@Verification("subtitle-004")
	@DisplayName("원본 수신 확인은 원본 키를 채번하고 REQUEST_SCRIPT 로 전이한다")
	void 업로드_완료는_REQUEST_SCRIPT_로_전이한다() {
		Long jobId = subtitleJob(SubtitleState.CREATED).getId();
		stored(jobId, SubtitleArtifact.SOURCE);

		subtitleService.completeUpload(owner, jobId);

		assertThat(reload(jobId).getState()).isEqualTo(SubtitleState.REQUEST_SCRIPT.name());
	}

	@Test
	@Verification("subtitle-017")
	@DisplayName("원본 실물이 없으면 전이하지 않는다 — 의뢰도 소모도 일어나지 않는다")
	void 원본이_없으면_전이하지_않는다() {
		Long jobId = subtitleJob(SubtitleState.CREATED).getId();

		ThrowingCallable upload = () -> subtitleService.completeUpload(owner, jobId);

		assertJob002(upload);
		assertThat(reload(jobId).getState()).isEqualTo(SubtitleState.CREATED.name());
		verifyNoInteractions(workDispatcher, entitlementUsagePort);
	}

	@Test
	@Verification("subtitle-019")
	@DisplayName("저장소 확인 실패는 삼키지 않고 전이도 하지 않는다")
	void 저장소_확인_실패는_삼키지_않는다() {
		Long jobId = subtitleJob(SubtitleState.CREATED).getId();
		doThrow(new IllegalStateException("storage unavailable")).when(artifactStorage).exists(anyString());

		ThrowingCallable upload = () -> subtitleService.completeUpload(owner, jobId);

		assertThatThrownBy(upload).isInstanceOf(IllegalStateException.class);
		assertThat(reload(jobId).getState()).isEqualTo(SubtitleState.CREATED.name());
		verifyNoInteractions(workDispatcher);
	}

	@Test
	@DisplayName("원본 수신 재요청은 다시 의뢰하지 않는다")
	void 업로드_완료_재요청은_다시_의뢰하지_않는다() {
		Long jobId = subtitleJob(SubtitleState.REQUEST_SCRIPT).getId();
		stored(jobId, SubtitleArtifact.SOURCE);

		JobState state = subtitleService.completeUpload(owner, jobId);

		assertThat(state).isEqualTo(SubtitleState.REQUEST_SCRIPT);
		verifyNoInteractions(workDispatcher);
	}

	@Test
	@DisplayName("원본 수신 재요청은 오류가 아니라 무시되고 시각도 그대로다 — 의뢰도 다시 등록하지 않는다")
	void 업로드_완료_재요청은_시각을_바꾸지_않는다() {
		JobEntity job = subtitleJob(SubtitleState.REQUEST_SCRIPT);
		LocalDateTime before = reload(job.getId()).getLastTransitionedAt();

		subtitleService.completeUpload(owner, job.getId());

		assertThat(reload(job.getId()).getLastTransitionedAt()).isEqualTo(before);
		verify(artifactStorage, never()).exists(anyString());
	}

	@ParameterizedTest
	@EnumSource(value = SubtitleState.class, names = {"COMPLETED_SCRIPT", "REQUEST_SUBTITLE", "COMPLETED_SUBTITLE", "FAILURE"})
	@DisplayName("이미 넘어간 작업이나 실패한 작업에 온 업로드 완료는 오류 없이 현재 상태를 돌려준다")
	void 넘어간_작업의_업로드_완료는_현재_상태다(SubtitleState current) {
		Long jobId = subtitleJob(current).getId();

		JobState state = subtitleService.completeUpload(owner, jobId);

		assertThat(state).isEqualTo(current);
	}

	@Test
	@DisplayName("남의 작업은 저장소를 확인하기 전에 없는 작업과 같은 답으로 끊긴다")
	void 남의_작업은_저장소_확인_전에_끊긴다() {
		Long jobId = subtitleJob(SubtitleState.CREATED).getId();
		UserContext other = JobFixture.newUser();

		ThrowingCallable upload = () -> subtitleService.completeUpload(other, jobId);

		assertSubtitle001(upload);
		verify(artifactStorage, never()).exists(anyString());
	}

	@Test
	@DisplayName("다른 상품의 작업에 온 자막 이벤트는 없는 작업과 같은 답이다")
	void 다른_상품의_작업은_없는_작업이다() {
		Long jobId = JobFixture.sample(jobRepository, owner, SampleState.RECEIVED, JUST_NOW).getId();

		ThrowingCallable upload = () -> subtitleService.completeUpload(owner, jobId);

		assertSubtitle001(upload);
	}

	@Test
	@Verification("subtitle-006")
	@DisplayName("확정은 빈 대본 판정을 우리가 하고 자막 산출 의뢰를 발행한다")
	void 확정은_자막을_의뢰한다() {
		Long jobId = subtitleJob(SubtitleState.COMPLETED_SCRIPT).getId();

		JobState state = subtitleService.confirm(owner, jobId);

		assertThat(state).isEqualTo(SubtitleState.REQUEST_SUBTITLE);
		verify(workDispatcher).dispatch(SubtitleChain.PRODUCT, order(jobId, SubtitleWorkerStage.SUBTITLE));
	}

	@Test
	@Verification({"subtitle-058", "subtitle-006"})
	@DisplayName("확정할 때 서버는 저장소의 대본을 읽지 않는다 — 빈 대본도 다른 대본과 같이 자막 생성에 맡긴다")
	void 확정은_저장소를_보지_않는다() {
		Long jobId = subtitleJob(SubtitleState.COMPLETED_SCRIPT).getId();

		subtitleService.confirm(owner, jobId);

		verify(artifactStorage, never()).exists(anyString());
		verify(artifactStorage, never()).signedUrl(anyString(), any(ArtifactAccess.class));
	}

	@Test
	@Verification({"subtitle-001", "subtitle-006"})
	@DisplayName("확정은 내용이 있으면 REQUEST_SUBTITLE 로 간다 — 머무는 확정 상태는 없다")
	void 내용이_있는_확정은_REQUEST_SUBTITLE_다() {
		Long jobId = subtitleJob(SubtitleState.COMPLETED_SCRIPT).getId();

		subtitleService.confirm(owner, jobId);

		assertThat(reload(jobId).getState()).isEqualTo(SubtitleState.REQUEST_SUBTITLE.name());
		verify(entitlementUsagePort, never()).confirm(anyLong());
	}

	@Test
	@Verification("subtitle-051")
	@DisplayName("원본이 살아 있는 작업은 완성 영상까지 만든다")
	void 원본이_살아_있으면_완성_영상까지_의뢰한다() {
		Long jobId = subtitleJob(SubtitleState.COMPLETED_SCRIPT).getId();

		subtitleService.confirm(owner, jobId);

		verify(workDispatcher).dispatch(eq(SubtitleChain.PRODUCT), argThatOutputs(jobId, SubtitleArtifact.SUBTITLE, SubtitleArtifact.VIDEO));
	}

	@Test
	@DisplayName("확정 재요청은 판정도 의뢰도 다시 하지 않는다")
	void 확정_재요청은_판정도_의뢰도_없다() {
		Long jobId = subtitleJob(SubtitleState.REQUEST_SUBTITLE).getId();

		JobState state = subtitleService.confirm(owner, jobId);

		assertThat(state).isEqualTo(SubtitleState.REQUEST_SUBTITLE);
		verify(artifactStorage, never()).exists(anyString());
		verifyNoInteractions(workDispatcher);
	}

	@Test
	@DisplayName("확정 재요청은 오류가 아니라 현재 상태를 돌려준다 — 되돌아가지도 않는다")
	void 완료_뒤_확정은_현재_상태다() {
		Long jobId = subtitleJob(SubtitleState.COMPLETED_SUBTITLE).getId();

		JobState state = subtitleService.confirm(owner, jobId);

		assertThat(state).isEqualTo(SubtitleState.COMPLETED_SUBTITLE);
		verify(entitlementUsagePort, never()).confirm(anyLong());
	}

	@ParameterizedTest
	@EnumSource(value = SubtitleState.class, names = {"CREATED", "REQUEST_SCRIPT", "FAILURE"})
	@DisplayName("대본 생성 완료가 아닌 작업에 온 확정은 판정도 의뢰도 하지 않고 현재 상태를 돌려준다")
	void 대본_생성_완료가_아닌_확정은_현재_상태다(SubtitleState current) {
		Long jobId = subtitleJob(current).getId();

		JobState state = subtitleService.confirm(owner, jobId);

		assertThat(state).isEqualTo(current);
		verify(artifactStorage, never()).exists(anyString());
		verifyNoInteractions(workDispatcher);
	}

	@Test
	@Verification("subtitle-035")
	@DisplayName("조회는 대기 구간에서만 대본 편집 링크를 연다 — 다른 상태는 상태만 답한다")
	void 대기_구간_조회는_편집_링크를_연다() {
		Long jobId = subtitleJob(SubtitleState.COMPLETED_SCRIPT).getId();

		JobDetail detail = jobService.detail(owner, jobId);

		assertThat(detail.links()).containsExactly(
			new ArtifactLink("script", STORAGE_HOST + location(jobId, SubtitleArtifact.SCRIPT) + "?read_write"));
	}

	@Test
	@Verification("subtitle-060")
	@DisplayName("생성 상태 작업의 조회는 원본 업로드 링크 하나를 준다 — 업로드 전에 이탈한 사용자가 돌아와 올린다")
	void 생성_상태_조회는_업로드_링크를_준다() {
		Long jobId = subtitleJob(SubtitleState.CREATED).getId();

		JobDetail detail = jobService.detail(owner, jobId);

		assertThat(detail.links()).containsExactly(
			new ArtifactLink("source", STORAGE_HOST + location(jobId, SubtitleArtifact.SOURCE) + "?write"));
	}

	@ParameterizedTest
	@EnumSource(value = SubtitleState.class, names = {"REQUEST_SCRIPT", "REQUEST_SUBTITLE", "FAILURE"})
	@Verification("subtitle-037")
	@DisplayName("그 밖의 상태에는 링크를 주지 않는다")
	void 그_밖의_상태에는_링크가_없다(SubtitleState current) {
		Long jobId = subtitleJob(current).getId();

		JobDetail detail = jobService.detail(owner, jobId);

		assertThat(detail.links()).isEmpty();
	}

	@Test
	@Verification("subtitle-037")
	@DisplayName("확정 뒤에는 편집 링크가 다시 열리지 않는다")
	void 확정_뒤에는_편집_링크가_없다() {
		Long jobId = subtitleJob(SubtitleState.REQUEST_SUBTITLE).getId();

		JobDetail detail = jobService.detail(owner, jobId);

		assertThat(detail.links()).isEmpty();
		verify(artifactStorage, never()).signedUrl(anyString(), any(ArtifactAccess.class));
	}

	@Test
	@Verification("subtitle-036")
	@DisplayName("완료 조회는 자막 링크·완성 영상 링크·형식을 함께 준다 — 이용권이 없어도")
	void 완료_조회는_자막과_완성_영상_링크를_준다() {
		Long jobId = subtitleJob(SubtitleState.COMPLETED_SUBTITLE).getId();
		stored(jobId, SubtitleArtifact.SUBTITLE, SubtitleArtifact.VIDEO);

		JobDetail detail = jobService.detail(owner, jobId);

		assertThat(detail.links()).extracting(ArtifactLink::artifact).containsExactly("subtitle", "video");
		verifyNoInteractions(entitlementUsagePort);
	}

	@Test
	@DisplayName("실패한 작업 조회는 오류가 아니라 상태와 사유를 답한다")
	void 실패한_작업_조회는_상태와_사유다() {
		Long jobId = failedSubtitleJob(FailureException.PROCESSING_TIMEOUT).getId();

		JobDetail detail = jobService.detail(owner, jobId);

		assertThat(detail.job()).extracting(Job::state, Job::failure)
			.containsExactly(SubtitleState.FAILURE, FailureException.PROCESSING_TIMEOUT);
	}

	@Test
	@DisplayName("조회는 전이 시각을 갱신하지 않고 저장소도 부르지 않는다")
	void 조회는_시각을_갱신하지_않는다() {
		JobEntity job = subtitleJob(SubtitleState.REQUEST_SCRIPT);
		LocalDateTime before = reload(job.getId()).getLastTransitionedAt();

		jobService.detail(owner, job.getId());

		assertThat(reload(job.getId()).getLastTransitionedAt()).isEqualTo(before);
		verify(artifactStorage, never()).exists(anyString());
	}

	@Test
	@DisplayName("조회와 수령에는 이용 게이트가 걸리지 않는다")
	void 조회와_수령에는_이용_게이트가_없다() {
		Long jobId = subtitleJob(SubtitleState.COMPLETED_SUBTITLE).getId();
		stored(jobId, SubtitleArtifact.SUBTITLE, SubtitleArtifact.VIDEO);

		jobService.detail(owner, jobId);
		jobService.list(owner);

		verifyNoInteractions(entitlementUsagePort);
	}

	@Test
	@DisplayName("없는 작업과 남의 작업은 같은 답이다")
	void 없는_작업과_남의_작업은_같은_답이다() {
		Long jobId = subtitleJob(SubtitleState.COMPLETED_SCRIPT).getId();
		UserContext other = JobFixture.newUser();

		ThrowingCallable others = () -> subtitleService.confirm(other, jobId);
		ThrowingCallable missing = () -> subtitleService.confirm(owner, 987654321L);

		assertSubtitle001(others);
		assertSubtitle001(missing);
	}

	@Test
	@DisplayName("소유자 판정 — 만든 사용자만 참이다")
	void 소유자만_확정할_수_있다() {
		Long jobId = subtitleJob(SubtitleState.COMPLETED_SCRIPT).getId();

		ThrowingCallable confirm = () -> subtitleService.confirm(JobFixture.newUser(), jobId);

		assertSubtitle001(confirm);
		assertThat(reload(jobId).getState()).isEqualTo(SubtitleState.COMPLETED_SCRIPT.name());
	}

	@Test
	@DisplayName("쓰기 빈도 소유권을 다시 확인한다")
	void 쓰기에서_소유권을_다시_확인한다() {
		Long jobId = subtitleJob(SubtitleState.CREATED).getId();

		ThrowingCallable fire = () -> jobTransitionService.fire(JobFixture.newUser(), jobId, SubtitleChain.UPLOADED);

		assertSubtitle001(fire);
	}

	@Test
	@DisplayName("목록은 내 작업만 최신순으로 상태를 담는다 — 저장소를 부르지 않는다")
	void 목록은_내_작업만_최신순이다() {
		Long inProgress = subtitleJob(SubtitleState.REQUEST_SCRIPT).getId();
		Long completed = subtitleJob(SubtitleState.COMPLETED_SUBTITLE).getId();
		JobFixture.sample(jobRepository, JobFixture.newUser(), SampleState.RECEIVED, JUST_NOW);

		List<Job> jobs = jobService.list(owner);

		assertThat(jobs).extracting(Job::id, Job::state).containsExactly(
			tuple(completed, SubtitleState.COMPLETED_SUBTITLE),
			tuple(inProgress, SubtitleState.REQUEST_SCRIPT));
		verify(artifactStorage, never()).exists(anyString());
		verify(artifactStorage, never()).signedUrl(anyString(), any(ArtifactAccess.class));
	}

	@Test
	@DisplayName("빈 목록은 실패가 아니라 빈 jobs 로 답한다")
	void 빈_목록은_빈_jobs_다() {
		List<Job> jobs = jobService.list(JobFixture.newUser());

		assertThat(jobs).isEmpty();
	}

	@Test
	@DisplayName("자막 작업은 다른 상품의 작업과 한 목록에 담긴다")
	void 자막_작업은_한_목록에_담긴다() {
		subtitleJob(SubtitleState.REQUEST_SCRIPT);
		JobFixture.sample(jobRepository, owner, SampleState.RECEIVED, JUST_NOW);

		List<Job> jobs = jobService.list(owner);

		assertThat(jobs).extracting(Job::product).containsExactly(SampleChain.PRODUCT, SubtitleChain.PRODUCT);
	}

	private WorkOrder argThatOutputs(Long jobId, SubtitleArtifact... artifacts) {
		List<String> outputs = Arrays.stream(artifacts).map(artifact -> location(jobId, artifact)).toList();
		return argThat(order -> order.outputs().equals(outputs));
	}

	private static void assertSubtitle001(ThrowingCallable callable) {
		assertThatThrownBy(callable).isInstanceOf(CoreException.class)
			.extracting("errorType").isEqualTo(ErrorType.JOB_NOT_FOUND);
	}

	private static void assertJob002(ThrowingCallable callable) {
		assertThatThrownBy(callable).isInstanceOf(CoreException.class)
			.extracting("errorType").isEqualTo(ErrorType.JOB_STATE_MISMATCH);
	}
}
