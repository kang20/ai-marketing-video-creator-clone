package kang20.ytcreator;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import kang20.ytcreator.domain.auth.model.ExchangeResult;
import kang20.ytcreator.domain.auth.service.TossAnonymousKeyClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@Tag("context")
@SpringBootTest
public abstract class ContextTest {

	@MockitoBean
	protected TossAnonymousKeyClient tossAnonymousKeyClient;

	@BeforeEach
	void exchangeCodeAsAnonymousKey() {
		when(tossAnonymousKeyClient.exchange(anyString()))
			.thenAnswer(invocation -> ExchangeResult.exchanged(invocation.getArgument(0)));
	}
}
