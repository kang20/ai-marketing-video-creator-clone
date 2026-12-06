package kang20.ytcreator.storage.db.job;

import static java.util.Objects.requireNonNull;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import kang20.ytcreator.model.job.FailureException;
import kang20.ytcreator.storage.db.BaseEntity;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLRestriction;
import kang20.ytcreator.storage.db.EnumColumns;

@Entity
@SQLRestriction(BaseEntity.ACTIVE_ONLY)
@Table(
	name = "jobs",
	indexes = {
		@Index(name = "ix_jobs_user_id", columnList = "user_id"),
		@Index(name = "ix_jobs_product_state", columnList = "product, state")
	}
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class JobEntity extends BaseEntity {

	private static final int PRODUCT_LENGTH = 32;

	private static final int STATE_LENGTH = 32;

	private static final int FAILURE_EXCEPTION_LENGTH = 32;

	@Column(name = "user_id", nullable = false, updatable = false)
	private Long userId;

	@Column(name = "product", nullable = false, updatable = false, length = PRODUCT_LENGTH)
	private String product;

	@Column(name = "state", nullable = false, length = STATE_LENGTH)
	private String state;

	@Column(name = "last_transitioned_at", nullable = false)
	private LocalDateTime lastTransitionedAt;

	@Column(name = "redispatch_count", nullable = false)
	private int redispatchCount;

	@Column(name = "failure_exception", length = FAILURE_EXCEPTION_LENGTH)
	private String failureException;

	@Column(name = "stage_requested_at")
	private LocalDateTime stageRequestedAt;

	@Column(name = "options", columnDefinition = "TEXT")
	private String options;

	public JobEntity(Long userId, String product, String state, LocalDateTime now) {
		this.userId = requireNonNull(userId);
		this.product = requireNonNull(product);
		this.state = requireNonNull(state);
		this.lastTransitionedAt = requireNonNull(now);
	}

	public void moveTo(String state, LocalDateTime now) {
		this.state = requireNonNull(state);
		this.lastTransitionedAt = requireNonNull(now);
		this.redispatchCount = 0;
	}

	public void requestStage(LocalDateTime now) {
		this.stageRequestedAt = requireNonNull(now);
	}

	public void recordOptions(String options) {
		if (this.options != null) {
			throw new IllegalStateException("작업 옵션은 한 번만 정한다. jobId=" + getId());
		}
		this.options = requireNonNull(options);
	}

	public void redispatch(LocalDateTime now) {
		this.lastTransitionedAt = requireNonNull(now);
		this.redispatchCount++;
	}

	public void fail(String failureState, FailureException failureException, LocalDateTime now) {
		if (this.failureException != null) {
			return;
		}
		this.failureException = requireNonNull(failureException).name();
		moveTo(failureState, now);
	}

	public FailureException getFailureException() {
		return EnumColumns.valueOf(FailureException.class, failureException);
	}
}
