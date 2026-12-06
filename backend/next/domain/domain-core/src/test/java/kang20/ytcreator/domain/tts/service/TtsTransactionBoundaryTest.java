package kang20.ytcreator.domain.tts.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Transactional;

class TtsTransactionBoundaryTest {

	@Test
	@DisplayName("TtsService 에는 @Transactional 이 없다 — 저장소 확인과 링크 발급은 상태 변경과 분리해서 한다")
	void 목소리_서비스에는_트랜잭션이_없다() {
		assertNoTransaction(TtsService.class);
	}

	@Test
	@DisplayName("TtsChain 에는 @Transactional 이 없다 — 가드의 저장소 확인은 전이 트랜잭션 밖에서 한다")
	void 체인에는_트랜잭션이_없다() {
		assertNoTransaction(TtsChain.class);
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
