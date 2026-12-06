package kang20.ytcreator.domain.credit.service;

import java.util.UUID;
import kang20.ytcreator.model.auth.UserRegistered;
import kang20.ytcreator.storage.db.credit.CreditBalanceEntity;
import kang20.ytcreator.storage.db.credit.CreditBalanceRepository;
import kang20.ytcreator.storage.db.credit.CreditHistoryEntity;
import kang20.ytcreator.storage.db.credit.CreditHistoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CreditBalanceEventListener {

	static final String SIGNUP_GRANT_ID_PREFIX = "signup-grant-";

	static final Long SIGNUP_GRANT_NUMBER = 3L;

	private final CreditBalanceRepository creditBalanceRepository;

	private final CreditHistoryRepository creditHistoryRepository;

	@EventListener
	public void on(UserRegistered event) {
		CreditBalanceEntity balance =
			creditBalanceRepository.save(CreditBalanceEntity.signup(event.userId(), SIGNUP_GRANT_NUMBER));

		creditHistoryRepository.save(CreditHistoryEntity.signup(event.userId(), SIGNUP_GRANT_ID_PREFIX + UUID.randomUUID(),
			CreditBalanceEntity.OPENING_BALANCE, balance.getBalance()));
	}
}
