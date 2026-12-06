package kang20.ytcreator.storage.db.job;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import kang20.ytcreator.model.job.FailureException;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class JobEntityTest {

	private static final Long USER_ID = 42L;

	private static final String PRODUCT = "SAMPLE";

	private static final LocalDateTime OPENED_AT = LocalDateTime.of(2026, 10, 11, 9, 0);

	private static final LocalDateTime LATER = OPENED_AT.plusMinutes(40);

	private static final String OPTIONS = "{\"burnSubtitle\":true}";

	@Test
	@Verification("job-017")
	@DisplayName("작업은 연 사용자 · 상품 · 시작 상태 · 연 시각으로 열린다")
	void 작업은_사용자_상품_시작_상태로_열린다() {
		JobEntity job = new JobEntity(USER_ID, PRODUCT, "RECEIVED", OPENED_AT);

		assertThat(job)
			.extracting(JobEntity::getUserId, JobEntity::getProduct, JobEntity::getState, JobEntity::getLastTransitionedAt)
			.containsExactly(USER_ID, PRODUCT, "RECEIVED", OPENED_AT);
	}

	@Test
	@Verification("job-017")
	@DisplayName("새 작업은 재요청 횟수 0 · 실패 예외 없음이다")
	void 새_작업은_깨끗하다() {
		JobEntity job = new JobEntity(USER_ID, PRODUCT, "RECEIVED", OPENED_AT);

		assertThat(job)
			.extracting(JobEntity::getRedispatchCount, JobEntity::getFailureException)
			.containsExactly(0, null);
	}

	@Test
	@Verification("job-022")
	@DisplayName("사용자 식별자 없이는 작업을 열 수 없다")
	void 사용자_식별자는_필수다() {
		ThrowingCallable open = () -> new JobEntity(null, PRODUCT, "RECEIVED", OPENED_AT);

		assertThatThrownBy(open).isInstanceOf(NullPointerException.class);
	}

	@Test
	@Verification("job-022")
	@DisplayName("상품 없이는 작업을 열 수 없다")
	void 상품은_필수다() {
		ThrowingCallable open = () -> new JobEntity(USER_ID, null, "RECEIVED", OPENED_AT);

		assertThatThrownBy(open).isInstanceOf(NullPointerException.class);
	}

	@Test
	@Verification("job-022")
	@DisplayName("상태 없이는 작업을 열 수 없다")
	void 상태는_필수다() {
		ThrowingCallable open = () -> new JobEntity(USER_ID, PRODUCT, null, OPENED_AT);

		assertThatThrownBy(open).isInstanceOf(NullPointerException.class);
	}

	@Test
	@Verification("job-022")
	@DisplayName("연 시각 없이는 작업을 열 수 없다")
	void 연_시각은_필수다() {
		ThrowingCallable open = () -> new JobEntity(USER_ID, PRODUCT, "RECEIVED", null);

		assertThatThrownBy(open).isInstanceOf(NullPointerException.class);
	}

	@Test
	@Verification("job-001")
	@DisplayName("상태를 옮기면 도착 상태와 마지막 전이 시각이 남는다")
	void 상태를_옮기면_시각을_새로_찍는다() {
		JobEntity job = new JobEntity(USER_ID, PRODUCT, "RECEIVED", OPENED_AT);

		job.moveTo("WORKING", LATER);

		assertThat(job).extracting(JobEntity::getState, JobEntity::getLastTransitionedAt)
			.containsExactly("WORKING", LATER);
	}

	@Test
	@Verification("job-028")
	@DisplayName("상태를 옮기면 재요청 횟수를 0 부터 다시 센다")
	void 상태를_옮기면_재요청_횟수를_다시_센다() {
		JobEntity job = new JobEntity(USER_ID, PRODUCT, "WORKING", OPENED_AT);
		job.redispatch(LATER);

		job.moveTo("REVIEW", LATER.plusMinutes(1));

		assertThat(job.getRedispatchCount()).isZero();
	}

	@Test
	@Verification("job-027")
	@DisplayName("재요청은 재요청 횟수를 하나 올린다")
	void 재요청은_횟수를_올린다() {
		JobEntity job = new JobEntity(USER_ID, PRODUCT, "WORKING", OPENED_AT);

		job.redispatch(LATER);

		assertThat(job.getRedispatchCount()).isEqualTo(1);
	}

	@Test
	@Verification("job-027")
	@DisplayName("재요청은 상태를 바꾸지 않고 마지막 전이 시각을 새로 찍는다")
	void 재요청은_상태를_바꾸지_않는다() {
		JobEntity job = new JobEntity(USER_ID, PRODUCT, "WORKING", OPENED_AT);

		job.redispatch(LATER);

		assertThat(job).extracting(JobEntity::getState, JobEntity::getLastTransitionedAt)
			.containsExactly("WORKING", LATER);
	}

	@Test
	@Verification("job-036")
	@DisplayName("실패시키면 실패 상태로 옮기고 실패 예외를 남긴다")
	void 실패는_실패_상태와_실패_예외를_남긴다() {
		JobEntity job = new JobEntity(USER_ID, PRODUCT, "WORKING", OPENED_AT);

		job.fail("FAILED", FailureException.PROCESSING_TIMEOUT, LATER);

		assertThat(job).extracting(JobEntity::getState, JobEntity::getFailureException)
			.containsExactly("FAILED", FailureException.PROCESSING_TIMEOUT);
	}

	@Test
	@Verification("job-040")
	@DisplayName("이미 실패한 작업은 다시 실패시키지 않고 처음 사유를 남긴다")
	void 이미_실패한_작업은_처음_사유를_남긴다() {
		JobEntity job = new JobEntity(USER_ID, PRODUCT, "WORKING", OPENED_AT);
		job.fail("FAILED", FailureException.REDISPATCH_EXHAUSTED, LATER);

		job.fail("FAILED", FailureException.PROCESSING_TIMEOUT, LATER.plusHours(3));

		assertThat(job).extracting(JobEntity::getFailureException, JobEntity::getLastTransitionedAt)
			.containsExactly(FailureException.REDISPATCH_EXHAUSTED, LATER);
	}

	@Test
	@DisplayName("새 작업은 단계 의뢰 시각이 없다")
	void 새_작업은_단계_의뢰_시각이_없다() {
		JobEntity job = new JobEntity(USER_ID, PRODUCT, "RECEIVED", OPENED_AT);

		assertThat(job.getStageRequestedAt()).isNull();
	}

	@Test
	@DisplayName("단계를 의뢰하면 그 시각을 단계 의뢰 시각으로 남긴다")
	void 단계_의뢰_시각을_남긴다() {
		JobEntity job = new JobEntity(USER_ID, PRODUCT, "WORKING", OPENED_AT);

		job.requestStage(LATER);

		assertThat(job.getStageRequestedAt()).isEqualTo(LATER);
	}

	@Test
	@DisplayName("재요청은 단계 의뢰 시각을 바꾸지 않는다")
	void 재요청은_단계_의뢰_시각을_바꾸지_않는다() {
		JobEntity job = new JobEntity(USER_ID, PRODUCT, "WORKING", OPENED_AT);
		job.requestStage(OPENED_AT);

		job.redispatch(LATER);

		assertThat(job.getStageRequestedAt()).isEqualTo(OPENED_AT);
	}

	@Test
	@DisplayName("새 작업은 작업 옵션이 없다")
	void 새_작업은_작업_옵션이_없다() {
		JobEntity job = new JobEntity(USER_ID, PRODUCT, "RECEIVED", OPENED_AT);

		assertThat(job.getOptions()).isNull();
	}

	@Test
	@Verification("job-130")
	@DisplayName("작업 옵션을 정하면 그 값을 남긴다")
	void 작업_옵션을_남긴다() {
		JobEntity job = new JobEntity(USER_ID, PRODUCT, "RECEIVED", OPENED_AT);

		job.recordOptions(OPTIONS);

		assertThat(job.getOptions()).isEqualTo(OPTIONS);
	}

	@Test
	@Verification("job-134")
	@DisplayName("이미 작업 옵션을 정한 작업에는 다시 정할 수 없고 처음 값이 남는다")
	void 작업_옵션은_한_번만_정한다() {
		JobEntity job = new JobEntity(USER_ID, PRODUCT, "RECEIVED", OPENED_AT);
		job.recordOptions(OPTIONS);

		ThrowingCallable again = () -> job.recordOptions("{\"burnSubtitle\":false}");

		assertThatThrownBy(again).isInstanceOf(IllegalStateException.class);
		assertThat(job.getOptions()).isEqualTo(OPTIONS);
	}

	@Test
	@DisplayName("빈 작업 옵션은 정할 수 없다")
	void 빈_작업_옵션은_정할_수_없다() {
		JobEntity job = new JobEntity(USER_ID, PRODUCT, "RECEIVED", OPENED_AT);

		ThrowingCallable record = () -> job.recordOptions(null);

		assertThatThrownBy(record).isInstanceOf(NullPointerException.class);
	}

	@Test
	@Verification({"job-024", "job-074"})
	@DisplayName("작업 행에는 소유자와 상품을 바꾸는 행위가 없다 — 소유자와 상품은 바뀌지 않는다")
	void 소유자와_상품을_바꾸는_행위가_없다() {
		Set<String> behaviors = Set.of("moveTo", "requestStage", "redispatch", "fail", "recordOptions");
		List<Method> declared = Arrays.asList(JobEntity.class.getDeclaredMethods());

		assertThat(declared)
			.filteredOn(method -> Modifier.isPublic(method.getModifiers()))
			.extracting(Method::getName)
			.allMatch(name -> name.startsWith("get") || behaviors.contains(name));
	}
}
