package kang20.ytcreator.storage.db.admin;

import static java.util.Objects.requireNonNull;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import kang20.ytcreator.model.admin.AdminAuditResult;
import kang20.ytcreator.storage.db.BaseEntity;
import kang20.ytcreator.storage.db.EnumColumns;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLRestriction;

@Entity
@SQLRestriction(BaseEntity.ACTIVE_ONLY)
@Table(
	name = "admin_audits",
	indexes = @Index(name = "ix_admin_audits_account_id", columnList = "account_id")
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AdminAuditEntity extends BaseEntity {

	private static final int FEATURE_LENGTH = 100;

	private static final int TARGET_LENGTH = 255;

	private static final int REQUEST_PATH_LENGTH = 255;

	private static final int RESULT_LENGTH = 30;

	private static final int REASON_LENGTH = 500;

	private static final int CLIENT_IP_LENGTH = 45;

	@Column(name = "account_id", nullable = false, updatable = false)
	private Long accountId;

	@Column(name = "feature", updatable = false, length = FEATURE_LENGTH)
	private String feature;

	@Column(name = "target", updatable = false, length = TARGET_LENGTH)
	private String target;

	@Column(name = "request_path", nullable = false, updatable = false, length = REQUEST_PATH_LENGTH)
	private String requestPath;

	@Column(name = "result", nullable = false, updatable = false, length = RESULT_LENGTH)
	private String result;

	@Column(name = "http_status", nullable = false, updatable = false)
	private int httpStatus;

	@Column(name = "reason", updatable = false, length = REASON_LENGTH)
	private String reason;

	@Column(name = "client_ip", nullable = false, updatable = false, length = CLIENT_IP_LENGTH)
	private String clientIp;

	@Column(name = "requested_at", nullable = false, updatable = false)
	private LocalDateTime requestedAt;

	public AdminAuditEntity(Long accountId, String feature, String target, String requestPath,
			AdminAuditResult result, int httpStatus, String reason, String clientIp, LocalDateTime requestedAt) {
		this.accountId = accountId;
		this.feature = truncate(feature, FEATURE_LENGTH);
		this.target = truncate(target, TARGET_LENGTH);
		this.requestPath = truncate(requireNonNull(requestPath), REQUEST_PATH_LENGTH);
		this.result = requireNonNull(result).name();
		this.httpStatus = httpStatus;
		this.reason = truncate(reason, REASON_LENGTH);
		this.clientIp = truncate(requireNonNull(clientIp), CLIENT_IP_LENGTH);
		this.requestedAt = requireNonNull(requestedAt);
	}

	public AdminAuditResult getResult() {
		return EnumColumns.valueOf(AdminAuditResult.class, result);
	}

	private static String truncate(String value, int length) {
		if (value == null || value.length() <= length) {
			return value;
		}
		return value.substring(0, length);
	}
}
