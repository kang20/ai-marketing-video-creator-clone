package kang20.ytcreator.storage.db.job;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import kang20.ytcreator.model.job.FailureException;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

@Tag("context")
@DataJpaTest
class JobRepositoryTest {

	private static final Long OWNER = 42L;

	private static final Long OTHER = 99L;

	private static final LocalDateTime NOW = LocalDateTime.of(2026, 10, 11, 12, 0);

	@Autowired
	private JobRepository repository;

	@Test
	@DisplayName("작업 행은 사용자 · 상품 · 상태 · 실패 예외 · 재요청 횟수를 그대로 왕복한다")
	void 왕복() {
		JobEntity job = new JobEntity(OWNER, "SAMPLE", "WORKING", NOW);
		job.redispatch(NOW.plusMinutes(31));
		job.fail("FAILED", FailureException.REDISPATCH_EXHAUSTED, NOW.plusHours(1));
		Long id = repository.saveAndFlush(job).getId();

		Optional<JobEntity> found = repository.findById(id);

		assertThat(found).hasValueSatisfying(row -> assertThat(row)
			.extracting(JobEntity::getUserId, JobEntity::getProduct, JobEntity::getState,
				JobEntity::getFailureException, JobEntity::getRedispatchCount)
			.containsExactly(OWNER, "SAMPLE", "FAILED", FailureException.REDISPATCH_EXHAUSTED, 0));
	}

	@Test
	@Verification("job-073")
	@DisplayName("작업 번호와 소유자로 찾으면 자기 작업을 돌려준다")
	void 소유자로_찾는다() {
		Long id = save(OWNER, "SAMPLE", "WORKING", NOW).getId();

		Optional<JobEntity> found = repository.findByIdAndUserId(id, OWNER);

		assertThat(found).isPresent();
	}

	@Test
	@Verification("job-075")
	@DisplayName("작업 번호와 소유자로 찾으면 남의 작업은 빈 결과다")
	void 남의_작업은_빈_결과다() {
		Long id = save(OWNER, "SAMPLE", "WORKING", NOW).getId();

		Optional<JobEntity> found = repository.findByIdAndUserId(id, OTHER);

		assertThat(found).isEmpty();
	}

	@Test
	@DisplayName("쓰기 락 조회는 그 작업 행을 돌려준다")
	void 쓰기_락_조회() {
		Long id = save(OWNER, "SAMPLE", "WORKING", NOW).getId();

		Optional<JobEntity> locked = repository.findWithLockById(id);

		assertThat(locked).hasValueSatisfying(row -> assertThat(row.getId()).isEqualTo(id));
	}

	@Test
	@Verification("job-075")
	@DisplayName("소유자를 건 쓰기 락 조회는 남의 작업이면 빈 결과다")
	void 소유자를_건_쓰기_락_조회() {
		Long id = save(OWNER, "SAMPLE", "WORKING", NOW).getId();

		Optional<JobEntity> mine = repository.findWithLockByIdAndUserId(id, OWNER);
		Optional<JobEntity> theirs = repository.findWithLockByIdAndUserId(id, OTHER);

		assertThat(mine).isPresent();
		assertThat(theirs).isEmpty();
	}

	@Test
	@Verification({"job-068", "job-072"})
	@DisplayName("사용자의 작업을 최신순으로 돌려주고 남의 작업은 섞지 않는다")
	void 사용자의_작업을_최신순으로_돌려준다() {
		Long first = save(OWNER, "SAMPLE", "WORKING", NOW).getId();
		save(OTHER, "SAMPLE", "WORKING", NOW);
		Long second = save(OWNER, "PLAIN", "QUEUED", NOW).getId();

		List<JobEntity> jobs = repository.findByUserIdOrderByIdDesc(OWNER);

		assertThat(jobs).extracting(JobEntity::getId).containsExactly(second, first);
	}

	@Test
	@Verification({"job-025", "job-036"})
	@DisplayName("주기 대상은 상품 · 상태가 같고 마지막 전이 시각이 기준 시각보다 앞선 작업이다")
	void 주기_대상을_찾는다() {
		Long stalled = save(OWNER, "SAMPLE", "WORKING", NOW.minusMinutes(31)).getId();
		save(OWNER, "SAMPLE", "WORKING", NOW.minusMinutes(29));
		save(OWNER, "SAMPLE", "REVIEW", NOW.minusHours(5));
		save(OWNER, "PLAIN", "WORKING", NOW.minusHours(5));

		List<JobEntity> targets = repository.findByProductAndStateAndLastTransitionedAtBefore(
			"SAMPLE", "WORKING", NOW.minusMinutes(30));

		assertThat(targets).extracting(JobEntity::getId).containsExactly(stalled);
	}

	@Test
	@Verification({"job-026", "job-037"})
	@DisplayName("마지막 전이 시각이 기준 시각과 같은 작업은 주기 대상이 아니다")
	void 기준_시각과_같으면_대상이_아니다() {
		save(OWNER, "SAMPLE", "WORKING", NOW.minusMinutes(30));

		List<JobEntity> targets = repository.findByProductAndStateAndLastTransitionedAtBefore(
			"SAMPLE", "WORKING", NOW.minusMinutes(30));

		assertThat(targets).isEmpty();
	}

	@Test
	@Verification("job-068")
	@DisplayName("저장한 작업에는 만든 시각이 남는다")
	void 만든_시각이_남는다() {
		JobEntity saved = save(OWNER, "SAMPLE", "RECEIVED", NOW);

		assertThat(saved.getCreatedAt()).isNotNull();
	}

	private JobEntity save(Long userId, String product, String state, LocalDateTime lastTransitionedAt) {
		return repository.saveAndFlush(new JobEntity(userId, product, state, lastTransitionedAt));
	}
}
