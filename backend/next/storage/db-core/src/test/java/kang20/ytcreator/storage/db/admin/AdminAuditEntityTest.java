package kang20.ytcreator.storage.db.admin;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import kang20.ytcreator.model.admin.AdminAuditResult;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AdminAuditEntityTest {

	private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 13, 12, 0);

	@Test
	@DisplayName("감사 기록은 운영자 · 기능 · 대상 · 경로 · 결과 · 상태 · 사유 · IP · 시각을 그대로 담는다")
	void 감사_기록은_준_값을_담는다() {
		AdminAuditEntity audit = new AdminAuditEntity(1L, "account.revoke", "accountId=2",
			"/api/v1/admin/accounts/2", AdminAuditResult.SUCCESS, 204, "퇴사", "203.0.113.5", NOW);

		assertThat(audit).extracting(AdminAuditEntity::getAccountId, AdminAuditEntity::getFeature,
				AdminAuditEntity::getTarget, AdminAuditEntity::getRequestPath, AdminAuditEntity::getResult,
				AdminAuditEntity::getHttpStatus, AdminAuditEntity::getReason, AdminAuditEntity::getClientIp,
				AdminAuditEntity::getRequestedAt)
			.containsExactly(1L, "account.revoke", "accountId=2", "/api/v1/admin/accounts/2",
				AdminAuditResult.SUCCESS, 204, "퇴사", "203.0.113.5", NOW);
	}

	@Test
	@DisplayName("컬럼보다 긴 경로 · 사유는 컬럼 길이로 잘라 남긴다")
	void 긴_값은_잘라_남긴다() {
		AdminAuditEntity audit = new AdminAuditEntity(1L, "f", "t", "/" + "p".repeat(300),
			AdminAuditResult.FAILED, 400, "r".repeat(600), "203.0.113.5", NOW);

		assertThat(audit).extracting(row -> row.getRequestPath().length(), row -> row.getReason().length())
			.containsExactly(255, 500);
	}
}
