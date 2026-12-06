package kang20.ytcreator.domain.admin;

import java.util.concurrent.atomic.AtomicInteger;
import kang20.ytcreator.domain.admin.model.AdminAccountCreation;
import kang20.ytcreator.domain.admin.model.AdminKeyIssueResult;
import kang20.ytcreator.domain.admin.service.AdminAccountService;
import kang20.ytcreator.model.admin.AdminGrade;

public final class AdminFixture {

	private static final AtomicInteger SEQ = new AtomicInteger();

	private static final AtomicInteger IP_SEQ = new AtomicInteger();

	private AdminFixture() {
	}

	public static AdminKeyIssueResult master(AdminAccountService service) {
		return service.create(new AdminAccountCreation("master-" + SEQ.incrementAndGet(), AdminGrade.MASTER));
	}

	public static AdminKeyIssueResult operator(AdminAccountService service) {
		return service.create(new AdminAccountCreation("operator-" + SEQ.incrementAndGet(), AdminGrade.OPERATOR));
	}

	public static String newIp() {
		int n = IP_SEQ.incrementAndGet();
		return "198.51." + (n / 250) + "." + (n % 250 + 1);
	}
}
