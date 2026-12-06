package kang20.ytcreator.domain.entitlement.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Method;
import kang20.ytcreator.model.payment.ProductType;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

class EntitlementTransactionBoundaryTest {

	@Test
	@Verification("entitlement-001")
	@DisplayName("EntitlementService.grant 는 기본 전파의 @Transactional 이다 — 지급 기록 트랜잭션에 참여한다")
	void grant_는_기본_전파의_트랜잭션이다() throws Exception {
		Method grant = EntitlementService.class.getDeclaredMethod("grant", Long.class, ProductType.class, String.class);

		Transactional transactional = grant.getAnnotation(Transactional.class);

		assertThat(transactional).isNotNull();
		assertThat(transactional.propagation()).isEqualTo(Propagation.REQUIRED);
	}

	@Test
	@Verification("entitlement-008")
	@DisplayName("EntitlementUsageService.reserve 는 기본 전파의 @Transactional 이다 — 작업 열기 트랜잭션에 참여한다")
	void use_는_기본_전파의_트랜잭션이다() throws Exception {
		Method reserve = EntitlementUsageService.class.getDeclaredMethod("reserve", Long.class, Long.class);

		assertRequired(reserve);
	}

	@Test
	@DisplayName("EntitlementUsageService.confirm 은 기본 전파의 @Transactional 이다 — 작업 전이 트랜잭션에 참여한다")
	void confirm_은_기본_전파의_트랜잭션이다() throws Exception {
		Method confirm = EntitlementUsageService.class.getDeclaredMethod("confirm", Long.class);

		assertRequired(confirm);
	}

	@Test
	@DisplayName("EntitlementUsageService.release 는 기본 전파의 @Transactional 이다 — 작업 전이 트랜잭션에 참여한다")
	void release_는_기본_전파의_트랜잭션이다() throws Exception {
		Method release = EntitlementUsageService.class.getDeclaredMethod("release", Long.class);

		assertRequired(release);
	}

	private static void assertRequired(Method method) {
		Transactional transactional = method.getAnnotation(Transactional.class);

		assertThat(transactional).isNotNull();
		assertThat(transactional.propagation()).isEqualTo(Propagation.REQUIRED);
	}
}
