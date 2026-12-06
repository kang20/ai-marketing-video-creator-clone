package kang20.ytcreator.domain.admin.model;

public record AdminKeyIssueResult(Long accountId, String key) {

	@Override
	public String toString() {
		return "AdminKeyIssueResult[accountId=" + accountId + "]";
	}
}
