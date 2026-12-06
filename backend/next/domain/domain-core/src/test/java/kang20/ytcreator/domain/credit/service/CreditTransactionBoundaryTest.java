package kang20.ytcreator.domain.credit.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Method;
import kang20.ytcreator.model.auth.UserRegistered;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

class CreditTransactionBoundaryTest {

	@Test
	@Verification("credit-032")
	@DisplayName("CreditService.grant 는 기본 전파의 @Transactional 이다 — 잔고와 지급 이력이 이용권 지급 트랜잭션에서 함께 쓰인다")
	void grant_는_기본_전파의_트랜잭션이다() throws Exception {
		Method grant = CreditService.class.getDeclaredMethod("grant", Long.class, String.class);

		Transactional transactional = grant.getAnnotation(Transactional.class);

		assertThat(transactional).isNotNull();
		assertThat(transactional.propagation()).isEqualTo(Propagation.REQUIRED);
	}

	@Test
	@Verification("credit-046")
	@DisplayName("CreditBalanceEventListener.on 은 동기 @EventListener 다 — 등록 트랜잭션에 그대로 참여한다")
	void on_은_동기_이벤트_리스너다() throws Exception {
		Method on = CreditBalanceEventListener.class.getDeclaredMethod("on", UserRegistered.class);

		assertThat(on.isAnnotationPresent(EventListener.class)).isTrue();
		assertThat(on.isAnnotationPresent(TransactionalEventListener.class)).isFalse();
		assertThat(on.isAnnotationPresent(Async.class)).isFalse();
	}

	@Test
	@Verification("credit-046")
	@DisplayName("CreditBalanceEventListener.on 에는 @Transactional 이 없다 — 새 트랜잭션을 열지 않는다")
	void on_에는_트랜잭션이_없다() throws Exception {
		Method on = CreditBalanceEventListener.class.getDeclaredMethod("on", UserRegistered.class);

		Transactional transactional = on.getAnnotation(Transactional.class);

		assertThat(transactional).isNull();
	}
}
