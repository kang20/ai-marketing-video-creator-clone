package kang20.ytcreator.storage.db.alarm;

import static java.util.Objects.requireNonNull;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;
import kang20.ytcreator.model.alarm.DispatchOutcome;
import kang20.ytcreator.model.job.Notice;
import kang20.ytcreator.storage.db.BaseEntity;
import kang20.ytcreator.storage.db.EnumColumns;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLRestriction;

@Entity
@SQLRestriction(BaseEntity.ACTIVE_ONLY)
@Table(
	name = "alarm_histories",
	uniqueConstraints = @UniqueConstraint(
		name = "uk_alarm_histories_subject_notice", columnNames = {"subject", "notice"}),
	indexes = @Index(name = "ix_alarm_histories_user_id", columnList = "user_id")
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AlarmHistoryEntity extends BaseEntity {

	private static final int SUBJECT_LENGTH = 64;

	private static final int NOTICE_LENGTH = 32;

	private static final int TEMPLATE_CODE_LENGTH = 100;

	private static final int OUTCOME_LENGTH = 20;

	private static final int FAILURE_REASON_LENGTH = 255;

	@Column(name = "subject", nullable = false, updatable = false, length = SUBJECT_LENGTH)
	private String subject;

	@Column(name = "notice", nullable = false, updatable = false, length = NOTICE_LENGTH)
	private String notice;

	@Column(name = "user_id", nullable = false, updatable = false)
	private Long userId;

	@Column(name = "template_code", length = TEMPLATE_CODE_LENGTH)
	private String templateCode;

	@Column(name = "outcome", nullable = false, length = OUTCOME_LENGTH)
	private String outcome;

	@Column(name = "failure_reason", length = FAILURE_REASON_LENGTH)
	private String failureReason;

	@Column(name = "dispatched_at", nullable = false)
	private LocalDateTime dispatchedAt;

	public AlarmHistoryEntity(String subject, Notice notice, Long userId, LocalDateTime now) {
		this.subject = requireNonNull(subject);
		this.notice = requireNonNull(notice).name();
		this.userId = requireNonNull(userId);
		this.outcome = DispatchOutcome.FAILED.name();
		this.dispatchedAt = requireNonNull(now);
	}

	public void succeed(String templateCode, LocalDateTime now) {
		this.outcome = DispatchOutcome.SENT.name();
		this.templateCode = templateCode;
		this.failureReason = null;
		this.dispatchedAt = requireNonNull(now);
	}

	public void fail(String templateCode, String reason, LocalDateTime now) {
		this.outcome = DispatchOutcome.FAILED.name();
		this.templateCode = templateCode;
		this.failureReason = truncate(reason);
		this.dispatchedAt = requireNonNull(now);
	}

	public Notice getNotice() {
		return EnumColumns.valueOf(Notice.class, notice);
	}

	public DispatchOutcome getOutcome() {
		return EnumColumns.valueOf(DispatchOutcome.class, outcome);
	}

	private static String truncate(String reason) {
		if (reason == null || reason.length() <= FAILURE_REASON_LENGTH) {
			return reason;
		}
		return reason.substring(0, FAILURE_REASON_LENGTH);
	}
}
