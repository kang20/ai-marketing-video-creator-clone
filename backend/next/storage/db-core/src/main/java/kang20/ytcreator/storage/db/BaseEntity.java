package kang20.ytcreator.storage.db;

import jakarta.persistence.Column;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;

import java.time.LocalDateTime;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@MappedSuperclass
public abstract class BaseEntity {

	public static final String ACTIVE_ONLY = "status = 'ACTIVE'";

	private static final int STATUS_LENGTH = 20;

	@Getter
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "status", nullable = false, length = STATUS_LENGTH)
	private String status = EntityStatus.ACTIVE.name();

	@Getter
	@CreationTimestamp
	@Column(name = "created_at", nullable = false, updatable = false)
	private LocalDateTime createdAt;

	@Getter
	@UpdateTimestamp
	@Column(name = "updated_at", nullable = false)
	private LocalDateTime updatedAt;

	public void active() {
		status = EntityStatus.ACTIVE.name();
	}

	public boolean isActive() {
		return getStatus() == EntityStatus.ACTIVE;
	}

	public void delete() {
		status = EntityStatus.DELETED.name();
	}

	public boolean isDeleted() {
		return getStatus() == EntityStatus.DELETED;
	}

	public EntityStatus getStatus() {
		return EnumColumns.valueOf(EntityStatus.class, status);
	}
}
