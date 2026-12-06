package kang20.ytcreator.domain.admin.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import kang20.ytcreator.ContextTest;
import kang20.ytcreator.domain.admin.model.AdminAuditRecord;
import kang20.ytcreator.model.admin.AdminAuditResult;
import kang20.ytcreator.storage.db.admin.AdminAuditEntity;
import kang20.ytcreator.storage.db.admin.AdminAuditRepository;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class AdminAuditRecorderTest extends ContextTest {

	private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 13, 12, 0);

	@Autowired
	private AdminAuditRecorder recorder;

	@Autowired
	private AdminAuditRepository auditRepository;

	@BeforeEach
	void clean() {
		auditRepository.deleteAll();
	}

	@Test
	@Verification("admin-021")
	@DisplayName("감사 기록은 운영자 · 시각 · 기능 · 대상 · 결과를 저장한다")
	void 감사_기록을_저장한다() {
		recorder.record(AdminAuditRecord.builder()
			.accountId(3L).feature("account.revoke").target("accountId=4").requestPath("/api/v1/admin/accounts/4/revoke")
			.result(AdminAuditResult.SUCCESS).httpStatus(204).reason("퇴사").clientIp("203.0.113.1").requestedAt(NOW)
			.build());

		assertThat(auditRepository.findAll()).singleElement().extracting(AdminAuditEntity::getAccountId,
				AdminAuditEntity::getRequestedAt, AdminAuditEntity::getFeature, AdminAuditEntity::getTarget,
				AdminAuditEntity::getResult, AdminAuditEntity::getReason)
			.containsExactly(3L, NOW, "account.revoke", "accountId=4", AdminAuditResult.SUCCESS, "퇴사");
	}
}
