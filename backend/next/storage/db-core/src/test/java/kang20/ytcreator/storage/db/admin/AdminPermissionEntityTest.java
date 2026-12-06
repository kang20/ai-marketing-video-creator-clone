package kang20.ytcreator.storage.db.admin;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AdminPermissionEntityTest {

	private static final Long ACCOUNT = 3L;

	private static final String FEATURE = "member.view";

	@Test
	@DisplayName("새로 만든 기능 권한은 켜진 상태다")
	void 새_기능_권한은_켜져_있다() {
		AdminPermissionEntity permission = new AdminPermissionEntity(ACCOUNT, FEATURE);

		assertThat(permission).extracting(AdminPermissionEntity::getAccountId, AdminPermissionEntity::getFeature,
				AdminPermissionEntity::isEnabled)
			.containsExactly(ACCOUNT, FEATURE, true);
	}

	@Test
	@DisplayName("끈 기능 권한은 꺼진 상태다")
	void 기능_권한을_끈다() {
		AdminPermissionEntity permission = new AdminPermissionEntity(ACCOUNT, FEATURE);

		permission.disable();

		assertThat(permission.isEnabled()).isFalse();
	}

	@Test
	@DisplayName("끈 기능 권한을 다시 켜면 켜진 상태다")
	void 끈_기능_권한을_다시_켠다() {
		AdminPermissionEntity permission = new AdminPermissionEntity(ACCOUNT, FEATURE);
		permission.disable();

		permission.enable();

		assertThat(permission.isEnabled()).isTrue();
	}
}
