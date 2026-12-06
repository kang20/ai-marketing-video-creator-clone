package kang20.ytcreator.domain.subtitle.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.List;
import kang20.ytcreator.domain.job.service.WorkResultService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Transactional;

class SubtitleTransactionBoundaryTest {

	@Test
	@DisplayName("SubtitleService 에는 @Transactional 이 없다 — 저장소 확인과 링크 발급은 상태 변경과 분리해서 한다")
	void 자막_서비스에는_트랜잭션이_없다() {
		assertNoTransaction(SubtitleService.class);
	}

	@Test
	@DisplayName("WorkResultService 에는 @Transactional 이 없다 — 산출물 확인은 전이 트랜잭션 밖에서 한다")
	void 워커_서비스에는_트랜잭션이_없다() {
		assertNoTransaction(WorkResultService.class);
	}

	@Test
	@DisplayName("SubtitleChain 에는 @Transactional 이 없다 — 후속 행위는 전이가 확정된 뒤 job 이 부른다")
	void 체인에는_트랜잭션이_없다() {
		assertNoTransaction(SubtitleChain.class);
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
