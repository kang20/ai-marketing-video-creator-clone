package kang20.ytcreator.domain.admin.model;

import java.util.Set;

public final class MasterFeature {

	public static final String ACCOUNT_CREATE = "account.create";

	public static final String ACCOUNT_KEY_REISSUE = "account.key-reissue";

	public static final String ACCOUNT_REVOKE = "account.revoke";

	public static final String ACCOUNT_GRADE_CHANGE = "account.grade-change";

	public static final String PERMISSION_CHANGE = "permission.change";

	public static final String USER_FORCE_RELOGIN = "user.force-relogin";

	public static final Set<String> KEYS = Set.of(
		ACCOUNT_CREATE, ACCOUNT_KEY_REISSUE, ACCOUNT_REVOKE, ACCOUNT_GRADE_CHANGE, PERMISSION_CHANGE,
		USER_FORCE_RELOGIN);

	private MasterFeature() {
	}
}
