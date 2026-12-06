package kang20.ytcreator.storage.db.entitlement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Optional;
import kang20.ytcreator.model.entitlement.UsageState;
import kang20.ytcreator.model.payment.ProductType;
import kang20.ytcreator.testing.Verification;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;

@Tag("context")
@DataJpaTest
class EntitlementUsageRepositoryTest {

	private static final Long USER_ID = 9301L;

	private static final Long OTHER_USER_ID = 9302L;

	private static final Long USAGE_KEY = 501L;

	@Autowired
	private EntitlementUsageRepository repository;

	@Test
	@Verification("entitlement-027")
	@DisplayName("이용 기록은 이용 키로 찾는다")
	void 이용_키로_찾는다() {
		repository.saveAndFlush(new EntitlementUsageEntity(USER_ID, USAGE_KEY, ProductType.CREDIT));

		Optional<EntitlementUsageEntity> found = repository.findByUsageKey(USAGE_KEY);

		assertThat(found).hasValueSatisfying(row -> assertThat(row)
			.extracting(EntitlementUsageEntity::getUserId, EntitlementUsageEntity::getProductType,
				EntitlementUsageEntity::getState)
			.containsExactly(USER_ID, ProductType.CREDIT, UsageState.RESERVED));
	}

	@Test
	@Verification("entitlement-009")
	@DisplayName("이용 키는 이용 기록에서 하나뿐이다 — 같은 이용 키의 두 번째 기록은 저장되지 않는다")
	void 이용_키는_하나뿐이다() {
		repository.saveAndFlush(new EntitlementUsageEntity(USER_ID, USAGE_KEY, ProductType.CREDIT));

		ThrowingCallable duplicate = () -> repository.saveAndFlush(
			new EntitlementUsageEntity(OTHER_USER_ID, USAGE_KEY, ProductType.SUBSCRIPTION));

		assertThatThrownBy(duplicate).isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	@Verification("entitlement-016")
	@DisplayName("확정한 상태는 저장 뒤에도 남는다")
	void 확정_상태가_저장된다() {
		EntitlementUsageEntity usage = repository.saveAndFlush(
			new EntitlementUsageEntity(USER_ID, USAGE_KEY, ProductType.CREDIT));
		usage.confirm();
		repository.saveAndFlush(usage);

		Optional<EntitlementUsageEntity> found = repository.findWithLockByUsageKey(USAGE_KEY);

		assertThat(found).hasValueSatisfying(row -> assertThat(row.getState()).isEqualTo(UsageState.CONFIRMED));
	}

	@Test
	@DisplayName("사용자의 이용 기록을 모두 찾는다")
	void 사용자의_이용_기록을_찾는다() {
		repository.saveAndFlush(new EntitlementUsageEntity(USER_ID, USAGE_KEY, ProductType.CREDIT));
		repository.saveAndFlush(new EntitlementUsageEntity(USER_ID, USAGE_KEY + 1, ProductType.CREDIT));
		repository.saveAndFlush(new EntitlementUsageEntity(OTHER_USER_ID, USAGE_KEY + 2, ProductType.CREDIT));

		assertThat(repository.findAllByUserId(USER_ID)).hasSize(2);
	}
}
