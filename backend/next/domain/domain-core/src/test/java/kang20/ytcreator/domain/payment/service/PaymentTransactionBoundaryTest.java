package kang20.ytcreator.domain.payment.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import kang20.ytcreator.domain.payment.model.VerifiedPayment;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

class PaymentTransactionBoundaryTest {

	@Test
	@DisplayName("PaymentService 클래스에는 @Transactional 이 없다 — 토스 조회와 승자 재조회는 트랜잭션 밖에서 돈다")
	void PaymentService_클래스에는_트랜잭션이_없다() {
		Transactional transactional = PaymentService.class.getAnnotation(Transactional.class);

		assertThat(transactional).isNull();
	}

	@Test
	@DisplayName("PaymentService 의 메서드에는 @Transactional 이 없다")
	void PaymentService_메서드에는_트랜잭션이_없다() {
		List<Method> methods = Arrays.asList(PaymentService.class.getDeclaredMethods());

		assertThat(methods).noneMatch(method -> method.isAnnotationPresent(Transactional.class));
	}

	@Test
	@Verification("payment-034")
	@DisplayName("PaymentWriter.record 는 기본 전파의 @Transactional 이다 — 지급 기록과 이용권 지급 요청이 한 트랜잭션이다")
	void record_는_기본_전파의_트랜잭션이다() throws Exception {
		Method record = PaymentWriter.class.getDeclaredMethod("record", VerifiedPayment.class, Long.class);

		Transactional transactional = record.getAnnotation(Transactional.class);

		assertThat(transactional).isNotNull();
		assertThat(transactional.propagation()).isEqualTo(Propagation.REQUIRED);
	}
}
