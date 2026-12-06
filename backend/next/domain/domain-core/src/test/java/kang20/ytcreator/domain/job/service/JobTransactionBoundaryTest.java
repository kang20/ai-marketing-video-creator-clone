package kang20.ytcreator.domain.job.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.List;
import kang20.ytcreator.domain.job.service.implement.JobFailureWriter;
import kang20.ytcreator.domain.job.service.implement.JobWriter;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

class JobTransactionBoundaryTest {

	@Test
	@Verification("job-014")
	@DisplayName("JobWriter 의 공개 쓰기는 모두 기본 전파의 @Transactional 이다 — 전이와 동반 행위가 함께 성공하거나 함께 실패한다")
	void 쓰기는_기본_전파의_트랜잭션이다() {
		List<Method> writes = publicMethods(JobWriter.class);

		assertThat(writes).isNotEmpty().allSatisfy(method -> {
			Transactional transactional = method.getAnnotation(Transactional.class);
			assertThat(transactional).isNotNull();
			assertThat(transactional.propagation()).isEqualTo(Propagation.REQUIRED);
		});
	}

	@Test
	@Verification("job-014")
	@DisplayName("JobFailureWriter 의 공개 쓰기는 모두 기본 전파의 @Transactional 이다 — 전이와 동반 행위가 함께 성공하거나 함께 실패한다")
	void 전이_쓰기는_기본_전파의_트랜잭션이다() {
		List<Method> writes = publicMethods(JobFailureWriter.class);

		assertThat(writes).isNotEmpty().allSatisfy(method -> {
			Transactional transactional = method.getAnnotation(Transactional.class);
			assertThat(transactional).isNotNull();
			assertThat(transactional.propagation()).isEqualTo(Propagation.REQUIRED);
		});
	}

	@Test
	@Verification("job-015")
	@DisplayName("JobTransitionService 에는 @Transactional 이 없다 — 후속 행위는 전이가 확정된 뒤에만 한다")
	void 전이_서비스에는_트랜잭션이_없다() {
		assertNoTransaction(JobTransitionService.class);
	}

	@Test
	@Verification("job-094")
	@DisplayName("JobScheduler 에는 @Transactional 이 없다 — 한 작업의 실패가 다른 작업을 막지 않는다")
	void 스케줄러에는_트랜잭션이_없다() {
		assertNoTransaction(JobScheduler.class);
	}

	@Test
	@Verification("job-093")
	@DisplayName("JobService 에는 @Transactional 이 없다 — 링크 발급은 상태 변경과 분리해서 한다")
	void 작업_서비스에는_트랜잭션이_없다() {
		assertNoTransaction(JobService.class);
	}

	private static void assertNoTransaction(Class<?> type) {
		assertThat(type.isAnnotationPresent(Transactional.class)).isFalse();
		assertThat(publicMethods(type)).noneMatch(method -> method.isAnnotationPresent(Transactional.class));
	}

	private static List<Method> publicMethods(Class<?> type) {
		return Arrays.stream(type.getDeclaredMethods())
			.filter(method -> Modifier.isPublic(method.getModifiers()))
			.toList();
	}
}
