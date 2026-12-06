package kang20.ytcreator.domain.credit.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Method;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

class CreditCountTransactionBoundaryTest {

	@Test
	@Verification("credit-009")
	@DisplayName("CreditCountService.decrement 는 기본 전파의 @Transactional 이다 — 이용 트랜잭션에 참여한다")
	void decrement_는_기본_전파의_트랜잭션이다() throws Exception {
		Method decrement = CreditCountService.class.getDeclaredMethod("decrement", Long.class);

		assertRequired(decrement);
	}

	@Test
	@Verification("credit-009")
	@DisplayName("CreditCountService.increment 는 기본 전파의 @Transactional 이다 — 반환 트랜잭션에 참여한다")
	void increment_는_기본_전파의_트랜잭션이다() throws Exception {
		Method increment = CreditCountService.class.getDeclaredMethod("increment", Long.class);

		assertRequired(increment);
	}

	private static void assertRequired(Method method) {
		Transactional transactional = method.getAnnotation(Transactional.class);

		assertThat(transactional).isNotNull();
		assertThat(transactional.propagation()).isEqualTo(Propagation.REQUIRED);
	}
}
