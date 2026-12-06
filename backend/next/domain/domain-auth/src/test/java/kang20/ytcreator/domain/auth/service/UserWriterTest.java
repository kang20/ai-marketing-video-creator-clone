package kang20.ytcreator.domain.auth.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import kang20.ytcreator.ContextTest;
import kang20.ytcreator.domain.auth.model.AuthUser;
import kang20.ytcreator.model.auth.UserRegistered;
import kang20.ytcreator.storage.db.auth.UserRepository;
import kang20.ytcreator.testing.AnonymousKeyFixture;
import kang20.ytcreator.testing.NicknameFixture;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.event.EventListener;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@RecordApplicationEvents
class UserWriterTest extends ContextTest {

	@TestConfiguration
	static class TransactionProbeConfig {

		@Bean
		TransactionProbe transactionProbe() {
			return new TransactionProbe();
		}
	}

	static class TransactionProbe {

		private final List<Boolean> transactionActive = new CopyOnWriteArrayList<>();

		@EventListener
		void on(UserRegistered event) {
			transactionActive.add(TransactionSynchronizationManager.isActualTransactionActive());
		}
	}

	@Autowired
	private UserWriter userWriter;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private ApplicationEvents events;

	@Autowired
	private TransactionProbe transactionProbe;

	@BeforeEach
	void clean() {
		userRepository.deleteAll();
		transactionProbe.transactionActive.clear();
	}

	@Test
	@Verification("auth-010")
	@DisplayName("사용자를 등록하면 그 사용자 식별자로 등록 사실을 알린다")
	void 등록하면_등록_사실을_알린다() {
		AuthUser user = userWriter.insert(AnonymousKeyFixture.unique("registered"), NicknameFixture.unique());

		List<UserRegistered> published = events.stream(UserRegistered.class).toList();

		assertThat(published).containsExactly(new UserRegistered(user.id()));
	}

	@Test
	@Verification("auth-010")
	@DisplayName("등록 사실은 등록 트랜잭션 안에서 알린다 — 받는 쪽이 같은 트랜잭션에 참여한다")
	void 등록_사실은_등록_트랜잭션_안에서_알린다() {
		userWriter.insert(AnonymousKeyFixture.unique("registered-tx"), NicknameFixture.unique());

		List<Boolean> activeWhenReceived = transactionProbe.transactionActive;

		assertThat(activeWhenReceived).containsExactly(true);
	}

	@Test
	@Verification("auth-010")
	@DisplayName("등록 사실의 사용자 식별자는 저장된 행의 id 다")
	void 등록_사실의_사용자_식별자는_행의_id_다() {
		String key = AnonymousKeyFixture.unique("registered-id");
		userWriter.insert(key, NicknameFixture.unique());

		Long rowId = userRepository.findByAnonymousKey(key).orElseThrow().getId();

		assertThat(events.stream(UserRegistered.class)).extracting(UserRegistered::userId).containsExactly(rowId);
	}
}
