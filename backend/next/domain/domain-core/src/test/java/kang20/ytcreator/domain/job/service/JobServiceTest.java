package kang20.ytcreator.domain.job.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import kang20.ytcreator.domain.job.JobContextTest;
import kang20.ytcreator.domain.job.JobFixture;
import kang20.ytcreator.domain.job.PlainChain;
import kang20.ytcreator.domain.job.PlainChain.PlainState;
import kang20.ytcreator.domain.job.SampleChain;
import kang20.ytcreator.domain.job.SampleChain.SampleState;
import kang20.ytcreator.domain.job.model.ArtifactLink;
import kang20.ytcreator.domain.job.model.Job;
import kang20.ytcreator.domain.job.model.JobDetail;
import kang20.ytcreator.domain.job.model.chain.ArtifactAccess;
import kang20.ytcreator.model.auth.UserContext;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.model.job.FailureException;
import kang20.ytcreator.storage.db.job.JobEntity;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class JobServiceTest extends JobContextTest {

	private static final Duration JUST_NOW = Duration.ofMinutes(1);

	@Autowired
	private JobService jobService;

	private UserContext owner;

	@BeforeEach
	void owner() {
		owner = JobFixture.newUser();
	}

	@Test
	@Verification("job-017")
	@DisplayName("작업을 열면 체인의 시작 상태에 놓인다")
	void 작업을_열면_시작_상태에_놓인다() {
		Job job = jobService.open(owner, SampleChain.PRODUCT);

		assertThat(job.state()).isEqualTo(SampleState.RECEIVED);
	}

	@Test
	@Verification("job-018")
	@DisplayName("작업을 열면 작업 번호를 돌려준다")
	void 작업을_열면_작업_번호를_돌려준다() {
		Job job = jobService.open(owner, SampleChain.PRODUCT);

		assertThat(jobRepository.findById(job.id())).isPresent();
	}

	@Test
	@Verification("job-073")
	@DisplayName("작업의 소유자는 작업을 연 사용자다")
	void 소유자는_연_사용자다() {
		Job job = jobService.open(owner, SampleChain.PRODUCT);

		assertThat(job.userId()).isEqualTo(owner.userId());
	}

	@Test
	@Verification("job-017")
	@DisplayName("작업 하나는 상품 하나에 속한다")
	void 작업은_상품_하나에_속한다() {
		Job job = jobService.open(owner, PlainChain.PRODUCT);

		assertThat(job).extracting(Job::product, Job::state).containsExactly(PlainChain.PRODUCT, PlainState.QUEUED);
	}

	@Test
	@Verification({"job-019", "job-051"})
	@DisplayName("작업을 열 때 작업 번호로 이용을 요청한다 — 이용 가능 판정과 이용은 한 번의 요청이다")
	void 작업_번호로_이용을_요청한다() {
		Job job = jobService.open(owner, SampleChain.PRODUCT);

		verify(entitlementUsagePort).reserve(owner.userId(), job.id());
	}

	@Test
	@Verification({"job-020", "entitlement-008"})
	@DisplayName("이용이 거부되면 작업을 만들지 않는다")
	void 이용이_거부되면_작업을_만들지_않는다() {
		rejectUsage();

		assertThatThrownBy(() -> jobService.open(owner, SampleChain.PRODUCT)).isInstanceOf(CoreException.class);

		assertThat(jobRepository.findByUserIdOrderByIdDesc(owner.userId())).isEmpty();
	}

	@Test
	@Verification("job-020")
	@DisplayName("이용이 거부되면 이용권 도메인의 거부 응답을 그대로 돌려준다")
	void 이용권_도메인의_거부를_그대로_돌려준다() {
		CoreException rejection = rejectUsage();

		ThrowingCallable open = () -> jobService.open(owner, SampleChain.PRODUCT);

		assertThatThrownBy(open).isSameAs(rejection);
	}

	@Test
	@Verification("job-021")
	@DisplayName("모르는 상품으로는 작업을 열 수 없다")
	void 모르는_상품으로는_열_수_없다() {
		ThrowingCallable open = () -> jobService.open(owner, "UNKNOWN");

		assertThatThrownBy(open).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	@Verification("job-073")
	@DisplayName("자기 작업은 작업 번호로 찾는다")
	void 자기_작업은_찾는다() {
		JobEntity saved = JobFixture.sample(jobRepository, owner, SampleState.WORKING, JUST_NOW);

		Job job = jobService.detail(owner, saved.getId()).job();

		assertThat(job.id()).isEqualTo(saved.getId());
	}

	@Test
	@Verification("job-075")
	@DisplayName("남의 작업에 대한 요청은 없는 작업과 같은 응답으로 거부한다")
	void 남의_작업은_없는_작업과_같다() {
		JobEntity theirs = JobFixture.sample(jobRepository, JobFixture.newUser(), SampleState.WORKING, JUST_NOW);

		ThrowingCallable find = () -> jobService.detail(owner, theirs.getId());

		assertJobNotFound(find);
	}

	@Test
	@Verification("job-076")
	@DisplayName("운영자도 남의 작업에 접근하지 못한다")
	void 운영자도_남의_작업에_접근하지_못한다() {
		JobEntity theirs = JobFixture.sample(jobRepository, owner, SampleState.REVIEW, JUST_NOW);

		ThrowingCallable find = () -> jobService.detail(JobFixture.newUser(), theirs.getId());

		assertJobNotFound(find);
	}

	@Test
	@Verification("job-064")
	@DisplayName("사용자는 언제든 자기 작업의 현재 상태를 조회할 수 있다")
	void 자기_작업의_현재_상태를_조회한다() {
		JobEntity saved = JobFixture.sample(jobRepository, owner, SampleState.WORKING, JUST_NOW);

		JobDetail detail = jobService.detail(owner, saved.getId());

		assertThat(detail.job().state()).isEqualTo(SampleState.WORKING);
	}

	@Test
	@Verification("job-064")
	@DisplayName("조회 응답에는 작업 번호 · 상품 · 상태를 담는다")
	void 조회_응답의_항목() {
		JobEntity saved = JobFixture.sample(jobRepository, owner, SampleState.WORKING, JUST_NOW);

		Job job = jobService.detail(owner, saved.getId()).job();

		assertThat(job).extracting(Job::id, Job::product, Job::state)
			.containsExactly(saved.getId(), SampleChain.PRODUCT, SampleState.WORKING);
	}

	@Test
	@Verification("job-106")
	@DisplayName("조회 응답의 마감 시각은 마지막 전이 시각에 그 상태의 마감 시간을 더한 시각이다")
	void 마감_시각은_마지막_전이_뒤_마감_시간이다() {
		JobEntity saved = JobFixture.sample(jobRepository, owner, SampleState.REVIEW, JUST_NOW);

		Job job = jobService.detail(owner, saved.getId()).job();

		assertThat(job.deadlineAt())
			.isCloseTo(saved.getLastTransitionedAt().plus(SampleChain.REVIEW_DEADLINE.deadline()), within(1, ChronoUnit.SECONDS));
	}

	@Test
	@Verification("job-107")
	@DisplayName("상품이 마감할 상태로 정하지 않은 상태의 조회에는 마감 시각이 없다")
	void 마감할_상태가_아니면_마감_시각이_없다() {
		JobEntity saved = JobFixture.sample(jobRepository, owner, SampleState.DONE, JUST_NOW);

		Job job = jobService.detail(owner, saved.getId()).job();

		assertThat(job.deadlineAt()).isNull();
	}

	@Test
	@Verification("job-108")
	@DisplayName("목록 항목의 마감 시각은 결과 조회와 같은 규칙으로 담고, 마감할 상태가 아니면 없다")
	void 목록_항목의_마감_시각() {
		JobEntity working = JobFixture.sample(jobRepository, owner, SampleState.WORKING, JUST_NOW);
		JobFixture.sample(jobRepository, owner, SampleState.DONE, JUST_NOW);

		List<Job> jobs = jobService.list(owner);

		assertThat(jobs.get(0).deadlineAt()).isNull();
		assertThat(jobs.get(1).deadlineAt())
			.isCloseTo(working.getLastTransitionedAt().plus(SampleChain.SYSTEM_DEADLINE.deadline()), within(1, ChronoUnit.SECONDS));
	}

	@Test
	@Verification("job-065")
	@DisplayName("상태마다 함께 담을 링크는 상품이 정한다")
	void 상태별_링크는_상품이_정한다() {
		JobEntity saved = JobFixture.sample(jobRepository, owner, SampleState.DONE, JUST_NOW);

		JobDetail detail = jobService.detail(owner, saved.getId());

		assertThat(detail.links()).extracting(ArtifactLink::artifact).containsExactly("result", "source");
	}

	@Test
	@Verification("job-066")
	@DisplayName("상품이 링크를 정하지 않은 상태의 조회에는 링크가 없고 저장소를 부르지 않는다")
	void 링크가_없는_상태는_저장소를_부르지_않는다() {
		JobEntity saved = JobFixture.sample(jobRepository, owner, SampleState.WORKING, JUST_NOW);

		JobDetail detail = jobService.detail(owner, saved.getId());

		assertThat(detail.links()).isEmpty();
		verify(artifactStorage, never()).signedUrl(anyString(), any(ArtifactAccess.class));
	}

	@Test
	@Verification("job-086")
	@DisplayName("링크는 작업 번호 아래의 산출물 위치로 발급한다")
	void 링크는_작업_번호_아래_위치로_발급한다() {
		JobEntity saved = JobFixture.sample(jobRepository, owner, SampleState.REVIEW, JUST_NOW);

		JobDetail detail = jobService.detail(owner, saved.getId());

		assertThat(detail.links()).extracting(ArtifactLink::url)
			.containsExactly(STORAGE_HOST + "jobs/" + saved.getId() + "/draft?write");
	}

	@Test
	@Verification("job-065")
	@DisplayName("쓰기 링크는 상품이 쓰기로 정한 산출물에만 연다")
	void 쓰기_링크는_정한_산출물에만_연다() {
		JobEntity saved = JobFixture.sample(jobRepository, owner, SampleState.DONE, JUST_NOW);

		JobDetail detail = jobService.detail(owner, saved.getId());

		assertThat(detail.links()).extracting(ArtifactLink::url).allMatch(url -> url.endsWith("?read"));
	}

	@Test
	@Verification("job-067")
	@DisplayName("실패한 작업의 조회는 오류가 아니라 상태와 실패 사유로 답한다")
	void 실패한_작업은_실패_사유로_답한다() {
		JobEntity saved = JobFixture.failed(jobRepository, owner, FailureException.REDISPATCH_EXHAUSTED, JUST_NOW);

		Job job = jobService.detail(owner, saved.getId()).job();

		assertThat(job).extracting(Job::state, Job::failure)
			.containsExactly(SampleState.FAILED, FailureException.REDISPATCH_EXHAUSTED);
	}

	@Test
	@Verification("job-075")
	@DisplayName("없는 작업의 조회는 SUBTITLE_001 이다")
	void 없는_작업은_SUBTITLE_001_이다() {
		ThrowingCallable find = () -> jobService.detail(owner, Long.MAX_VALUE);

		assertJobNotFound(find);
	}

	@Test
	@Verification("job-096")
	@DisplayName("남의 작업은 저장소를 확인하기 전에 거부한다")
	void 남의_작업은_저장소를_부르기_전에_거부한다() {
		JobEntity theirs = JobFixture.sample(jobRepository, JobFixture.newUser(), SampleState.DONE, JUST_NOW);

		assertThatThrownBy(() -> jobService.detail(owner, theirs.getId())).isInstanceOf(CoreException.class);

		verify(artifactStorage, never()).signedUrl(anyString(), any(ArtifactAccess.class));
	}

	@Test
	@Verification("job-068")
	@DisplayName("사용자의 작업을 최신순으로 돌려준다")
	void 최신순으로_돌려준다() {
		Long first = JobFixture.sample(jobRepository, owner, SampleState.WORKING, JUST_NOW).getId();
		Long second = JobFixture.sample(jobRepository, owner, SampleState.REVIEW, JUST_NOW).getId();

		List<Job> jobs = jobService.list(owner);

		assertThat(jobs).extracting(Job::id).containsExactly(second, first);
	}

	@Test
	@Verification("job-068")
	@DisplayName("모든 상품의 작업을 한 목록으로 돌려준다 — 상품으로 나누지 않는다")
	void 모든_상품을_한_목록으로_돌려준다() {
		JobFixture.sample(jobRepository, owner, SampleState.WORKING, JUST_NOW);
		JobFixture.plain(jobRepository, owner, PlainState.QUEUED, JUST_NOW);

		List<Job> jobs = jobService.list(owner);

		assertThat(jobs).extracting(Job::product).containsExactly(PlainChain.PRODUCT, SampleChain.PRODUCT);
	}

	@Test
	@Verification("job-068")
	@DisplayName("목록 항목마다 작업 번호 · 상품 · 상태 · 만든 시각을 담는다")
	void 목록_항목의_내용() {
		JobEntity saved = JobFixture.sample(jobRepository, owner, SampleState.WORKING, JUST_NOW);

		List<Job> jobs = jobService.list(owner);

		assertThat(jobs).singleElement().satisfies(job -> {
			assertThat(job).extracting(Job::id, Job::product, Job::state)
				.containsExactly(saved.getId(), SampleChain.PRODUCT, SampleState.WORKING);
			assertThat(job.createdAt()).isNotNull();
		});
	}

	@Test
	@Verification("job-070")
	@DisplayName("작업이 없으면 빈 목록으로 답한다")
	void 작업이_없으면_빈_목록이다() {
		List<Job> jobs = jobService.list(owner);

		assertThat(jobs).isEmpty();
	}

	@Test
	@Verification("job-072")
	@DisplayName("남의 작업은 목록에 담지 않는다")
	void 남의_작업은_목록에_없다() {
		JobFixture.sample(jobRepository, JobFixture.newUser(), SampleState.WORKING, JUST_NOW);

		List<Job> jobs = jobService.list(owner);

		assertThat(jobs).isEmpty();
	}

	@Test
	@Verification("mypage-002")
	@DisplayName("작업 수는 상태 · 상품과 관계없이 그 사용자가 연 작업 전체의 개수다")
	void 작업_수는_상태와_상품을_가리지_않는다() {
		JobFixture.sample(jobRepository, owner, SampleState.WORKING, JUST_NOW);
		JobFixture.sample(jobRepository, owner, SampleState.DONE, JUST_NOW);
		JobFixture.failed(jobRepository, owner, FailureException.WORK_FAILED, JUST_NOW);
		JobFixture.plain(jobRepository, owner, PlainState.QUEUED, JUST_NOW);

		long count = jobService.count(owner);

		assertThat(count).isEqualTo(4L);
	}

	@Test
	@Verification("mypage-002")
	@DisplayName("작업 수에 다른 사용자의 작업은 세지 않는다")
	void 작업_수에_남의_작업은_세지_않는다() {
		JobFixture.sample(jobRepository, owner, SampleState.WORKING, JUST_NOW);
		JobFixture.sample(jobRepository, JobFixture.newUser(), SampleState.WORKING, JUST_NOW);

		long count = jobService.count(owner);

		assertThat(count).isEqualTo(1L);
	}

	@Test
	@Verification("mypage-003")
	@DisplayName("작업이 없는 사용자의 작업 수는 0 이다")
	void 작업이_없으면_작업_수는_0_이다() {
		long count = jobService.count(owner);

		assertThat(count).isZero();
	}

	@Test
	@Verification("job-097")
	@DisplayName("작업 목록을 만들 때 저장소를 부르지 않는다")
	void 목록은_저장소를_부르지_않는다() {
		JobFixture.sample(jobRepository, owner, SampleState.DONE, JUST_NOW);

		jobService.list(owner);

		verify(artifactStorage, never()).signedUrl(anyString(), any(ArtifactAccess.class));
	}

	@Test
	@Verification("job-071")
	@DisplayName("목록 조회에 실패하면 빈 목록이 아니라 오류로 답한다")
	void 목록_조회_실패는_오류다() {
		jobRepository.saveAndFlush(new JobEntity(owner.userId(), SampleChain.PRODUCT, "VANISHED",
			LocalDateTime.now()));

		ThrowingCallable list = () -> jobService.list(owner);

		assertThatThrownBy(list).isInstanceOf(IllegalStateException.class);
	}

	@Test
	@Verification("job-052")
	@DisplayName("작업을 연 뒤의 조회 · 결과 수령은 이용권이 없어져도 이용 요청을 다시 하지 않고 답한다")
	void 작업을_연_뒤의_조회는_이용권을_다시_따지지_않는다() {
		Job opened = jobService.open(owner, SampleChain.PRODUCT);
		rejectUsage();
		JobEntity done = JobFixture.sample(jobRepository, owner, SampleState.DONE, JUST_NOW);

		JobDetail detail = jobService.detail(owner, done.getId());
		List<Job> jobs = jobService.list(owner);

		assertThat(detail.links()).extracting(ArtifactLink::artifact).containsExactly("result", "source");
		assertThat(jobs).extracting(Job::id).contains(opened.id(), done.getId());
		verify(entitlementUsagePort).reserve(anyLong(), anyLong());
	}

	private CoreException rejectUsage() {
		CoreException rejection = new CoreException(ErrorType.ENTITLEMENT_UNAVAILABLE);
		doThrow(rejection).when(entitlementUsagePort).reserve(anyLong(), anyLong());
		return rejection;
	}

	private static void assertJobNotFound(ThrowingCallable call) {
		assertThatThrownBy(call).isInstanceOfSatisfying(CoreException.class,
			e -> assertThat(e.getErrorType()).isEqualTo(ErrorType.JOB_NOT_FOUND));
	}
}
